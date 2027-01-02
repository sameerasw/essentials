package com.sameerasw.essentials.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.edit
import androidx.wear.remote.interactions.RemoteActivityHelper
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.ChannelClient
import com.google.android.gms.wearable.Wearable
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.data.repository.UpdateRepository
import com.sameerasw.essentials.domain.model.UpdateInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class WatchApp(
    val versionName: String? = null,
    val supportsInAppUpdate: Boolean = false,
    val canInstall: Boolean = true,
)

sealed interface WearUpdatePhase {
    data object Idle : WearUpdatePhase

    data class Downloading(val progress: Float) : WearUpdatePhase

    data object DownloadingOnWatch : WearUpdatePhase

    data class Sending(val progress: Float) : WearUpdatePhase

    data object Waiting : WearUpdatePhase

    data object NeedsPermission : WearUpdatePhase

    data object Installing : WearUpdatePhase

    data object Done : WearUpdatePhase

    data object Failed : WearUpdatePhase
}

object WearUpdateManager {
    private const val TAG = "WearUpdateManager"
    private const val PREFS = "essentials_prefs"
    private const val KEY_VERSION_CODE = "watch_version_code"
    private const val KEY_VERSION_NAME = "watch_version_name"
    private const val KEY_IN_APP_UPDATE = "watch_in_app_update"
    private const val SCREEN_URI = "essentialswear://update"
    private const val KEY_CAN_INSTALL = "watch_can_install"
    private const val OPEN_PATH = "/open_update"
    private const val DOWNLOAD_PATH = "/update_download"
    private const val CANCEL_PATH = "/update_cancel"
    private const val WATCH_START_TIMEOUT_MS = 10_000L
    private const val STATUS_PATH = "/request_watch_status"
    private const val SCREEN_DELAY_MS = 1500L
    private const val STATUS_TIMEOUT_MS = 3000L
    private const val TASK_TIMEOUT_SECONDS = 20L
    private const val STALL_TIMEOUT_MS = 45 * 1000L
    private const val RESPONSE_TIMEOUT_MS = 90 * 1000L
    private const val CHECK_INTERVAL_MS = 15 * 60 * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var timeout: Job? = null
    private var lastCheckKey: String? = null
    private var lastCheckTime = 0L

    @Volatile
    private var statusReceivedAt = 0L

    @Volatile
    private var watchSignalAt = 0L

    @Volatile
    private var isCancelled = false

    @Volatile
    private var openChannel: ChannelClient.Channel? = null

    @Volatile
    private var watchDownloadResult: Boolean? = null

    val watchApp = MutableStateFlow(WatchApp())
    val available = MutableStateFlow<UpdateInfo?>(null)
    val phase = MutableStateFlow<WearUpdatePhase>(WearUpdatePhase.Idle)

    fun loadWatchApp(context: Context): WatchApp {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val code = prefs.getInt(KEY_VERSION_CODE, 0)
        val versionName = prefs.getString(KEY_VERSION_NAME, null) ?: code.takeIf { it > 0 }?.let { "$it.0" }
        return WatchApp(
            versionName = versionName,
            supportsInAppUpdate = prefs.getBoolean(KEY_IN_APP_UPDATE, false),
            canInstall = prefs.getBoolean(KEY_CAN_INSTALL, true),
        ).also { watchApp.value = it }
    }

    fun onWatchStatus(
        context: Context,
        versionName: String,
        supportsInAppUpdate: Boolean,
        canInstall: Boolean,
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            if (versionName.isNotEmpty()) putString(KEY_VERSION_NAME, versionName) else remove(KEY_VERSION_NAME)
            putBoolean(KEY_IN_APP_UPDATE, supportsInAppUpdate)
            putBoolean(KEY_CAN_INSTALL, canInstall)
        }
        statusReceivedAt = System.currentTimeMillis()
        loadWatchApp(context)
        if (canInstall && phase.value == WearUpdatePhase.NeedsPermission) phase.value = WearUpdatePhase.Idle
        val appContext = context.applicationContext
        scope.launch { refresh(appContext) }
    }

    suspend fun latest(context: Context): UpdateInfo? =
        if (loadWatchApp(context).versionName != null) {
            refresh(context, force = true)
        } else {
            UpdateRepository().checkForWearUpdate(isPreReleaseEnabled(context), "0.0")
        }

    private fun isPreReleaseEnabled(context: Context) =
        SettingsRepository(context).getBoolean(SettingsRepository.KEY_CHECK_PRE_RELEASES_ENABLED, false)

    suspend fun refresh(
        context: Context,
        force: Boolean = false,
    ): UpdateInfo? {
        if (WatchLink.isUnlinked(context)) {
            available.value = null
            lastCheckKey = null
            return null
        }
        val current = loadWatchApp(context).versionName ?: return null
        val isPreRelease = isPreReleaseEnabled(context)
        val key = "$current:$isPreRelease"
        val now = System.currentTimeMillis()
        if (!force && key == lastCheckKey && now - lastCheckTime < CHECK_INTERVAL_MS) return available.value
        val info = UpdateRepository().checkForWearUpdate(isPreRelease, current) ?: return null
        lastCheckKey = key
        lastCheckTime = now
        available.value = info
        if (info.isUpdateAvailable && phase.value == WearUpdatePhase.Done) phase.value = WearUpdatePhase.Idle
        return info
    }

    fun start(context: Context) {
        val info = available.value ?: return
        if (job?.isActive == true) return
        val appContext = context.applicationContext
        timeout?.cancel()
        isCancelled = false
        job =
            scope.launch {
                try {
                    val nodeId = findNode(appContext)
                    if (!canWatchInstall(appContext, nodeId)) {
                        openWatchScreen(appContext, nodeId)
                        setPhase(WearUpdatePhase.NeedsPermission)
                        return@launch
                    }
                    phase.value = WearUpdatePhase.DownloadingOnWatch
                    if (!downloadOnWatch(appContext, nodeId, info)) {
                        Log.i(TAG, "Watch could not download, sending from the phone")
                        phase.value = WearUpdatePhase.Downloading(0f)
                        val apk = download(appContext, info)
                        send(appContext, nodeId, apk)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ensureActive()
                    Log.e(TAG, "Watch update failed", e)
                    setPhase(WearUpdatePhase.Failed)
                }
            }
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        isCancelled = true
        job?.cancel()
        timeout?.cancel()
        phase.value = WearUpdatePhase.Idle
        val channel = openChannel
        openChannel = null
        scope.launch {
            runCatching {
                await(Wearable.getMessageClient(appContext).sendMessage(findNode(appContext), CANCEL_PATH, byteArrayOf()))
                channel?.let { await(Wearable.getChannelClient(appContext).close(it)) }
            }.onFailure { Log.w(TAG, "Could not cancel on the watch", it) }
        }
    }

    private suspend fun downloadOnWatch(
        context: Context,
        nodeId: String,
        info: UpdateInfo,
    ): Boolean {
        openWatchScreen(context, nodeId)
        delay(SCREEN_DELAY_MS)

        watchSignalAt = 0L
        watchDownloadResult = null
        val payload =
            JSONObject()
                .put("url", info.downloadUrl)
                .put("sha256", info.sha256 ?: "-")
                .toString()
                .toByteArray()
        val startedAt = System.currentTimeMillis()
        await(Wearable.getMessageClient(context).sendMessage(nodeId, DOWNLOAD_PATH, payload))

        while (true) {
            watchDownloadResult?.let { return it }
            val limit = if (watchSignalAt == 0L) WATCH_START_TIMEOUT_MS else STALL_TIMEOUT_MS
            if (System.currentTimeMillis() - maxOf(watchSignalAt, startedAt) > limit) return false
            delay(200)
        }
    }

    fun onWatchState(message: String) {
        if (isCancelled && message != "installed") return
        if (message == "download_failed") {
            watchDownloadResult = false
            return
        }
        if (message.startsWith("downloading:")) {
            watchSignalAt = System.currentTimeMillis()
            phase.value = WearUpdatePhase.DownloadingOnWatch
            return
        }
        if (message in listOf("ready", "needs_permission", "confirm", "installing", "installed")) {
            watchDownloadResult = true
        }
        val newPhase =
            when {
                message == "receiving" ->
                    phase.value as? WearUpdatePhase.DownloadingOnWatch
                        ?: phase.value as? WearUpdatePhase.Sending
                        ?: WearUpdatePhase.Sending(0f)
                message == "ready" || message == "confirm" -> WearUpdatePhase.Waiting
                message == "needs_permission" -> WearUpdatePhase.NeedsPermission
                message == "installing" -> WearUpdatePhase.Installing
                message == "installed" -> WearUpdatePhase.Done
                message.startsWith("failed") -> WearUpdatePhase.Failed
                else -> return
            }
        setPhase(newPhase)
    }

    private fun setPhase(newPhase: WearUpdatePhase) {
        if (newPhase !is WearUpdatePhase.Sending) timeout?.cancel()
        phase.value = newPhase
    }

    private suspend fun download(
        context: Context,
        info: UpdateInfo,
    ): File {
        val directory = File(context.cacheDir, "wear_update").apply { mkdirs() }
        val target = File(directory, "essentials-wear.apk")
        val connection = URL(info.downloadUrl).openConnection() as HttpURLConnection
        try {
            check(connection.responseCode == HttpURLConnection.HTTP_OK) { "HTTP ${connection.responseCode}" }
            val total = connection.contentLengthLong
            var copied = 0L
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        currentCoroutineContext().ensureActive()
                        output.write(buffer, 0, read)
                        copied += read
                        if (total > 0) phase.value = WearUpdatePhase.Downloading(copied.toFloat() / total)
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
        val expected = info.sha256
        check(expected == null || expected.equals(sha256(target), ignoreCase = true)) { "Checksum mismatch" }
        return target
    }

    private fun <T> await(task: Task<T>): T = Tasks.await(task, TASK_TIMEOUT_SECONDS, TimeUnit.SECONDS)

    private fun findNode(context: Context): String {
        check(!WatchLink.isUnlinked(context)) { "Watch unlinked" }
        val nodes = await(Wearable.getNodeClient(context).connectedNodes)
        return checkNotNull(nodes.firstOrNull { it.isNearby } ?: nodes.firstOrNull()) { "No watch connected" }.id
    }

    private suspend fun canWatchInstall(
        context: Context,
        nodeId: String,
    ): Boolean {
        val requestedAt = System.currentTimeMillis()
        await(Wearable.getMessageClient(context).sendMessage(nodeId, STATUS_PATH, byteArrayOf()))
        withTimeoutOrNull(STATUS_TIMEOUT_MS) {
            while (statusReceivedAt < requestedAt) delay(100)
        }
        return loadWatchApp(context).canInstall
    }

    private fun openWatchScreen(
        context: Context,
        nodeId: String,
    ) {
        Wearable.getMessageClient(context).sendMessage(nodeId, OPEN_PATH, byteArrayOf())
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SCREEN_URI)).addCategory(Intent.CATEGORY_BROWSABLE)
        // Never await this: on a phone the reply depends on the companion app and may never arrive
        runCatching { RemoteActivityHelper(context).startRemoteActivity(intent, nodeId) }
            .onFailure { Log.w(TAG, "Could not open the watch screen", it) }
    }

    private suspend fun send(
        context: Context,
        nodeId: String,
        apk: File,
    ) {
        phase.value = WearUpdatePhase.Sending(0f)
        openWatchScreen(context, nodeId)
        delay(SCREEN_DELAY_MS)

        val channels = Wearable.getChannelClient(context)
        Log.i(TAG, "Opening channel to $nodeId")
        val channel = await(channels.openChannel(nodeId, "/app_update/${apk.length()}/${sha256(apk)}"))
        openChannel = channel
        Log.i(TAG, "Sending ${apk.length()} bytes")

        var lastProgressAt = System.currentTimeMillis()
        timeout =
            scope.launch {
                while (System.currentTimeMillis() - lastProgressAt < STALL_TIMEOUT_MS) delay(1000)
                Log.e(TAG, "Transfer stalled")
                phase.value = WearUpdatePhase.Failed
                channels.close(channel)
            }

        val total = apk.length()
        var sent = 0L
        await(channels.getOutputStream(channel)).use { output ->
            apk.inputStream().use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    currentCoroutineContext().ensureActive()
                    output.write(buffer, 0, read)
                    sent += read
                    lastProgressAt = System.currentTimeMillis()
                    if (phase.value is WearUpdatePhase.Sending) {
                        phase.value = WearUpdatePhase.Sending(sent.toFloat() / total)
                    }
                }
            }
        }
        Log.i(TAG, "Transfer written")

        timeout?.cancel()
        timeout =
            scope.launch {
                delay(RESPONSE_TIMEOUT_MS)
                if (phase.value is WearUpdatePhase.Sending) phase.value = WearUpdatePhase.Failed
            }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
