/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Data & Repository Layer
 * File: SettingsRepository.kt
 * Description: Data repository and storage component for SettingsRepository.kt.
 */

package com.sameerasw.essentials.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import android.util.Log
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.sameerasw.essentials.bridge.ExternalIsland
import com.sameerasw.essentials.domain.DIYTabs
import com.sameerasw.essentials.domain.HapticFeedbackType
import com.sameerasw.essentials.domain.controller.BackGestureController
import com.sameerasw.essentials.domain.controller.BackGestureStore
import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.diy.ActionGsonAdapter
import com.sameerasw.essentials.domain.model.AppIcon
import com.sameerasw.essentials.domain.model.AppSelection
import com.sameerasw.essentials.domain.model.AppTag
import com.sameerasw.essentials.domain.model.NotificationFilter
import com.sameerasw.essentials.domain.model.BackGestureAppConfig
import com.sameerasw.essentials.domain.model.DnsPreset
import com.sameerasw.essentials.domain.model.HilightEffect
import com.sameerasw.essentials.domain.model.HilightProgressColorMode
import com.sameerasw.essentials.domain.model.NotificationLightingColorMode
import com.sameerasw.essentials.domain.model.NotificationLightingSide
import com.sameerasw.essentials.domain.model.NotificationLightingStyle
import com.sameerasw.essentials.domain.model.NotificationLightingSweepPosition
import com.sameerasw.essentials.domain.model.PowerChoice
import com.sameerasw.essentials.domain.model.RemapSlot
import com.sameerasw.essentials.domain.model.ScaleAnimationsProfile
import com.sameerasw.essentials.domain.model.Snippet
import com.sameerasw.essentials.domain.model.SystemShortcutsState
import com.sameerasw.essentials.domain.model.TrackedRepo
import com.sameerasw.essentials.domain.model.github.GitHubUser
import com.sameerasw.essentials.domain.modes.ModesRepository
import com.sameerasw.essentials.island.model.IslandPriorityEntries
import com.sameerasw.essentials.island.remote.ProviderTrustStore
import com.sameerasw.essentials.ui.core.pickers.NetworkType
import com.sameerasw.essentials.utils.DuoBatteryLevels
import com.sameerasw.essentials.utils.QsTileBackup
import com.sameerasw.essentials.utils.RootUtils
import com.sameerasw.essentials.utils.ShellUtils
import com.sameerasw.essentials.utils.ShizukuUtils
import com.sameerasw.island.bridge.api.IslandBridgeContract
import kotlin.math.abs
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class SettingsRepository(
    private val context: Context,
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = sharedGson

    init {
        if (migrationsDone.compareAndSet(false, true)) {
            migrateUsageAccessKey()
            migrateRemapStringToAction()
            migratePixelSearchbarType()
            migrateDebugUiMarginOverlayReset()
            removeLegacyStatusBarAwareWidth()
            migrateWallpaperAlbumArtFromAod()
        }
    }

    private fun migrateWallpaperAlbumArtFromAod() {
        if (prefs.getBoolean(KEY_WALLPAPER_ALBUM_ART_MIGRATED_V1, false)) return
        val editor = prefs.edit().putBoolean(KEY_WALLPAPER_ALBUM_ART_MIGRATED_V1, true)
        if (!prefs.contains(KEY_WALLPAPER_ALBUM_ART_LOCK)) {
            val wasActive =
                prefs.getBoolean(KEY_AOD_WALLPAPER_SHARE_LOCK, false) &&
                    prefs.getBoolean(KEY_AOD_WALLPAPER_ENABLED, false) &&
                    prefs.getBoolean(KEY_AOD_WALLPAPER_USE_ALBUM_ART, false)
            editor.putBoolean(KEY_WALLPAPER_ALBUM_ART_LOCK, wasActive)
        }
        if (!prefs.contains(KEY_WALLPAPER_MEDIA_EXCLUDED_APPS)) {
            prefs.getString(KEY_AOD_WALLPAPER_MEDIA_EXCLUDED_APPS, null)?.let {
                editor.putString(KEY_WALLPAPER_MEDIA_EXCLUDED_APPS, it)
            }
        }
        editor.remove(KEY_AOD_WALLPAPER_SHARE_LOCK).apply()
    }

    private fun migrateUsageAccessKey() {
        val oldKey = "app_lock_use_usage_access"
        if (prefs.contains(oldKey)) {
            val value = prefs.getBoolean(oldKey, false)
            if (!prefs.contains(KEY_USE_USAGE_ACCESS)) {
                putBoolean(KEY_USE_USAGE_ACCESS, value)
            }
            remove(oldKey)
        }
    }

    private fun migrateRemapStringToAction() {
        if (getBoolean(KEY_BUTTON_REMAP_MIGRATION_DONE)) return

        val remapKeys =
            listOf(
                KEY_BUTTON_REMAP_VOL_UP_ACTION_OFF,
                KEY_BUTTON_REMAP_VOL_DOWN_ACTION_OFF,
                KEY_BUTTON_REMAP_VOL_UP_ACTION_ON,
                KEY_BUTTON_REMAP_VOL_DOWN_ACTION_ON,
            )
        for (key in remapKeys) {
            val raw = prefs.getString(key, null) ?: continue
            if (raw.startsWith("{") || raw.startsWith("[")) continue
            val action: Action? =
                when (raw) {
                    "Toggle flashlight" -> Action.ToggleFlashlight
                    "Media play/pause" -> Action.MediaPlayPause
                    "Media next" -> Action.MediaNext
                    "Media previous" -> Action.MediaPrevious
                    "Toggle vibrate" -> Action.ToggleVibrate
                    "Toggle mute" -> Action.ToggleMute
                    "AI assistant" -> Action.AIAssistant
                    "Take screenshot" -> Action.TakeScreenshot
                    "Cycle sound modes" -> Action.CycleSoundModes
                    "Toggle media volume" -> Action.ToggleMediaVolume
                    "Like current song" -> Action.LikeCurrentSong
                    "Circle to Search" -> Action.CircleToSearch()
                    else -> null
                }
            setRemapAction(key, action)
        }

        putBoolean(KEY_BUTTON_REMAP_MIGRATION_DONE, true)
    }

    private fun removeLegacyStatusBarAwareWidth() {
        val legacyKeys =
            prefs.all.keys.filter {
                it == LEGACY_KEY_ISLAND_STATUSBAR_AWARE_WIDTH ||
                    it.startsWith("$LEGACY_KEY_ISLAND_STATUSBAR_AWARE_WIDTH@") ||
                    it == LEGACY_KEY_ISLAND_STATUSBAR_AWARE_WIDTH_RESET_V1
            }
        if (legacyKeys.isEmpty()) return
        val editor = prefs.edit()
        legacyKeys.forEach { editor.remove(it) }
        editor.apply()
    }

    private fun migrateDebugUiMarginOverlayReset() {
        if (!prefs.getBoolean(KEY_DEBUG_UI_MARGIN_OVERLAY_RESET_V1, false)) {
            prefs.edit()
                .putBoolean(KEY_DEBUG_UI_MARGIN_OVERLAY, false)
                .putBoolean(KEY_DEBUG_UI_MARGIN_OVERLAY_RESET_V1, true)
                .apply()
        }
    }

    private fun migratePixelSearchbarType() {
        if (!prefs.getBoolean(KEY_PIXEL_SEARCHBAR_MIGRATED_V1, false)) {
            putBoolean(KEY_PIXEL_SEARCHBAR_MIGRATED_V1, true)
            val raw = prefs.getString(KEY_PIXEL_SEARCHBAR_TYPE, null)
            if (raw == null || raw == "empty") {
                putString(KEY_PIXEL_SEARCHBAR_TYPE, "searchbar")
            }
        }
    }

    fun getRemapAction(key: String): Action? {
        val json = prefs.getString(key, null) ?: return null
        return try {
            ActionGsonAdapter.fromJson(json)
        } catch (_: Exception) {
            null
        }
    }

    fun setRemapAction(
        key: String,
        action: Action?,
    ) {
        if (action == null) {
            prefs.edit().remove(key).apply()
        } else {
            prefs.edit().putString(key, ActionGsonAdapter.toJson(action)).apply()
        }
    }

    fun getRemapActions(key: String): List<Action> {
        val json = prefs.getString(key, null) ?: return emptyList()
        return if (json.trimStart().startsWith("[")) {
            ActionGsonAdapter.listFromJson(json)
        } else {
            listOfNotNull(ActionGsonAdapter.fromJson(json))
        }
    }

    fun setRemapActions(
        key: String,
        actions: List<Action>,
    ) {
        when (actions.size) {
            0 -> prefs.edit().remove(key).apply()
            1 -> setRemapAction(key, actions.first())
            else -> prefs.edit().putString(key, ActionGsonAdapter.listToJson(actions)).apply()
        }
    }

    fun getPowerChoice(slot: RemapSlot): PowerChoice {
        val defaultChoice = slot.defaultChoice ?: PowerChoice.ASSISTANT
        val key = slot.choicePrefKey ?: return defaultChoice
        val value = prefs.getString(key, null) ?: return defaultChoice
        return try {
            PowerChoice.valueOf(value)
        } catch (_: IllegalArgumentException) {
            defaultChoice
        }
    }

    fun setPowerChoice(
        slot: RemapSlot,
        choice: PowerChoice,
    ) {
        val key = slot.choicePrefKey ?: return
        prefs.edit().putString(key, choice.name).apply()
    }

    companion object {
        private val sharedGson = Gson()
        private val migrationsDone = java.util.concurrent.atomic.AtomicBoolean(false)

        const val PREFS_NAME = "essentials_prefs"

        @Volatile
        private var cachedSnippets: List<Snippet>? = null

        // Keys
        const val KEY_DEBUGGING_TILE_TAP_ACTION = "debugging_tile_tap_action"
        const val KEY_GENAI_AUTOMATION_ENABLED = "genai_automation_enabled"
        const val KEY_SMART_PIXELS_ENABLED = "smart_pixels_enabled"
        const val KEY_SMART_PIXELS_INTENSITY = "smart_pixels_intensity"
        const val KEY_SMART_PIXELS_DISABLE_ON_CAST = "smart_pixels_disable_on_cast"
        const val KEY_DAILY_WALLPAPER_LAST_ID = "daily_wallpaper_last_id"

        const val KEY_DAILY_WALLPAPER_LAST_URL_MOBILE = "daily_wallpaper_last_url_mobile"
        const val KEY_DAILY_WALLPAPER_LAST_URL = "daily_wallpaper_last_url"
        const val KEY_DAILY_WALLPAPER_AUTHOR_NAME = "daily_wallpaper_author_name"
        const val KEY_DAILY_WALLPAPER_AUTHOR_LINK = "daily_wallpaper_author_link"
        const val KEY_DAILY_WALLPAPER_PHOTO_LINK = "daily_wallpaper_photo_link"
        const val KEY_DAILY_WALLPAPER_UPDATED_AT = "daily_wallpaper_updated_at"
        const val KEY_DAILY_WALLPAPER_AUTO_UPDATE = "daily_wallpaper_auto_update"
        const val KEY_DAILY_WALLPAPER_AUTO_UPDATE_TIME = "daily_wallpaper_auto_update_time"
        const val KEY_DAILY_WALLPAPER_SHOW_LAST_TIME = "daily_wallpaper_show_last_time"
        const val KEY_DAILY_WALLPAPER_APPLY_HOME = "daily_wallpaper_apply_home"
        const val KEY_DAILY_WALLPAPER_APPLY_LOCK = "daily_wallpaper_apply_lock"
        const val KEY_DAILY_WALLPAPER_RETRY_COUNT = "daily_wallpaper_retry_count"

        const val KEY_WIDGET_ENABLED = "widget_enabled"
        const val KEY_STATUS_BAR_ICON_CONTROL_ENABLED = "status_bar_icon_control_enabled"
        const val KEY_MAPS_POWER_SAVING_ENABLED = "maps_power_saving_enabled"
        const val KEY_MAPS_DISCOVERED_CHANNELS = "maps_discovered_channels"
        const val KEY_MAPS_DETECTION_CHANNELS = "maps_detection_channels"
        const val KEY_EDGE_LIGHTING_ENABLED = "edge_lighting_enabled"
        const val KEY_HILIGHT_NOTIFICATIONS_ENABLED = "hilight_notifications_enabled"
        const val KEY_HILIGHT_APP_EFFECTS = "hilight_app_effects"
        const val KEY_HILIGHT_ONLY_SCREEN_OFF = "hilight_only_screen_off"
        const val KEY_HILIGHT_COOLDOWN_SECONDS = "hilight_cooldown_seconds"
        const val KEY_HILIGHT_PROGRESS_ENABLED = "hilight_progress_enabled"
        const val KEY_HILIGHT_PROGRESS_COLOR_MODE = "hilight_progress_color_mode"
        const val KEY_HILIGHT_PROGRESS_COLOR = "hilight_progress_color"
        const val KEY_HILIGHT_PROGRESS_DURATION_MS = "hilight_progress_duration_ms"
        const val KEY_HILIGHT_SKIP_DND = "hilight_skip_dnd"
        const val KEY_EDGE_LIGHTING_ONLY_SCREEN_OFF = "edge_lighting_only_screen_off"
        const val KEY_EDGE_LIGHTING_AMBIENT_DISPLAY = "edge_lighting_ambient_display"
        const val KEY_EDGE_LIGHTING_AMBIENT_SHOW_LOCK_SCREEN =
            "edge_lighting_ambient_show_lock_screen"
        const val KEY_EDGE_LIGHTING_SKIP_SILENT = "edge_lighting_skip_silent"
        const val KEY_EDGE_LIGHTING_SKIP_PERSISTENT = "edge_lighting_skip_persistent"
        const val KEY_EDGE_LIGHTING_STYLE = "edge_lighting_style"
        const val KEY_EDGE_LIGHTING_COLOR_MODE = "edge_lighting_color_mode"
        const val KEY_EDGE_LIGHTING_CUSTOM_COLOR = "edge_lighting_custom_color"
        const val KEY_EDGE_LIGHTING_PULSE_COUNT = "edge_lighting_pulse_count"
        const val KEY_EDGE_LIGHTING_PULSE_DURATION = "edge_lighting_pulse_duration"
        const val KEY_EDGE_LIGHTING_INDICATOR_X = "edge_lighting_indicator_x"
        const val KEY_EDGE_LIGHTING_INDICATOR_Y = "edge_lighting_indicator_y"
        const val KEY_EDGE_LIGHTING_INDICATOR_SCALE = "edge_lighting_indicator_scale"
        const val KEY_EDGE_LIGHTING_GLOW_SIDES = "edge_lighting_glow_sides"
        const val KEY_EDGE_LIGHTING_CORNER_RADIUS = "edge_lighting_corner_radius"
        const val KEY_EDGE_LIGHTING_STROKE_THICKNESS = "edge_lighting_stroke_thickness"
        const val KEY_EDGE_LIGHTING_SELECTED_APPS = "edge_lighting_selected_apps"
        const val KEY_EDGE_LIGHTING_SWEEP_POSITION = "edge_lighting_sweep_position"
        const val KEY_EDGE_LIGHTING_SWEEP_THICKNESS = "edge_lighting_sweep_thickness"
        const val KEY_EDGE_LIGHTING_SWEEP_RANDOM_SHAPES = "edge_lighting_sweep_random_shapes"
        const val KEY_EDGE_LIGHTING_SYSTEM_MODE = "edge_lighting_system_mode"
        const val KEY_EDGE_LIGHTING_RIPPLE_SPEED = "edge_lighting_ripple_speed"
        const val KEY_EDGE_LIGHTING_RIPPLE_SPARKLE_COUNT = "edge_lighting_ripple_sparkle_count"
        const val KEY_EDGE_LIGHTING_RIPPLE_SPARKLE_SIZE = "edge_lighting_ripple_sparkle_size"
        const val KEY_EDGE_LIGHTING_RIPPLE_WAVE_SIZE = "edge_lighting_ripple_wave_size"
        const val KEY_EDGE_LIGHTING_RIPPLE_REPEAT_COUNT = "edge_lighting_ripple_repeat_count"
        const val KEY_EDGE_LIGHTING_RIPPLE_SPARKLES_ENABLED = "edge_lighting_ripple_sparkles_enabled"
        const val KEY_EDGE_LIGHTING_RIPPLE_OPACITY = "edge_lighting_ripple_opacity"
        const val KEY_EDGE_LIGHTING_RIPPLE_POSITION = "edge_lighting_ripple_position"
        const val KEY_EDGE_LIGHTING_RIPPLE_POSITION_X = "edge_lighting_ripple_position_x"
        const val KEY_EDGE_LIGHTING_RIPPLE_POSITION_Y = "edge_lighting_ripple_position_y"
        const val KEY_EDGE_LIGHTING_DASH_THICKNESS = "edge_lighting_dash_thickness"
        const val KEY_EDGE_LIGHTING_DASH_LENGTH = "edge_lighting_dash_length"
        const val KEY_EDGE_LIGHTING_DASH_GLOW = "edge_lighting_dash_glow"
        const val KEY_EDGE_LIGHTING_DASH_GLOW_LENGTH = "edge_lighting_dash_glow_length"
        const val KEY_EDGE_LIGHTING_DASH_OVERLAP = "edge_lighting_dash_overlap"
        const val KEY_EDGE_LIGHTING_RIPPLE_OVERLAP = "edge_lighting_ripple_overlap"
        const val KEY_APP_CUSTOM_COLORS = "app_custom_colors"
        const val KEY_LOCK_SCREEN_WALLPAPER_SOURCE = "lock_screen_wallpaper_source"

        const val KEY_CALL_VIBRATIONS_ENABLED = "call_vibrations_enabled"
        const val KEY_LAST_CALL_STATE = "last_call_state"

        const val KEY_BUTTON_REMAP_ENABLED = "button_remap_enabled"
        const val KEY_FLASHLIGHT_VOLUME_TOGGLE_ENABLED =
            "flashlight_volume_toggle_enabled" // Legacy
        const val KEY_BUTTON_REMAP_USE_SHIZUKU = "button_remap_use_shizuku"
        const val KEY_SHIZUKU_DETECTED_DEVICE_PATH = "shizuku_detected_device_path"
        const val KEY_FLASHLIGHT_TRIGGER_BUTTON = "flashlight_trigger_button" // Legacy
        const val KEY_BUTTON_REMAP_VOL_UP_ACTION_OFF = "button_remap_vol_up_action_off"
        const val KEY_BUTTON_REMAP_VOL_UP_ACTION = "button_remap_vol_up_action" // Legacy
        const val KEY_BUTTON_REMAP_VOL_DOWN_ACTION_OFF = "button_remap_vol_down_action_off"
        const val KEY_BUTTON_REMAP_VOL_DOWN_ACTION = "button_remap_vol_down_action" // Legacy
        const val KEY_BUTTON_REMAP_VOL_UP_ACTION_ON = "button_remap_vol_up_action_on"
        const val KEY_BUTTON_REMAP_VOL_DOWN_ACTION_ON = "button_remap_vol_down_action_on"
        const val KEY_BUTTON_REMAP_POWER_HOLD_ACTION_OFF = "button_remap_power_hold_action_off"
        const val KEY_BUTTON_REMAP_POWER_HOLD_ACTION_ON = "button_remap_power_hold_action_on"
        const val KEY_BUTTON_REMAP_POWER_HOLD_CHOICE_OFF = "button_remap_power_hold_choice_off"
        const val KEY_BUTTON_REMAP_POWER_HOLD_CHOICE_ON = "button_remap_power_hold_choice_on"
        const val KEY_BUTTON_REMAP_POWER_OVERRIDDEN = "button_remap_power_overridden"
        const val KEY_BUTTON_REMAP_POWER_ORIGINAL = "button_remap_power_original"
        const val KEY_BUTTON_REMAP_POWER_CAMERA_FLIP = "button_remap_power_camera_flip"
        const val KEY_BUTTON_REMAP_HAPTIC_TYPE = "button_remap_haptic_type"
        const val KEY_FLASHLIGHT_HAPTIC_TYPE = "flashlight_haptic_type" // Legacy
        const val KEY_BUTTON_REMAP_MIGRATION_DONE = "button_remap_action_migration_done"
        const val KEY_BUTTON_REMAP_PAUSE_ON_VOLUME_DIALOG = "button_remap_pause_on_volume_dialog"
        const val KEY_PINNED_ACTION_PREFIX = "pinned_action_"
        const val KEY_LOCKSCREEN_SHORTCUTS_ENABLED = "lockscreen_shortcuts_enabled"
        const val KEY_LOCKSCREEN_SHORTCUT_LEFT_ACTIONS = "lockscreen_shortcut_left_actions"
        const val KEY_LOCKSCREEN_SHORTCUT_RIGHT_ACTIONS = "lockscreen_shortcut_right_actions"
        const val KEY_LOCKSCREEN_SYSTEM_SHORTCUTS_STATE = "lockscreen_system_shortcuts_state"
        const val KEY_VOLUME_STEPS_ENABLED = "volume_steps_enabled"
        const val KEY_VOLUME_STEPS_PER_PRESS = "volume_steps_per_press"
        const val KEY_APP_VOLUME_ENABLED = "app_volume_enabled"
        const val KEY_APP_VOLUME_LEVELS = "app_volume_levels"
        const val KEY_APP_VOLUME_FOCUS_IGNORED = "app_volume_focus_ignored"
        const val KEY_APP_VOLUME_OVERLAY_ENABLED = "app_volume_overlay_enabled"

        const val KEY_DYNAMIC_NIGHT_LIGHT_ENABLED = "dynamic_night_light_enabled"
        const val KEY_DYNAMIC_NIGHT_LIGHT_SELECTED_APPS = "dynamic_night_light_selected_apps"

        const val KEY_SNOOZE_DISCOVERED_CHANNELS = "snooze_discovered_channels"
        const val KEY_SNOOZE_BLOCKED_CHANNELS = "snooze_blocked_channels"
        const val KEY_SNOOZE_HEADS_UP_ENABLED = "snooze_heads_up_enabled"

        const val KEY_FLASHLIGHT_ALWAYS_TURN_OFF_ENABLED = "flashlight_always_turn_off_enabled"
        const val KEY_FLASHLIGHT_FADE_ENABLED = "flashlight_fade_enabled"
        const val KEY_FLASHLIGHT_ADJUST_INTENSITY_ENABLED = "flashlight_adjust_intensity_enabled"
        const val KEY_FLASHLIGHT_GLOBAL_ENABLED = "flashlight_global_enabled"
        const val KEY_FLASHLIGHT_LIVE_UPDATE_ENABLED = "flashlight_live_update_enabled"
        const val KEY_FLASHLIGHT_LAST_INTENSITY = "flashlight_last_intensity"
        const val KEY_FLASHLIGHT_PULSE_ENABLED = "flashlight_pulse_enabled"
        const val KEY_FLASHLIGHT_PULSE_FACEDOWN_ONLY = "flashlight_pulse_facedown_only"
        const val KEY_FLASHLIGHT_PULSE_MAX_INTENSITY = "flashlight_pulse_max_intensity"
        const val KEY_FLASHLIGHT_PULSE_DISABLE_ON_DND = "flashlight_pulse_disable_on_dnd"
        const val KEY_FLASHLIGHT_POCKET_TURN_OFF_ENABLED = "flashlight_pocket_turn_off_enabled"
        const val KEY_FLASHLIGHT_OVERHEAT_PREVENTION_ENABLED =
            "flashlight_overheat_prevention_enabled"

        const val KEY_SCREEN_LOCKED_SECURITY_ENABLED = "screen_locked_security_enabled"
        const val KEY_SCREEN_LOCKED_DISABLE_ON_EXTENDED_UNLOCK = "screen_locked_disable_on_extended_unlock"
        const val KEY_SCREEN_LOCKED_DISABLE_NOTIFICATION_INTERACTIONS =
            "screen_locked_disable_notification_interactions"
        const val KEY_HIDE_SYSTEM_ICONS = "hide_system_icons"
        const val KEY_HIDE_SYSTEM_ICONS_LOCKED_ONLY = "hide_system_icons_locked_only"
        const val KEY_HIDE_CLOCK = "hide_clock"
        const val KEY_HIDE_CLOCK_ON_LAUNCHER = "hide_clock_on_launcher"
        const val KEY_HIDE_NOTIFICATION_ICONS = "hide_notification_icons"
        const val KEY_HIDE_GESTURE_BAR_ENABLED = "hide_gesture_bar_enabled"
        const val KEY_HIDE_GESTURE_BAR_ON_LAUNCHER_ENABLED = "hide_gesture_bar_on_launcher_enabled"
        const val KEY_CIRCLE_TO_SEARCH_GESTURE_ENABLED = "circle_to_search_gesture_enabled"
        const val KEY_CIRCLE_TO_SEARCH_GESTURE_HEIGHT = "circle_to_search_gesture_height"
        const val KEY_CIRCLE_TO_SEARCH_GESTURE_WIDTH = "circle_to_search_gesture_width"
        const val KEY_CIRCLE_TO_SEARCH_PREVIEW_ENABLED = "circle_to_search_preview_enabled"
        const val KEY_CIRCLE_TO_SEARCH_HIDE_ON_SHADE = "circle_to_search_hide_on_shade"
        const val KEY_AUTO_UPDATE_ENABLED = "auto_update_enabled"
        const val KEY_UPDATE_NOTIFICATION_ENABLED = "update_notification_enabled"
        const val KEY_LAST_UPDATE_CHECK_TIME = "last_update_check_time"
        const val KEY_CHECK_PRE_RELEASES_ENABLED = "check_pre_releases_enabled"

        const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
        const val KEY_APP_LOCK_SELECTED_APPS = "app_lock_selected_apps"
        const val KEY_APP_LOCK_AUTO_LOCK_DELAY_INDEX = "app_lock_auto_lock_delay_index"
        const val KEY_BIOMETRICS_ONLY = "biometrics_only"

        const val KEY_CONSCIOUS_GATE_ENABLED = "conscious_gate_enabled"
        const val KEY_CONSCIOUS_GATE_SELECTED_APPS = "conscious_gate_selected_apps"
        const val KEY_CONSCIOUS_GATE_DELAY_SECONDS = "conscious_gate_delay_seconds"
        const val KEY_CONSCIOUS_GATE_REAPPEAR_MINUTES = "conscious_gate_reappear_minutes"
        const val KEY_CONSCIOUS_GATE_FEEL_EVERY_SECOND = "conscious_gate_feel_every_second"
        const val KEY_CONSCIOUS_GATE_TITLE = "conscious_gate_title"
        const val KEY_CONSCIOUS_GATE_MESSAGE = "conscious_gate_message"
        const val KEY_HIDDEN_DEBUGGING_SUPPORT = "hidden_debugging_support"
        const val KEY_SHOW_WHATS_NEW_UNTIL = "show_whats_new_until"
        const val KEY_WHATS_NEW_DEFAULTED_RELEASE = "whats_new_defaulted_release"
        const val KEY_USE_USAGE_ACCESS = "use_usage_access"

        const val KEY_FREEZE_WHEN_LOCKED_ENABLED = "freeze_when_locked_enabled"
        const val KEY_FREEZE_LOCK_DELAY_INDEX = "freeze_lock_delay_index"
        const val KEY_FREEZE_AUTO_EXCLUDED_APPS = "freeze_auto_excluded_apps"
        const val KEY_FREEZE_SELECTED_APPS = "freeze_selected_apps"
        const val KEY_FREEZE_DONT_FREEZE_ACTIVE_APPS = "freeze_dont_freeze_active_apps"
        const val KEY_FREEZE_MODE = "freeze_mode"
        const val KEY_FREEZE_SHOW_IN_LAUNCHER = "freeze_show_in_launcher"
        const val KEY_FREEZE_TAGS = "freeze_tags"
        const val KEY_FREEZE_SORT = "freeze_sort"
        const val KEY_FREEZE_SAVE_LAST_SELECTION = "freeze_save_last_selection"
        const val KEY_FREEZE_SELECTED_TAG = "freeze_selected_tag"
        const val KEY_APP_PICKER_SORT = "app_picker_sort"
        const val KEY_FREEZE_APP_TAG_MAP = "freeze_app_tag_map"
        const val KEY_FREEZE_TAG_COLOR_CODED_ENABLED = "freeze_tag_color_coded_enabled"

        const val KEY_DEVELOPER_MODE_ENABLED = "developer_mode_enabled"
        const val KEY_HAPTIC_FEEDBACK_TYPE = "haptic_feedback_type"
        const val KEY_DEFAULT_TAB = "default_tab"
        const val KEY_TOOLBAR_TABS = "toolbar_tabs"
        const val KEY_TOOLBAR_SHOW_LABELS = "toolbar_show_labels"
        const val KEY_USER_DISPLAY_NAME = "user_display_name"
        const val KEY_APP_ICON = "app_icon_style"
        const val KEY_USE_ROOT = "use_root"
        const val KEY_PRIVILEGED_MODE = "privileged_mode"
        const val KEY_PITCH_BLACK_THEME_ENABLED = "pitch_black_theme_enabled"
        const val KEY_APP_COLOR_SEED = "app_color_seed"
        const val KEY_APP_COLOR_STYLE = "app_color_style"
        const val KEY_APP_COLOR_VARIANT = "app_color_variant"
        const val KEY_USE_SYSTEM_FONT = "use_system_font"
        const val KEY_UI_DESIGN = "ui_design"
        const val KEY_UI_DESIGN_DEFAULTS_APPLIED = "ui_design_defaults_applied"
        const val KEY_ENABLE_UNSUPPORTED_FEATURES = "enable_unsupported_features"
        const val KEY_FORCE_FLASHLIGHT_CONTROLS = "force_flashlight_controls"
        const val KEY_SHOW_LEGACY_FEATURES = "show_legacy_features"

        const val KEY_KEYBOARD_HEIGHT = "keyboard_height"
        const val KEY_TRACKED_REPOS = "tracked_repos"
        const val KEY_KEYBOARD_BOTTOM_PADDING = "keyboard_bottom_padding"
        const val KEY_KEYBOARD_HAPTICS_ENABLED = "keyboard_haptics_enabled"
        const val KEY_KEYBOARD_ROUNDNESS = "keyboard_roundness"
        const val KEY_KEYBOARD_SHAPE = "keyboard_shape" // 0=Round, 1=Flat, 2=Inverse
        const val KEY_KEYBOARD_FUNCTIONS_BOTTOM = "keyboard_functions_bottom"
        const val KEY_KEYBOARD_FUNCTIONS_PADDING = "keyboard_functions_padding"
        const val KEY_KEYBOARD_HAPTIC_STRENGTH = "keyboard_haptic_strength"
        const val KEY_KEYBOARD_ALWAYS_DARK = "keyboard_always_dark"
        const val KEY_KEYBOARD_PITCH_BLACK = "keyboard_pitch_black"
        const val KEY_KEYBOARD_CLIPBOARD_ENABLED = "keyboard_clipboard_enabled"
        const val KEY_KEYBOARD_LONG_PRESS_SYMBOLS = "keyboard_long_press_symbols"
        const val KEY_KEYBOARD_ACCENTED_CHARACTERS = "keyboard_accented_characters"
        const val KEY_TEXT_SNIPPETS_ENABLED = "text_snippets_enabled"
        const val KEY_TEXT_SNIPPETS_PREFIX = "text_snippets_prefix"
        const val KEY_TEXT_SNIPPETS_DATA = "text_snippets_data"

        // Essentials-AirSync Bridge
        const val KEY_AIRSYNC_CONNECTION_ENABLED = "airsync_connection_enabled"
        const val KEY_MAC_BATTERY_LEVEL = "mac_battery_level"
        const val KEY_MAC_BATTERY_IS_CHARGING = "mac_battery_is_charging"
        const val KEY_MAC_BATTERY_LAST_UPDATED = "mac_battery_last_updated"
        const val KEY_AIRSYNC_MAC_CONNECTED = "airsync_mac_connected"

        const val KEY_BLUETOOTH_DEVICES_BATTERY = "bluetooth_devices_battery"
        const val KEY_SHOW_BLUETOOTH_DEVICES = "show_bluetooth_devices"
        const val KEY_BATTERY_SEPARATE_CHANNELS = "battery_separate_channels"
        const val KEY_BATTERY_SHOW_PERCENTAGE = "battery_show_percentage"
        const val KEY_BATTERY_WIDGET_CENTER_ITEMS = "battery_widget_center_items"
        const val KEY_BATTERY_WIDGET_MAX_DEVICES = "battery_widget_max_devices"
        const val KEY_BATTERY_WIDGET_BACKGROUND_ENABLED = "battery_widget_background_enabled"

        const val KEY_PINNED_FEATURES = "pinned_features"
        const val KEY_PINNED_QS_TILES = "pinned_qs_tiles"
        const val KEY_PENDING_QS_TILES = "pending_qs_tiles"
        const val KEY_SECURE_SENSITIVE_TILES = "secure_sensitive_tiles"
        const val KEY_LIKE_SONG_TOAST_ENABLED = "like_song_toast_enabled"
        const val KEY_LIKE_SONG_AOD_OVERLAY_ENABLED = "like_song_aod_overlay_enabled"
        const val KEY_AMBIENT_MUSIC_GLANCE_ENABLED = "ambient_music_glance_enabled"
        const val KEY_AMBIENT_MUSIC_GLANCE_DOCKED_MODE = "ambient_music_glance_docked_mode"
        const val KEY_AMBIENT_MUSIC_GLANCE_RANDOM_SHAPES = "ambient_music_glance_random_shapes"
        const val KEY_AMBIENT_MUSIC_GLANCE_ALBUM_ART_MODE = "ambient_music_glance_album_art_mode"
        const val KEY_AMBIENT_MUSIC_GLANCE_CLOCK_SIZE = "ambient_music_glance_clock_size"
        const val KEY_AMBIENT_MUSIC_GLANCE_CLOCK_WEIGHT = "ambient_music_glance_clock_weight"
        const val KEY_AMBIENT_MUSIC_GLANCE_CLOCK_WIDTH = "ambient_music_glance_clock_width"
        const val KEY_AMBIENT_MUSIC_GLANCE_CLOCK_ROUNDNESS = "ambient_music_glance_clock_roundness"
        const val KEY_AMBIENT_MUSIC_GLANCE_FORCE_FILL_WHILE_CHARGING =
            "ambient_music_glance_force_fill_while_charging"
        const val KEY_AMBIENT_MUSIC_GLANCE_RESPECT_NOTIFICATIONS =
            "ambient_music_glance_respect_notifications"
        const val KEY_CALENDAR_SYNC_ENABLED = "calendar_sync_enabled"
        const val KEY_CALENDAR_SYNC_SELECTED_CALENDARS = "calendar_sync_selected_calendars"
        const val KEY_CALENDAR_SYNC_PERIODIC_ENABLED = "calendar_sync_periodic_enabled"
        const val KEY_REMOTE_LOCK_MODE = "remote_lock_mode" // 0: Screen off, 1: Lock
        const val KEY_LOCATION_REACHED_FULL_SCREEN_ALARM_ENABLED =
            "location_reached_full_screen_alarm_enabled"

        const val KEY_GITHUB_ACCESS_TOKEN = "github_access_token"
        const val KEY_GITHUB_WORKFLOW_TOKEN = "github_workflow_token"
        const val KEY_GITHUB_USER_PROFILE = "github_user_profile"

        const val KEY_FLASHLIGHT_PULSE_SELECTED_APPS = "flashlight_pulse_selected_apps"
        const val KEY_FLASHLIGHT_PULSE_SAME_AS_LIGHTING = "flashlight_pulse_same_as_lighting"

        const val KEY_BATTERY_NOTIFICATION_ENABLED = "battery_notification_enabled"
        const val KEY_USER_DICTIONARY_ENABLED = "user_dictionary_enabled"
        const val KEY_USER_DICT_LAST_UPDATE = "user_dict_last_update"

        const val KEY_FONT_SCALE = "font_scale"
        const val KEY_FONT_WEIGHT = "font_weight"
        const val KEY_ANIMATOR_DURATION_SCALE = "animator_duration_scale"
        const val KEY_TRANSITION_ANIMATION_SCALE = "transition_animation_scale"
        const val KEY_WINDOW_ANIMATION_SCALE = "window_animation_scale"
        const val KEY_SMALLEST_WIDTH = "smallest_width"
        const val KEY_NOTIFICATION_GLANCE_ENABLED = "notification_glance_enabled"
        const val KEY_NOTIFICATION_GLANCE_SAME_AS_LIGHTING = "notification_glance_same_as_lighting"
        const val KEY_NOTIFICATION_GLANCE_SELECTED_APPS = "notification_glance_selected_apps"
        const val KEY_AOD_FORCE_TURN_OFF_ENABLED = "aod_force_turn_off_enabled"
        const val KEY_AOD_WALLPAPER_ENABLED = "aod_wallpaper_enabled"
        const val KEY_AOD_WALLPAPER_OPACITY = "aod_wallpaper_opacity"
        const val KEY_AOD_WALLPAPER_TIMEOUT = "aod_wallpaper_timeout"
        const val KEY_AOD_WALLPAPER_CUSTOM_TIMEOUT = "aod_wallpaper_custom_timeout"
        const val KEY_AOD_WALLPAPER_BLUR = "aod_wallpaper_blur"
        const val KEY_AOD_WALLPAPER_VIGNETTE = "aod_wallpaper_vignette"
        const val KEY_AOD_WALLPAPER_BLACK_THRESHOLD = "aod_wallpaper_black_threshold"
        const val KEY_AOD_WALLPAPER_CUSTOM_IMAGE = "aod_wallpaper_custom_image"
        const val KEY_AOD_WALLPAPER_CUSTOM_IMAGE_VERSION = "aod_wallpaper_custom_image_version"
        const val KEY_AOD_WALLPAPER_COMPAT = "aod_wallpaper_compat_mode"
        const val KEY_AOD_WALLPAPER_USE_ALBUM_ART = "aod_wallpaper_use_album_art"
        const val KEY_AOD_WALLPAPER_DISABLE_ON_DND = "aod_wallpaper_disable_on_dnd"
        const val KEY_AOD_WALLPAPER_KEEP_ON_MEDIA = "aod_wallpaper_keep_on_media"
        private const val KEY_AOD_WALLPAPER_SHARE_LOCK = "aod_wallpaper_share_lock"
        const val KEY_WALLPAPER_ALBUM_ART_LOCK = "wallpaper_album_art_lock"
        const val KEY_WALLPAPER_MEDIA_EXCLUDED_APPS = "wallpaper_media_excluded_apps"
        private const val KEY_WALLPAPER_ALBUM_ART_MIGRATED_V1 = "wallpaper_album_art_migrated_v1"
        const val KEY_AOD_WALLPAPER_USE_DAILY_LIVE = "aod_wallpaper_use_daily_live"
        const val KEY_AOD_WALLPAPER_MEDIA_EXCLUDED_APPS = "aod_wallpaper_media_excluded_apps"
        const val KEY_AOD_WALLPAPER_EXTENDED_MEDIA = "aod_wallpaper_extended_media"
        const val KEY_AOD_WALLPAPER_EXTENDED_APP_ICON = "aod_wallpaper_extended_app_icon"
        const val KEY_AOD_WALLPAPER_EXTENDED_TEXT_SCALE = "aod_wallpaper_extended_text_scale"
        const val KEY_PIXEL_SEARCH_RESULT_APPS = "pixel_search_result_apps"
        const val KEY_PIXEL_SEARCH_RESULT_CONTACTS = "pixel_search_result_contacts"
        const val KEY_PIXEL_SEARCH_RESULT_SETTINGS = "pixel_search_result_settings"
        const val KEY_PIXEL_SEARCH_RESULT_SHORTCUTS = "pixel_search_result_shortcuts"
        const val KEY_PIXEL_SEARCH_RESULT_WEB = "pixel_search_result_web"
        const val KEY_PIXEL_SEARCH_RESULT_MEDIA = "pixel_search_result_media"
        const val KEY_PIXEL_SEARCH_RESULT_FILES = "pixel_search_result_files"
        const val KEY_PIXEL_SEARCH_BUBBLES_WEB = "pixel_search_bubbles_web"
        const val KEY_PIXEL_SEARCH_ENGINE = "pixel_search_engine"
        const val KEY_AUTO_ACCESSIBILITY_ENABLED = "auto_accessibility_enabled"
        const val KEY_USE_BLUR = "use_blur"
        const val KEY_USE_RIPPLE = "use_ripple"
        const val KEY_MOTION_BLUR = "motion_blur"
        const val KEY_MOTION_BLUR_SCALE = "motion_blur_scale"
        const val KEY_MARQUEE_SPEED = "marquee_speed"
        const val KEY_SEASONAL_EFFECTS = "seasonal_effects"
        const val KEY_ONLINE_HELP_MEDIA = "online_help_media"
        const val KEY_SHAKE_FOR_HELP = "shake_for_help"
        const val KEY_SWIPE_TABS = "swipe_tabs"
        const val KEY_SENTRY_REPORT_MODE = "sentry_report_mode"
        const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        const val KEY_PRIVATE_DNS_PRESETS = "private_dns_presets"
        const val KEY_APRIL_FOOLS_SHOWN = "april_fools_shown"
        const val KEY_TOUR_SEEN_STEPS = "tour_seen_steps"
        const val KEY_WHATS_NEW_LAST_SHOWN_COUNTER = "whats_new_last_shown_counter"
        const val KEY_SCALE_ANIMATIONS_MODE = "scale_animations_mode"
        const val KEY_SCALE_ANIMATIONS_DEFAULT_PROFILE = "scale_animations_default_profile"
        const val KEY_SCALE_ANIMATIONS_GLOVE_PROFILE = "scale_animations_glove_profile"
        const val KEY_REFRESH_RATE_MODE = "refresh_rate_mode"
        const val KEY_REFRESH_RATE_FIXED = "refresh_rate_fixed"
        const val KEY_REFRESH_RATE_MIN = "refresh_rate_min"
        const val KEY_REFRESH_RATE_PEAK = "refresh_rate_peak"
        const val KEY_REFRESH_RATE_DEFAULT_PEAK_INFINITY = "refresh_rate_default_peak_infinity"
        const val KEY_LINK_PREVIEW_ENABLED = "link_preview_enabled"
        const val KEY_LINK_PREVIEW_IMAGES_ENABLED = "link_preview_images_enabled"
        const val KEY_LINK_SHORTENER_DEFAULT_PACKAGE = "link_shortener_default_package"

        // Duo
        const val KEY_DUO_ENABLED = "duo_enabled"
        const val KEY_DUO_ISLAND_COMBINED = "duo_island_combined"
        const val KEY_DUO_ISLAND_COMBINED_MODE = "duo_island_combined_mode"
        const val DUO_ISLAND_COMBINED_MODE_SINGLE = "single"
        const val DUO_ISLAND_COMBINED_MODE_DYNAMIC = "dynamic"
        const val KEY_DUO_TAP_FOR_BRIEF = "duo_tap_for_brief"
        const val KEY_DUO_HIDE_ON_SHADE = "duo_hide_on_shade"
        const val KEY_DUO_SHOW_WHEN_ISLAND_DISMISSED = "duo_show_when_island_dismissed"
        const val KEY_DUO_KEEP_IN_FULLSCREEN = "duo_keep_in_fullscreen"
        const val KEY_DUO_DISABLE_INTERACTIONS_IN_FULLSCREEN = "duo_disable_interactions_in_fullscreen"
        const val KEY_DUO_USE_AUTO_DETECT = "duo_use_auto_detect"
        const val KEY_DUO_CAMERA_OFFSET_X = "duo_camera_offset_x"
        const val KEY_DUO_CAMERA_OFFSET_Y = "duo_camera_offset_y"
        const val KEY_DUO_CAMERA_SIZE = "duo_camera_size"
        const val KEY_DUO_ORIENTATION_PROFILES = "duo_orientation_profiles"
        const val KEY_DUO_HIDE_PORTRAIT = "duo_hide_portrait"
        const val KEY_DUO_HIDE_LANDSCAPE = "duo_hide_landscape"
        const val KEY_DUO_KNOWN_DISPLAY_PROFILES = "duo_known_display_profiles"
        const val KEY_DUO_ARC_THICKNESS = "duo_arc_thickness"
        const val KEY_DUO_DOT_SIZE = "duo_dot_size"
        const val KEY_DUO_OUTLINE_ENABLED = "duo_outline_enabled"
        const val KEY_DUO_OUTLINE_THICKNESS = "duo_outline_thickness"
        const val KEY_DUO_OUTLINE_OPACITY = "duo_outline_opacity"
        const val KEY_DUO_SHADOW = "duo_shadow"
        const val KEY_DUO_OUTLINE_COLOR_MODE = "duo_outline_color_mode"
        const val DUO_OUTLINE_AUTO = 0
        const val DUO_OUTLINE_DARK = 1
        const val DUO_OUTLINE_LIGHT = 2
        const val KEY_DUO_RING_RADIUS = "duo_ring_radius"
        const val KEY_DUO_TIME_TEXT_SCALE = "duo_time_text_scale"
        const val KEY_DUO_SHOW_BATTERY = "duo_show_battery"
        const val KEY_DUO_SHOW_BATTERY_PERCENTAGE = "duo_show_battery_percentage"
        const val KEY_DUO_BATTERY_PERCENTAGE_ONLY_COLORED = "duo_battery_percentage_only_colored"
        const val KEY_DUO_BATTERY_CHARGING_COLOR_ENABLED = "duo_battery_charging_color_enabled"
        const val KEY_DUO_BATTERY_CHARGING_COLOR = "duo_battery_charging_color"
        const val KEY_DUO_BATTERY_CHARGING_ANIMATION_LOOP = "duo_battery_charging_animation_loop"
        const val KEY_DUO_BATTERY_POWER_SAVE_COLOR_ENABLED = "duo_battery_power_save_color_enabled"
        const val KEY_DUO_BATTERY_POWER_SAVE_COLOR = "duo_battery_power_save_color"
        const val KEY_DUO_BATTERY_LOW_COLOR_ENABLED = "duo_battery_low_color_enabled"
        const val KEY_DUO_BATTERY_LOW_COLOR = "duo_battery_low_color"
        const val KEY_ISLAND_BATTERY_IDLE_COLOR_ENABLED = "island_battery_idle_color_enabled"
        const val KEY_ISLAND_BATTERY_IDLE_COLOR = "island_battery_idle_color"
        const val KEY_DUO_BATTERY_CRITICAL_COLOR_ENABLED = "duo_battery_critical_color_enabled"
        const val KEY_DUO_BATTERY_CRITICAL_COLOR = "duo_battery_critical_color"
        const val KEY_DUO_BATTERY_LOW_LEVEL = "duo_battery_low_level"
        const val KEY_DUO_BATTERY_CRITICAL_LEVEL = "duo_battery_critical_level"
        const val KEY_DUO_SHOW_NETWORKS = "duo_show_networks"
        const val KEY_DUO_DIFFERENTIATE_WIFI = "duo_differentiate_wifi"
        const val KEY_DUO_SHOW_TIME = "duo_show_time"
        const val KEY_DUO_HIDE_TIME_ON_LAUNCHER = "duo_hide_time_on_launcher"
        const val KEY_DUO_SHOW_MEDIA = "duo_show_media"
        const val KEY_DUO_ROTATE_ALBUM_ART = "duo_rotate_album_art"
        const val KEY_DUO_SHOW_PROGRESS = "duo_show_progress"
        const val KEY_DUO_SHOW_FLASHLIGHT = "duo_show_flashlight"
        const val KEY_DUO_HIDE_WHEN_SCREEN_OFF = "duo_hide_when_screen_off"
        const val KEY_DUO_HIDE_WHEN_SCREEN_OFF_ONLY_IDLE = "duo_hide_when_screen_off_only_idle"
        const val KEY_DUO_HIDE_WHEN_LOCKED = "duo_hide_when_locked"
        const val KEY_DUO_USE_MATERIAL_YOU = "duo_use_material_you"
        const val KEY_DUO_MATCH_ISLAND_COLORS = "duo_match_island_colors"
        const val KEY_DUO_ADAPTIVE_CONTRAST = "duo_adaptive_contrast"
        const val KEY_DUO_CUSTOM_COLOR = "duo_custom_color"
        const val KEY_DUO_TAP_ACTION = "duo_tap_action"
        const val KEY_DUO_DOUBLE_TAP_ACTION = "duo_double_tap_action"
        const val KEY_DUO_LONG_PRESS_ACTION = "duo_long_press_action"
        const val KEY_DUO_SWIPE_DOWN_ACTION = "duo_swipe_down_action"
        const val KEY_DUO_SLIDE_MODE = "duo_slide_mode"
        const val KEY_DUO_SLIDE_TRACK = "duo_slide_track"
        const val KEY_DUO_SLIDE_INVERT_DIRECTION = "duo_slide_invert_direction"

        // Island
        const val KEY_ISLAND_ENABLED = "island_enabled"
        const val KEY_ISLAND_USE_AUTO_DETECT = "island_use_auto_detect"
        const val KEY_ISLAND_CAMERA_OFFSET_X = "island_camera_offset_x"
        const val KEY_ISLAND_CAMERA_OFFSET_Y = "island_camera_offset_y"
        const val KEY_ISLAND_CAMERA_SIZE = "island_camera_size"
        const val KEY_ISLAND_MAX_WIDTH = "island_max_width"
        const val KEY_ISLAND_PEEK_WIDTH = "island_peek_width"
        const val KEY_ISLAND_CUTOUT_GAP = "island_cutout_gap"
        const val KEY_ISLAND_CAMERA_GAP_ENABLED = "island_camera_gap_enabled"
        const val KEY_ISLAND_PADDING_AROUND = "island_padding_around"
        const val KEY_ISLAND_SUPPRESS_SYSTEM_HEADS_UP = "island_suppress_system_heads_up"
        const val KEY_ISLAND_DYNAMIC_HIDE_STATUS_BAR = "island_dynamic_hide_status_bar"
        const val KEY_ISLAND_COMPACT_HIDE_STATUS_BAR = "island_compact_hide_status_bar"
        const val KEY_ISLAND_HIDE_ICONS_ENABLED = "island_hide_icons_enabled"
        const val KEY_ISLAND_HIDE_ICONS = "island_hide_icons"
        const val ISLAND_HIDE_ICON_SYSTEM = "system"
        const val ISLAND_HIDE_ICON_NOTIFICATIONS = "notifications"
        const val ISLAND_HIDE_ICON_CLOCK = "clock"
        const val KEY_ISLAND_HIDE_WHEN_SCREEN_OFF = "island_hide_when_screen_off"
        const val KEY_ISLAND_SHOW_WHEN = "island_show_when"
        const val KEY_ISLAND_DISMISS_DIRECTION = "island_dismiss_direction"
        const val ISLAND_DISMISS_HORIZONTAL = "horizontal"
        const val ISLAND_DISMISS_DOWN = "down"
        const val ISLAND_SHOW_WHEN_UNLOCKED = "unlocked"
        const val ISLAND_SHOW_WHEN_SCREEN_ON = "screen_on"
        const val ISLAND_SHOW_WHEN_ALWAYS = "always"
        const val KEY_ISLAND_NOTIF_CONCEAL_LOCKED = "island_notif_conceal_locked"
        const val KEY_ISLAND_NOTIF_DISABLE_LOCKED = "island_notif_disable_locked"
        const val KEY_ISLAND_NOTIF_CONCEAL_CHAT_PICTURES = "island_notif_conceal_chat_pictures"
        const val KEY_ISLAND_CALENDAR_HIDE_LOCKED = "island_calendar_hide_locked"
        const val KEY_ISLAND_CALENDAR_COMPACT_TIME = "island_calendar_compact_time"
        const val KEY_ISLAND_CALENDAR_ICON_ONLY = "island_calendar_icon_only"
        const val KEY_ISLAND_CALENDAR_HIDE_NOW = "island_calendar_hide_now"
        const val KEY_ISLAND_CALENDAR_SHOW_ONGOING = "island_calendar_show_ongoing"
        const val KEY_ISLAND_CALENDAR_HIDDEN_EVENTS = "island_calendar_hidden_events"
        const val KEY_ISLAND_TIME_HIDE_LOCKED = "island_time_hide_locked"
        const val KEY_ISLAND_BATTERY_HIDE_LOCKED = "island_battery_hide_locked"
        const val KEY_ISLAND_TIMEOUT_MS = "island_timeout_ms"
        const val KEY_ISLAND_TIMEOUT_AFTER_MARQUEE = "island_timeout_after_marquee"
        const val KEY_ISLAND_SHOW_GLOW = "island_show_glow"
        const val KEY_ISLAND_GLOW_INTENSITY = "island_glow_intensity"
        const val KEY_ISLAND_GLOW_SIZE = "island_glow_size"
        const val KEY_ISLAND_GLOW_DYNAMIC = "island_glow_dynamic"
        const val KEY_ISLAND_GLOW_COLOR = "island_glow_color"
        const val KEY_ISLAND_EXPANDED_DARK_NOTICE_DISMISSED = "island_expanded_dark_notice_dismissed"
        const val ISLAND_GLOW_DEFAULT_COLOR = "#FFFFFF"
        const val KEY_ISLAND_PREFER_STILL = "island_prefer_still"
        const val KEY_ISLAND_STILL_HIDE_MEDIA_ICON = "island_still_hide_media_icon"
        const val KEY_ISLAND_NOTIF_THEMED_BUBBLE = "island_notif_themed_bubble"
        const val KEY_ISLAND_EXPANDED_WIDTH = "island_expanded_width"
        const val KEY_ISLAND_EXPANDED_ROUNDNESS = "island_expanded_roundness"
        const val KEY_ISLAND_EXPANDED_PADDING = "island_expanded_padding"
        const val KEY_ISLAND_EXPANDED_TOP_PADDING = "island_expanded_top_padding"
        const val KEY_ISLAND_EXPANDED_OFFSET_Y = "island_expanded_offset_y"
        const val KEY_ISLAND_EXPANDED_BOTTOM_PADDING = "island_expanded_bottom_padding"
        const val KEY_ISLAND_EXPANDED_TIMEOUT_MS = "island_expanded_timeout_ms"
        const val KEY_ISLAND_CATCH_UP_ENABLED = "island_catch_up_enabled"
        const val KEY_ISLAND_CATCH_UP_TIMEOUT_MS = "island_catch_up_timeout_ms"
        const val KEY_ISLAND_SHOW_MEDIA = "island_show_media"
        const val KEY_ISLAND_MEDIA_EXCLUDED_APPS = "island_media_excluded_apps"
        const val KEY_ISLAND_SHOW_CALENDAR = "island_show_calendar"
        const val KEY_ISLAND_SHOW_CONSCIOUS_GATE = "island_show_conscious_gate"
        const val KEY_ISLAND_SHOW_TIME_BATTERY = "island_show_time_battery"
        const val KEY_ISLAND_TIME_SHOW_SECONDS = "island_time_show_seconds"
        const val KEY_ISLAND_THEMED_TEXT = "island_themed_text"
        const val KEY_ISLAND_THEMED_APP_ICONS = "island_themed_app_icons"
        const val KEY_ISLAND_CHIPS = "island_chips"
        const val KEY_ISLAND_TIME_CHIP = "island_time_chip"
        const val KEY_ISLAND_ICON_COLOR_MODE = "island_icon_color_mode"
        const val KEY_ISLAND_ICON_COLOR_CUSTOM = "island_icon_color_custom"
        const val KEY_ISLAND_ICON_MATERIAL_YOU = "island_icon_material_you"
        const val ISLAND_ICON_COLOR_DYNAMIC = "dynamic"
        const val ISLAND_ICON_COLOR_CUSTOM = "custom"
        const val KEY_ISLAND_TIME_FORMAT = "island_time_format"
        const val KEY_ISLAND_TIME_PERIOD = "island_time_period"
        const val KEY_ISLAND_TIME_LEADING_ZERO = "island_time_leading_zero"
        const val KEY_ISLAND_TIME_DAY_SUFFIX = "island_time_day_suffix"
        const val KEY_ISLAND_TIME_TAP_OPENS_CLOCK = "island_time_tap_opens_clock"
        const val ISLAND_TIME_FORMAT_SYSTEM = "system"
        const val ISLAND_TIME_FORMAT_12H = "12h"
        const val ISLAND_TIME_FORMAT_24H = "24h"
        const val ISLAND_TIME_PERIOD_NONE = "none"
        const val ISLAND_TIME_PERIOD_AM_PM = "am_pm"
        const val KEY_ISLAND_SHOW_BATTERY = "island_show_battery"
        const val KEY_ISLAND_SHOW_FLASHLIGHT = "island_show_flashlight"
        const val KEY_ISLAND_BATTERY_STYLE = "island_battery_style"
        const val KEY_ISLAND_DEVICES_BATTERY_STYLE = "island_devices_battery_style"
        const val ISLAND_BATTERY_STYLE_RING = "ring"
        const val ISLAND_BATTERY_STYLE_ICON = "icon"
        const val KEY_ISLAND_BATTERY_PERCENTAGE = "island_battery_percentage"
        const val KEY_ISLAND_LONG_PRESS_ACTION = "island_long_press_action"
        const val KEY_ISLAND_SLIDE_MODE = "island_slide_mode"
        const val KEY_ISLAND_SLIDE_TRACK = "island_slide_track"
        const val KEY_ISLAND_LIKE_WHILE_PLAYING = "island_like_while_playing"
        const val KEY_ISLAND_SLIDE_INVERT_DIRECTION = "island_slide_invert_direction"
        const val KEY_ISLAND_BATTERY_PERCENTAGE_CONDITIONAL = "island_battery_percentage_conditional"
        const val KEY_ISLAND_BATTERY_STATUS_ICON = "island_battery_status_icon"
        const val KEY_ISLAND_BATTERY_ICON_CONDITIONAL = "island_battery_icon_conditional"
        const val KEY_ISLAND_BATTERY_ONLY_LOW = "island_battery_only_low"
        const val KEY_ISLAND_BATTERY_PEEK_ALERTS = "island_battery_peek_alerts"
        const val KEY_ISLAND_DEVICES_BATTERY_ONLY_LOW = "island_devices_battery_only_low"
        const val KEY_ISLAND_EXPANDED_SCALE = "island_expanded_scale"
        const val KEY_ISLAND_CAROUSEL_SCALE = "island_carousel_scale"
        const val KEY_ISLAND_NOTIF_MAX_HEIGHT = "island_notif_max_height"
        const val KEY_ISLAND_CALENDAR_MAX_HEIGHT = "island_calendar_max_height"
        const val KEY_ISLAND_FONT_SCALE = "island_font_scale"
        const val KEY_ISLAND_ANIMATION_SPEED = "island_animation_speed"
        const val KEY_ISLAND_HIDE_IN_OWNER_APP = "island_hide_in_owner_app"
        const val KEY_ISLAND_HIDE_MEDIA_IN_OWNER_APP = "island_hide_media_in_owner_app"
        const val KEY_ISLAND_HIDE_ON_SHADE = "island_hide_on_shade"
        const val KEY_ISLAND_KEEP_ON_LANDSCAPE = "island_keep_on_landscape"
        const val KEY_ISLAND_KEEP_IN_FULLSCREEN = "island_keep_in_fullscreen"
        const val KEY_ISLAND_DISABLE_INTERACTIONS_IN_FULLSCREEN = "island_disable_interactions_in_fullscreen"
        const val KEY_ISLAND_LANDSCAPE_TOP_SPACING = "island_landscape_top_spacing"
        const val KEY_ISLAND_BOND_EDGE = "island_bond_edge"
        const val KEY_ISLAND_BOND_SCALE = "island_bond_scale"
        const val KEY_ISLAND_ALWAYS_BOND = "island_always_bond"
        const val KEY_ISLAND_BOND_KEEP_GAP = "island_bond_keep_gap"
        const val KEY_ISLAND_BALANCE_COMPACT = "island_balance_compact"
        const val KEY_ISLAND_PERSISTENT_ORDER = "island_persistent_order"
        const val KEY_ISLAND_NEURAL_EXPRESSIVE = "island_neural_expressive"
        const val KEY_ISLAND_NEURAL_EXPRESSIVE_ALWAYS = "island_neural_expressive_always"
        const val KEY_ISLAND_TRANSPARENCY = "island_transparency"
        const val KEY_ISLAND_TRANSPARENCY_INTENSITY = "island_transparency_intensity"
        const val KEY_ISLAND_BACKDROP_BLUR = "island_backdrop_blur"
        const val KEY_ISLAND_BACKDROP_BLUR_RADIUS = "island_backdrop_blur_radius"
        const val KEY_ISLAND_PROGRESSIVE_BLUR = "island_progressive_blur"
        const val KEY_ISLAND_MOTION_BLUR = "island_motion_blur"
        const val KEY_ISLAND_STATUSBAR_AWARE_WIDTH = "island_statusbar_aware_width_v2"
        private const val LEGACY_KEY_ISLAND_STATUSBAR_AWARE_WIDTH = "island_statusbar_aware_width"
        private const val LEGACY_KEY_ISLAND_STATUSBAR_AWARE_WIDTH_RESET_V1 = "island_statusbar_aware_width_reset_v1"
        const val KEY_DEBUG_UI_MARGIN_OVERLAY = "debug_ui_margin_overlay"
        const val KEY_DEBUG_UI_MARGIN_OVERLAY_RESET_V1 = "debug_ui_margin_overlay_reset_v1"
        const val KEY_ISLAND_STATUSBAR_IGNORE_NOTIFICATIONS = "island_statusbar_ignore_notifications"
        const val KEY_ISLAND_SECONDARY_BUBBLE = "island_secondary_bubble"
        const val KEY_ISLAND_MAX_ITEMS = "island_max_items"
        const val KEY_ISLAND_ALWAYS_GESTURES = "island_always_gestures"
        const val KEY_ISLAND_ALWAYS_GESTURES_PORTRAIT_ONLY = "island_always_gestures_portrait_only"
        const val KEY_ISLAND_DISMISSIBLE = "island_dismissible"
        const val KEY_ISLAND_DISMISS_ON_OUTSIDE = "island_dismiss_on_outside"
        const val KEY_ISLAND_BRIEF_APP_SEARCH = "island_brief_app_search"
        const val KEY_ISLAND_BRIEF_APP_SEARCH_BUBBLES = "island_brief_app_search_bubbles"
        const val KEY_ISLAND_GESTURE_HINTS = "island_gesture_hints"
        const val KEY_ISLAND_HIDE_LIVE_UPDATES = "island_hide_live_updates"
        const val KEY_ISLAND_HIDE_STATUS_BAR_INSETS = "island_hide_status_bar_insets"
        const val KEY_ISLAND_CAMERA_POSITION = "island_camera_position"
        const val KEY_ISLAND_ORIENTATION_PROFILES = "island_orientation_profiles"
        const val KEY_ISLAND_HIDE_PORTRAIT = "island_hide_portrait"
        const val KEY_ISLAND_HIDE_LANDSCAPE = "island_hide_landscape"
        const val KEY_ISLAND_PREVIEW_RING = "island_preview_ring"
        const val KEY_ISLAND_PREVIEW_STAGE = "island_preview_stage"
        const val ISLAND_PREVIEW_STAGE_AUTO = "auto"
        const val ISLAND_PREVIEW_STAGE_PEEK = "peek"
        const val ISLAND_PREVIEW_STAGE_EXPANDED = "expanded"
        const val KEY_ISLAND_SHOW_CALLS = "island_show_calls"
        const val KEY_ISLAND_CALL_SHOW_MODE = "island_call_show_mode"
        const val KEY_ISLAND_CALL_STICKY = "island_call_sticky"
        const val KEY_ISLAND_CALL_RING_SHAKE = "island_call_ring_shake"
        const val KEY_ISLAND_SOUND_MODE_VIBRATE_SHAKE = "island_sound_mode_vibrate_shake"
        const val KEY_ISLAND_BATTERY_CHARGING_ANIM = "island_battery_charging_anim"
        const val KEY_ISLAND_BATTERY_CRITICAL_ANIM = "island_battery_critical_anim"
        const val ISLAND_CALL_SHOW_EXPANDED = "expanded"
        const val ISLAND_CALL_SHOW_PEEK = "peek"
        const val ISLAND_CALL_SHOW_COMPACT = "compact"
        const val KEY_ISLAND_SHOW_TIMERS = "island_show_timers"
        const val KEY_ISLAND_PROVIDERS = "island_providers"
        const val KEY_ISLAND_PROVIDERS_HIDDEN = "island_providers_hidden"
        const val KEY_ISLAND_PROVIDERS_LAUNCHER_ONLY = "island_providers_launcher_only"
        const val KEY_ISLAND_PROVIDERS_HIDE_LOCKED = "island_providers_hide_locked"
        const val KEY_ISLAND_PROVIDERS_CHIP = "island_providers_chip"
        const val KEY_ISLAND_PROVIDERS_ATTACHMENTS_BLOCKED = "island_providers_attachments_blocked"
        const val KEY_ISLAND_PROVIDERS_ON_UPDATE = "island_providers_on_update"

        private const val LEGACY_WEATHER_API_KEY_PREFIX = "weather_api_key"
        const val KEY_ISLAND_CALENDAR_ICONS = "island_calendar_icons"
        const val KEY_ISLAND_TIMERS_SHOW_SCREEN_RECORDER = "island_timers_show_screen_recorder"
        const val KEY_ISLAND_TIMERS_FILTER_APPS = "island_timers_filter_apps"
        const val KEY_ISLAND_TIMERS_SELECTED_APPS = "island_timers_selected_apps"
        const val KEY_ISLAND_SHOW_NETWORK = "island_show_network"
        const val KEY_ISLAND_SHOW_SIGNAL = "island_show_signal"
        const val KEY_ISLAND_NETWORK_ACTIVITY = "island_network_activity"
        const val KEY_ISLAND_NETWORK_VPN = "island_network_vpn"
        const val KEY_ISLAND_SIGNAL_WIFI = "island_signal_wifi"
        const val KEY_ISLAND_PRIORITY_ORDER = "island_priority_order"
        const val KEY_ISLAND_HIDDEN_ENTRIES = "island_hidden_entries"
        val DEFAULT_ISLAND_HIDDEN_ENTRIES = setOf("starlink")
        const val KEY_ISLAND_SIGNAL_LOW_ONLY = "island_signal_low_only"
        const val KEY_ISLAND_SIGNAL_NETWORK_TYPES = "island_signal_network_modes"
        const val KEY_ISLAND_SIGNAL_SHOW_MODE = "island_signal_show_mode"
        const val KEY_ISLAND_SHOW_SOUND_MODE = "island_show_sound_mode"
        const val KEY_ISLAND_SOUND_MODE_KEEP_ICON = "island_sound_mode_keep_icon"
        const val KEY_ISLAND_SHOW_ALARM = "island_show_alarm"
        const val KEY_ISLAND_TIME_BATTERY_LAUNCHER_ONLY = "island_time_battery_launcher_only"
        const val KEY_ISLAND_CALENDAR_LAUNCHER_ONLY = "island_calendar_launcher_only"
        const val KEY_ISLAND_ALARM_LAUNCHER_ONLY = "island_alarm_launcher_only"
        const val KEY_ISLAND_LAUNCHER_MODE_PREFIX = "island_launcher_mode_"
        const val KEY_ISLAND_ROTATION_MODE_PREFIX = "island_rotation_mode_"
        const val KEY_ISLAND_LOCK_MODE_PREFIX = "island_lock_mode_"
        const val ISLAND_LOCK_ALWAYS = "always"
        const val ISLAND_LOCK_UNLOCKED = "unlocked"
        const val ISLAND_LOCK_UNLOCKED_KEYGUARD = "unlocked_keyguard"
        const val ISLAND_LOCK_LOCKED = "locked"
        const val KEY_ISLAND_CHIP_PREFIX = "island_chip_"
        const val KEY_ISLAND_BRIEF_ONLY_PREFIX = "island_brief_only_"
        const val KEY_ISLAND_BUBBLE_PREFIX = "island_bubble_"
        const val KEY_ISLAND_SWIPE_SWITCH_BUBBLES = "island_swipe_switch_bubbles"
        const val ISLAND_LAUNCHER_DEFAULT = "default"
        const val ISLAND_LAUNCHER_HIDE = "hide"
        const val ISLAND_LAUNCHER_ONLY = "only"
        const val ISLAND_ROTATION_DEFAULT = "default"
        const val ISLAND_ROTATION_PORTRAIT = "portrait"
        const val ISLAND_ROTATION_LANDSCAPE = "landscape"
        const val KEY_ISLAND_ALARM_WINDOW_HOURS = "island_alarm_window_hours"
        const val KEY_ISLAND_ALARM_HIDE_TIME = "island_alarm_hide_time"
        const val KEY_ISLAND_ALARM_SHOW_REMAINING = "island_alarm_show_remaining"
        const val KEY_ISLAND_SHOW_TRAVEL = "island_show_travel"
        const val KEY_ISLAND_SHOW_CAFFEINATE = "island_show_caffeinate"
        const val KEY_ISLAND_CAFFEINATE_SHOW_TIME = "island_caffeinate_show_time"
        const val KEY_ISLAND_SHOW_DEVICES = "island_show_devices"
        const val KEY_ISLAND_SHOW_NAVIGATION = "island_show_navigation"
        const val KEY_ISLAND_NAVIGATION_ON_NEW = "island_navigation_on_new"
        const val KEY_ISLAND_NAVIGATION_PEEK_AFTER_EXPAND = "island_navigation_peek_after_expand"
        const val KEY_ISLAND_NAVIGATION_HIDE_WHILE_DRIVING = "island_navigation_hide_while_driving"
        const val KEY_ISLAND_NAVIGATION_HIDE_IN_APP = "island_navigation_hide_in_app"
        const val ISLAND_NAVIGATION_ON_NEW_EXPAND = "expand"
        const val ISLAND_NAVIGATION_ON_NEW_PEEK = "peek"
        const val ISLAND_NAVIGATION_ON_NEW_OFF = "off"
        const val KEY_ISLAND_NAVIGATION_EXPAND_DISTANCE = "island_navigation_expand_distance"
        const val KEY_ISLAND_SHOW_HOTSPOT = "island_show_hotspot"
        const val KEY_ISLAND_SHOW_DEVICE_STATE = "island_show_device_state"
        const val KEY_ISLAND_DEVICE_STATE_KEEP_UNTIL_DISMISS = "island_device_state_keep_until_dismiss"
        const val KEY_ISLAND_SHOW_STARLINK = "island_show_starlink"
        const val KEY_ISLAND_STARLINK_COMPACT = "island_starlink_compact"
        const val KEY_ISLAND_STARLINK_SPEEDS = "island_starlink_speeds"
        const val KEY_ISLAND_STARLINK_SPEED_MODE = "island_starlink_speed_mode"
        const val KEY_ISLAND_STARLINK_SPEED_UNIT = "island_starlink_speed_unit"
        const val KEY_ISLAND_STARLINK_HIDE_UNIT = "island_starlink_hide_unit"
        const val KEY_ISLAND_STARLINK_HIDE_ARROW = "island_starlink_hide_arrow"
        const val KEY_ISLAND_STARLINK_CHIP = "island_starlink_chip"
        const val KEY_ISLAND_STARLINK_STATUS_COLOR = "island_starlink_status_color"
        const val KEY_ISLAND_BRIEF_ENABLED = "island_brief_enabled"
        const val KEY_ISLAND_BRIEF_SHOW_ALARM = "island_brief_show_alarm"
        const val KEY_ISLAND_BRIEF_SHOW_SECONDS = "island_brief_show_seconds"
        const val KEY_ISLAND_BRIEF_CARD_SHAPES = "island_brief_card_shapes"
        const val KEY_ISLAND_BRIEF_TRANSLUCENT_CARDS = "island_brief_translucent_cards"
        const val KEY_ISLAND_BRIEF_KEEP_EXPANDED = "island_brief_keep_expanded"
        const val KEY_ISLAND_DEVICES_ALERTS_MUTED = "island_devices_alerts_muted"
        const val KEY_ISLAND_DEVICES_ALERTS_KNOWN = "island_devices_alerts_known"
        const val KEY_ISLAND_DEVICES_ALERTS_NEW = "island_devices_alerts_new"
        const val KEY_ISLAND_APPS_EXPANDED = "island_apps_expanded"
        const val KEY_ISLAND_APPS_SEEN = "island_apps_seen"
        const val KEY_ISLAND_TIMERS_PEEK_ON_START = "island_timers_peek_on_start"
        const val KEY_ISLAND_TIMERS_STACK = "island_timers_stack"
        const val KEY_ISLAND_BRIEF_RECENT_APPS = "island_brief_recent_apps"
        const val KEY_ISLAND_NOTIF_PEEK_ON_LANDSCAPE = "island_notif_peek_on_landscape"
        const val KEY_ISLAND_BRIEF_WIDE_FONT = "island_brief_wide_font"
        const val KEY_ISLAND_PROVIDER_CARD_SHAPES_PREFIX = "island_provider_card_shapes_"
        const val KEY_ISLAND_BRIEF_EVENT_COUNT = "island_brief_event_count"
        const val KEY_ISLAND_BRIEF_SECTION_ORDER = "island_brief_section_order"
        const val KEY_ISLAND_BRIEF_HIDDEN_SECTIONS = "island_brief_hidden_sections"
        const val KEY_ISLAND_BRIEF_PHONE_BATTERY = "island_brief_phone_battery"
        const val KEY_ISLAND_BRIEF_WIFI_NAME = "island_brief_wifi_name"
        const val KEY_ISLAND_BRIEF_CAROUSEL_PREFERS = "island_brief_carousel_prefers"
        const val KEY_ISLAND_SHADE_THEME = "island_shade_theme"
        const val ISLAND_SHADE_THEME_AUTO = "auto"
        const val ISLAND_SHADE_THEME_LIGHT = "light"
        const val ISLAND_SHADE_THEME_DARK = "dark"
        const val KEY_ISLAND_BRIEF_CAROUSEL_LAST_HIDDEN = "island_brief_carousel_last_hidden"
        const val ISLAND_BRIEF_CAROUSEL_LAST = "last"
        const val ISLAND_BRIEF_CAROUSEL_NOTIFICATIONS = "notifications"
        const val ISLAND_BRIEF_CAROUSEL_HIDDEN = "hidden"
        const val KEY_ISLAND_DEVICES_BATTERY_ORDER = "island_devices_battery_order"
        const val KEY_LIVE_UPDATES_ENABLED = "live_updates_enabled"
        const val KEY_MEDIA_CHIP_ENABLED = "media_chip_enabled"
        const val KEY_MEDIA_CHIP_NEW_TRACK = "media_chip_new_track"
        const val KEY_MEDIA_CHIP_RESUME = "media_chip_resume"
        const val KEY_MEDIA_CHIP_UNDO = "media_chip_undo"
        const val KEY_MEDIA_CHIP_DURATION = "media_chip_duration"
        const val MEDIA_CHIP_DEFAULT_DURATION = 5
        const val KEY_LIVE_UPDATES_PRIORITY_ORDER = "live_updates_priority_order"
        const val KEY_LIVE_UPDATES_PLUGIN_PREFIX = "live_updates_plugin_"
        const val KEY_LIVE_UPDATES_BATTERY_CHARGING = "live_updates_battery_charging"
        const val KEY_LIVE_UPDATES_BATTERY_LOW = "live_updates_battery_low"
        const val KEY_LIVE_UPDATES_BATTERY_LOW_LEVEL = "live_updates_battery_low_level"
        const val KEY_LIVE_UPDATES_BATTERY_POWER_SAVE = "live_updates_battery_power_save"
        const val KEY_LIVE_UPDATES_BATTERY_ALWAYS = "live_updates_battery_always"
        const val KEY_LIVE_UPDATES_MEDIA_CHIP = "live_updates_media_chip"
        const val KEY_LIVE_UPDATES_MEDIA_LIKE = "live_updates_media_like"
        const val KEY_LIVE_UPDATES_TEMPORARY_SECONDS = "live_updates_temporary_seconds"
        const val KEY_LIVE_UPDATES_CALENDAR_LEAD_MINUTES = "live_updates_calendar_lead_minutes"
        const val LIVE_UPDATES_CALENDAR_LEAD_NOW = -1
        const val KEY_LIVE_UPDATES_CALENDAR_ONGOING = "live_updates_calendar_ongoing"
        const val KEY_LIVE_UPDATES_SOUND_MODE_KEEP = "live_updates_sound_mode_keep"
        const val KEY_LIVE_UPDATES_DEVICES_BATTERY = "live_updates_devices_battery"
        const val KEY_LIVE_UPDATES_DEVICES_ONLY_LOW = "live_updates_devices_only_low"
        const val KEY_LIVE_UPDATES_STARLINK_SPEED = "live_updates_starlink_speed"
        const val KEY_LIVE_UPDATES_STARLINK_HIDE_UNIT = "live_updates_starlink_hide_unit"
        const val KEY_LIVE_UPDATES_STARLINK_SPEED_MODE = "live_updates_starlink_speed_mode"
        const val KEY_LIVE_UPDATES_STARLINK_ONLY_OFFLINE = "live_updates_starlink_only_offline"
        const val KEY_LIVE_UPDATES_MARQUEE = "live_updates_marquee"
        const val LIVE_UPDATES_STARLINK_SPEED_SUM = "sum"
        const val LIVE_UPDATES_STARLINK_SPEED_BOTH = "both"
        const val LIVE_UPDATES_MEDIA_CHIP_SONG = "song"
        const val LIVE_UPDATES_MEDIA_CHIP_ARTIST = "artist"
        const val LIVE_UPDATES_MEDIA_CHIP_NONE = "none"
        const val LIVE_UPDATES_MEDIA_CHIP_LIKED = "liked"
        const val ISLAND_CAMERA_POSITION_LEFT = "left"
        const val ISLAND_CAMERA_POSITION_CENTER = "center"
        const val ISLAND_CAMERA_POSITION_RIGHT = "right"
        const val KEY_ISLAND_LINE_STAGE_ENABLED = "island_line_stage_enabled"
        const val KEY_ISLAND_PEEK_DURATION_MS = "island_peek_duration_ms"
        const val KEY_ISLAND_INLINE_PEEK = "island_inline_peek"
        const val KEY_ISLAND_MEDIA_PEEK_SONG_CHANGE = "island_media_peek_song_change"
        const val KEY_ISLAND_MEDIA_KEEP_WHEN_PAUSED = "island_media_keep_when_paused"
        const val KEY_ISLAND_MEDIA_SHOW_PREVIOUS = "island_media_show_previous"
        const val KEY_ISLAND_MEDIA_USE_ART_COLOR = "island_media_use_art_color"
        const val KEY_ISLAND_MEDIA_BUBBLE = "island_media_bubble"
        const val KEY_ISLAND_ATTACHMENTS = "island_attachments"
        const val KEY_ISLAND_MEDIA_BUBBLE_FILL_ART = "island_media_bubble_fill_art"
        const val KEY_ISLAND_MEDIA_KEEP_EXPANDED = "island_media_keep_expanded"
        const val KEY_ISLAND_MEDIA_PLAYER_STYLE = "island_media_player_style"
        const val KEY_ISLAND_MEDIA_SHOW_LIKE = "island_media_show_like"
        const val KEY_ISLAND_NOTIF_CONDENSED_INFO = "island_notif_condensed_info"
        const val KEY_ISLAND_NOTIF_PEEK_STYLE = "island_notif_peek_style"
        const val ISLAND_NOTIF_PEEK_STYLE_FULL = "full"
        const val ISLAND_NOTIF_PEEK_STYLE_COMPACT = "compact"
        const val ISLAND_NOTIF_PEEK_STYLE_MINIMAL = "minimal"
        const val ISLAND_NOTIF_PEEK_STYLE_EXPANDED = "expanded"
        const val KEY_ISLAND_NOTIF_KEEP_PROGRESS = "island_notif_keep_progress"
        const val KEY_ISLAND_LIVE_UPDATES_EXPANDED = "island_live_updates_expanded"
        const val KEY_ISLAND_LIVE_UPDATES_FILTER_APPS = "island_live_updates_filter_apps"
        const val KEY_ISLAND_LIVE_UPDATES_SELECTED_APPS = "island_live_updates_selected_apps"
        const val KEY_ISLAND_NOTIF_QUEUE = "island_notif_queue"
        const val KEY_ISLAND_SECONDARY_BUBBLE_SIDE = "island_secondary_bubble_side"
        const val KEY_ISLAND_SECONDARY_BUBBLE_SPLIT = "island_secondary_bubble_split"
        const val KEY_ISLAND_LIVE_ORDER = "island_live_order"
        const val ISLAND_LIVE_ORDER_RECENT = "recent"
        const val ISLAND_LIVE_ORDER_PRIORITY = "priority"
        const val KEY_ISLAND_NOTIF_SKIP_SILENT = "island_notif_skip_silent"
        const val KEY_ISLAND_NOTIF_SHOW_TIME = "island_notif_show_time"
        const val KEY_ISLAND_NOTIF_FOLLOW_DND = "island_notif_follow_dnd"
        const val KEY_ISLAND_NOTIF_FILTER_APPS = "island_notif_filter_apps"
        const val KEY_ISLAND_NOTIF_FILTER_APPS_LIST = "island_notif_filter_apps_list"
        const val KEY_ISLAND_NOTIF_FILTER_MODE = "island_notif_filter_mode"
        const val ISLAND_NOTIF_FILTER_MODE_INCLUDE = "include"
        const val ISLAND_NOTIF_FILTER_MODE_SKIP = "skip"
        const val KEY_ISLAND_NOTIF_FILTER_CATEGORIES = "island_notif_filter_categories"
        const val KEY_ISLAND_NOTIF_EXPAND_APPS_LIST = "island_notif_expand_apps_list"
        const val KEY_ISLAND_NOTIF_SKIP_CHAT_PICTURE_APPS_LIST = "island_notif_skip_chat_picture_apps_list"
        const val KEY_ISLAND_SHOW_NOTIFICATIONS = "island_show_notifications"
        const val KEY_ISLAND_NOTIF_HUB = "island_notif_hub"
        const val KEY_ISLAND_NOTIF_HUB_ICONS = "island_notif_hub_icons"
        const val KEY_ISLAND_NOTIF_HUB_CHAT_PICTURES = "island_notif_hub_chat_pictures"
        const val KEY_ISLAND_NOTIF_HUB_ORDER = "island_notif_hub_order"
        const val KEY_ISLAND_NOTIF_HUB_OVERFLOW = "island_notif_hub_overflow"
        const val KEY_ISLAND_NOTIF_HUB_SILENT = "island_notif_hub_silent"
        const val KEY_ISLAND_NOTIF_HUB_GROUP = "island_notif_hub_group"
        const val KEY_ISLAND_NOTIF_SUMMARIES = "island_notif_summaries"
        const val KEY_ISLAND_NOTIF_TAP_TO_EXPAND = "island_notif_tap_to_expand"
        const val KEY_ISLAND_NOTIF_DISMISSAL_UNDO = "island_notif_dismissal_undo"
        const val KEY_ISLAND_NOTIF_DISMISS_ELASTICITY = "island_notif_dismiss_elasticity"
        const val KEY_ISLAND_NOTIF_PREVIEW_LINES = "island_notif_preview_lines"
        const val KEY_ISLAND_NOTIF_FORCE_DISMISS_ON_OPEN = "island_notif_force_dismiss_on_open"
        const val ISLAND_NOTIF_HUB_ORDER_DYNAMIC = "dynamic"
        const val ISLAND_NOTIF_HUB_ORDER_PRIORITY = "priority"
        const val ISLAND_NOTIF_HUB_ORDER_RECENT = "recent"
        const val KEY_ISLAND_NOTIF_TAP_TO_OPEN = "island_notif_tap_to_open"
        const val KEY_ISLAND_TAP_TO_OPEN_EXPANDED = "island_tap_to_open_expanded"
        const val KEY_ISLAND_OTP_ENABLED = "island_otp_enabled"
        const val KEY_ISLAND_OTP_TAP_TO_COPY = "island_otp_tap_to_copy"
        const val KEY_ISLAND_OTP_DISMISS_AFTER_COPY = "island_otp_dismiss_after_copy"
        const val KEY_ISLAND_OTP_BYPASS_FILTER = "island_otp_bypass_filter"
        const val KEY_ISLAND_OTP_TIMEOUT_MS = "island_otp_timeout_ms"
        const val KEY_ISLAND_BORDER_OUTLINE_ENABLED = "island_border_outline_enabled"
        const val KEY_ISLAND_BORDER_OUTLINE_COLOR = "island_border_outline_color"
        const val KEY_ISLAND_BORDER_OUTLINE_DYNAMIC = "island_border_outline_dynamic"
        const val KEY_ISLAND_BORDER_OUTLINE_THICKNESS = "island_border_outline_thickness"
        const val KEY_ISLAND_BORDER_OUTLINE_HIDE_EXPANDED = "island_border_outline_hide_expanded"
        const val KEY_ISLAND_SHADOW = "island_shadow"
        const val KEY_ISLAND_SHADOW_BLUR = "island_shadow_blur"
        const val KEY_ISLAND_SHADOW_SPREAD = "island_shadow_spread"
        const val KEY_ISLAND_SHADOW_OFFSET_Y = "island_shadow_offset_y"
        const val KEY_ISLAND_SHADOW_OPACITY = "island_shadow_opacity"
        const val KEY_ISLAND_SHADOW_DYNAMIC = "island_shadow_dynamic"
        const val KEY_ISLAND_SHADOW_WHEN = "island_shadow_when"
        const val KEY_ISLAND_SHADOW_INVERT_DARK = "island_shadow_invert_dark"
        const val ISLAND_SHADOW_WHEN_ALWAYS = "always"
        const val ISLAND_SHADOW_WHEN_COMPACT = "compact"
        const val ISLAND_SHADOW_WHEN_EXPANDED = "expanded"
        const val KEY_ISLAND_PULSE_SHADOW_ON_NOTIFICATION = "island_pulse_shadow_on_notification"
        const val KEY_ISLAND_PULSE_SHADOW_BLUR = "island_pulse_shadow_blur"
        const val KEY_ISLAND_PULSE_SHADOW_SPREAD_DP = "island_pulse_shadow_spread_dp"
        const val KEY_ISLAND_PULSE_SHADOW_OFFSET_Y = "island_pulse_shadow_offset_y"
        const val KEY_ISLAND_PULSE_SHADOW_OPACITY = "island_pulse_shadow_opacity"
        const val KEY_ISLAND_PULSE_SHADOW_DURATION_MS = "island_pulse_shadow_duration_ms"
        const val ISLAND_BORDER_OUTLINE_DEFAULT_COLOR = "#202020"

        // Status Glance
        const val KEY_STATUS_GLANCE_ENABLED = "status_glance_enabled"
        const val KEY_STATUS_GLANCE_USE_AUTO_DETECT = "status_glance_use_auto_detect"
        const val KEY_STATUS_GLANCE_OFFSET_X = "status_glance_offset_x"
        const val KEY_STATUS_GLANCE_OFFSET_Y = "status_glance_offset_y"
        const val KEY_STATUS_GLANCE_ORIENTATION_PROFILES = "status_glance_orientation_profiles"
        const val KEY_STATUS_GLANCE_HIDE_PORTRAIT = "status_glance_hide_portrait"
        const val KEY_STATUS_GLANCE_HIDE_LANDSCAPE = "status_glance_hide_landscape"
        const val KEY_STATUS_GLANCE_MAX_WIDTH = "status_glance_max_width"
        const val KEY_STATUS_GLANCE_FONT_SIZE = "status_glance_font_size"
        const val KEY_STATUS_GLANCE_SHOW_FLASHLIGHT = "status_glance_show_flashlight"
        const val KEY_STATUS_GLANCE_SHOW_CALENDAR = "status_glance_show_calendar"
        const val KEY_STATUS_GLANCE_CALENDAR_TIMEFRAME = "status_glance_calendar_timeframe"
        const val KEY_ISLAND_CALENDAR_PRIORITY_MINUTES = "island_calendar_priority_minutes"
        const val KEY_STATUS_GLANCE_CALENDAR_SELECTED_CALENDARS = "status_glance_calendar_selected_calendars"
        const val KEY_STATUS_GLANCE_CALENDAR_SHOW_ALL_DAY = "status_glance_calendar_show_all_day"
        const val KEY_STATUS_GLANCE_SHOW_MEDIA = "status_glance_show_media"
        const val KEY_STATUS_GLANCE_SHOW_TIME = "status_glance_show_time"
        const val KEY_STATUS_GLANCE_SHOW_SECONDS = "status_glance_show_seconds"
        const val KEY_STATUS_GLANCE_BACKGROUND_PILL = "status_glance_background_pill"
        const val KEY_STATUS_GLANCE_ALBUM_ART_COLORS = "status_glance_album_art_colors"
        const val KEY_STATUS_GLANCE_SHOW_BATTERY = "status_glance_show_battery"
        const val KEY_STATUS_GLANCE_BATTERY_DISPLAY_MODE = "status_glance_battery_display_mode"
        const val KEY_STATUS_GLANCE_BATTERY_SHOW_LOW = "status_glance_battery_show_low"
        const val KEY_STATUS_GLANCE_BATTERY_SHOW_CHARGING = "status_glance_battery_show_charging"
        const val KEY_STATUS_GLANCE_BATTERY_SHOW_FULL = "status_glance_battery_show_full"
        const val KEY_STATUS_GLANCE_BATTERY_SHOW_OTHERWISE = "status_glance_battery_show_otherwise"
        const val KEY_STATUS_GLANCE_BATTERY_ICON_SIZE = "status_glance_battery_icon_size"
        const val KEY_STATUS_GLANCE_HIDE_WHEN_FULLSCREEN = "status_glance_hide_when_fullscreen"
        const val KEY_STATUS_GLANCE_HIDE_IN_QUICK_SETTINGS = "status_glance_hide_in_quick_settings"
        const val KEY_STATUS_GLANCE_HIDE_WHEN_LOCKED = "status_glance_hide_when_locked"
        const val KEY_STATUS_GLANCE_BOLD_TEXT = "status_glance_bold_text"
        const val KEY_STATUS_GLANCE_TAP_ACTION = "status_glance_tap_action"
        const val KEY_STATUS_GLANCE_DOUBLE_TAP_ACTION = "status_glance_double_tap_action"
        const val KEY_STATUS_GLANCE_LONG_PRESS_ACTION = "status_glance_long_press_action"

        // Live Wallpaper
        const val LIVE_WALLPAPER_PREFS_NAME = "live_wallpaper_prefs"
        const val KEY_LIVE_WALLPAPER_SELECTED_VIDEO = "selected_video"
        const val KEY_LIVE_WALLPAPER_PLAYBACK_TRIGGER = "playback_trigger"
        const val KEY_LIVE_WALLPAPER_CUSTOM_VIDEOS = "custom_videos"
        const val LIVE_WALLPAPER_DEFAULT_VIDEO = "my_video"
        const val LIVE_WALLPAPER_TRIGGER_UNLOCK = "unlock"
        const val LIVE_WALLPAPER_TRIGGER_SCREEN_ON = "screen_on"
        const val KEY_LIVE_WALLPAPER_LOOP = "loop"
        const val LIVE_WALLPAPER_DAILY_IMAGE = "daily_wallpaper"
        const val KEY_LIVE_WALLPAPER_PROGRESSIVE_BLUR = "progressive_blur"
        const val KEY_LIVE_WALLPAPER_IMAGE_SOURCE = "image_source"
        const val KEY_LIVE_WALLPAPER_CUSTOM_IMAGE_VERSION = "custom_image_version"
        const val LIVE_WALLPAPER_SOURCE_DAILY = "daily"
        const val LIVE_WALLPAPER_SOURCE_CUSTOM = "custom"
        const val KEY_LIVE_WALLPAPER_PROGRESSIVE_BLUR_HEIGHT = "progressive_blur_height"
        const val KEY_LIVE_WALLPAPER_ZOOM_EFFECT = "zoom_effect"
        const val KEY_LIVE_WALLPAPER_DOCK = "dock"
        const val KEY_LIVE_WALLPAPER_DOCK_PADDING = "dock_padding"
        const val LIVE_WALLPAPER_DOCK_PADDING_DEFAULT = 12f
        const val KEY_LIVE_WALLPAPER_DOCK_PADDING_X = "dock_padding_x"
        const val KEY_LIVE_WALLPAPER_DOCK_PADDING_Y = "dock_padding_y"
        const val KEY_LIVE_WALLPAPER_DOCK_OPACITY = "dock_opacity"
        const val KEY_LIVE_WALLPAPER_DOCK_CORNER_RADIUS = "dock_corner_radius"
        const val LIVE_WALLPAPER_DOCK_CORNER_RADIUS_DEFAULT = 32f
        const val KEY_LIVE_WALLPAPER_GLASS_BLUR = "glass_blur"
        const val LIVE_WALLPAPER_GLASS_BLUR_DEFAULT = 28f
        const val KEY_LIVE_WALLPAPER_GLASS_STRONG_TINT = "glass_strong_tint"
        const val KEY_LIVE_WALLPAPER_CLOCK = "clock"
        const val KEY_LIVE_WALLPAPER_CLOCK_BEHIND_SUBJECT = "clock_behind_subject"
        const val KEY_LIVE_WALLPAPER_CLOCK_AUTO_POSITION = "clock_auto_position"
        const val KEY_LIVE_WALLPAPER_CLOCK_SIZE = "clock_size"
        const val LIVE_WALLPAPER_CLOCK_SIZE_DEFAULT = 96f
        const val KEY_LIVE_WALLPAPER_CLOCK_WEIGHT = "clock_weight"
        const val LIVE_WALLPAPER_CLOCK_WEIGHT_DEFAULT = 700f
        const val KEY_LIVE_WALLPAPER_CLOCK_WIDTH = "clock_width"
        const val LIVE_WALLPAPER_CLOCK_WIDTH_DEFAULT = 100f
        const val KEY_LIVE_WALLPAPER_CLOCK_ROUND = "clock_round"
        const val LIVE_WALLPAPER_CLOCK_ROUND_DEFAULT = 100f
        const val KEY_LIVE_WALLPAPER_CLOCK_24H = "clock_24h"
        const val KEY_LIVE_WALLPAPER_CLOCK_POSITION = "clock_position"
        const val LIVE_WALLPAPER_CLOCK_POSITION_DEFAULT = 0.22f
        const val KEY_LIVE_WALLPAPER_CLOCK_GRADE = "clock_grade"
        const val LIVE_WALLPAPER_CLOCK_GRADE_DEFAULT = 0f
        const val KEY_LIVE_WALLPAPER_CLOCK_SLANT = "clock_slant"
        const val LIVE_WALLPAPER_CLOCK_SLANT_DEFAULT = 0f
        const val KEY_LIVE_WALLPAPER_CLOCK_STRETCH = "clock_stretch"
        const val LIVE_WALLPAPER_CLOCK_STRETCH_DEFAULT = 1f
        const val KEY_LIVE_WALLPAPER_CLOCK_LETTER_SPACING = "clock_letter_spacing"
        const val LIVE_WALLPAPER_CLOCK_LETTER_SPACING_DEFAULT = 0f
        const val KEY_LIVE_WALLPAPER_CLOCK_HORIZONTAL_POSITION = "clock_horizontal_position"
        const val LIVE_WALLPAPER_CLOCK_HORIZONTAL_POSITION_DEFAULT = 0.5f
        const val KEY_LIVE_WALLPAPER_ALBUM_ART = "album_art"
        const val LIVE_WALLPAPER_ALBUM_ART_NONE = "none"
        const val LIVE_WALLPAPER_ALBUM_ART_LOCK = "lock"
        const val LIVE_WALLPAPER_ALBUM_ART_HOME = "home"
        const val LIVE_WALLPAPER_ALBUM_ART_BOTH = "both"
        const val LIVE_WALLPAPER_DOCK_OPACITY_DEFAULT = 0.4f
        const val LIVE_WALLPAPER_PROGRESSIVE_BLUR_HEIGHT_DEFAULT = 0.18f

        const val KEY_SHUT_UP_SELECTED_APPS = "shut_up_selected_apps"
        const val KEY_SHUT_UP_ORIGINAL_SETTINGS = "shut_up_original_settings"
        const val KEY_SHUT_UP_ATTEMPT_SHIZUKU_RESTART = "shut_up_attempt_shizuku_restart"
        const val KEY_SHUT_UP_RESTORE_DELAY = "shut_up_restore_delay"
        const val KEY_SHUT_UP_RESTORE_MODE = "shut_up_restore_mode"
        const val KEY_ACCESSIBILITY_TILE_SAVED = "accessibility_tile_saved_services"
        const val KEY_SHUT_UP_KEYBOARD = "shut_up_keyboard"
        const val KEY_SHIZUKU_AUTH_TOKEN = "shizuku_auth_token"
        const val KEY_EDGE_LIGHTING_SWEEP_SELECTED_SHAPES = "edge_lighting_sweep_selected_shapes"
        const val KEY_DISABLE_ROTATION_SUGGESTION = "disable_rotation_suggestion"
        const val KEY_ALLOW_OVERLAYS_IN_SETTINGS = "allow_overlays_in_settings"
        const val KEY_NETWORK_DOWNLOAD_RATE_LIMIT = "network_download_rate_limit"
        const val KEY_MOBILE_DATA_ALWAYS_ON = "mobile_data_always_on"
        const val KEY_WIRELESS_DISPLAY_CERTIFICATION = "wireless_display_certification"
        const val KEY_STAY_ON_WEAK_WIFI = "stay_on_weak_wifi"
        const val KEY_PREFER_GPU_COMPOSING = "prefer_gpu_composing"
        const val KEY_TRANSPARENT_NAVIGATION_BAR = "transparent_navigation_bar"
        const val KEY_SPLIT_SCREEN_GESTURE = "split_screen_gesture"
        const val SECURE_BACK_GESTURE_INSET_SCALE_LEFT = "back_gesture_inset_scale_left"
        const val SECURE_BACK_GESTURE_INSET_SCALE_RIGHT = "back_gesture_inset_scale_right"
        const val KEY_BACK_GESTURE_OVERRIDE_OWNER = "back_gesture_override_owner"
        const val KEY_BACK_GESTURE_RESTORE_LEFT_SCALE = "back_gesture_restore_left_scale"
        const val KEY_BACK_GESTURE_RESTORE_RIGHT_SCALE = "back_gesture_restore_right_scale"
        const val KEY_BACK_GESTURE_APP_CONFIGS = "back_gesture_app_configs"
        const val KEY_STANDBY_APPS = "standby_apps"
        const val KEY_PIXEL_SEARCHBAR = "pixel_searchbar"
        const val KEY_PIXEL_SEARCHBAR_TYPE = "pixel_searchbar_type"
        const val KEY_PIXEL_SEARCHBAR_MIGRATED_V1 = "pixel_searchbar_migrated_v1"
        const val KEY_PIXEL_SEARCHBAR_DATE_FORMAT = "pixel_searchbar_date_format"
        const val KEY_PIXEL_SEARCHBAR_BACKGROUND_PILL = "pixel_searchbar_background_pill"
        const val KEY_PIXEL_SEARCHBAR_WIDGET_ID = "pixel_searchbar_widget_id"
        const val KEY_PIXEL_SEARCHBAR_WIDGET_PROVIDER = "pixel_searchbar_widget_provider"
        const val KEY_PIXEL_SEARCHBAR_SCRAPED_LINE1 = "pixel_searchbar_scraped_line1"
        const val KEY_PIXEL_SEARCHBAR_SCRAPED_LINE2 = "pixel_searchbar_scraped_line2"
        const val KEY_PIXEL_SEARCHBAR_WIDGET_PADDING_H = "pixel_searchbar_widget_padding_h"
        const val KEY_PIXEL_SEARCHBAR_WIDGET_PADDING_V = "pixel_searchbar_widget_padding_v"
        const val KEY_PIXEL_SEARCHBAR_TAP_ACTION_ENABLED = "pixel_searchbar_tap_action_enabled"
        const val KEY_PIXEL_SEARCHBAR_WIDGET_REVISION = "pixel_searchbar_widget_revision"
        const val KEY_PIXEL_SEARCHBAR_MUSIC_TITLE = "pixel_searchbar_music_title"
        const val KEY_PIXEL_SEARCHBAR_MUSIC_ARTIST = "pixel_searchbar_music_artist"
        const val KEY_PIXEL_SEARCHBAR_MUSIC_PACKAGE = "pixel_searchbar_music_package"

        const val KEY_LOCK_SCREEN_CLOCK_WEIGHT = "lock_screen_clock_weight"
        const val KEY_LOCK_SCREEN_CLOCK_WIDTH = "lock_screen_clock_width"
        const val KEY_LOCK_SCREEN_CLOCK_GRADE = "lock_screen_clock_grade"
        const val KEY_LOCK_SCREEN_CLOCK_ROUNDNESS = "lock_screen_clock_roundness"
        const val KEY_LOCK_SCREEN_CLOCK_COLOR_TONE = "lock_screen_clock_color_tone"
        const val KEY_LOCK_SCREEN_CLOCK_SELECTED_COLOR_ID = "lock_screen_clock_selected_color_id"
        const val KEY_LOCK_SCREEN_CLOCK_SEED_COLOR = "lock_screen_clock_seed_color"
        const val KEY_RECENT_SEARCHES = "recent_searches"
        const val KEY_POCKET_MODE_ENABLED = "pocket_mode_enabled"
        const val KEY_FACE_UNLOCK_BRIGHTNESS_ENABLED = "face_unlock_brightness_enabled"
        const val KEY_SCREENSHOT_SHARE_CLEANUP_ENABLED = "screenshot_share_cleanup_enabled"
        const val KEY_SCREENSHOT_SHARE_CLEANUP_DELAY = "screenshot_share_cleanup_delay"
        const val KEY_SCREENSHOT_AUTO_CLEAN_ENABLED = "screenshot_auto_clean_enabled"
        const val KEY_SCREENSHOT_AUTO_CLEAN_DAYS = "screenshot_auto_clean_days"
        const val KEY_SCREENSHOT_AUTO_CLEAN_LAST_ID = "screenshot_auto_clean_last_id"
        const val KEY_SCREENSHOTS_CLEANED_COUNT = "screenshots_cleaned_count"
        const val KEY_SCREENSHOTS_CLEANED_BYTES = "screenshots_cleaned_bytes"
        const val KEY_FACE_UNLOCK_MAX_BRIGHTNESS = "face_unlock_max_brightness"
        const val KEY_FACE_UNLOCK_TRIGGER_UNLOCK = "face_unlock_trigger_unlock"
        const val KEY_FACE_UNLOCK_AUTO_ILLUMINATE = "face_unlock_auto_illuminate"
        const val KEY_FACE_UNLOCK_AMBIENT_THRESHOLD = "face_unlock_ambient_threshold_lux"
        const val KEY_FACE_UNLOCK_PILL_POSITION = "face_unlock_pill_position"
        const val KEY_FACE_UNLOCK_LIGHT_TINT = "face_unlock_light_tint"
        const val KEY_POCKET_MODE_USE_LIGHT_SENSOR = "pocket_mode_use_light_sensor"
        const val KEY_POCKET_MODE_EXCLUDED_APPS = "pocket_mode_excluded_apps"
        const val KEY_POCKET_MODE_TRIGGER_DELAY = "pocket_mode_trigger_delay"
        const val KEY_POCKET_MODE_LOCK_SCREEN_ONLY = "pocket_mode_lock_screen_only"
        const val KEY_KEEP_PREFS = "keep_prefs"
        const val KEY_TRANSLATION_MODE_DO_NOT_SHOW_WARNING = "translation_mode_do_not_show_warning"

        const val KEY_LOCKDOWN_MODE = "lockdown_mode"
        const val KEY_BUBBLE_WEB_FULLSCREEN = "bubble_web_fullscreen"
        const val KEY_SIM_NAMES_APPLY_ON_BOOT = "sim_names_apply_on_boot"
        const val KEY_POWER_SAVING_APPLY_ON_BOOT = "power_saving_apply_on_boot"
        const val KEY_UNSPLASH_ACCESS_KEY = "unsplash_access_key"
        const val KEY_WALLPAPER_STAGING_SEEN = "wallpaper_staging_seen"
        const val KEY_WALLPAPER_STAGING_LIVE_PREVIEW = "wallpaper_staging_live_preview"
        private const val WALLPAPER_STAGING_SEEN_MAX = 300
        const val KEY_EXTERNAL_CONTROL_TOKEN = "external_control_token"
        private val CONFIG_PREF_FILES =
            listOf(
                "essentials_prefs",
                "caffeinate_prefs",
                "link_prefs",
                "diy_automations_prefs",
                "live_wallpaper_prefs",
                ModesRepository.PREFS_NAME,
            )
    }

    fun getExternalControlToken(): String? = prefs.getString(KEY_EXTERNAL_CONTROL_TOKEN, null)?.takeIf { it.isNotBlank() }

    fun setExternalControlToken(token: String) = putString(KEY_EXTERNAL_CONTROL_TOKEN, token.trim())

    fun getUnsplashAccessKey(): String? = prefs.getString(KEY_UNSPLASH_ACCESS_KEY, null)

    fun getWallpaperStagingSeen(): List<String> =
        prefs.getString(KEY_WALLPAPER_STAGING_SEEN, null)?.split(',')?.filter { it.isNotBlank() }.orEmpty()

    fun markWallpaperStagingSeen(id: String) {
        val seen = (getWallpaperStagingSeen() - id + id).takeLast(WALLPAPER_STAGING_SEEN_MAX)
        prefs.edit().putString(KEY_WALLPAPER_STAGING_SEEN, seen.joinToString(",")).apply()
    }

    fun clearWallpaperStagingSeen() {
        prefs.edit().remove(KEY_WALLPAPER_STAGING_SEEN).apply()
    }

    fun setUnsplashAccessKey(key: String?) {
        if (key.isNullOrBlank()) {
            prefs.edit().remove(KEY_UNSPLASH_ACCESS_KEY).apply()
        } else {
            prefs.edit().putString(KEY_UNSPLASH_ACCESS_KEY, key.trim()).apply()
        }
    }

    fun isSimNamesApplyOnBootEnabled(): Boolean = getBoolean(KEY_SIM_NAMES_APPLY_ON_BOOT, false)

    fun setSimNamesApplyOnBootEnabled(enabled: Boolean) = putBoolean(KEY_SIM_NAMES_APPLY_ON_BOOT, enabled)

    fun isPowerSavingApplyOnBootEnabled(): Boolean = getBoolean(KEY_POWER_SAVING_APPLY_ON_BOOT, false)

    fun setPowerSavingApplyOnBootEnabled(enabled: Boolean) = putBoolean(KEY_POWER_SAVING_APPLY_ON_BOOT, enabled)

    /**
     * Executes the is translation mode warning suppressed operation.
     * @return The resulting Boolean data.
     */
    fun isTranslationModeWarningSuppressed(): Boolean = getBoolean(KEY_TRANSLATION_MODE_DO_NOT_SHOW_WARNING, false)

    /**
     * Executes the set translation mode warning suppressed operation.
     *
     * @param suppressed [Boolean] Target suppressed.
     */
    fun setTranslationModeWarningSuppressed(suppressed: Boolean) = putBoolean(KEY_TRANSLATION_MODE_DO_NOT_SHOW_WARNING, suppressed)

    // Observe changes
    fun observeKeyChanges(): Flow<String?> =
        callbackFlow {
            val listener =
                SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                    trySend(key)
                }
            prefs.registerOnSharedPreferenceChangeListener(listener)
            awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
        }

    val isPitchBlackThemeEnabled: Flow<Boolean> =
        callbackFlow {
            val listener =
                SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                    if (key == KEY_PITCH_BLACK_THEME_ENABLED) {
                        trySend(getBoolean(KEY_PITCH_BLACK_THEME_ENABLED))
                    }
                }
            trySend(getBoolean(KEY_PITCH_BLACK_THEME_ENABLED))
            prefs.registerOnSharedPreferenceChangeListener(listener)
            awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
        }

    /**
     * Registers a listener to be notified when shared preference values change.
     *
     * @param listener [SharedPreferences.OnSharedPreferenceChangeListener] The listener instance to register.
     */
    fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    /**
     * Unregisters a previously registered shared preference change listener.
     *
     * @param listener [SharedPreferences.OnSharedPreferenceChangeListener] The listener instance to unregister.
     */
    fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    // General Getters

    /**
     * Retrieves a boolean preference value by key.
     *
     * @param key [String] Preference key name.
     * @param default [Boolean] Fallback boolean value if key is absent.
     * @return The stored boolean value or default.
     */
    fun getBoolean(
        key: String,
        default: Boolean = false,
    ): Boolean = prefs.getBoolean(key, default)

    /**
     * Retrieves a string preference value by key.
     *
     * @param key [String] Preference key name.
     * @param default [String?] Fallback string value if key is absent.
     * @return The stored string value or default.
     */
    fun getString(
        key: String,
        default: String? = null,
    ): String? = prefs.getString(key, default)

    /**
     * Retrieves an integer preference value by key.
     *
     * @param key [String] Preference key name.
     * @param default [Int] Fallback integer value if key is absent.
     * @return The stored integer value or default.
     */
    fun getInt(
        key: String,
        default: Int = 0,
    ): Int = prefs.getInt(key, default)

    /**
     * Retrieves a float preference value by key, with legacy integer migration fallback.
     *
     * @param key [String] Preference key name.
     * @param default [Float] Fallback float value if key is absent.
     * @return The stored float value or default.
     */
    fun getFloat(
        key: String,
        default: Float = 0f,
    ): Float =
        try {
            prefs.getFloat(key, default)
        } catch (e: ClassCastException) {
            try {
                // Migrate from Int to Float if necessary
                val intValue = prefs.getInt(key, default.toInt())
                val floatValue = intValue.toFloat()
                putFloat(key, floatValue)
                floatValue
            } catch (e2: Exception) {
                default
            }
        }

    /**
     * Retrieves a long integer preference value by key.
     *
     * @param key [String] Preference key name.
     * @param default [Long] Fallback long value if key is absent.
     * @return The stored long value or default.
     */
    fun getLong(
        key: String,
        default: Long = 0L,
    ): Long = prefs.getLong(key, default)

    // General Setters

    /**
     * Checks if a preference key exists in persistent storage.
     *
     * @param key [String] Preference key name.
     * @return True if key exists in shared preferences.
     */
    fun contains(key: String): Boolean = prefs.contains(key)

    /**
     * Asynchronously stores a boolean preference value.
     *
     * @param key [String] Preference key name.
     * @param value [Boolean] Boolean value to store.
     */
    fun putBoolean(
        key: String,
        value: Boolean,
    ) = prefs.edit().putBoolean(key, value).apply()

    fun putBooleanSync(
        key: String,
        value: Boolean,
    ) = prefs.edit().putBoolean(key, value).commit()

    /**
     * Asynchronously stores a string preference value.
     *
     * @param key [String] Preference key name.
     * @param value [String?] String value to store.
     */
    fun putString(
        key: String,
        value: String?,
    ) = prefs.edit().putString(key, value).apply()

    /**
     * Asynchronously stores an integer preference value.
     *
     * @param key [String] Preference key name.
     * @param value [Int] Integer value to store.
     */
    fun putInt(
        key: String,
        value: Int,
    ) = prefs.edit().putInt(key, value).apply()

    /**
     * Asynchronously stores a float preference value.
     *
     * @param key [String] Preference key name.
     * @param value [Float] Float value to store.
     */
    fun putFloat(
        key: String,
        value: Float,
    ) = prefs.edit().putFloat(key, value).apply()

    /**
     * Asynchronously stores a long integer preference value.
     *
     * @param key [String] Preference key name.
     * @param value [Long] Long value to store.
     */
    fun putLong(
        key: String,
        value: Long,
    ) = prefs.edit().putLong(key, value).apply()

    /**
     * Asynchronously removes a preference entry by key.
     *
     * @param key [String] Preference key name to remove.
     */
    fun remove(key: String) = prefs.edit().remove(key).apply()

    // Specific Getters with logic from ViewModel

    fun getNotificationLightingStyle(): NotificationLightingStyle {
        val styleName =
            prefs.getString(KEY_EDGE_LIGHTING_STYLE, NotificationLightingStyle.STROKE.name)
        return try {
            NotificationLightingStyle.valueOf(styleName ?: NotificationLightingStyle.STROKE.name)
        } catch (e: Exception) {
            NotificationLightingStyle.STROKE
        }
    }

    /**
     * Executes the get notification lighting color mode operation.
     * @return The resulting NotificationLightingColorMode data.
     */
    fun getNotificationLightingColorMode(): NotificationLightingColorMode {
        val colorModeName =
            prefs.getString(KEY_EDGE_LIGHTING_COLOR_MODE, NotificationLightingColorMode.SYSTEM.name)
        return try {
            NotificationLightingColorMode.valueOf(
                colorModeName ?: NotificationLightingColorMode.SYSTEM.name,
            )
        } catch (e: Exception) {
            NotificationLightingColorMode.SYSTEM
        }
    }

    /**
     * Executes the get notification lighting glow sides operation.
     * @return The resulting Set<NotificationLightingSide> data.
     */
    fun getNotificationLightingGlowSides(): Set<NotificationLightingSide> {
        val json = prefs.getString(KEY_EDGE_LIGHTING_GLOW_SIDES, null)
        return if (json != null) {
            try {
                gson.fromJson(json, Array<NotificationLightingSide>::class.java).toSet()
            } catch (e: Exception) {
                setOf(NotificationLightingSide.LEFT, NotificationLightingSide.RIGHT)
            }
        } else {
            setOf(NotificationLightingSide.LEFT, NotificationLightingSide.RIGHT)
        }
    }

    /**
     * Executes the save notification lighting glow sides operation.
     *
     * @param sides [Set<NotificationLightingSide>] Target sides.
     */
    fun saveNotificationLightingGlowSides(sides: Set<NotificationLightingSide>) {
        val json = gson.toJson(sides)
        putString(KEY_EDGE_LIGHTING_GLOW_SIDES, json)
    }

    /**
     * Executes the get notification lighting sweep position operation.
     * @return The resulting NotificationLightingSweepPosition data.
     */
    fun getNotificationLightingSweepPosition(): NotificationLightingSweepPosition {
        val posName =
            prefs.getString(
                KEY_EDGE_LIGHTING_SWEEP_POSITION,
                NotificationLightingSweepPosition.CENTER.name,
            )
        return try {
            NotificationLightingSweepPosition.valueOf(
                posName ?: NotificationLightingSweepPosition.CENTER.name,
            )
        } catch (e: Exception) {
            NotificationLightingSweepPosition.CENTER
        }
    }

    /**
     * Executes the save notification lighting sweep position operation.
     *
     * @param position [NotificationLightingSweepPosition] Target position.
     */
    fun saveNotificationLightingSweepPosition(position: NotificationLightingSweepPosition) {
        putString(KEY_EDGE_LIGHTING_SWEEP_POSITION, position.name)
    }

    /**
     * Executes the get notification lighting system mode operation.
     * @return The resulting Int data.
     */
    fun getNotificationLightingSystemMode(): Int = getInt(KEY_EDGE_LIGHTING_SYSTEM_MODE, 0)

    /**
     * Executes the save notification lighting system mode operation.
     *
     * @param mode [Int] Target mode.
     */
    fun saveNotificationLightingSystemMode(mode: Int) = putInt(KEY_EDGE_LIGHTING_SYSTEM_MODE, mode)

    /**
     * Executes the get freeze auto excluded apps operation.
     * @return The resulting Set<String> data.
     */
    fun getFreezeAutoExcludedApps(): Set<String> {
        val json = prefs.getString(KEY_FREEZE_AUTO_EXCLUDED_APPS, null)
        return if (json != null) {
            try {
                gson.fromJson(json, Array<String>::class.java).toSet()
            } catch (e: Exception) {
                emptySet()
            }
        } else {
            emptySet()
        }
    }

    /**
     * Executes the save freeze auto excluded apps operation.
     *
     * @param apps [Set<String>] Target apps.
     */
    fun saveFreezeAutoExcludedApps(apps: Set<String>) {
        val json = gson.toJson(apps)
        putString(KEY_FREEZE_AUTO_EXCLUDED_APPS, json)
    }

    /**
     * Executes the get freeze tags operation.
     * @return The resulting List<AppTag> data.
     */
    fun getFreezeTags(): List<AppTag> {
        val json = prefs.getString(KEY_FREEZE_TAGS, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<AppTag>>() {}.type
            gson.fromJson(json, type) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * Executes the save freeze tags operation.
     *
     * @param tags [List<AppTag>] Target tags.
     */
    fun saveFreezeTags(tags: List<AppTag>) {
        val json = gson.toJson(tags)
        putString(KEY_FREEZE_TAGS, json)
    }

    /**
     * Executes the get freeze app tag map operation.
     * @return The resulting Map<String, List<String>> data.
     */
    fun getFreezeAppTagMap(): Map<String, List<String>> {
        val json = prefs.getString(KEY_FREEZE_APP_TAG_MAP, null) ?: return emptyMap()
        return try {
            val type = object : TypeToken<Map<String, List<String>>>() {}.type
            gson.fromJson(json, type) ?: emptyMap()
        } catch (e: Exception) {
            emptyMap()
        }
    }

    /**
     * Executes the save freeze app tag map operation.
     *
     * @param map [Map<String] Target map.
     * @param List<String>> Target list string.
     */
    fun saveFreezeAppTagMap(map: Map<String, List<String>>) {
        val json = gson.toJson(map)
        putString(KEY_FREEZE_APP_TAG_MAP, json)
    }

    /**
     * Executes the get freeze mode operation.
     * @return The resulting Int data.
     */
    fun getFreezeMode(): Int = getInt(KEY_FREEZE_MODE, 0)

    /**
     * Executes the get haptic feedback type operation.
     * @return The resulting HapticFeedbackType data.
     */
    fun getHapticFeedbackType(): HapticFeedbackType {
        val typeName = prefs.getString(KEY_HAPTIC_FEEDBACK_TYPE, HapticFeedbackType.SUBTLE.name)
        return try {
            HapticFeedbackType.valueOf(typeName ?: HapticFeedbackType.SUBTLE.name)
        } catch (e: Exception) {
            HapticFeedbackType.SUBTLE
        }
    }

    /**
     * Executes the get diy tab operation.
     * @return The resulting com data.
     */
    fun getDIYTab(): com.sameerasw.essentials.domain.DIYTabs {
        val tabName =
            prefs.getString(
                KEY_DEFAULT_TAB,
                com.sameerasw.essentials.domain.DIYTabs.ESSENTIALS.name,
            )
        return try {
            com.sameerasw.essentials.domain.DIYTabs.valueOf(
                tabName ?: com.sameerasw.essentials.domain.DIYTabs.ESSENTIALS.name,
            )
        } catch (e: Exception) {
            com.sameerasw.essentials.domain.DIYTabs.ESSENTIALS
        }
    }

    /**
     * Executes the save diy tab operation.
     *
     * @param tab [com.sameerasw.essentials.domain.DIYTabs] Target tab.
     */
    fun saveDIYTab(tab: com.sameerasw.essentials.domain.DIYTabs) {
        putString(KEY_DEFAULT_TAB, tab.name)
    }

    fun getToolbarTabs(): List<DIYTabs> {
        val movable = DIYTabs.MOVABLE
        val raw = prefs.getString(KEY_TOOLBAR_TABS, null) ?: return DIYTabs.DEFAULT_VISIBLE
        return raw
            .split(",")
            .mapNotNull { name -> movable.find { it.name == name } }
            .distinct()
    }

    fun saveToolbarTabs(tabs: List<DIYTabs>) {
        putString(KEY_TOOLBAR_TABS, tabs.joinToString(",") { it.name })
    }

    fun getToolbarShowLabels(): Boolean = getBoolean(KEY_TOOLBAR_SHOW_LABELS, false)

    fun setToolbarShowLabels(enabled: Boolean) {
        putBoolean(KEY_TOOLBAR_SHOW_LABELS, enabled)
    }

    fun getUserDisplayName(): String = prefs.getString(KEY_USER_DISPLAY_NAME, null).orEmpty()

    fun setUserDisplayName(name: String) {
        putString(KEY_USER_DISPLAY_NAME, name)
    }

    fun getAppIcon(): AppIcon {
        val key = prefs.getString(KEY_APP_ICON, AppIcon.DEFAULT.key)
        return AppIcon.fromKey(key)
    }

    fun setAppIcon(appIcon: AppIcon) {
        putString(KEY_APP_ICON, appIcon.key)
    }

    /**
     * Executes the get calendar sync selected calendars operation.
     * @return The resulting Set<String> data.
     */
    fun getCalendarSyncSelectedCalendars(): Set<String> {
        val json = prefs.getString(KEY_CALENDAR_SYNC_SELECTED_CALENDARS, null)
        return if (json != null) {
            try {
                gson.fromJson(json, Array<String>::class.java).toSet()
            } catch (e: Exception) {
                emptySet()
            }
        } else {
            emptySet()
        }
    }

    /**
     * Executes the save calendar sync selected calendars operation.
     *
     * @param calendarIds [Set<String>] Target calendar ids.
     */
    fun saveCalendarSyncSelectedCalendars(calendarIds: Set<String>) {
        val json = gson.toJson(calendarIds)
        putString(KEY_CALENDAR_SYNC_SELECTED_CALENDARS, json)
    }

    /**
     * Executes the is calendar sync periodic enabled operation.
     * @return The resulting Boolean data.
     */
    fun isCalendarSyncPeriodicEnabled(): Boolean = getBoolean(KEY_CALENDAR_SYNC_PERIODIC_ENABLED, false)

    /**
     * Executes the set calendar sync periodic enabled operation.
     *
     * @param enabled [Boolean] Target enabled.
     */
    fun setCalendarSyncPeriodicEnabled(enabled: Boolean) = putBoolean(KEY_CALENDAR_SYNC_PERIODIC_ENABLED, enabled)

    // App Selection Helper Generic
    private fun loadAppSelection(key: String): List<AppSelection> {
        val json = prefs.getString(key, null)
        return if (json != null) {
            try {
                gson.fromJson(json, Array<AppSelection>::class.java).toList()
            } catch (e: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
    }

    private fun saveAppSelection(
        key: String,
        apps: List<AppSelection>,
    ) {
        val json = gson.toJson(apps)
        putString(key, json)
    }

    // Feature specific App selections

    fun loadNotificationLightingSelectedApps() = loadAppSelection(KEY_EDGE_LIGHTING_SELECTED_APPS)

    // Each app the user adds gets its own effect; apps not in the map never light up
    fun getHilightAppEffects(): Map<String, HilightEffect> =
        getString(KEY_HILIGHT_APP_EFFECTS)?.let {
            try {
                gson
                    .fromJson<Map<String, HilightEffect>>(it, object : TypeToken<Map<String, HilightEffect>>() {}.type)
                    ?.mapValues { (_, effect) -> effect.withValidPattern() }
            } catch (_: Exception) {
                null
            }
        } ?: emptyMap()

    fun getHilightEffectForApp(packageName: String): HilightEffect? = getHilightAppEffects()[packageName]

    fun setHilightAppEffect(
        packageName: String,
        effect: HilightEffect?,
    ) {
        val effects = getHilightAppEffects().toMutableMap()
        if (effect == null) effects.remove(packageName) else effects[packageName] = effect
        putString(KEY_HILIGHT_APP_EFFECTS, gson.toJson(effects))
    }

    fun isHilightNotificationsEnabled(): Boolean = getBoolean(KEY_HILIGHT_NOTIFICATIONS_ENABLED, false)

    fun setHilightNotificationsEnabled(enabled: Boolean) = putBoolean(KEY_HILIGHT_NOTIFICATIONS_ENABLED, enabled)

    fun isHilightOnlyWhenScreenOff(): Boolean = getBoolean(KEY_HILIGHT_ONLY_SCREEN_OFF, true)

    fun setHilightOnlyWhenScreenOff(enabled: Boolean) = putBoolean(KEY_HILIGHT_ONLY_SCREEN_OFF, enabled)

    fun isHilightSkipDnd(): Boolean = getBoolean(KEY_HILIGHT_SKIP_DND, true)

    fun setHilightSkipDnd(enabled: Boolean) = putBoolean(KEY_HILIGHT_SKIP_DND, enabled)

    fun getHilightCooldownSeconds(): Int = getInt(KEY_HILIGHT_COOLDOWN_SECONDS, 60)

    fun setHilightCooldownSeconds(seconds: Int) = putInt(KEY_HILIGHT_COOLDOWN_SECONDS, seconds)

    fun isHilightProgressEnabled(): Boolean = getBoolean(KEY_HILIGHT_PROGRESS_ENABLED, false)

    fun setHilightProgressEnabled(enabled: Boolean) = putBoolean(KEY_HILIGHT_PROGRESS_ENABLED, enabled)

    fun getHilightProgressColorMode(): HilightProgressColorMode =
        HilightProgressColorMode.entries.find { it.name == getString(KEY_HILIGHT_PROGRESS_COLOR_MODE) }
            ?: HilightProgressColorMode.VIBGYOR

    fun setHilightProgressColorMode(mode: HilightProgressColorMode) = putString(KEY_HILIGHT_PROGRESS_COLOR_MODE, mode.name)

    fun getHilightProgressColor(): Int = getInt(KEY_HILIGHT_PROGRESS_COLOR, HilightEffect.DEFAULT_COLOR)

    fun setHilightProgressColor(color: Int) = putInt(KEY_HILIGHT_PROGRESS_COLOR, color)

    fun getHilightProgressDurationMs(): Long = getLong(KEY_HILIGHT_PROGRESS_DURATION_MS, HilightEffect.DEFAULT_DURATION_MS)

    fun setHilightProgressDurationMs(durationMs: Long) = putLong(KEY_HILIGHT_PROGRESS_DURATION_MS, durationMs)

    /**
     * Executes the save notification lighting selected apps operation.
     *
     * @param apps [List<AppSelection>] Target apps.
     */
    fun saveNotificationLightingSelectedApps(apps: List<AppSelection>) = saveAppSelection(KEY_EDGE_LIGHTING_SELECTED_APPS, apps)

    /**
     * Executes the update notification lighting app selection operation.
     *
     * @param packageName [String] Target package name.
     * @param enabled [Boolean] Target enabled.
     */
    fun updateNotificationLightingAppSelection(
        packageName: String,
        enabled: Boolean,
    ) = updateAppSelection(KEY_EDGE_LIGHTING_SELECTED_APPS, packageName, enabled)

    /**
     * Executes the load dynamic night light selected apps operation.
     */
    fun loadDynamicNightLightSelectedApps() = loadAppSelection(KEY_DYNAMIC_NIGHT_LIGHT_SELECTED_APPS)

    /**
     * Executes the save dynamic night light selected apps operation.
     *
     * @param apps [List<AppSelection>] Target apps.
     */
    fun saveDynamicNightLightSelectedApps(apps: List<AppSelection>) = saveAppSelection(KEY_DYNAMIC_NIGHT_LIGHT_SELECTED_APPS, apps)

    /**
     * Executes the update dynamic night light app selection operation.
     *
     * @param packageName [String] Target package name.
     * @param enabled [Boolean] Target enabled.
     */
    fun updateDynamicNightLightAppSelection(
        packageName: String,
        enabled: Boolean,
    ) = updateAppSelection(KEY_DYNAMIC_NIGHT_LIGHT_SELECTED_APPS, packageName, enabled)

    /**
     * Executes the load app lock selected apps operation.
     */
    fun loadAppLockSelectedApps() = loadAppSelection(KEY_APP_LOCK_SELECTED_APPS)

    /**
     * Executes the save app lock selected apps operation.
     *
     * @param apps [List<AppSelection>] Target apps.
     */
    fun saveAppLockSelectedApps(apps: List<AppSelection>) = saveAppSelection(KEY_APP_LOCK_SELECTED_APPS, apps)

    /**
     * Executes the update app lock app selection operation.
     *
     * @param packageName [String] Target package name.
     * @param enabled [Boolean] Target enabled.
     */
    fun updateAppLockAppSelection(
        packageName: String,
        enabled: Boolean,
    ) = updateAppSelection(KEY_APP_LOCK_SELECTED_APPS, packageName, enabled)

    /**
     * Executes the load conscious gate selected apps operation.
     */
    fun loadConsciousGateSelectedApps() = loadAppSelection(KEY_CONSCIOUS_GATE_SELECTED_APPS)

    /**
     * Executes the save conscious gate selected apps operation.
     *
     * @param apps [List<AppSelection>] Target apps.
     */
    fun saveConsciousGateSelectedApps(apps: List<AppSelection>) = saveAppSelection(KEY_CONSCIOUS_GATE_SELECTED_APPS, apps)

    /**
     * Executes the update conscious gate app selection operation.
     *
     * @param packageName [String] Target package name.
     * @param enabled [Boolean] Target enabled.
     */
    fun updateConsciousGateAppSelection(
        packageName: String,
        enabled: Boolean,
    ) = updateAppSelection(KEY_CONSCIOUS_GATE_SELECTED_APPS, packageName, enabled)

    fun getConsciousGateDelaySeconds(): Int = prefs.getInt(KEY_CONSCIOUS_GATE_DELAY_SECONDS, 5)

    fun setConsciousGateDelaySeconds(seconds: Int) = putInt(KEY_CONSCIOUS_GATE_DELAY_SECONDS, seconds)

    fun getConsciousGateReappearMinutes(): Int = prefs.getInt(KEY_CONSCIOUS_GATE_REAPPEAR_MINUTES, 0)

    fun setConsciousGateReappearMinutes(minutes: Int) = putInt(KEY_CONSCIOUS_GATE_REAPPEAR_MINUTES, minutes)

    fun getConsciousGateFeelEverySecond(): Boolean = prefs.getBoolean(KEY_CONSCIOUS_GATE_FEEL_EVERY_SECOND, false)

    fun setConsciousGateFeelEverySecond(enabled: Boolean) = putBoolean(KEY_CONSCIOUS_GATE_FEEL_EVERY_SECOND, enabled)

    fun getConsciousGateTitle(context: Context = this.context): String =
        prefs.getString(KEY_CONSCIOUS_GATE_TITLE, null) ?: context.getString(com.sameerasw.essentials.R.string.conscious_gate_default_title)

    fun setConsciousGateTitle(title: String) = putString(KEY_CONSCIOUS_GATE_TITLE, title)

    fun getConsciousGateMessage(context: Context = this.context): String =
        prefs.getString(KEY_CONSCIOUS_GATE_MESSAGE, null) ?: context.getString(com.sameerasw.essentials.R.string.conscious_gate_default_message)

    fun setConsciousGateMessage(message: String) = putString(KEY_CONSCIOUS_GATE_MESSAGE, message)

    /**
     * Executes the load freeze selected apps operation.
     */
    fun loadFreezeSelectedApps() = loadAppSelection(KEY_FREEZE_SELECTED_APPS)

    /**
     * Executes the save freeze selected apps operation.
     *
     * @param apps [List<AppSelection>] Target apps.
     */
    fun saveFreezeSelectedApps(apps: List<AppSelection>) = saveAppSelection(KEY_FREEZE_SELECTED_APPS, apps.filter { it.isEnabled })

    /**
     * Executes the update freeze app selection operation.
     *
     * @param packageName [String] Target package name.
     * @param enabled [Boolean] Target enabled.
     */
    fun updateFreezeAppSelection(
        packageName: String,
        enabled: Boolean,
    ) = updateAppSelection(KEY_FREEZE_SELECTED_APPS, packageName, enabled)

    /**
     * Executes the load flashlight pulse selected apps operation.
     */
    fun loadFlashlightPulseSelectedApps() = loadAppSelection(KEY_FLASHLIGHT_PULSE_SELECTED_APPS)

    /**
     * Executes the save flashlight pulse selected apps operation.
     *
     * @param apps [List<AppSelection>] Target apps.
     */
    fun saveFlashlightPulseSelectedApps(apps: List<AppSelection>) = saveAppSelection(KEY_FLASHLIGHT_PULSE_SELECTED_APPS, apps)

    /**
     * Executes the update flashlight pulse app selection operation.
     *
     * @param packageName [String] Target package name.
     * @param enabled [Boolean] Target enabled.
     */
    fun updateFlashlightPulseAppSelection(
        packageName: String,
        enabled: Boolean,
    ) = updateAppSelection(KEY_FLASHLIGHT_PULSE_SELECTED_APPS, packageName, enabled)

    /**
     * Executes the load notification glance selected apps operation.
     */
    fun loadNotificationGlanceSelectedApps() = loadAppSelection(KEY_NOTIFICATION_GLANCE_SELECTED_APPS)

    /**
     * Executes the save notification glance selected apps operation.
     *
     * @param apps [List<AppSelection>] Target apps.
     */
    fun saveNotificationGlanceSelectedApps(apps: List<AppSelection>) = saveAppSelection(KEY_NOTIFICATION_GLANCE_SELECTED_APPS, apps)

    /**
     * Executes the update notification glance app selection operation.
     *
     * @param packageName [String] Target package name.
     * @param enabled [Boolean] Target enabled.
     */
    fun updateNotificationGlanceAppSelection(
        packageName: String,
        enabled: Boolean,
    ) = updateAppSelection(KEY_NOTIFICATION_GLANCE_SELECTED_APPS, packageName, enabled)

    /**
     * Executes the load pocket mode excluded apps operation.
     */
    fun loadPocketModeExcludedApps() = loadAppSelection(KEY_POCKET_MODE_EXCLUDED_APPS)

    /**
     * Executes the save pocket mode excluded apps operation.
     *
     * @param apps [List<AppSelection>] Target apps.
     */
    fun savePocketModeExcludedApps(apps: List<AppSelection>) = saveAppSelection(KEY_POCKET_MODE_EXCLUDED_APPS, apps)

    /**
     * Executes the update pocket mode excluded app selection operation.
     *
     * @param packageName [String] Target package name.
     * @param enabled [Boolean] Target enabled.
     */
    fun updatePocketModeExcludedAppSelection(
        packageName: String,
        enabled: Boolean,
    ) = updateAppSelection(KEY_POCKET_MODE_EXCLUDED_APPS, packageName, enabled)

    fun loadWallpaperMediaExcludedApps() = loadAppSelection(KEY_WALLPAPER_MEDIA_EXCLUDED_APPS)

    fun saveWallpaperMediaExcludedApps(apps: List<AppSelection>) = saveAppSelection(KEY_WALLPAPER_MEDIA_EXCLUDED_APPS, apps)

    fun updateWallpaperMediaExcludedAppSelection(
        packageName: String,
        enabled: Boolean,
    ) = updateAppSelection(KEY_WALLPAPER_MEDIA_EXCLUDED_APPS, packageName, enabled)

    fun loadAodWallpaperMediaExcludedApps() = loadAppSelection(KEY_AOD_WALLPAPER_MEDIA_EXCLUDED_APPS)

    fun saveAodWallpaperMediaExcludedApps(apps: List<AppSelection>) = saveAppSelection(KEY_AOD_WALLPAPER_MEDIA_EXCLUDED_APPS, apps)

    fun updateAodWallpaperMediaExcludedAppSelection(
        packageName: String,
        enabled: Boolean,
    ) = updateAppSelection(KEY_AOD_WALLPAPER_MEDIA_EXCLUDED_APPS, packageName, enabled)

    /**
     * Executes the load shut up configs operation.
     * @return The resulting List<com data.
     */
    fun loadShutUpConfigs(): List<com.sameerasw.essentials.domain.model.ShutUpAppConfig> {
        val json = prefs.getString(KEY_SHUT_UP_SELECTED_APPS, null)
        return if (json != null) {
            try {
                gson
                    .fromJson(
                        json,
                        Array<com.sameerasw.essentials.domain.model.ShutUpAppConfig>::class.java,
                    ).toList()
            } catch (e: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
    }

    /**
     * Executes the save shut up configs operation.
     *
     * @param configs [List<com.sameerasw.essentials.domain.model.ShutUpAppConfig>] Target configs.
     */
    fun saveShutUpConfigs(configs: List<com.sameerasw.essentials.domain.model.ShutUpAppConfig>) {
        val json = gson.toJson(configs)
        putString(KEY_SHUT_UP_SELECTED_APPS, json)
    }

    /**
     * Executes the update shut up config operation.
     *
     * @param config [com.sameerasw.essentials.domain.model.ShutUpAppConfig] Target config.
     */
    fun updateShutUpConfig(config: com.sameerasw.essentials.domain.model.ShutUpAppConfig) {
        val current = loadShutUpConfigs().toMutableList()
        val index = current.indexOfFirst { it.packageName == config.packageName }
        if (index != -1) {
            current[index] = config
        } else {
            current.add(config)
        }
        saveShutUpConfigs(current)
    }

    /**
     * Executes the save shut up original settings operation.
     *
     * @param settings [Map<String] Target settings.
     * @param String> Target string.
     */
    fun saveShutUpOriginalSettings(settings: Map<String, String>) {
        val json = gson.toJson(settings)
        putString(KEY_SHUT_UP_ORIGINAL_SETTINGS, json)
    }

    /**
     * Executes the get shut up original settings operation.
     * @return The resulting Map<String, String> data.
     */
    fun getShutUpOriginalSettings(): Map<String, String> {
        val json = prefs.getString(KEY_SHUT_UP_ORIGINAL_SETTINGS, null) ?: return emptyMap()
        return try {
            @Suppress("UNCHECKED_CAST")
            gson.fromJson(json, Map::class.java) as Map<String, String>
        } catch (e: Exception) {
            emptyMap()
        }
    }

    private fun updateAppSelection(
        key: String,
        packageName: String,
        enabled: Boolean,
    ) {
        val current = loadAppSelection(key).toMutableList()
        val index = current.indexOfFirst { it.packageName == packageName }
        if (index != -1) {
            current[index] = current[index].copy(isEnabled = enabled)
        } else {
            current.add(AppSelection(packageName, enabled))
        }
        // Special case for freeze apps to only save enabled ones is handled in saveFreezeSelectedApps
        // But here we are using generic generic save for key?
        // Wait, saveFreezeSelectedApps filters.
        // My generic updateAppSelection calls... wait, no.
        // I should call the specific save method or generic save method?
        // If I use generic saveAppSelection(key, current), for freeze apps, I might save disabled apps if I don't filter.
        // Let's look at saveFreezeSelectedApps: it calls saveAppSelection(KEY..., apps.filter { it.isEnabled })

        if (key == KEY_FREEZE_SELECTED_APPS) {
            saveAppSelection(key, current.filter { it.isEnabled })
        } else {
            saveAppSelection(key, current)
        }
    }

    // Snooze Notifications Helper
    fun loadSnoozeDiscoveredChannels(): List<com.sameerasw.essentials.domain.model.SnoozeChannel> {
        val json = prefs.getString(KEY_SNOOZE_DISCOVERED_CHANNELS, null)
        return if (json != null) {
            try {
                gson
                    .fromJson(
                        json,
                        Array<com.sameerasw.essentials.domain.model.SnoozeChannel>::class.java,
                    ).toList()
            } catch (e: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
    }

    /**
     * Executes the save snooze discovered channels operation.
     *
     * @param channels [List<com.sameerasw.essentials.domain.model.SnoozeChannel>] Target channels.
     */
    fun saveSnoozeDiscoveredChannels(channels: List<com.sameerasw.essentials.domain.model.SnoozeChannel>) {
        val json = gson.toJson(channels)
        putString(KEY_SNOOZE_DISCOVERED_CHANNELS, json)
    }

    /**
     * Executes the load snooze blocked channels operation.
     * @return The resulting Set<String> data.
     */
    fun loadSnoozeBlockedChannels(): Set<String> {
        val json = prefs.getString(KEY_SNOOZE_BLOCKED_CHANNELS, null)
        return if (json != null) {
            try {
                gson.fromJson(json, Array<String>::class.java).toSet()
            } catch (e: Exception) {
                emptySet()
            }
        } else {
            emptySet()
        }
    }

    /**
     * Executes the save snooze blocked channels operation.
     *
     * @param blockedChannels [Set<String>] Target blocked channels.
     */
    fun saveSnoozeBlockedChannels(blockedChannels: Set<String>) {
        val json = gson.toJson(blockedChannels)
        putString(KEY_SNOOZE_BLOCKED_CHANNELS, json)
    }

    // Maps Channels Helper
    fun loadMapsDiscoveredChannels(): List<com.sameerasw.essentials.domain.model.MapsChannel> {
        val json = prefs.getString(KEY_MAPS_DISCOVERED_CHANNELS, null)
        return if (json != null) {
            try {
                gson
                    .fromJson(
                        json,
                        Array<com.sameerasw.essentials.domain.model.MapsChannel>::class.java,
                    ).toList()
            } catch (e: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
    }

    /**
     * Executes the save maps discovered channels operation.
     *
     * @param channels [List<com.sameerasw.essentials.domain.model.MapsChannel>] Target channels.
     */
    fun saveMapsDiscoveredChannels(channels: List<com.sameerasw.essentials.domain.model.MapsChannel>) {
        val json = gson.toJson(channels)
        putString(KEY_MAPS_DISCOVERED_CHANNELS, json)
    }

    /**
     * Executes the load maps detection channels operation.
     * @return The resulting Set<String> data.
     */
    fun loadMapsDetectionChannels(): Set<String> {
        val json = prefs.getString(KEY_MAPS_DETECTION_CHANNELS, null)
        return if (json != null) {
            try {
                gson.fromJson(json, Array<String>::class.java).toSet()
            } catch (e: Exception) {
                emptySet()
            }
        } else {
            // Default to navigation related channel IDs if none are selected yet
            setOf(
                "navigation_notification_channel",
                "primary_navigation_channel_v1",
                "primary_navigation_channel_v2",
            )
        }
    }

    /**
     * Executes the save maps detection channels operation.
     *
     * @param channels [Set<String>] Target channels.
     */
    fun saveMapsDetectionChannels(channels: Set<String>) {
        val json = gson.toJson(channels)
        putString(KEY_MAPS_DETECTION_CHANNELS, json)
    }

    // Config Export/Import
    fun getAllConfigsAsJsonString(): String {
        return try {
            val allConfigs = mutableMapOf<String, Map<String, Map<String, Any>>>()
            CONFIG_PREF_FILES.forEach { fileName ->
                val p = context.getSharedPreferences(fileName, Context.MODE_PRIVATE)
                val wrapperMap = mutableMapOf<String, Map<String, Any>>()

                p.all.forEach { (key, value) ->
                    if (key == "freeze_auto_excluded_apps" || key.endsWith("_selected_apps")) {
                    }
                    if (key == KEY_GITHUB_ACCESS_TOKEN ||
                        key == KEY_GITHUB_WORKFLOW_TOKEN ||
                        key == KEY_SHIZUKU_AUTH_TOKEN ||
                        key == KEY_EXTERNAL_CONTROL_TOKEN ||
                        key == KEY_UNSPLASH_ACCESS_KEY ||
                        key.startsWith(LEGACY_WEATHER_API_KEY_PREFIX) ||
                        key.startsWith("mac_battery_") ||
                        key == "airsync_mac_connected" ||
                        key == KEY_SNOOZE_DISCOVERED_CHANNELS ||
                        key == KEY_MAPS_DISCOVERED_CHANNELS ||
                        key == KEY_SHUT_UP_ORIGINAL_SETTINGS ||
                        key == "battery_history_points" ||
                        key == KEY_PENDING_QS_TILES ||
                        key.endsWith(QsTileBackup.ADDED_SUFFIX)
                    ) {
                        return@forEach
                    }

                    val type =
                        when (value) {
                            is Boolean -> "Boolean"
                            is Int -> "Int"
                            is Long -> "Long"
                            is Float -> "Float"
                            is String -> "String"
                            is Set<*> -> "StringSet"
                            else -> "Unknown"
                        }
                    if (value != null && type != "Unknown") {
                        wrapperMap[key] = mapOf("type" to type, "value" to value)
                    }
                }
                allConfigs[fileName] = wrapperMap
            }
            allConfigs[QsTileBackup.SECTION] = QsTileBackup.exportSection(context)

            gson.toJson(allConfigs)
        } catch (e: Exception) {
            "{}"
        }
    }

    fun resetKeysWithPrefixes(prefixes: List<String>) {
        val protected =
            setOf(
                KEY_GITHUB_ACCESS_TOKEN,
                KEY_GITHUB_WORKFLOW_TOKEN,
                KEY_SHIZUKU_AUTH_TOKEN,
                KEY_SNOOZE_DISCOVERED_CHANNELS,
                KEY_MAPS_DISCOVERED_CHANNELS,
                KEY_SHUT_UP_ORIGINAL_SETTINGS,
            )
        val editor = prefs.edit()
        prefs.all.keys
            .filter { key -> key !in protected && prefixes.any { key.startsWith(it) } }
            .forEach { editor.remove(it) }
        editor.apply()
    }

    /**
     * Executes the export configs operation.
     *
     * @param outputStream [java.io.OutputStream] Target output stream.
     */
    fun exportConfigs(outputStream: java.io.OutputStream) {
        try {
            val json = getAllConfigsAsJsonString()
            outputStream.write(json.toByteArray())
            outputStream.flush()
            outputStream.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Executes the import configs operation.
     *
     * @param inputStream [java.io.InputStream] Target input stream.
     * @param keepPrefs [Boolean] Target keep prefs.
     * @return The resulting Boolean data.
     */
    fun importConfigs(
        inputStream: java.io.InputStream,
        keepPrefs: Boolean,
    ): Boolean {
        return try {
            val json = inputStream.bufferedReader().use { it.readText() }
            val type = object : TypeToken<Map<String, Map<String, Map<String, Any>>>>() {}.type
            val allConfigs: Map<String, Map<String, Map<String, Any>>> =
                gson.fromJson(json, type) ?: emptyMap()

            allConfigs.forEach { (fileName, prefWrapper) ->
                if (fileName !in CONFIG_PREF_FILES) return@forEach
                val p = context.getSharedPreferences(fileName, Context.MODE_PRIVATE)

                // Preserve sensitive or volatile local state not present in backups
                val preservedValues = mutableMapOf<String, Any?>()
                val keysToPreserve =
                    listOf(
                        KEY_GITHUB_ACCESS_TOKEN,
                        KEY_GITHUB_WORKFLOW_TOKEN,
                        KEY_SHIZUKU_AUTH_TOKEN,
                        KEY_EXTERNAL_CONTROL_TOKEN,
                        KEY_UNSPLASH_ACCESS_KEY,
                        LEGACY_WEATHER_API_KEY_PREFIX,
                        "airsync_mac_connected",
                        KEY_SNOOZE_DISCOVERED_CHANNELS,
                        KEY_MAPS_DISCOVERED_CHANNELS,
                        KEY_SHUT_UP_ORIGINAL_SETTINGS,
                    )
                val deviceStateKeys =
                    p.all.keys.filter { it.startsWith("mac_battery_") || it.endsWith(QsTileBackup.ADDED_SUFFIX) }
                (keysToPreserve + deviceStateKeys).forEach { key ->
                    if (p.contains(key)) {
                        preservedValues[key] = p.all[key]
                    }
                }

                p
                    .edit()
                    .apply {
                        if (!keepPrefs) clear()

                        // Restore preserved values
                        preservedValues.forEach { (key, value) ->
                            if (value != null) {
                                when (value) {
                                    is Boolean -> putBoolean(key, value)
                                    is Int -> putInt(key, value)
                                    is Long -> putLong(key, value)
                                    is Float -> putFloat(key, value)
                                    is String -> putString(key, value)
                                    is Set<*> -> {
                                        @Suppress("UNCHECKED_CAST")
                                        putStringSet(key, value as Set<String>)
                                    }
                                }
                            }
                        }

                        prefWrapper.forEach { (key, item) ->
                            // Do not import sensitive keys from the file even if they exist there
                            if (key == KEY_GITHUB_ACCESS_TOKEN ||
                                key == KEY_GITHUB_WORKFLOW_TOKEN ||
                                key == KEY_SHIZUKU_AUTH_TOKEN ||
                                key == KEY_EXTERNAL_CONTROL_TOKEN ||
                                key == KEY_UNSPLASH_ACCESS_KEY ||
                                key == KEY_PENDING_QS_TILES ||
                                key.endsWith(QsTileBackup.ADDED_SUFFIX) ||
                                key.startsWith(LEGACY_WEATHER_API_KEY_PREFIX)
                            ) {
                                return@forEach
                            }
                            val itemType = item["type"] as? String
                            val itemValue = item["value"]

                            if (itemType != null && itemValue != null) {
                                try {
                                    when (itemType) {
                                        "Boolean" -> putBoolean(key, itemValue as Boolean)
                                        "Int" -> putInt(key, (itemValue as Double).toInt())
                                        "Long" -> putLong(key, (itemValue as Double).toLong())
                                        "Float" -> putFloat(key, (itemValue as Double).toFloat())
                                        "String" -> putString(key, itemValue as String)
                                        "StringSet" -> {
                                            @Suppress("UNCHECKED_CAST")
                                            putStringSet(key, (itemValue as List<String>).toSet())
                                        }
                                    }
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            }
                        }
                    }.apply()
            }
            val backupTiles = QsTileBackup.fromConfigs(allConfigs).filterKeys { QsTileBackup.resolve(context, it) != null }
            if (backupTiles.isNotEmpty()) savePendingQsTiles(backupTiles)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        } finally {
            try {
                inputStream.close()
            } catch (e: Exception) {
            }
        }
    }

    /**
     * Executes the get bluetooth devices battery operation.
     * @return The resulting List<com data.
     */
    fun getBluetoothDevicesBattery(): List<com.sameerasw.essentials.utils.BluetoothBatteryUtils.BluetoothDeviceBattery> {
        val json = prefs.getString(KEY_BLUETOOTH_DEVICES_BATTERY, null) ?: return emptyList()
        return try {
            gson
                .fromJson(
                    json,
                    Array<com.sameerasw.essentials.utils.BluetoothBatteryUtils.BluetoothDeviceBattery>::class.java,
                ).toList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * Executes the save bluetooth devices battery operation.
     *
     * @param devices [List<com.sameerasw.essentials.utils.BluetoothBatteryUtils.BluetoothDeviceBattery>] Target devices.
     */
    fun saveBluetoothDevicesBattery(devices: List<com.sameerasw.essentials.utils.BluetoothBatteryUtils.BluetoothDeviceBattery>) {
        val json = gson.toJson(devices)
        putString(KEY_BLUETOOTH_DEVICES_BATTERY, json)
    }

    /**
     * Executes the is bluetooth devices enabled operation.
     * @return The resulting Boolean data.
     */
    fun isBatteryShowPercentageEnabled(): Boolean = getBoolean(KEY_BATTERY_SHOW_PERCENTAGE, false)

    fun setBatteryShowPercentageEnabled(enabled: Boolean) = putBoolean(KEY_BATTERY_SHOW_PERCENTAGE, enabled)

    fun isBatterySeparateChannelsEnabled(): Boolean = getBoolean(KEY_BATTERY_SEPARATE_CHANNELS, false)

    fun setBatterySeparateChannelsEnabled(enabled: Boolean) = putBoolean(KEY_BATTERY_SEPARATE_CHANNELS, enabled)

    fun isBluetoothDevicesEnabled(): Boolean = getBoolean(KEY_SHOW_BLUETOOTH_DEVICES, false)

    /**
     * Executes the set bluetooth devices enabled operation.
     *
     * @param enabled [Boolean] Target enabled.
     */
    fun setBluetoothDevicesEnabled(enabled: Boolean) = putBoolean(KEY_SHOW_BLUETOOTH_DEVICES, enabled)

    /**
     * Executes the get battery widget max devices operation.
     * @return The resulting Int data.
     */
    fun getBatteryWidgetMaxDevices(): Int = getInt(KEY_BATTERY_WIDGET_MAX_DEVICES, 8)

    /**
     * Executes the set battery widget max devices operation.
     *
     * @param count [Int] Target count.
     */
    fun setBatteryWidgetMaxDevices(count: Int) = putInt(KEY_BATTERY_WIDGET_MAX_DEVICES, count)

    /**
     * Executes the is battery widget background enabled operation.
     * @return The resulting Boolean data.
     */
    fun isBatteryWidgetBackgroundEnabled(): Boolean = getBoolean(KEY_BATTERY_WIDGET_BACKGROUND_ENABLED, true)

    /**
     * Executes the set battery widget background enabled operation.
     *
     * @param enabled [Boolean] Target enabled.
     */
    fun setBatteryWidgetBackgroundEnabled(enabled: Boolean) = putBoolean(KEY_BATTERY_WIDGET_BACKGROUND_ENABLED, enabled)

    /**
     * Executes the get pinned features operation.
     * @return The resulting List<String> data.
     */
    fun getPinnedFeatures(): List<String> {
        val json = prefs.getString(KEY_PINNED_FEATURES, null)
        return if (json != null) {
            try {
                gson.fromJson(json, Array<String>::class.java).toList()
            } catch (e: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
    }

    /**
     * Executes the save pinned features operation.
     *
     * @param features [List<String>] Target features.
     */
    fun savePinnedFeatures(features: List<String>) {
        val json = gson.toJson(features)
        putString(KEY_PINNED_FEATURES, json)
    }

    fun getPendingQsTiles(): Map<String, QsTileBackup.Placement> =
        try {
            val type = object : TypeToken<Map<String, Map<String, Any>>>() {}.type
            val section: Map<String, Map<String, Any>>? = gson.fromJson(prefs.getString(KEY_PENDING_QS_TILES, null), type)
            QsTileBackup.fromSection(section.orEmpty())
        } catch (e: Exception) {
            emptyMap()
        }

    fun savePendingQsTiles(tiles: Map<String, QsTileBackup.Placement>) {
        if (tiles.isEmpty()) {
            remove(KEY_PENDING_QS_TILES)
        } else {
            putString(KEY_PENDING_QS_TILES, gson.toJson(QsTileBackup.toSection(tiles)))
        }
    }

    /**
     * Executes the get pinned qs tiles operation.
     * @return The resulting List<String> data.
     */
    fun getPinnedQsTiles(): List<String> {
        val json = prefs.getString(KEY_PINNED_QS_TILES, null)
        return if (json != null) {
            try {
                gson.fromJson(json, Array<String>::class.java).toList()
            } catch (e: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
    }

    /**
     * Executes the save pinned qs tiles operation.
     *
     * @param tiles [List<String>] Target tiles.
     */
    fun savePinnedQsTiles(tiles: List<String>) {
        val json = gson.toJson(tiles)
        putString(KEY_PINNED_QS_TILES, json)
    }

    /**
     * Executes the get recent searches operation.
     * @return The resulting List<com data.
     */
    fun getRecentSearches(): List<com.sameerasw.essentials.domain.model.SearchableItem> {
        val json = prefs.getString(KEY_RECENT_SEARCHES, null) ?: return emptyList()
        return try {
            val list = gson.fromJson(
                json,
                Array<com.sameerasw.essentials.domain.model.SearchableItem>::class.java,
            )?.toList() ?: emptyList()

            // Validate that every item has valid non-empty fields
            list.filter {
                @Suppress("SENSELESS_COMPARISON")
                it != null && !it.title.isNullOrBlank() && !it.featureKey.isNullOrBlank()
            }
        } catch (e: Throwable) {
            android.util.Log.e("SettingsRepository", "Failed to parse recent searches, clearing history: ${e.message}")
            remove(KEY_RECENT_SEARCHES)
            emptyList()
        }
    }

    /**
     * Executes the save recent searches operation.
     *
     * @param items [List<com.sameerasw.essentials.domain.model.SearchableItem>] Target items.
     */
    fun saveRecentSearches(items: List<com.sameerasw.essentials.domain.model.SearchableItem>) {
        val json = gson.toJson(items)
        putString(KEY_RECENT_SEARCHES, json)
    }

    /**
     * Executes the get tracked repos operation.
     * @return The resulting List<TrackedRepo> data.
     */
    fun getTrackedRepos(): List<TrackedRepo> {
        val json = prefs.getString(KEY_TRACKED_REPOS, null) ?: return emptyList()
        return try {
            gson.fromJson(json, Array<TrackedRepo>::class.java).toList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * Executes the save tracked repos operation.
     *
     * @param repos [List<TrackedRepo>] Target repos.
     */
    fun saveTrackedRepos(repos: List<TrackedRepo>) {
        val json = gson.toJson(repos)
        prefs.edit().putString(KEY_TRACKED_REPOS, json).apply()
    }

    /**
     * Executes the add or update tracked repo operation.
     *
     * @param repo [TrackedRepo] Target repo.
     */
    fun addOrUpdateTrackedRepo(repo: TrackedRepo) {
        val current = getTrackedRepos().toMutableList()
        val index = current.indexOfFirst { it.fullName == repo.fullName }
        if (index != -1) {
            current[index] = repo
        } else {
            current.add(repo)
        }
        saveTrackedRepos(current)
    }

    /**
     * Executes the is shut up attempt shizuku restart enabled operation.
     * @return The resulting Boolean data.
     */
    fun isShutUpAttemptShizukuRestartEnabled(): Boolean = getBoolean(KEY_SHUT_UP_ATTEMPT_SHIZUKU_RESTART, true)

    fun isOnlineHelpMediaEnabled(): Boolean = getBoolean(KEY_ONLINE_HELP_MEDIA, true)

    fun setOnlineHelpMediaEnabled(enabled: Boolean) = putBoolean(KEY_ONLINE_HELP_MEDIA, enabled)

    fun isShakeForHelpEnabled(): Boolean = getBoolean(KEY_SHAKE_FOR_HELP, true)

    fun setShakeForHelpEnabled(enabled: Boolean) = putBoolean(KEY_SHAKE_FOR_HELP, enabled)

    /**
     * Executes the set shut up attempt shizuku restart enabled operation.
     *
     * @param enabled [Boolean] Target enabled.
     */
    fun setShutUpAttemptShizukuRestartEnabled(enabled: Boolean) = putBoolean(KEY_SHUT_UP_ATTEMPT_SHIZUKU_RESTART, enabled)

    /**
     * Executes the get shut up restore delay operation.
     * @return The resulting Int data.
     */
    fun getShutUpRestoreDelay(): Int = getInt(KEY_SHUT_UP_RESTORE_DELAY, 10)

    /**
     * Executes the set shut up restore delay operation.
     *
     * @param delaySeconds [Int] Target delay seconds.
     */
    fun setShutUpRestoreDelay(delaySeconds: Int) = putInt(KEY_SHUT_UP_RESTORE_DELAY, delaySeconds)

    /**
     * Executes the get shut up restore mode operation.
     * @return The resulting String data.
     */
    fun getShutUpKeyboard(): String = prefs.getString(KEY_SHUT_UP_KEYBOARD, "") ?: ""

    fun setShutUpKeyboard(ime: String) = putString(KEY_SHUT_UP_KEYBOARD, ime)

    fun getShutUpRestoreMode(): String = prefs.getString(KEY_SHUT_UP_RESTORE_MODE, "Notify") ?: "Notify"

    /**
     * Executes the set shut up restore mode operation.
     *
     * @param mode [String] Target mode.
     */
    fun setShutUpRestoreMode(mode: String) = putString(KEY_SHUT_UP_RESTORE_MODE, mode)

    /**
     * Executes the get shizuku auth token operation.
     * @return The resulting String data.
     */
    fun getShizukuAuthToken(): String = prefs.getString(KEY_SHIZUKU_AUTH_TOKEN, "") ?: ""

    /**
     * Executes the set shizuku auth token operation.
     *
     * @param token [String] Target token.
     */
    fun setShizukuAuthToken(token: String) = putString(KEY_SHIZUKU_AUTH_TOKEN, token)

    /**
     * Executes the get pixel searchbar type operation.
     * @return The resulting String data.
     */
    fun getPixelSearchbarType(): String = prefs.getString(KEY_PIXEL_SEARCHBAR_TYPE, "searchbar") ?: "searchbar"

    /**
     * Executes the set pixel searchbar type operation.
     *
     * @param type [String] Target type.
     */
    fun setPixelSearchbarType(type: String) = putString(KEY_PIXEL_SEARCHBAR_TYPE, type)

    /**
     * Executes the get pixel searchbar date format operation.
     * @return The resulting String data.
     */
    fun getPixelSearchbarDateFormat(): String = prefs.getString(KEY_PIXEL_SEARCHBAR_DATE_FORMAT, "EEEE, MMMM d") ?: "EEEE, MMMM d"

    /**
     * Executes the set pixel searchbar date format operation.
     *
     * @param format [String] Target format.
     */
    fun setPixelSearchbarDateFormat(format: String) = putString(KEY_PIXEL_SEARCHBAR_DATE_FORMAT, format)

    /**
     * Executes the get pixel searchbar background pill operation.
     * @return The resulting Boolean data.
     */
    fun getPixelSearchbarBackgroundPill(): Boolean = prefs.getBoolean(KEY_PIXEL_SEARCHBAR_BACKGROUND_PILL, false)

    /**
     * Executes the set pixel searchbar background pill operation.
     *
     * @param enabled [Boolean] Target enabled.
     */
    fun setPixelSearchbarBackgroundPill(enabled: Boolean) = putBoolean(KEY_PIXEL_SEARCHBAR_BACKGROUND_PILL, enabled)

    /**
     * Executes the get pixel searchbar widget id operation.
     * @return The resulting Int data.
     */
    fun getPixelSearchbarWidgetId(): Int =
        prefs.getInt(
            KEY_PIXEL_SEARCHBAR_WIDGET_ID,
            android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID,
        )

    /**
     * Executes the set pixel searchbar widget id operation.
     *
     * @param id [Int] Target id.
     */
    fun setPixelSearchbarWidgetId(id: Int) = prefs.edit().putInt(KEY_PIXEL_SEARCHBAR_WIDGET_ID, id).apply()

    /**
     * Executes the get pixel searchbar widget provider operation.
     * @return The resulting String? data.
     */
    fun getPixelSearchbarWidgetProvider(): String? = prefs.getString(KEY_PIXEL_SEARCHBAR_WIDGET_PROVIDER, null)

    /**
     * Executes the set pixel searchbar widget provider operation.
     *
     * @param provider [String?] Target provider.
     */
    fun setPixelSearchbarWidgetProvider(provider: String?) =
        if (provider == null) {
            prefs.edit().remove(KEY_PIXEL_SEARCHBAR_WIDGET_PROVIDER).apply()
        } else {
            putString(KEY_PIXEL_SEARCHBAR_WIDGET_PROVIDER, provider)
        }

    /**
     * Executes the get pixel searchbar scraped line1 operation.
     * @return The resulting String data.
     */
    fun getPixelSearchbarScrapedLine1(): String = prefs.getString(KEY_PIXEL_SEARCHBAR_SCRAPED_LINE1, "") ?: ""

    /**
     * Executes the set pixel searchbar scraped line1 operation.
     *
     * @param text [String] Target text.
     */
    fun setPixelSearchbarScrapedLine1(text: String) = putString(KEY_PIXEL_SEARCHBAR_SCRAPED_LINE1, text)

    /**
     * Executes the get pixel searchbar scraped line2 operation.
     * @return The resulting String data.
     */
    fun getPixelSearchbarScrapedLine2(): String = prefs.getString(KEY_PIXEL_SEARCHBAR_SCRAPED_LINE2, "") ?: ""

    /**
     * Executes the set pixel searchbar scraped line2 operation.
     *
     * @param text [String] Target text.
     */
    fun setPixelSearchbarScrapedLine2(text: String) = putString(KEY_PIXEL_SEARCHBAR_SCRAPED_LINE2, text)

    /**
     * Executes the get pixel searchbar widget padding h operation.
     * @return The resulting Int data.
     */
    fun getPixelSearchbarWidgetPaddingH(): Int = prefs.getInt(KEY_PIXEL_SEARCHBAR_WIDGET_PADDING_H, 0)

    /**
     * Executes the set pixel searchbar widget padding h operation.
     *
     * @param value [Int] Target value.
     */
    fun setPixelSearchbarWidgetPaddingH(value: Int) = prefs.edit().putInt(KEY_PIXEL_SEARCHBAR_WIDGET_PADDING_H, value).apply()

    /**
     * Executes the get pixel searchbar widget padding v operation.
     * @return The resulting Int data.
     */
    fun getPixelSearchbarWidgetPaddingV(): Int = prefs.getInt(KEY_PIXEL_SEARCHBAR_WIDGET_PADDING_V, 0)

    /**
     * Executes the set pixel searchbar widget padding v operation.
     *
     * @param value [Int] Target value.
     */
    fun setPixelSearchbarWidgetPaddingV(value: Int) = prefs.edit().putInt(KEY_PIXEL_SEARCHBAR_WIDGET_PADDING_V, value).apply()

    /**
     * Executes the get pixel searchbar tap action enabled operation.
     * @return The resulting Boolean data.
     */
    fun getPixelSearchbarTapActionEnabled(): Boolean = prefs.getBoolean(KEY_PIXEL_SEARCHBAR_TAP_ACTION_ENABLED, true)

    /**
     * Executes the set pixel searchbar tap action enabled operation.
     *
     * @param enabled [Boolean] Target enabled.
     */
    fun setPixelSearchbarTapActionEnabled(enabled: Boolean) = putBoolean(KEY_PIXEL_SEARCHBAR_TAP_ACTION_ENABLED, enabled)

    /**
     * Executes the get pixel searchbar widget revision operation.
     * @return The resulting Int data.
     */
    fun getPixelSearchbarWidgetRevision(): Int = prefs.getInt(KEY_PIXEL_SEARCHBAR_WIDGET_REVISION, 0)

    /**
     * Executes the increment pixel searchbar widget revision operation.
     */
    fun incrementPixelSearchbarWidgetRevision() {
        val current = getPixelSearchbarWidgetRevision()
        prefs.edit().putInt(KEY_PIXEL_SEARCHBAR_WIDGET_REVISION, current + 1).apply()
        com.sameerasw.essentials.services.widgets.SearchbarRenderState.bump()
    }

    /**
     * Executes the get pixel searchbar music title operation.
     * @return The resulting String data.
     */
    fun getPixelSearchbarMusicTitle(): String = prefs.getString(KEY_PIXEL_SEARCHBAR_MUSIC_TITLE, "") ?: ""

    /**
     * Executes the set pixel searchbar music title operation.
     *
     * @param value [String] Target value.
     */
    fun setPixelSearchbarMusicTitle(value: String) = putString(KEY_PIXEL_SEARCHBAR_MUSIC_TITLE, value)

    /**
     * Executes the get pixel searchbar music artist operation.
     * @return The resulting String data.
     */
    fun getPixelSearchbarMusicArtist(): String = prefs.getString(KEY_PIXEL_SEARCHBAR_MUSIC_ARTIST, "") ?: ""

    /**
     * Executes the set pixel searchbar music artist operation.
     *
     * @param value [String] Target value.
     */
    fun setPixelSearchbarMusicArtist(value: String) = putString(KEY_PIXEL_SEARCHBAR_MUSIC_ARTIST, value)

    /**
     * Executes the get pixel searchbar music package operation.
     * @return The resulting String data.
     */
    fun getPixelSearchbarMusicPackage(): String = prefs.getString(KEY_PIXEL_SEARCHBAR_MUSIC_PACKAGE, "") ?: ""

    /**
     * Executes the set pixel searchbar music package operation.
     *
     * @param value [String] Target value.
     */
    fun setPixelSearchbarMusicPackage(value: String) = putString(KEY_PIXEL_SEARCHBAR_MUSIC_PACKAGE, value)

    /**
     * Executes the get edge lighting sweep selected shapes operation.
     * @return The resulting Set<String> data.
     */
    fun getEdgeLightingSweepSelectedShapes(): Set<String> {
        val defaultShapes =
            com.sameerasw.essentials.utils.AmbientMusicShapeHelper.allShapesWithNames
                .map { it.first }
                .toSet()
        val json = prefs.getString(KEY_EDGE_LIGHTING_SWEEP_SELECTED_SHAPES, null)
        return if (json != null) {
            try {
                gson.fromJson(json, Array<String>::class.java).toSet()
            } catch (e: Exception) {
                defaultShapes
            }
        } else {
            defaultShapes
        }
    }

    /**
     * Executes the save edge lighting sweep selected shapes operation.
     *
     * @param shapes [Set<String>] Target shapes.
     */
    fun saveEdgeLightingSweepSelectedShapes(shapes: Set<String>) {
        val json = gson.toJson(shapes)
        putString(KEY_EDGE_LIGHTING_SWEEP_SELECTED_SHAPES, json)
    }

    /**
     * Executes the remove tracked repo operation.
     *
     * @param fullName [String] Target full name.
     */
    fun removeTrackedRepo(fullName: String) {
        val current = getTrackedRepos().toMutableList()
        current.removeAll { it.fullName == fullName }
        saveTrackedRepos(current)
    }

    /**
     * Executes the get git hub token operation.
     * @return The resulting String? data.
     */
    fun getGitHubToken(): String? = prefs.getString(KEY_GITHUB_ACCESS_TOKEN, null)

    /**
     * Executes the save git hub token operation.
     *
     * @param token [String?] Target token.
     */
    fun saveGitHubToken(token: String?) {
        prefs.edit().putString(KEY_GITHUB_ACCESS_TOKEN, token).apply()
    }

    // observe token changes
    val gitHubToken: Flow<String?> =
        callbackFlow {
            val listener =
                SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                    if (key == KEY_GITHUB_ACCESS_TOKEN) {
                        trySend(getString(KEY_GITHUB_ACCESS_TOKEN))
                    }
                }
            trySend(getString(KEY_GITHUB_ACCESS_TOKEN))
            prefs.registerOnSharedPreferenceChangeListener(listener)
            awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
        }

    /**
     * Executes the get git hub workflow token operation.
     * @return The resulting String? data.
     */
    fun getGitHubWorkflowToken(): String? = prefs.getString(KEY_GITHUB_WORKFLOW_TOKEN, null)

    /**
     * Executes the save git hub workflow token operation.
     *
     * @param token [String?] Target token.
     */
    fun saveGitHubWorkflowToken(token: String?) {
        prefs.edit().putString(KEY_GITHUB_WORKFLOW_TOKEN, token).apply()
    }

    val gitHubWorkflowToken: Flow<String?> =
        callbackFlow {
            val listener =
                SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                    if (key == KEY_GITHUB_WORKFLOW_TOKEN) {
                        trySend(getString(KEY_GITHUB_WORKFLOW_TOKEN))
                    }
                }
            trySend(getString(KEY_GITHUB_WORKFLOW_TOKEN))
            prefs.registerOnSharedPreferenceChangeListener(listener)
            awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
        }

    /**
     * Executes the save git hub user operation.
     *
     * @param user [GitHubUser?] Target user.
     */
    fun saveGitHubUser(user: GitHubUser?) {
        if (user == null) {
            prefs.edit().remove(KEY_GITHUB_USER_PROFILE).apply()
        } else {
            val json = gson.toJson(user)
            prefs.edit().putString(KEY_GITHUB_USER_PROFILE, json).apply()
        }
    }

    /**
     * Executes the get git hub user operation.
     * @return The resulting GitHubUser? data.
     */
    fun getGitHubUser(): GitHubUser? {
        val json = prefs.getString(KEY_GITHUB_USER_PROFILE, null) ?: return null
        return try {
            gson.fromJson(json, GitHubUser::class.java)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Executes the is user dictionary enabled operation.
     * @return The resulting Boolean data.
     */
    fun isUserDictionaryEnabled(): Boolean = getBoolean(KEY_USER_DICTIONARY_ENABLED, false)

    /**
     * Executes the set user dictionary enabled operation.
     *
     * @param enabled [Boolean] Target enabled.
     */
    fun setUserDictionaryEnabled(enabled: Boolean) = putBoolean(KEY_USER_DICTIONARY_ENABLED, enabled)

    /**
     * Executes the is accented characters enabled operation.
     * @return The resulting Boolean data.
     */
    fun isAccentedCharactersEnabled(): Boolean = getBoolean(KEY_KEYBOARD_ACCENTED_CHARACTERS, false)

    /**
     * Executes the set accented characters enabled operation.
     *
     * @param enabled [Boolean] Target enabled.
     */
    fun setAccentedCharactersEnabled(enabled: Boolean) = putBoolean(KEY_KEYBOARD_ACCENTED_CHARACTERS, enabled)

    /**
     * Executes the is battery notification enabled operation.
     * @return The resulting Boolean data.
     */
    fun isBatteryNotificationEnabled(): Boolean = getBoolean(KEY_BATTERY_NOTIFICATION_ENABLED, false)

    /**
     * Executes the set battery notification enabled operation.
     *
     * @param enabled [Boolean] Target enabled.
     */
    fun setBatteryNotificationEnabled(enabled: Boolean) = putBoolean(KEY_BATTERY_NOTIFICATION_ENABLED, enabled)

    /**
     * Executes the is enable unsupported features operation.
     * @return The resulting Boolean data.
     */
    fun isEnableUnsupportedFeatures(): Boolean = getBoolean(KEY_ENABLE_UNSUPPORTED_FEATURES, false)

    /**
     * Executes the set enable unsupported features operation.
     *
     * @param enabled [Boolean] Target enabled.
     */
    fun setEnableUnsupportedFeatures(enabled: Boolean) {
        putBoolean(KEY_ENABLE_UNSUPPORTED_FEATURES, enabled)
        syncTorchRestriction()
    }

    fun isForceFlashlightControls(): Boolean = getBoolean(KEY_FORCE_FLASHLIGHT_CONTROLS, false)

    fun setForceFlashlightControls(enabled: Boolean) {
        putBoolean(KEY_FORCE_FLASHLIGHT_CONTROLS, enabled)
        syncTorchRestriction()
    }

    fun syncTorchRestriction() {
        com.sameerasw.essentials.utils.DeviceUtils.torchRestrictionLifted =
            isEnableUnsupportedFeatures() && isForceFlashlightControls()
    }

    fun getIslandHideIcons(): Set<String> =
        getString(KEY_ISLAND_HIDE_ICONS, "")?.split(",")?.filter { it.isNotBlank() }?.toSet().orEmpty()

    fun setIslandHideIcons(icons: Set<String>) = putString(KEY_ISLAND_HIDE_ICONS, icons.joinToString(","))

    fun isShowLegacyFeatures(): Boolean = getBoolean(KEY_SHOW_LEGACY_FEATURES, true)

    fun setShowLegacyFeatures(enabled: Boolean) = putBoolean(KEY_SHOW_LEGACY_FEATURES, enabled)

    // Live Wallpaper Helpers
    private val liveWallpaperPrefs: SharedPreferences by lazy {
        context.getSharedPreferences(LIVE_WALLPAPER_PREFS_NAME, Context.MODE_PRIVATE)
    }

    /**
     * Executes the get live wallpaper selected video operation.
     * @return The resulting String data.
     */
    fun getLiveWallpaperSelectedVideo(): String =
        liveWallpaperPrefs.getString(
            KEY_LIVE_WALLPAPER_SELECTED_VIDEO,
            LIVE_WALLPAPER_DEFAULT_VIDEO,
        )
            ?: LIVE_WALLPAPER_DEFAULT_VIDEO

    /**
     * Executes the save live wallpaper selected video operation.
     *
     * @param video [String] Target video.
     */
    fun saveLiveWallpaperSelectedVideo(video: String) =
        liveWallpaperPrefs.edit().putString(KEY_LIVE_WALLPAPER_SELECTED_VIDEO, video).apply()

    /**
     * Executes the get live wallpaper playback trigger operation.
     * @return The resulting String data.
     */
    fun registerLiveWallpaperPrefsListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        liveWallpaperPrefs.registerOnSharedPreferenceChangeListener(listener)

    fun unregisterLiveWallpaperPrefsListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        liveWallpaperPrefs.unregisterOnSharedPreferenceChangeListener(listener)

    fun isLiveWallpaperDailyImageSelected(): Boolean = getLiveWallpaperSelectedVideo() == LIVE_WALLPAPER_DAILY_IMAGE

    fun getLiveWallpaperImageSource(): String =
        liveWallpaperPrefs.getString(KEY_LIVE_WALLPAPER_IMAGE_SOURCE, LIVE_WALLPAPER_SOURCE_DAILY) ?: LIVE_WALLPAPER_SOURCE_DAILY

    fun setLiveWallpaperImageSource(source: String) =
        liveWallpaperPrefs.edit().putString(KEY_LIVE_WALLPAPER_IMAGE_SOURCE, source).apply()

    fun isLiveWallpaperCustomImageSource(): Boolean = getLiveWallpaperImageSource() == LIVE_WALLPAPER_SOURCE_CUSTOM

    fun bumpLiveWallpaperCustomImageVersion() =
        liveWallpaperPrefs.edit().putLong(KEY_LIVE_WALLPAPER_CUSTOM_IMAGE_VERSION, System.currentTimeMillis()).apply()

    fun isLiveWallpaperProgressiveBlurEnabled(): Boolean =
        liveWallpaperPrefs.getBoolean(KEY_LIVE_WALLPAPER_PROGRESSIVE_BLUR, false)

    fun setLiveWallpaperProgressiveBlurEnabled(enabled: Boolean) =
        liveWallpaperPrefs.edit().putBoolean(KEY_LIVE_WALLPAPER_PROGRESSIVE_BLUR, enabled).apply()

    fun isLiveWallpaperDockEnabled(): Boolean = liveWallpaperPrefs.getBoolean(KEY_LIVE_WALLPAPER_DOCK, false)

    fun setLiveWallpaperDockEnabled(enabled: Boolean) =
        liveWallpaperPrefs.edit().putBoolean(KEY_LIVE_WALLPAPER_DOCK, enabled).apply()

    fun getLiveWallpaperDockPadding(): Float =
        liveWallpaperPrefs.getFloat(KEY_LIVE_WALLPAPER_DOCK_PADDING, LIVE_WALLPAPER_DOCK_PADDING_DEFAULT)

    fun setLiveWallpaperDockPadding(padding: Float) =
        liveWallpaperPrefs.edit().putFloat(KEY_LIVE_WALLPAPER_DOCK_PADDING, padding).apply()

    fun getLiveWallpaperDockPaddingX(): Float =
        liveWallpaperPrefs.getFloat(KEY_LIVE_WALLPAPER_DOCK_PADDING_X, getLiveWallpaperDockPadding())

    fun setLiveWallpaperDockPaddingX(padding: Float) =
        liveWallpaperPrefs.edit().putFloat(KEY_LIVE_WALLPAPER_DOCK_PADDING_X, padding).apply()

    fun getLiveWallpaperDockPaddingY(): Float =
        liveWallpaperPrefs.getFloat(KEY_LIVE_WALLPAPER_DOCK_PADDING_Y, getLiveWallpaperDockPadding())

    fun setLiveWallpaperDockPaddingY(padding: Float) =
        liveWallpaperPrefs.edit().putFloat(KEY_LIVE_WALLPAPER_DOCK_PADDING_Y, padding).apply()

    fun getLiveWallpaperDockOpacity(): Float =
        liveWallpaperPrefs.getFloat(KEY_LIVE_WALLPAPER_DOCK_OPACITY, LIVE_WALLPAPER_DOCK_OPACITY_DEFAULT)

    fun setLiveWallpaperDockOpacity(opacity: Float) =
        liveWallpaperPrefs.edit().putFloat(KEY_LIVE_WALLPAPER_DOCK_OPACITY, opacity).apply()

    fun getLiveWallpaperDockCornerRadius(): Float =
        liveWallpaperPrefs.getFloat(KEY_LIVE_WALLPAPER_DOCK_CORNER_RADIUS, LIVE_WALLPAPER_DOCK_CORNER_RADIUS_DEFAULT)

    fun setLiveWallpaperDockCornerRadius(radius: Float) =
        liveWallpaperPrefs.edit().putFloat(KEY_LIVE_WALLPAPER_DOCK_CORNER_RADIUS, radius).apply()

    fun getLiveWallpaperGlassBlur(): Float =
        liveWallpaperPrefs.getFloat(KEY_LIVE_WALLPAPER_GLASS_BLUR, LIVE_WALLPAPER_GLASS_BLUR_DEFAULT)

    fun setLiveWallpaperGlassBlur(radius: Float) =
        liveWallpaperPrefs.edit().putFloat(KEY_LIVE_WALLPAPER_GLASS_BLUR, radius).apply()

    fun isLiveWallpaperGlassStrongTint(): Boolean =
        liveWallpaperPrefs.getBoolean(KEY_LIVE_WALLPAPER_GLASS_STRONG_TINT, false)

    fun setLiveWallpaperGlassStrongTint(enabled: Boolean) =
        liveWallpaperPrefs.edit().putBoolean(KEY_LIVE_WALLPAPER_GLASS_STRONG_TINT, enabled).apply()

    fun isLiveWallpaperClockEnabled(): Boolean = liveWallpaperPrefs.getBoolean(KEY_LIVE_WALLPAPER_CLOCK, false)

    fun setLiveWallpaperClockEnabled(enabled: Boolean) =
        liveWallpaperPrefs.edit().putBoolean(KEY_LIVE_WALLPAPER_CLOCK, enabled).apply()

    fun isLiveWallpaperClockBehindSubject(): Boolean =
        liveWallpaperPrefs.getBoolean(KEY_LIVE_WALLPAPER_CLOCK_BEHIND_SUBJECT, false)

    fun setLiveWallpaperClockBehindSubject(enabled: Boolean) =
        liveWallpaperPrefs.edit().putBoolean(KEY_LIVE_WALLPAPER_CLOCK_BEHIND_SUBJECT, enabled).apply()

    fun isLiveWallpaperClockAutoPosition(): Boolean =
        liveWallpaperPrefs.getBoolean(KEY_LIVE_WALLPAPER_CLOCK_AUTO_POSITION, false)

    fun setLiveWallpaperClockAutoPosition(enabled: Boolean) =
        liveWallpaperPrefs.edit().putBoolean(KEY_LIVE_WALLPAPER_CLOCK_AUTO_POSITION, enabled).apply()

    fun getLiveWallpaperClockSize(): Float =
        liveWallpaperPrefs.getFloat(KEY_LIVE_WALLPAPER_CLOCK_SIZE, LIVE_WALLPAPER_CLOCK_SIZE_DEFAULT)

    fun setLiveWallpaperClockSize(size: Float) =
        liveWallpaperPrefs.edit().putFloat(KEY_LIVE_WALLPAPER_CLOCK_SIZE, size).apply()

    fun getLiveWallpaperClockWeight(): Float =
        liveWallpaperPrefs.getFloat(KEY_LIVE_WALLPAPER_CLOCK_WEIGHT, LIVE_WALLPAPER_CLOCK_WEIGHT_DEFAULT)

    fun setLiveWallpaperClockWeight(weight: Float) =
        liveWallpaperPrefs.edit().putFloat(KEY_LIVE_WALLPAPER_CLOCK_WEIGHT, weight).apply()

    fun getLiveWallpaperClockWidth(): Float =
        liveWallpaperPrefs.getFloat(KEY_LIVE_WALLPAPER_CLOCK_WIDTH, LIVE_WALLPAPER_CLOCK_WIDTH_DEFAULT)

    fun setLiveWallpaperClockWidth(width: Float) =
        liveWallpaperPrefs.edit().putFloat(KEY_LIVE_WALLPAPER_CLOCK_WIDTH, width).apply()

    fun getLiveWallpaperClockRound(): Float =
        liveWallpaperPrefs.getFloat(KEY_LIVE_WALLPAPER_CLOCK_ROUND, LIVE_WALLPAPER_CLOCK_ROUND_DEFAULT)

    fun setLiveWallpaperClockRound(round: Float) =
        liveWallpaperPrefs.edit().putFloat(KEY_LIVE_WALLPAPER_CLOCK_ROUND, round).apply()

    fun isLiveWallpaperClock24h(): Boolean = liveWallpaperPrefs.getBoolean(KEY_LIVE_WALLPAPER_CLOCK_24H, true)

    fun setLiveWallpaperClock24h(enabled: Boolean) =
        liveWallpaperPrefs.edit().putBoolean(KEY_LIVE_WALLPAPER_CLOCK_24H, enabled).apply()

    fun getLiveWallpaperClockPosition(): Float =
        liveWallpaperPrefs.getFloat(KEY_LIVE_WALLPAPER_CLOCK_POSITION, LIVE_WALLPAPER_CLOCK_POSITION_DEFAULT)

    fun setLiveWallpaperClockPosition(position: Float) =
        liveWallpaperPrefs.edit().putFloat(KEY_LIVE_WALLPAPER_CLOCK_POSITION, position).apply()

    fun getLiveWallpaperClockGrade(): Float =
        liveWallpaperPrefs.getFloat(KEY_LIVE_WALLPAPER_CLOCK_GRADE, LIVE_WALLPAPER_CLOCK_GRADE_DEFAULT)

    fun setLiveWallpaperClockGrade(value: Float) =
        liveWallpaperPrefs.edit().putFloat(KEY_LIVE_WALLPAPER_CLOCK_GRADE, value).apply()

    fun getLiveWallpaperClockSlant(): Float =
        liveWallpaperPrefs.getFloat(KEY_LIVE_WALLPAPER_CLOCK_SLANT, LIVE_WALLPAPER_CLOCK_SLANT_DEFAULT)

    fun setLiveWallpaperClockSlant(value: Float) =
        liveWallpaperPrefs.edit().putFloat(KEY_LIVE_WALLPAPER_CLOCK_SLANT, value).apply()

    fun getLiveWallpaperClockStretch(): Float =
        liveWallpaperPrefs.getFloat(KEY_LIVE_WALLPAPER_CLOCK_STRETCH, LIVE_WALLPAPER_CLOCK_STRETCH_DEFAULT)

    fun setLiveWallpaperClockStretch(value: Float) =
        liveWallpaperPrefs.edit().putFloat(KEY_LIVE_WALLPAPER_CLOCK_STRETCH, value).apply()

    fun getLiveWallpaperClockLetterSpacing(): Float =
        liveWallpaperPrefs.getFloat(KEY_LIVE_WALLPAPER_CLOCK_LETTER_SPACING, LIVE_WALLPAPER_CLOCK_LETTER_SPACING_DEFAULT)

    fun setLiveWallpaperClockLetterSpacing(value: Float) =
        liveWallpaperPrefs.edit().putFloat(KEY_LIVE_WALLPAPER_CLOCK_LETTER_SPACING, value).apply()

    fun getLiveWallpaperClockHorizontalPosition(): Float =
        liveWallpaperPrefs.getFloat(KEY_LIVE_WALLPAPER_CLOCK_HORIZONTAL_POSITION, LIVE_WALLPAPER_CLOCK_HORIZONTAL_POSITION_DEFAULT)

    fun setLiveWallpaperClockHorizontalPosition(value: Float) =
        liveWallpaperPrefs.edit().putFloat(KEY_LIVE_WALLPAPER_CLOCK_HORIZONTAL_POSITION, value).apply()

    fun getLiveWallpaperAlbumArtMode(): String =
        liveWallpaperPrefs.getString(KEY_LIVE_WALLPAPER_ALBUM_ART, LIVE_WALLPAPER_ALBUM_ART_NONE) ?: LIVE_WALLPAPER_ALBUM_ART_NONE

    fun setLiveWallpaperAlbumArtMode(mode: String) =
        liveWallpaperPrefs.edit().putString(KEY_LIVE_WALLPAPER_ALBUM_ART, mode).apply()

    fun isLiveWallpaperZoomEffectEnabled(): Boolean =
        liveWallpaperPrefs.getBoolean(KEY_LIVE_WALLPAPER_ZOOM_EFFECT, false)

    fun setLiveWallpaperZoomEffectEnabled(enabled: Boolean) =
        liveWallpaperPrefs.edit().putBoolean(KEY_LIVE_WALLPAPER_ZOOM_EFFECT, enabled).apply()

    fun getLiveWallpaperProgressiveBlurHeight(): Float =
        liveWallpaperPrefs.getFloat(
            KEY_LIVE_WALLPAPER_PROGRESSIVE_BLUR_HEIGHT,
            LIVE_WALLPAPER_PROGRESSIVE_BLUR_HEIGHT_DEFAULT,
        )

    fun setLiveWallpaperProgressiveBlurHeight(height: Float) =
        liveWallpaperPrefs.edit().putFloat(KEY_LIVE_WALLPAPER_PROGRESSIVE_BLUR_HEIGHT, height).apply()

    fun getLiveWallpaperPlaybackTrigger(): String =
        liveWallpaperPrefs.getString(
            KEY_LIVE_WALLPAPER_PLAYBACK_TRIGGER,
            LIVE_WALLPAPER_TRIGGER_UNLOCK,
        )
            ?: LIVE_WALLPAPER_TRIGGER_UNLOCK

    /**
     * Executes the save live wallpaper playback trigger operation.
     *
     * @param trigger [String] Target trigger.
     */
    fun saveLiveWallpaperPlaybackTrigger(trigger: String) =
        liveWallpaperPrefs.edit().putString(KEY_LIVE_WALLPAPER_PLAYBACK_TRIGGER, trigger).apply()

    fun isLiveWallpaperLoopEnabled(): Boolean = liveWallpaperPrefs.getBoolean(KEY_LIVE_WALLPAPER_LOOP, false)

    fun setLiveWallpaperLoopEnabled(enabled: Boolean) = liveWallpaperPrefs.edit().putBoolean(KEY_LIVE_WALLPAPER_LOOP, enabled).apply()

    /**
     * Executes the get live wallpaper custom videos operation.
     * @return The resulting List<String> data.
     */
    fun getLiveWallpaperCustomVideos(): List<String> {
        val stored = liveWallpaperPrefs.getString(KEY_LIVE_WALLPAPER_CUSTOM_VIDEOS, "") ?: ""
        val delimiter = if (!stored.contains("\n") && stored.contains(",")) "," else "\n"
        return stored
            .split(delimiter)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    /**
     * Executes the save live wallpaper custom videos operation.
     *
     * @param videos [List<String>] Target videos.
     */
    fun saveLiveWallpaperCustomVideos(videos: List<String>) =
        liveWallpaperPrefs
            .edit()
            .putString(
                KEY_LIVE_WALLPAPER_CUSTOM_VIDEOS,
                videos.filter { it.isNotEmpty() }.distinct().joinToString("\n"),
            ).apply()

    /**
     * Executes the add live wallpaper custom video operation.
     *
     * @param uri [String] Target uri.
     */
    fun addLiveWallpaperCustomVideo(uri: String) {
        val current = getLiveWallpaperCustomVideos().toMutableList()
        if (current.contains(uri)) {
            current.remove(uri)
        }
        current.add(0, uri)
        saveLiveWallpaperCustomVideos(if (current.size > 5) current.take(5) else current)
    }

    /**
     * Executes the get live wallpaper available videos operation.
     * @return The resulting List<String> data.
     */
    fun getLiveWallpaperAvailableVideos(): List<String> {
        val raws =
            com.sameerasw.essentials.R.raw::class.java.fields.mapNotNull { field ->
                try {
                    if (field.name.startsWith("loop_")) field.name else null
                } catch (e: Exception) {
                    null
                }
            }
        return (raws + getLiveWallpaperCustomVideos()).filter { it.isNotBlank() }.distinct()
    }

    /**
     * Executes the remove live wallpaper custom video operation.
     *
     * @param videoUri [String] Target video uri.
     */
    fun removeLiveWallpaperCustomVideo(videoUri: String) {
        val current = getLiveWallpaperCustomVideos().toMutableList()
        val removed = current.removeAll { it == videoUri || it.isBlank() }
        if (removed) {
            saveLiveWallpaperCustomVideos(current)
            // If the removed video was selected, revert to default
            if (getLiveWallpaperSelectedVideo() == videoUri) {
                saveLiveWallpaperSelectedVideo(LIVE_WALLPAPER_DEFAULT_VIDEO)
            }
        }
    }

    /**
     * Executes the get daily wallpaper apply home operation.
     * @return The resulting Boolean data.
     */
    fun getDailyWallpaperApplyHome(): Boolean = getBoolean(KEY_DAILY_WALLPAPER_APPLY_HOME, true)

    /**
     * Executes the set daily wallpaper apply home operation.
     *
     * @param value [Boolean] Target value.
     */
    fun setDailyWallpaperApplyHome(value: Boolean) = putBoolean(KEY_DAILY_WALLPAPER_APPLY_HOME, value)

    /**
     * Executes the get daily wallpaper apply lock operation.
     * @return The resulting Boolean data.
     */
    fun getDailyWallpaperApplyLock(): Boolean = getBoolean(KEY_DAILY_WALLPAPER_APPLY_LOCK, true)

    /**
     * Executes the set daily wallpaper apply lock operation.
     *
     * @param value [Boolean] Target value.
     */
    fun setDailyWallpaperApplyLock(value: Boolean) = putBoolean(KEY_DAILY_WALLPAPER_APPLY_LOCK, value)

    /**
     * Executes the get font scale operation.
     * @return The resulting Float data.
     */
    fun getFontScale(): Float =
        try {
            android.provider.Settings.System.getFloat(
                context.contentResolver,
                android.provider.Settings.System.FONT_SCALE,
            )
        } catch (e: Exception) {
            1.0f
        }

    /**
     * Executes the set font scale operation.
     *
     * @param scale [Float] Target scale.
     */
    fun setFontScale(scale: Float) {
        putFloat(KEY_FONT_SCALE, scale)
        try {
            android.provider.Settings.System.putFloat(
                context.contentResolver,
                android.provider.Settings.System.FONT_SCALE,
                scale,
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Executes the get font weight operation.
     * @return The resulting Int data.
     */
    fun getFontWeight(): Int =
        try {
            android.provider.Settings.Secure.getInt(
                context.contentResolver,
                "font_weight_adjustment",
            )
        } catch (e: Exception) {
            0
        }

    /**
     * Executes the set font weight operation.
     *
     * @param weight [Int] Target weight.
     */
    fun setFontWeight(weight: Int) {
        putInt(KEY_FONT_WEIGHT, weight)
        try {
            android.provider.Settings.Secure.putInt(
                context.contentResolver,
                "font_weight_adjustment",
                weight,
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    val backGesture by lazy {
        BackGestureController(
            object : BackGestureStore {
                override fun readSystemScale(left: Boolean): Float =
                    try {
                        Settings.Secure.getFloat(context.contentResolver, secureBackGestureKey(left), 1f)
                    } catch (_: Exception) {
                        1f
                    }

                override fun writeSystemScale(
                    left: Boolean,
                    scale: Float,
                ): Boolean {
                    val key = secureBackGestureKey(left)
                    try {
                        return Settings.Secure.putFloat(context.contentResolver, key, scale)
                    } catch (_: SecurityException) {
                        ShellUtils.runCommand(context, "settings put secure $key $scale", notifyOnError = false)
                    } catch (e: Exception) {
                        Log.w("BackGesture", "Failed to write $key", e)
                        return false
                    }
                    val written = readSystemScale(left)
                    if (abs(written - scale) >= 0.001f) {
                        Log.w("BackGesture", "Failed to write $key over shell, still $written")
                        return false
                    }
                    return true
                }

                override fun getOverrideOwner(): String? = getString(KEY_BACK_GESTURE_OVERRIDE_OWNER)

                override fun setOverrideOwner(owner: String?) {
                    if (owner == null) remove(KEY_BACK_GESTURE_OVERRIDE_OWNER) else putString(KEY_BACK_GESTURE_OVERRIDE_OWNER, owner)
                }

                override fun getRestoreScale(left: Boolean): Float = getFloat(restoreBackGestureKey(left), 1f)

                override fun setRestoreScale(
                    left: Boolean,
                    scale: Float,
                ) = putFloat(restoreBackGestureKey(left), scale)
            },
        )
    }

    private fun secureBackGestureKey(left: Boolean) =
        if (left) SECURE_BACK_GESTURE_INSET_SCALE_LEFT else SECURE_BACK_GESTURE_INSET_SCALE_RIGHT

    private fun restoreBackGestureKey(left: Boolean) =
        if (left) KEY_BACK_GESTURE_RESTORE_LEFT_SCALE else KEY_BACK_GESTURE_RESTORE_RIGHT_SCALE

    fun loadBackGestureAppConfigs(): List<BackGestureAppConfig> =
        try {
            gson.fromJson(getString(KEY_BACK_GESTURE_APP_CONFIGS), Array<BackGestureAppConfig>::class.java)?.toList()
                ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }

    fun saveBackGestureAppConfigs(configs: List<BackGestureAppConfig>) = putString(KEY_BACK_GESTURE_APP_CONFIGS, gson.toJson(configs))

    /**
     * Executes the get smallest width operation.
     * @return The resulting Int data.
     */
    fun getSmallestWidth(): Int {
        val forcedDensity =
            try {
                android.provider.Settings.Secure.getInt(
                    context.contentResolver,
                    "display_density_forced",
                )
            } catch (e: Exception) {
                0
            }
        if (forcedDensity > 0) {
            val metrics = context.resources.displayMetrics
            val widthPx = Math.min(metrics.widthPixels, metrics.heightPixels)
            return (widthPx * 160) / forcedDensity
        }
        return context.resources.configuration.smallestScreenWidthDp
    }

    /**
     * Executes the set smallest width operation.
     *
     * @param widthDp [Int] Target width dp.
     */
    fun setSmallestWidth(widthDp: Int) {
        putInt(KEY_SMALLEST_WIDTH, widthDp)
        val metrics = context.resources.displayMetrics
        val widthPx = Math.min(metrics.widthPixels, metrics.heightPixels)
        val density = (widthPx * 160) / widthDp

        val command = "wm density $density"
        if (ShizukuUtils.isShizukuAvailable() && ShizukuUtils.hasPermission()) {
            ShizukuUtils.runCommand(command)
        } else if (RootUtils.isRootAvailable()) {
            RootUtils.runCommand(command)
        } else {
            try {
                android.provider.Settings.Secure.putInt(
                    context.contentResolver,
                    "display_density_forced",
                    density,
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /**
     * Executes the reset smallest width operation.
     */
    fun resetSmallestWidth() {
        val command = "wm density reset"
        if (ShizukuUtils.isShizukuAvailable() && ShizukuUtils.hasPermission()) {
            ShizukuUtils.runCommand(command)
        } else if (RootUtils.isRootAvailable()) {
            RootUtils.runCommand(command)
        } else {
            try {
                android.provider.Settings.Secure.putString(
                    context.contentResolver,
                    "display_density_forced",
                    null,
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        remove(KEY_SMALLEST_WIDTH)
    }

    /**
     * Executes the get animation scale operation.
     *
     * @param key [String] Target key.
     * @return The resulting Float data.
     */
    fun getAnimationScale(key: String): Float =
        try {
            android.provider.Settings.Global
                .getFloat(context.contentResolver, key)
        } catch (e: Exception) {
            1.0f
        }

    /**
     * Executes the set animation scale operation.
     *
     * @param key [String] Target key.
     * @param scale [Float] Target scale.
     */
    fun setAnimationScale(
        key: String,
        scale: Float,
    ) {
        when (key) {
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE ->
                putFloat(
                    KEY_ANIMATOR_DURATION_SCALE,
                    scale,
                )

            android.provider.Settings.Global.TRANSITION_ANIMATION_SCALE ->
                putFloat(
                    KEY_TRANSITION_ANIMATION_SCALE,
                    scale,
                )

            android.provider.Settings.Global.WINDOW_ANIMATION_SCALE ->
                putFloat(
                    KEY_WINDOW_ANIMATION_SCALE,
                    scale,
                )
        }
        try {
            android.provider.Settings.Global
                .putFloat(context.contentResolver, key, scale)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Executes the sync system settings with saved operation.
     */
    fun syncSystemSettingsWithSaved() {
        try {
            if (contains(KEY_FONT_SCALE)) {
                setFontScale(getFloat(KEY_FONT_SCALE, 1.0f))
            }
            if (contains(KEY_FONT_WEIGHT)) {
                setFontWeight(getInt(KEY_FONT_WEIGHT, 0))
            }
            if (contains(KEY_ANIMATOR_DURATION_SCALE)) {
                setAnimationScale(
                    android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                    getFloat(KEY_ANIMATOR_DURATION_SCALE, 1.0f),
                )
            }
            if (contains(KEY_TRANSITION_ANIMATION_SCALE)) {
                setAnimationScale(
                    android.provider.Settings.Global.TRANSITION_ANIMATION_SCALE,
                    getFloat(KEY_TRANSITION_ANIMATION_SCALE, 1.0f),
                )
            }
            if (contains(KEY_WINDOW_ANIMATION_SCALE)) {
                setAnimationScale(
                    android.provider.Settings.Global.WINDOW_ANIMATION_SCALE,
                    getFloat(KEY_WINDOW_ANIMATION_SCALE, 1.0f),
                )
            }
            if (contains(KEY_REFRESH_RATE_FIXED) ||
                contains(KEY_REFRESH_RATE_MIN) ||
                contains(
                    KEY_REFRESH_RATE_PEAK,
                )
            ) {
                val mode = getRefreshRateMode()
                val fixed = getFloat(KEY_REFRESH_RATE_FIXED, 0f)
                val min = getFloat(KEY_REFRESH_RATE_MIN, 0f)
                val peak = getFloat(KEY_REFRESH_RATE_PEAK, 0f)

                if (fixed <= 0f && min <= 0f && peak <= 0f) {
                    com.sameerasw.essentials.utils.RefreshRateUtils.resetRefreshRate(
                        context,
                        shouldRestoreInfinityPeakOnRefreshRateReset(),
                    )
                } else if (mode == com.sameerasw.essentials.utils.RefreshRateUtils.MODE_RANGE && min > 0f && peak > 0f) {
                    com.sameerasw.essentials.utils.RefreshRateUtils.applyRangeRefreshRate(
                        context,
                        min,
                        peak,
                    )
                } else if (fixed > 0f || peak > 0f) {
                    com.sameerasw.essentials.utils.RefreshRateUtils.applyFixedRefreshRate(
                        context,
                        if (fixed > 0f) fixed else peak,
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Executes the is aod enabled operation.
     * @return The resulting Boolean data.
     */
    fun isAodEnabled(): Boolean =
        android.provider.Settings.Secure.getInt(
            context.contentResolver,
            "doze_always_on",
            1,
        ) == 1

    /**
     * Updates System Secure setting for Doze Always-On-Display (AOD).
     *
     * @param enabled [Boolean] True to enable Always-On-Display, false to disable.
     */
    fun setAodEnabled(enabled: Boolean) {
        try {
            android.provider.Settings.Secure.putInt(
                context.contentResolver,
                "doze_always_on",
                if (enabled) 1 else 0,
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun isAodWallpaperEnabled(): Boolean = prefs.getBoolean(KEY_AOD_WALLPAPER_ENABLED, false)

    fun setAodWallpaperEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AOD_WALLPAPER_ENABLED, enabled).apply()
    }

    /**
     * Executes the get private dns presets operation.
     * @return The resulting List<DnsPreset> data.
     */
    fun getPrivateDnsPresets(): List<DnsPreset> {
        val json = prefs.getString(KEY_PRIVATE_DNS_PRESETS, null)
        return if (json != null) {
            try {
                gson.fromJson(json, Array<DnsPreset>::class.java).toList()
            } catch (e: Exception) {
                getDefaultDnsPresets()
            }
        } else {
            getDefaultDnsPresets().also { savePrivateDnsPresets(it) }
        }
    }

    private fun getDefaultDnsPresets(): List<DnsPreset> =
        listOf(
            DnsPreset(
                name = context.getString(com.sameerasw.essentials.R.string.dns_preset_adguard),
                hostname = "dns.adguard.com",
                isDefault = true,
            ),
            DnsPreset(
                name = context.getString(com.sameerasw.essentials.R.string.dns_preset_google),
                hostname = "dns.google",
                isDefault = true,
            ),
            DnsPreset(
                name = context.getString(com.sameerasw.essentials.R.string.dns_preset_cloudflare),
                hostname = "1dot1dot1dot1.cloudflare-dns.com",
                isDefault = true,
            ),
            DnsPreset(
                name = context.getString(com.sameerasw.essentials.R.string.dns_preset_quad9),
                hostname = "dns.quad9.net",
                isDefault = true,
            ),
            DnsPreset(
                name = context.getString(com.sameerasw.essentials.R.string.dns_preset_cleanbrowsing),
                hostname = "adult-filter-dns.cleanbrowsing.org",
                isDefault = true,
            ),
        )

    /**
     * Executes the save private dns presets operation.
     *
     * @param presets [List<DnsPreset>] Target presets.
     */
    fun savePrivateDnsPresets(presets: List<DnsPreset>) {
        val json = gson.toJson(presets)
        putString(KEY_PRIVATE_DNS_PRESETS, json)
    }

    /**
     * Executes the reset private dns presets operation.
     */
    fun resetPrivateDnsPresets() {
        savePrivateDnsPresets(getDefaultDnsPresets())
    }

    /**
     * Executes the get ambient music glance album art mode operation.
     * @return The resulting String data.
     */
    fun getAmbientMusicGlanceAlbumArtMode(): String = prefs.getString(KEY_AMBIENT_MUSIC_GLANCE_ALBUM_ART_MODE, "default") ?: "default"

    /**
     * Executes the set ambient music glance album art mode operation.
     *
     * @param mode [String] Target mode.
     */
    fun setAmbientMusicGlanceAlbumArtMode(mode: String) = prefs.edit().putString(KEY_AMBIENT_MUSIC_GLANCE_ALBUM_ART_MODE, mode).apply()

    /**
     * Executes the get ambient music glance clock size operation.
     * @return The resulting Int data.
     */
    fun getAmbientMusicGlanceClockSize(): Int = prefs.getInt(KEY_AMBIENT_MUSIC_GLANCE_CLOCK_SIZE, 80)

    /**
     * Executes the set ambient music glance clock size operation.
     *
     * @param size [Int] Target size.
     */
    fun setAmbientMusicGlanceClockSize(size: Int) = prefs.edit().putInt(KEY_AMBIENT_MUSIC_GLANCE_CLOCK_SIZE, size).apply()

    /**
     * Executes the get ambient music glance clock weight operation.
     * @return The resulting Int data.
     */
    fun getAmbientMusicGlanceClockWeight(): Int = prefs.getInt(KEY_AMBIENT_MUSIC_GLANCE_CLOCK_WEIGHT, 400)

    /**
     * Executes the set ambient music glance clock weight operation.
     *
     * @param weight [Int] Target weight.
     */
    fun setAmbientMusicGlanceClockWeight(weight: Int) = prefs.edit().putInt(KEY_AMBIENT_MUSIC_GLANCE_CLOCK_WEIGHT, weight).apply()

    /**
     * Executes the get ambient music glance clock width operation.
     * @return The resulting Int data.
     */
    fun getAmbientMusicGlanceClockWidth(): Int = prefs.getInt(KEY_AMBIENT_MUSIC_GLANCE_CLOCK_WIDTH, 100)

    /**
     * Executes the set ambient music glance clock width operation.
     *
     * @param width [Int] Target width.
     */
    fun setAmbientMusicGlanceClockWidth(width: Int) = prefs.edit().putInt(KEY_AMBIENT_MUSIC_GLANCE_CLOCK_WIDTH, width).apply()

    /**
     * Executes the get ambient music glance clock roundness operation.
     * @return The resulting Int data.
     */
    fun getAmbientMusicGlanceClockRoundness(): Int = prefs.getInt(KEY_AMBIENT_MUSIC_GLANCE_CLOCK_ROUNDNESS, 50)

    /**
     * Executes the set ambient music glance clock roundness operation.
     *
     * @param roundness [Int] Target roundness.
     */
    fun setAmbientMusicGlanceClockRoundness(roundness: Int) =
        prefs.edit().putInt(KEY_AMBIENT_MUSIC_GLANCE_CLOCK_ROUNDNESS, roundness).apply()

    /**
     * Executes the is ambient music glance force fill while charging enabled operation.
     * @return The resulting Boolean data.
     */
    fun isAmbientMusicGlanceForceFillWhileChargingEnabled(): Boolean =
        prefs.getBoolean(KEY_AMBIENT_MUSIC_GLANCE_FORCE_FILL_WHILE_CHARGING, false)

    /**
     * Executes the set ambient music glance force fill while charging enabled operation.
     *
     * @param enabled [Boolean] Target enabled.
     */
    fun setAmbientMusicGlanceForceFillWhileChargingEnabled(enabled: Boolean) =
        prefs.edit().putBoolean(KEY_AMBIENT_MUSIC_GLANCE_FORCE_FILL_WHILE_CHARGING, enabled).apply()

    /**
     * Executes the is ambient music glance respect notifications enabled operation.
     * @return The resulting Boolean data.
     */
    fun isAmbientMusicGlanceRespectNotificationsEnabled(): Boolean = prefs.getBoolean(KEY_AMBIENT_MUSIC_GLANCE_RESPECT_NOTIFICATIONS, true)

    /**
     * Executes the set ambient music glance respect notifications enabled operation.
     *
     * @param enabled [Boolean] Target enabled.
     */
    fun setAmbientMusicGlanceRespectNotificationsEnabled(enabled: Boolean) =
        prefs.edit().putBoolean(KEY_AMBIENT_MUSIC_GLANCE_RESPECT_NOTIFICATIONS, enabled).apply()

    // Notification Glance Settings

    fun getScaleAnimationsMode(): String = getString(KEY_SCALE_ANIMATIONS_MODE, "default") ?: "default"

    /**
     * Executes the set scale animations mode operation.
     *
     * @param mode [String] Target mode.
     */
    fun setScaleAnimationsMode(mode: String) = putString(KEY_SCALE_ANIMATIONS_MODE, mode)

    /**
     * Executes the get refresh rate mode operation.
     * @return The resulting String data.
     */
    fun getRefreshRateMode(): String =
        getString(KEY_REFRESH_RATE_MODE, com.sameerasw.essentials.utils.RefreshRateUtils.MODE_FIXED)
            ?: com.sameerasw.essentials.utils.RefreshRateUtils.MODE_FIXED

    /**
     * Executes the set refresh rate mode operation.
     *
     * @param mode [String] Target mode.
     */
    fun setRefreshRateMode(mode: String) = putString(KEY_REFRESH_RATE_MODE, mode)

    /**
     * Executes the save refresh rate state operation.
     *
     * @param mode [String] Target mode.
     * @param fixed [Float] Target fixed.
     * @param min [Float] Target min.
     * @param peak [Float] Target peak.
     */
    fun saveRefreshRateState(
        mode: String,
        fixed: Float,
        min: Float,
        peak: Float,
    ) {
        putString(KEY_REFRESH_RATE_MODE, mode)
        putFloat(KEY_REFRESH_RATE_FIXED, fixed)
        putFloat(KEY_REFRESH_RATE_MIN, min)
        putFloat(KEY_REFRESH_RATE_PEAK, peak)
    }

    /**
     * Executes the should restore infinity peak on refresh rate reset operation.
     * @return The resulting Boolean data.
     */
    fun shouldRestoreInfinityPeakOnRefreshRateReset(): Boolean = getBoolean(KEY_REFRESH_RATE_DEFAULT_PEAK_INFINITY, false)

    /**
     * Executes the set restore infinity peak on refresh rate reset operation.
     *
     * @param enabled [Boolean] Target enabled.
     */
    fun setRestoreInfinityPeakOnRefreshRateReset(enabled: Boolean) = putBoolean(KEY_REFRESH_RATE_DEFAULT_PEAK_INFINITY, enabled)

    /**
     * Executes the get scale animations profile operation.
     *
     * @param mode [String] Target mode.
     * @return The resulting ScaleAnimationsProfile data.
     */
    fun getScaleAnimationsProfile(mode: String): ScaleAnimationsProfile {
        val key =
            if (mode == "glove") KEY_SCALE_ANIMATIONS_GLOVE_PROFILE else KEY_SCALE_ANIMATIONS_DEFAULT_PROFILE
        val json = prefs.getString(key, null)
        return if (json != null) {
            try {
                gson.fromJson(json, ScaleAnimationsProfile::class.java)
            } catch (e: Exception) {
                getDefaultScaleAnimationsProfile(mode)
            }
        } else {
            getDefaultScaleAnimationsProfile(mode)
        }
    }

    private fun getDefaultScaleAnimationsProfile(mode: String): ScaleAnimationsProfile =
        if (mode == "glove") {
            ScaleAnimationsProfile(
                fontScale = 1.25f,
                smallestWidth = 385,
                touchSensitivityEnabled = true,
                autoRotateEnabled = true,
                screenTimeout = 60000L,
            )
        } else {
            ScaleAnimationsProfile()
        }

    /**
     * Executes the save scale animations profile operation.
     *
     * @param mode [String] Target mode.
     * @param profile [ScaleAnimationsProfile] Target profile.
     */
    fun saveScaleAnimationsProfile(
        mode: String,
        profile: ScaleAnimationsProfile,
    ) {
        val key =
            if (mode == "glove") KEY_SCALE_ANIMATIONS_GLOVE_PROFILE else KEY_SCALE_ANIMATIONS_DEFAULT_PROFILE
        val json = gson.toJson(profile)
        putString(key, json)
    }

    /**
     * Executes the get touch sensitivity enabled operation.
     * @return The resulting Boolean data.
     */
    fun getTouchSensitivityEnabled(): Boolean =
        try {
            android.provider.Settings.Secure.getInt(
                context.contentResolver,
                "touch_sensitivity_enabled",
                0,
            ) == 1
        } catch (e: Exception) {
            false
        }

    /**
     * Executes the set touch sensitivity enabled operation.
     *
     * @param enabled [Boolean] Target enabled.
     */
    fun setTouchSensitivityEnabled(enabled: Boolean) {
        try {
            android.provider.Settings.Secure.putInt(
                context.contentResolver,
                "touch_sensitivity_enabled",
                if (enabled) 1 else 0,
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Executes the get auto rotate enabled operation.
     * @return The resulting Boolean data.
     */
    fun getAutoRotateEnabled(): Boolean =
        try {
            android.provider.Settings.System.getInt(
                context.contentResolver,
                android.provider.Settings.System.ACCELEROMETER_ROTATION,
                0,
            ) == 1
        } catch (e: Exception) {
            false
        }

    /**
     * Executes the set auto rotate enabled operation.
     *
     * @param enabled [Boolean] Target enabled.
     */
    fun setAutoRotateEnabled(enabled: Boolean) {
        try {
            android.provider.Settings.System.putInt(
                context.contentResolver,
                android.provider.Settings.System.ACCELEROMETER_ROTATION,
                if (enabled) 1 else 0,
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Executes the get screen timeout operation.
     * @return The resulting Long data.
     */
    fun getScreenTimeout(): Long =
        try {
            android.provider.Settings.System.getLong(
                context.contentResolver,
                android.provider.Settings.System.SCREEN_OFF_TIMEOUT,
                30000L,
            )
        } catch (e: Exception) {
            30000L
        }

    /**
     * Executes the set screen timeout operation.
     *
     * @param timeoutMs [Long] Target timeout ms.
     */
    fun setScreenTimeout(timeoutMs: Long) {
        try {
            android.provider.Settings.System.putLong(
                context.contentResolver,
                android.provider.Settings.System.SCREEN_OFF_TIMEOUT,
                timeoutMs,
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Executes the get lock screen clock weight operation.
     * @return The resulting Int data.
     */
    fun getLockScreenClockWeight(): Int = getInt(KEY_LOCK_SCREEN_CLOCK_WEIGHT, 300)

    /**
     * Executes the set lock screen clock weight operation.
     *
     * @param value [Int] Target value.
     */
    fun setLockScreenClockWeight(value: Int) = putInt(KEY_LOCK_SCREEN_CLOCK_WEIGHT, value)

    /**
     * Executes the get lock screen clock width operation.
     * @return The resulting Int data.
     */
    fun getLockScreenClockWidth(): Int = getInt(KEY_LOCK_SCREEN_CLOCK_WIDTH, 116)

    /**
     * Executes the set lock screen clock width operation.
     *
     * @param value [Int] Target value.
     */
    fun setLockScreenClockWidth(value: Int) = putInt(KEY_LOCK_SCREEN_CLOCK_WIDTH, value)

    /**
     * Executes the get lock screen clock grade operation.
     * @return The resulting Int data.
     */
    fun getLockScreenClockGrade(): Int = getInt(KEY_LOCK_SCREEN_CLOCK_GRADE, 0)

    /**
     * Executes the set lock screen clock grade operation.
     *
     * @param value [Int] Target value.
     */
    fun setLockScreenClockGrade(value: Int) = putInt(KEY_LOCK_SCREEN_CLOCK_GRADE, value)

    /**
     * Executes the get lock screen clock roundness operation.
     * @return The resulting Int data.
     */
    fun getLockScreenClockRoundness(): Int = getInt(KEY_LOCK_SCREEN_CLOCK_ROUNDNESS, 100)

    /**
     * Executes the set lock screen clock roundness operation.
     *
     * @param value [Int] Target value.
     */
    fun setLockScreenClockRoundness(value: Int) = putInt(KEY_LOCK_SCREEN_CLOCK_ROUNDNESS, value)

    /**
     * Executes the get lock screen clock color tone operation.
     * @return The resulting Int data.
     */
    fun getLockScreenClockColorTone(): Int = getInt(KEY_LOCK_SCREEN_CLOCK_COLOR_TONE, 75)

    /**
     * Executes the set lock screen clock color tone operation.
     *
     * @param value [Int] Target value.
     */
    fun setLockScreenClockColorTone(value: Int) = putInt(KEY_LOCK_SCREEN_CLOCK_COLOR_TONE, value)

    /**
     * Executes the get lock screen clock selected color id operation.
     * @return The resulting String data.
     */
    fun getLockScreenClockSelectedColorId(): String = getString(KEY_LOCK_SCREEN_CLOCK_SELECTED_COLOR_ID, "DEFAULT") ?: "DEFAULT"

    /**
     * Executes the set lock screen clock selected color id operation.
     *
     * @param value [String] Target value.
     */
    fun setLockScreenClockSelectedColorId(value: String) = putString(KEY_LOCK_SCREEN_CLOCK_SELECTED_COLOR_ID, value)

    /**
     * Executes the get lock screen clock seed color operation.
     * @return The resulting Int data.
     */
    fun getLockScreenClockSeedColor(): Int = getInt(KEY_LOCK_SCREEN_CLOCK_SEED_COLOR, 0)

    /**
     * Executes the set lock screen clock seed color operation.
     *
     * @param value [Int] Target value.
     */
    fun setLockScreenClockSeedColor(value: Int) = putInt(KEY_LOCK_SCREEN_CLOCK_SEED_COLOR, value)

    fun getLocationReachedFullScreenAlarmEnabled(): Boolean = getBoolean(KEY_LOCATION_REACHED_FULL_SCREEN_ALARM_ENABLED, true)

    fun setLocationReachedFullScreenAlarmEnabled(value: Boolean) = putBoolean(KEY_LOCATION_REACHED_FULL_SCREEN_ALARM_ENABLED, value)

    fun getAodWallpaperOpacity(): Float = getFloat(KEY_AOD_WALLPAPER_OPACITY, 0.3f)

    fun setAodWallpaperOpacity(value: Float) = putFloat(KEY_AOD_WALLPAPER_OPACITY, value)

    // timeout as string (e.g., "never", "5s", "15s", "30s", "1m", "3m", "5m", "10m"); default = "3m"
    fun getAodWallpaperTimeout(): String {
        return try {
            getString(KEY_AOD_WALLPAPER_TIMEOUT, "3m") ?: "3m"
        } catch (e: Exception) {
            val oldInt = getInt(KEY_AOD_WALLPAPER_TIMEOUT, 3)
            val strVal = when (oldInt) {
                0 -> "never"
                1 -> "1m"
                3 -> "3m"
                5 -> "5m"
                10 -> "10m"
                else -> "${oldInt}m"
            }
            setAodWallpaperTimeout(strVal)
            strVal
        }
    }

    fun setAodWallpaperTimeout(value: String) = putString(KEY_AOD_WALLPAPER_TIMEOUT, value)

    fun getAodWallpaperCustomTimeout(): Float = getFloat(KEY_AOD_WALLPAPER_CUSTOM_TIMEOUT, 30f)

    fun setAodWallpaperCustomTimeout(value: Float) = putFloat(KEY_AOD_WALLPAPER_CUSTOM_TIMEOUT, value)

    // blur  0-25
    fun getAodWallpaperBlur(): Float = getFloat(KEY_AOD_WALLPAPER_BLUR, 0f)

    fun setAodWallpaperBlur(value: Float) = putFloat(KEY_AOD_WALLPAPER_BLUR, value)

    // vignette 0-100
    fun getAodWallpaperVignette(): Float = getFloat(KEY_AOD_WALLPAPER_VIGNETTE, 0f)

    fun setAodWallpaperVignette(value: Float) = putFloat(KEY_AOD_WALLPAPER_VIGNETTE, value)

    // black threshold 0-50 (default 15)
    fun getAodWallpaperBlackThreshold(): Float = getFloat(KEY_AOD_WALLPAPER_BLACK_THRESHOLD, 15f)

    fun setAodWallpaperBlackThreshold(value: Float) = putFloat(KEY_AOD_WALLPAPER_BLACK_THRESHOLD, value)

    fun hasAodWallpaperCustomImage(): Boolean = getBoolean(KEY_AOD_WALLPAPER_CUSTOM_IMAGE, false)

    fun setAodWallpaperCustomImage(hasCustomImage: Boolean) = putBoolean(KEY_AOD_WALLPAPER_CUSTOM_IMAGE, hasCustomImage)

    fun isAodWallpaperUseAlbumArtEnabled(): Boolean = getBoolean(KEY_AOD_WALLPAPER_USE_ALBUM_ART, false)

    fun setAodWallpaperUseAlbumArt(enabled: Boolean) = putBoolean(KEY_AOD_WALLPAPER_USE_ALBUM_ART, enabled)

    fun isAodWallpaperKeepOnMediaEnabled(): Boolean = getBoolean(KEY_AOD_WALLPAPER_KEEP_ON_MEDIA, false)

    fun setAodWallpaperKeepOnMedia(enabled: Boolean) = putBoolean(KEY_AOD_WALLPAPER_KEEP_ON_MEDIA, enabled)

    fun isAodWallpaperExtendedMediaEnabled(): Boolean = getBoolean(KEY_AOD_WALLPAPER_EXTENDED_MEDIA, false)

    fun setAodWallpaperExtendedMedia(enabled: Boolean) = putBoolean(KEY_AOD_WALLPAPER_EXTENDED_MEDIA, enabled)

    fun isAodWallpaperExtendedAppIconEnabled(): Boolean = getBoolean(KEY_AOD_WALLPAPER_EXTENDED_APP_ICON, false)

    fun setAodWallpaperExtendedAppIcon(enabled: Boolean) = putBoolean(KEY_AOD_WALLPAPER_EXTENDED_APP_ICON, enabled)

    fun getAodWallpaperExtendedTextScale(): Float = getFloat(KEY_AOD_WALLPAPER_EXTENDED_TEXT_SCALE, 1f)

    fun setAodWallpaperExtendedTextScale(value: Float) = putFloat(KEY_AOD_WALLPAPER_EXTENDED_TEXT_SCALE, value)

    fun isPixelSearchResultAppsEnabled(): Boolean = getBoolean(KEY_PIXEL_SEARCH_RESULT_APPS, true)
    fun setPixelSearchResultAppsEnabled(enabled: Boolean) = putBoolean(KEY_PIXEL_SEARCH_RESULT_APPS, enabled)

    fun isPixelSearchResultContactsEnabled(): Boolean = getBoolean(KEY_PIXEL_SEARCH_RESULT_CONTACTS, true)
    fun setPixelSearchResultContactsEnabled(enabled: Boolean) = putBoolean(KEY_PIXEL_SEARCH_RESULT_CONTACTS, enabled)

    fun isPixelSearchResultSettingsEnabled(): Boolean = getBoolean(KEY_PIXEL_SEARCH_RESULT_SETTINGS, true)
    fun setPixelSearchResultSettingsEnabled(enabled: Boolean) = putBoolean(KEY_PIXEL_SEARCH_RESULT_SETTINGS, enabled)

    fun isPixelSearchResultShortcutsEnabled(): Boolean = getBoolean(KEY_PIXEL_SEARCH_RESULT_SHORTCUTS, true)
    fun setPixelSearchResultShortcutsEnabled(enabled: Boolean) = putBoolean(KEY_PIXEL_SEARCH_RESULT_SHORTCUTS, enabled)

    fun isPixelSearchResultWebEnabled(): Boolean = getBoolean(KEY_PIXEL_SEARCH_RESULT_WEB, true)
    fun setPixelSearchResultWebEnabled(enabled: Boolean) = putBoolean(KEY_PIXEL_SEARCH_RESULT_WEB, enabled)

    fun isPixelSearchResultMediaEnabled(): Boolean = getBoolean(KEY_PIXEL_SEARCH_RESULT_MEDIA, false)
    fun setPixelSearchResultMediaEnabled(enabled: Boolean) = putBoolean(KEY_PIXEL_SEARCH_RESULT_MEDIA, enabled)

    fun isPixelSearchResultFilesEnabled(): Boolean = getBoolean(KEY_PIXEL_SEARCH_RESULT_FILES, false)
    fun setPixelSearchResultFilesEnabled(enabled: Boolean) = putBoolean(KEY_PIXEL_SEARCH_RESULT_FILES, enabled)

    fun isPixelSearchBubblesWebEnabled(): Boolean = getBoolean(KEY_PIXEL_SEARCH_BUBBLES_WEB, false)
    fun setPixelSearchBubblesWebEnabled(enabled: Boolean) = putBoolean(KEY_PIXEL_SEARCH_BUBBLES_WEB, enabled)

    fun getPixelSearchEngine(): String = getString(KEY_PIXEL_SEARCH_ENGINE, "Google") ?: "Google"
    fun setPixelSearchEngine(engine: String) = putString(KEY_PIXEL_SEARCH_ENGINE, engine)

    fun isBubbleWebFullscreen(): Boolean = getBoolean(KEY_BUBBLE_WEB_FULLSCREEN, false)
    fun setBubbleWebFullscreen(fullscreen: Boolean) = putBoolean(KEY_BUBBLE_WEB_FULLSCREEN, fullscreen)

    fun isSecureSensitiveTilesEnabled(): Boolean = getBoolean(KEY_SECURE_SENSITIVE_TILES, true)
    fun setSecureSensitiveTilesEnabled(enabled: Boolean) = putBoolean(KEY_SECURE_SENSITIVE_TILES, enabled)

    fun isLinkPreviewEnabled(): Boolean = getBoolean(KEY_LINK_PREVIEW_ENABLED, true)
    fun setLinkPreviewEnabled(enabled: Boolean) = putBoolean(KEY_LINK_PREVIEW_ENABLED, enabled)

    fun isLinkPreviewImagesEnabled(): Boolean = getBoolean(KEY_LINK_PREVIEW_IMAGES_ENABLED, true)
    fun setLinkPreviewImagesEnabled(enabled: Boolean) = putBoolean(KEY_LINK_PREVIEW_IMAGES_ENABLED, enabled)

    fun getLinkShortenerDefaultPackage(): String? = getString(KEY_LINK_SHORTENER_DEFAULT_PACKAGE)
    fun setLinkShortenerDefaultPackage(packageName: String?) = putString(KEY_LINK_SHORTENER_DEFAULT_PACKAGE, packageName)

    fun isDuoEnabled(): Boolean = getBoolean(KEY_DUO_ENABLED, false)
    fun setDuoEnabled(enabled: Boolean) = putBoolean(KEY_DUO_ENABLED, enabled)

    fun isDuoIslandCombinedSetting(): Boolean = getBoolean(KEY_DUO_ISLAND_COMBINED, false)

    fun isDuoHideOnShadeEnabled(): Boolean = getBoolean(KEY_DUO_HIDE_ON_SHADE, false)

    fun setDuoHideOnShadeEnabled(enabled: Boolean) = putBoolean(KEY_DUO_HIDE_ON_SHADE, enabled)

    fun isDuoShowWhenIslandDismissedEnabled(): Boolean = getBoolean(KEY_DUO_SHOW_WHEN_ISLAND_DISMISSED, false)

    fun setDuoShowWhenIslandDismissedEnabled(enabled: Boolean) = putBoolean(KEY_DUO_SHOW_WHEN_ISLAND_DISMISSED, enabled)

    fun isDuoOnlyWhenIslandDismissed(): Boolean =
        isDuoEnabled() && isDuoShowWhenIslandDismissedEnabled() &&
            (if (ExternalIsland.active) ExternalIsland.dismissible else isIslandEnabled() && isIslandDismissibleEnabled()) &&
            !isDuoIslandCombinedSetting()

    fun isDuoKeepInFullscreenEnabled(): Boolean = getBoolean(KEY_DUO_KEEP_IN_FULLSCREEN, false)

    fun setDuoKeepInFullscreenEnabled(enabled: Boolean) = putBoolean(KEY_DUO_KEEP_IN_FULLSCREEN, enabled)

    fun isDuoDisableInteractionsInFullscreenEnabled(): Boolean = getBoolean(KEY_DUO_DISABLE_INTERACTIONS_IN_FULLSCREEN, false)

    fun setDuoDisableInteractionsInFullscreenEnabled(enabled: Boolean) = putBoolean(KEY_DUO_DISABLE_INTERACTIONS_IN_FULLSCREEN, enabled)
    fun setDuoIslandCombined(enabled: Boolean) = putBoolean(KEY_DUO_ISLAND_COMBINED, enabled)

    fun getDuoIslandCombinedMode(): String =
        if (getString(KEY_DUO_ISLAND_COMBINED_MODE, null) == DUO_ISLAND_COMBINED_MODE_DYNAMIC) DUO_ISLAND_COMBINED_MODE_DYNAMIC else DUO_ISLAND_COMBINED_MODE_SINGLE

    fun setDuoIslandCombinedMode(mode: String) = putString(KEY_DUO_ISLAND_COMBINED_MODE, mode)

    // Only effective while both features are on
    fun isDuoIslandCombined(): Boolean = isDuoIslandCombinedSetting() && isDuoEnabled() && isIslandEnabled() && !ExternalIsland.active

    fun isDuoTapForBriefEnabled(): Boolean = getBoolean(KEY_DUO_TAP_FOR_BRIEF, false)
    fun setDuoTapForBriefEnabled(enabled: Boolean) = putBoolean(KEY_DUO_TAP_FOR_BRIEF, enabled)
    fun isDuoTapForBriefActive(): Boolean = isDuoTapForBriefEnabled() && isDuoIslandCombined() && isIslandBriefEnabled()

    fun isDuoAutoDetectEnabled(): Boolean = getDisplayBoolean(KEY_DUO_USE_AUTO_DETECT, true)
    fun setDuoAutoDetectEnabled(enabled: Boolean) = putDisplayBoolean(KEY_DUO_USE_AUTO_DETECT, enabled)

    fun getDisplayProfileId(): String {
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? android.hardware.display.DisplayManager
        val display = displayManager?.getDisplay(android.view.Display.DEFAULT_DISPLAY) ?: return "default"
        val size = android.graphics.Point()
        @Suppress("DEPRECATION")
        display.getRealSize(size)
        if (size.x <= 0 || size.y <= 0) return "default"
        return "${minOf(size.x, size.y)}x${maxOf(size.x, size.y)}"
    }

    fun markDisplayProfileSeen() {
        val seen = prefs.getStringSet(KEY_DUO_KNOWN_DISPLAY_PROFILES, emptySet()) ?: emptySet()
        val id = getDisplayProfileId()
        if (!seen.contains(id)) {
            prefs.edit().putStringSet(KEY_DUO_KNOWN_DISPLAY_PROFILES, seen + id).apply()
        }
    }

    fun getKnownDisplayProfileCount(): Int = prefs.getStringSet(KEY_DUO_KNOWN_DISPLAY_PROFILES, emptySet())?.size ?: 0

    fun isFoldableDevice(): Boolean =
        context.packageManager.hasSystemFeature("android.hardware.sensor.hinge_angle") ||
            context.packageManager.hasSystemFeature("com.google.pixel.camera.concurrent_foldable_dual_front")

    private fun orientationKey(baseKey: String): String {
        val orientation = if (context.resources.configuration.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE) "landscape" else "portrait"
        return "$baseKey@${getDisplayProfileId()}@$orientation"
    }

    private fun getCameraPlacementFloat(baseKey: String, default: Float, useOrientation: Boolean): Float {
        val orientationKey = orientationKey(baseKey)
        val displayKey = "$baseKey@${getDisplayProfileId()}"
        return when {
            useOrientation && contains(orientationKey) -> getFloat(orientationKey, default)
            contains(displayKey) -> getFloat(displayKey, default)
            else -> getFloat(baseKey, default)
        }
    }

    private fun setCameraPlacementFloat(baseKey: String, value: Float, useOrientation: Boolean) {
        if (useOrientation) putFloat(orientationKey(baseKey), value)
        else putFloat("$baseKey@${getDisplayProfileId()}", value)
    }

    private fun getCameraPlacementString(baseKey: String, default: String, useOrientation: Boolean): String {
        val displayKey = "$baseKey@${getDisplayProfileId()}"
        return when {
            useOrientation && contains(orientationKey(baseKey)) -> getString(orientationKey(baseKey), default)
            contains(displayKey) -> getString(displayKey, default)
            else -> getString(baseKey, default)
        } ?: default
    }

    private fun setCameraPlacementString(baseKey: String, value: String, useOrientation: Boolean) {
        if (useOrientation) putString(orientationKey(baseKey), value)
        else putString("$baseKey@${getDisplayProfileId()}", value)
    }

    private fun displayKey(baseKey: String): String = "$baseKey@${getDisplayProfileId()}"

    private fun getDisplayFloat(baseKey: String, default: Float): Float =
        displayKey(baseKey).let { if (contains(it)) getFloat(it, default) else getFloat(baseKey, default) }

    private fun putDisplayFloat(baseKey: String, value: Float) = putFloat(displayKey(baseKey), value)

    private fun getDisplayInt(baseKey: String, default: Int): Int =
        displayKey(baseKey).let { if (contains(it)) getInt(it, default) else getInt(baseKey, default) }

    private fun putDisplayInt(baseKey: String, value: Int) = putInt(displayKey(baseKey), value)

    private fun getDisplayBoolean(baseKey: String, default: Boolean): Boolean =
        displayKey(baseKey).let { if (contains(it)) getBoolean(it, default) else getBoolean(baseKey, default) }

    private fun putDisplayBoolean(baseKey: String, value: Boolean) = putBoolean(displayKey(baseKey), value)

    private fun getCameraHidden(baseKey: String, default: Boolean): Boolean =
        getBoolean("$baseKey@${getDisplayProfileId()}", getBoolean(baseKey, default))

    private fun setCameraHidden(baseKey: String, hidden: Boolean) =
        putBoolean("$baseKey@${getDisplayProfileId()}", hidden)

    fun isDuoOrientationProfilesEnabled(): Boolean = getBoolean(KEY_DUO_ORIENTATION_PROFILES, false)
    fun setDuoOrientationProfilesEnabled(enabled: Boolean) = putBoolean(KEY_DUO_ORIENTATION_PROFILES, enabled)
    fun isDuoHiddenInCurrentOrientation(): Boolean =
        if (context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
            getCameraHidden(KEY_DUO_HIDE_LANDSCAPE, false)
        else getCameraHidden(KEY_DUO_HIDE_PORTRAIT, false)
    fun setDuoHiddenInCurrentOrientation(hidden: Boolean) =
        setCameraHidden(if (context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
            KEY_DUO_HIDE_LANDSCAPE else KEY_DUO_HIDE_PORTRAIT, hidden)

    fun isIslandOrientationProfilesEnabled(): Boolean = getBoolean(KEY_ISLAND_ORIENTATION_PROFILES, false)
    fun setIslandOrientationProfilesEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_ORIENTATION_PROFILES, enabled)
    fun isIslandHiddenInCurrentOrientation(): Boolean =
        if (context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
            getCameraHidden(KEY_ISLAND_HIDE_LANDSCAPE, !isIslandKeepOnLandscapeEnabled())
        else getCameraHidden(KEY_ISLAND_HIDE_PORTRAIT, false)
    fun setIslandHiddenInCurrentOrientation(hidden: Boolean) =
        setCameraHidden(if (context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
            KEY_ISLAND_HIDE_LANDSCAPE else KEY_ISLAND_HIDE_PORTRAIT, hidden)

    fun isStatusGlanceOrientationProfilesEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_ORIENTATION_PROFILES, false)
    fun setStatusGlanceOrientationProfilesEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_ORIENTATION_PROFILES, enabled)
    fun isStatusGlanceHiddenInCurrentOrientation(): Boolean =
        if (context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
            getCameraHidden(KEY_STATUS_GLANCE_HIDE_LANDSCAPE, true)
        else getCameraHidden(KEY_STATUS_GLANCE_HIDE_PORTRAIT, false)
    fun setStatusGlanceHiddenInCurrentOrientation(hidden: Boolean) =
        setCameraHidden(if (context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
            KEY_STATUS_GLANCE_HIDE_LANDSCAPE else KEY_STATUS_GLANCE_HIDE_PORTRAIT, hidden)

    private fun getDuoPlacementFloat(baseKey: String, default: Float): Float =
        getCameraPlacementFloat(baseKey, default, isDuoOrientationProfilesEnabled())

    private fun setDuoPlacementFloat(baseKey: String, value: Float) {
        setCameraPlacementFloat(baseKey, value, isDuoOrientationProfilesEnabled())
    }

    fun getDuoCameraOffsetX(): Float = getDuoPlacementFloat(KEY_DUO_CAMERA_OFFSET_X, 50f)
    fun setDuoCameraOffsetX(value: Float) = setDuoPlacementFloat(KEY_DUO_CAMERA_OFFSET_X, value)

    fun getDuoCameraOffsetY(): Float = getDuoPlacementFloat(KEY_DUO_CAMERA_OFFSET_Y, 3f)
    fun setDuoCameraOffsetY(value: Float) = setDuoPlacementFloat(KEY_DUO_CAMERA_OFFSET_Y, value)

    fun getDuoCameraSize(): Float = getDuoPlacementFloat(KEY_DUO_CAMERA_SIZE, 1.0f)
    fun setDuoCameraSize(value: Float) = setDuoPlacementFloat(KEY_DUO_CAMERA_SIZE, value)

    fun getDuoArcThickness(): Float = getFloat(KEY_DUO_ARC_THICKNESS, 4f)
    fun setDuoArcThickness(value: Float) = putFloat(KEY_DUO_ARC_THICKNESS, value)

    fun getDuoDotSize(): Float = getFloat(KEY_DUO_DOT_SIZE, 4f)
    fun setDuoDotSize(value: Float) = putFloat(KEY_DUO_DOT_SIZE, value)

    fun getDuoRingRadius(): Float = getFloat(KEY_DUO_RING_RADIUS, 1.0f)
    fun setDuoRingRadius(value: Float) = putFloat(KEY_DUO_RING_RADIUS, value)

    fun getDuoTimeTextScale(): Float = getFloat(KEY_DUO_TIME_TEXT_SCALE, 1.0f)

    fun setDuoTimeTextScale(value: Float) = putFloat(KEY_DUO_TIME_TEXT_SCALE, value)

    fun isDuoShowBatteryEnabled(): Boolean = getBoolean(KEY_DUO_SHOW_BATTERY, true)
    fun setDuoShowBatteryEnabled(enabled: Boolean) = putBoolean(KEY_DUO_SHOW_BATTERY, enabled)

    fun isDuoShowBatteryPercentageEnabled(): Boolean = getBoolean(KEY_DUO_SHOW_BATTERY_PERCENTAGE, false)
    fun setDuoShowBatteryPercentageEnabled(enabled: Boolean) = putBoolean(KEY_DUO_SHOW_BATTERY_PERCENTAGE, enabled)

    fun isDuoBatteryPercentageOnlyColoredEnabled(): Boolean = getBoolean(KEY_DUO_BATTERY_PERCENTAGE_ONLY_COLORED, false)
    fun setDuoBatteryPercentageOnlyColoredEnabled(enabled: Boolean) = putBoolean(KEY_DUO_BATTERY_PERCENTAGE_ONLY_COLORED, enabled)

    fun isDuoBatteryChargingColorEnabled(): Boolean = getBoolean(KEY_DUO_BATTERY_CHARGING_COLOR_ENABLED, true)
    fun setDuoBatteryChargingColorEnabled(enabled: Boolean) = putBoolean(KEY_DUO_BATTERY_CHARGING_COLOR_ENABLED, enabled)

    fun isDuoBatteryChargingAnimationLoopEnabled(): Boolean = getBoolean(KEY_DUO_BATTERY_CHARGING_ANIMATION_LOOP, false)
    fun setDuoBatteryChargingAnimationLoopEnabled(enabled: Boolean) = putBoolean(KEY_DUO_BATTERY_CHARGING_ANIMATION_LOOP, enabled)

    fun getDuoBatteryChargingColor(): String = getString(KEY_DUO_BATTERY_CHARGING_COLOR, "auto") ?: "auto"
    fun setDuoBatteryChargingColor(colorHex: String) = putString(KEY_DUO_BATTERY_CHARGING_COLOR, colorHex)

    fun isDuoBatteryPowerSaveColorEnabled(): Boolean = getBoolean(KEY_DUO_BATTERY_POWER_SAVE_COLOR_ENABLED, true)
    fun setDuoBatteryPowerSaveColorEnabled(enabled: Boolean) = putBoolean(KEY_DUO_BATTERY_POWER_SAVE_COLOR_ENABLED, enabled)

    fun getDuoBatteryPowerSaveColor(): String = getString(KEY_DUO_BATTERY_POWER_SAVE_COLOR, "#FF9800") ?: "#FF9800"
    fun setDuoBatteryPowerSaveColor(colorHex: String) = putString(KEY_DUO_BATTERY_POWER_SAVE_COLOR, colorHex)

    fun isDuoBatteryLowColorEnabled(): Boolean = getBoolean(KEY_DUO_BATTERY_LOW_COLOR_ENABLED, true)
    fun setDuoBatteryLowColorEnabled(enabled: Boolean) = putBoolean(KEY_DUO_BATTERY_LOW_COLOR_ENABLED, enabled)

    fun getDuoBatteryLowColor(): String = getString(KEY_DUO_BATTERY_LOW_COLOR, "#FFEB3B") ?: "#FFEB3B"
    fun setDuoBatteryLowColor(colorHex: String) = putString(KEY_DUO_BATTERY_LOW_COLOR, colorHex)

    fun isIslandBatteryIdleColorEnabled(): Boolean = getBoolean(KEY_ISLAND_BATTERY_IDLE_COLOR_ENABLED, false)
    fun setIslandBatteryIdleColorEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_BATTERY_IDLE_COLOR_ENABLED, enabled)

    fun getIslandBatteryIdleColor(): String = getString(KEY_ISLAND_BATTERY_IDLE_COLOR, "#FFFFFF") ?: "#FFFFFF"
    fun setIslandBatteryIdleColor(colorHex: String) = putString(KEY_ISLAND_BATTERY_IDLE_COLOR, colorHex)

    fun isDuoBatteryCriticalColorEnabled(): Boolean = getBoolean(KEY_DUO_BATTERY_CRITICAL_COLOR_ENABLED, true)
    fun setDuoBatteryCriticalColorEnabled(enabled: Boolean) = putBoolean(KEY_DUO_BATTERY_CRITICAL_COLOR_ENABLED, enabled)

    fun getDuoBatteryCriticalColor(): String = getString(KEY_DUO_BATTERY_CRITICAL_COLOR, "#F44336") ?: "#F44336"
    fun setDuoBatteryCriticalColor(colorHex: String) = putString(KEY_DUO_BATTERY_CRITICAL_COLOR, colorHex)

    fun getDuoBatteryLowLevel(): Int = getInt(KEY_DUO_BATTERY_LOW_LEVEL, DuoBatteryLevels.DEFAULT_LOW)
    fun getDuoBatteryCriticalLevel(): Int = getInt(KEY_DUO_BATTERY_CRITICAL_LEVEL, DuoBatteryLevels.DEFAULT_CRITICAL)

    fun setDuoBatteryLevels(low: Int, critical: Int) {
        putInt(KEY_DUO_BATTERY_LOW_LEVEL, low)
        putInt(KEY_DUO_BATTERY_CRITICAL_LEVEL, critical)
    }

    fun isDuoShowNetworksEnabled(): Boolean = getBoolean(KEY_DUO_SHOW_NETWORKS, true)
    fun setDuoShowNetworksEnabled(enabled: Boolean) = putBoolean(KEY_DUO_SHOW_NETWORKS, enabled)

    fun isDuoDifferentiateWifiEnabled(): Boolean = getBoolean(KEY_DUO_DIFFERENTIATE_WIFI, true)
    fun setDuoDifferentiateWifiEnabled(enabled: Boolean) = putBoolean(KEY_DUO_DIFFERENTIATE_WIFI, enabled)

    fun isDuoShowTimeEnabled(): Boolean = getBoolean(KEY_DUO_SHOW_TIME, false)
    fun setDuoShowTimeEnabled(enabled: Boolean) = putBoolean(KEY_DUO_SHOW_TIME, enabled)
    fun isDuoHideTimeOnLauncherEnabled(): Boolean = getBoolean(KEY_DUO_HIDE_TIME_ON_LAUNCHER, false)
    fun setDuoHideTimeOnLauncherEnabled(enabled: Boolean) = putBoolean(KEY_DUO_HIDE_TIME_ON_LAUNCHER, enabled)

    fun isDuoShowMediaEnabled(): Boolean = getBoolean(KEY_DUO_SHOW_MEDIA, true)
    fun setDuoShowMediaEnabled(enabled: Boolean) = putBoolean(KEY_DUO_SHOW_MEDIA, enabled)

    fun isDuoRotateAlbumArtEnabled(): Boolean = getBoolean(KEY_DUO_ROTATE_ALBUM_ART, false)
    fun setDuoRotateAlbumArtEnabled(enabled: Boolean) = putBoolean(KEY_DUO_ROTATE_ALBUM_ART, enabled)

    fun isDuoShowProgressEnabled(): Boolean = getBoolean(KEY_DUO_SHOW_PROGRESS, true)
    fun setDuoShowProgressEnabled(enabled: Boolean) = putBoolean(KEY_DUO_SHOW_PROGRESS, enabled)

    fun isDuoShowFlashlightEnabled(): Boolean = getBoolean(KEY_DUO_SHOW_FLASHLIGHT, true)
    fun setDuoShowFlashlightEnabled(enabled: Boolean) = putBoolean(KEY_DUO_SHOW_FLASHLIGHT, enabled)

    fun isDuoHideWhenScreenOffEnabled(): Boolean = getBoolean(KEY_DUO_HIDE_WHEN_SCREEN_OFF, true)
    fun setDuoHideWhenScreenOffEnabled(enabled: Boolean) = putBoolean(KEY_DUO_HIDE_WHEN_SCREEN_OFF, enabled)

    fun isDuoHideWhenScreenOffOnlyIdleEnabled(): Boolean = getBoolean(KEY_DUO_HIDE_WHEN_SCREEN_OFF_ONLY_IDLE, false)
    fun setDuoHideWhenScreenOffOnlyIdleEnabled(enabled: Boolean) = putBoolean(KEY_DUO_HIDE_WHEN_SCREEN_OFF_ONLY_IDLE, enabled)

    fun isDuoHideWhenLockedEnabled(): Boolean = getBoolean(KEY_DUO_HIDE_WHEN_LOCKED, false)
    fun setDuoHideWhenLockedEnabled(enabled: Boolean) = putBoolean(KEY_DUO_HIDE_WHEN_LOCKED, enabled)

    fun isDuoShadowEnabled(): Boolean = getBoolean(KEY_DUO_SHADOW, false)
    fun setDuoShadowEnabled(enabled: Boolean) = putBoolean(KEY_DUO_SHADOW, enabled)

    fun isDuoOutlineEnabled(): Boolean = getBoolean(KEY_DUO_OUTLINE_ENABLED, false)
    fun setDuoOutlineEnabled(enabled: Boolean) = putBoolean(KEY_DUO_OUTLINE_ENABLED, enabled)
    fun getDuoOutlineThickness(): Float = getFloat(KEY_DUO_OUTLINE_THICKNESS, 1.5f)
    fun setDuoOutlineThickness(value: Float) = putFloat(KEY_DUO_OUTLINE_THICKNESS, value)
    fun getDuoOutlineColorMode(): Int = getInt(KEY_DUO_OUTLINE_COLOR_MODE, DUO_OUTLINE_AUTO)
    fun setDuoOutlineColorMode(value: Int) = putInt(KEY_DUO_OUTLINE_COLOR_MODE, value)

    fun getDuoOutlineOpacity(): Float = getFloat(KEY_DUO_OUTLINE_OPACITY, 0.8f)
    fun setDuoOutlineOpacity(value: Float) = putFloat(KEY_DUO_OUTLINE_OPACITY, value)

    fun isDuoUseMaterialYouEnabled(): Boolean = getBoolean(KEY_DUO_USE_MATERIAL_YOU, true)
    fun setDuoUseMaterialYouEnabled(enabled: Boolean) = putBoolean(KEY_DUO_USE_MATERIAL_YOU, enabled)
    fun isDuoMatchIslandColorsEnabled(): Boolean = getBoolean(KEY_DUO_MATCH_ISLAND_COLORS, false)
    fun setDuoMatchIslandColorsEnabled(enabled: Boolean) = putBoolean(KEY_DUO_MATCH_ISLAND_COLORS, enabled)

    fun isDuoAdaptiveContrastEnabled(): Boolean = getBoolean(KEY_DUO_ADAPTIVE_CONTRAST, false)
    fun setDuoAdaptiveContrastEnabled(enabled: Boolean) = putBoolean(KEY_DUO_ADAPTIVE_CONTRAST, enabled)

    fun getDuoCustomColor(): String = getString(KEY_DUO_CUSTOM_COLOR, "#FFFFFF") ?: "#FFFFFF"
    fun setDuoCustomColor(colorHex: String) = putString(KEY_DUO_CUSTOM_COLOR, colorHex)

    fun getDuoAction(gesture: String?): Action? = when (gesture) {
        IslandBridgeContract.DUO_TAP -> getDuoTapAction()
        IslandBridgeContract.DUO_DOUBLE_TAP -> getDuoDoubleTapAction()
        IslandBridgeContract.DUO_LONG_PRESS -> getDuoLongPressAction()
        IslandBridgeContract.DUO_SWIPE_DOWN -> getDuoSwipeDownAction()
        else -> null
    }

    fun getDuoTapAction(): Action? = getRemapAction(KEY_DUO_TAP_ACTION)
    fun setDuoTapAction(action: Action?) = setRemapAction(KEY_DUO_TAP_ACTION, action)

    fun getDuoDoubleTapAction(): Action? = getRemapAction(KEY_DUO_DOUBLE_TAP_ACTION)
    fun setDuoDoubleTapAction(action: Action?) = setRemapAction(KEY_DUO_DOUBLE_TAP_ACTION, action)

    fun getDuoLongPressAction(): Action? = getRemapAction(KEY_DUO_LONG_PRESS_ACTION)
    fun setDuoLongPressAction(action: Action?) = setRemapAction(KEY_DUO_LONG_PRESS_ACTION, action)

    fun getDuoSwipeDownAction(): Action? = getRemapAction(KEY_DUO_SWIPE_DOWN_ACTION)
    fun setDuoSwipeDownAction(action: Action?) = setRemapAction(KEY_DUO_SWIPE_DOWN_ACTION, action)

    fun getDuoSlideMode(): String = getString(KEY_DUO_SLIDE_MODE, "none") ?: "none"
    fun setDuoSlideMode(mode: String) = putString(KEY_DUO_SLIDE_MODE, mode)

    fun isDuoSlideTrackEnabled(): Boolean = getBoolean(KEY_DUO_SLIDE_TRACK, false)
    fun setDuoSlideTrackEnabled(enabled: Boolean) = putBoolean(KEY_DUO_SLIDE_TRACK, enabled)

    fun isDuoSlideInvertDirectionEnabled(): Boolean = getBoolean(KEY_DUO_SLIDE_INVERT_DIRECTION, false)
    fun setDuoSlideInvertDirection(enabled: Boolean) = putBoolean(KEY_DUO_SLIDE_INVERT_DIRECTION, enabled)

    // Island
    fun isIslandEnabled(): Boolean = getBoolean(KEY_ISLAND_ENABLED, false)
    fun setIslandEnabled(enabled: Boolean) {
        putBoolean(KEY_ISLAND_ENABLED, enabled)
        if (isIslandSuppressSystemHeadsUpEnabled()) applyHeadsUpSuppression(enabled)
    }

    fun isIslandAutoDetectEnabled(): Boolean = getDisplayBoolean(KEY_ISLAND_USE_AUTO_DETECT, true)
    fun setIslandAutoDetectEnabled(enabled: Boolean) = putDisplayBoolean(KEY_ISLAND_USE_AUTO_DETECT, enabled)

    fun getIslandCameraOffsetX(): Float = getCameraPlacementFloat(KEY_ISLAND_CAMERA_OFFSET_X, 50f, isIslandOrientationProfilesEnabled())
    fun setIslandCameraOffsetX(value: Float) = setCameraPlacementFloat(KEY_ISLAND_CAMERA_OFFSET_X, value, isIslandOrientationProfilesEnabled())

    fun getIslandCameraOffsetY(): Float = getCameraPlacementFloat(KEY_ISLAND_CAMERA_OFFSET_Y, 3f, isIslandOrientationProfilesEnabled())
    fun setIslandCameraOffsetY(value: Float) = setCameraPlacementFloat(KEY_ISLAND_CAMERA_OFFSET_Y, value, isIslandOrientationProfilesEnabled())

    fun getIslandCameraSize(): Float = getCameraPlacementFloat(KEY_ISLAND_CAMERA_SIZE, 1.0f, isIslandOrientationProfilesEnabled())
    fun setIslandCameraSize(value: Float) = setCameraPlacementFloat(KEY_ISLAND_CAMERA_SIZE, value, isIslandOrientationProfilesEnabled())

    fun getIslandMaxWidth(): Float = getDisplayFloat(KEY_ISLAND_MAX_WIDTH, 360f)
    fun setIslandMaxWidth(value: Float) = putDisplayFloat(KEY_ISLAND_MAX_WIDTH, value)

    // 0 means auto, following the max width
    fun getIslandPeekWidth(): Float = getDisplayFloat(KEY_ISLAND_PEEK_WIDTH, 0f)
    fun setIslandPeekWidth(value: Float) = putDisplayFloat(KEY_ISLAND_PEEK_WIDTH, value)

    fun getIslandCutoutGap(): Float = getDisplayFloat(KEY_ISLAND_CUTOUT_GAP, 6f)
    fun setIslandCutoutGap(value: Float) = putDisplayFloat(KEY_ISLAND_CUTOUT_GAP, value)
    fun isIslandCameraGapEnabled(): Boolean = getDisplayBoolean(KEY_ISLAND_CAMERA_GAP_ENABLED, true)
    fun setIslandCameraGapEnabled(enabled: Boolean) = putDisplayBoolean(KEY_ISLAND_CAMERA_GAP_ENABLED, enabled)
    fun getIslandPaddingAround(): Float = getDisplayFloat(KEY_ISLAND_PADDING_AROUND, 6f)
    fun setIslandPaddingAround(value: Float) = putDisplayFloat(KEY_ISLAND_PADDING_AROUND, value)

    fun isIslandSuppressSystemHeadsUpEnabled(): Boolean = getBoolean(KEY_ISLAND_SUPPRESS_SYSTEM_HEADS_UP, false)
    fun setIslandSuppressSystemHeadsUpEnabled(enabled: Boolean) {
        putBoolean(KEY_ISLAND_SUPPRESS_SYSTEM_HEADS_UP, enabled)
        applyHeadsUpSuppression(enabled && isIslandEnabled())
    }

    fun isIslandHideWhenScreenOffEnabled(): Boolean = getBoolean(KEY_ISLAND_HIDE_WHEN_SCREEN_OFF, true)
    fun setIslandHideWhenScreenOffEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_HIDE_WHEN_SCREEN_OFF, enabled)

    fun getIslandLauncherMode(entryId: String): String {
        getString(KEY_ISLAND_LAUNCHER_MODE_PREFIX + entryId)?.let { return it }
        val legacyKey =
            when (entryId) {
                "time", "battery" -> KEY_ISLAND_TIME_BATTERY_LAUNCHER_ONLY
                "calendar" -> KEY_ISLAND_CALENDAR_LAUNCHER_ONLY
                "alarm" -> KEY_ISLAND_ALARM_LAUNCHER_ONLY
                else -> null
            }
        val legacyOnly =
            if (legacyKey != null) {
                getBoolean(legacyKey, false)
            } else {
                IslandPriorityEntries.isProvider(entryId) &&
                    IslandPriorityEntries.providerPackage(entryId) in ProviderTrustStore(this).launcherOnly()
            }
        return if (legacyOnly) ISLAND_LAUNCHER_ONLY else ISLAND_LAUNCHER_DEFAULT
    }

    fun setIslandLauncherMode(
        entryId: String,
        mode: String,
    ) = putString(KEY_ISLAND_LAUNCHER_MODE_PREFIX + entryId, mode)

    fun getIslandLockMode(entryId: String): String {
        getString(KEY_ISLAND_LOCK_MODE_PREFIX + entryId)?.let { return it }
        val hiddenWhileLocked =
            when (entryId) {
                "time" -> getBoolean(KEY_ISLAND_TIME_HIDE_LOCKED, false)
                "battery" -> getBoolean(KEY_ISLAND_BATTERY_HIDE_LOCKED, false)
                "calendar" -> getBoolean(KEY_ISLAND_CALENDAR_HIDE_LOCKED, false)
                "notifications" -> getBoolean(KEY_ISLAND_NOTIF_DISABLE_LOCKED, true)
                else ->
                    IslandPriorityEntries.isProvider(entryId) &&
                        IslandPriorityEntries.providerPackage(entryId) in ProviderTrustStore(this).hideWhenLocked()
            }
        return if (hiddenWhileLocked) ISLAND_LOCK_UNLOCKED else ISLAND_LOCK_ALWAYS
    }

    fun setIslandLockMode(
        entryId: String,
        mode: String,
    ) = putString(KEY_ISLAND_LOCK_MODE_PREFIX + entryId, mode)

    fun getIslandRotationMode(entryId: String): String =
        getString(KEY_ISLAND_ROTATION_MODE_PREFIX + entryId) ?: ISLAND_ROTATION_DEFAULT

    fun setIslandRotationMode(
        entryId: String,
        mode: String,
    ) = putString(KEY_ISLAND_ROTATION_MODE_PREFIX + entryId, mode)

    fun getIslandChipOverride(entryId: String): Boolean? =
        if (contains(KEY_ISLAND_CHIP_PREFIX + entryId)) getBoolean(KEY_ISLAND_CHIP_PREFIX + entryId, false) else null

    fun isIslandShowInBubble(source: String): Boolean = getBoolean(KEY_ISLAND_BUBBLE_PREFIX + source, false)
    fun setIslandShowInBubble(source: String, enabled: Boolean) = putBoolean(KEY_ISLAND_BUBBLE_PREFIX + source, enabled)

    fun isIslandSwipeSwitchBubblesEnabled(): Boolean = getBoolean(KEY_ISLAND_SWIPE_SWITCH_BUBBLES, true)
    fun setIslandSwipeSwitchBubblesEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SWIPE_SWITCH_BUBBLES, enabled)

    fun isIslandBriefOnly(entryId: String): Boolean = getBoolean(KEY_ISLAND_BRIEF_ONLY_PREFIX + entryId, false)
    fun setIslandBriefOnly(entryId: String, enabled: Boolean) = putBoolean(KEY_ISLAND_BRIEF_ONLY_PREFIX + entryId, enabled)

    fun setIslandChip(
        entryId: String,
        chip: Boolean,
    ) = putBoolean(KEY_ISLAND_CHIP_PREFIX + entryId, chip)

    fun getIslandShowWhen(): String =
        getString(KEY_ISLAND_SHOW_WHEN, null)
            ?: if (isIslandHideWhenScreenOffEnabled()) ISLAND_SHOW_WHEN_UNLOCKED else ISLAND_SHOW_WHEN_ALWAYS
    fun setIslandShowWhen(value: String) = putString(KEY_ISLAND_SHOW_WHEN, value)

    fun getIslandDismissDirection(): String =
        getString(KEY_ISLAND_DISMISS_DIRECTION, ISLAND_DISMISS_HORIZONTAL) ?: ISLAND_DISMISS_HORIZONTAL

    fun setIslandDismissDirection(value: String) = putString(KEY_ISLAND_DISMISS_DIRECTION, value)

    fun getIslandTimeoutMs(): Long = getLong(KEY_ISLAND_TIMEOUT_MS, 4500L)
    fun setIslandTimeoutMs(value: Long) = putLong(KEY_ISLAND_TIMEOUT_MS, value)

    fun isIslandTimeoutAfterMarqueeEnabled(): Boolean = getBoolean(KEY_ISLAND_TIMEOUT_AFTER_MARQUEE, false)

    fun setIslandTimeoutAfterMarqueeEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_TIMEOUT_AFTER_MARQUEE, enabled)

    fun isIslandBorderOutlineEnabled(): Boolean = getBoolean(KEY_ISLAND_BORDER_OUTLINE_ENABLED, false)
    fun setIslandBorderOutlineEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_BORDER_OUTLINE_ENABLED, enabled)

    fun getIslandBorderOutlineColor(): String =
        getString(KEY_ISLAND_BORDER_OUTLINE_COLOR, ISLAND_BORDER_OUTLINE_DEFAULT_COLOR) ?: ISLAND_BORDER_OUTLINE_DEFAULT_COLOR
    fun setIslandBorderOutlineColor(colorHex: String) = putString(KEY_ISLAND_BORDER_OUTLINE_COLOR, colorHex)

    fun isIslandBorderOutlineDynamicEnabled(): Boolean = getBoolean(KEY_ISLAND_BORDER_OUTLINE_DYNAMIC, false)
    fun setIslandBorderOutlineDynamicEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_BORDER_OUTLINE_DYNAMIC, enabled)

    fun isIslandBorderOutlineHiddenWhenExpanded(): Boolean = getBoolean(KEY_ISLAND_BORDER_OUTLINE_HIDE_EXPANDED, false)
    fun setIslandBorderOutlineHiddenWhenExpanded(hidden: Boolean) = putBoolean(KEY_ISLAND_BORDER_OUTLINE_HIDE_EXPANDED, hidden)

    fun getIslandBorderOutlineThickness(): Float = getDisplayFloat(KEY_ISLAND_BORDER_OUTLINE_THICKNESS, 1f)
    fun setIslandBorderOutlineThickness(value: Float) = putDisplayFloat(KEY_ISLAND_BORDER_OUTLINE_THICKNESS, value)

    fun isIslandShadowEnabled(): Boolean = getBoolean(KEY_ISLAND_SHADOW, false)
    fun setIslandShadowEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHADOW, enabled)

    fun getIslandShadowBlur(): Float = getFloat(KEY_ISLAND_SHADOW_BLUR, 16f)
    fun setIslandShadowBlur(value: Float) = putFloat(KEY_ISLAND_SHADOW_BLUR, value)

    fun getIslandShadowSpread(): Float = getFloat(KEY_ISLAND_SHADOW_SPREAD, 0f)
    fun setIslandShadowSpread(value: Float) = putFloat(KEY_ISLAND_SHADOW_SPREAD, value)

    fun getIslandShadowOffsetY(): Float = getFloat(KEY_ISLAND_SHADOW_OFFSET_Y, 4f)
    fun setIslandShadowOffsetY(value: Float) = putFloat(KEY_ISLAND_SHADOW_OFFSET_Y, value)

    fun getIslandShadowOpacity(): Float = getFloat(KEY_ISLAND_SHADOW_OPACITY, 0.5f)
    fun setIslandShadowOpacity(value: Float) = putFloat(KEY_ISLAND_SHADOW_OPACITY, value)

    fun getIslandShadowWhen(): String =
        when (val stored = getString(KEY_ISLAND_SHADOW_WHEN, null)) {
            ISLAND_SHADOW_WHEN_COMPACT, ISLAND_SHADOW_WHEN_EXPANDED -> stored
            else -> ISLAND_SHADOW_WHEN_ALWAYS
        }
    fun setIslandShadowWhen(value: String) = putString(KEY_ISLAND_SHADOW_WHEN, value)

    fun isIslandShadowInvertDarkEnabled(): Boolean = getBoolean(KEY_ISLAND_SHADOW_INVERT_DARK, false)
    fun setIslandShadowInvertDarkEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHADOW_INVERT_DARK, enabled)

    fun isIslandShadowDynamicEnabled(): Boolean = getBoolean(KEY_ISLAND_SHADOW_DYNAMIC, false)
    fun setIslandShadowDynamicEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHADOW_DYNAMIC, enabled)

    fun isIslandPulseShadowEnabled(): Boolean = getBoolean(KEY_ISLAND_PULSE_SHADOW_ON_NOTIFICATION, false)
    fun setIslandPulseShadowEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_PULSE_SHADOW_ON_NOTIFICATION, enabled)

    fun getIslandPulseShadowBlur(): Float = getFloat(KEY_ISLAND_PULSE_SHADOW_BLUR, 20f)
    fun setIslandPulseShadowBlur(value: Float) = putFloat(KEY_ISLAND_PULSE_SHADOW_BLUR, value)

    fun getIslandPulseShadowSpread(): Float = getFloat(KEY_ISLAND_PULSE_SHADOW_SPREAD_DP, 6f)
    fun setIslandPulseShadowSpread(value: Float) = putFloat(KEY_ISLAND_PULSE_SHADOW_SPREAD_DP, value)

    fun getIslandPulseShadowOffsetY(): Float = getFloat(KEY_ISLAND_PULSE_SHADOW_OFFSET_Y, 1f)
    fun setIslandPulseShadowOffsetY(value: Float) = putFloat(KEY_ISLAND_PULSE_SHADOW_OFFSET_Y, value)

    fun getIslandPulseShadowOpacity(): Float = getFloat(KEY_ISLAND_PULSE_SHADOW_OPACITY, 0.35f)
    fun setIslandPulseShadowOpacity(value: Float) = putFloat(KEY_ISLAND_PULSE_SHADOW_OPACITY, value)

    fun getIslandPulseShadowDurationMs(): Float = getFloat(KEY_ISLAND_PULSE_SHADOW_DURATION_MS, 1450f)
    fun setIslandPulseShadowDurationMs(value: Float) = putFloat(KEY_ISLAND_PULSE_SHADOW_DURATION_MS, value)

    fun isIslandShowGlowEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_GLOW, true)
    fun setIslandShowGlowEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_GLOW, enabled)
    fun getIslandGlowIntensity(): Float = getFloat(KEY_ISLAND_GLOW_INTENSITY, 1f)
    fun setIslandGlowIntensity(value: Float) = putFloat(KEY_ISLAND_GLOW_INTENSITY, value)
    fun getIslandGlowSize(): Float = getFloat(KEY_ISLAND_GLOW_SIZE, 1f)
    fun setIslandGlowSize(value: Float) = putFloat(KEY_ISLAND_GLOW_SIZE, value)
    fun isIslandGlowDynamicEnabled(): Boolean = getBoolean(KEY_ISLAND_GLOW_DYNAMIC, true)
    fun setIslandGlowDynamicEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_GLOW_DYNAMIC, enabled)
    fun getIslandGlowColor(): String =
        getString(KEY_ISLAND_GLOW_COLOR, ISLAND_GLOW_DEFAULT_COLOR) ?: ISLAND_GLOW_DEFAULT_COLOR
    fun setIslandGlowColor(colorHex: String) = putString(KEY_ISLAND_GLOW_COLOR, colorHex)
    fun isIslandExpandedDarkNoticeDismissed(): Boolean = getBoolean(KEY_ISLAND_EXPANDED_DARK_NOTICE_DISMISSED, false)
    fun setIslandExpandedDarkNoticeDismissed(dismissed: Boolean) = putBoolean(KEY_ISLAND_EXPANDED_DARK_NOTICE_DISMISSED, dismissed)
    fun isIslandPreferStillEnabled(): Boolean = getBoolean(KEY_ISLAND_PREFER_STILL, false)
    fun setIslandPreferStillEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_PREFER_STILL, enabled)
    fun isIslandStillHideMediaIconEnabled(): Boolean = getBoolean(KEY_ISLAND_STILL_HIDE_MEDIA_ICON, false)
    fun setIslandStillHideMediaIconEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_STILL_HIDE_MEDIA_ICON, enabled)

    fun isIslandNotifThemedBubbleEnabled(): Boolean = getBoolean(KEY_ISLAND_NOTIF_THEMED_BUBBLE, false)
    fun setIslandNotifThemedBubbleEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_NOTIF_THEMED_BUBBLE, enabled)

    fun isIslandNotifThemedBubbleActive(): Boolean =
        isIslandNotifThemedBubbleEnabled() && getBoolean(KEY_ISLAND_THEMED_APP_ICONS, false)

    fun getIslandExpandedWidth(): Float = getDisplayFloat(KEY_ISLAND_EXPANDED_WIDTH, 360f)
    fun setIslandExpandedWidth(value: Float) = putDisplayFloat(KEY_ISLAND_EXPANDED_WIDTH, value)

    fun getIslandExpandedRoundness(): Float = getDisplayFloat(KEY_ISLAND_EXPANDED_ROUNDNESS, 24f)
    fun setIslandExpandedRoundness(value: Float) = putDisplayFloat(KEY_ISLAND_EXPANDED_ROUNDNESS, value)

    fun getIslandExpandedPadding(): Float = getDisplayFloat(KEY_ISLAND_EXPANDED_PADDING, 16f)
    fun setIslandExpandedPadding(value: Float) = putDisplayFloat(KEY_ISLAND_EXPANDED_PADDING, value)

    fun getIslandExpandedTopPadding(): Float = getDisplayFloat(KEY_ISLAND_EXPANDED_TOP_PADDING, 0f)
    fun setIslandExpandedTopPadding(value: Float) = putDisplayFloat(KEY_ISLAND_EXPANDED_TOP_PADDING, value)

    fun getIslandExpandedOffsetY(): Float = getDisplayFloat(KEY_ISLAND_EXPANDED_OFFSET_Y, 0f)
    fun setIslandExpandedOffsetY(value: Float) = putDisplayFloat(KEY_ISLAND_EXPANDED_OFFSET_Y, value)
    fun getIslandExpandedBottomPadding(): Float = getDisplayFloat(KEY_ISLAND_EXPANDED_BOTTOM_PADDING, 12f)
    fun setIslandExpandedBottomPadding(value: Float) = putDisplayFloat(KEY_ISLAND_EXPANDED_BOTTOM_PADDING, value)

    fun getIslandExpandedTimeoutMs(): Long = getLong(KEY_ISLAND_EXPANDED_TIMEOUT_MS, 0L)
    fun setIslandExpandedTimeoutMs(value: Long) = putLong(KEY_ISLAND_EXPANDED_TIMEOUT_MS, value)

    fun isIslandCatchUpEnabled(): Boolean = isIslandNotifHubEnabled() || getBoolean(KEY_ISLAND_CATCH_UP_ENABLED, true)
    fun setIslandCatchUpEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_CATCH_UP_ENABLED, enabled)

    // The stored value is kept as the hub's pin duration while the bubble itself never expires
    fun getIslandCatchUpStoredMs(): Long = getLong(KEY_ISLAND_CATCH_UP_TIMEOUT_MS, 10000L)

    fun getIslandCatchUpTimeoutMs(): Long = if (isIslandNotifHubEnabled()) 0L else getIslandCatchUpStoredMs()
    fun setIslandCatchUpTimeoutMs(value: Long) = putLong(KEY_ISLAND_CATCH_UP_TIMEOUT_MS, value)

    fun isIslandCatchUpInfinite(): Boolean = getIslandCatchUpTimeoutMs() <= 0L

    // Ignores the hub's override, for features that borrow the catch-up duration
    fun isIslandCatchUpStoredInfinite(): Boolean = getIslandCatchUpStoredMs() <= 0L

    fun isIslandShowMediaEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_MEDIA, true)
    fun setIslandShowMediaEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_MEDIA, enabled)

    fun loadIslandMediaExcludedApps() = loadAppSelection(KEY_ISLAND_MEDIA_EXCLUDED_APPS)
    fun saveIslandMediaExcludedApps(apps: List<AppSelection>) = saveAppSelection(KEY_ISLAND_MEDIA_EXCLUDED_APPS, apps)
    fun updateIslandMediaExcludedAppSelection(packageName: String, enabled: Boolean) =
        updateAppSelection(KEY_ISLAND_MEDIA_EXCLUDED_APPS, packageName, enabled)

    fun isIslandShowCalendarEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_CALENDAR, false)
    fun setIslandShowCalendarEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_CALENDAR, enabled)

    fun isIslandShowConsciousGateEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_CONSCIOUS_GATE, true)
    fun setIslandShowConsciousGateEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_CONSCIOUS_GATE, enabled)

    fun isIslandShowFlashlightEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_FLASHLIGHT, true)
    fun setIslandShowFlashlightEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_FLASHLIGHT, enabled)

    fun isIslandShowTimeBatteryEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_TIME_BATTERY, false)
    fun setIslandShowTimeBatteryEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_TIME_BATTERY, enabled)

    fun isIslandShowBatteryEnabled(): Boolean =
        if (contains(KEY_ISLAND_SHOW_BATTERY)) getBoolean(KEY_ISLAND_SHOW_BATTERY, false) else isIslandShowTimeBatteryEnabled()
    fun setIslandShowBatteryEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_BATTERY, enabled)

    fun isIslandBatteryPeekAlertsEnabled(): Boolean = getBoolean(KEY_ISLAND_BATTERY_PEEK_ALERTS, true)
    fun setIslandBatteryPeekAlertsEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_BATTERY_PEEK_ALERTS, enabled)

    fun getIslandBatteryStyle(): String =
        getString(KEY_ISLAND_BATTERY_STYLE, ISLAND_BATTERY_STYLE_RING) ?: ISLAND_BATTERY_STYLE_RING
    fun setIslandBatteryStyle(value: String) = putString(KEY_ISLAND_BATTERY_STYLE, value)

    fun getIslandDevicesBatteryStyle(): String =
        getString(KEY_ISLAND_DEVICES_BATTERY_STYLE, ISLAND_BATTERY_STYLE_RING) ?: ISLAND_BATTERY_STYLE_RING
    fun setIslandDevicesBatteryStyle(value: String) = putString(KEY_ISLAND_DEVICES_BATTERY_STYLE, value)

    fun isIslandBatteryPercentageEnabled(): Boolean = getBoolean(KEY_ISLAND_BATTERY_PERCENTAGE, false)
    fun setIslandBatteryPercentageEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_BATTERY_PERCENTAGE, enabled)

    fun getIslandLongPressAction(): Action? = getRemapAction(KEY_ISLAND_LONG_PRESS_ACTION)
    fun setIslandLongPressAction(action: Action?) = setRemapAction(KEY_ISLAND_LONG_PRESS_ACTION, action)

    fun getIslandSlideMode(): String = getString(KEY_ISLAND_SLIDE_MODE, "none") ?: "none"
    fun setIslandSlideMode(mode: String) = putString(KEY_ISLAND_SLIDE_MODE, mode)

    fun isIslandLikeWhilePlayingEnabled(): Boolean = getBoolean(KEY_ISLAND_LIKE_WHILE_PLAYING, false)
    fun setIslandLikeWhilePlayingEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_LIKE_WHILE_PLAYING, enabled)

    fun isIslandSlideTrackEnabled(): Boolean = getBoolean(KEY_ISLAND_SLIDE_TRACK, false)
    fun setIslandSlideTrackEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SLIDE_TRACK, enabled)

    fun isIslandSlideInvertDirectionEnabled(): Boolean = getBoolean(KEY_ISLAND_SLIDE_INVERT_DIRECTION, true)
    fun setIslandSlideInvertDirection(enabled: Boolean) = putBoolean(KEY_ISLAND_SLIDE_INVERT_DIRECTION, enabled)

    fun isIslandBatteryIconConditional(): Boolean = getBoolean(KEY_ISLAND_BATTERY_ICON_CONDITIONAL, false)
    fun setIslandBatteryIconConditional(enabled: Boolean) = putBoolean(KEY_ISLAND_BATTERY_ICON_CONDITIONAL, enabled)
    fun isIslandBatteryStatusIconEnabled(): Boolean = getBoolean(KEY_ISLAND_BATTERY_STATUS_ICON, false)
    fun setIslandBatteryStatusIconEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_BATTERY_STATUS_ICON, enabled)
    fun isIslandBatteryPercentageConditional(): Boolean = getBoolean(KEY_ISLAND_BATTERY_PERCENTAGE_CONDITIONAL, false)

    fun isIslandBatteryOnlyLowEnabled(): Boolean = getBoolean(KEY_ISLAND_BATTERY_ONLY_LOW, false)
    fun setIslandBatteryOnlyLowEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_BATTERY_ONLY_LOW, enabled)

    fun isIslandDevicesBatteryOnlyLowEnabled(): Boolean = getBoolean(KEY_ISLAND_DEVICES_BATTERY_ONLY_LOW, false)
    fun setIslandDevicesBatteryOnlyLowEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_DEVICES_BATTERY_ONLY_LOW, enabled)
    fun setIslandBatteryPercentageConditional(enabled: Boolean) = putBoolean(KEY_ISLAND_BATTERY_PERCENTAGE_CONDITIONAL, enabled)

    fun getIslandCalendarHiddenEvents(): Set<String> =
        prefs.getStringSet(KEY_ISLAND_CALENDAR_HIDDEN_EVENTS, emptySet())?.toSet() ?: emptySet()

    fun setIslandCalendarHiddenEvents(keys: Set<String>) {
        prefs.edit().putStringSet(KEY_ISLAND_CALENDAR_HIDDEN_EVENTS, keys).apply()
    }

    fun getIslandCalendarIcons(): Map<Long, String> =
        try {
            val json = org.json.JSONObject(getString(KEY_ISLAND_CALENDAR_ICONS, "{}") ?: "{}")
            json.keys().asSequence().mapNotNull { key -> key.toLongOrNull()?.let { it to json.getString(key) } }.toMap()
        } catch (_: Exception) {
            emptyMap()
        }

    fun setIslandCalendarIcon(calendarId: Long, icon: String?) {
        val updated = getIslandCalendarIcons().toMutableMap()
        if (icon.isNullOrBlank()) updated.remove(calendarId) else updated[calendarId] = icon
        val json = org.json.JSONObject()
        updated.forEach { (id, value) -> json.put(id.toString(), value) }
        putString(KEY_ISLAND_CALENDAR_ICONS, json.toString())
    }

    fun isIslandShowTimersEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_TIMERS, true)
    fun setIslandShowTimersEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_TIMERS, enabled)

    fun isIslandTimersShowScreenRecorderEnabled(): Boolean = getBoolean(KEY_ISLAND_TIMERS_SHOW_SCREEN_RECORDER, true)
    fun setIslandTimersShowScreenRecorderEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_TIMERS_SHOW_SCREEN_RECORDER, enabled)
    fun isIslandTimersFilterAppsEnabled(): Boolean = getBoolean(KEY_ISLAND_TIMERS_FILTER_APPS, false)
    fun setIslandTimersFilterAppsEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_TIMERS_FILTER_APPS, enabled)
    fun loadIslandTimersSelectedApps() = loadAppSelection(KEY_ISLAND_TIMERS_SELECTED_APPS)
    fun saveIslandTimersSelectedApps(apps: List<AppSelection>) = saveAppSelection(KEY_ISLAND_TIMERS_SELECTED_APPS, apps)
    fun updateIslandTimersAppSelection(packageName: String, enabled: Boolean) = updateAppSelection(KEY_ISLAND_TIMERS_SELECTED_APPS, packageName, enabled)

    fun isIslandShowNetworkEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_NETWORK, true)
    fun setIslandShowNetworkEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_NETWORK, enabled)
    fun isIslandNetworkActivityEnabled(): Boolean = getBoolean(KEY_ISLAND_NETWORK_ACTIVITY, true)
    fun setIslandNetworkActivityEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_NETWORK_ACTIVITY, enabled)
    fun isIslandNetworkVpnEnabled(): Boolean = getBoolean(KEY_ISLAND_NETWORK_VPN, true)
    fun setIslandNetworkVpnEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_NETWORK_VPN, enabled)
    fun isIslandSignalLowOnlyEnabled(): Boolean = getBoolean(KEY_ISLAND_SIGNAL_LOW_ONLY, false)
    fun setIslandSignalLowOnlyEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SIGNAL_LOW_ONLY, enabled)
    fun getIslandBriefCardShapes(): Map<String, String> =
        getString(KEY_ISLAND_BRIEF_CARD_SHAPES, null)?.split(",")?.filter { "=" in it }
            ?.associate { it.substringBefore("=") to it.substringAfter("=") }.orEmpty()
    fun setIslandBriefCardShape(packageName: String, shape: String) = putString(
        KEY_ISLAND_BRIEF_CARD_SHAPES,
        (getIslandBriefCardShapes() + (packageName to shape)).entries.joinToString(",") { "${it.key}=${it.value}" },
    )

    private fun getAddresses(key: String): Set<String> =
        getString(key, null)?.split(",")?.filter { it.isNotBlank() }?.toSet().orEmpty()

    // Devices listed when the choice was last made count as known, anything else is new
    fun isIslandDeviceAlertEnabled(address: String): Boolean {
        if (address in getAddresses(KEY_ISLAND_DEVICES_ALERTS_MUTED)) return false
        val known = getAddresses(KEY_ISLAND_DEVICES_ALERTS_KNOWN)
        return known.isEmpty() || address in known || isIslandDeviceAlertNewEnabled()
    }

    fun isIslandDeviceAlertNewEnabled(): Boolean = getBoolean(KEY_ISLAND_DEVICES_ALERTS_NEW, true)

    fun setIslandDeviceAlert(address: String, enabled: Boolean, listed: List<String>) {
        val muted = getAddresses(KEY_ISLAND_DEVICES_ALERTS_MUTED)
        putString(KEY_ISLAND_DEVICES_ALERTS_MUTED, (if (enabled) muted - address else muted + address).joinToString(","))
        rememberIslandAlertDevices(listed)
    }

    fun setIslandDeviceAlertNew(enabled: Boolean, listed: List<String>) {
        putBoolean(KEY_ISLAND_DEVICES_ALERTS_NEW, enabled)
        rememberIslandAlertDevices(listed)
    }

    private fun rememberIslandAlertDevices(listed: List<String>) =
        putString(KEY_ISLAND_DEVICES_ALERTS_KNOWN, (getAddresses(KEY_ISLAND_DEVICES_ALERTS_KNOWN) + listed).joinToString(","))

    fun getIslandProviderCardShapes(packageName: String): Set<String> =
        getString(KEY_ISLAND_PROVIDER_CARD_SHAPES_PREFIX + packageName, null)?.split(",")?.filter { it.isNotBlank() }?.toSet().orEmpty()
    fun setIslandProviderCardShapes(packageName: String, shapes: Set<String>) =
        putString(KEY_ISLAND_PROVIDER_CARD_SHAPES_PREFIX + packageName, shapes.sorted().joinToString(","))

    fun getIslandPriorityOrder(): List<String>? =
        getString(KEY_ISLAND_PRIORITY_ORDER, null)?.split(",")?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }
    fun setIslandPriorityOrder(order: List<String>?) = putString(KEY_ISLAND_PRIORITY_ORDER, order?.joinToString(","))
    fun getIslandHiddenEntries(): Set<String> =
        getString(KEY_ISLAND_HIDDEN_ENTRIES, null)?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: DEFAULT_ISLAND_HIDDEN_ENTRIES
    fun setIslandHiddenEntries(ids: Set<String>) = putString(KEY_ISLAND_HIDDEN_ENTRIES, ids.joinToString(","))
    fun isIslandSignalWifiEnabled(): Boolean = getBoolean(KEY_ISLAND_SIGNAL_WIFI, false)
    fun setIslandSignalWifiEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SIGNAL_WIFI, enabled)
    fun isIslandShowSignalEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_SIGNAL, false)
    fun setIslandShowSignalEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_SIGNAL, enabled)
    fun isIslandSignalShowModeEnabled(): Boolean = getBoolean(KEY_ISLAND_SIGNAL_SHOW_MODE, false)
    fun setIslandSignalShowModeEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SIGNAL_SHOW_MODE, enabled)
    fun getIslandSignalNetworkTypes(): Set<NetworkType> =
        (getString(KEY_ISLAND_SIGNAL_NETWORK_TYPES, "NETWORK_5G,NETWORK_4G,NETWORK_3G,NETWORK_OTHER") ?: "")
            .split(",")
            .mapNotNull { name -> NetworkType.entries.firstOrNull { it.name == name } }
            .toSet()
    fun setIslandSignalNetworkTypes(types: Set<NetworkType>) = putString(KEY_ISLAND_SIGNAL_NETWORK_TYPES, types.joinToString(",") { it.name })

    fun isIslandShowSoundModeEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_SOUND_MODE, true)
    fun setIslandShowSoundModeEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_SOUND_MODE, enabled)

    fun isIslandSoundModeKeepIconEnabled(): Boolean = getBoolean(KEY_ISLAND_SOUND_MODE_KEEP_ICON, true)
    fun setIslandSoundModeKeepIconEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SOUND_MODE_KEEP_ICON, enabled)

    fun isIslandShowAlarmEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_ALARM, false)
    fun setIslandShowAlarmEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_ALARM, enabled)

    fun getIslandAlarmWindowHours(): Int = getInt(KEY_ISLAND_ALARM_WINDOW_HOURS, 12)
    fun setIslandAlarmWindowHours(hours: Int) = putInt(KEY_ISLAND_ALARM_WINDOW_HOURS, hours)

    fun isIslandAlarmShowRemainingEnabled(): Boolean = getBoolean(KEY_ISLAND_ALARM_SHOW_REMAINING, false)
    fun setIslandAlarmShowRemainingEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_ALARM_SHOW_REMAINING, enabled)

    fun isIslandShowTravelEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_TRAVEL, true)
    fun setIslandShowTravelEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_TRAVEL, enabled)

    fun isIslandShowCaffeinateEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_CAFFEINATE, true)
    fun setIslandShowCaffeinateEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_CAFFEINATE, enabled)
    fun isIslandCaffeinateShowTimeEnabled(): Boolean = getBoolean(KEY_ISLAND_CAFFEINATE_SHOW_TIME, false)
    fun setIslandCaffeinateShowTimeEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_CAFFEINATE_SHOW_TIME, enabled)

    fun isIslandShowDevicesEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_DEVICES, true)
    fun setIslandShowDevicesEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_DEVICES, enabled)

    fun isIslandShowNavigationEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_NAVIGATION, true)
    fun setIslandShowNavigationEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_NAVIGATION, enabled)

    fun getIslandNavigationOnNew(): String =
        getString(KEY_ISLAND_NAVIGATION_ON_NEW, ISLAND_NAVIGATION_ON_NEW_PEEK) ?: ISLAND_NAVIGATION_ON_NEW_PEEK
    fun setIslandNavigationOnNew(mode: String) = putString(KEY_ISLAND_NAVIGATION_ON_NEW, mode)

    fun isIslandNavigationPeekAfterExpandEnabled(): Boolean = getBoolean(KEY_ISLAND_NAVIGATION_PEEK_AFTER_EXPAND, false)
    fun setIslandNavigationPeekAfterExpandEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_NAVIGATION_PEEK_AFTER_EXPAND, enabled)

    fun isIslandNavigationHideWhileDrivingEnabled(): Boolean = getBoolean(KEY_ISLAND_NAVIGATION_HIDE_WHILE_DRIVING, false)
    fun setIslandNavigationHideWhileDrivingEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_NAVIGATION_HIDE_WHILE_DRIVING, enabled)
    fun isIslandNavigationHideInAppEnabled(): Boolean = getBoolean(KEY_ISLAND_NAVIGATION_HIDE_IN_APP, false)
    fun setIslandNavigationHideInAppEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_NAVIGATION_HIDE_IN_APP, enabled)

    fun getIslandNavigationExpandDistance(): Int = getInt(KEY_ISLAND_NAVIGATION_EXPAND_DISTANCE, 200)
    fun setIslandNavigationExpandDistance(meters: Int) = putInt(KEY_ISLAND_NAVIGATION_EXPAND_DISTANCE, meters)

    fun isIslandShowHotspotEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_HOTSPOT, false)
    fun setIslandShowHotspotEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_HOTSPOT, enabled)

    fun isSeasonalEffectsEnabled(): Boolean = getBoolean(KEY_SEASONAL_EFFECTS, !com.sameerasw.essentials.utils.DeviceUtils.isLowEndDevice(context))

    fun setSeasonalEffectsEnabled(enabled: Boolean) = putBoolean(KEY_SEASONAL_EFFECTS, enabled)

    fun isIslandShowDeviceStateEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_DEVICE_STATE, false)
    fun setIslandShowDeviceStateEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_DEVICE_STATE, enabled)
    fun isIslandShowStarlinkEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_STARLINK, false)
    fun setIslandShowStarlinkEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_STARLINK, enabled)

    fun isIslandBriefEnabled(): Boolean = getBoolean(KEY_ISLAND_BRIEF_ENABLED, false)
    fun setIslandBriefEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_BRIEF_ENABLED, enabled)

    fun getIslandShadeTheme(): String =
        when (getString(KEY_ISLAND_SHADE_THEME, ISLAND_SHADE_THEME_DARK)) {
            ISLAND_SHADE_THEME_AUTO -> ISLAND_SHADE_THEME_AUTO
            ISLAND_SHADE_THEME_LIGHT -> ISLAND_SHADE_THEME_LIGHT
            else -> ISLAND_SHADE_THEME_DARK
        }

    fun setIslandShadeTheme(theme: String) = putString(KEY_ISLAND_SHADE_THEME, theme)

    fun isLiveUpdatesEnabled(): Boolean = getBoolean(KEY_LIVE_UPDATES_ENABLED, false)
    fun setLiveUpdatesEnabled(enabled: Boolean) = putBoolean(KEY_LIVE_UPDATES_ENABLED, enabled)

    fun isMediaChipEnabled(): Boolean = getBoolean(KEY_MEDIA_CHIP_ENABLED, false)
    fun setMediaChipEnabled(enabled: Boolean) = putBoolean(KEY_MEDIA_CHIP_ENABLED, enabled)

    fun getLiveUpdatesPriorityOrder(): List<String>? =
        getString(KEY_LIVE_UPDATES_PRIORITY_ORDER, null)?.split(",")?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }
    fun setLiveUpdatesPriorityOrder(order: List<String>?) = putString(KEY_LIVE_UPDATES_PRIORITY_ORDER, order?.joinToString(","))

    fun isLiveUpdatesPluginEnabled(id: String, default: Boolean): Boolean = getBoolean(KEY_LIVE_UPDATES_PLUGIN_PREFIX + id, default)
    fun setLiveUpdatesPluginEnabled(id: String, enabled: Boolean) = putBoolean(KEY_LIVE_UPDATES_PLUGIN_PREFIX + id, enabled)

    fun getLiveUpdatesBatteryLowLevel(): Int = getInt(KEY_LIVE_UPDATES_BATTERY_LOW_LEVEL, 20).coerceIn(5, 50)
    fun setLiveUpdatesBatteryLowLevel(level: Int) = putInt(KEY_LIVE_UPDATES_BATTERY_LOW_LEVEL, level)

    fun getLiveUpdatesMediaChip(): String = getString(KEY_LIVE_UPDATES_MEDIA_CHIP, LIVE_UPDATES_MEDIA_CHIP_SONG) ?: LIVE_UPDATES_MEDIA_CHIP_SONG
    fun setLiveUpdatesMediaChip(value: String) = putString(KEY_LIVE_UPDATES_MEDIA_CHIP, value)
    fun getLiveUpdatesStarlinkSpeedMode(): String =
        getString(KEY_LIVE_UPDATES_STARLINK_SPEED_MODE, LIVE_UPDATES_STARLINK_SPEED_SUM) ?: LIVE_UPDATES_STARLINK_SPEED_SUM
    fun setLiveUpdatesStarlinkSpeedMode(value: String) = putString(KEY_LIVE_UPDATES_STARLINK_SPEED_MODE, value)

    fun getLiveUpdatesTemporarySeconds(): Int = getInt(KEY_LIVE_UPDATES_TEMPORARY_SECONDS, 5)
    fun setLiveUpdatesTemporarySeconds(seconds: Int) = putInt(KEY_LIVE_UPDATES_TEMPORARY_SECONDS, seconds)

    // 0 means any time
    fun getLiveUpdatesCalendarLeadMinutes(): Int = getInt(KEY_LIVE_UPDATES_CALENDAR_LEAD_MINUTES, 60)
    fun setLiveUpdatesCalendarLeadMinutes(minutes: Int) = putInt(KEY_LIVE_UPDATES_CALENDAR_LEAD_MINUTES, minutes)

    fun isIslandBriefShowAlarmEnabled(): Boolean = getBoolean(KEY_ISLAND_BRIEF_SHOW_ALARM, true)
    fun setIslandBriefShowAlarmEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_BRIEF_SHOW_ALARM, enabled)

    fun getIslandBriefRecentApps(): List<String> =
        getString(KEY_ISLAND_BRIEF_RECENT_APPS, null)?.split(",")?.filter { it.isNotBlank() }.orEmpty()
    fun addIslandBriefRecentApp(id: String) = putString(
        KEY_ISLAND_BRIEF_RECENT_APPS,
        (listOf(id) + getIslandBriefRecentApps().filterNot { it == id }).take(5).joinToString(","),
    )

    fun getIslandBriefSectionOrder(): List<String> =
        getString(KEY_ISLAND_BRIEF_SECTION_ORDER, null)?.split(",")?.filter { it.isNotBlank() }.orEmpty()
    fun setIslandBriefSectionOrder(order: List<String>) = putString(KEY_ISLAND_BRIEF_SECTION_ORDER, order.joinToString(","))
    fun getIslandBriefHiddenSections(): Set<String> =
        getString(KEY_ISLAND_BRIEF_HIDDEN_SECTIONS, null)?.split(",")?.filter { it.isNotBlank() }?.toSet().orEmpty()
    fun setIslandBriefHiddenSections(ids: Set<String>) = putString(KEY_ISLAND_BRIEF_HIDDEN_SECTIONS, ids.joinToString(","))

    fun getIslandBriefCarouselPrefers(): String =
        getString(KEY_ISLAND_BRIEF_CAROUSEL_PREFERS, null) ?: ISLAND_BRIEF_CAROUSEL_LAST
    fun setIslandBriefCarouselPrefers(value: String) = putString(KEY_ISLAND_BRIEF_CAROUSEL_PREFERS, value)
    fun isIslandBriefCarouselOpensHidden(): Boolean = when (getIslandBriefCarouselPrefers()) {
        ISLAND_BRIEF_CAROUSEL_HIDDEN -> true
        ISLAND_BRIEF_CAROUSEL_NOTIFICATIONS -> false
        else -> getBoolean(KEY_ISLAND_BRIEF_CAROUSEL_LAST_HIDDEN, false)
    }

    fun getIslandBriefEventCount(): Int = getInt(KEY_ISLAND_BRIEF_EVENT_COUNT, 1).coerceIn(1, 5)
    fun setIslandBriefEventCount(count: Int) = putInt(KEY_ISLAND_BRIEF_EVENT_COUNT, count)

    // Ordered addresses; the first connected one with a battery reading is shown
    fun getIslandDevicesBatteryOrder(): List<String> =
        getString(KEY_ISLAND_DEVICES_BATTERY_ORDER, "").orEmpty().split(',').filter { it.isNotBlank() }
    fun setIslandDevicesBatteryOrder(addresses: List<String>) = putString(KEY_ISLAND_DEVICES_BATTERY_ORDER, addresses.joinToString(","))

    fun isIslandShowCallsEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_CALLS, true)
    fun setIslandShowCallsEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_CALLS, enabled)

    fun getIslandCameraPosition(): String =
        getCameraPlacementString(KEY_ISLAND_CAMERA_POSITION, ISLAND_CAMERA_POSITION_CENTER, isIslandOrientationProfilesEnabled())
    fun setIslandCameraPosition(value: String) =
        setCameraPlacementString(KEY_ISLAND_CAMERA_POSITION, value, isIslandOrientationProfilesEnabled())

    fun isIslandPreviewRingEnabled(): Boolean = getBoolean(KEY_ISLAND_PREVIEW_RING, false)
    fun setIslandPreviewRingEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_PREVIEW_RING, enabled)

    fun getIslandPreviewStage(): String =
        getString(KEY_ISLAND_PREVIEW_STAGE, ISLAND_PREVIEW_STAGE_AUTO) ?: ISLAND_PREVIEW_STAGE_AUTO
    fun setIslandPreviewStage(value: String) = putString(KEY_ISLAND_PREVIEW_STAGE, value)

    fun getIslandNotifMaxHeight(): Float = getFloat(KEY_ISLAND_NOTIF_MAX_HEIGHT, 0f)
    fun setIslandNotifMaxHeight(value: Float) = putFloat(KEY_ISLAND_NOTIF_MAX_HEIGHT, value)

    fun getIslandCarouselScale(): Float = getDisplayFloat(KEY_ISLAND_CAROUSEL_SCALE, 1f)
    fun setIslandCarouselScale(value: Float) = putDisplayFloat(KEY_ISLAND_CAROUSEL_SCALE, value)

    fun getIslandExpandedScale(): Float = getDisplayFloat(KEY_ISLAND_EXPANDED_SCALE, 1f)
    fun setIslandExpandedScale(value: Float) = putDisplayFloat(KEY_ISLAND_EXPANDED_SCALE, value)

    fun isIslandHideLiveUpdatesEnabled(): Boolean = getBoolean(KEY_ISLAND_HIDE_LIVE_UPDATES, false)
    fun setIslandHideLiveUpdatesEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_HIDE_LIVE_UPDATES, enabled)
    fun isIslandHideStatusBarInsetsEnabled(): Boolean = getBoolean(KEY_ISLAND_HIDE_STATUS_BAR_INSETS, false)
    fun setIslandHideStatusBarInsetsEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_HIDE_STATUS_BAR_INSETS, enabled)
    fun isIslandDismissOnOutsideEnabled(): Boolean = getBoolean(KEY_ISLAND_DISMISS_ON_OUTSIDE, false)
    fun setIslandDismissOnOutsideEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_DISMISS_ON_OUTSIDE, enabled)
    fun isIslandBriefAppSearchEnabled(): Boolean = getBoolean(KEY_ISLAND_BRIEF_APP_SEARCH, false)
    fun setIslandBriefAppSearchEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_BRIEF_APP_SEARCH, enabled)
    fun isIslandBriefAppSearchBubblesEnabled(): Boolean = getBoolean(KEY_ISLAND_BRIEF_APP_SEARCH_BUBBLES, false)

    fun isIslandGestureHintsEnabled(): Boolean = getBoolean(KEY_ISLAND_GESTURE_HINTS, true)
    fun setIslandGestureHintsEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_GESTURE_HINTS, enabled)

    fun isIslandHideInOwnerAppEnabled(): Boolean = getBoolean(KEY_ISLAND_HIDE_IN_OWNER_APP, false)
    fun setIslandHideInOwnerAppEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_HIDE_IN_OWNER_APP, enabled)

    fun isIslandHideMediaInOwnerAppEnabled(): Boolean = getBoolean(KEY_ISLAND_HIDE_MEDIA_IN_OWNER_APP, false)

    fun setIslandHideMediaInOwnerAppEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_HIDE_MEDIA_IN_OWNER_APP, enabled)

    fun isIslandKeepOnLandscapeEnabled(): Boolean = getDisplayBoolean(KEY_ISLAND_KEEP_ON_LANDSCAPE, false)

    fun setIslandKeepOnLandscapeEnabled(enabled: Boolean) = putDisplayBoolean(KEY_ISLAND_KEEP_ON_LANDSCAPE, enabled)

    fun isIslandKeepInFullscreenEnabled(): Boolean = getBoolean(KEY_ISLAND_KEEP_IN_FULLSCREEN, false)

    fun setIslandKeepInFullscreenEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_KEEP_IN_FULLSCREEN, enabled)

    fun isIslandDisableInteractionsInFullscreenEnabled(): Boolean = getBoolean(KEY_ISLAND_DISABLE_INTERACTIONS_IN_FULLSCREEN, false)

    fun setIslandDisableInteractionsInFullscreenEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_DISABLE_INTERACTIONS_IN_FULLSCREEN, enabled)

    fun isIslandAlwaysGesturesEnabled(): Boolean = getBoolean(KEY_ISLAND_ALWAYS_GESTURES, false)

    fun setIslandAlwaysGesturesEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_ALWAYS_GESTURES, enabled)

    fun isIslandAlwaysGesturesPortraitOnlyEnabled(): Boolean = getBoolean(KEY_ISLAND_ALWAYS_GESTURES_PORTRAIT_ONLY, false)

    fun setIslandAlwaysGesturesPortraitOnlyEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_ALWAYS_GESTURES_PORTRAIT_ONLY, enabled)

    fun isIslandDismissibleEnabled(): Boolean = getBoolean(KEY_ISLAND_DISMISSIBLE, true)

    fun setIslandDismissibleEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_DISMISSIBLE, enabled)

    fun getIslandMaxItems(): Int = getDisplayInt(KEY_ISLAND_MAX_ITEMS, 2).coerceIn(1, 6)

    fun setIslandMaxItems(value: Int) = putDisplayInt(KEY_ISLAND_MAX_ITEMS, value)

    fun isIslandBondEdgeEnabled(): Boolean = getDisplayBoolean(KEY_ISLAND_BOND_EDGE, false)

    fun setIslandBondEdgeEnabled(enabled: Boolean) = putDisplayBoolean(KEY_ISLAND_BOND_EDGE, enabled)

    fun isIslandAlwaysBondEnabled(): Boolean = getDisplayBoolean(KEY_ISLAND_ALWAYS_BOND, false)

    fun setIslandAlwaysBondEnabled(enabled: Boolean) = putDisplayBoolean(KEY_ISLAND_ALWAYS_BOND, enabled)

    fun isIslandBondKeepGapEnabled(): Boolean = getDisplayBoolean(KEY_ISLAND_BOND_KEEP_GAP, false)

    fun setIslandBondKeepGapEnabled(enabled: Boolean) = putDisplayBoolean(KEY_ISLAND_BOND_KEEP_GAP, enabled)

    fun getIslandBondScale(): Float = getDisplayFloat(KEY_ISLAND_BOND_SCALE, 0.7f).coerceIn(0.1f, 3f)

    fun setIslandBondScale(value: Float) = putDisplayFloat(KEY_ISLAND_BOND_SCALE, value)

    fun isIslandBalanceCompactEnabled(): Boolean = getBoolean(KEY_ISLAND_BALANCE_COMPACT, true)

    fun setIslandBalanceCompactEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_BALANCE_COMPACT, enabled)

    fun isIslandPersistentOrderEnabled(): Boolean = getBoolean(KEY_ISLAND_PERSISTENT_ORDER, false)

    fun setIslandPersistentOrderEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_PERSISTENT_ORDER, enabled)

    fun isIslandNeuralExpressiveEnabled(): Boolean = getBoolean(KEY_ISLAND_NEURAL_EXPRESSIVE, false)

    fun setIslandNeuralExpressiveEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_NEURAL_EXPRESSIVE, enabled)

    fun isIslandNeuralExpressiveAlwaysEnabled(): Boolean = getBoolean(KEY_ISLAND_NEURAL_EXPRESSIVE_ALWAYS, false)

    fun setIslandNeuralExpressiveAlwaysEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_NEURAL_EXPRESSIVE_ALWAYS, enabled)

    fun isIslandTransparencyEnabled(): Boolean = getBoolean(KEY_ISLAND_TRANSPARENCY, true)

    fun isIslandProgressiveBlurEnabled(): Boolean = getBoolean(KEY_ISLAND_PROGRESSIVE_BLUR, !com.sameerasw.essentials.utils.DeviceUtils.isLowEndDevice(context))

    fun setIslandProgressiveBlurEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_PROGRESSIVE_BLUR, enabled)

    fun isIslandMotionBlurEnabled(): Boolean = getBoolean(KEY_ISLAND_MOTION_BLUR, false)
    fun setIslandMotionBlurEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_MOTION_BLUR, enabled)

    fun setIslandTransparencyEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_TRANSPARENCY, enabled)

    fun isIslandBackdropBlurEnabled(): Boolean = getBoolean(KEY_ISLAND_BACKDROP_BLUR, false)

    fun setIslandBackdropBlurEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_BACKDROP_BLUR, enabled)

    fun getIslandBackdropBlurRadius(): Float = getFloat(KEY_ISLAND_BACKDROP_BLUR_RADIUS, 40f)

    fun setIslandBackdropBlurRadius(value: Float) = putFloat(KEY_ISLAND_BACKDROP_BLUR_RADIUS, value)

    fun getIslandTransparencyIntensity(): Float = getFloat(KEY_ISLAND_TRANSPARENCY_INTENSITY, 1f)

    fun setIslandTransparencyIntensity(value: Float) = putFloat(KEY_ISLAND_TRANSPARENCY_INTENSITY, value)

    fun isIslandStatusBarAwareWidthEnabled(): Boolean = getDisplayBoolean(KEY_ISLAND_STATUSBAR_AWARE_WIDTH, false)

    fun setIslandStatusBarAwareWidthEnabled(enabled: Boolean) = putDisplayBoolean(KEY_ISLAND_STATUSBAR_AWARE_WIDTH, enabled)

    fun isIslandStatusBarIgnoreNotificationsEnabled(): Boolean = getBoolean(KEY_ISLAND_STATUSBAR_IGNORE_NOTIFICATIONS, true)

    fun setIslandStatusBarIgnoreNotificationsEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_STATUSBAR_IGNORE_NOTIFICATIONS, enabled)

    fun isDebugUiMarginOverlayEnabled(): Boolean = getBoolean(KEY_DEBUG_UI_MARGIN_OVERLAY, false)

    fun setDebugUiMarginOverlayEnabled(enabled: Boolean) = putBoolean(KEY_DEBUG_UI_MARGIN_OVERLAY, enabled)

    fun isIslandSecondaryBubbleEnabled(): Boolean = getBoolean(KEY_ISLAND_SECONDARY_BUBBLE, true)

    fun setIslandSecondaryBubbleEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SECONDARY_BUBBLE, enabled)

    fun getIslandLandscapeTopSpacing(): Float = getDisplayFloat(KEY_ISLAND_LANDSCAPE_TOP_SPACING, 0f)

    fun setIslandLandscapeTopSpacing(value: Float) = putDisplayFloat(KEY_ISLAND_LANDSCAPE_TOP_SPACING, value)

    fun isIslandHideOnShadeEnabled(): Boolean = getBoolean(KEY_ISLAND_HIDE_ON_SHADE, false)

    fun setIslandHideOnShadeEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_HIDE_ON_SHADE, enabled)

    fun getIslandAnimationSpeed(): Float = getFloat(KEY_ISLAND_ANIMATION_SPEED, 1f)
    fun setIslandAnimationSpeed(value: Float) = putFloat(KEY_ISLAND_ANIMATION_SPEED, value)

    fun getIslandFontScale(): Float = getDisplayFloat(KEY_ISLAND_FONT_SCALE, 1f)
    fun setIslandFontScale(value: Float) = putDisplayFloat(KEY_ISLAND_FONT_SCALE, value)

    fun isIslandLineStageEnabled(): Boolean = true

    fun isIslandInlinePeekEnabled(): Boolean = getBoolean(KEY_ISLAND_INLINE_PEEK, true)
    fun setIslandInlinePeekEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_INLINE_PEEK, enabled)
    fun getIslandPeekDurationMs(): Long = getLong(KEY_ISLAND_PEEK_DURATION_MS, 3500L)
    fun setIslandPeekDurationMs(value: Long) = putLong(KEY_ISLAND_PEEK_DURATION_MS, value)

    fun getIslandProvidersShowOnUpdate(): Set<String> =
        getString(KEY_ISLAND_PROVIDERS_ON_UPDATE)
            ?.let { runCatching { gson.fromJson<List<String>>(it, object : TypeToken<List<String>>() {}.type) }.getOrNull() }
            .orEmpty()
            .toSet()

    fun setIslandProviderShowOnUpdate(packageName: String, on: Boolean) {
        val current = getIslandProvidersShowOnUpdate()
        val next = if (on) current + packageName else current - packageName
        putString(KEY_ISLAND_PROVIDERS_ON_UPDATE, next.takeIf { it.isNotEmpty() }?.let(gson::toJson))
    }

    fun isIslandMediaPeekSongChangeEnabled(): Boolean = getBoolean(KEY_ISLAND_MEDIA_PEEK_SONG_CHANGE, true)
    fun setIslandMediaPeekSongChangeEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_MEDIA_PEEK_SONG_CHANGE, enabled)

    fun isIslandMediaKeepWhenPausedEnabled(): Boolean = getBoolean(KEY_ISLAND_MEDIA_KEEP_WHEN_PAUSED, true)
    fun setIslandMediaKeepWhenPausedEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_MEDIA_KEEP_WHEN_PAUSED, enabled)

    fun isIslandMediaShowPreviousEnabled(): Boolean = getBoolean(KEY_ISLAND_MEDIA_SHOW_PREVIOUS, false)
    fun setIslandMediaShowPreviousEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_MEDIA_SHOW_PREVIOUS, enabled)

    fun isIslandMediaUseArtColorEnabled(): Boolean = getBoolean(KEY_ISLAND_MEDIA_USE_ART_COLOR, true)

    fun setIslandMediaUseArtColorEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_MEDIA_USE_ART_COLOR, enabled)

    fun isIslandAttachmentsEnabled(): Boolean = getBoolean(KEY_ISLAND_ATTACHMENTS, true)

    fun setIslandAttachmentsEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_ATTACHMENTS, enabled)

    fun isIslandMediaBubbleEnabled(): Boolean = getBoolean(KEY_ISLAND_MEDIA_BUBBLE, false)

    fun setIslandMediaBubbleEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_MEDIA_BUBBLE, enabled)

    fun isIslandMediaBubbleFillArtEnabled(): Boolean = getBoolean(KEY_ISLAND_MEDIA_BUBBLE_FILL_ART, false)

    fun setIslandMediaBubbleFillArtEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_MEDIA_BUBBLE_FILL_ART, enabled)

    fun isIslandMediaKeepExpandedEnabled(): Boolean = getBoolean(KEY_ISLAND_MEDIA_KEEP_EXPANDED, false)

    fun setIslandMediaKeepExpandedEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_MEDIA_KEEP_EXPANDED, enabled)

    fun getIslandMediaPlayerStyle(): String = getString(KEY_ISLAND_MEDIA_PLAYER_STYLE, null) ?: "default"

    fun setIslandMediaPlayerStyle(style: String) = putString(KEY_ISLAND_MEDIA_PLAYER_STYLE, style)

    fun isIslandMediaShowLikeEnabled(): Boolean = getBoolean(KEY_ISLAND_MEDIA_SHOW_LIKE, true)
    fun setIslandMediaShowLikeEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_MEDIA_SHOW_LIKE, enabled)

    fun isIslandShowNotificationsEnabled(): Boolean = getBoolean(KEY_ISLAND_SHOW_NOTIFICATIONS, true)
    fun setIslandShowNotificationsEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SHOW_NOTIFICATIONS, enabled)

    fun isIslandNotifHubIncludeSilent(): Boolean = getBoolean(KEY_ISLAND_NOTIF_HUB_SILENT, false)
    fun setIslandNotifHubIncludeSilent(enabled: Boolean) = putBoolean(KEY_ISLAND_NOTIF_HUB_SILENT, enabled)

    fun isIslandNotifHubPreferChatPictures(): Boolean = getBoolean(KEY_ISLAND_NOTIF_HUB_CHAT_PICTURES, true)
    fun setIslandNotifHubPreferChatPictures(enabled: Boolean) = putBoolean(KEY_ISLAND_NOTIF_HUB_CHAT_PICTURES, enabled)

    fun isIslandNotifHubGroupByApps(): Boolean = getBoolean(KEY_ISLAND_NOTIF_HUB_GROUP, false)
    fun setIslandNotifHubGroupByApps(enabled: Boolean) = putBoolean(KEY_ISLAND_NOTIF_HUB_GROUP, enabled)

    fun isIslandNotifForceDismissOnOpen(): Boolean = getBoolean(KEY_ISLAND_NOTIF_FORCE_DISMISS_ON_OPEN, false)
    fun setIslandNotifForceDismissOnOpen(enabled: Boolean) = putBoolean(KEY_ISLAND_NOTIF_FORCE_DISMISS_ON_OPEN, enabled)

    fun getIslandNotifHubOrder(): String =
        getString(KEY_ISLAND_NOTIF_HUB_ORDER, null)
            ?.takeIf { it == ISLAND_NOTIF_HUB_ORDER_PRIORITY || it == ISLAND_NOTIF_HUB_ORDER_RECENT }
            ?: ISLAND_NOTIF_HUB_ORDER_DYNAMIC

    fun setIslandNotifHubOrder(value: String) = putString(KEY_ISLAND_NOTIF_HUB_ORDER, value)

    fun getIslandNotifHubOverflow(): com.sameerasw.essentials.island.model.QueueOverflow =
        com.sameerasw.essentials.island.model.QueueOverflow.entries.firstOrNull { it.name == getString(KEY_ISLAND_NOTIF_HUB_OVERFLOW, null) }
            ?: com.sameerasw.essentials.island.model.QueueOverflow.Number
    fun setIslandNotifHubOverflow(value: com.sameerasw.essentials.island.model.QueueOverflow) = putString(KEY_ISLAND_NOTIF_HUB_OVERFLOW, value.name)

    // 0 = fit to the available width
    fun getIslandNotifHubIcons(): Int = getInt(KEY_ISLAND_NOTIF_HUB_ICONS, 0).coerceIn(0, 8)
    fun setIslandNotifHubIcons(value: Int) = putInt(KEY_ISLAND_NOTIF_HUB_ICONS, value.coerceIn(0, 8))

    fun isIslandNotifSummariesEnabled(): Boolean = getBoolean(KEY_ISLAND_NOTIF_SUMMARIES, false)
    fun setIslandNotifSummariesEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_NOTIF_SUMMARIES, enabled)

    fun isIslandNotifTapToExpandEnabled(): Boolean = getBoolean(KEY_ISLAND_NOTIF_TAP_TO_EXPAND, false)
    fun setIslandNotifTapToExpandEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_NOTIF_TAP_TO_EXPAND, enabled)

    fun isIslandNotifDismissalUndoEnabled(): Boolean = getBoolean(KEY_ISLAND_NOTIF_DISMISSAL_UNDO, true)
    fun setIslandNotifDismissalUndoEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_NOTIF_DISMISSAL_UNDO, enabled)

    fun getIslandNotifDismissElasticity(): Float = getFloat(KEY_ISLAND_NOTIF_DISMISS_ELASTICITY, 1f).coerceIn(0f, 2f)
    fun setIslandNotifDismissElasticity(value: Float) = putFloat(KEY_ISLAND_NOTIF_DISMISS_ELASTICITY, value.coerceIn(0f, 2f))

    fun isIslandNotifHubEnabled(): Boolean = getBoolean(KEY_ISLAND_NOTIF_HUB, false)
    fun setIslandNotifHubEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_NOTIF_HUB, enabled)

    fun isIslandNotifQueueEnabled(): Boolean = isIslandNotifHubEnabled() || getBoolean(KEY_ISLAND_NOTIF_QUEUE, true)
    fun setIslandNotifQueueEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_NOTIF_QUEUE, enabled)


    fun getIslandSecondaryBubbleSide(): String =
        if (getString(KEY_ISLAND_SECONDARY_BUBBLE_SIDE, null) == ISLAND_CAMERA_POSITION_RIGHT) ISLAND_CAMERA_POSITION_RIGHT
        else ISLAND_CAMERA_POSITION_LEFT
    fun setIslandSecondaryBubbleSide(side: String) = putString(KEY_ISLAND_SECONDARY_BUBBLE_SIDE, side)

    fun getIslandLiveOrder(): String =
        if (getString(KEY_ISLAND_LIVE_ORDER, null) == ISLAND_LIVE_ORDER_PRIORITY) ISLAND_LIVE_ORDER_PRIORITY else ISLAND_LIVE_ORDER_RECENT
    fun setIslandLiveOrder(order: String) = putString(KEY_ISLAND_LIVE_ORDER, order)

    fun isIslandSecondaryBubbleSplitEnabled(): Boolean = getBoolean(KEY_ISLAND_SECONDARY_BUBBLE_SPLIT, false)
    fun setIslandSecondaryBubbleSplitEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_SECONDARY_BUBBLE_SPLIT, enabled)


    fun isFaceUnlockBrightnessEnabled(): Boolean = getBoolean(KEY_FACE_UNLOCK_BRIGHTNESS_ENABLED, false)
    fun setFaceUnlockBrightnessEnabled(enabled: Boolean) = putBoolean(KEY_FACE_UNLOCK_BRIGHTNESS_ENABLED, enabled)

    fun isScreenshotShareCleanupEnabled(): Boolean = getBoolean(KEY_SCREENSHOT_SHARE_CLEANUP_ENABLED, false)
    fun setScreenshotShareCleanupEnabled(enabled: Boolean) = putBoolean(KEY_SCREENSHOT_SHARE_CLEANUP_ENABLED, enabled)
    fun getScreenshotShareCleanupDelayMinutes(): Int = getInt(KEY_SCREENSHOT_SHARE_CLEANUP_DELAY, 0)
    fun setScreenshotShareCleanupDelayMinutes(minutes: Int) = putInt(KEY_SCREENSHOT_SHARE_CLEANUP_DELAY, minutes)
    fun isScreenshotAutoCleanEnabled(): Boolean = getBoolean(KEY_SCREENSHOT_AUTO_CLEAN_ENABLED, false)
    fun setScreenshotAutoCleanEnabled(enabled: Boolean) = putBoolean(KEY_SCREENSHOT_AUTO_CLEAN_ENABLED, enabled)
    fun getScreenshotAutoCleanDays(): Int = getInt(KEY_SCREENSHOT_AUTO_CLEAN_DAYS, 7)
    fun setScreenshotAutoCleanDays(days: Int) = putInt(KEY_SCREENSHOT_AUTO_CLEAN_DAYS, days)
    fun getScreenshotAutoCleanLastId(): Long = getLong(KEY_SCREENSHOT_AUTO_CLEAN_LAST_ID, 0L)
    fun setScreenshotAutoCleanLastId(id: Long) = putLong(KEY_SCREENSHOT_AUTO_CLEAN_LAST_ID, id)
    fun getScreenshotsCleanedCount(): Int = getInt(KEY_SCREENSHOTS_CLEANED_COUNT, 0)
    fun getScreenshotsCleanedBytes(): Long = getLong(KEY_SCREENSHOTS_CLEANED_BYTES, 0L)

    fun recordScreenshotCleaned(bytes: Long) =
        synchronized(SettingsRepository::class.java) {
            putInt(KEY_SCREENSHOTS_CLEANED_COUNT, getScreenshotsCleanedCount() + 1)
            putLong(KEY_SCREENSHOTS_CLEANED_BYTES, getScreenshotsCleanedBytes() + bytes)
        }

    fun recordScreenshotRestored(bytes: Long) =
        synchronized(SettingsRepository::class.java) {
            putInt(KEY_SCREENSHOTS_CLEANED_COUNT, (getScreenshotsCleanedCount() - 1).coerceAtLeast(0))
            putLong(KEY_SCREENSHOTS_CLEANED_BYTES, (getScreenshotsCleanedBytes() - bytes).coerceAtLeast(0L))
        }

    fun getFaceUnlockMaxBrightness(): Int = getInt(KEY_FACE_UNLOCK_MAX_BRIGHTNESS, 100)
    fun setFaceUnlockMaxBrightness(value: Int) = putInt(KEY_FACE_UNLOCK_MAX_BRIGHTNESS, value)
    fun getFaceUnlockPillPosition(): Int = getInt(KEY_FACE_UNLOCK_PILL_POSITION, -1)
    fun setFaceUnlockPillPosition(value: Int) = putInt(KEY_FACE_UNLOCK_PILL_POSITION, value)

    fun getFaceUnlockAmbientThreshold(): Float = getFloat(KEY_FACE_UNLOCK_AMBIENT_THRESHOLD, 10f)
    fun setFaceUnlockAmbientThreshold(value: Float) = putFloat(KEY_FACE_UNLOCK_AMBIENT_THRESHOLD, value)

    fun isFaceUnlockAutoIlluminateEnabled(): Boolean = getBoolean(KEY_FACE_UNLOCK_AUTO_ILLUMINATE, false)
    fun setFaceUnlockAutoIlluminateEnabled(enabled: Boolean) = putBoolean(KEY_FACE_UNLOCK_AUTO_ILLUMINATE, enabled)
    fun isFaceUnlockTriggerUnlockEnabled(): Boolean = getBoolean(KEY_FACE_UNLOCK_TRIGGER_UNLOCK, true)
    fun setFaceUnlockTriggerUnlockEnabled(enabled: Boolean) = putBoolean(KEY_FACE_UNLOCK_TRIGGER_UNLOCK, enabled)

    fun isFaceUnlockLightTintEnabled(): Boolean = getBoolean(KEY_FACE_UNLOCK_LIGHT_TINT, false)
    fun setFaceUnlockLightTintEnabled(enabled: Boolean) = putBoolean(KEY_FACE_UNLOCK_LIGHT_TINT, enabled)

    fun isIslandNotifSkipSilentEnabled(): Boolean = getBoolean(KEY_ISLAND_NOTIF_SKIP_SILENT, true)
    fun setIslandNotifSkipSilentEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_NOTIF_SKIP_SILENT, enabled)
    fun isIslandNotifShowTimeEnabled(): Boolean = getBoolean(KEY_ISLAND_NOTIF_SHOW_TIME, true)
    fun setIslandNotifShowTimeEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_NOTIF_SHOW_TIME, enabled)

    fun isIslandNotifFollowDndEnabled(): Boolean = getBoolean(KEY_ISLAND_NOTIF_FOLLOW_DND, true)
    fun setIslandNotifFollowDndEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_NOTIF_FOLLOW_DND, enabled)

    fun isIslandNotifFilterAppsEnabled(): Boolean = getBoolean(KEY_ISLAND_NOTIF_FILTER_APPS, false)
    fun setIslandNotifFilterAppsEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_NOTIF_FILTER_APPS, enabled)

    fun loadIslandNotifExpandApps() = loadAppSelection(KEY_ISLAND_NOTIF_EXPAND_APPS_LIST)
    fun saveIslandNotifExpandApps(apps: List<AppSelection>) = saveAppSelection(KEY_ISLAND_NOTIF_EXPAND_APPS_LIST, apps)
    fun updateIslandNotifExpandAppSelection(packageName: String, enabled: Boolean) =
        updateAppSelection(KEY_ISLAND_NOTIF_EXPAND_APPS_LIST, packageName, enabled)

    fun loadIslandNotifSkipChatPictureApps() = loadAppSelection(KEY_ISLAND_NOTIF_SKIP_CHAT_PICTURE_APPS_LIST)
    fun saveIslandNotifSkipChatPictureApps(apps: List<AppSelection>) = saveAppSelection(KEY_ISLAND_NOTIF_SKIP_CHAT_PICTURE_APPS_LIST, apps)
    fun updateIslandNotifSkipChatPictureAppSelection(packageName: String, enabled: Boolean) =
        updateAppSelection(KEY_ISLAND_NOTIF_SKIP_CHAT_PICTURE_APPS_LIST, packageName, enabled)

    fun loadIslandNotifFilterApps() = loadAppSelection(KEY_ISLAND_NOTIF_FILTER_APPS_LIST)
    fun saveIslandNotifFilterApps(apps: List<AppSelection>) = saveAppSelection(KEY_ISLAND_NOTIF_FILTER_APPS_LIST, apps)
    fun updateIslandNotifFilterAppSelection(packageName: String, enabled: Boolean) =
        updateAppSelection(KEY_ISLAND_NOTIF_FILTER_APPS_LIST, packageName, enabled)

    fun getIslandNotifFilterMode(): String =
        if (getString(KEY_ISLAND_NOTIF_FILTER_MODE) == ISLAND_NOTIF_FILTER_MODE_SKIP) ISLAND_NOTIF_FILTER_MODE_SKIP else ISLAND_NOTIF_FILTER_MODE_INCLUDE
    fun setIslandNotifFilterMode(mode: String) = putString(KEY_ISLAND_NOTIF_FILTER_MODE, mode)

    fun getIslandNotifFilterCategories(): Map<String, Map<String, Boolean>> =
        getString(KEY_ISLAND_NOTIF_FILTER_CATEGORIES)
            ?.let { runCatching { gson.fromJson<Map<String, Map<String, Boolean>>>(it, object : TypeToken<Map<String, Map<String, Boolean>>>() {}.type) }.getOrNull() }
            .orEmpty()
    fun setIslandNotifFilterCategories(categories: Map<String, Map<String, Boolean>>) =
        putString(KEY_ISLAND_NOTIF_FILTER_CATEGORIES, categories.takeIf { it.isNotEmpty() }?.let(gson::toJson))

    // Null when notifications aren't filtered
    fun getIslandNotifFilter(): NotificationFilter? {
        if (!isIslandNotifFilterAppsEnabled()) return null
        return NotificationFilter(
            skipSelected = getIslandNotifFilterMode() == ISLAND_NOTIF_FILTER_MODE_SKIP,
            apps = loadIslandNotifFilterApps().filter { it.isEnabled }.mapTo(HashSet()) { it.packageName },
            categories = getIslandNotifFilterCategories(),
        )
    }

    fun isIslandTapToOpenExpandedEnabled(): Boolean =
        getBoolean(KEY_ISLAND_TAP_TO_OPEN_EXPANDED, getBoolean(KEY_ISLAND_NOTIF_TAP_TO_OPEN, false))

    fun getIslandNotifPreviewLines(): Int = getInt(KEY_ISLAND_NOTIF_PREVIEW_LINES, 2).coerceIn(1, 5)
    fun setIslandNotifPreviewLines(lines: Int) = putInt(KEY_ISLAND_NOTIF_PREVIEW_LINES, lines.coerceIn(1, 5))
    fun setIslandTapToOpenExpandedEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_TAP_TO_OPEN_EXPANDED, enabled)

    fun isIslandOtpEnabled(): Boolean = getBoolean(KEY_ISLAND_OTP_ENABLED, false)
    fun setIslandOtpEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_OTP_ENABLED, enabled)
    fun isIslandOtpTapToCopyEnabled(): Boolean = getBoolean(KEY_ISLAND_OTP_TAP_TO_COPY, true)
    fun isIslandOtpDismissAfterCopyEnabled(): Boolean = getBoolean(KEY_ISLAND_OTP_DISMISS_AFTER_COPY, false)
    fun isIslandOtpBypassFilterEnabled(): Boolean = getBoolean(KEY_ISLAND_OTP_BYPASS_FILTER, true)
    fun getIslandOtpTimeoutMs(): Long = getLong(KEY_ISLAND_OTP_TIMEOUT_MS, 60_000L)
    fun setIslandOtpTimeoutMs(ms: Long) = putLong(KEY_ISLAND_OTP_TIMEOUT_MS, ms)


    fun getIslandNotifPeekStyle(): String =
        when (getString(KEY_ISLAND_NOTIF_PEEK_STYLE, null)) {
            ISLAND_NOTIF_PEEK_STYLE_COMPACT -> ISLAND_NOTIF_PEEK_STYLE_COMPACT
            ISLAND_NOTIF_PEEK_STYLE_EXPANDED -> ISLAND_NOTIF_PEEK_STYLE_EXPANDED
            null -> if (getBoolean(KEY_ISLAND_NOTIF_CONDENSED_INFO, false)) ISLAND_NOTIF_PEEK_STYLE_COMPACT else ISLAND_NOTIF_PEEK_STYLE_FULL
            else -> ISLAND_NOTIF_PEEK_STYLE_FULL
        }
    fun setIslandNotifPeekStyle(style: String) = putString(KEY_ISLAND_NOTIF_PEEK_STYLE, style)


    fun isIslandNotifKeepProgressEnabled(): Boolean = getBoolean(KEY_ISLAND_NOTIF_KEEP_PROGRESS, true)
    fun setIslandNotifKeepProgressEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_NOTIF_KEEP_PROGRESS, enabled)

    fun isIslandLiveUpdatesExpandedEnabled(): Boolean = getBoolean(KEY_ISLAND_LIVE_UPDATES_EXPANDED, false)
    fun setIslandLiveUpdatesExpandedEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_LIVE_UPDATES_EXPANDED, enabled)

    fun isIslandLiveUpdatesFilterAppsEnabled(): Boolean = getBoolean(KEY_ISLAND_LIVE_UPDATES_FILTER_APPS, false)
    fun setIslandLiveUpdatesFilterAppsEnabled(enabled: Boolean) = putBoolean(KEY_ISLAND_LIVE_UPDATES_FILTER_APPS, enabled)
    fun loadIslandLiveUpdatesSelectedApps() = loadAppSelection(KEY_ISLAND_LIVE_UPDATES_SELECTED_APPS)
    fun saveIslandLiveUpdatesSelectedApps(apps: List<AppSelection>) = saveAppSelection(KEY_ISLAND_LIVE_UPDATES_SELECTED_APPS, apps)
    fun updateIslandLiveUpdatesAppSelection(packageName: String, enabled: Boolean) =
        updateAppSelection(KEY_ISLAND_LIVE_UPDATES_SELECTED_APPS, packageName, enabled)

    // Null when every app is allowed
    fun getIslandLiveUpdatesAllowedApps(): Set<String>? =
        if (isIslandLiveUpdatesFilterAppsEnabled()) {
            loadIslandLiveUpdatesSelectedApps().filter { it.isEnabled }.mapTo(HashSet()) { it.packageName }
        } else {
            null
        }

    fun applyHeadsUpSuppression(suppress: Boolean = isIslandEnabled() && isIslandSuppressSystemHeadsUpEnabled()) {
        val targetValue = if ((suppress && !ExternalIsland.active) || ExternalIsland.headsUpSuppressed) 0 else 1
        try {
            android.provider.Settings.Global.putInt(
                context.contentResolver,
                "heads_up_notifications_enabled",
                targetValue,
            )
        } catch (_: SecurityException) {
            com.sameerasw.essentials.utils.ShellUtils.runCommand(
                context,
                "settings put global heads_up_notifications_enabled $targetValue",
                featureName = context.getString(com.sameerasw.essentials.R.string.island_suppress_system_heads_up_title),
            )
        } catch (_: Exception) {}
    }

    // Status Glance
    fun isStatusGlanceEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_ENABLED, false)
    fun setStatusGlanceEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_ENABLED, enabled)

    fun isStatusGlanceAutoDetectEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_USE_AUTO_DETECT, true)
    fun setStatusGlanceAutoDetectEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_USE_AUTO_DETECT, enabled)

    fun getStatusGlanceOffsetX(): Float = getCameraPlacementFloat(KEY_STATUS_GLANCE_OFFSET_X, 60f, isStatusGlanceOrientationProfilesEnabled())
    fun setStatusGlanceOffsetX(value: Float) = setCameraPlacementFloat(KEY_STATUS_GLANCE_OFFSET_X, value, isStatusGlanceOrientationProfilesEnabled())

    fun getStatusGlanceOffsetY(): Float = getCameraPlacementFloat(KEY_STATUS_GLANCE_OFFSET_Y, 2f, isStatusGlanceOrientationProfilesEnabled())
    fun setStatusGlanceOffsetY(value: Float) = setCameraPlacementFloat(KEY_STATUS_GLANCE_OFFSET_Y, value, isStatusGlanceOrientationProfilesEnabled())

    fun getStatusGlanceMaxWidth(): Float = getFloat(KEY_STATUS_GLANCE_MAX_WIDTH, 180f)
    fun setStatusGlanceMaxWidth(value: Float) = putFloat(KEY_STATUS_GLANCE_MAX_WIDTH, value)

    fun getStatusGlanceFontSize(): Float = getFloat(KEY_STATUS_GLANCE_FONT_SIZE, 13f)
    fun setStatusGlanceFontSize(value: Float) = putFloat(KEY_STATUS_GLANCE_FONT_SIZE, value)

    fun isStatusGlanceShowFlashlightEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_SHOW_FLASHLIGHT, true)
    fun setStatusGlanceShowFlashlightEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_SHOW_FLASHLIGHT, enabled)

    fun isStatusGlanceShowCalendarEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_SHOW_CALENDAR, true)
    fun setStatusGlanceShowCalendarEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_SHOW_CALENDAR, enabled)

    fun getStatusGlanceCalendarTimeframe(): String = getString(KEY_STATUS_GLANCE_CALENDAR_TIMEFRAME, "today") ?: "today"
    fun setStatusGlanceCalendarTimeframe(timeframe: String) = putString(KEY_STATUS_GLANCE_CALENDAR_TIMEFRAME, timeframe)

    fun getIslandCalendarPriorityMinutes(): Int = prefs.getInt(KEY_ISLAND_CALENDAR_PRIORITY_MINUTES, 10)
    fun setIslandCalendarPriorityMinutes(minutes: Int) = prefs.edit().putInt(KEY_ISLAND_CALENDAR_PRIORITY_MINUTES, minutes).apply()

    fun isStatusGlanceCalendarShowAllDayEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_CALENDAR_SHOW_ALL_DAY, false)
    fun setStatusGlanceCalendarShowAllDayEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_CALENDAR_SHOW_ALL_DAY, enabled)

    fun getStatusGlanceCalendarSelectedCalendars(): Set<String> {
        val json = prefs.getString(KEY_STATUS_GLANCE_CALENDAR_SELECTED_CALENDARS, null)
        return if (json != null) {
            try {
                gson.fromJson(json, Array<String>::class.java).toSet()
            } catch (e: Exception) {
                emptySet()
            }
        } else {
            emptySet()
        }
    }

    fun saveStatusGlanceCalendarSelectedCalendars(calendarIds: Set<String>) {
        val json = gson.toJson(calendarIds)
        putString(KEY_STATUS_GLANCE_CALENDAR_SELECTED_CALENDARS, json)
    }

    fun isStatusGlanceShowMediaEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_SHOW_MEDIA, true)
    fun setStatusGlanceShowMediaEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_SHOW_MEDIA, enabled)

    fun isStatusGlanceShowTimeEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_SHOW_TIME, true)
    fun setStatusGlanceShowTimeEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_SHOW_TIME, enabled)

    fun isStatusGlanceShowSecondsEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_SHOW_SECONDS, false)
    fun setStatusGlanceShowSecondsEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_SHOW_SECONDS, enabled)

    fun isStatusGlanceBackgroundPillEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_BACKGROUND_PILL, false)
    fun setStatusGlanceBackgroundPillEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_BACKGROUND_PILL, enabled)

    fun isStatusGlanceAlbumArtColorsEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_ALBUM_ART_COLORS, true)
    fun setStatusGlanceAlbumArtColorsEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_ALBUM_ART_COLORS, enabled)

    fun isStatusGlanceHideWhenFullscreenEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_HIDE_WHEN_FULLSCREEN, true)
    fun setStatusGlanceHideWhenFullscreenEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_HIDE_WHEN_FULLSCREEN, enabled)

    fun isStatusGlanceHideInQuickSettingsEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_HIDE_IN_QUICK_SETTINGS, true)
    fun setStatusGlanceHideInQuickSettingsEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_HIDE_IN_QUICK_SETTINGS, enabled)

    fun isStatusGlanceHideWhenLockedEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_HIDE_WHEN_LOCKED, true)
    fun setStatusGlanceHideWhenLockedEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_HIDE_WHEN_LOCKED, enabled)

    fun isStatusGlanceBoldTextEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_BOLD_TEXT, false)
    fun setStatusGlanceBoldTextEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_BOLD_TEXT, enabled)

    fun isStatusGlanceShowBatteryEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_SHOW_BATTERY, false)
    fun setStatusGlanceShowBatteryEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_SHOW_BATTERY, enabled)

    fun getStatusGlanceBatteryDisplayMode(): String = getString(KEY_STATUS_GLANCE_BATTERY_DISPLAY_MODE, "icon") ?: "icon"
    fun setStatusGlanceBatteryDisplayMode(mode: String) = putString(KEY_STATUS_GLANCE_BATTERY_DISPLAY_MODE, mode)

    fun isStatusGlanceBatteryShowLowEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_BATTERY_SHOW_LOW, true)
    fun setStatusGlanceBatteryShowLowEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_BATTERY_SHOW_LOW, enabled)

    fun isStatusGlanceBatteryShowChargingEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_BATTERY_SHOW_CHARGING, true)
    fun setStatusGlanceBatteryShowChargingEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_BATTERY_SHOW_CHARGING, enabled)

    fun isStatusGlanceBatteryShowFullEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_BATTERY_SHOW_FULL, true)
    fun setStatusGlanceBatteryShowFullEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_BATTERY_SHOW_FULL, enabled)

    fun isStatusGlanceBatteryShowOtherwiseEnabled(): Boolean = getBoolean(KEY_STATUS_GLANCE_BATTERY_SHOW_OTHERWISE, true)
    fun setStatusGlanceBatteryShowOtherwiseEnabled(enabled: Boolean) = putBoolean(KEY_STATUS_GLANCE_BATTERY_SHOW_OTHERWISE, enabled)

    fun getStatusGlanceBatteryIconSize(): Float = getFloat(KEY_STATUS_GLANCE_BATTERY_ICON_SIZE, 16f)
    fun setStatusGlanceBatteryIconSize(size: Float) = putFloat(KEY_STATUS_GLANCE_BATTERY_ICON_SIZE, size)

    fun getStatusGlanceTapAction(): Action? = getRemapAction(KEY_STATUS_GLANCE_TAP_ACTION)
    fun setStatusGlanceTapAction(action: Action?) = setRemapAction(KEY_STATUS_GLANCE_TAP_ACTION, action)

    fun getStatusGlanceDoubleTapAction(): Action? = getRemapAction(KEY_STATUS_GLANCE_DOUBLE_TAP_ACTION)
    fun setStatusGlanceDoubleTapAction(action: Action?) = setRemapAction(KEY_STATUS_GLANCE_DOUBLE_TAP_ACTION, action)

    fun getStatusGlanceLongPressAction(): Action? = getRemapAction(KEY_STATUS_GLANCE_LONG_PRESS_ACTION)
    fun setStatusGlanceLongPressAction(action: Action?) = setRemapAction(KEY_STATUS_GLANCE_LONG_PRESS_ACTION, action)

    // Home screen shortcuts only carry an id; the action itself never leaves the app
    fun getPinnedAction(id: String): Action? = getRemapAction(KEY_PINNED_ACTION_PREFIX + id)

    fun savePinnedAction(
        id: String,
        action: Action,
    ) = setRemapAction(KEY_PINNED_ACTION_PREFIX + id, action)
    fun isLockscreenShortcutsEnabled(): Boolean = getBoolean(KEY_LOCKSCREEN_SHORTCUTS_ENABLED, false)

    fun setLockscreenShortcutsEnabled(enabled: Boolean) = putBoolean(KEY_LOCKSCREEN_SHORTCUTS_ENABLED, enabled)

    fun getLockscreenSystemShortcutsState(): SystemShortcutsState =
        SystemShortcutsState.entries.firstOrNull {
            it.name == getString(KEY_LOCKSCREEN_SYSTEM_SHORTCUTS_STATE)
        } ?: SystemShortcutsState.UNKNOWN

    fun setLockscreenSystemShortcutsState(state: SystemShortcutsState) =
        putString(KEY_LOCKSCREEN_SYSTEM_SHORTCUTS_STATE, state.name)

    fun isVolumeStepsEnabled(): Boolean = getBoolean(KEY_VOLUME_STEPS_ENABLED, false)

    fun setVolumeStepsEnabled(enabled: Boolean) = putBoolean(KEY_VOLUME_STEPS_ENABLED, enabled)

    fun getVolumeStepsPerPress(): Int = getInt(KEY_VOLUME_STEPS_PER_PRESS, 2)

    fun setVolumeStepsPerPress(steps: Int) = putInt(KEY_VOLUME_STEPS_PER_PRESS, steps)

    fun isAppVolumeEnabled(): Boolean = getBoolean(KEY_APP_VOLUME_ENABLED, false)

    fun setAppVolumeEnabled(enabled: Boolean) = putBoolean(KEY_APP_VOLUME_ENABLED, enabled)

    fun isAppVolumeOverlayEnabled(): Boolean = getBoolean(KEY_APP_VOLUME_OVERLAY_ENABLED, false)

    fun setAppVolumeOverlayEnabled(enabled: Boolean) = putBoolean(KEY_APP_VOLUME_OVERLAY_ENABLED, enabled)

    fun getAppVolumeLevels(): Map<String, Float> =
        getString(KEY_APP_VOLUME_LEVELS)?.let {
            try {
                gson.fromJson<Map<String, Float>>(it, object : TypeToken<Map<String, Float>>() {}.type)
            } catch (_: Exception) {
                null
            }
        } ?: emptyMap()

    fun setAppVolumeLevels(levels: Map<String, Float>) = putString(KEY_APP_VOLUME_LEVELS, gson.toJson(levels))

    fun getAppVolumeFocusIgnored(): Set<String> =
        getString(KEY_APP_VOLUME_FOCUS_IGNORED)?.let {
            try {
                gson.fromJson<Set<String>>(it, object : TypeToken<Set<String>>() {}.type)
            } catch (_: Exception) {
                null
            }
        } ?: emptySet()

    fun setAppVolumeFocusIgnored(packages: Set<String>) = putString(KEY_APP_VOLUME_FOCUS_IGNORED, gson.toJson(packages))

    fun isTextSnippetsEnabled(): Boolean = getBoolean(KEY_TEXT_SNIPPETS_ENABLED, false)
    fun setTextSnippetsEnabled(enabled: Boolean) {
        putBoolean(KEY_TEXT_SNIPPETS_ENABLED, enabled)
    }

    fun getSnippetPrefix(): String = getString(KEY_TEXT_SNIPPETS_PREFIX, ";") ?: ";"

    fun setSnippetPrefix(prefix: String) = putString(KEY_TEXT_SNIPPETS_PREFIX, prefix)

    fun getTextSnippets(): List<Snippet> {
        cachedSnippets?.let { return it }
        val json = getString(KEY_TEXT_SNIPPETS_DATA, null) ?: return emptyList<Snippet>().also { cachedSnippets = it }
        val list =
            try {
                val type = object : TypeToken<List<Snippet>>() {}.type
                gson.fromJson<List<Snippet>>(json, type) ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
        cachedSnippets = list
        return list
    }

    fun saveTextSnippets(snippets: List<Snippet>) {
        cachedSnippets = snippets
        putString(KEY_TEXT_SNIPPETS_DATA, gson.toJson(snippets))
    }
}
