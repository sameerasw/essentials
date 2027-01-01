package com.sameerasw.essentials.bridge

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import com.sameerasw.essentials.island.LiteHandover
import android.content.Context
import android.content.SharedPreferences
import android.database.ContentObserver
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.RemoteException
import android.provider.Settings
import android.util.Log
import androidx.core.content.edit
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.services.handlers.SoundModeHandler
import com.sameerasw.essentials.utils.PermissionUtils
import com.sameerasw.essentials.utils.ShellUtils
import com.sameerasw.essentials.utils.StatusBarManager
import com.sameerasw.essentials.utils.backdrop.BackdropLumaSampler
import com.sameerasw.island.bridge.api.IIslandClient
import com.sameerasw.island.bridge.api.IslandBridgeContract
import com.sameerasw.island.sdk.HostGrantStore
import com.sameerasw.island.sdk.IslandIdentity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

// The standalone Island app. While it runs, the built-in island stays off
object ExternalIsland {
    private const val TAG = "ExternalIsland"
    private const val PREFS_NAME = "island_bridge"
    private const val KEY_PACKAGE = "package"
    private const val KEY_FINGERPRINT = "fingerprint"
    private const val KEY_RUNNING = "running"
    private const val KEY_DUO_RUNNING = "duo_running"
    private const val KEY_BUILT_IN_PREFIX = "built_in_"
    private const val KEY_HEADS_UP = "heads_up_suppressed"
    private const val KEY_STATUS_BAR = "status_bar_hidden"
    private const val REQUESTER_ID = "ExternalIsland"
    private const val RETURN_DELAY_MS = 500L
    private const val HANDOVER_DELAY_MS = 1_000L

    private val ACTION_KEYS = setOf(
        SettingsRepository.KEY_ISLAND_LONG_PRESS_ACTION,
        SettingsRepository.KEY_DUO_TAP_ACTION,
        SettingsRepository.KEY_DUO_DOUBLE_TAP_ACTION,
        SettingsRepository.KEY_DUO_LONG_PRESS_ACTION,
        SettingsRepository.KEY_DUO_SWIPE_DOWN_ACTION,
    )

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "island-bridge").apply { isDaemon = true } }

    private lateinit var app: Context
    private lateinit var prefs: SharedPreferences

    private val _approvedPackage = MutableStateFlow<String?>(null)
    val approvedPackage = _approvedPackage.asStateFlow()

    @Volatile
    var active = false
        private set

    // Duo can run there with the island off, and the built-in one stays off meanwhile
    @Volatile
    var duoActive = false
        private set

    @Volatile
    var dismissible = false
        private set

    @Volatile
    var dismissed = false
        private set

    @Volatile
    var headsUpSuppressed = false
        private set

    // Called on the main thread when the app starts, stops or gets dismissed
    @Volatile
    var onChanged: (() -> Unit)? = null

    private var client: IIslandClient? = null
    private var staleStatusBar = false

    // The overlays that can be switched there. Null until a version that supports it says so
    @Volatile
    private var switches: Set<OverlaySwitch>? = null

    // The switchable overlays and whether each is on, for the UI
    var shown by mutableStateOf<Map<OverlaySwitch, Boolean>>(emptyMap())
        private set

    private fun publishShown() {
        shown = OverlaySwitch.entries.filter(::canSwitch).associateWith(::isOn)
    }

    // What was asked for, until Island reports back
    private val requested = ConcurrentHashMap<OverlaySwitch, Boolean>()

    private val clientDeath = IBinder.DeathRecipient { onClientDied() }

    private val settingsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key in ACTION_KEYS) {
            pushStatus()
            LocalBridge.refresh()
        }
    }

    fun init(context: Context) {
        app = context.applicationContext
        prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _approvedPackage.value = prefs.getString(KEY_PACKAGE, null)
        headsUpSuppressed = prefs.getBoolean(KEY_HEADS_UP, false)
        staleStatusBar = prefs.getBoolean(KEY_STATUS_BAR, false)
        app.contentResolver.registerContentObserver(
            Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
            false,
            object : ContentObserver(mainHandler) {
                override fun onChange(selfChange: Boolean) = worker.execute(::refresh)
            },
        )
        app.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(settingsListener)
        active = isRunning(KEY_RUNNING)
        duoActive = isRunning(KEY_DUO_RUNNING)
        if (!active) worker.execute(::restore)
    }

    fun isTrusted(packageName: String?): Boolean {
        val approved = _approvedPackage.value ?: return false
        if (packageName != approved || packageName !in IslandBridgeContract.CLIENT_PACKAGES) return false
        val pinned = prefs.getString(KEY_FINGERPRINT, null) ?: return false
        return IslandIdentity.fingerprint(app, approved) == pinned
    }

    fun isTrustedUid(uid: Int): Boolean =
        app.packageManager.getPackagesForUid(uid)?.any(::isTrusted) == true

    fun approve(packageName: String): Boolean {
        val fingerprint = IslandIdentity.fingerprint(app, packageName) ?: return false
        prefs.edit {
            putString(KEY_PACKAGE, packageName)
            putString(KEY_FINGERPRINT, fingerprint)
        }
        _approvedPackage.value = packageName
        return true
    }

    fun revoke() {
        prefs.edit {
            remove(KEY_PACKAGE)
            remove(KEY_FINGERPRINT)
        }
        _approvedPackage.value?.let(HostGrantStore(app)::revoke)
        _approvedPackage.value = null
        worker.execute {
            // Tells Island that it lost access
            send { it.onStatusChanged(null) }
            dropClient()
            restore()
            refresh()
        }
    }

    @Synchronized
    fun connect(newClient: IIslandClient): Bundle {
        dropClient()
        try {
            newClient.asBinder().linkToDeath(clientDeath, 0)
            client = newClient
        } catch (_: RemoteException) {
        }
        clearStaleStatusBar()
        return status()
    }

    @Synchronized
    private fun dropClient() {
        client?.asBinder()?.let { runCatching { it.unlinkToDeath(clientDeath, 0) } }
        client = null
        clearSwitches()
        IslandContrast.stop()
    }

    private fun clearSwitches() {
        switches = null
        requested.clear()
        publishShown()
    }

    // Island restarts by itself, so the built-in one only returns once its accessibility service is off
    private fun onClientDied() = worker.execute {
        synchronized(this) {
            client = null
            clearSwitches()
        }
        IslandContrast.stop()
        restore()
        refresh()
    }

    fun report(running: Boolean, dismissible: Boolean, dismissed: Boolean) {
        prefs.edit { putBoolean(KEY_RUNNING, running) }
        this.dismissible = dismissible
        this.dismissed = dismissed
        refresh()
        requested.remove(OverlaySwitch.ISLAND)
        publishShown()
        notifyChanged()
    }

    fun reportDuo(running: Boolean) {
        prefs.edit { putBoolean(KEY_DUO_RUNNING, running) }
        refresh()
        requested.remove(OverlaySwitch.DUO)
        publishShown()
    }

    fun reportSwitches(duo: Boolean) {
        switches = if (duo) setOf(OverlaySwitch.ISLAND, OverlaySwitch.DUO) else setOf(OverlaySwitch.ISLAND)
        publishShown()
    }

    fun canSwitch(overlay: OverlaySwitch): Boolean = switches?.contains(overlay) == true && hasAccessibility()

    fun isOn(overlay: OverlaySwitch): Boolean = requested[overlay] ?: when (overlay) {
        OverlaySwitch.ISLAND -> active
        OverlaySwitch.DUO -> duoActive
    }

    fun switch(overlay: OverlaySwitch, enabled: Boolean) {
        if (isOn(overlay) == enabled) return
        requested[overlay] = enabled
        publishShown()
        send {
            when (overlay) {
                OverlaySwitch.ISLAND -> it.setIslandEnabled(enabled)
                OverlaySwitch.DUO -> it.setDuoEnabled(enabled)
            }
        }
    }

    // Whether the built-in one was showing when it was last switched off
    fun wasBuiltIn(overlay: OverlaySwitch): Boolean = prefs.getBoolean(KEY_BUILT_IN_PREFIX + overlay.name, false)

    fun rememberBuiltIn(overlay: OverlaySwitch, builtIn: Boolean) =
        prefs.edit { putBoolean(KEY_BUILT_IN_PREFIX + overlay.name, builtIn) }

    private fun isRunning(key: String): Boolean = prefs.getBoolean(key, false) && hasAccessibility()

    private fun hasAccessibility(): Boolean {
        val approved = _approvedPackage.value ?: return false
        return Settings.Secure.getString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            .orEmpty()
            .split(':')
            .any { it.startsWith("$approved/") }
    }

    @Synchronized
    private fun refresh() {
        val duo = isRunning(KEY_DUO_RUNNING)
        if (duo != duoActive) {
            duoActive = duo
            if (duo) rememberBuiltIn(OverlaySwitch.DUO, false)
            // The one that leaves fades out first
            mainHandler.postDelayed({ onChanged?.invoke() }, if (duo) 0L else RETURN_DELAY_MS)
        }
        val running = isRunning(KEY_RUNNING)
        val changed = running != active
        active = running
        publishShown()
        if (!changed) return
        if (!running) {
            prefs.edit { putBoolean(KEY_RUNNING, false) }
            dismissed = false
            restore()
        } else {
            rememberBuiltIn(OverlaySwitch.ISLAND, false)
            // Island attaches to its apps again once the built-in one has let go of them
            mainHandler.postDelayed(::pushStatus, HANDOVER_DELAY_MS)
        }
        notifyChanged()
    }

    private fun notifyChanged() {
        // The built-in island waits for Island to detach first
        mainHandler.postDelayed({ onChanged?.invoke() }, if (active) 0L else RETURN_DELAY_MS)
    }

    @Synchronized
    fun hideStatusBar(flags: Set<String>) {
        val allowed = flags intersect IslandBridgeContract.STATUS_BAR_FLAGS
        if (allowed.isEmpty()) {
            StatusBarManager.requestRestore(app, REQUESTER_ID)
        } else {
            StatusBarManager.requestDisable(app, REQUESTER_ID, allowed)
        }
        if (prefs.getBoolean(KEY_STATUS_BAR, false) != allowed.isNotEmpty() && !staleStatusBar) {
            prefs.edit { putBoolean(KEY_STATUS_BAR, allowed.isNotEmpty()) }
        }
    }

    @Synchronized
    fun suppressHeadsUp(suppressed: Boolean) {
        if (suppressed == headsUpSuppressed) return
        headsUpSuppressed = suppressed
        prefs.edit { putBoolean(KEY_HEADS_UP, suppressed) }
        SettingsRepository(app).applyHeadsUpSuppression()
    }

    private fun restore() {
        hideStatusBar(emptySet())
        suppressHeadsUp(false)
        clearStaleStatusBar()
    }

    // Icons can stay hidden if Essentials stopped before it could show them again
    @Synchronized
    private fun clearStaleStatusBar() {
        if (!staleStatusBar || !ShellUtils.hasPermission(app)) return
        staleStatusBar = false
        prefs.edit { putBoolean(KEY_STATUS_BAR, false) }
        StatusBarManager.reassertFlags(app)
    }

    fun onPrivilegesChanged() {
        if (!::app.isInitialized) return
        worker.execute { clearStaleStatusBar() }
        pushStatus()
        LocalBridge.refresh()
        LiteHandover.run(app)
    }

    private fun pushStatus() = worker.execute { send { it.onStatusChanged(status()) } }

    fun openBrief() = send { it.openBrief() }

    fun openHub() = send { it.openHub() }

    fun showDismissed() = send { it.showDismissed() }

    fun showSwipeHint(shown: Boolean, expandsApp: Boolean, proximity: Float) =
        send { it.showSwipeHint(shown, expandsApp, proximity) }

    fun reportBackdrop(backdrop: Int) = send { it.onBackdropChanged(backdrop) }

    private fun send(block: (IIslandClient) -> Unit) {
        val target = synchronized(this) { client } ?: return
        try {
            block(target)
        } catch (e: RemoteException) {
            Log.w(TAG, "Island did not receive the call", e)
        }
    }

    fun features(): ArrayList<String> {
        val shell = ShellUtils.isAvailable(app) && ShellUtils.hasPermission(app)
        val features = ArrayList<String>()
        if (shell) {
            features += IslandBridgeContract.FEATURE_STATUS_BAR
            features += IslandBridgeContract.FEATURE_BUBBLES
            if (BackdropLumaSampler.isSupported(app)) features += IslandBridgeContract.FEATURE_ADAPTIVE_CONTRAST
        }
        if (shell || PermissionUtils.canWriteSecureSettings(app)) features += IslandBridgeContract.FEATURE_HEADS_UP
        if (SoundModeHandler(app).canChangeMode()) features += IslandBridgeContract.FEATURE_SOUND_MODE
        return features
    }

    private fun status(): Bundle {
        val settings = SettingsRepository(app)
        val duoActions = Bundle().apply {
            IslandBridgeContract.DUO_GESTURES.forEach { gesture ->
                settings.getDuoAction(gesture)?.let { putString(gesture, app.getString(it.title)) }
            }
        }
        return Bundle().apply {
            putBundle(IslandBridgeContract.STATUS_DUO_ACTIONS, duoActions)
            putStringArrayList(IslandBridgeContract.STATUS_FEATURES, features())
            putString(
                IslandBridgeContract.STATUS_LONG_PRESS_LABEL,
                settings.getIslandLongPressAction()?.let { app.getString(it.title) },
            )
        }
    }
}
