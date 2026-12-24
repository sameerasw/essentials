package com.sameerasw.essentials.domain.deeplink

import com.sameerasw.essentials.BuildConfig
import com.sameerasw.essentials.domain.DIYTabs
import com.sameerasw.essentials.domain.diy.Automation
import com.sameerasw.essentials.domain.registry.AppSettingsRegistry
import com.sameerasw.essentials.domain.registry.FeatureRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class DeepLinksTest {
    private val features = FeatureRegistry.ALL_FEATURES

    @Test
    fun featureSlugsAreUniqueAndNotReserved() {
        val collisions =
            features
                .groupBy { DeepLinks.slug(it.id) }
                .filterValues { it.size > 1 }
                .mapValues { (_, list) -> list.map { it.id } }
        assertTrue("Slug collisions, add an entry to DeepLinks.slugOverrides: $collisions", collisions.isEmpty())
        features.forEach {
            val slug = DeepLinks.slug(it.id)
            assertTrue("Empty slug for ${it.id}", slug.isNotBlank())
            assertTrue("${it.id} uses the reserved slug '$slug'", slug !in DeepLinks.reservedSegments)
        }
    }

    @Test
    fun everyFeatureAndSettingRoundTrips() {
        features.forEach { feature ->
            val slug = DeepLinks.slug(feature.id)
            assertEquals(
                DeepLinkTarget.Feature(feature.id),
                DeepLinks.parseSegments(listOf(DeepLinks.HOST, slug)),
            )
            assertEquals(
                DeepLinkTarget.Feature(feature.id),
                DeepLinks.parseSegments(listOf(DeepLinks.WEB_HOST) + DeepLinks.WEB_PATH_PREFIX.split('/') + slug),
            )
            feature.searchableSettings.forEach { setting ->
                assertEquals(
                    DeepLinkTarget.Feature(feature.id, setting.targetSettingHighlightKey),
                    DeepLinks.parseSegments(listOf(DeepLinks.HOST, slug, setting.targetSettingHighlightKey)),
                )
            }
        }
    }

    @Test
    fun settingKeysAreUniqueWithinAFeature() {
        features.forEach { feature ->
            val entries = feature.searchableSettings.map { it.title to it.targetSettingHighlightKey }
            assertEquals("Duplicate search entries in ${feature.id}", entries.size, entries.toSet().size)
        }
    }

    @Test
    fun aliasesPointAtRealFeatures() {
        val ids = features.map { it.id }.toSet()
        (DeepLinks.legacySlugs.values + DeepLinks.slugOverrides.keys).forEach {
            assertTrue("Unknown feature id '$it'", it in ids)
        }
    }

    @Test
    fun oldPlacementLinksOpenTheNewPages() {
        assumeTrue(BuildConfig.BUILT_IN_ISLAND)
        fun open(key: String) = DeepLinks.parseSegments(listOf(DeepLinks.HOST, "island-placement", key))
        assertEquals(DeepLinkTarget.Feature("Island secondary bubbles", "island_move_live_activities"), open("island_move_live_activities"))
        assertEquals(DeepLinkTarget.Feature("Island notch", "island_always_bond"), open("island_always_bond"))
        assertEquals(DeepLinkTarget.Feature("Island placement", "island_keep_on_landscape"), open("island_keep_on_landscape"))
    }

    @Test
    fun tabsRoundTrip() {
        DIYTabs.entries.forEach { tab ->
            assertEquals(
                DeepLinkTarget.Tab(tab),
                DeepLinks.parseSegments(listOf(DeepLinks.HOST, DeepLinks.TAB_SEGMENT, DeepLinks.tabSlug(tab))),
            )
        }
    }

    @Test
    fun appSettingsRoundTrip() {
        val keys = AppSettingsRegistry.ALL.map { it.key }
        assertEquals("Duplicate app setting keys", keys.size, keys.toSet().size)
        assertEquals(DeepLinkTarget.Settings(), DeepLinks.parseSegments(listOf(DeepLinks.HOST, DeepLinks.SETTINGS_SEGMENT)))
        keys.forEach { key ->
            assertEquals(
                DeepLinkTarget.Settings(key),
                DeepLinks.parseSegments(listOf(DeepLinks.HOST, DeepLinks.SETTINGS_SEGMENT, key)),
            )
            assertEquals(
                "https://sameerasw.com/essentials/open/settings/$key",
                DeepLinks.build(AppSettingsRegistry.FEATURE_KEY, key),
            )
        }
    }

    @Test
    fun modeLinks() {
        assertEquals(DeepLinkTarget.Tab(DIYTabs.MODES), DeepLinks.parseSegments(listOf(DeepLinks.HOST, "modes")))
        assertEquals(DeepLinkTarget.Mode(), DeepLinks.parseSegments(listOf(DeepLinks.HOST, "modes", "new")))
        assertEquals(DeepLinkTarget.Mode("abc-123"), DeepLinks.parseSegments(listOf(DeepLinks.HOST, "modes", "abc-123")))
        assertEquals("https://sameerasw.com/essentials/open/modes/new", DeepLinks.build(DeepLinkTarget.Mode()))
        assertEquals("https://sameerasw.com/essentials/open/modes/abc-123", DeepLinks.build(DeepLinkTarget.Mode("abc-123")))
    }

    @Test
    fun automationLinks() {
        assertEquals(DeepLinkTarget.Tab(DIYTabs.DIY), DeepLinks.parseSegments(listOf(DeepLinks.HOST, "automations")))
        assertEquals(DeepLinkTarget.Tab(DIYTabs.DIY), DeepLinks.parseSegments(listOf(DeepLinks.HOST, "automations", "new", "nope")))
        assertEquals(
            DeepLinkTarget.Automation(automationId = "abc-123"),
            DeepLinks.parseSegments(listOf(DeepLinks.HOST, "automations", "abc-123")),
        )
        Automation.Type.entries.forEach { type ->
            val target = DeepLinkTarget.Automation(type = type)
            val url = DeepLinks.build(target)
            assertEquals(target, DeepLinks.parseSegments(listOf(DeepLinks.HOST) + url.substringAfter("/essentials/open/").split('/')))
        }
    }

    @Test
    fun configLinks() {
        val url = "https://sameerasw.com/essentials/open/config/calm-island-12"
        assertEquals(url, DeepLinks.build(DeepLinkTarget.Config("calm-island-12")))
        assertEquals(
            DeepLinkTarget.Config("calm-island-12"),
            DeepLinks.parseSegments(listOf(DeepLinks.HOST, "config", "calm-island-12")),
        )
        listOf("", "..", "../data", "a/b", "A", "a.json", "a?b", "a--b", "a".repeat(65)).forEach {
            assertNull(it, DeepLinks.parseSegments(listOf(DeepLinks.HOST, "config", it)))
        }
    }

    @Test
    fun unknownLinksAreRejected() {
        assertNull(DeepLinks.parseSegments(listOf(DeepLinks.HOST, "definitely-not-a-feature")))
        assertNull(DeepLinks.parseSegments(listOf(DeepLinks.HOST, DeepLinks.TAB_SEGMENT, "nope")))
        assertNull(DeepLinks.parseSegments(listOf("elsewhere", "statusbar-icons")))
        assertNull(DeepLinks.parseSegments(listOf(DeepLinks.WEB_HOST, "other", "statusbar-icons")))
    }

    @Test
    fun buildsShareableUrls() {
        assertEquals(
            "https://sameerasw.com/essentials/open/statusbar-icons/hide_clock",
            DeepLinks.build("Statusbar icons", "hide_clock"),
        )
        assertEquals("https://sameerasw.com/essentials/open/tab/your-android", DeepLinks.build(DIYTabs.YOUR_ANDROID))
        assertEquals(
            "https://sameerasw.com/essentials/open/statusbar-icons/Network%20download%20rate",
            DeepLinks.build("Statusbar icons", "Network download rate"),
        )
    }

    @Test
    fun writesDeepLinkReference() {
        assumeTrue(BuildConfig.BUILT_IN_ISLAND)
        val docs = File("../docs")
        if (!docs.isDirectory) return
        val text =
            buildString {
                appendLine("# Deep links")
                appendLine()
                appendLine("Generated by `DeepLinksTest`. Do not edit by hand.")
                appendLine()
                appendLine("Every link also works as `essentials://open/...` in place of `https://sameerasw.com/essentials/open/...`.")
                appendLine()
                appendLine("## Tabs")
                appendLine()
                DIYTabs.entries.forEach { appendLine("- `${DeepLinks.build(it)}`") }
                appendLine()
                appendLine("## App settings")
                appendLine()
                AppSettingsRegistry.ALL.forEach { appendLine("- `${DeepLinks.build(DeepLinkTarget.Settings(it.key))}`") }
                appendLine()
                appendLine("## Modes and automations")
                appendLine()
                appendLine("- `${DeepLinks.build(DeepLinkTarget.Mode())}` creates a new mode")
                appendLine("- `https://sameerasw.com/essentials/open/modes/<mode-id>` opens a mode on this device")
                Automation.Type.entries.forEach {
                    appendLine("- `${DeepLinks.build(DeepLinkTarget.Automation(type = it))}` creates a new ${it.name.lowercase()} automation")
                }
                appendLine("- `https://sameerasw.com/essentials/open/automations/<automation-id>` opens an automation on this device")
                appendLine()
                appendLine("## Shared configs")
                appendLine()
                appendLine("- `https://sameerasw.com/essentials/open/config/<config-id>` imports a config from the gallery")
                appendLine()
                appendLine("## Features")
                features.sortedBy { DeepLinks.slug(it.id) }.forEach { feature ->
                    appendLine()
                    appendLine("### ${feature.id}")
                    appendLine()
                    appendLine("- `${DeepLinks.build(feature.id)}`")
                    feature.searchableSettings.map { it.targetSettingHighlightKey }.distinct().forEach {
                        appendLine("- `${DeepLinks.build(feature.id, it)}`")
                    }
                }
            }
        File(docs, "DEEP_LINKS.md").writeText(text)
    }
}
