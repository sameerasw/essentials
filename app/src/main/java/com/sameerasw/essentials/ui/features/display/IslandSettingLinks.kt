package com.sameerasw.essentials.ui.features.display

import com.sameerasw.essentials.domain.deeplink.DeepLinks
import com.sameerasw.island.ui.features.display.ISLAND_SUB_PAGE_IDS
import com.sameerasw.island.ui.navigation.IslandRoute
import com.sameerasw.island.ui.navigation.LinkPlace

// Connects setting keys, which search, What's new and shared links use, to rows on the island's pages
object IslandSettingLinks {
    private const val SEPARATOR = "~"

    val featureIds = ISLAND_SUB_PAGE_IDS + setOf("Island", "Duo")

    private val mainRows = mapOf(
        "show_time_battery" to "time",
        "show_timers" to "timer",
        "notif_keep_progress" to "live_updates",
        "brief_enabled" to "brief",
        "apps_section" to "providers",
        "provider_show_on_update" to "providers",
        "enabled" to "enable",
    )

    // Options that were in a sheet, by what their keys started with
    private val sheets = mapOf(
        "time_options_" to "time",
        "battery_options_" to "battery",
        "sound_mode_options_" to "sound_mode",
        "timer_options_" to "timer",
        "alarm_options_" to "alarm",
        "starlink_options_" to "starlink",
        "signal_options_" to "network",
        "navigation_options_" to "navigation",
        "call_options_" to "calls",
        "caffeinate_options_" to "caffeinate",
        "live_updates_options_" to "live_updates",
        "status_glance_calendar_options_" to "calendar",
        "notification_hub_options_" to "notif_hub",
        "border_outline_options_" to "border_outline",
        "glow_options_" to "show_glow",
        "pulse_shadow_options_" to "pulse_shadow",
        "shadow_options_" to "shadow",
    )

    private val renamed = mapOf(
        "show_notifications" to "notif_show",
        "keep_in_fullscreen" to "hide_in_fullscreen",
        "notif_peek_style" to "notif_condensed_info",
        "disable_interactions_in_fullscreen" to "disable_interactions_in_full_screen",
        "long_press_action" to "action_long_press",
        "slide_mode" to "action_horizontal_slide",
        "slide_track" to "action_horizontal_slide_track",
        "slide_invert_direction" to "slide_mirror_direction",
        "camera_gap_enabled" to "camera_gap_toggle",
        "border_outline_enabled" to "border_outline",
        "pulse_shadow_on_notification" to "pulse_shadow",
        "hide_when_screen_off" to "show_when",
        "icon_color_mode" to "icon_color",
        "expanded_timeout_ms" to "expanded_timeout",
        "live_order_picker" to "live_order",
        "otp_timeout_ms" to "otp_timeout",
        "media_show_other_actions" to "media_buttons",
        "outline" to "outline_enabled",
        "use_auto_detect" to "auto_detect",
    )

    fun place(featureId: String): LinkPlace = when (featureId) {
        "Island" -> LinkPlace.PLUGINS
        "Duo" -> LinkPlace.DUO
        else -> LinkPlace.of(IslandRoute.Page(featureId)) ?: LinkPlace.PLUGINS
    }

    fun path(featureId: String, settingKey: String?): List<String> {
        val key = settingKey?.takeIf { it.isNotBlank() } ?: return emptyList()
        if (SEPARATOR in key) return key.split(SEPARATOR).filter { it.isNotEmpty() }
        val name = key.removePrefix("island_").removePrefix("duo_").removeSuffix("_title")
        if (featureId == "Island") {
            mainRows[name]?.let { return listOf(it) }
            if (name.startsWith("visibility_")) return visibility(name.removePrefix("visibility_"))
            if (name.startsWith("entry_")) return listOf(name.removePrefix("entry_"))
            if (name == "show_in_bubble") return listOf("timer", name)
            if (name == "devices_alerts") return listOf("devices", "devices_alerts_new")
        }
        sheets.entries.firstOrNull { name.startsWith(it.key) }?.let { (prefix, row) ->
            val option = name.removePrefix(prefix).removePrefix("island_").removePrefix("status_glance_").removeSuffix("_picker")
            return listOf(row, renamed[option] ?: option)
        }
        if (featureId == "Island") return listOf(name.removePrefix("show_"))
        if (name.startsWith("media_button_")) return listOf("media_buttons")
        return listOf(renamed[name] ?: name.removeSuffix("_picker"))
    }

    private fun visibility(name: String): List<String> {
        val option = listOf("_lock" to "lock_mode", "_launcher" to "launcher_mode", "_rotation" to "rotation_mode").firstOrNull { name.endsWith(it.first) }
        return if (option != null) listOf(name.removeSuffix(option.first), option.second) else listOf(name.substringBefore("_island_"))
    }

    fun url(path: List<String>): String {
        val place = LinkPlace.from(path.firstOrNull())
        val featureId = (place?.route as? IslandRoute.Page)?.id ?: if (place == LinkPlace.DUO) "Duo" else "Island"
        val key = path.drop(1).takeIf { it.isNotEmpty() }?.let { if (it.size == 1) it.first() + SEPARATOR else it.joinToString(SEPARATOR) }
        return DeepLinks.build(featureId, key)
    }
}
