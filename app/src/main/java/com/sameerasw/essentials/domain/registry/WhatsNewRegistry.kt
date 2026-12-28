/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Registries
 * File: WhatsNewRegistry.kt
 * Description: Per-release list of new features and settings, resolved up the feature hierarchy.
 */

package com.sameerasw.essentials.domain.registry

import com.sameerasw.island.ui.features.display.ISLAND_NOTIFICATIONS_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_BRIEF_FEATURE_ID
import com.sameerasw.essentials.BuildConfig
import com.sameerasw.essentials.domain.DIYTabs
import com.sameerasw.island.ui.features.display.ISLAND_INTERACTIONS_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_NOTCH_FEATURE_ID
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
            "23.3" to
                listOf(
                    WhatsNewItem("Island"),
                    WhatsNewItem("Island", "island_entry_live_updates"),
                    WhatsNewItem("Island", "island_live_updates_options_island_live_updates_filter_apps_title"),
                    WhatsNewItem("Island", "island_apps_section"),
                    WhatsNewItem("Island", "island_app_com.balajitechlabs.btllink"),
                    WhatsNewItem("Island", "island_signal_options_signal_show_mode_title"),
                    WhatsNewItem(ISLAND_VISUALS_FEATURE_ID, "island_motion_blur"),
                    WhatsNewItem(ISLAND_SECONDARY_BUBBLES_FEATURE_ID),
                    WhatsNewItem(ISLAND_NOTCH_FEATURE_ID),
                    WhatsNewItem(ISLAND_INTERACTIONS_FEATURE_ID),
                    WhatsNewItem(ISLAND_NOTIFICATIONS_FEATURE_ID, "island_notif_filter_apps"),
                    WhatsNewItem(ISLAND_NOTIFICATIONS_FEATURE_ID, "island_notif_filter_mode"),
                    WhatsNewItem(ISLAND_BRIEF_FEATURE_ID, "island_brief_section_order"),
                    WhatsNewItem("Duo", "duo_match_outline_colors"),
                    WhatsNewItem("Link actions"),
                    WhatsNewItem("Link shorteners"),
                    WhatsNewItem("Quick settings tiles"),
                    WhatsNewItem("Biometrics only"),
                    WhatsNewItem("Call vibrations"),
                    WhatsNewItem(tabId(DIYTabs.FREEZE)),
                    WhatsNewItem("Freeze", "freeze_hide_from_recents_title"),
                    WhatsNewItem("Watch"),
                    WhatsNewItem("Watch Controls"),
                    WhatsNewItem("Watchface"),
                    WhatsNewItem("Complications", "watchface_show_glow_title"),
                    WhatsNewItem("Complications", "watchface_glow_shape_title"),
                    WhatsNewItem("Calendar Sync"),
                    WhatsNewItem(DIY),
                    WhatsNewItem(DIY, "diy_action_DismissTriggerNotification"),
                    WhatsNewItem(SETTINGS, AppSettingsRegistry.FLAVOR),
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
