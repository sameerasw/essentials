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
import com.sameerasw.essentials.domain.registry.FeatureRegistry

sealed interface DeepLinkTarget {
    data class Feature(
        val featureId: String,
        val settingKey: String? = null,
    ) : DeepLinkTarget

    data class Tab(
        val tab: DIYTabs,
    ) : DeepLinkTarget
}

object DeepLinks {
    const val SCHEME = "essentials"
    const val HOST = "open"
    const val WEB_HOST = "sameerasw.com"
    const val WEB_PATH_PREFIX = "essentials/open"
    const val EXTRA_URI = "deep_link_uri"
    const val TAB_SEGMENT = "tab"

    // Feature id -> slug, for ids that would otherwise collide
    val slugOverrides: Map<String, String> =
        mapOf(
            "Power and Battery" to "power-saving",
        )

    // Old slug -> current feature id, so shared links survive a feature rename
    val legacySlugs: Map<String, String> = emptyMap()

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
    ): String = webUrl(listOfNotNull(slug(featureId), settingKey))

    fun build(tab: DIYTabs): String = webUrl(listOf(TAB_SEGMENT, tabSlug(tab)))

    fun build(target: DeepLinkTarget): String =
        when (target) {
            is DeepLinkTarget.Feature -> build(target.featureId, target.settingKey)
            is DeepLinkTarget.Tab -> build(target.tab)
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

        if (first.equals(TAB_SEGMENT, ignoreCase = true)) {
            val tab = DIYTabs.entries.find { tabSlug(it) == normalize(second.orEmpty()) } ?: return null
            return DeepLinkTarget.Tab(tab)
        }

        val featureId = findFeatureId(first) ?: return null
        return DeepLinkTarget.Feature(featureId, second)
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
