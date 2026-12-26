package com.sameerasw.essentials.bridge

import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Looper
import android.view.SurfaceControl
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.modes.ModesController
import com.sameerasw.essentials.domain.modes.ModesRepository
import com.sameerasw.essentials.services.automation.executors.CombinedActionExecutor
import com.sameerasw.essentials.services.handlers.SoundModeHandler
import com.sameerasw.essentials.services.tiles.ScreenOffAccessibilityService
import com.sameerasw.essentials.ui.activities.IslandGestureActivity
import com.sameerasw.essentials.utils.AppBubble
import com.sameerasw.essentials.utils.BluetoothBatteryUtils
import com.sameerasw.essentials.utils.FreezeManager
import com.sameerasw.essentials.utils.HotspotReader
import com.sameerasw.essentials.utils.LinearBrightness
import com.sameerasw.essentials.utils.MediaOutputSwitcher
import com.sameerasw.essentials.utils.StatusBarManager
import com.sameerasw.essentials.utils.VpnOwner
import com.sameerasw.essentials.utils.battery.ChargeLimitUtil
import com.sameerasw.island.bridge.ActiveMode
import com.sameerasw.island.bridge.BridgeState
import com.sameerasw.island.bridge.BridgeStatus
import com.sameerasw.island.bridge.HotspotUsage
import com.sameerasw.island.bridge.SystemBridge
import com.sameerasw.island.bridge.api.IslandBridgeContract
import com.sameerasw.island.utils.BluetoothBatteryUtils.BluetoothDeviceBattery
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

// What the built-in island asks of the system, without going through another app
object LocalBridge : SystemBridge {
    private const val STATUS_BAR_REQUESTER = "IslandDynamicHide"
    private const val MODE_TIMEOUT_MS = 2000L
    private const val HOTSPOT_WINDOW_MS = 24 * 60 * 60 * 1000L

    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val brightness by lazy { LinearBrightness(app) }
    private val hotspotSince = System.currentTimeMillis() - HOTSPOT_WINDOW_MS

    @Volatile
    private var batteries = emptyList<BluetoothDeviceBattery>()
    private val loadingBatteries = AtomicBoolean(false)

    private val _status = MutableStateFlow(BridgeStatus(BridgeState.CONNECTED))
    override val status = _status.asStateFlow()
    override val connected = true
    override val longPressLabel get() = _status.value.longPressLabel
    override val duoActions get() = _status.value.duoActions.orEmpty()

    // Called on the main thread when what is supported or an action changed
    @Volatile
    var onChanged: (() -> Unit)? = null

    fun init(context: Context) {
        app = context.applicationContext
        SystemBridge.current = this
        refresh()
        loadBatteriesAsync()
    }

    fun refresh() {
        scope.launch(Dispatchers.IO) {
            val settings = SettingsRepository(app)
            val next = BridgeStatus(
                state = BridgeState.CONNECTED,
                features = ExternalIsland.features().toSet(),
                longPressLabel = settings.getIslandLongPressAction()?.let { app.getString(it.title) },
                duoActions = IslandBridgeContract.DUO_GESTURES
                    .mapNotNull { gesture -> settings.getDuoAction(gesture)?.let { gesture to app.getString(it.title) } }
                    .toMap(),
            )
            if (next == _status.value) return@launch
            _status.value = next
            launch(Dispatchers.Main) { onChanged?.invoke() }
        }
    }

    override fun connect() = refresh()

    override fun showStatus(status: BridgeStatus) = Unit

    override fun approvalIntent(): Intent? = null

    override fun longPressSettingsIntent(): Intent = IslandGestureActivity.intent(app, IslandGestureActivity.ISLAND_LONG_PRESS)

    override fun duoSettingsIntent(gesture: String): Intent = IslandGestureActivity.intent(app, gesture)

    override fun exportConfig(): String? = null

    override fun supports(feature: String) = feature in _status.value.features

    override fun openMediaOutput(): Boolean {
        MediaOutputSwitcher.open(app)
        return true
    }

    override fun runLongPressAction() = execute(SettingsRepository(app).getIslandLongPressAction())

    override fun runDuoAction(gesture: String) = execute(SettingsRepository(app).getDuoAction(gesture))

    override fun reportDuo(running: Boolean, available: Boolean) = Unit

    override fun watchBackdrop(displayId: Int, layer: SurfaceControl?, area: Rect, onChanged: (Boolean?) -> Unit) =
        IslandContrast.start(app, displayId, layer, area) { backdrop ->
            scope.launch {
                onChanged(
                    when (backdrop) {
                        IslandBridgeContract.BACKDROP_LIGHT -> true
                        IslandBridgeContract.BACKDROP_DARK -> false
                        else -> null
                    },
                )
            }
        }

    override fun stopWatchingBackdrop() = IslandContrast.stop()

    override fun hideStatusBar(flags: Set<String>) {
        if (flags.isEmpty()) {
            StatusBarManager.requestRestore(app, STATUS_BAR_REQUESTER)
        } else {
            StatusBarManager.requestDisable(app, STATUS_BAR_REQUESTER, flags)
        }
    }

    override fun suppressHeadsUp(suppressed: Boolean) = SettingsRepository(app).applyHeadsUpSuppression(suppressed)

    override fun setBrightness(value: Float) = brightness.set(value.coerceIn(0f, 1f))

    override fun setRingerMode(mode: Int) = SoundModeHandler(app).setMode(mode) != null

    override fun isChargeLimited() = ChargeLimitUtil.isLimitActive(app)

    override fun bluetoothBatteries(): List<BluetoothDeviceBattery> {
        if (Looper.myLooper() != Looper.getMainLooper()) return loadBatteries()
        loadBatteriesAsync()
        return batteries
    }

    private fun loadBatteriesAsync() {
        if (!loadingBatteries.compareAndSet(false, true)) return
        scope.launch(Dispatchers.IO) {
            try {
                runCatching { loadBatteries() }
            } finally {
                loadingBatteries.set(false)
            }
        }
    }

    private fun loadBatteries(): List<BluetoothDeviceBattery> =
        BluetoothBatteryUtils.getPairedDevicesBattery(app)
            .map { BluetoothDeviceBattery(name = it.name, level = it.level, address = it.address, left = it.left, right = it.right, case = it.case) }
            .also { batteries = it }

    override fun isAppFrozen(packageName: String) = FreezeManager.isAppFrozen(app, packageName)

    override fun unfreezeApp(packageName: String) = FreezeManager.unfreezeApp(app, packageName)

    override fun openAsBubble(packageName: String) = runBlocking { AppBubble.open(app, packageName) }

    override fun activeMode(): ActiveMode? {
        ModesRepository.init(app)
        ModesController.startWatching(app)
        runBlocking { withTimeoutOrNull(MODE_TIMEOUT_MS) { ModesController.refreshActive(app)?.join() } }
        return ModesController.activeModes.value.firstOrNull()?.let { ActiveMode(it.name, it.type, it.iconRes) }
    }

    override fun isHotspotEnabled() = HotspotReader.isEnabled(app)

    override fun hotspotUsage() = HotspotUsage(HotspotReader.clientCount(app), HotspotReader.tetheredBytes(app, hotspotSince))

    override fun vpnOwnerPackage() = VpnOwner.lookup(app)

    private fun execute(action: Action?) {
        action ?: return
        scope.launch { runCatching { CombinedActionExecutor.execute(ScreenOffAccessibilityService.instance ?: app, action) } }
    }
}
