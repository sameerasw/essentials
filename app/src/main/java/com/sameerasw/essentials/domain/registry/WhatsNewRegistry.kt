/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Registries
 * File: WhatsNewRegistry.kt
 * Description: Per-release list of new features and settings, resolved up the feature hierarchy.
 */

package com.sameerasw.essentials.domain.registry

import com.sameerasw.island.remote.OvercastLink
import com.sameerasw.island.ui.features.display.ISLAND_NOTIFICATIONS_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_BRIEF_FEATURE_ID
import com.sameerasw.essentials.BuildConfig
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.DIYTabs
import com.sameerasw.essentials.liveupdates.LiveUpdatesNotifier
import com.sameerasw.island.ui.features.display.ISLAND_INTERACTIONS_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_MEDIA_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_PLACEMENT_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_SECONDARY_BUBBLES_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_VISUALS_FEATURE_ID

data class WhatsNewItem(
    val featureId: String,
    val settingKey: String? = null,
)

object WhatsNewRegistry {
    const val SETTINGS = "Settings"
    const val MODES = "Modes"
    const val DIY = "DIY"
    const val CONFIG_SHARE = "config_share"

    fun tabId(tab: DIYTabs) = "tab:${tab.name}"

    private val pseudoParents =
        mapOf(
            SETTINGS to tabId(DIYTabs.SETTINGS),
            MODES to tabId(DIYTabs.MODES),
            DIY to tabId(DIYTabs.DIY),
            "LiveWallpaper" to "Daily Wallpaper",
        )

    val releases: Map<String, List<WhatsNewItem>> =
        mapOf(
            "23.0" to
                listOf(
                    WhatsNewItem("Island", "island_entry_live_updates"),
                    WhatsNewItem("Island", "island_entry_notifications"),
                    WhatsNewItem("Island", "island_entry_timer"),
                    WhatsNewItem("Island", "island_entry_media"),
                    WhatsNewItem("Island", "island_entry_calendar"),
                    WhatsNewItem("Island", "island_entry_devices"),
                    WhatsNewItem("Island", "island_brief_enabled"),
                    WhatsNewItem("Island", "island_apps_section"),
                    WhatsNewItem("Island", "island_app_pl.nes0x.taskerislandintergration"),
                    WhatsNewItem("Island", "island_app_${OvercastLink.PACKAGE}"),
                    WhatsNewItem("Island", "duo_island_combined"),
                    WhatsNewItem("Duo", "duo_island_combined"),
                    WhatsNewItem("Duo", "duo_show_when_island_dismissed"),
                    WhatsNewItem("Quick settings tiles", "qs_tile_ShutUpTileService"),
                    WhatsNewItem(tabId(DIYTabs.FREEZE)),
                    WhatsNewItem(MODES),
                    WhatsNewItem(DIY, "diy_action_ExternalApp"),
                    WhatsNewItem(DIY, "diy_action_ClearRecents"),
                    WhatsNewItem(DIY, "diy_action_TurnOnBluetooth"),
                    WhatsNewItem(DIY, "diy_action_TurnOffBluetooth"),
                    WhatsNewItem(DIY, "diy_action_ToggleBluetooth"),
                    WhatsNewItem("Island", CONFIG_SHARE),
                    WhatsNewItem("Duo", CONFIG_SHARE),
                    WhatsNewItem("Statusbar icons", CONFIG_SHARE),
                    WhatsNewItem("Island"),
                    WhatsNewItem("Island", "island_devices_alerts"),
                    WhatsNewItem("Island", "island_timer_options_island_timers_peek_on_start_title"),
                    WhatsNewItem("Island", "island_timer_options_island_timers_stack_title"),
                    WhatsNewItem("Island", "island_show_in_bubble"),
                    WhatsNewItem("Island", "island_brief_only"),
                    WhatsNewItem(ISLAND_PLACEMENT_FEATURE_ID, "island_carousel_scale"),
                    WhatsNewItem(ISLAND_SECONDARY_BUBBLES_FEATURE_ID, "island_move_live_activities"),
                    WhatsNewItem(ISLAND_SECONDARY_BUBBLES_FEATURE_ID, "island_live_order_picker"),
                    WhatsNewItem(ISLAND_VISUALS_FEATURE_ID, "island_shadow"),
                    WhatsNewItem(ISLAND_INTERACTIONS_FEATURE_ID, "island_swipe_switch_bubbles"),
                    WhatsNewItem(ISLAND_INTERACTIONS_FEATURE_ID, "island_always_gestures_portrait_only"),
                    WhatsNewItem(ISLAND_NOTIFICATIONS_FEATURE_ID, "island_notif_show_time"),
                    WhatsNewItem(ISLAND_NOTIFICATIONS_FEATURE_ID, "island_notif_peek_on_landscape"),
                    WhatsNewItem(ISLAND_NOTIFICATIONS_FEATURE_ID, "island_notif_expand_apps"),
                    WhatsNewItem(ISLAND_NOTIFICATIONS_FEATURE_ID, "island_notif_skip_chat_pictures"),
                    WhatsNewItem(ISLAND_MEDIA_FEATURE_ID),
                    WhatsNewItem(ISLAND_MEDIA_FEATURE_ID, "island_media_player_style"),
                    WhatsNewItem(ISLAND_MEDIA_FEATURE_ID, "island_media_keep_expanded"),
                    WhatsNewItem(ISLAND_MEDIA_FEATURE_ID, "island_media_buttons_title"),
                    WhatsNewItem(ISLAND_BRIEF_FEATURE_ID),
                    WhatsNewItem(ISLAND_BRIEF_FEATURE_ID, "island_brief_translucent_cards"),
                    WhatsNewItem(ISLAND_BRIEF_FEATURE_ID, "island_brief_wide_font"),
                    WhatsNewItem(ISLAND_BRIEF_FEATURE_ID, "island_brief_keep_expanded"),
                    WhatsNewItem(ISLAND_BRIEF_FEATURE_ID, "island_brief_app_search"),
                    WhatsNewItem(ISLAND_BRIEF_FEATURE_ID, "island_brief_app_search_bubbles"),
                    WhatsNewItem(ISLAND_BRIEF_FEATURE_ID, "island_brief_carousel_prefers"),
                    WhatsNewItem(ISLAND_BRIEF_FEATURE_ID, "island_brief_wifi_name"),
                    WhatsNewItem(ISLAND_BRIEF_FEATURE_ID, "island_brief_phone_battery"),
                    WhatsNewItem(ISLAND_BRIEF_FEATURE_ID, "island_brief_section_order"),
                    WhatsNewItem("Duo", "duo_shadow"),
                    WhatsNewItem("Duo", "duo_adaptive_contrast"),
                    WhatsNewItem("Duo", "duo_island_combine_mode"),
                    WhatsNewItem("Media chip"),
                    WhatsNewItem("Watch", "watch_updates"),
                    WhatsNewItem("Freeze", "freeze_save_last_selection_title"),
                    WhatsNewItem("Shut-Up!"),
                    WhatsNewItem("LiveWallpaper", "live_wallpaper_loop"),
                    WhatsNewItem(DIY),
                    WhatsNewItem(SETTINGS, AppSettingsRegistry.MARQUEE_SPEED),
                    WhatsNewItem(SETTINGS, "force_mobile_layout"),
                ),
            "22.1" to
                listOf(
                    WhatsNewItem(LiveUpdatesNotifier.FEATURE_ID),
                    WhatsNewItem(LiveUpdatesNotifier.FEATURE_ID, SettingsRepository.KEY_LIVE_UPDATES_ENABLED),
                    WhatsNewItem(LiveUpdatesNotifier.FEATURE_ID, SettingsRepository.KEY_LIVE_UPDATES_MARQUEE),
                    WhatsNewItem(LiveUpdatesNotifier.FEATURE_ID, SettingsRepository.KEY_LIVE_UPDATES_TEMPORARY_SECONDS),
                    WhatsNewItem("LiveWallpaper"),
                    WhatsNewItem("LiveWallpaper", "live_wallpaper_clock"),
                    WhatsNewItem("LiveWallpaper", "live_wallpaper_dock"),
                    WhatsNewItem("Island", "island_show_device_state"),
                    WhatsNewItem(ISLAND_MEDIA_FEATURE_ID, "island_media_keep_expanded"),
                    WhatsNewItem("Island", "island_lock_mode"),
                    WhatsNewItem("Island", "island_provider_attachments"),
                    WhatsNewItem("Island", "island_brief_event_count"),
                    WhatsNewItem("Island", "island_navigation_hide_in_app"),
                    WhatsNewItem("Island", "island_show_network"),
                    WhatsNewItem("Island", SettingsRepository.KEY_ISLAND_BRIEF_SHOW_SECONDS),
                    WhatsNewItem("Island", SettingsRepository.KEY_ISLAND_DEVICE_STATE_KEEP_UNTIL_DISMISS),
                    WhatsNewItem(ISLAND_PLACEMENT_FEATURE_ID, "island_attachments"),
                    WhatsNewItem(ISLAND_PLACEMENT_FEATURE_ID, "island_peek_width"),
                    WhatsNewItem(ISLAND_VISUALS_FEATURE_ID, "island_still_hide_media_icon"),
                    WhatsNewItem(ISLAND_VISUALS_FEATURE_ID, "island_balance_compact"),
                    WhatsNewItem(ISLAND_VISUALS_FEATURE_ID, "island_show_glow"),
                    WhatsNewItem(ISLAND_INTERACTIONS_FEATURE_ID, "island_dismissible"),
                    WhatsNewItem("Duo", "duo_hide_time_on_launcher"),
                    WhatsNewItem("Duo", "duo_outline"),
                    WhatsNewItem("Duo", "duo_battery_charging_animation_loop"),
                    WhatsNewItem("Duo", "duo_show_when_island_dismissed"),
                    WhatsNewItem("Duo", "duo_match_island_colors"),
                    WhatsNewItem("Duo", "duo_use_auto_detect"),
                    WhatsNewItem("Statusbar icons", "hide_clock_on_launcher"),
                    WhatsNewItem("Face unlock brightness", "face_unlock_button_position"),
                    WhatsNewItem("Button remap", "button_remap_idle_actions"),
                    WhatsNewItem("Freeze"),
                    WhatsNewItem(SETTINGS, "seasonal_effects"),
                ),
        ).mapValues { (_, items) -> items.filter { BuildConfig.BUILT_IN_ISLAND || !FeatureRegistry.isIslandPage(it.featureId) } }

    val currentRelease: String
        get() = BuildConfig.VERSION_NAME.substringBefore('-')

    val currentItems: List<WhatsNewItem>
        get() = releases[currentRelease].orEmpty()

    val newFeatures: Set<String> by lazy {
        val parents = FeatureRegistry.ALL_FEATURES.associate { it.id to it.parentFeatureId }
        buildSet {
            currentItems.forEach { item ->
                var id: String? = item.featureId
                while (id != null && add(id)) {
                    id = parents[id] ?: pseudoParents[id]
                }
            }
        }
    }

    val newSettings: Set<Pair<String, String>> by lazy {
        currentItems.mapNotNull { item -> item.settingKey?.let { item.featureId to it } }.toSet()
    }
}
