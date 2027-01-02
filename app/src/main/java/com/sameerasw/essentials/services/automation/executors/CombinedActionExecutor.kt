/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Background Services & Receivers
 * File: CombinedActionExecutor.kt
 * Description: Background service component for CombinedActionExecutor.kt.
 */

package com.sameerasw.essentials.services.automation.executors

import com.sameerasw.essentials.utils.AppBubble
import com.sameerasw.essentials.utils.AutomationWallpaper
import com.sameerasw.island.service.IslandNotificationListener
import android.app.ActivityManager
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.location.LocationManager
import android.net.Uri
import androidx.core.location.LocationManagerCompat
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.util.Log
import android.view.KeyEvent
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.core.net.toUri
import com.sameerasw.essentials.R
import com.sameerasw.essentials.bridge.OverlaySwitch
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.HapticFeedbackType
import com.sameerasw.essentials.domain.controller.CaffeinateController
import com.sameerasw.essentials.domain.controller.HilightController
import com.sameerasw.essentials.domain.controller.HotspotController
import com.sameerasw.essentials.domain.controller.ZenModeController
import com.sameerasw.essentials.domain.modes.ModeAutomation
import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.model.DashConfig
import com.sameerasw.essentials.domain.model.NotificationLightingStyle
import com.sameerasw.essentials.domain.model.RippleConfig
import com.sameerasw.essentials.services.NotificationLightingService
import com.sameerasw.essentials.services.NotificationListener
import com.sameerasw.essentials.services.tiles.ScreenOffAccessibilityService
import com.sameerasw.essentials.ui.activities.PixelSearchResultsActivity
import com.sameerasw.essentials.utils.AutomationFailureNotifier
import com.sameerasw.essentials.utils.AutomationNotificationPoster
import com.sameerasw.essentials.utils.DeviceLockUtils
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.PermissionUtils
import com.sameerasw.essentials.utils.ShellUtils
import com.sameerasw.essentials.utils.ShizukuUtils
import com.sameerasw.essentials.utils.SplitScreenUtil
import com.sameerasw.essentials.utils.overlay.fromPrefs
import com.sameerasw.essentials.utils.overlay.writeTo
import com.sameerasw.essentials.utils.performHapticFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper

object CombinedActionExecutor {
    private suspend fun vibrateModeHaptic(context: Context) {
        kotlinx.coroutines.delay(350)
        HapticUtil.performStrongDoubleHaptic(context)
    }

    private fun prefFloat(
        prefs: android.content.SharedPreferences,
        key: String,
        default: Float,
    ): Float =
        try {
            prefs.getFloat(key, default)
        } catch (_: ClassCastException) {
            prefs.getInt(key, default.toInt()).toFloat()
        }

    fun triggerNotificationLighting(
        context: Context,
        action: Action.TriggerNotificationLighting,
    ) {
        val prefs = context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
        if (action.style == NotificationLightingStyle.SYSTEM) {
            if (!ShellUtils.hasPermission(context)) return
            val metrics = context.resources.displayMetrics
            val centerX = metrics.widthPixels / 2
            val centerY = metrics.heightPixels / 2
            val command =
                when (action.systemMode) {
                    0 -> "cmd statusbar charging-ripple"
                    1 -> "cmd statusbar auth-ripple custom $centerX $centerY"
                    else -> {
                        val posX = (prefFloat(prefs, "edge_lighting_indicator_x", 50f) / 100f * metrics.widthPixels).toInt()
                        val posY = (prefFloat(prefs, "edge_lighting_indicator_y", 2f) / 100f * metrics.heightPixels).toInt()
                        "cmd statusbar auth-ripple custom $posX $posY"
                    }
                }
            ShellUtils.runCommand(context, command, featureName = context.getString(action.title))
            return
        }

        val intent =
            Intent(context, NotificationLightingService::class.java).apply {
                putExtra("corner_radius_dp", prefFloat(prefs, "edge_lighting_corner_radius", 20f))
                putExtra("stroke_thickness_dp", prefFloat(prefs, "edge_lighting_stroke_thickness", 8f))
                putExtra("ignore_screen_state", true)
                putExtra("style", action.style.name)
                putExtra("color_mode", action.colorMode.name)
                putExtra("custom_color", action.customColor)
                putExtra("pulse_count", action.pulseCount)
                putExtra("pulse_duration", action.pulseDuration)
                putExtra("glow_sides", action.glowSides.map { it.name }.toTypedArray())
                putExtra("indicator_x", prefFloat(prefs, "edge_lighting_indicator_x", 50f))
                putExtra("indicator_y", prefFloat(prefs, "edge_lighting_indicator_y", 2f))
                putExtra("indicator_scale", prefFloat(prefs, "edge_lighting_indicator_scale", 1.0f))
                putExtra("sweep_position", prefs.getString("edge_lighting_sweep_position", "CENTER") ?: "CENTER")
                putExtra("sweep_thickness", prefFloat(prefs, "edge_lighting_sweep_thickness", 8f))
                putExtra("random_shapes", prefs.getBoolean("edge_lighting_sweep_random_shapes", true))
                RippleConfig.fromPrefs(prefs).writeTo(this)
                DashConfig.fromPrefs(prefs).writeTo(this)
            }
        try {
            if (PermissionUtils.isAccessibilityServiceEnabled(context)) {
                context.startService(intent)
            } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                intent.putExtra("is_foreground_start", true)
                context.startForegroundService(intent)
            }
        } catch (_: Exception) {
        }
    }

    // Runs actions in order with a short gap, as Button remap does, so each can take effect
    suspend fun executeAll(
        context: Context,
        actions: List<Action>,
        triggerNotificationKey: String? = null,
    ) {
        actions.forEachIndexed { index, action ->
            if (index > 0) delay(ACTION_SEQUENCE_GAP_MS)
            val missing = AutomationFailureNotifier.missingPermissions(context, action)
            if (missing.isNotEmpty()) {
                Log.e("CombinedActionExecutor", "Action ${action::class.simpleName} missing permissions")
                AutomationFailureNotifier.notifyMissingPermissions(context, action, missing)
                return@forEachIndexed
            }
            try {
                execute(
                    context,
                    action,
                    fromAutomation = true,
                    triggerNotificationKey = triggerNotificationKey,
                )
            } catch (e: Exception) {
                Log.e("CombinedActionExecutor", "Action ${action::class.simpleName} failed", e)
                AutomationFailureNotifier.notifyFailure(context, action, e.message ?: e::class.java.simpleName)
            }
        }
    }

    const val ACTION_SEQUENCE_GAP_MS = 150L

    suspend fun execute(
        context: Context,
        action: Action,
        fromAutomation: Boolean = false,
        triggerNotificationKey: String? = null,
    ) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
            when (action) {
                is Action.TurnOnLowPower -> setLowPowerMode(context, true)
                is Action.TurnOnCaffeinate -> CaffeinateController.start(context)
                is Action.TurnOffCaffeinate -> CaffeinateController.cancelAll(context)
                is Action.Wait -> delay(action.seconds * 1000L)
                is Action.SendNotification -> AutomationNotificationPoster.post(context, action)
                is Action.DismissTriggerNotification ->
                    triggerNotificationKey?.let { IslandNotificationListener.dismissNotification(it) }
                is Action.TurnOffLowPower -> setLowPowerMode(context, false)
                is Action.SetChargingMode ->
                    com.sameerasw.essentials.utils.battery.ChargingModeUtil
                        .setMode(context, action.mode)
                is Action.TriggerNotificationLighting -> triggerNotificationLighting(context, action)
                is Action.HapticVibration -> {
                    HapticUtil.performCustomHaptic(context, 0.6f)
                }

                is Action.Hilight -> HilightController.play(action.toEffect())
                is Action.TurnOnFlashlight -> toggleFlashlight(context, true)
                is Action.TurnOffFlashlight -> toggleFlashlight(context, false)
                is Action.ToggleFlashlight -> {
                    val camManager =
                        context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                    try {
                        camManager.cameraIdList[0]
                        camManager.registerTorchCallback(
                            object : CameraManager.TorchCallback() {
                                override fun onTorchModeChanged(
                                    cameraId: String,
                                    enabled: Boolean,
                                ) {
                                    super.onTorchModeChanged(cameraId, enabled)
                                    camManager.unregisterTorchCallback(this)
                                    try {
                                        camManager.setTorchMode(cameraId, !enabled)
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                    }
                                }
                            },
                            null,
                        )
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }

                is Action.SetWallpaper -> {
                    withContext(Dispatchers.IO) {
                        AutomationWallpaper.apply(context, action.path, action.safeTarget)
                    }
                }

                is Action.DimWallpaper -> {
                    ShellUtils.runCommand(
                        context,
                        "cmd wallpaper set-dim-amount ${action.dimAmount}",
                        featureName = context.getString(action.title),
                    )
                }

                is Action.DeviceEffects -> {
                    if (Build.VERSION.SDK_INT >= 35) { // Android 15+
                        val nm =
                            context.getSystemService(android.app.NotificationManager::class.java)
                        if (nm.isNotificationPolicyAccessGranted) {
                            try {
                                if (action.enabled) {
                                    // ENABLE/UPDATE EFFECTS
                                    val effectsBuilder =
                                        try {
                                            android.service.notification.ZenDeviceEffects
                                                .Builder()
                                        } catch (e: NoSuchMethodError) {
                                            try {
                                                val constructor =
                                                    android.service.notification.ZenDeviceEffects.Builder::class.java.getConstructor(
                                                        android.service.notification.ZenDeviceEffects::class.java,
                                                    )
                                                constructor.newInstance(null)
                                            } catch (refE: Exception) {
                                                null
                                            }
                                        } ?: return@withContext

                                    effectsBuilder
                                        .setShouldDisplayGrayscale(action.grayscale)
                                        .setShouldSuppressAmbientDisplay(action.suppressAmbient)
                                        .setShouldDimWallpaper(action.dimWallpaper)
                                        .setShouldUseNightMode(action.nightMode)

                                    val effects = effectsBuilder.build()

                                    val existingRule =
                                        nm.automaticZenRules.values.find { it.name == "Essentials Focus" }
                                    val ruleKey =
                                        existingRule?.let {
                                            nm.automaticZenRules.entries
                                                .find { entry -> entry.value == it }
                                                ?.key
                                        }

                                    val componentName =
                                        android.content.ComponentName(
                                            context,
                                            com.sameerasw.essentials.services.EssentialsConditionProvider::class.java,
                                        )
                                    val conditionUri =
                                        com.sameerasw.essentials.services.EssentialsConditionProvider.CONDITION_URI

                                    val ruleBuilder =
                                        android.app.AutomaticZenRule
                                            .Builder(
                                                "Essentials Focus",
                                                conditionUri,
                                            ).setOwner(componentName)
                                            .setDeviceEffects(effects)
                                            .setInterruptionFilter(android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                                            .setZenPolicy(
                                                android.service.notification.ZenPolicy
                                                    .Builder()
                                                    .allowAlarms(true)
                                                    .build(),
                                            ).setConditionId(conditionUri)
                                            .setConfigurationActivity(
                                                android.content.ComponentName(
                                                    context,
                                                    com.sameerasw.essentials.MainActivity::class.java,
                                                ),
                                            )

                                    if (ruleKey != null) {
                                        nm.updateAutomaticZenRule(ruleKey, ruleBuilder.build())
                                    } else {
                                        nm.addAutomaticZenRule(ruleBuilder.build())
                                    }

                                    // Trigger the condition to be TRUE
                                    com.sameerasw.essentials.services.EssentialsConditionProvider.setConditionState(
                                        context,
                                        true,
                                    )

                                    android.util.Log.d(
                                        "DeviceEffects",
                                        "Updated ZenRule for Device Effects",
                                    )
                                } else {
                                    // DISABLE EFFECTS
                                    val existingRuleEntry =
                                        nm.automaticZenRules.entries.find { it.value.name == "Essentials Focus" }
                                    existingRuleEntry?.let { entry ->
                                        val rule = entry.value
                                        rule.isEnabled = false
                                        nm.updateAutomaticZenRule(entry.key, rule)
                                    }
                                    // Also notify condition false just in case
                                    com.sameerasw.essentials.services.EssentialsConditionProvider.setConditionState(
                                        context,
                                        false,
                                    )

                                    android.util.Log.d(
                                        "DeviceEffects",
                                        "Disabled ZenRule for Device Effects",
                                    )
                                }
                            } catch (e: Throwable) {
                                e.printStackTrace()
                            }
                        }
                    }
                }

                is Action.SoundMode -> {
                    val ringerMode =
                        when (action.mode) {
                            Action.SoundModeType.SOUND -> AudioManager.RINGER_MODE_NORMAL
                            Action.SoundModeType.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
                            Action.SoundModeType.SILENT -> AudioManager.RINGER_MODE_SILENT
                        }
                    val applied = com.sameerasw.essentials.services.handlers.SoundModeHandler(context).setMode(ringerMode)
                    if (applied == AudioManager.RINGER_MODE_VIBRATE) vibrateModeHaptic(context)
                }

                is Action.ScreenOff -> {
                    val vibrator =
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val manager =
                                context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as android.os.VibratorManager
                            manager.defaultVibrator
                        } else {
                            @Suppress("DEPRECATION")
                            context.getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator
                        }
                    if (action.haptic != HapticFeedbackType.NONE) {
                        performHapticFeedback(vibrator, action.haptic)
                    }

                    DeviceLockUtils.lockDevice(context, action.method)
                }

                is Action.MediaPlayPause -> {
                    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    am.dispatchMediaKeyEvent(
                        KeyEvent(
                            KeyEvent.ACTION_DOWN,
                            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                        ),
                    )
                    am.dispatchMediaKeyEvent(
                        KeyEvent(
                            KeyEvent.ACTION_UP,
                            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                        ),
                    )
                }

                is Action.MediaNext -> {
                    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    am.dispatchMediaKeyEvent(
                        KeyEvent(
                            KeyEvent.ACTION_DOWN,
                            KeyEvent.KEYCODE_MEDIA_NEXT,
                        ),
                    )
                    am.dispatchMediaKeyEvent(
                        KeyEvent(
                            KeyEvent.ACTION_UP,
                            KeyEvent.KEYCODE_MEDIA_NEXT,
                        ),
                    )
                }

                is Action.MediaPrevious -> {
                    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    am.dispatchMediaKeyEvent(
                        KeyEvent(
                            KeyEvent.ACTION_DOWN,
                            KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                        ),
                    )
                    am.dispatchMediaKeyEvent(
                        KeyEvent(
                            KeyEvent.ACTION_UP,
                            KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                        ),
                    )
                }

                is Action.AIAssistant -> {
                    try {
                        val intent =
                            Intent(Intent.ACTION_ASSIST).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }

                is Action.TakeScreenshot -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        val serviceInst = ScreenOffAccessibilityService.instance
                        if (serviceInst != null) {
                            serviceInst.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
                        } else {
                            Toast
                                .makeText(
                                    context,
                                    context.getString(R.string.diy_accessibility_not_running),
                                    Toast.LENGTH_SHORT,
                                ).show()
                        }
                    }
                }

                is Action.OpenVolumePanel -> {
                    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
                }

                is Action.ToggleMediaVolume -> {
                    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    val currentVolume = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                    val prefs =
                        context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)

                    if (currentVolume > 0) {
                        prefs.edit().putInt("last_media_volume", currentVolume).apply()
                        am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI)
                    } else {
                        val lastVolume =
                            prefs.getInt(
                                "last_media_volume",
                                am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) / 2,
                            )
                        am.setStreamVolume(
                            AudioManager.STREAM_MUSIC,
                            lastVolume,
                            AudioManager.FLAG_SHOW_UI,
                        )
                    }
                }

                is Action.SetVolume -> {
                    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    val streamType =
                        when (action.channel) {
                            Action.VolumeChannel.MUSIC -> AudioManager.STREAM_MUSIC
                            Action.VolumeChannel.RING -> AudioManager.STREAM_RING
                            Action.VolumeChannel.ALARM -> AudioManager.STREAM_ALARM
                            Action.VolumeChannel.CALL -> AudioManager.STREAM_VOICE_CALL
                            Action.VolumeChannel.NOTIFICATION -> AudioManager.STREAM_NOTIFICATION
                            Action.VolumeChannel.SYSTEM -> AudioManager.STREAM_SYSTEM
                        }
                    val max = am.getStreamMaxVolume(streamType)
                    val target = (action.level / 100f * max).toInt().coerceIn(0, max)
                    am.setStreamVolume(streamType, target, AudioManager.FLAG_SHOW_UI)
                }

                is Action.CycleSoundModes -> {
                    com.sameerasw.essentials.services.handlers
                        .SoundModeHandler(context)
                        .cycleNextMode()
                }

                is Action.ModeConditionChanged ->
                    withContext(Dispatchers.IO) {
                        ModeAutomation.onConditionChanged(context, action.modeId, action.conditionKey, action.active)
                    }

                is Action.SetMode -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                        try {
                            setMode(context, action)
                        } catch (e: Exception) {
                            if (fromAutomation) throw e
                            Toast.makeText(context, e.message, Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                is Action.ToggleDoNotDisturb -> {
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    if (nm.isNotificationPolicyAccessGranted) {
                        nm.setInterruptionFilter(
                            if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
                                NotificationManager.INTERRUPTION_FILTER_PRIORITY
                            } else {
                                NotificationManager.INTERRUPTION_FILTER_ALL
                            },
                        )
                    }
                }

                is Action.OpenCamera -> {
                    // The secure camera opens over the lock screen without unlocking, like the Pixel shortcut
                    val isLocked =
                        (context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager)
                            .isKeyguardLocked
                    val cameraAction =
                        if (isLocked) {
                            MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE
                        } else {
                            MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA
                        }
                    try {
                        context.startActivity(Intent(cameraAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }

                is Action.OpenQrScanner -> openQrScanner(context)

                is Action.OpenVideoCamera -> {
                    try {
                        context.startActivity(
                            Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }

                is Action.ToggleMute -> {
                    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    com.sameerasw.essentials.services.handlers.SoundModeHandler(context).setMode(
                        if (am.ringerMode == AudioManager.RINGER_MODE_SILENT) {
                            AudioManager.RINGER_MODE_NORMAL
                        } else {
                            AudioManager.RINGER_MODE_SILENT
                        },
                    )
                }

                is Action.ToggleVibrate -> {
                    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    val enteringVibrate = am.ringerMode != AudioManager.RINGER_MODE_VIBRATE
                    com.sameerasw.essentials.services.handlers.SoundModeHandler(context).setMode(
                        if (enteringVibrate) AudioManager.RINGER_MODE_VIBRATE else AudioManager.RINGER_MODE_NORMAL,
                    )
                    if (enteringVibrate) vibrateModeHaptic(context)
                }

                is Action.LikeCurrentSong -> {
                    context.sendBroadcast(
                        Intent("com.sameerasw.essentials.ACTION_LIKE_CURRENT_SONG").setPackage(
                            context.packageName,
                        ),
                    )
                }

                is Action.OpenNowPlayingApp -> {
                    openNowPlayingApp(context)
                }

                is Action.CircleToSearch -> {
                    com.sameerasw.essentials.utils.OmniTriggerUtil
                        .trigger(context, useShizuku = action.method == Action.CircleToSearchMethod.SHIZUKU)
                }

                is Action.SplitScreen -> SplitScreenUtil.toggle(context)

                is Action.BubbleForegroundApp -> AppBubble.toggleForeground(context)

                is Action.ClearRecents ->
                    ShellUtils.runCommand(
                        context,
                        "cmd statusbar wmshell-passthrough recents clearAll",
                        context.getString(R.string.diy_action_clear_recents),
                    )

                is Action.EssentialSearch -> {
                    try {
                        val intent = Intent(context, PixelSearchResultsActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }

                is Action.OpenApp -> {
                    try {
                        val launchIntent =
                            context.packageManager.getLaunchIntentForPackage(action.packageName)
                        if (launchIntent != null) {
                            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(launchIntent)
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }

                is Action.OpenActivity -> openActivity(context, action)
                is Action.ExternalApp -> runExternalApp(context, action)

                is Action.TurnOnHotspot -> setHotspotEnabled(context, true)
                is Action.TurnOffHotspot -> setHotspotEnabled(context, false)
                is Action.ToggleHotspot -> setHotspotEnabled(context, !isHotspotEnabled(context))

                is Action.OverlayControl -> {
                    val settings = SettingsRepository(context)
                    fun resolve(mode: Action.OverlayMode, current: Boolean): Boolean? =
                        when (mode) {
                            Action.OverlayMode.SKIP -> null
                            Action.OverlayMode.OFF -> false
                            Action.OverlayMode.ON -> true
                            Action.OverlayMode.TOGGLE -> !current
                        }
                    resolve(action.duo, OverlaySwitch.DUO.isOn(settings))?.let { OverlaySwitch.DUO.set(settings, it) }
                    resolve(action.island, OverlaySwitch.ISLAND.isOn(settings))?.let { OverlaySwitch.ISLAND.set(settings, it) }
                    resolve(action.statusGlance, settings.isStatusGlanceEnabled())?.let(settings::setStatusGlanceEnabled)
                }
                is Action.TurnOffBackGesture -> withContext(Dispatchers.IO) { SettingsRepository(context).backGesture.turnOff() }
                is Action.TurnOnBackGesture -> withContext(Dispatchers.IO) { SettingsRepository(context).backGesture.turnOn() }
                is Action.TurnOnDuo -> OverlaySwitch.DUO.set(SettingsRepository(context), true)
                is Action.TurnOffDuo -> OverlaySwitch.DUO.set(SettingsRepository(context), false)
                is Action.ToggleDuo -> OverlaySwitch.DUO.toggle(SettingsRepository(context))
                is Action.TurnOnIsland -> OverlaySwitch.ISLAND.set(SettingsRepository(context), true)
                is Action.TurnOffIsland -> OverlaySwitch.ISLAND.set(SettingsRepository(context), false)
                is Action.ToggleIsland -> OverlaySwitch.ISLAND.toggle(SettingsRepository(context))
                is Action.TurnOnStatusGlance -> SettingsRepository(context).setStatusGlanceEnabled(true)
                is Action.TurnOffStatusGlance -> SettingsRepository(context).setStatusGlanceEnabled(false)
                is Action.ToggleStatusGlance -> SettingsRepository(context).let { it.setStatusGlanceEnabled(!it.isStatusGlanceEnabled()) }

                is Action.SometimesEssentials -> {
                    val repository =
                        com.sameerasw.essentials.data.repository
                            .SettingsRepository(context)

                    if (action.changeNotificationLighting) {
                        repository.putBoolean(
                            com.sameerasw.essentials.data.repository.SettingsRepository.KEY_EDGE_LIGHTING_ENABLED,
                            action.notificationLightingEnabled,
                        )
                    }

                    if (action.changeFlashlightPulse) {
                        repository.putBoolean(
                            com.sameerasw.essentials.data.repository.SettingsRepository.KEY_FLASHLIGHT_PULSE_ENABLED,
                            action.flashlightPulseEnabled,
                        )
                    }

                    if (action.changeBatteryNotification) {
                        repository.setBatteryNotificationEnabled(action.batteryNotificationEnabled)
                    }

                    if (action.changeSmartPixels) {
                        repository.putBoolean(
                            com.sameerasw.essentials.data.repository.SettingsRepository.KEY_SMART_PIXELS_ENABLED,
                            action.smartPixelsEnabled,
                        )
                    }

                    if (action.changeEssentialsOnDisplay) {
                        when (action.essentialsOnDisplayMode) {
                            "Off" -> {
                                repository.putBoolean(
                                    com.sameerasw.essentials.data.repository.SettingsRepository.KEY_AMBIENT_MUSIC_GLANCE_ENABLED,
                                    false,
                                )
                                repository.putBoolean(
                                    com.sameerasw.essentials.data.repository.SettingsRepository.KEY_AMBIENT_MUSIC_GLANCE_DOCKED_MODE,
                                    false,
                                )
                            }

                            "On" -> {
                                repository.putBoolean(
                                    com.sameerasw.essentials.data.repository.SettingsRepository.KEY_AMBIENT_MUSIC_GLANCE_ENABLED,
                                    true,
                                )
                                repository.putBoolean(
                                    com.sameerasw.essentials.data.repository.SettingsRepository.KEY_AMBIENT_MUSIC_GLANCE_DOCKED_MODE,
                                    false,
                                )
                            }

                            "Docked" -> {
                                repository.putBoolean(
                                    com.sameerasw.essentials.data.repository.SettingsRepository.KEY_AMBIENT_MUSIC_GLANCE_ENABLED,
                                    true,
                                )
                                repository.putBoolean(
                                    com.sameerasw.essentials.data.repository.SettingsRepository.KEY_AMBIENT_MUSIC_GLANCE_DOCKED_MODE,
                                    true,
                                )
                            }
                        }
                    }

                    if (action.changeAlwaysOnDisplay) {
                        when (action.alwaysOnDisplayMode) {
                            "Off" -> {
                                repository.setAodEnabled(false)
                                repository.putBoolean(
                                    com.sameerasw.essentials.data.repository.SettingsRepository.KEY_AOD_FORCE_TURN_OFF_ENABLED,
                                    false,
                                )
                            }

                            "On" -> {
                                repository.setAodEnabled(true)
                                repository.putBoolean(
                                    com.sameerasw.essentials.data.repository.SettingsRepository.KEY_AOD_FORCE_TURN_OFF_ENABLED,
                                    false,
                                )
                            }

                            "Dynamic" -> {
                                repository.setAodEnabled(true)
                                repository.putBoolean(
                                    com.sameerasw.essentials.data.repository.SettingsRepository.KEY_AOD_FORCE_TURN_OFF_ENABLED,
                                    true,
                                )
                            }
                        }
                    }

                    if (action.changeGloveMode) {
                        val newMode = if (action.gloveModeEnabled) "glove" else "default"
                        val currentMode = repository.getScaleAnimationsMode()
                        if (currentMode != newMode) {
                            val profile = repository.getScaleAnimationsProfile(newMode)
                            repository.setScaleAnimationsMode(newMode)
                            repository.setFontScale(profile.fontScale)
                            repository.setFontWeight(profile.fontWeight)
                            repository.setAnimationScale(
                                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                                profile.animatorDurationScale,
                            )
                            repository.setAnimationScale(
                                android.provider.Settings.Global.TRANSITION_ANIMATION_SCALE,
                                profile.transitionAnimationScale,
                            )
                            repository.setAnimationScale(
                                android.provider.Settings.Global.WINDOW_ANIMATION_SCALE,
                                profile.windowAnimationScale,
                            )
                            repository.setSmallestWidth(profile.smallestWidth)
                            repository.setTouchSensitivityEnabled(profile.touchSensitivityEnabled)
                            repository.setAutoRotateEnabled(profile.autoRotateEnabled)
                            repository.setScreenTimeout(profile.screenTimeout)
                        }
                    }

                    if (action.changeLockScreenClock) {
                        val key = "lock_screen_custom_clock_face"
                        val clockId = action.lockScreenClockStyle.filter { it.isLetterOrDigit() || it == '_' || it == '-' || it == '.' }
                        val value = "{\"clockId\":\"$clockId\"}"
                        val success =
                            try {
                                android.provider.Settings.Secure.putString(
                                    context.contentResolver,
                                    key,
                                    value,
                                )
                            } catch (e: Exception) {
                                false
                            }
                        if (!success) {
                            val command = "settings put secure $key '$value'"
                            com.sameerasw.essentials.utils.ShellUtils
                                .runCommand(context, command)
                        }
                    }

                    if (action.changeSyncSoundModeWatch) {
                        val prefs =
                            context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
                        prefs
                            .edit()
                            .putBoolean(
                                "watch_sync_sound_mode_enabled",
                                action.syncSoundModeWatchEnabled,
                            ).apply()
                    }
                }

                is Action.FreezeTag -> {
                    val repository =
                        com.sameerasw.essentials.data.repository
                            .SettingsRepository(context)
                    val appTagMap = repository.getFreezeAppTagMap()
                    val selectedTags = action.tagIds.toSet()

                    if (selectedTags.isNotEmpty()) {
                        val matchingPackages =
                            appTagMap
                                .filterValues { tags ->
                                    tags.any { selectedTags.contains(it) }
                                }.keys

                        matchingPackages.forEach { pkg ->
                            if (action.mode == "Freeze") {
                                com.sameerasw.essentials.utils.FreezeManager
                                    .freezeApp(context, pkg)
                            } else {
                                com.sameerasw.essentials.utils.FreezeManager.unfreezeApp(
                                    context,
                                    pkg,
                                )
                            }
                        }
                    }
                }

                is Action.PinApp -> {
                    try {
                        val useActivityTask = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                        val serviceName =
                            if (useActivityTask) "activity_task" else Context.ACTIVITY_SERVICE
                        val stubClassName =
                            if (useActivityTask) "android.app.IActivityTaskManager\$Stub" else "android.app.IActivityManager\$Stub"
                        val interfaceClassName =
                            if (useActivityTask) "android.app.IActivityTaskManager" else "android.app.IActivityManager"

                        val binder = requireNotNull(SystemServiceHelper.getSystemService(serviceName)) { "$serviceName service unavailable" }
                        val stubClass = Class.forName(stubClassName)
                        val interfaceClass = Class.forName(interfaceClassName)

                        val serviceInstance =
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                org.lsposed.hiddenapibypass.HiddenApiBypass.invoke(
                                    stubClass,
                                    null,
                                    "asInterface",
                                    ShizukuBinderWrapper(binder),
                                )
                            } else {
                                val asInterfaceMethod =
                                    stubClass.getMethod("asInterface", android.os.IBinder::class.java)
                                asInterfaceMethod.invoke(null, ShizukuBinderWrapper(binder))
                            }

                        val tasks =
                            if (useActivityTask) {
                                org.lsposed.hiddenapibypass.HiddenApiBypass.invoke(
                                    interfaceClass,
                                    serviceInstance,
                                    "getTasks",
                                    5,
                                    false,
                                    false,
                                    0,
                                ) as List<*>
                            } else {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                    org.lsposed.hiddenapibypass.HiddenApiBypass.invoke(
                                        interfaceClass,
                                        serviceInstance,
                                        "getTasks",
                                        5,
                                        0,
                                    ) as List<*>
                                } else {
                                    val getTasksMethod =
                                        interfaceClass.getMethod(
                                            "getTasks",
                                            Int::class.javaPrimitiveType,
                                            Int::class.javaPrimitiveType,
                                        )
                                    getTasksMethod.invoke(serviceInstance, 5, 0) as List<*>
                                }
                            }

                        var targetTaskId = -1
                        for (task in tasks) {
                            val taskInfo = task as? ActivityManager.RunningTaskInfo ?: continue
                            val topActivity = taskInfo.topActivity
                            if (topActivity != null && topActivity.packageName != context.packageName) {
                                targetTaskId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) taskInfo.taskId else @Suppress("DEPRECATION") taskInfo.id
                                break
                            }
                        }

                        if (targetTaskId == -1 && tasks.isNotEmpty()) {
                            val firstTask = tasks.firstOrNull() as? ActivityManager.RunningTaskInfo
                            if (firstTask != null) {
                                targetTaskId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) firstTask.taskId else @Suppress("DEPRECATION") firstTask.id
                            }
                        }

                        if (targetTaskId != -1) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                org.lsposed.hiddenapibypass.HiddenApiBypass.invoke(
                                    interfaceClass,
                                    serviceInstance,
                                    "startSystemLockTaskMode",
                                    targetTaskId,
                                )
                            } else {
                                val startLockTaskMethod =
                                    interfaceClass.getMethod(
                                        "startSystemLockTaskMode",
                                        Int::class.javaPrimitiveType,
                                    )
                                startLockTaskMethod.invoke(serviceInstance, targetTaskId)
                            }
                        } else {
                            Toast
                                .makeText(
                                    context,
                                    context.getString(R.string.diy_no_foreground_task),
                                    Toast.LENGTH_SHORT,
                                ).show()
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        Toast
                            .makeText(
                                context,
                                context.getString(R.string.diy_pin_app_failed, e.message.orEmpty()),
                                Toast.LENGTH_SHORT,
                            ).show()
                    }
                }
                is Action.TurnOnBluetooth -> setBluetoothEnabled(context, true)
                is Action.TurnOffBluetooth -> setBluetoothEnabled(context, false)
                is Action.ToggleBluetooth ->
                    isBluetoothEnabled(context)?.let { setBluetoothEnabled(context, !it) }
                        ?: showStateUnknown(context, R.string.diy_action_bluetooth_toggle)
                is Action.TurnOnWifi -> setWifiEnabled(context, true)
                is Action.TurnOffWifi -> setWifiEnabled(context, false)
                is Action.ToggleWifi ->
                    isWifiEnabled(context)?.let { setWifiEnabled(context, !it) }
                        ?: showStateUnknown(context, R.string.diy_action_wifi_toggle)
                is Action.TurnOnCellularData -> setCellularDataEnabled(context, true)
                is Action.TurnOffCellularData -> setCellularDataEnabled(context, false)
                is Action.ToggleCellularData ->
                    isCellularDataEnabled(context)?.let { setCellularDataEnabled(context, !it) }
                        ?: showStateUnknown(context, R.string.diy_action_cellular_toggle)
                is Action.TurnOnLocation -> setLocationEnabled(context, true)
                is Action.TurnOffLocation -> setLocationEnabled(context, false)
                is Action.ToggleLocation -> setLocationEnabled(context, !isLocationEnabled(context))
                is Action.TurnOnDarkTheme -> setDarkTheme(context, true)
                is Action.TurnOffDarkTheme -> setDarkTheme(context, false)
                is Action.ToggleDarkTheme -> setDarkTheme(context, !isDarkTheme(context))
                is Action.TurnOnShowTaps -> setShowTaps(context, true)
                is Action.TurnOffShowTaps -> setShowTaps(context, false)
                is Action.ToggleShowTaps -> setShowTaps(context, !isShowTaps(context))
                is Action.TurnOnAutoBrightness -> setAutoBrightnessEnabled(context, true)
                is Action.TurnOffAutoBrightness -> setAutoBrightnessEnabled(context, false)
                is Action.ToggleAutoBrightness -> setAutoBrightnessEnabled(context, !isAutoBrightnessEnabled(context))
                is Action.FreezeApps -> {
                    val failed =
                        action.packageNames.filterNot { pkg ->
                            com.sameerasw.essentials.utils.FreezeManager
                                .freezeApp(context, pkg)
                        }
                    if (failed.isNotEmpty()) error(context.getString(R.string.automation_failed_apps, failed.joinToString()))
                }
                is Action.UnfreezeApps -> {
                    val failed =
                        action.packageNames.filterNot { pkg ->
                            com.sameerasw.essentials.utils.FreezeManager
                                .unfreezeApp(context, pkg)
                        }
                    if (failed.isNotEmpty()) error(context.getString(R.string.automation_failed_apps, failed.joinToString()))
                }

                is Action.Keyboard -> {
                    try {
                        if (PermissionUtils.canWriteSecureSettings(context)) {
                            if (!action.inputMethodId.isNullOrBlank()) {
                                Settings.Secure.putString(
                                    context.contentResolver,
                                    Settings.Secure.DEFAULT_INPUT_METHOD,
                                    action.inputMethodId,
                                )
                            }
                            return@withContext
                        }
                        Toast
                            .makeText(
                                context,
                                R.string.diy_set_keyboard_permission_required,
                                Toast.LENGTH_SHORT,
                            ).show()
                    } catch (e: Exception) {
                        Toast
                            .makeText(
                                context,
                                context.getString(
                                    R.string.diy_set_keyboard_switch_failed,
                                    e.message ?: "",
                                ),
                                Toast.LENGTH_SHORT,
                            ).show()
                    }
                }

                is Action.CustomSettings -> {
                    val resolver = context.contentResolver
                    for (entry in action.entries) {
                        val success =
                            try {
                                when (entry.table) {
                                    Action.SettingsTable.SYSTEM -> Settings.System.putString(resolver, entry.key, entry.value)
                                    Action.SettingsTable.SECURE -> Settings.Secure.putString(resolver, entry.key, entry.value)
                                    Action.SettingsTable.GLOBAL -> Settings.Global.putString(resolver, entry.key, entry.value)
                                }
                            } catch (e: Exception) {
                                false
                            }
                        if (!success) {
                            val tableArg =
                                when (entry.table) {
                                    Action.SettingsTable.SYSTEM -> "system"
                                    Action.SettingsTable.SECURE -> "secure"
                                    Action.SettingsTable.GLOBAL -> "global"
                                }
                            ShellUtils.runCommand(
                                context,
                                "settings put $tableArg ${ShellUtils.quoteArg(entry.key)} ${ShellUtils.quoteArg(entry.value)}",
                                featureName = context.getString(action.title),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun toggleFlashlight(
        context: Context,
        on: Boolean,
    ) {
        val camManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        try {
            val cameraId = camManager.cameraIdList[0]
            camManager.setTorchMode(cameraId, on)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    internal fun isHotspotEnabled(context: Context): Boolean =
        try {
            val wifiManager =
                context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val result =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    org.lsposed.hiddenapibypass.HiddenApiBypass.invoke(
                        WifiManager::class.java,
                        wifiManager,
                        "isWifiApEnabled",
                    )
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager::class.java.getMethod("isWifiApEnabled").invoke(wifiManager)
                }
            result as? Boolean ?: false
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private suspend fun setMode(
        context: Context,
        action: Action.SetMode,
    ) {
        val featureName = context.getString(R.string.diy_action_set_mode)
        if (!ShizukuUtils.isShizukuAvailable()) error(context.getString(R.string.shizuku_not_running_feature_desc, featureName))
        if (!ShizukuUtils.hasPermission()) error(context.getString(R.string.shizuku_permission_missing_feature_desc, featureName))
        val result =
            try {
                withContext(Dispatchers.IO) { ZenModeController.setActive(action.modeId, action.modeName, action.active) }
            } catch (e: Exception) {
                Log.e("CombinedActionExecutor", "Set Mode failed", e)
                error(context.getString(R.string.diy_set_mode_failed, action.modeName, "${e::class.java.simpleName}: ${e.message}"))
            }
        when (result) {
            ZenModeController.Result.DONE -> {}
            ZenModeController.Result.NOT_FOUND -> error(context.getString(R.string.diy_set_mode_not_found, action.modeName))
            ZenModeController.Result.NO_CONDITION -> error(context.getString(R.string.diy_set_mode_no_condition, action.modeName))
        }
    }

    private fun setHotspotEnabled(
        context: Context,
        enabled: Boolean,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && ShellUtils.usesShizukuBinder(context) && ShizukuUtils.hasPermission()) {
            try {
                HotspotController.setEnabled(context, enabled)
                return
            } catch (e: Exception) {
                Log.e("CombinedActionExecutor", "Tethering via Shizuku failed, falling back to shell", e)
            }
        }
        val command = if (enabled) "cmd wifi start-softap" else "cmd wifi stop-softap"
        ShellUtils.runCommand(
            context,
            command,
            featureName = context.getString(if (enabled) R.string.diy_action_hotspot_on else R.string.diy_action_hotspot_off),
        )
    }

    private fun setLowPowerMode(
        context: Context,
        on: Boolean,
    ) {
        val value = if (on) 1 else 0
        try {
            android.provider.Settings.Global
                .putInt(context.contentResolver, "low_power", value)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    internal fun isWifiEnabled(context: Context): Boolean? =
        try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            when (wifiManager.wifiState) {
                WifiManager.WIFI_STATE_ENABLED, WifiManager.WIFI_STATE_ENABLING -> true
                WifiManager.WIFI_STATE_DISABLED, WifiManager.WIFI_STATE_DISABLING -> false
                else -> null
            }
        } catch (_: Exception) {
            null
        }

    internal fun isBluetoothEnabled(context: Context): Boolean? =
        try {
            val adapter = (context.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
            when (adapter?.state) {
                BluetoothAdapter.STATE_ON, BluetoothAdapter.STATE_TURNING_ON -> true
                BluetoothAdapter.STATE_OFF, BluetoothAdapter.STATE_TURNING_OFF -> false
                else -> null
            }
        } catch (_: Exception) {
            null
        }

    private fun setBluetoothEnabled(
        context: Context,
        enabled: Boolean,
    ) {
        val state = if (enabled) "enable" else "disable"
        ShellUtils.runCommand(
            context,
            "cmd bluetooth_manager $state || svc bluetooth $state",
            featureName = context.getString(if (enabled) R.string.diy_action_bluetooth_on else R.string.diy_action_bluetooth_off),
        )
    }

    private fun setWifiEnabled(
        context: Context,
        enabled: Boolean,
    ) {
        val state = if (enabled) "enable" else "disable"
        ShellUtils.runCommand(
            context,
            "svc wifi $state",
            featureName = context.getString(if (enabled) R.string.diy_action_wifi_on else R.string.diy_action_wifi_off),
        )
    }

    @Suppress("MissingPermission")
    internal fun isCellularDataEnabled(context: Context): Boolean? =
        try {
            (context.applicationContext.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager).isDataEnabled
        } catch (_: Exception) {
            readMobileDataSetting(context)
        }

    private fun readMobileDataSetting(context: Context): Boolean? {
        val subId = SubscriptionManager.getDefaultDataSubscriptionId()
        val keys =
            buildList {
                if (subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) add("mobile_data$subId")
                add("mobile_data")
            }
        for (key in keys) {
            val value =
                try {
                    Settings.Global.getInt(context.contentResolver, key, -1)
                } catch (_: Exception) {
                    -1
                }
            if (value == 1) return true
            if (value == 0) return false
        }
        return null
    }

    private fun showStateUnknown(
        context: Context,
        actionTitle: Int,
    ) {
        android.util.Log.w("CombinedActionExecutor", "Could not read current state for ${context.getString(actionTitle)}")
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            Toast
                .makeText(
                    context,
                    context.getString(R.string.diy_action_state_unknown, context.getString(actionTitle)),
                    Toast.LENGTH_SHORT,
                ).show()
        }
    }

    private fun setCellularDataEnabled(
        context: Context,
        enabled: Boolean,
    ) {
        val state = if (enabled) "enable" else "disable"
        ShellUtils.runCommand(
            context,
            "svc data $state",
            featureName = context.getString(if (enabled) R.string.diy_action_cellular_on else R.string.diy_action_cellular_off),
        )
    }

    internal fun isLocationEnabled(context: Context): Boolean =
        context.getSystemService(LocationManager::class.java)?.let { LocationManagerCompat.isLocationEnabled(it) } ?: false

    private fun setLocationEnabled(
        context: Context,
        enabled: Boolean,
    ) {
        ShellUtils.runCommand(
            context,
            "cmd location set-location-enabled $enabled",
            featureName = context.getString(if (enabled) R.string.diy_action_location_on else R.string.diy_action_location_off),
        )
    }

    internal fun isAutoBrightnessEnabled(context: Context): Boolean =
        android.provider.Settings.System.getInt(
            context.contentResolver,
            android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE,
            android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
        ) == android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC

    private fun setAutoBrightnessEnabled(
        context: Context,
        enabled: Boolean,
    ) {
        val value = if (enabled) 1 else 0
        try {
            android.provider.Settings.System.putInt(
                context.contentResolver,
                android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE,
                value,
            )
        } catch (e: Exception) {
            ShellUtils.runCommand(
                context,
                "settings put system screen_brightness_mode $value",
                featureName = context.getString(if (enabled) R.string.diy_action_auto_brightness_on else R.string.diy_action_auto_brightness_off),
            )
        }
    }

    internal fun isDarkTheme(context: Context): Boolean =
        context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES

    private fun setDarkTheme(
        context: Context,
        enabled: Boolean,
    ) {
        ShellUtils.runCommand(
            context,
            "cmd uimode night ${if (enabled) "yes" else "no"}",
            featureName = context.getString(if (enabled) R.string.diy_action_dark_theme_on else R.string.diy_action_dark_theme_off),
        )
    }

    internal fun isShowTaps(context: Context): Boolean =
        Settings.System.getInt(context.contentResolver, "show_touches", 0) == 1

    private fun setShowTaps(
        context: Context,
        enabled: Boolean,
    ) {
        ShellUtils.runCommand(
            context,
            "settings put system show_touches ${if (enabled) 1 else 0}",
            featureName = context.getString(if (enabled) R.string.diy_action_show_taps_on else R.string.diy_action_show_taps_off),
        )
    }

    private fun openNowPlayingApp(context: Context) {
        try {
            val manager =
                context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
            val componentName = ComponentName(context, NotificationListener::class.java)
            val sessions = manager.getActiveSessions(componentName)
            val activeSession =
                sessions
                    .sortedWith(
                        compareByDescending<MediaController> {
                            val state = it.playbackState?.state
                            state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
                        }.thenByDescending {
                            val state = it.playbackState?.state
                            state == PlaybackState.STATE_PAUSED
                        },
                    ).firstOrNull()

            val packageName = activeSession?.packageName
            if (!packageName.isNullOrEmpty()) {
                val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun runExternalApp(
        context: Context,
        action: Action.ExternalApp,
    ) {
        if (!action.isSet) return
        try {
            if (action.mode == Action.ExternalAppMode.BROADCAST) {
                context.sendBroadcast(broadcastIntent(action))
            } else {
                val intent = Intent.parseUri(action.intentUri, Intent.URI_INTENT_SCHEME)
                intent.selector = null
                intent.flags =
                    intent.flags and
                    (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION).inv() or
                    Intent.FLAG_ACTIVITY_NEW_TASK
                context.startActivity(intent)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun broadcastIntent(action: Action.ExternalApp): Intent {
        val intent = Intent(action.broadcastAction).addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
        val packageName = action.packageName
        val className = action.className
        when {
            packageName.isBlank() -> {}
            className.isBlank() -> intent.setPackage(packageName)
            else -> intent.setClassName(packageName, if (className.startsWith(".")) packageName + className else className)
        }
        if (action.data.isNotBlank() || action.mimeType.isNotBlank()) {
            intent.setDataAndType(
                action.data.takeIf { it.isNotBlank() }?.toUri(),
                action.mimeType.takeIf { it.isNotBlank() },
            )
        }
        if (action.category.isNotBlank()) intent.addCategory(action.category)
        action.extras.filter { it.key.isNotBlank() }.forEach { extra ->
            when (val value = extra.typedValue) {
                is String -> intent.putExtra(extra.key, value)
                is Boolean -> intent.putExtra(extra.key, value)
                is Int -> intent.putExtra(extra.key, value)
                is Long -> intent.putExtra(extra.key, value)
                is Float -> intent.putExtra(extra.key, value)
                is Uri -> intent.putExtra(extra.key, value)
            }
        }
        return intent
    }

    private fun openActivity(
        context: Context,
        action: Action.OpenActivity,
    ) {
        val identifier = Regex("[A-Za-z0-9_.$]+")
        if (!identifier.matches(action.packageName) || !identifier.matches(action.className)) return
        val component = ComponentName(action.packageName, action.className)
        // Single quotes keep the shell from expanding the $ in nested class names
        val startCommand = "am start -n '${component.flattenToShortString()}'"
        if (action.requiresRoot) {
            if (ShellUtils.isRootEnabled(context)) {
                ShellUtils.runCommand(context, startCommand, featureName = context.getString(action.title))
            } else {
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(context, R.string.activity_picker_root_required_toast, Toast.LENGTH_SHORT).show()
                }
            }
            return
        }
        try {
            context.startActivity(Intent().setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            // Exported activities can still require a permission we lack
            if (ShellUtils.isRootEnabled(context)) {
                ShellUtils.runCommand(context, startCommand)
            } else {
                e.printStackTrace()
            }
        }
    }

    // Same scanner System UI uses for its lock screen and Quick Settings QR shortcuts
    private fun openQrScanner(context: Context) {
        val configId =
            Resources
                .getSystem()
                .getIdentifier("config_defaultQrCodeComponent", "string", "android")
        val component =
            if (configId != 0) {
                Resources
                    .getSystem()
                    .getString(configId)
                    .takeIf { it.isNotBlank() }
                    ?.let { ComponentName.unflattenFromString(it) }
            } else {
                null
            }
        // Google's platform scanner closes itself for ordinary app callers, so start it as the shell user
        if (component != null && ShellUtils.isAvailable(context) && ShellUtils.hasPermission(context)) {
            ShellUtils.runCommand(
                context,
                "am start -n ${component.flattenToShortString()}",
                featureName = context.getString(Action.OpenQrScanner.title),
            )
            return
        }
        val intent =
            if (component != null) {
                Intent().setComponent(component)
            } else {
                Intent("com.google.android.gms.mlkit_barcode_ui.SCAN_QR_CODE")
            }
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
