package com.sameerasw.essentials.domain

import com.sameerasw.essentials.BuildConfig
import com.sameerasw.essentials.domain.model.ReleaseAssets
import com.sameerasw.essentials.domain.registry.FeatureRegistry
import com.sameerasw.essentials.domain.registry.WhatsNewRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlavorTest {
    @Test
    fun islandPagesFollowTheFlavor() {
        val pages = FeatureRegistry.ALL_FEATURES.filter { FeatureRegistry.isIslandPage(it.id) }
        if (BuildConfig.BUILT_IN_ISLAND) {
            assertTrue(pages.size > 2 && pages.none { it.isInIslandApp })
        } else {
            assertEquals(setOf("Island", "Duo"), pages.map { it.id }.toSet())
            assertTrue(pages.all { it.isInIslandApp && it.parentFeatureId == "Display" })
        }
        assertEquals(BuildConfig.BUILT_IN_ISLAND, WhatsNewRegistry.releases.values.flatten().any { FeatureRegistry.isIslandPage(it.featureId) })
    }

    @Test
    fun fullKeepsTheNameThatInstalledVersionsLookFor() {
        assertEquals(BuildConfig.BUILT_IN_ISLAND, BuildConfig.UPDATE_ASSET == ReleaseAssets.DEFAULT)
        assertTrue(BuildConfig.UPDATE_ASSET.endsWith(".apk"))
    }
}
