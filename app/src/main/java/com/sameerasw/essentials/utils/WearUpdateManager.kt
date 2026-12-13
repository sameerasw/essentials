package com.sameerasw.essentials.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.edit
import androidx.wear.remote.interactions.RemoteActivityHelper
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.Wearable
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.data.repository.UpdateRepository
import com.sameerasw.essentials.domain.model.UpdateInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class WatchApp(
    val versionName: String? = null,
    val supportsInAppUpdate: Boolean = false,
)

sealed interface WearUpdatePhase {
    data object Idle : WearUpdatePhase

    data class Downloading(val progress: Float) : WearUpdatePhase

    data object Sending : WearUpdatePhase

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
    private const val SCREEN_DELAY_MS = 1500L
    private const val TRANSFER_TIMEOUT_MS = 5 * 60 * 1000L
    private const val CHECK_INTERVAL_MS = 15 * 60 * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var timeout: Job? = null
    private var lastCheckKey: String? = null
    private var lastCheckTime = 0L

    val watchApp = MutableStateFlow(WatchApp())
    val available = MutableStateFlow<UpdateInfo?>(null)
    val phase = MutableStateFlow<WearUpdatePhase>(WearUpdatePhase.Idle)

    fun loadWatchApp(context: Context): WatchApp {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val code = prefs.getInt(KEY_VERSION_CODE, 0)
        val versionName = prefs.getString(KEY_VERSION_NAME, null) ?: code.takeIf { it > 0 }?.let { "$it.0" }
        return WatchApp(versionName, prefs.getBoolean(KEY_IN_APP_UPDATE, false)).also { watchApp.value = it }
    }

    fun onWatchStatus(
        context: Context,
        versionName: String,
        supportsInAppUpdate: Boolean,
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            if (versionName.isNotEmpty()) putString(KEY_VERSION_NAME, versionName) else remove(KEY_VERSION_NAME)
            putBoolean(KEY_IN_APP_UPDATE, supportsInAppUpdate)
        }
        loadWatchApp(context)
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
        job =
            scope.launch {
                try {
                    phase.value = WearUpdatePhase.Downloading(0f)
                    val apk = download(appContext, info)
                    send(appContext, apk)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Watch update failed", e)
                    setPhase(WearUpdatePhase.Failed)
                }
            }
    }

    fun onWatchState(message: String) {
        val newPhase =
            when {
                message == "receiving" -> WearUpdatePhase.Sending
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
        if (newPhase != WearUpdatePhase.Sending) timeout?.cancel()
        phase.value = newPhase
    }

    private fun download(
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

    private suspend fun send(
        context: Context,
        apk: File,
    ) {
        phase.value = WearUpdatePhase.Sending
        val nodes = Tasks.await(Wearable.getNodeClient(context).connectedNodes)
        val node = checkNotNull(nodes.firstOrNull { it.isNearby } ?: nodes.firstOrNull()) { "No watch connected" }

        val openScreen =
            Intent(Intent.ACTION_VIEW, Uri.parse(SCREEN_URI)).addCategory(Intent.CATEGORY_BROWSABLE)
        RemoteActivityHelper(context).startRemoteActivity(openScreen, node.id).get()
        delay(SCREEN_DELAY_MS)

        val channels = Wearable.getChannelClient(context)
        val channel = Tasks.await(channels.openChannel(node.id, "/app_update/${apk.length()}/${sha256(apk)}"))
        timeout =
            scope.launch {
                delay(TRANSFER_TIMEOUT_MS)
                phase.value = WearUpdatePhase.Failed
            }
        Tasks.await(channels.sendFile(channel, Uri.fromFile(apk)))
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
