package com.sameerasw.essentials.bridge

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.media.AudioManager
import android.os.Binder
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import android.view.SurfaceControl
import com.google.gson.Gson
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.modes.ModesController
import com.sameerasw.essentials.domain.modes.ModesRepository
import com.sameerasw.essentials.services.automation.executors.CombinedActionExecutor
import com.sameerasw.essentials.services.handlers.SoundModeHandler
import com.sameerasw.essentials.services.tiles.ScreenOffAccessibilityService
import com.sameerasw.essentials.utils.AppBubble
import com.sameerasw.essentials.utils.BluetoothBatteryUtils
import com.sameerasw.essentials.utils.FreezeManager
import com.sameerasw.essentials.utils.HotspotReader
import com.sameerasw.essentials.utils.LinearBrightness
import com.sameerasw.essentials.utils.MediaOutputSwitcher
import com.sameerasw.essentials.utils.VpnOwner
import com.sameerasw.essentials.utils.battery.ChargeLimitUtil
import com.sameerasw.island.bridge.api.IIslandBridge
import com.sameerasw.island.bridge.api.IIslandClient
import com.sameerasw.island.bridge.api.IslandBridgeContract
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

class IslandBridgeService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val brightness by lazy { LinearBrightness(applicationContext) }
    private val hotspotSince = System.currentTimeMillis() - HOTSPOT_WINDOW_MS

    override fun onBind(intent: Intent?): IBinder = bridge

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private inline fun <T> trusted(fallback: T, block: () -> T): T {
        if (!ExternalIsland.isTrustedUid(Binder.getCallingUid())) return fallback
        val identity = Binder.clearCallingIdentity()
        return try {
            block()
        } catch (e: Exception) {
            Log.w(TAG, "Bridge call failed", e)
            fallback
        } finally {
            Binder.restoreCallingIdentity(identity)
        }
    }

    private val bridge = object : IIslandBridge.Stub() {
        override fun getVersion(): Int = IslandBridgeContract.VERSION

        override fun connect(client: IIslandClient?): Bundle? =
            trusted(null) { client?.let(ExternalIsland::connect) }

        override fun reportState(running: Boolean, dismissible: Boolean, dismissed: Boolean): Unit =
            trusted(Unit) { ExternalIsland.report(running, dismissible, dismissed) }

        override fun hideStatusBar(flags: MutableList<String>?): Unit =
            trusted(Unit) { ExternalIsland.hideStatusBar(flags.orEmpty().toSet()) }

        override fun suppressHeadsUp(suppressed: Boolean): Unit =
            trusted(Unit) { ExternalIsland.suppressHeadsUp(suppressed) }

        override fun setRingerMode(mode: Int): Unit = trusted(Unit) {
            if (mode in AudioManager.RINGER_MODE_SILENT..AudioManager.RINGER_MODE_NORMAL) {
                SoundModeHandler(applicationContext).setMode(mode)
            }
        }

        override fun openMediaOutput(): Unit = trusted(Unit) { MediaOutputSwitcher.open(applicationContext) }

        override fun runLongPressAction(): Unit = trusted(Unit) {
            execute(SettingsRepository(applicationContext).getIslandLongPressAction())
        }

        override fun reportDuo(running: Boolean): Unit = trusted(Unit) { ExternalIsland.reportDuo(running) }

        override fun runDuoAction(gesture: String?): Unit = trusted(Unit) {
            execute(SettingsRepository(applicationContext).getDuoAction(gesture))
        }

        override fun startBackdrop(displayId: Int, layer: SurfaceControl?, area: Rect?): Unit = trusted(Unit) {
            if (area == null || area.isEmpty) return@trusted
            IslandContrast.start(applicationContext, displayId, layer, area, ExternalIsland::reportBackdrop)
        }

        override fun stopBackdrop(): Unit = trusted(Unit) { IslandContrast.stop() }

        override fun reportSwitches(duo: Boolean): Unit = trusted(Unit) { ExternalIsland.reportSwitches(duo) }

        override fun setBrightness(value: Float): Boolean =
            trusted(false) { !value.isNaN() && brightness.set(value.coerceIn(0f, 1f)) }

        override fun isChargeLimited(): Boolean = trusted(false) { ChargeLimitUtil.isLimitActive(applicationContext) }

        override fun getBluetoothBatteries(): List<Bundle> = trusted(emptyList()) {
            BluetoothBatteryUtils.getPairedDevicesBattery(applicationContext).map { device ->
                Bundle().apply {
                    putString(IslandBridgeContract.BATTERY_NAME, device.name)
                    putString(IslandBridgeContract.BATTERY_ADDRESS, device.address)
                    putInt(IslandBridgeContract.BATTERY_LEVEL, device.level)
                    device.left?.let { putInt(IslandBridgeContract.BATTERY_LEFT, it) }
                    device.right?.let { putInt(IslandBridgeContract.BATTERY_RIGHT, it) }
                    device.case?.let { putInt(IslandBridgeContract.BATTERY_CASE, it) }
                }
            }
        }

        override fun isAppFrozen(packageName: String?): Boolean =
            trusted(false) { packageName != null && FreezeManager.isAppFrozen(applicationContext, packageName) }

        override fun unfreezeApp(packageName: String?): Boolean = trusted(false) {
            packageName != null &&
                FreezeManager.isAppFrozen(applicationContext, packageName) &&
                FreezeManager.unfreezeApp(applicationContext, packageName)
        }

        override fun openAsBubble(packageName: String?): Boolean =
            trusted(false) { packageName != null && runBlocking { AppBubble.open(applicationContext, packageName) } }

        override fun getActiveMode(): Bundle? = trusted(null) {
            ModesRepository.init(applicationContext)
            ModesController.startWatching(applicationContext)
            runBlocking { withTimeoutOrNull(MODE_TIMEOUT_MS) { ModesController.refreshActive(applicationContext)?.join() } }
            ModesController.activeModes.value.firstOrNull()?.let { mode ->
                Bundle().apply {
                    putString(IslandBridgeContract.MODE_NAME, mode.name)
                    putInt(IslandBridgeContract.MODE_TYPE, mode.type)
                    putString(
                        IslandBridgeContract.MODE_ICON,
                        mode.iconRes?.let { runCatching { resources.getResourceEntryName(it) }.getOrNull() },
                    )
                }
            }
        }

        override fun isHotspotEnabled(): Boolean = trusted(false) { HotspotReader.isEnabled(applicationContext) }

        override fun getHotspotUsage(): Bundle? = trusted(null) {
            Bundle().apply {
                HotspotReader.clientCount(applicationContext)?.let { putInt(IslandBridgeContract.HOTSPOT_CLIENTS, it) }
                HotspotReader.tetheredBytes(applicationContext, hotspotSince)?.let { putLong(IslandBridgeContract.HOTSPOT_BYTES, it) }
            }
        }

        override fun getVpnOwner(): String? = trusted(null) { VpnOwner.lookup(applicationContext) }

        override fun exportIslandConfig(): String? = trusted(null) {
            val values = getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE).all
            Gson().toJson(mapOf(SettingsRepository.PREFS_NAME to IslandConfigExport.entries(values)))
        }
    }

    private fun execute(action: Action?) {
        action ?: return
        scope.launch {
            try {
                CombinedActionExecutor.execute(ScreenOffAccessibilityService.instance ?: applicationContext, action)
            } catch (e: Exception) {
                Log.w(TAG, "Action failed", e)
            }
        }
    }

    companion object {
        private const val TAG = "IslandBridgeService"
        private const val MODE_TIMEOUT_MS = 2000L
        private const val HOTSPOT_WINDOW_MS = 24 * 60 * 60 * 1000L
    }
}
