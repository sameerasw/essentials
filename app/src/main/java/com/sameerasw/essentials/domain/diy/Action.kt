/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Models & Registries
 * File: Action.kt
 * Description: Domain model and business logic entry for Action.kt.
 */

package com.sameerasw.essentials.domain.diy

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import androidx.annotation.StringRes
import androidx.core.net.toUri
import com.google.gson.annotations.SerializedName
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.HapticFeedbackType
import com.sameerasw.essentials.domain.ScreenOffMethod
import com.sameerasw.essentials.domain.model.ActivityIconSource
import com.sameerasw.essentials.domain.model.HilightEffect
import com.sameerasw.essentials.domain.model.HilightPattern
import com.sameerasw.essentials.domain.model.NotificationLightingColorMode
import com.sameerasw.essentials.domain.model.NotificationLightingSide
import com.sameerasw.essentials.domain.model.NotificationLightingStyle
import com.sameerasw.essentials.utils.battery.ChargingMode

@Keep
sealed interface Action {
    @get:StringRes
    val title: Int

    @get:DrawableRes
    val icon: Int
    val permissions: List<String>
        get() = emptyList()
    val isConfigurable: Boolean
        get() = false

    @Keep
    data object HapticVibration : Action {
        override val title: Int = R.string.diy_action_haptic
        override val icon: Int = R.drawable.rounded_mobile_vibrate_24
    }

    @Keep
    data class Hilight(
        @SerializedName("pattern") val pattern: HilightPattern = HilightPattern.GLOW,
        @SerializedName("color") val color: Int = HilightEffect.DEFAULT_COLOR,
        @SerializedName("durationMs") val durationMs: Long = HilightEffect.DEFAULT_DURATION_MS,
        @SerializedName("brightness") val brightness: Int = 100,
        @SerializedName("repeats") val repeats: Int = 0,
    ) : Action {
        override val title: Int get() = R.string.diy_action_hilight
        override val icon: Int get() = R.drawable.rounded_auto_awesome_24
        override val isConfigurable: Boolean get() = true
        override val permissions: List<String> get() = listOf("SHIZUKU")

        // Gson sets an unknown pattern name to null despite the non-null type
        @Suppress("USELESS_ELVIS")
        fun toEffect() = HilightEffect(pattern ?: HilightPattern.GLOW, color, durationMs, brightness, repeats)
    }

    @Keep
    data object TurnOnFlashlight : Action {
        override val title: Int = R.string.diy_action_flashlight_on
        override val icon: Int = R.drawable.round_flashlight_on_24
    }

    @Keep
    data object TurnOffFlashlight : Action {
        override val title: Int = R.string.diy_action_flashlight_off
        override val icon: Int = R.drawable.rounded_flashlight_on_24
    }

    @Keep
    data object ToggleFlashlight : Action {
        override val title: Int = R.string.diy_action_flashlight_toggle
        override val icon: Int = R.drawable.rounded_flashlight_on_24
    }

    @Keep
    enum class WallpaperTarget {
        @SerializedName("HOME")
        HOME,

        @SerializedName("LOCK")
        LOCK,

        @SerializedName("BOTH")
        BOTH,
    }

    @Keep
    data class SetWallpaper(
        @SerializedName("path") val path: String = "",
        @SerializedName("target") val target: WallpaperTarget = WallpaperTarget.BOTH,
    ) : Action {
        override val title: Int get() = R.string.label_wallpaper_apply
        override val icon: Int get() = R.drawable.rounded_image_24
        override val isConfigurable: Boolean get() = true

        // Gson leaves null behind for an unknown value despite the non-null type
        @Suppress("USELESS_ELVIS")
        val safeTarget: WallpaperTarget get() = target ?: WallpaperTarget.BOTH
    }

    @Keep
    data class DimWallpaper(
        @SerializedName("dimAmount") val dimAmount: Float = 0f,
    ) : Action {
        override val title: Int get() = R.string.diy_action_dim_wallpaper
        override val icon: Int get() = R.drawable.rounded_mobile_screensaver_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
        override val isConfigurable: Boolean = true
    }

    @Keep
    data class DeviceEffects(
        @SerializedName("enabled") val enabled: Boolean = true,
        @SerializedName("grayscale") val grayscale: Boolean = false,
        @SerializedName("suppressAmbient") val suppressAmbient: Boolean = false,
        @SerializedName("dimWallpaper") val dimWallpaper: Boolean = false,
        @SerializedName("nightMode") val nightMode: Boolean = false,
    ) : Action {
        override val title: Int get() = R.string.diy_action_device_effects
        override val icon: Int get() = R.drawable.rounded_bed_24
        override val permissions: List<String> = listOf("NOTIFICATION_POLICY")
        override val isConfigurable: Boolean = true
    }

    @Keep
    enum class SoundModeType {
        @SerializedName("SOUND")
        SOUND,

        @SerializedName("VIBRATE")
        VIBRATE,

        @SerializedName("SILENT")
        SILENT,
    }

    @Keep
    data class SoundMode(
        @SerializedName("mode") val mode: SoundModeType = SoundModeType.SOUND,
    ) : Action {
        override val title: Int get() = R.string.diy_action_sound_mode
        override val icon: Int
            get() =
                when (mode) {
                    SoundModeType.SOUND -> R.drawable.rounded_volume_up_24
                    SoundModeType.VIBRATE -> R.drawable.rounded_mobile_vibrate_24
                    SoundModeType.SILENT -> R.drawable.rounded_volume_off_24
                }
        override val permissions: List<String> = listOf("NOTIFICATION_POLICY")
        override val isConfigurable: Boolean = true
    }

    @Keep
    data object TurnOnLowPower : Action {
        override val title: Int = R.string.diy_action_low_power_on
        override val icon: Int = R.drawable.rounded_battery_android_frame_shield_24
    }

    @Keep
    data object TurnOnCaffeinate : Action {
        override val title: Int = R.string.diy_action_caffeinate_on
        override val icon: Int = R.drawable.rounded_coffee_24
    }

    @Keep
    data object TurnOffCaffeinate : Action {
        override val title: Int = R.string.diy_action_caffeinate_off
        override val icon: Int = R.drawable.rounded_coffee_24
    }

    @Keep
    data class Wait(
        @SerializedName("seconds") val seconds: Int = 5,
    ) : Action {
        override val title: Int get() = R.string.diy_action_wait
        override val icon: Int get() = R.drawable.rounded_timer_24
        override val isConfigurable: Boolean get() = true
    }

    @Keep
    data class SendNotification(
        @SerializedName("title") val notificationTitle: String = "",
        @SerializedName("body") val body: String = "",
        @SerializedName("label") val label: String = "",
    ) : Action {
        override val title: Int get() = R.string.diy_action_send_notification
        override val icon: Int get() = R.drawable.rounded_notifications_unread_24
        override val permissions: List<String> get() = listOf("POST_NOTIFICATIONS")
        override val isConfigurable: Boolean get() = true
    }

    @Keep
    data object DismissTriggerNotification : Action {
        override val title: Int = R.string.diy_action_dismiss_notification
        override val icon: Int = R.drawable.rounded_notifications_off_24
        override val permissions: List<String> = listOf("NOTIFICATION_LISTENER")
    }

    @Keep
    data object TurnOffLowPower : Action {
        override val title: Int = R.string.diy_action_low_power_off
        override val icon: Int = R.drawable.rounded_battery_android_frame_shield_24
    }

    @Keep
    data class SetChargingMode(
        @SerializedName("mode") val mode: ChargingMode = ChargingMode.ADAPTIVE,
    ) : Action {
        override val title: Int get() = R.string.diy_action_set_charging_mode
        override val icon: Int
            get() =
                when (mode) {
                    ChargingMode.OFF -> R.drawable.outline_battery_android_frame_bolt_24
                    ChargingMode.ADAPTIVE -> R.drawable.rounded_battery_android_frame_plus_24
                    ChargingMode.LIMITED -> R.drawable.rounded_battery_android_frame_shield_24
                }
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
        override val isConfigurable: Boolean = true
    }

    @Keep
    data class ScreenOff(
        @SerializedName("method") val method: ScreenOffMethod = ScreenOffMethod.ACCESSIBILITY,
        @SerializedName("haptic") val haptic: HapticFeedbackType = HapticFeedbackType.NONE,
    ) : Action {
        override val title: Int get() = R.string.diy_action_screen_off
        override val icon: Int get() = R.drawable.rounded_mobile_off_24
        override val isConfigurable: Boolean = true
        override val permissions: List<String>
            get() =
                when (method) {
                    ScreenOffMethod.INPUT -> listOf("shizuku", "root")
                    ScreenOffMethod.DEVICE_ADMIN -> listOf("DEVICE_ADMIN")
                    ScreenOffMethod.ACCESSIBILITY -> emptyList()
                }
    }

    @Keep
    data object MediaPlayPause : Action {
        override val title: Int = R.string.diy_action_media_play_pause
        override val icon: Int = R.drawable.round_play_arrow_24
    }

    @Keep
    data object MediaNext : Action {
        override val title: Int = R.string.diy_action_media_next
        override val icon: Int = R.drawable.rounded_skip_next_24
    }

    @Keep
    data object MediaPrevious : Action {
        override val title: Int = R.string.diy_action_media_previous
        override val icon: Int = R.drawable.rounded_skip_previous_24
    }

    @Keep
    data object AIAssistant : Action {
        override val title: Int = R.string.diy_action_ai_assistant
        override val icon: Int = R.drawable.google
    }

    @Keep
    data object TakeScreenshot : Action {
        override val title: Int = R.string.diy_action_take_screenshot
        override val icon: Int = R.drawable.rounded_screenshot_region_24
        override val permissions: List<String> = listOf("accessibility")
    }

    @Keep
    data object ToggleMediaVolume : Action {
        override val title: Int = R.string.diy_action_toggle_media_volume
        override val icon: Int = R.drawable.rounded_mobile_sound_24
    }

    @Keep
    data object OpenVolumePanel : Action {
        override val title: Int = R.string.diy_action_open_volume_panel
        override val icon: Int = R.drawable.rounded_volume_up_24
    }

    @Keep
    data object CycleSoundModes : Action {
        override val title: Int = R.string.diy_action_cycle_sound_modes
        override val icon: Int = R.drawable.rounded_volume_up_24
        override val permissions: List<String> = listOf("NOTIFICATION_POLICY")
    }

    @Keep
    data object ToggleMute : Action {
        override val title: Int = R.string.diy_action_toggle_mute
        override val icon: Int = R.drawable.rounded_volume_off_24
        override val permissions: List<String> = listOf("NOTIFICATION_POLICY")
    }

    @Keep
    data object ToggleDoNotDisturb : Action {
        override val title: Int = R.string.diy_action_toggle_dnd
        override val icon: Int = R.drawable.rounded_do_not_disturb_on_24
        override val permissions: List<String> = listOf("NOTIFICATION_POLICY")
    }

    @Keep
    data class SetMode(
        @SerializedName("modeId") val modeId: String = "",
        @SerializedName("modeName") val modeName: String = "",
        @SerializedName("active") val active: Boolean = true,
    ) : Action {
        override val title: Int get() = R.string.diy_action_set_mode
        override val icon: Int get() = R.drawable.rounded_do_not_disturb_on_24
        override val permissions: List<String> get() = listOf("SHIZUKU")
        override val isConfigurable: Boolean get() = true
    }

    // Fired by the automation modules for mode conditions; never offered in the action picker
    @Keep
    data class ModeConditionChanged(
        @SerializedName("modeId") val modeId: String = "",
        @SerializedName("conditionKey") val conditionKey: String = "",
        @SerializedName("active") val active: Boolean = false,
    ) : Action {
        override val title: Int get() = R.string.tab_modes
        override val icon: Int get() = R.drawable.rounded_photo_filter_24
    }

    @Keep
    data object OpenCamera : Action {
        override val title: Int = R.string.diy_action_open_camera
        override val icon: Int = R.drawable.rounded_photo_camera_24
    }

    @Keep
    data object OpenQrScanner : Action {
        override val title: Int = R.string.diy_action_open_qr_scanner
        override val icon: Int = R.drawable.rounded_qr_code_24
        override val permissions: List<String> = listOf("SHIZUKU")
    }

    @Keep
    data object OpenVideoCamera : Action {
        override val title: Int = R.string.diy_action_open_video_camera
        override val icon: Int = R.drawable.rounded_videocam_24
    }

    @Keep
    data object ToggleVibrate : Action {
        override val title: Int = R.string.diy_action_toggle_vibrate
        override val icon: Int = R.drawable.rounded_mobile_vibrate_24
        override val permissions: List<String> = listOf("NOTIFICATION_POLICY")
    }

    @Keep
    data object LikeCurrentSong : Action {
        override val title: Int = R.string.diy_action_like_current_song
        override val icon: Int = R.drawable.rounded_favorite_24
    }

    @Keep
    data object OpenNowPlayingApp : Action {
        override val title: Int = R.string.diy_action_open_now_playing_app
        override val icon: Int = R.drawable.rounded_motion_play_24
        override val permissions: List<String> = listOf("NOTIFICATION_LISTENER")
    }

    @Keep
    enum class VolumeChannel {
        @SerializedName("MUSIC")
        MUSIC,

        @SerializedName("RING")
        RING,

        @SerializedName("ALARM")
        ALARM,

        @SerializedName("CALL")
        CALL,

        @SerializedName("NOTIFICATION")
        NOTIFICATION,

        @SerializedName("SYSTEM")
        SYSTEM,
    }

    @Keep
    data class SetVolume(
        @SerializedName("channel") val channel: VolumeChannel = VolumeChannel.MUSIC,
        @SerializedName("level") val level: Int = 50,
    ) : Action {
        override val title: Int get() = R.string.diy_action_set_volume
        override val icon: Int
            get() =
                when (channel) {
                    VolumeChannel.MUSIC -> R.drawable.rounded_music_note_24
                    VolumeChannel.RING -> R.drawable.rounded_ring_volume_24
                    VolumeChannel.ALARM -> R.drawable.rounded_alarm_24
                    VolumeChannel.CALL -> R.drawable.rounded_call_24
                    VolumeChannel.NOTIFICATION -> R.drawable.rounded_notifications_unread_24
                    VolumeChannel.SYSTEM -> R.drawable.rounded_android_24
                }
        override val isConfigurable: Boolean = true
    }

    enum class CircleToSearchMethod { ACCESSIBILITY, SHIZUKU }

    @Keep
    data class CircleToSearch(
        @SerializedName("method") val method: CircleToSearchMethod = CircleToSearchMethod.ACCESSIBILITY,
    ) : Action {
        override val title: Int get() = R.string.diy_action_circle_to_search
        override val icon: Int get() = R.drawable.rounded_search_24
        override val permissions: List<String> get() =
            if (method == CircleToSearchMethod.SHIZUKU) listOf("shizuku", "root") else listOf("ACCESSIBILITY")
    }

    @Keep
    data object PinApp : Action {
        override val title: Int = R.string.diy_action_pin_app
        override val icon: Int = R.drawable.rounded_shield_lock_24
        override val permissions: List<String> = listOf("shizuku", "root")
    }

    @Keep
    data object ClearRecents : Action {
        override val title: Int = R.string.diy_action_clear_recents
        override val icon: Int = R.drawable.rounded_cleaning_services_24
        override val permissions: List<String> = listOf("shizuku", "root")
    }

    @Keep
    data object SplitScreen : Action {
        override val title: Int = R.string.diy_action_split_screen
        override val icon: Int = R.drawable.rounded_splitscreen_24
        override val permissions: List<String> = listOf("shizuku", "root")
    }

    @Keep
    data object BubbleForegroundApp : Action {
        override val title: Int = R.string.diy_action_bubble_foreground_app
        override val icon: Int = R.drawable.rounded_bubble_24
        override val permissions: List<String> = listOf("shizuku", "root")
    }

    @Keep
    data object EssentialSearch : Action {
        override val title: Int = R.string.essential_search_label
        override val icon: Int = R.drawable.rounded_search_24
    }

    @Keep
    data class SometimesEssentials(
        @SerializedName("changeNotificationLighting") val changeNotificationLighting: Boolean = false,
        @SerializedName("notificationLightingEnabled") val notificationLightingEnabled: Boolean = true,
        @SerializedName("changeFlashlightPulse") val changeFlashlightPulse: Boolean = false,
        @SerializedName("flashlightPulseEnabled") val flashlightPulseEnabled: Boolean = true,
        @SerializedName("changeBatteryNotification") val changeBatteryNotification: Boolean = false,
        @SerializedName("batteryNotificationEnabled") val batteryNotificationEnabled: Boolean = true,
        @SerializedName("changeEssentialsOnDisplay") val changeEssentialsOnDisplay: Boolean = false,
        @SerializedName("essentialsOnDisplayMode") val essentialsOnDisplayMode: String = "On", // "Off", "On", "Docked"
        @SerializedName("changeAlwaysOnDisplay") val changeAlwaysOnDisplay: Boolean = false,
        @SerializedName("alwaysOnDisplayMode") val alwaysOnDisplayMode: String = "On", // "Off", "Dynamic", "On"
        @SerializedName("changeGloveMode") val changeGloveMode: Boolean = false,
        @SerializedName("gloveModeEnabled") val gloveModeEnabled: Boolean = true,
        @SerializedName("changeLockScreenClock") val changeLockScreenClock: Boolean = false,
        @SerializedName("lockScreenClockStyle") val lockScreenClockStyle: String = "DEFAULT",
        @SerializedName("changeSyncSoundModeWatch") val changeSyncSoundModeWatch: Boolean = false,
        @SerializedName("syncSoundModeWatchEnabled") val syncSoundModeWatchEnabled: Boolean = true,
        @SerializedName("changeSmartPixels") val changeSmartPixels: Boolean = false,
        @SerializedName("smartPixelsEnabled") val smartPixelsEnabled: Boolean = true,
    ) : Action {
        override val title: Int get() = R.string.diy_action_sometimes_essentials
        override val icon: Int get() = R.drawable.rounded_settings_24
        override val isConfigurable: Boolean = true
        override val permissions: List<String>
            get() {
                val perms = mutableListOf<String>()
                if (changeNotificationLighting ||
                    changeEssentialsOnDisplay ||
                    changeAlwaysOnDisplay ||
                    changeLockScreenClock ||
                    changeGloveMode
                ) {
                    perms.add("write_secure_settings")
                }
                if (changeSmartPixels) {
                    perms.add("accessibility")
                }
                return perms
            }
    }

    @Keep
    data class TriggerNotificationLighting(
        @SerializedName("style") val style: NotificationLightingStyle = NotificationLightingStyle.STROKE,
        @SerializedName("colorMode") val colorMode: NotificationLightingColorMode = NotificationLightingColorMode.SYSTEM,
        @SerializedName("customColor") val customColor: Int = 0xFF6200EE.toInt(),
        @SerializedName("pulseCount") val pulseCount: Int = 1,
        @SerializedName("pulseDuration") val pulseDuration: Long = 3000L,
        @SerializedName("glowSides") val glowSides: Set<NotificationLightingSide> =
            setOf(NotificationLightingSide.LEFT, NotificationLightingSide.RIGHT),
        @SerializedName("systemMode") val systemMode: Int = 0,
    ) : Action {
        override val title: Int get() = R.string.diy_action_notification_lighting
        override val icon: Int get() = R.drawable.rounded_magnify_fullscreen_24
        override val isConfigurable: Boolean = true
        override val permissions: List<String>
            get() =
                if (style == NotificationLightingStyle.SYSTEM) {
                    listOf("SHIZUKU", "ROOT")
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    listOf("DRAW_OVERLAYS", "ACCESSIBILITY")
                } else {
                    listOf("DRAW_OVERLAYS")
                }
    }

    @Keep
    data class OpenApp(
        @SerializedName("packageName") val packageName: String = "",
    ) : Action {
        override val title: Int get() = R.string.diy_action_open_app
        override val icon: Int get() = R.drawable.rounded_open_in_new_24
        override val isConfigurable: Boolean = true
    }

    @Keep
    data class OpenActivity(
        @SerializedName("packageName") val packageName: String = "",
        @SerializedName("className") val className: String = "",
        @SerializedName("label") val label: String = "",
        @SerializedName("requiresRoot") val requiresRoot: Boolean = false,
        @SerializedName("iconSource") val iconSource: ActivityIconSource = ActivityIconSource.ACTIVITY,
        @SerializedName("customIconPath") val customIconPath: String = "",
    ) : Action {
        override val title: Int get() = R.string.diy_action_open_activity
        override val icon: Int get() = R.drawable.rounded_app_registration_24
        override val isConfigurable: Boolean get() = true

        // Shizuku's shell user is refused for other apps' non-exported activities, root is not
        override val permissions: List<String> get() = if (requiresRoot) listOf("ROOT") else emptyList()
    }

    @Keep
    enum class ExternalAppMode {
        @SerializedName("SHORTCUT")
        SHORTCUT,

        @SerializedName("BROADCAST")
        BROADCAST,
    }

    @Keep
    enum class ExtraType {
        @SerializedName("STRING")
        STRING,

        @SerializedName("BOOLEAN")
        BOOLEAN,

        @SerializedName("INT")
        INT,

        @SerializedName("LONG")
        LONG,

        @SerializedName("FLOAT")
        FLOAT,

        @SerializedName("URI")
        URI,
    }

    @Keep
    data class BroadcastExtra(
        @SerializedName("key") val key: String = "",
        @SerializedName("value") val value: String = "",
        @SerializedName("type") val type: ExtraType = ExtraType.STRING,
    ) {
        val typedValue: Any?
            get() =
                when (type) {
                    ExtraType.STRING -> value
                    ExtraType.BOOLEAN -> value.toBooleanStrictOrNull()
                    ExtraType.INT -> value.trim().toIntOrNull()
                    ExtraType.LONG -> value.trim().toLongOrNull()
                    ExtraType.FLOAT -> value.trim().toFloatOrNull()
                    ExtraType.URI -> value.trim().takeIf { it.isNotEmpty() }?.toUri()
                }
    }

    @Keep
    data class ExternalApp(
        @SerializedName("mode") val mode: ExternalAppMode = ExternalAppMode.SHORTCUT,
        @SerializedName("label") val label: String = "",
        @SerializedName("packageName") val packageName: String = "",
        @SerializedName("intentUri") val intentUri: String = "",
        @SerializedName("broadcastAction") val broadcastAction: String = "",
        @SerializedName("className") val className: String = "",
        @SerializedName("data") val data: String = "",
        @SerializedName("mimeType") val mimeType: String = "",
        @SerializedName("category") val category: String = "",
        @SerializedName("extras") val extras: List<BroadcastExtra> = emptyList(),
    ) : Action {
        override val title: Int get() = R.string.diy_action_external_app
        override val icon: Int get() = R.drawable.rounded_open_in_new_24
        override val isConfigurable: Boolean get() = true

        val isSet: Boolean
            get() = if (mode == ExternalAppMode.BROADCAST) broadcastAction.isNotBlank() else intentUri.isNotBlank()

        val displayName: String
            get() = if (mode == ExternalAppMode.BROADCAST) broadcastAction else label
    }

    @Keep
    data object TurnOnHotspot : Action {
        override val title: Int = R.string.diy_action_hotspot_on
        override val icon: Int = R.drawable.rounded_wifi_tethering_24
        override val permissions: List<String> = listOf("shizuku", "root")
    }

    @Keep
    data object TurnOffHotspot : Action {
        override val title: Int = R.string.diy_action_hotspot_off
        override val icon: Int = R.drawable.rounded_wifi_tethering_24
        override val permissions: List<String> = listOf("shizuku", "root")
    }

    @Keep
    data object TurnOffBackGesture : Action {
        override val title: Int = R.string.diy_action_back_gesture_off
        override val icon: Int = R.drawable.rounded_arrow_back_24
        override val permissions: List<String> = listOf("SHIZUKU")
    }

    @Keep
    data object TurnOnBackGesture : Action {
        override val title: Int = R.string.diy_action_back_gesture_on
        override val icon: Int = R.drawable.rounded_arrow_back_24
        override val permissions: List<String> = listOf("SHIZUKU")
    }

    @Keep
    data object TurnOnDuo : Action {
        override val title: Int = R.string.diy_action_duo_turnon
        override val icon: Int = R.drawable.rounded_motion_play_24
    }

    @Keep
    data object TurnOffDuo : Action {
        override val title: Int = R.string.diy_action_duo_turnoff
        override val icon: Int = R.drawable.rounded_motion_play_24
    }

    @Keep
    data object ToggleDuo : Action {
        override val title: Int = R.string.diy_action_duo_toggle
        override val icon: Int = R.drawable.rounded_motion_play_24
    }

    @Keep
    data object TurnOnIsland : Action {
        override val title: Int = R.string.diy_action_island_turnon
        override val icon: Int = R.drawable.rounded_upcoming_24
    }

    @Keep
    data object TurnOffIsland : Action {
        override val title: Int = R.string.diy_action_island_turnoff
        override val icon: Int = R.drawable.rounded_upcoming_24
    }

    @Keep
    data object ToggleIsland : Action {
        override val title: Int = R.string.diy_action_island_toggle
        override val icon: Int = R.drawable.rounded_upcoming_24
    }

    @Keep
    data object TurnOnStatusGlance : Action {
        override val title: Int = R.string.diy_action_statusglance_turnon
        override val icon: Int = R.drawable.rounded_ad_units_24
    }

    @Keep
    data object TurnOffStatusGlance : Action {
        override val title: Int = R.string.diy_action_statusglance_turnoff
        override val icon: Int = R.drawable.rounded_ad_units_24
    }

    @Keep
    data object ToggleStatusGlance : Action {
        override val title: Int = R.string.diy_action_statusglance_toggle
        override val icon: Int = R.drawable.rounded_ad_units_24
    }

    @Keep
    enum class OverlayMode {
        @SerializedName("SKIP")
        SKIP,

        @SerializedName("OFF")
        OFF,

        @SerializedName("ON")
        ON,

        @SerializedName("TOGGLE")
        TOGGLE,
    }

    @Keep
    data class OverlayControl(
        @SerializedName("duo") val duo: OverlayMode = OverlayMode.SKIP,
        @SerializedName("island") val island: OverlayMode = OverlayMode.SKIP,
        @SerializedName("statusGlance") val statusGlance: OverlayMode = OverlayMode.SKIP,
    ) : Action {
        override val title: Int get() = R.string.diy_action_overlay_control
        override val icon: Int get() = R.drawable.rounded_upcoming_24
        override val isConfigurable: Boolean = true
    }

    @Keep
    data object ToggleHotspot : Action {
        override val title: Int = R.string.diy_action_hotspot_toggle
        override val icon: Int = R.drawable.rounded_wifi_tethering_24
        override val permissions: List<String> = listOf("shizuku", "root")
    }

    @Keep
    data class FreezeTag(
        @SerializedName("mode") val mode: String = "Freeze", // "Freeze", "Unfreeze"
        @SerializedName("tagIds") val tagIds: List<String> = emptyList(),
    ) : Action {
        override val title: Int get() = R.string.diy_action_freeze_tag
        override val icon: Int get() = R.drawable.rounded_mode_cool_24
        override val isConfigurable: Boolean = true
        override val permissions: List<String> = listOf("shizuku", "root")
    }

    @Keep
    data object TurnOnDarkTheme : Action {
        override val title: Int = R.string.diy_action_dark_theme_on
        override val icon: Int = R.drawable.rounded_dark_mode_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
    }

    @Keep
    data object TurnOffDarkTheme : Action {
        override val title: Int = R.string.diy_action_dark_theme_off
        override val icon: Int = R.drawable.rounded_light_mode_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
    }

    @Keep
    data object ToggleDarkTheme : Action {
        override val title: Int = R.string.diy_action_dark_theme_toggle
        override val icon: Int = R.drawable.rounded_dark_mode_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
    }

    @Keep
    data object TurnOnShowTaps : Action {
        override val title: Int = R.string.diy_action_show_taps_on
        override val icon: Int = R.drawable.rounded_touch_app_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
    }

    @Keep
    data object TurnOffShowTaps : Action {
        override val title: Int = R.string.diy_action_show_taps_off
        override val icon: Int = R.drawable.rounded_touch_app_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
    }

    @Keep
    data object ToggleShowTaps : Action {
        override val title: Int = R.string.diy_action_show_taps_toggle
        override val icon: Int = R.drawable.rounded_touch_app_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
    }

    @Keep
    data object TurnOnBluetooth : Action {
        override val title: Int = R.string.diy_action_bluetooth_on
        override val icon: Int = R.drawable.rounded_bluetooth_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
    }

    @Keep
    data object TurnOffBluetooth : Action {
        override val title: Int = R.string.diy_action_bluetooth_off
        override val icon: Int = R.drawable.rounded_bluetooth_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
    }

    @Keep
    data object ToggleBluetooth : Action {
        override val title: Int = R.string.diy_action_bluetooth_toggle
        override val icon: Int = R.drawable.rounded_bluetooth_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
    }

    @Keep
    data object TurnOnWifi : Action {
        override val title: Int = R.string.diy_action_wifi_on
        override val icon: Int = R.drawable.rounded_android_wifi_4_bar_plus_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
    }

    @Keep
    data object TurnOffWifi : Action {
        override val title: Int = R.string.diy_action_wifi_off
        override val icon: Int = R.drawable.rounded_android_wifi_4_bar_plus_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
    }

    @Keep
    data object ToggleWifi : Action {
        override val title: Int = R.string.diy_action_wifi_toggle
        override val icon: Int = R.drawable.rounded_android_wifi_4_bar_plus_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
    }

    @Keep
    data object TurnOnCellularData : Action {
        override val title: Int = R.string.diy_action_cellular_on
        override val icon: Int = R.drawable.rounded_signal_cellular_alt_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
    }

    @Keep
    data object TurnOffCellularData : Action {
        override val title: Int = R.string.diy_action_cellular_off
        override val icon: Int = R.drawable.rounded_signal_cellular_alt_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
    }

    @Keep
    data object ToggleCellularData : Action {
        override val title: Int = R.string.diy_action_cellular_toggle
        override val icon: Int = R.drawable.rounded_signal_cellular_alt_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
    }

    @Keep
    data object TurnOnLocation : Action {
        override val title: Int = R.string.diy_action_location_on
        override val icon: Int = R.drawable.rounded_location_on_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
    }

    @Keep
    data object TurnOffLocation : Action {
        override val title: Int = R.string.diy_action_location_off
        override val icon: Int = R.drawable.rounded_location_on_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
    }

    @Keep
    data object ToggleLocation : Action {
        override val title: Int = R.string.diy_action_location_toggle
        override val icon: Int = R.drawable.rounded_location_on_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
    }

    @Keep
    data object TurnOnAutoBrightness : Action {
        override val title: Int = R.string.diy_action_auto_brightness_on
        override val icon: Int = R.drawable.rounded_brightness_auto_24
        override val permissions: List<String> = listOf("WRITE_SETTINGS")
    }

    @Keep
    data object TurnOffAutoBrightness : Action {
        override val title: Int = R.string.diy_action_auto_brightness_off
        override val icon: Int = R.drawable.rounded_brightness_auto_24
        override val permissions: List<String> = listOf("WRITE_SETTINGS")
    }

    @Keep
    data object ToggleAutoBrightness : Action {
        override val title: Int = R.string.diy_action_auto_brightness_toggle
        override val icon: Int = R.drawable.rounded_brightness_auto_24
        override val permissions: List<String> = listOf("WRITE_SETTINGS")
    }

    @Keep
    data class FreezeApps(
        @SerializedName("packageNames") val packageNames: List<String> = emptyList(),
    ) : Action {
        override val title: Int get() = R.string.diy_action_freeze_apps
        override val icon: Int get() = R.drawable.rounded_mode_cool_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
        override val isConfigurable: Boolean = true
    }

    @Keep
    data class UnfreezeApps(
        @SerializedName("packageNames") val packageNames: List<String> = emptyList(),
    ) : Action {
        override val title: Int get() = R.string.diy_action_unfreeze_apps
        override val icon: Int get() = R.drawable.rounded_mode_cool_off_24
        override val permissions: List<String> = listOf("SHIZUKU", "ROOT")
        override val isConfigurable: Boolean = true
    }

    @Keep
    data class Keyboard(
        @SerializedName("inputMethodId") val inputMethodId: String? = null,
    ) : Action {
        override val title: Int = R.string.diy_set_keyboard_title
        override val icon: Int = R.drawable.rounded_keyboard_24
        override val permissions: List<String> = listOf("WRITE_SECURE_SETTINGS")
        override val isConfigurable: Boolean = true
    }

    @Keep
    enum class SettingsTable {
        @SerializedName("SYSTEM")
        SYSTEM,

        @SerializedName("SECURE")
        SECURE,

        @SerializedName("GLOBAL")
        GLOBAL,
    }

    @Keep
    data class SettingsEntry(
        @SerializedName("table") val table: SettingsTable = SettingsTable.SYSTEM,
        @SerializedName("key") val key: String = "",
        @SerializedName("value") val value: String = "",
    )

    @Keep
    data class CustomSettings(
        @SerializedName("entries") val entries: List<SettingsEntry> = emptyList(),
    ) : Action {
        override val title: Int get() = R.string.diy_action_custom_settings
        override val icon: Int get() = R.drawable.rounded_settings_24
        override val isConfigurable: Boolean = true
        override val permissions: List<String>
            get() {
                val perms = mutableSetOf<String>()
                for (entry in entries) {
                    when (entry.table) {
                        SettingsTable.SYSTEM -> perms.add("WRITE_SETTINGS")
                        SettingsTable.SECURE -> perms.add("WRITE_SECURE_SETTINGS")
                        SettingsTable.GLOBAL -> perms.add("WRITE_SECURE_SETTINGS")
                    }
                }
                return perms.toList()
            }
    }
}
