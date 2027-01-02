/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Deep Links
 * File: DeepLinks.kt
 * Description: Builds and parses links that open a feature screen or setting.
 */

package com.sameerasw.essentials.domain.deeplink

import android.net.Uri
import com.sameerasw.essentials.domain.DIYTabs
import com.sameerasw.essentials.domain.configshare.ConfigGallery
import com.sameerasw.essentials.domain.diy.Automation as DiyAutomation
import com.sameerasw.essentials.domain.registry.AppSettingsRegistry
import com.sameerasw.essentials.domain.registry.FeatureRegistry
import com.sameerasw.island.ui.features.display.ISLAND_NOTCH_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_PLACEMENT_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_SECONDARY_BUBBLES_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_STATUSBAR_FEATURE_ID

sealed interface DeepLinkTarget {
    data class Feature(
        val featureId: String,
        val settingKey: String? = null,
    ) : DeepLinkTarget

    data class Tab(
        val tab: DIYTabs,
    ) : DeepLinkTarget

    data class Settings(
        val key: String? = null,
    ) : DeepLinkTarget

    data class Mode(
        val modeId: String? = null,
    ) : DeepLinkTarget

    data class Automation(
        val automationId: String? = null,
        val type: DiyAutomation.Type? = null,
    ) : DeepLinkTarget

    data class Config(
        val configId: String,
    ) : DeepLinkTarget
}

object DeepLinks {
    const val SCHEME = "essentials"
    const val HOST = "open"
    const val WEB_HOST = "sameerasw.com"
    const val WEB_PATH_PREFIX = "essentials/open"
    const val EXTRA_URI = "deep_link_uri"
    const val TAB_SEGMENT = "tab"
    const val SETTINGS_SEGMENT = "settings"
    const val MODES_SEGMENT = "modes"
    const val AUTOMATIONS_SEGMENT = "automations"
    const val CONFIG_SEGMENT = "config"
    const val NEW_SEGMENT = "new"

    val reservedSegments = setOf(TAB_SEGMENT, SETTINGS_SEGMENT, MODES_SEGMENT, AUTOMATIONS_SEGMENT, CONFIG_SEGMENT)

    // Feature id -> slug, for ids that would otherwise collide
    val slugOverrides: Map<String, String> =
        mapOf(
            "Power and Battery" to "power-saving",
        )

    // Old slug -> current feature id, so shared links survive a feature rename
    val legacySlugs: Map<String, String> = emptyMap()

    // Settings that left the Placement page, so links shared before that still open them
    private val movedFromPlacement: Map<String, String> =
        listOf(
            "island_secondary_bubble",
            "island_secondary_bubble_side",
            "island_secondary_bubble_side_title_picker",
            "island_secondary_bubbles_count",
            "island_move_live_activities",
            "island_live_order_picker",
        ).associateWith { ISLAND_SECONDARY_BUBBLES_FEATURE_ID } +
            listOf(
                "island_statusbar_replicate",
                "island_statusbar_replicate_time_side",
                "island_statusbar_replicate_theme",
                "island_statusbar_replicate_items",
                "island_statusbar_replicate_overflow",
                "island_statusbar_replicate_switch_sides",
                "island_statusbar_replicate_system_notifications",
                "island_statusbar_replicate_push_ends",
            ).associateWith { ISLAND_STATUSBAR_FEATURE_ID } +
            listOf("island_bond_edge", "island_bond_scale", "island_always_bond", "island_bond_keep_gap")
                .associateWith { ISLAND_NOTCH_FEATURE_ID }

    private val webPrefixSegments = WEB_PATH_PREFIX.split('/')

    fun slug(featureId: String): String = slugOverrides[featureId] ?: normalize(featureId)

    fun tabSlug(tab: DIYTabs): String = normalize(tab.name)

    private fun normalize(value: String): String =
        value
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')

    fun build(
        featureId: String,
        settingKey: String? = null,
    ): String =
        if (featureId == AppSettingsRegistry.FEATURE_KEY) {
            build(DeepLinkTarget.Settings(settingKey))
        } else if (DIYTabs.entries.any { "tab_" + it.name.lowercase() == featureId }) {
            build(DIYTabs.entries.first { "tab_" + it.name.lowercase() == featureId })
        } else {
            webUrl(listOf(slug(featureId)) + settingKey?.split('/')?.filter { it.isNotEmpty() }.orEmpty())
        }

    fun build(tab: DIYTabs): String = webUrl(listOf(TAB_SEGMENT, tabSlug(tab)))

    fun build(target: DeepLinkTarget): String =
        when (target) {
            is DeepLinkTarget.Feature -> build(target.featureId, target.settingKey)
            is DeepLinkTarget.Tab -> build(target.tab)
            is DeepLinkTarget.Settings -> webUrl(listOfNotNull(SETTINGS_SEGMENT, target.key))
            is DeepLinkTarget.Mode -> webUrl(listOf(MODES_SEGMENT, target.modeId ?: NEW_SEGMENT))
            is DeepLinkTarget.Automation ->
                webUrl(
                    when {
                        target.automationId != null -> listOf(AUTOMATIONS_SEGMENT, target.automationId)
                        target.type != null -> listOf(AUTOMATIONS_SEGMENT, NEW_SEGMENT, normalize(target.type.name))
                        else -> listOf(AUTOMATIONS_SEGMENT)
                    },
                )
            is DeepLinkTarget.Config -> webUrl(listOf(CONFIG_SEGMENT, target.configId))
        }

    fun parse(uri: Uri): DeepLinkTarget? {
        val segments =
            when (uri.scheme?.lowercase()) {
                SCHEME -> listOfNotNull(uri.host) + uri.pathSegments
                "http", "https" -> listOfNotNull(uri.host?.lowercase()?.removePrefix("www.")) + uri.pathSegments
                else -> return null
            }
        return parseSegments(segments)
    }

    fun parseSegments(segments: List<String>): DeepLinkTarget? {
        val path =
            when {
                segments.firstOrNull() == HOST -> segments.drop(1)
                segments.firstOrNull() == WEB_HOST && segments.drop(1).take(webPrefixSegments.size) == webPrefixSegments ->
                    segments.drop(1 + webPrefixSegments.size)
                else -> return null
            }.filter { it.isNotBlank() }

        val first = path.firstOrNull() ?: return DeepLinkTarget.Tab(DIYTabs.ESSENTIALS)
        val second = path.getOrNull(1)

        when (first.lowercase()) {
            TAB_SEGMENT -> {
                val tab = DIYTabs.entries.find { tabSlug(it) == normalize(second.orEmpty()) } ?: return null
                return DeepLinkTarget.Tab(tab)
            }
            SETTINGS_SEGMENT -> return DeepLinkTarget.Settings(second)
            MODES_SEGMENT ->
                return when {
                    second == null -> DeepLinkTarget.Tab(DIYTabs.MODES)
                    second.equals(NEW_SEGMENT, ignoreCase = true) -> DeepLinkTarget.Mode()
                    else -> DeepLinkTarget.Mode(second)
                }
            AUTOMATIONS_SEGMENT ->
                return when {
                    second == null -> DeepLinkTarget.Tab(DIYTabs.DIY)
                    second.equals(NEW_SEGMENT, ignoreCase = true) -> {
                        val type = DiyAutomation.Type.entries.find { normalize(it.name) == normalize(path.getOrNull(2).orEmpty()) }
                        if (type == null) DeepLinkTarget.Tab(DIYTabs.DIY) else DeepLinkTarget.Automation(type = type)
                    }
                    else -> DeepLinkTarget.Automation(automationId = second)
                }
            CONFIG_SEGMENT -> return second?.takeIf(ConfigGallery::isValidId)?.let { DeepLinkTarget.Config(it) }
        }

        val featureId = findFeatureId(first) ?: return null
        val moved = second?.takeIf { featureId == ISLAND_PLACEMENT_FEATURE_ID }?.let(movedFromPlacement::get)
        return DeepLinkTarget.Feature(moved ?: featureId, path.drop(1).joinToString("/").ifEmpty { null })
    }

    fun findFeatureId(segment: String): String? {
        val features = FeatureRegistry.ALL_FEATURES
        features.firstOrNull { it.id == segment }?.let { return it.id }
        val wanted = normalize(segment)
        legacySlugs[wanted]?.let { return it }
        return features.firstOrNull { slug(it.id) == wanted }?.id
    }

    private fun webUrl(segments: List<String>): String =
        buildString {
            append("https://").append(WEB_HOST).append('/').append(WEB_PATH_PREFIX)
            segments.forEach { append('/').append(encodeSegment(it)) }
        }

    private fun encodeSegment(value: String): String =
        buildString {
            value.toByteArray(Charsets.UTF_8).forEach { byte ->
                val code = byte.toInt() and 0xFF
                val char = code.toChar()
                if (code < 0x80 && (char.isLetterOrDigit() || char in "-._~")) {
                    append(char)
                } else {
                    append('%').append("%02X".format(code))
                }
            }
        }
}
