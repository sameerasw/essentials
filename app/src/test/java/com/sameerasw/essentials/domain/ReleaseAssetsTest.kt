package com.sameerasw.essentials.domain

import com.sameerasw.essentials.domain.model.ReleaseAssets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseAssetsTest {
    private val full = "app-release.apk"
    private val lite = "app-lite-release.apk"

    @Test
    fun eachFlavorGetsItsOwnApk() {
        assertEquals(full, ReleaseAssets.pick(listOf(lite, full), full))
        assertEquals(lite, ReleaseAssets.pick(listOf(full, lite), lite))
    }

    @Test
    fun aMissingApkIsNotReplacedByTheOtherFlavor() {
        assertNull(ReleaseAssets.pick(listOf(full, "mapping.txt"), lite))
        assertNull(ReleaseAssets.pick(listOf(lite), full))
        assertEquals("essentials.apk", ReleaseAssets.pick(listOf(lite, "essentials.apk"), full))
    }
}
