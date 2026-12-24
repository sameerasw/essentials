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
        assertEquals(BuildConfig.BUILT_IN_ISLAND, FeatureRegistry.ALL_FEATURES.any { FeatureRegistry.isIslandPage(it.id) })
        assertEquals(BuildConfig.BUILT_IN_ISLAND, WhatsNewRegistry.releases.values.flatten().any { FeatureRegistry.isIslandPage(it.featureId) })
    }

    @Test
    fun fullKeepsTheNameThatInstalledVersionsLookFor() {
        assertEquals(BuildConfig.BUILT_IN_ISLAND, BuildConfig.UPDATE_ASSET == ReleaseAssets.DEFAULT)
        assertTrue(BuildConfig.UPDATE_ASSET.endsWith(".apk"))
    }
}
