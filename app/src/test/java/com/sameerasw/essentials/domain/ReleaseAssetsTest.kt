package com.sameerasw.essentials.domain

import com.sameerasw.essentials.domain.model.ReleaseAssets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseAssetsTest {
    private val default = "app-release.apk"
    private val full = "app-release-full.apk"

    @Test
    fun eachFlavorGetsItsOwnApk() {
        listOf(listOf(full, default), listOf(default, full)).forEach { names ->
            assertEquals(default, ReleaseAssets.pick(names, ReleaseAssets.forFlavor(full = false)))
            assertEquals(full, ReleaseAssets.pick(names, ReleaseAssets.forFlavor(full = true)))
        }
    }

    @Test
    fun aMissingApkIsNotReplacedByTheOtherFlavor() {
        assertNull(ReleaseAssets.pick(listOf(default, "mapping.txt"), ReleaseAssets.FULL))
        assertNull(ReleaseAssets.pick(listOf(full), ReleaseAssets.DEFAULT))
        assertEquals("essentials.apk", ReleaseAssets.pick(listOf(full, "essentials.apk"), ReleaseAssets.DEFAULT))
    }

    @Test
    fun flavorsDownloadToDifferentFiles() {
        val base = "https://github.com/sameerasw/essentials/releases/download/v23.3"
        assertEquals("Essentials_23_3", ReleaseAssets.downloadName("23.3", "$base/$default"))
        assertEquals("Essentials_23_3_full", ReleaseAssets.downloadName("23.3", "$base/$full"))
    }
}
