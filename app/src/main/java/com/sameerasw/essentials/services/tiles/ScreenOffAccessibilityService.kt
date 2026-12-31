/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Background Services & Receivers
 * File: ScreenOffAccessibilityService.kt
 * Description: Background service component for ScreenOffAccessibilityService.kt.
 */

package com.sameerasw.essentials.services.tiles

import com.sameerasw.island.utils.UnlockGrace
import com.sameerasw.island.utils.KeyguardShadeWatcher
import com.sameerasw.island.utils.BiometricPromptDetector
import com.sameerasw.essentials.BuildConfig
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import androidx.core.content.ContextCompat
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.session.MediaSessionManager
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.os.Vibrator
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.sameerasw.essentials.bridge.ExternalIsland
import com.sameerasw.essentials.bridge.LocalBridge
import com.sameerasw.essentials.island.provider.EssentialsIslandService
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.HapticFeedbackType
import com.sameerasw.essentials.domain.model.AppSelection
import com.sameerasw.essentials.services.InputEventListenerService
import rikka.shizuku.Shizuku
import com.sameerasw.island.service.LiveUpdateSnoozer
import com.sameerasw.essentials.services.NotificationListener
import com.sameerasw.essentials.services.handlers.AmbientGlanceHandler
import com.sameerasw.essentials.services.handlers.AodForceTurnOffHandler
import com.sameerasw.essentials.services.handlers.AodWallpaperOverlayHandler
import com.sameerasw.essentials.services.handlers.LockWallpaperAlbumArtHandler
import com.sameerasw.essentials.services.handlers.AppFlowHandler
import com.sameerasw.essentials.services.handlers.ButtonRemapHandler
import com.sameerasw.island.duo.DuoController
import com.sameerasw.essentials.services.handlers.FlashlightHandler
import com.sameerasw.island.service.IslandCoordinator
import com.sameerasw.essentials.services.handlers.NotificationLightingHandler
import com.sameerasw.essentials.services.handlers.SnippetExpansionHandler
import com.sameerasw.essentials.services.handlers.OmniGestureOverlayHandler
import com.sameerasw.essentials.services.handlers.FaceUnlockBrightnessHandler
import com.sameerasw.essentials.services.handlers.PocketModeHandler
import com.sameerasw.essentials.services.handlers.ScreenshotAutoCleanHandler
import com.sameerasw.essentials.services.handlers.ScreenshotShareCleanupHandler
import com.sameerasw.essentials.services.handlers.AppVolumeOverlayHandler
import com.sameerasw.essentials.services.handlers.StatusBarIconHandler
import com.sameerasw.essentials.services.handlers.LockscreenShortcutsHandler
import com.sameerasw.essentials.services.handlers.StatusGlanceHandler
import com.sameerasw.essentials.services.handlers.VolumeStepsHandler
import com.sameerasw.essentials.services.handlers.WallpaperDockHandler
import com.sameerasw.essentials.services.receivers.FlashlightActionReceiver
import com.sameerasw.essentials.utils.CameraSession
import com.sameerasw.essentials.utils.FreezeManager
import com.sameerasw.essentials.utils.PowerButtonGestures
import com.sameerasw.essentials.utils.BubbleWindowDetector
import com.sameerasw.essentials.utils.VolumePanelDetector
import com.sameerasw.essentials.utils.media.AppVolumeController
import com.sameerasw.essentials.utils.performHapticFeedback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

class ScreenOffAccessibilityService :
    AccessibilityService(),
    SensorEventListener {
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val sensorManager by lazy { getSystemService(SENSOR_SERVICE) as SensorManager }
    private var proximitySensor: Sensor? = null

    // Handlers
    lateinit var flashlightHandler: FlashlightHandler
    private lateinit var notificationLightingHandler: NotificationLightingHandler
    private lateinit var buttonRemapHandler: ButtonRemapHandler
    private lateinit var volumeStepsHandler: VolumeStepsHandler
    private lateinit var appFlowHandler: AppFlowHandler
    private val swipeUpBubbleHandler by lazy {
        com.sameerasw.essentials.services.handlers.SwipeUpBubbleHandler(
            context = this,
            foregroundPackage = { appFlowHandler.currentPackage },
            islandAvailable = {
                ExternalIsland.active || (islandOverlayHandler != null && SettingsRepository(this).isIslandEnabled())
            },
            showHint = { shown, expandsApp, proximity ->
                if (ExternalIsland.active) {
                    ExternalIsland.showSwipeHint(shown, expandsApp, proximity)
                } else {
                    islandOverlayHandler?.showSwipeHint(shown, expandsApp, proximity)
                }
            },
        )
    }
    private lateinit var ambientGlanceHandler: AmbientGlanceHandler
    private lateinit var aodForceTurnOffHandler: AodForceTurnOffHandler
    private lateinit var aodWallpaperOverlayHandler: AodWallpaperOverlayHandler
    private lateinit var lockWallpaperAlbumArtHandler: LockWallpaperAlbumArtHandler
    private lateinit var omniGestureOverlayHandler: OmniGestureOverlayHandler
    private lateinit var statusBarIconHandler: StatusBarIconHandler
    private lateinit var pocketModeHandler: PocketModeHandler
    private lateinit var faceUnlockBrightnessHandler: FaceUnlockBrightnessHandler
    private lateinit var smartPixelsHandler: com.sameerasw.essentials.services.handlers.SmartPixelsHandler
    private var duoOverlayHandler: DuoController? = null
    var islandOverlayHandler: IslandCoordinator? = null
        private set
    private lateinit var statusGlanceHandler: StatusGlanceHandler
    private lateinit var screenshotShareCleanupHandler: ScreenshotShareCleanupHandler
    private lateinit var screenshotAutoCleanHandler: ScreenshotAutoCleanHandler
    private lateinit var lockscreenShortcutsHandler: LockscreenShortcutsHandler
    private lateinit var appVolumeOverlayHandler: AppVolumeOverlayHandler
    private lateinit var snippetExpansionHandler: SnippetExpansionHandler
    private lateinit var wallpaperDockHandler: WallpaperDockHandler
    private lateinit var statusBarSectionsDebugHandler: com.sameerasw.essentials.services.handlers.StatusBarSectionsDebugHandler

    private var lightSensor: Sensor? = null
    private var lightSensorLux: Float = 100f
    private var pocketModeExcludedAppsSet: Set<String> = emptySet()
    private val appCategoryCache = mutableMapOf<String, Boolean>()
    private val keyguardManager by lazy { getSystemService(KEYGUARD_SERVICE) as KeyguardManager }

    private var isScreenOn = true
    private var isA11yConnected = false
    private var isLightSensorRegistered = false
    private var isProximityRegisteredForPocket = false
    private var isProximityRegistered = false
    private var isCameraCallbackRegistered = false

    private val remapReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context?,
                intent: Intent?,
            ) {
                if (!::buttonRemapHandler.isInitialized) return
                when (intent?.action) {
                    InputEventListenerService.ACTION_VOLUME_LONG_PRESSED -> buttonRemapHandler.handleExternalVolumeLongPress(intent)
                    InputEventListenerService.ACTION_POWER_GESTURE -> buttonRemapHandler.handlePowerGesture(intent)
                }
            }
        }

    @Volatile private var cameraSessions: List<CameraSession> = emptyList()
    private val cameraIdToLens = mutableMapOf<String, Int>()

    private val cameraAvailabilityCallback =
        object : CameraManager.AvailabilityCallback() {
            override fun onCameraUnavailable(cameraId: String) {
                val facing =
                    try {
                        val cameraManager = getSystemService(CameraManager::class.java)
                        cameraManager?.getCameraCharacteristics(cameraId)?.get(CameraCharacteristics.LENS_FACING)
                    } catch (_: Exception) {
                        null
                    }
                if (facing != null) {
                    cameraIdToLens[cameraId] = facing
                    val session = CameraSession(lens = facing, openedAt = SystemClock.elapsedRealtime())
                    cameraSessions = (cameraSessions + session).takeLast(3)
                }
            }

            override fun onCameraAvailable(cameraId: String) {
                val facing = cameraIdToLens[cameraId] ?: return
                val now = SystemClock.elapsedRealtime()
                val index = cameraSessions.indexOfLast { it.lens == facing && it.closedAt == null }
                if (index != -1) {
                    val updated = cameraSessions.toMutableList()
                    updated[index] = updated[index].copy(closedAt = now)
                    cameraSessions = updated.toList()
                }
            }
        }

    private fun updateCameraLensTracking() {
        val prefs = getSharedPreferences("essentials_prefs", MODE_PRIVATE)
        val shouldTrack = prefs.getBoolean(SettingsRepository.KEY_BUTTON_REMAP_POWER_CAMERA_FLIP, false)
        val cameraManager = getSystemService(CameraManager::class.java) ?: return
        if (shouldTrack && !isCameraCallbackRegistered) {
            try {
                cameraManager.registerAvailabilityCallback(cameraAvailabilityCallback, uiHandler)
                isCameraCallbackRegistered = true
            } catch (_: Exception) {
            }
        } else if (!shouldTrack && isCameraCallbackRegistered) {
            try {
                cameraManager.unregisterAvailabilityCallback(cameraAvailabilityCallback)
            } catch (_: Exception) {
            }
            isCameraCallbackRegistered = false
            cameraSessions = emptyList()
            cameraIdToLens.clear()
        }
    }

    private fun updatePocketModeExcludedAppsSet() {
        val prefs = getSharedPreferences("essentials_prefs", MODE_PRIVATE)
        val json = prefs.getString("pocket_mode_excluded_apps", null)
        pocketModeExcludedAppsSet =
            if (json != null) {
                try {
                    val gson =
                        com.google.gson
                            .GsonBuilder()
                            .create()
                    gson
                        .fromJson(json, Array<AppSelection>::class.java)
                        .filter { it.isEnabled }
                        .map { it.packageName }
                        .toSet()
                } catch (e: Exception) {
                    emptySet()
                }
            } else {
                emptySet()
            }
    }

    private fun isGameOrVideoApp(packageName: String): Boolean =
        appCategoryCache.getOrPut(packageName) {
            try {
                val info = packageManager.getApplicationInfo(packageName, 0)
                val isLegacyGame =
                    @Suppress("DEPRECATION")
                    (info.flags and android.content.pm.ApplicationInfo.FLAG_IS_GAME) != 0
                val isCategoryMatch =
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        val category = info.category
                        category == android.content.pm.ApplicationInfo.CATEGORY_GAME ||
                            category == android.content.pm.ApplicationInfo.CATEGORY_VIDEO
                    } else {
                        false
                    }
                isLegacyGame || isCategoryMatch
            } catch (e: Exception) {
                false
            }
        }

    @Volatile private var playingMediaPackages: Set<String> = emptySet()

    @Volatile private var mediaSessionRefreshAt = 0L
    private val mediaSessionExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()

    private fun hasActiveMediaSession(packageName: String): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - mediaSessionRefreshAt > 2000L) {
            mediaSessionRefreshAt = now
            mediaSessionExecutor.execute {
                playingMediaPackages =
                    try {
                        val msm = getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
                        val componentName =
                            android.content.ComponentName(this, NotificationListener::class.java)
                        msm
                            .getActiveSessions(componentName)
                            .filter { it.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING }
                            .map { it.packageName }
                            .toSet()
                    } catch (e: Exception) {
                        emptySet()
                    }
            }
        }
        return packageName in playingMediaPackages
    }

    private var screenReceiver: BroadcastReceiver? = null

    // Freeze Logic
    private val freezeHandler = Handler(Looper.getMainLooper())
    private val freezeRunnable =
        Runnable {
            FreezeManager.freezeAll(this)
        }

    // Pocket Detection
    private val pocketFlashlightHandler = Handler(Looper.getMainLooper())
    private val pocketFlashlightRunnable =
        Runnable {
            val prefs = getSharedPreferences("essentials_prefs", MODE_PRIVATE)
            val pocketTurnOffEnabled = prefs.getBoolean("flashlight_pocket_turn_off_enabled", false)
            // Re-check at fire time — guards against external torch-off between scheduling and firing
            if (pocketTurnOffEnabled && flashlightHandler.isProximityBlocked && flashlightHandler.isTorchOn) {
                flashlightHandler.toggleFlashlight()
            }
        }

    private fun schedulePocketFlashlightTurnOff() {
        pocketFlashlightHandler.removeCallbacks(pocketFlashlightRunnable)
        pocketFlashlightHandler.postDelayed(pocketFlashlightRunnable, 1500L)
    }

    private fun cancelPocketFlashlightTurnOff() {
        pocketFlashlightHandler.removeCallbacks(pocketFlashlightRunnable)
    }

    private fun updateProximitySensorRegistration() {
        val prefs = getSharedPreferences("essentials_prefs", MODE_PRIVATE)
        val pocketTurnOffEnabled = prefs.getBoolean("flashlight_pocket_turn_off_enabled", false)
        val flashlightNeedsProximity = pocketTurnOffEnabled && flashlightHandler.isTorchOn

        val shouldRegister = isProximityRegisteredForPocket || flashlightNeedsProximity

        if (shouldRegister) {
            if (!isProximityRegistered) {
                if (proximitySensor == null) {
                    proximitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)
                }
                proximitySensor?.let {
                    sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
                    isProximityRegistered = true
                    android.util.Log.d("ScreenOffService", "Registered proximity sensor listener")
                }
            }
        } else {
            if (isProximityRegistered) {
                proximitySensor?.let {
                    sensorManager.unregisterListener(this, it)
                }
                isProximityRegistered = false
                android.util.Log.d("ScreenOffService", "Unregistered proximity sensor listener")
            }
        }
    }

    fun updateFlashlightProximityRegistration(register: Boolean) {
        updateProximitySensorRegistration()
    }

    private val preferenceChangeListener =
        android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == SettingsRepository.KEY_DEBUG_UI_MARGIN_OVERLAY) {
                statusBarSectionsDebugHandler.start()
            } else if (key == SettingsRepository.KEY_SWIPE_UP_BUBBLE) {
                swipeUpBubbleHandler.update(isScreenOn)
            } else if (key == "circle_to_search_gesture_enabled" ||
                key == "circle_to_search_gesture_height" ||
                key == "circle_to_search_gesture_width" ||
                key == "circle_to_search_preview_enabled" ||
                key == SettingsRepository.KEY_CIRCLE_TO_SEARCH_HIDE_ON_SHADE
            ) {
                updateOmniOverlay()
            } else if (key == "smart_wifi_enabled" ||
                key == "smart_data_enabled" ||
                key == "battery_percent_mode" ||
                key?.startsWith(
                    "icon_",
                ) == true
            ) {
                statusBarIconHandler.updateAll()
            } else if (key == "pocket_mode_enabled" || key == "pocket_mode_use_light_sensor") {
                updatePocketModeSensors()
            } else if (key == "pocket_mode_excluded_apps") {
                updatePocketModeExcludedAppsSet()
            } else if (key == SettingsRepository.KEY_SMART_PIXELS_ENABLED ||
                key == SettingsRepository.KEY_SMART_PIXELS_INTENSITY ||
                key == SettingsRepository.KEY_SMART_PIXELS_DISABLE_ON_CAST
            ) {
                smartPixelsHandler.updateState()
            } else if (key == SettingsRepository.KEY_AOD_WALLPAPER_ENABLED ||
                key == SettingsRepository.KEY_AOD_WALLPAPER_OPACITY ||
                key == SettingsRepository.KEY_AOD_WALLPAPER_TIMEOUT ||
                key == SettingsRepository.KEY_AOD_WALLPAPER_CUSTOM_TIMEOUT ||
                key == SettingsRepository.KEY_AOD_WALLPAPER_BLUR ||
                key == SettingsRepository.KEY_AOD_WALLPAPER_VIGNETTE ||
                key == SettingsRepository.KEY_AOD_WALLPAPER_BLACK_THRESHOLD ||
                key == SettingsRepository.KEY_AOD_WALLPAPER_CUSTOM_IMAGE ||
                key == SettingsRepository.KEY_AOD_WALLPAPER_CUSTOM_IMAGE_VERSION ||
                key == SettingsRepository.KEY_AOD_WALLPAPER_COMPAT ||
                key == SettingsRepository.KEY_AOD_WALLPAPER_USE_ALBUM_ART ||
                key == SettingsRepository.KEY_AOD_WALLPAPER_KEEP_ON_MEDIA ||
                key == SettingsRepository.KEY_AOD_WALLPAPER_USE_DAILY_LIVE ||
                key == SettingsRepository.KEY_AOD_WALLPAPER_EXTENDED_MEDIA ||
                key == SettingsRepository.KEY_AOD_WALLPAPER_EXTENDED_APP_ICON ||
                key == SettingsRepository.KEY_AOD_WALLPAPER_EXTENDED_TEXT_SCALE ||
                key == SettingsRepository.KEY_AOD_WALLPAPER_MEDIA_EXCLUDED_APPS
            ) {
                if (key == SettingsRepository.KEY_AOD_WALLPAPER_CUSTOM_IMAGE ||
                    key == SettingsRepository.KEY_AOD_WALLPAPER_CUSTOM_IMAGE_VERSION ||
                    key == SettingsRepository.KEY_AOD_WALLPAPER_USE_DAILY_LIVE
                ) {
                    aodWallpaperOverlayHandler.invalidateWallpaperCache()
                }
                aodWallpaperOverlayHandler.updateState()
                if (key == SettingsRepository.KEY_AOD_WALLPAPER_MEDIA_EXCLUDED_APPS) {
                    duoOverlayHandler?.update()
                    statusGlanceHandler.updateState()
                }
            } else if (key == SettingsRepository.KEY_WALLPAPER_ALBUM_ART_LOCK ||
                key == SettingsRepository.KEY_WALLPAPER_MEDIA_EXCLUDED_APPS
            ) {
                lockWallpaperAlbumArtHandler.updateState()
            } else if (key == SettingsRepository.KEY_ENABLE_UNSUPPORTED_FEATURES) {
                duoOverlayHandler?.update()
            } else if (key == SettingsRepository.KEY_ISLAND_SUPPRESS_SYSTEM_HEADS_UP) {
                SettingsRepository(this).applyHeadsUpSuppression()
            } else if (key?.startsWith("status_glance_") == true ||
                key == SettingsRepository.KEY_STATUS_GLANCE_ENABLED ||
                key == SettingsRepository.KEY_STATUS_GLANCE_USE_AUTO_DETECT ||
                key == SettingsRepository.KEY_STATUS_GLANCE_OFFSET_X ||
                key == SettingsRepository.KEY_STATUS_GLANCE_OFFSET_Y ||
                key == SettingsRepository.KEY_STATUS_GLANCE_MAX_WIDTH ||
                key == SettingsRepository.KEY_STATUS_GLANCE_FONT_SIZE ||
                key == SettingsRepository.KEY_STATUS_GLANCE_SHOW_FLASHLIGHT ||
                key == SettingsRepository.KEY_STATUS_GLANCE_SHOW_CALENDAR ||
                key == SettingsRepository.KEY_STATUS_GLANCE_SHOW_MEDIA ||
                key == SettingsRepository.KEY_STATUS_GLANCE_SHOW_TIME ||
                key == SettingsRepository.KEY_STATUS_GLANCE_BACKGROUND_PILL ||
                key == SettingsRepository.KEY_STATUS_GLANCE_ALBUM_ART_COLORS ||
                key == SettingsRepository.KEY_STATUS_GLANCE_HIDE_WHEN_FULLSCREEN ||
                key == SettingsRepository.KEY_STATUS_GLANCE_HIDE_IN_QUICK_SETTINGS ||
                key == SettingsRepository.KEY_STATUS_GLANCE_HIDE_WHEN_LOCKED
            ) {
                statusGlanceHandler.updateState()
            } else if (key == SettingsRepository.KEY_LOCKSCREEN_SHORTCUTS_ENABLED ||
                key == SettingsRepository.KEY_LOCKSCREEN_SHORTCUT_LEFT_ACTIONS ||
                key == SettingsRepository.KEY_LOCKSCREEN_SHORTCUT_RIGHT_ACTIONS
            ) {
                lockscreenShortcutsHandler.updateState()
            } else if (key == SettingsRepository.KEY_TEXT_SNIPPETS_ENABLED) {
                updateSnippetTextListening()
            } else if (key == SettingsRepository.KEY_APP_VOLUME_ENABLED ||
                key == SettingsRepository.KEY_APP_VOLUME_LEVELS
            ) {
                AppVolumeController.updateState(this)
            } else if (key == "button_remap_enabled" ||
                key == "button_remap_use_shizuku" ||
                key == SettingsRepository.KEY_BUTTON_REMAP_POWER_HOLD_CHOICE_OFF ||
                key == SettingsRepository.KEY_BUTTON_REMAP_POWER_HOLD_CHOICE_ON ||
                key == SettingsRepository.KEY_BUTTON_REMAP_POWER_CAMERA_FLIP
            ) {
                updateCameraLensTracking()
                updateInputEventListener()
            }
        }

    override fun onCreate() {
        super.onCreate()
        instance = this

        // Initialize Handlers
        flashlightHandler = FlashlightHandler(this, serviceScope)
        notificationLightingHandler = NotificationLightingHandler(this)
        volumeStepsHandler = VolumeStepsHandler(this)
        buttonRemapHandler =
            ButtonRemapHandler(
                this,
                flashlightHandler,
                volumeStepsHandler,
                cameraSessions = { cameraSessions },
            )
        appFlowHandler = AppFlowHandler(this, this)
        ambientGlanceHandler = AmbientGlanceHandler(this)
        aodForceTurnOffHandler = AodForceTurnOffHandler(this)
        aodWallpaperOverlayHandler = AodWallpaperOverlayHandler(this)
        lockWallpaperAlbumArtHandler = LockWallpaperAlbumArtHandler(this)
        lockWallpaperAlbumArtHandler.onLockWallpaperRestored = { aodWallpaperOverlayHandler.invalidateWallpaperCache() }
        omniGestureOverlayHandler = OmniGestureOverlayHandler(this)
        statusBarIconHandler = StatusBarIconHandler(this)
        pocketModeHandler = PocketModeHandler(this)
        faceUnlockBrightnessHandler = FaceUnlockBrightnessHandler(this)
        smartPixelsHandler =
            com.sameerasw.essentials.services.handlers
                .SmartPixelsHandler(this)
        if (BuildConfig.BUILT_IN_ISLAND) createIsland()
        statusGlanceHandler = StatusGlanceHandler(this)
        statusBarSectionsDebugHandler = com.sameerasw.essentials.services.handlers.StatusBarSectionsDebugHandler(this)
        lockscreenShortcutsHandler = LockscreenShortcutsHandler(this, flashlightHandler)
        appVolumeOverlayHandler = AppVolumeOverlayHandler(this)
        screenshotShareCleanupHandler = ScreenshotShareCleanupHandler(this, serviceScope)
        screenshotAutoCleanHandler = ScreenshotAutoCleanHandler(this, serviceScope)
        snippetExpansionHandler = SnippetExpansionHandler(this)
        wallpaperDockHandler = WallpaperDockHandler(this)

        flashlightHandler.register()
        statusBarIconHandler.register()
        screenshotAutoCleanHandler.register()
        wallpaperDockHandler.start()
        smartPixelsHandler.init()
        statusGlanceHandler.init()
        lockWallpaperAlbumArtHandler.init()
        AppVolumeController.updateState(this)
        setupReceivers()
    }

    fun getActiveConsciousGateSession(): AppFlowHandler.ConsciousGateSession? =
        if (::appFlowHandler.isInitialized) appFlowHandler.getActiveConsciousGateSession() else null

    private fun createIsland() {
        val island = IslandCoordinator(this)
        val duo = DuoController(
            this,
            openBrief = { if (ExternalIsland.active) ExternalIsland.openBrief() else island.openBrief() },
            showIsland = { if (ExternalIsland.active) ExternalIsland.showDismissed() else island.showDismissed() },
        )
        island.isYielding = ExternalIsland.active
        duo.isYielding = ExternalIsland.duoActive
        if (ExternalIsland.active) duo.setIslandDismissed(ExternalIsland.dismissed)
        island.onVisibilityChanged = LiveUpdateSnoozer::onIslandVisibility
        island.onCameraOccupiedChanged = { duo.setIslandVisible(it) }
        island.onExpandedChanged = { duo.setIslandExpanded(it) }
        island.onTouchOutside = { if (isScreenOn && keyguardManager.isKeyguardLocked) keyguardShade.onTouch() }
        island.onLauncherChanged = { duo.setOnLauncher(it) }
        island.onDismissedChanged = { if (!ExternalIsland.active) duo.setIslandDismissed(it) }
        ExternalIsland.onChanged = {
            island.isYielding = ExternalIsland.active
            duo.isYielding = ExternalIsland.duoActive
            duo.setIslandDismissed(ExternalIsland.active && ExternalIsland.dismissed)
            duo.update()
        }
        LocalBridge.onChanged = {
            island.onBridgeChanged()
            duo.onBridgeChanged()
        }
        islandOverlayHandler = island
        duoOverlayHandler = duo
    }

    fun updateConsciousGate() {
        EssentialsIslandService.refreshConsciousGate()
        islandOverlayHandler?.refreshPlugin("conscious_gate")
    }

    private fun setupReceivers() {
        screenReceiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context?,
                    intent: Intent?,
                ) {
                    when (intent?.action) {
                        Intent.ACTION_SCREEN_ON -> {
                            isScreenOn = true
                            unlockGrace.onScreenOn(keyguardManager.isKeyguardLocked)
                            swipeUpBubbleHandler.update(isScreenOn)
                            notificationLightingHandler.onScreenOn()
                            ambientGlanceHandler.dismissImmediately()
                            aodForceTurnOffHandler.removeOverlay()
                            aodWallpaperOverlayHandler.onScreenOn()
                            duoOverlayHandler?.setScreenOff(false)
                            statusGlanceHandler.onScreenOn()
                            faceUnlockBrightnessHandler.onScreenOn()
                            lockscreenShortcutsHandler.onScreenOn()
                            freezeHandler.removeCallbacks(freezeRunnable)
                            updateInputEventListener()
                            updateOmniOverlay()
                            updatePocketModeSensors()
                        }

                        Intent.ACTION_SCREEN_OFF -> {
                            isScreenOn = false
                            keyguardShade.reset()
                            swipeUpBubbleHandler.update(isScreenOn)
                            volumeStepsHandler.stop()
                            screenshotShareCleanupHandler.onScreenOff()
                            statusGlanceHandler.setShadeExpanded(false)
                            islandOverlayHandler?.setShadeExpanded(false)
                            duoOverlayHandler?.setShadeExpanded(false)
                            shadeExpandedNow = false
                            appFlowHandler.clearAuthenticated()
                            appFlowHandler.clearConsciousGate()
                            scheduleFreeze()
                            updateInputEventListener()
                            ambientGlanceHandler.checkAndShowOnScreenOff()
                            aodWallpaperOverlayHandler.onScreenOff()
                            duoOverlayHandler?.setScreenOff(true)
                            statusGlanceHandler.onScreenOff()
                            lockscreenShortcutsHandler.onScreenOff()
                            appVolumeOverlayHandler.onScreenOff()
                            omniGestureOverlayHandler.updateOverlay(false) // Always hide when screen is off
                            pocketModeHandler.onScreenOff()
                            faceUnlockBrightnessHandler.onScreenOff()
                            updatePocketModeSensors()
                        }

                        Intent.ACTION_USER_PRESENT -> {
                            unlockGrace.onUserPresent()
                            faceUnlockBrightnessHandler.onUserPresent()
                            aodWallpaperOverlayHandler.onUserPresent()
                            statusGlanceHandler.onUserPresent()
                            lockscreenShortcutsHandler.onUserPresent()
                            duoOverlayHandler?.onUserPresent()
                            val prefs = getSharedPreferences("essentials_prefs", MODE_PRIVATE)
                            if (prefs.getBoolean("pocket_mode_lock_screen_only", false)) {
                                pocketModeHandler.onScreenOff() // cancel pending timer + remove overlay
                            }
                            updateOmniOverlay()
                        }

                        "SHOW_AMBIENT_GLANCE",
                        "HIDE_AMBIENT_GLANCE_TEMPORARILY",
                        -> {
                            ambientGlanceHandler.handleIntent(intent)
                        }

                        "FORCE_TURN_OFF_AOD" -> {
                            aodForceTurnOffHandler.forceTurnOff()
                        }

                        "CONSCIOUS_GATE_CONFIRMED" -> {
                            intent?.getStringExtra("package_name")?.let { appFlowHandler.onConsciousGateConfirmed(it) }
                            updateConsciousGate()
                        }

                        "CONSCIOUS_GATE_CLOSED" -> {
                            intent?.getStringExtra("package_name")?.let { appFlowHandler.onConsciousGateClosed(it) }
                            updateConsciousGate()
                        }

                        FlashlightActionReceiver.ACTION_TOGGLE,
                        FlashlightActionReceiver.ACTION_OFF,
                        FlashlightActionReceiver.ACTION_SET_INTENSITY,
                        FlashlightActionReceiver.ACTION_INCREASE,
                        FlashlightActionReceiver.ACTION_DECREASE,
                        -> {
                            flashlightHandler.handleIntent(intent)
                        }
                    }
                }
            }
        val filter =
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction("SHOW_AMBIENT_GLANCE")
                addAction("HIDE_AMBIENT_GLANCE_TEMPORARILY")
                addAction("FORCE_TURN_OFF_AOD")
                addAction("CONSCIOUS_GATE_CONFIRMED")
                addAction("CONSCIOUS_GATE_CLOSED")
                addAction(FlashlightActionReceiver.ACTION_TOGGLE)
                addAction(FlashlightActionReceiver.ACTION_OFF)
                addAction(FlashlightActionReceiver.ACTION_SET_INTENSITY)
                addAction(FlashlightActionReceiver.ACTION_INCREASE)
                addAction(FlashlightActionReceiver.ACTION_DECREASE)
            }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            IntentFilter(Intent.ACTION_USER_PRESENT),
            ContextCompat.RECEIVER_EXPORTED,
        )
        registerReceiver(
            remapReceiver,
            IntentFilter().apply {
                addAction(InputEventListenerService.ACTION_VOLUME_LONG_PRESSED)
                addAction(InputEventListenerService.ACTION_POWER_GESTURE)
            },
            RECEIVER_NOT_EXPORTED,
        )

        getSharedPreferences("essentials_prefs", MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(preferenceChangeListener)

        val powerManager = getSystemService(POWER_SERVICE) as? android.os.PowerManager
        isScreenOn = powerManager?.isInteractive ?: true

        updatePocketModeExcludedAppsSet()
        updatePocketModeSensors()
        updateInputEventListener()
        updateCameraLensTracking()
    }

    private fun scheduleFreeze() {
        val prefs = getSharedPreferences("essentials_prefs", MODE_PRIVATE)
        val isFreezeWhenLockedEnabled = prefs.getBoolean("freeze_when_locked_enabled", false)

        if (isFreezeWhenLockedEnabled) {
            val delayIndex = prefs.getInt("freeze_lock_delay_index", 1)
            val delayMs =
                when (delayIndex) {
                    0 -> 0L // Immediately
                    1 -> 60_000L // 1 minute
                    2 -> 300_000L // 5 minutes
                    3 -> 900_000L // 15 minutes
                    else -> -1L // Never
                }

            if (delayMs >= 0) {
                freezeHandler.removeCallbacks(freezeRunnable)
                freezeHandler.postDelayed(freezeRunnable, delayMs)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        isA11yConnected = true
        serviceInfo =
            serviceInfo.apply {
                flags = flags or
                    AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS or
                    AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            }
        updateSnippetTextListening()
        wallpaperDockHandler.updateEventSubscription()
        updateOmniOverlay()
        com.sameerasw.island.service.SharedOverlayWindow.revalidate()
        duoOverlayHandler?.restart()
        statusGlanceHandler.restart()
        islandOverlayHandler?.restart()
        statusBarSectionsDebugHandler.start()
        Shizuku.addBinderReceivedListenerSticky(shizukuBinderListener)
        restartInputEventListenerIfScreenOff()
        swipeUpBubbleHandler.update(isInteractiveNow())
    }

    private val shizukuBinderListener =
        Shizuku.OnBinderReceivedListener {
            restartInputEventListenerIfScreenOff()
            swipeUpBubbleHandler.update(isInteractiveNow())
        }

    private fun isInteractiveNow() =
        (getSystemService(POWER_SERVICE) as? android.os.PowerManager)?.isInteractive ?: true

    private fun restartInputEventListenerIfScreenOff() {
        val interactive =
            try {
                (getSystemService(POWER_SERVICE) as android.os.PowerManager).isInteractive
            } catch (_: Exception) {
                true
            }
        if (!interactive) startInputEventListenerIfEnabled() else updateInputEventListener()
    }

    private fun updateOmniOverlay() {
        val prefs = getSharedPreferences("essentials_prefs", MODE_PRIVATE)
        val isGestureEnabled = prefs.getBoolean("circle_to_search_gesture_enabled", false)
        val height =
            try {
                prefs.getFloat("circle_to_search_gesture_height", 48f)
            } catch (e: Exception) {
                48f
            }
        val width =
            try {
                prefs.getFloat("circle_to_search_gesture_width", 240f)
            } catch (e: Exception) {
                240f
            }
        val isPreview = prefs.getBoolean("circle_to_search_preview_enabled", false)
        val hiddenByShade = shadeExpandedNow && prefs.getBoolean(SettingsRepository.KEY_CIRCLE_TO_SEARCH_HIDE_ON_SHADE, false)
        val shouldShow = isGestureEnabled && isScreenOn && !keyguardManager.isKeyguardLocked && !hiddenByShade
        omniGestureOverlayHandler.updateOverlay(shouldShow, height, width, isPreview)
    }

    private fun updateSnippetTextListening() {
        val info = serviceInfo ?: return
        val enabled = SettingsRepository(this).isTextSnippetsEnabled()
        val target =
            if (enabled) {
                info.eventTypes or AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
            } else {
                info.eventTypes and AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED.inv()
            }
        if (info.eventTypes != target) {
            info.eventTypes = target
            serviceInfo = info
        }
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(shizukuBinderListener)
        mediaSessionExecutor.shutdown()
        swipeUpBubbleHandler.stop()
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Exception) {
        }
        try {
            unregisterReceiver(remapReceiver)
        } catch (_: Exception) {
        }
        LiveUpdateSnoozer.release()
        volumeStepsHandler.stop()
        AppVolumeController.stop()
        flashlightHandler.unregister()
        appFlowHandler.destroy()
        notificationLightingHandler.removeOverlay()
        ambientGlanceHandler.removeOverlay()
        aodForceTurnOffHandler.removeOverlay()
        aodWallpaperOverlayHandler.removeOverlay()
        lockWallpaperAlbumArtHandler.destroy()
        pocketModeHandler.removeOverlay()
        faceUnlockBrightnessHandler.onDestroy()
        buttonRemapHandler.isVolumeDialogVisible = false
        omniGestureOverlayHandler.removeOverlay()
        smartPixelsHandler.destroy()
        ExternalIsland.onChanged = null
        LocalBridge.onChanged = null
        LiveUpdateSnoozer.release()
        duoOverlayHandler?.destroy()
        islandOverlayHandler?.onDestroy()
        statusGlanceHandler.destroy()
        lockscreenShortcutsHandler.onDestroy()
        appVolumeOverlayHandler.onDestroy()
        statusBarSectionsDebugHandler.destroy()
        statusBarIconHandler.unregister()
        screenshotAutoCleanHandler.unregister()
        wallpaperDockHandler.destroy()
        stopInputEventListener()
        cancelPocketFlashlightTurnOff()
        if (isProximityRegistered) {
            proximitySensor?.let {
                sensorManager.unregisterListener(this, it)
            }
            isProximityRegistered = false
        }
        if (isLightSensorRegistered) {
            lightSensor?.let {
                sensorManager.unregisterListener(this, it)
            }
            isLightSensorRegistered = false
        }
        if (isCameraCallbackRegistered) {
            try {
                getSystemService(CameraManager::class.java)?.unregisterAvailabilityCallback(cameraAvailabilityCallback)
            } catch (_: Exception) {
            }
            isCameraCallbackRegistered = false
            cameraSessions = emptyList()
            cameraIdToLens.clear()
        }
        windowHandler.removeCallbacksAndMessages(null)
        windowThread.quitSafely()
        serviceScope.cancel()
        getSharedPreferences("essentials_prefs", MODE_PRIVATE)
            .unregisterOnSharedPreferenceChangeListener(preferenceChangeListener)
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            wallpaperDockHandler.onContentChanged(event)
            return
        }

        val trustsEventPackage = event.eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        val detectedPackage = if (trustsEventPackage) event.packageName?.toString() else null
        if (detectedPackage == null || detectedPackage == "android") {
            resolveActivePackageAsync()
        } else {
            applyDetectedPackage(detectedPackage)
        }
        resolveIslandForegroundPackage()

        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            screenshotShareCleanupHandler.onViewClicked(event, appFlowHandler.currentPackage)
        }

        if (event.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) {
            snippetExpansionHandler.onTextChanged(event)
        }

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) {
            requestWindowScan()
            windowHandler.removeCallbacks(shadeRecheckRunnable)
            windowHandler.postDelayed(shadeRecheckRunnable, 300)
            faceUnlockBrightnessHandler.onWindowsChanged()
            lockscreenShortcutsHandler.onWindowsChanged()
            appVolumeOverlayHandler.onWindowsChanged()
            statusBarSectionsDebugHandler.onWindowsChanged()
            wallpaperDockHandler.onWindowsChanged()
        }
    }

    private fun applyDetectedPackage(detectedPackage: String) {
        appFlowHandler.onPackageChanged(detectedPackage)
        screenshotShareCleanupHandler.onForegroundPackage(appFlowHandler.currentPackage)
        islandOverlayHandler?.onForegroundPackage(detectedPackage)
        updateConsciousGate()
    }

    private val isResolvingPackage = AtomicBoolean(false)

    private fun resolveActivePackageAsync() {
        if (!isResolvingPackage.compareAndSet(false, true)) return
        serviceScope.launch {
            try {
                val activePkg =
                    withContext(Dispatchers.Default) {
                        focusedWindowPackage()
                    }
                if (activePkg != null) applyDetectedPackage(activePkg)
            } finally {
                isResolvingPackage.set(false)
            }
        }
    }

    private fun focusedWindowPackage(): String? =
        try {
            windows
                ?.firstOrNull { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused }
                ?.root?.packageName?.toString()
                ?: rootInActiveWindow?.packageName?.toString()
                ?: windows?.firstOrNull { it.isFocused }?.root?.packageName?.toString()
        } catch (_: Exception) {
            null
        }

    private val isResolvingIslandPackage = AtomicBoolean(false)

    private fun resolveIslandForegroundPackage() {
        if (islandOverlayHandler == null || !isResolvingIslandPackage.compareAndSet(false, true)) return
        windowHandler.post {
            isResolvingIslandPackage.set(false)
            val packageName = focusedWindowPackage()
            if (packageName != null) uiHandler.post { islandOverlayHandler?.onForegroundPackage(packageName) }
        }
    }

    private val windowThread = HandlerThread("essentials-windows").apply { start() }
    private val windowHandler = Handler(windowThread.looper)
    private val uiHandler = Handler(Looper.getMainLooper())
    private val windowScanQueued = AtomicBoolean(false)
    private val shadeRecheckRunnable = Runnable { requestWindowScan() }

    private val unlockGrace by lazy { UnlockGrace(windowHandler, ::requestWindowScan) }
    private val keyguardShade by lazy { KeyguardShadeWatcher(this, windowHandler, ::requestWindowScan) }
    private var shadeExpandedNow = false

    // Window queries are binder calls, so they run on their own thread, once per burst of events, and only the results hop to main
    private fun requestWindowScan() {
        if (windowScanQueued.compareAndSet(false, true)) windowHandler.post(windowScanRunnable)
    }

    private val windowScanRunnable = Runnable {
        windowScanQueued.set(false)
        val snapshot = try {
            windows
        } catch (_: Exception) {
            null
        }
        val fullscreen = fullscreenOf(snapshot)
        val shadeExpanded = try {
            val locked = keyguardManager.isKeyguardLocked
            val unlocking = unlockGrace.isActive(
                locked,
                snapshot?.any {
                    it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused
                } == true,
            )
            isScreenOn && if (locked) keyguardShade.isOpen else !unlocking && isShadeWindowVisible(snapshot)
        } catch (_: Exception) {
            false
        }
        val volumeDialogVisible = try {
            val prefs = getSharedPreferences("essentials_prefs", MODE_PRIVATE)
            prefs.getBoolean("button_remap_pause_on_volume_dialog", true) &&
                snapshot?.any(VolumePanelDetector::isVolumePanel) == true
        } catch (_: Exception) {
            false
        }
        uiHandler.post {
            fullscreen?.let {
                duoOverlayHandler?.setFullscreen(it)
                statusGlanceHandler.setFullscreen(it)
                islandOverlayHandler?.setFullscreen(it)
            }
            statusGlanceHandler.setShadeExpanded(shadeExpanded)
            islandOverlayHandler?.setShadeExpanded(shadeExpanded)
            duoOverlayHandler?.setShadeExpanded(shadeExpanded)
            if (shadeExpandedNow != shadeExpanded) {
                shadeExpandedNow = shadeExpanded
                updateOmniOverlay()
            }
            buttonRemapHandler.isVolumeDialogVisible = volumeDialogVisible
            appVolumeOverlayHandler.onWindowsChanged()
        }
    }

    private fun isShadeWindowVisible(currentWindows: List<android.view.accessibility.AccessibilityWindowInfo>?): Boolean {
        if (currentWindows.isNullOrEmpty()) return false
        val screenHeight = resources.displayMetrics.heightPixels
        val bounds = android.graphics.Rect()
        return currentWindows.any { window ->
            if (window.type != android.view.accessibility.AccessibilityWindowInfo.TYPE_SYSTEM) return@any false
            val title = window.title?.toString().orEmpty()
            if (VolumePanelDetector.isVolumePanel(window)) return@any false
            val titled = SHADE_WINDOW_TITLES.any { title.contains(it, ignoreCase = true) }
            window.getBoundsInScreen(bounds)
            bounds.height() >= screenHeight * (if (titled) 0.2f else 0.4f) &&
                (titled || !BubbleWindowDetector.isBubbleWindow(window) && !BiometricPromptDetector.isBiometricPrompt(this, window))
        }
    }

    private fun fullscreenOf(currentWindows: List<android.view.accessibility.AccessibilityWindowInfo>?): Boolean? {
        if (currentWindows.isNullOrEmpty()) return null
        return try {
            val hasStatusBar = currentWindows.any { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_SYSTEM }
            val appWindow = currentWindows.firstOrNull { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused }
                ?: currentWindows.firstOrNull { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION }
                ?: return null
            val outBounds = android.graphics.Rect()
            appWindow.getBoundsInScreen(outBounds)
            val displayMetrics = resources.displayMetrics
            val isCoveringFullDisplay = outBounds.width() >= displayMetrics.widthPixels &&
                outBounds.height() >= displayMetrics.heightPixels
            isCoveringFullDisplay && !hasStatusBar
        } catch (_: Exception) {
            null
        }
    }

    override fun onInterrupt() {
        if (::volumeStepsHandler.isInitialized) volumeStepsHandler.stop()
    }

    private fun updatePocketModeSensors() {
        val prefs = getSharedPreferences("essentials_prefs", MODE_PRIVATE)
        val pocketModeEnabled = prefs.getBoolean("pocket_mode_enabled", false)
        val useLightSensor = prefs.getBoolean("pocket_mode_use_light_sensor", false)

        val shouldRegisterLight = pocketModeEnabled && useLightSensor && isScreenOn
        val shouldRegisterProximity = pocketModeEnabled && isScreenOn

        if (shouldRegisterLight) {
            if (lightSensor == null) {
                lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
            }
            if (lightSensor != null && !isLightSensorRegistered) {
                sensorManager.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_NORMAL)
                isLightSensorRegistered = true
                android.util.Log.d("ScreenOffService", "Registered light sensor for pocket mode")
            }
        } else {
            if (isLightSensorRegistered) {
                lightSensor?.let {
                    sensorManager.unregisterListener(this, it)
                }
                isLightSensorRegistered = false
                android.util.Log.d("ScreenOffService", "Unregistered light sensor for pocket mode")
            }
            lightSensorLux = 100f
        }

        if (shouldRegisterProximity) {
            isProximityRegisteredForPocket = true
        } else {
            isProximityRegisteredForPocket = false
        }

        updateProximitySensorRegistration()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        if (event.sensor.type == Sensor.TYPE_LIGHT) {
            lightSensorLux = event.values[0]
            val prefs = getSharedPreferences("essentials_prefs", MODE_PRIVATE)
            val pocketModeEnabled = prefs.getBoolean("pocket_mode_enabled", false)
            val useLightSensor = prefs.getBoolean("pocket_mode_use_light_sensor", false)
            val triggerDelayMs = (prefs.getFloat("pocket_mode_trigger_delay", 3f) * 1000).toLong()
            val lockScreenOnly = prefs.getBoolean("pocket_mode_lock_screen_only", false)
            if (pocketModeEnabled && !pocketModeHandler.isBypassed) {
                val currentApp = appFlowHandler.currentPackage
                val shouldBypass =
                    (
                        currentApp != null &&
                            (
                                pocketModeExcludedAppsSet.contains(currentApp) ||
                                    isGameOrVideoApp(currentApp) ||
                                    hasActiveMediaSession(currentApp)
                            )
                    ) ||
                        (lockScreenOnly && !keyguardManager.isKeyguardLocked)
                if (!shouldBypass) {
                    pocketModeHandler.onProximityChanged(
                        isBlocked = flashlightHandler.isProximityBlocked,
                        isLightDark = lightSensorLux <= 3f,
                        useLightSensor = useLightSensor,
                        triggerDelayMs = triggerDelayMs,
                    )
                }
            }
        } else if (event.sensor.type == Sensor.TYPE_PROXIMITY) {
            val distance = event.values[0]
            val maxRange = event.sensor.maximumRange
            val isBlocked = distance < maxRange && distance < 5f

            flashlightHandler.isProximityBlocked = isBlocked

            val prefs = getSharedPreferences("essentials_prefs", MODE_PRIVATE)
            val pocketTurnOffEnabled = prefs.getBoolean("flashlight_pocket_turn_off_enabled", false)

            if (pocketTurnOffEnabled && isBlocked && flashlightHandler.isTorchOn) {
                schedulePocketFlashlightTurnOff()
            } else {
                cancelPocketFlashlightTurnOff()
            }

            val pocketModeEnabled = prefs.getBoolean("pocket_mode_enabled", false)
            val useLightSensor = prefs.getBoolean("pocket_mode_use_light_sensor", false)
            val triggerDelayMs = (prefs.getFloat("pocket_mode_trigger_delay", 3f) * 1000).toLong()
            val lockScreenOnly = prefs.getBoolean("pocket_mode_lock_screen_only", false)
            if (pocketModeEnabled && !pocketModeHandler.isBypassed) {
                val currentApp = appFlowHandler.currentPackage
                val shouldBypass =
                    (
                        currentApp != null &&
                            (
                                pocketModeExcludedAppsSet.contains(currentApp) ||
                                    isGameOrVideoApp(currentApp) ||
                                    hasActiveMediaSession(currentApp)
                            )
                    ) ||
                        (lockScreenOnly && !keyguardManager.isKeyguardLocked)
                if (!shouldBypass) {
                    pocketModeHandler.onProximityChanged(
                        isBlocked = isBlocked,
                        isLightDark = lightSensorLux <= 3f,
                        useLightSensor = useLightSensor,
                        triggerDelayMs = triggerDelayMs,
                    )
                }
            }
        }
    }

    override fun onAccuracyChanged(
        sensor: Sensor?,
        accuracy: Int,
    ) {}

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateOmniOverlay() // Force refresh overlay on rotation
        duoOverlayHandler?.onConfigurationChanged()
        islandOverlayHandler?.onConfigurationChanged()
        statusGlanceHandler.onConfigurationChanged(newConfig)
        ambientGlanceHandler.onConfigurationChanged()
        faceUnlockBrightnessHandler.onConfigurationChanged()
        lockscreenShortcutsHandler.onConfigurationChanged()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        val isVolumeKey =
            keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN

        if (isVolumeKey) {
            if (pocketModeHandler.isOverlayVisible) {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    pocketModeHandler.isBypassed = true
                    pocketModeHandler.removeOverlay()
                }
                return true
            }
            // Bypass logic for Camera apps to resolve conflicts with shutter/zoom functions
            val foregroundPackage = appFlowHandler.currentPackage
            if (appFlowHandler.isCameraApp(foregroundPackage)) {
                return false
            }
        }

        val handled = buttonRemapHandler.onKeyEvent(event)
        if (handled) {
            return true
        }

        if (isVolumeKey) {
            val powerManager = getSystemService(POWER_SERVICE) as? android.os.PowerManager
            if (powerManager?.isInteractive == false && event.action == KeyEvent.ACTION_DOWN) {
                triggerAmbientGlanceVolume(keyCode)
            }
            if (volumeStepsHandler.onKeyEvent(event)) {
                return true
            }
        }
        return super.onKeyEvent(event)
    }

    private fun triggerAmbientGlanceVolume(keyCode: Int) {
        val prefs = getSharedPreferences(SettingsRepository.PREFS_NAME, MODE_PRIVATE)
        if (prefs.getBoolean(SettingsRepository.KEY_AMBIENT_MUSIC_GLANCE_ENABLED, false)) {
            // Skip if Android Auto is running
            if (com.sameerasw.essentials.utils.AppUtil
                    .isAndroidAutoRunning(this)
            ) {
                return
            }

            val mediaSessionManager =
                getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
            val componentName =
                android.content.ComponentName(this, NotificationListener::class.java)
            val sessions =
                try {
                    mediaSessionManager.getActiveSessions(componentName)
                } catch (e: Exception) {
                    emptyList()
                }
            val isPlaying =
                sessions.any { it.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING }
            if (!isPlaying) {
                return
            }

            val title = prefs.getString("current_media_title", null)
            val artist = prefs.getString("current_media_artist", null)

            val audioManager = getSystemService(AUDIO_SERVICE) as android.media.AudioManager
            val currentVolume =
                audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
            val maxVolume = audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
            val percentage = (currentVolume.toFloat() / maxVolume.toFloat() * 100).toInt()

            val isDockedMode =
                prefs.getBoolean(SettingsRepository.KEY_AMBIENT_MUSIC_GLANCE_DOCKED_MODE, false)

            val intent =
                Intent("SHOW_AMBIENT_GLANCE").apply {
                    putExtra("event_type", "volume")
                    putExtra("track_title", title)
                    putExtra("artist_name", artist)
                    putExtra("volume_percentage", percentage)
                    putExtra("volume_key_code", keyCode)
                    putExtra("is_docked_mode", isDockedMode)
                }
            ambientGlanceHandler.handleIntent(intent)
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        val action = intent?.action
        if (action == null) {
            if (!isA11yConnected) stopSelf(startId)
            return START_NOT_STICKY
        }

        when (action) {
            "LOCK_SCREEN" -> {
                val prefs = getSharedPreferences("essentials_prefs", MODE_PRIVATE)
                val hapticTypeStr =
                    prefs.getString("haptic_feedback_type", HapticFeedbackType.NONE.name)
                val hapticType =
                    try {
                        HapticFeedbackType.valueOf(hapticTypeStr ?: HapticFeedbackType.NONE.name)
                    } catch (e: Exception) {
                        HapticFeedbackType.NONE
                    }

                if (hapticType != HapticFeedbackType.NONE) {
                    val vibrator = ContextCompat.getSystemService(this, Vibrator::class.java)
                    vibrator?.let { performHapticFeedback(it, hapticType) }
                }
                performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            }

            "SHOW_NOTIFICATION_LIGHTING" -> notificationLightingHandler.handleIntent(intent)
            "SHOW_AMBIENT_GLANCE" -> ambientGlanceHandler.handleIntent(intent)
            "FORCE_TURN_OFF_AOD" -> aodForceTurnOffHandler.forceTurnOff()

            "APP_AUTHENTICATED" ->
                intent
                    .getStringExtra("package_name")
                    ?.let { appFlowHandler.onAuthenticated(it) }

            "APP_AUTHENTICATION_FAILED" -> performGlobalAction(GLOBAL_ACTION_HOME)

            "CONSCIOUS_GATE_CONFIRMED" -> {
                intent
                    .getStringExtra("package_name")
                    ?.let { appFlowHandler.onConsciousGateConfirmed(it) }
                updateConsciousGate()
            }

            "CONSCIOUS_GATE_CLOSED" -> {
                intent
                    .getStringExtra("package_name")
                    ?.let { appFlowHandler.onConsciousGateClosed(it) }
                updateConsciousGate()
                performGlobalAction(GLOBAL_ACTION_HOME)
            }

            FlashlightActionReceiver.ACTION_INCREASE,
            FlashlightActionReceiver.ACTION_DECREASE,
            FlashlightActionReceiver.ACTION_OFF,
            FlashlightActionReceiver.ACTION_TOGGLE,
            FlashlightActionReceiver.ACTION_SET_INTENSITY,
            FlashlightActionReceiver.ACTION_START_SOS,
            FlashlightActionReceiver.ACTION_START_STROBE,
            FlashlightActionReceiver.ACTION_STOP_SPECIAL_MODES,
            FlashlightActionReceiver.ACTION_PULSE_NOTIFICATION,
            ->
                flashlightHandler.handleIntent(
                    intent,
                )
        }
        if (!isA11yConnected) stopSelf(startId)
        return START_NOT_STICKY
    }

    override fun onUnbind(intent: Intent?): Boolean {
        isA11yConnected = false
        stopSelf()
        return super.onUnbind(intent)
    }

    private var isInputEventListenerRequested = false

    private fun updateInputEventListener() {
        val prefs = getSharedPreferences("essentials_prefs", MODE_PRIVATE)
        val isEnabled = prefs.getBoolean("button_remap_enabled", false)
        val useShizuku = prefs.getBoolean("button_remap_use_shizuku", false)
        val needed =
            isEnabled &&
                ((useShizuku && !isScreenOn) || PowerButtonGestures.isListenerNeeded(SettingsRepository(this)))
        if (needed) startInputEventListenerIfEnabled() else stopInputEventListener()
    }

    private fun startInputEventListenerIfEnabled() {
        val prefs = getSharedPreferences("essentials_prefs", MODE_PRIVATE)
        val isEnabled = prefs.getBoolean("button_remap_enabled", false)
        val useShizuku = prefs.getBoolean("button_remap_use_shizuku", false)

        if (isEnabled && (useShizuku || PowerButtonGestures.isListenerNeeded(SettingsRepository(this)))) {
            try {
                val intent = Intent(this, InputEventListenerService::class.java)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    startForegroundService(intent)
                } else {
                    startService(intent)
                }
                isInputEventListenerRequested = true
            } catch (e: Exception) {
                // Ignore
            }
        }
    }

    private fun stopInputEventListener() {
        if (!isInputEventListenerRequested) {
            try {
                stopService(Intent(this, InputEventListenerService::class.java))
            } catch (_: Exception) {
            }
            return
        }
        isInputEventListenerRequested = false
        try {
            val intent =
                Intent(this, InputEventListenerService::class.java).apply {
                    action = InputEventListenerService.ACTION_STOP
                }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        } catch (e: Exception) {
            try {
                stopService(Intent(this, InputEventListenerService::class.java))
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        private val SHADE_WINDOW_TITLES = listOf("NotificationShade", "Notification shade", "Quick settings", "QuickSettings")

        var instance: ScreenOffAccessibilityService? = null

        fun duoCameraCenterX(): Float? = instance?.duoOverlayHandler?.cameraCenterX()

        fun updateSmartPixelsState() {
            instance?.smartPixelsHandler?.updateState()
        }
    }
}
