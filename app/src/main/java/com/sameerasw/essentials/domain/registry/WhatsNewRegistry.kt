/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Registries
 * File: WhatsNewRegistry.kt
 * Description: Per-release list of new features and settings, resolved up the feature hierarchy.
 */

package com.sameerasw.essentials.domain.registry

import com.sameerasw.essentials.BuildConfig
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.DIYTabs
import com.sameerasw.essentials.liveupdates.LiveUpdatesNotifier
import com.sameerasw.essentials.ui.features.display.ISLAND_INTERACTIONS_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_MEDIA_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_PLACEMENT_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.ISLAND_VISUALS_FEATURE_ID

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
        )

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
