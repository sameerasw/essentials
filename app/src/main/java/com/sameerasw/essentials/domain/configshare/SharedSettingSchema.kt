package com.sameerasw.essentials.domain.configshare

import com.google.gson.JsonElement
import com.sameerasw.essentials.domain.configshare.SharedSettingSpec.Bool
import com.sameerasw.essentials.domain.configshare.SharedSettingSpec.Choice
import com.sameerasw.essentials.domain.configshare.SharedSettingSpec.CsvList
import com.sameerasw.essentials.domain.configshare.SharedSettingSpec.FloatRange
import com.sameerasw.essentials.domain.configshare.SharedSettingSpec.GestureAction
import com.sameerasw.essentials.domain.configshare.SharedSettingSpec.HexColor
import com.sameerasw.essentials.domain.configshare.SharedSettingSpec.IntRange
import com.sameerasw.essentials.domain.configshare.SharedSettingSpec.LongRange
import com.sameerasw.essentials.domain.configshare.SharedSettingSpec.NameSet
import com.sameerasw.island.model.IslandPriorityEntries
import com.sameerasw.island.model.QueueOverflow
import com.sameerasw.island.plugins.brief.BriefSections
import com.sameerasw.island.plugins.media.MediaPlayerStyle
import com.sameerasw.essentials.ui.core.pickers.NetworkType

// New settings are not shared until they are listed here
object SharedSettingSchema {
    private const val MAX_WIDTH_DP = 1500f
    private const val MAX_HEIGHT_DP = 2000f

    private val slideModes = choice("none", "volume", "brightness", "sound_mode")
    private val networkTypes = NetworkType.entries.map { it.name }.toSet()
    private val islandEntries = IslandPriorityEntries.all.flatMap { it.pluginIds + it.id }.toSet()

    private val briefSections = BriefSections.SHAREABLE

    // Covers "key@1080x2400" and "key@1080x2400@portrait"
    internal val displaySuffix = Regex("^(default|[0-9]{2,5}x[0-9]{2,5})(@(portrait|landscape))?$")
    private val statusBarIconKey = Regex("^icon_[a-z0-9_]{1,60}_visible$")

    private val islandToggles =
        listOf(
            "use_auto_detect", "camera_gap_enabled", "suppress_system_heads_up", "dynamic_hide_status_bar",
            "compact_hide_status_bar", "hide_icons_enabled", "hide_when_screen_off", "notif_conceal_locked",
            "notif_disable_locked", "notif_conceal_chat_pictures", "calendar_hide_locked", "calendar_compact_time",
            "calendar_icon_only", "calendar_hide_now", "calendar_show_ongoing", "time_hide_locked",
            "battery_hide_locked", "timeout_after_marquee", "show_glow", "glow_dynamic", "prefer_still", "never_still",
            "still_hide_media_icon", "notif_themed_bubble", "catch_up_enabled", "show_media", "show_calendar",
            "show_conscious_gate", "show_time_battery", "time_show_seconds", "themed_text", "themed_app_icons",
            "chips", "time_chip", "icon_material_you", "time_leading_zero", "time_day_suffix",
            "time_tap_opens_clock", "show_battery", "show_flashlight", "battery_percentage", "slide_track",
            "like_while_playing", "slide_invert_direction", "battery_percentage_conditional", "battery_status_icon", "battery_charging_theme",
            "battery_icon_conditional", "battery_only_low", "battery_peek_alerts", "devices_battery_only_low",
            "hide_in_owner_app", "hide_media_in_owner_app", "hide_on_shade", "keep_on_landscape",
            "keep_in_fullscreen", "disable_interactions_in_fullscreen", "bond_edge", "always_bond", "bond_keep_gap",
            "balance_compact", "persistent_order", "neural_expressive", "neural_expressive_always", "transparency",
            "backdrop_blur", "progressive_blur", "motion_blur", "close_bounce", "statusbar_aware_width_v2", "statusbar_ignore_notifications", "statusbar_replicate", "statusbar_replicate_system_notifications", "statusbar_replicate_switch_sides", "statusbar_replicate_group_apps", "statusbar_replicate_chat_icons", "statusbar_replicate_push_ends",
            "secondary_bubble", "secondary_bubble_split", "swipe_switch_bubbles", "bubble_calendar", "bubble_timer", "bubble_alarm", "bubble_caffeinate",
            "bubble_flashlight", "bubble_sound_mode", "bubble_devices", "bubble_travel", "bubble_navigation", "bubble_call", "always_gestures", "always_gestures_portrait_only", "dismissible", "dismiss_on_outside", "gesture_hints",
            "hide_live_updates", "hide_status_bar_insets", "orientation_profiles", "hide_portrait", "hide_landscape",
            "preview_ring", "alert_send_notification", "alert_automations", "alert_modes", "alert_shut_up", "alert_auto_freeze",
            "alert_app_updates", "alert_screenshots", "alert_travel", "alert_shizuku", "show_calls", "call_sticky", "call_ring_shake", "sound_mode_vibrate_shake",
            "battery_charging_anim", "battery_critical_anim", "show_timers", "timers_show_screen_recorder", "timers_peek_on_start", "timers_stack", "notif_peek_on_landscape",
            "timers_filter_apps", "show_network", "show_signal", "network_activity", "network_vpn", "signal_wifi",
            "signal_low_only", "signal_show_mode", "show_sound_mode", "sound_mode_keep_icon", "sound_mode_only_modes", "show_alarm",
            "time_battery_launcher_only", "calendar_launcher_only", "alarm_launcher_only", "alarm_hide_time",
            "alarm_show_remaining", "show_travel", "show_caffeinate", "caffeinate_show_time", "show_devices",
            "show_navigation", "navigation_peek_after_expand", "navigation_hide_while_driving",
            "navigation_hide_in_app", "show_hotspot", "show_device_state", "device_state_keep_until_dismiss",
            "show_starlink", "starlink_compact", "starlink_speeds", "starlink_hide_unit", "starlink_hide_arrow",
            "starlink_chip", "starlink_status_color", "brief_enabled", "brief_phone_battery", "brief_wifi_name", "brief_show_alarm",
            "brief_show_seconds", "brief_wide_font", "brief_keep_expanded", "brief_translucent_cards", "brief_app_search", "brief_app_search_bubbles", "line_stage_enabled", "media_peek_song_change", "media_keep_when_paused",
            "media_show_previous", "media_use_art_color", "media_bubble", "attachments",
            "media_bubble_fill_art", "media_wide_pill", "media_keep_expanded", "media_show_like", "media_show_other_actions", "media_button_shuffle", "media_button_repeat", "media_button_dislike",
            "media_button_playlist", "media_button_radio", "notif_condensed_info", "inline_peek",
            "live_updates_expanded", "notif_keep_progress", "notif_queue", "notif_bubble", "notif_skip_silent", "notif_show_time", "notif_follow_dnd",
            "notif_filter_apps", "show_notifications", "notif_hub", "notif_hub_chat_pictures", "notif_hub_silent",
            "notif_hub_group", "notif_dismissal_undo", "notif_tap_to_expand", "notif_summaries", "notif_force_dismiss_on_open", "notif_tap_to_open", "tap_to_open_expanded",
            "otp_enabled", "otp_tap_to_copy", "otp_dismiss_after_copy", "otp_bypass_filter",
            "border_outline_enabled", "border_outline_dynamic", "border_outline_hide_expanded",
            "pulse_shadow_on_notification", "battery_idle_color_enabled", "shadow", "shadow_dynamic", "shadow_invert_dark",
        )

    private val duoToggles =
        listOf(
            "island_combined", "match_outline_colors", "tap_for_brief", "hide_on_shade", "show_when_island_dismissed", "keep_in_fullscreen",
            "disable_interactions_in_fullscreen", "use_auto_detect", "orientation_profiles", "hide_portrait",
            "hide_landscape", "outline_enabled", "shadow", "show_battery", "show_battery_percentage",
            "battery_percentage_only_colored", "battery_charging_color_enabled", "battery_charging_animation_loop",
            "battery_power_save_color_enabled", "battery_low_color_enabled", "battery_critical_color_enabled",
            "show_networks", "differentiate_wifi", "show_time", "hide_time_on_launcher", "show_media",
            "rotate_album_art", "show_progress", "show_flashlight", "hide_when_screen_off",
            "hide_when_screen_off_only_idle", "hide_when_locked", "use_material_you", "match_island_colors", "adaptive_contrast",
            "slide_track", "slide_invert_direction",
        )

    private val island: Map<String, SharedSettingSpec> =
        islandToggles.associateWith { Bool } +
            mapOf(
                "camera_offset_x" to FloatRange(0f, 100f),
                "camera_offset_y" to FloatRange(0f, 20f),
                "camera_size" to FloatRange(0.05f, 2f),
                "camera_position" to choice("left", "center", "right"),
                "live_order" to choice("recent", "priority"),
                "max_width" to FloatRange(150f, MAX_WIDTH_DP),
                "peek_width" to FloatRange(150f, MAX_WIDTH_DP, zeroIsAuto = true),
                "cutout_gap" to FloatRange(0f, 64f),
                "padding_around" to FloatRange(0f, 16f),
                "landscape_top_spacing" to FloatRange(0f, 60f),
                "bond_scale" to FloatRange(0.1f, 3f),
                "font_scale" to FloatRange(0.8f, 1.3f),
                "animation_speed" to FloatRange(0.5f, 1.5f),
                "max_items" to IntRange(1, 6),
                "secondary_bubble_side" to choice("left", "right"),
                "expanded_scale" to FloatRange(1f, 1.3f),
                "carousel_scale" to FloatRange(0.6f, 1.6f),
                "expanded_width" to FloatRange(200f, MAX_WIDTH_DP),
                "expanded_offset_y" to FloatRange(0f, 120f),
                "expanded_roundness" to FloatRange(0f, 80f),
                "expanded_padding" to FloatRange(8f, 48f),
                "expanded_top_padding" to FloatRange(0f, 40f),
                "expanded_bottom_padding" to FloatRange(0f, 40f),
                "notif_max_height" to FloatRange(0f, MAX_HEIGHT_DP),
                "calendar_max_height" to FloatRange(0f, MAX_HEIGHT_DP),
                "timeout_ms" to LongRange(2_000, 60_000),
                "expanded_timeout_ms" to LongRange(0, 30_000),
                "peek_duration_ms" to LongRange(500, 60_000),
                "catch_up_timeout_ms" to LongRange(0, 900_000),
                "otp_timeout_ms" to LongRange(15_000, 300_000),
                "alarm_window_hours" to IntRange(1, 24),
                "calendar_priority_minutes" to IntRange(0, 120),
                "navigation_expand_distance" to IntRange(0, 500),
                "brief_event_count" to IntRange(1, 5),
                "notif_hub_icons" to IntRange(0, 8),
                "notif_dismiss_elasticity" to FloatRange(0f, 2f),
                "notif_preview_lines" to IntRange(1, 5),
                "glow_intensity" to FloatRange(0.1f, 2f),
                "glow_size" to FloatRange(0.25f, 2f),
                "glow_color" to HexColor(),
                "transparency_intensity" to FloatRange(0.25f, 5f),
                "backdrop_blur_radius" to FloatRange(5f, 120f),
                "border_outline_thickness" to FloatRange(0.5f, 5f),
                "border_outline_color" to HexColor(),
                "shadow_when" to choice("always", "compact", "expanded"),
                "shadow_blur" to FloatRange(0f, 48f),
                "shadow_spread" to FloatRange(0f, 24f),
                "shadow_offset_y" to FloatRange(-8f, 16f),
                "shadow_opacity" to FloatRange(0.1f, 1f),
                "pulse_shadow_blur" to FloatRange(0f, 48f),
                "pulse_shadow_spread_dp" to FloatRange(0f, 24f),
                "pulse_shadow_offset_y" to FloatRange(-8f, 16f),
                "pulse_shadow_opacity" to FloatRange(0.1f, 1f),
                "pulse_shadow_duration_ms" to FloatRange(300f, 4_000f),
                "battery_idle_color" to HexColor(),
                "icon_color_mode" to choice("dynamic", "custom"),
                "icon_color_custom" to HexColor(),
                "show_when" to choice("unlocked", "screen_on", "always"),
                "dismiss_direction" to choice("horizontal", "down"),
                "time_format" to choice("system", "12h", "24h"),
                "time_period" to choice("none", "am_pm"),
                "battery_style" to choice("ring", "icon"),
                "devices_battery_style" to choice("ring", "icon"),
                "preview_stage" to choice("auto", "peek", "expanded"),
                "call_show_mode" to choice("expanded", "peek", "compact"),
                "notif_bubble_gesture" to choice("never", "long_press", "tap"),
                "navigation_on_new" to choice("expand", "peek", "off"),
                "notif_peek_style" to choice("full", "compact", "minimal", "expanded"),
                "notif_hub_order" to choice("dynamic", "priority", "recent"),
                "notif_hub_overflow" to Choice(QueueOverflow.entries.map { it.name }.toSet()),
                "media_player_style" to Choice(MediaPlayerStyle.entries.map { it.key }.toSet()),
                "starlink_speed_mode" to choice("down", "up", "dynamic", "combined"),
                "starlink_speed_unit" to choice("auto", "mbps"),
                "slide_mode" to slideModes,
                "long_press_action" to GestureAction,
                "hide_icons" to CsvList(setOf("system", "notifications", "clock")),
                "signal_network_modes" to CsvList(networkTypes),
                "priority_order" to CsvList(islandEntries + IslandPriorityEntries.HIDE_LINE),
                "hidden_entries" to CsvList(islandEntries),
                "brief_carousel_prefers" to choice("last", "notifications", "hidden"),
                "shade_theme" to choice("auto", "light", "dark"),
                "statusbar_replicate_items" to CsvList(setOf("time", "battery", "network", "notifications")),
                "statusbar_replicate_overflow" to choice("number", "dot", "none"),
                "statusbar_replicate_max_icons" to IntRange(2, 10),
                "statusbar_replicate_icon_size" to FloatRange(10f, 20f),
                "statusbar_replicate_time_side" to choice("left", "right"),
                "statusbar_replicate_theme" to choice("dynamic", "system", "light", "dark"),
                "brief_section_order" to CsvList(briefSections),
                "brief_hidden_sections" to CsvList(briefSections),
            ) +
            islandEntries.flatMap { id ->
                listOf(
                    "launcher_mode_$id" to choice("default", "hide", "only"),
                    "rotation_mode_$id" to choice("default", "portrait", "landscape"),
                    "lock_mode_$id" to choice("always", "unlocked", "unlocked_keyguard", "locked"),
                    "chip_$id" to Bool,
                    "brief_only_$id" to Bool,
                )
            }

    private val duo: Map<String, SharedSettingSpec> =
        duoToggles.associateWith { Bool } +
            mapOf(
                "camera_offset_x" to FloatRange(0f, 100f),
                "camera_offset_y" to FloatRange(0f, 20f),
                "camera_size" to FloatRange(0.05f, 2f),
                "arc_thickness" to FloatRange(0.5f, 10f),
                "dot_size" to FloatRange(0.5f, 8f),
                "ring_radius" to FloatRange(0.1f, 1.6f),
                "time_text_scale" to FloatRange(0.7f, 1.6f),
                "outline_thickness" to FloatRange(0.5f, 6f),
                "outline_opacity" to FloatRange(0.1f, 1f),
                "outline_color_mode" to IntRange(0, 2),
                "theme" to choice("auto", "light", "dark"),
                "battery_low_level" to IntRange(2, 99),
                "battery_critical_level" to IntRange(1, 98),
                "battery_charging_color" to HexColor(allowAuto = true),
                "battery_power_save_color" to HexColor(),
                "battery_low_color" to HexColor(),
                "battery_critical_color" to HexColor(),
                "custom_color" to HexColor(),
                "slide_mode" to slideModes,
                "island_combined_mode" to choice("single", "dynamic"),
                "tap_action" to GestureAction,
                "double_tap_action" to GestureAction,
                "long_press_action" to GestureAction,
                "swipe_down_action" to GestureAction,
            )

    private val statusBar: Map<String, SharedSettingSpec> =
        mapOf(
            "smart_wifi_enabled" to Bool,
            "smart_data_enabled" to Bool,
            "selected_network_types" to NameSet(networkTypes),
            "battery_percent_mode" to IntRange(0, 2),
            "clock_position" to IntRange(0, 3),
            "hide_system_icons" to Bool,
            "hide_system_icons_locked_only" to Bool,
            "hide_clock" to Bool,
            "hide_clock_on_launcher" to Bool,
            "hide_notification_icons" to Bool,
        )

    internal val specs: Map<String, SharedSettingSpec> =
        island.mapKeys { "island_${it.key}" } + duo.mapKeys { "duo_${it.key}" } + statusBar

    fun specOf(key: String): SharedSettingSpec? {
        val base = key.substringBefore('@')
        if (key.length > base.length) {
            if (!base.startsWith("island_") && !base.startsWith("duo_")) return null
            if (!displaySuffix.matches(key.substring(base.length + 1))) return null
        }
        return specs[base] ?: Bool.takeIf { statusBarIconKey.matches(key) }
    }

    fun clean(
        key: String,
        value: JsonElement,
    ): Any? = specOf(key)?.clean(value)

    private fun choice(vararg options: String) = Choice(options.toSet())
}
