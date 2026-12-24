package com.sameerasw.essentials.domain

import com.sameerasw.essentials.domain.model.UpdateAction
import com.sameerasw.essentials.domain.model.UpdateInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateInfoTest {
    private fun release(version: String, isNewer: Boolean = false, url: String = "https://example.com/$version.apk") =
        UpdateInfo(versionName = version, releaseNotes = "", downloadUrl = url, isUpdateAvailable = isNewer)

    @Test
    fun aNewVersionIsAnUpdateInEitherFlavor() {
        listOf(false, true).forEach { isSwitch ->
            val offer = UpdateInfo.offer(release("23.4", isNewer = true), "23.3", isSwitch) { error("not needed") }!!
            assertEquals(UpdateAction.INSTALL, offer.action)
            assertEquals(isSwitch, offer.isFlavorSwitch)
        }
    }

    @Test
    fun theSameVersionIsAReinstall() {
        val offer = UpdateInfo.offer(release("23.3"), "23.3", isFlavorSwitch = false) { error("not needed") }!!
        assertEquals(UpdateAction.REINSTALL, offer.action)
    }

    @Test
    fun changingFlavorIsNotAnUpdate() {
        val offer = UpdateInfo.offer(release("23.3"), "23.3", isFlavorSwitch = true) { error("not needed") }!!
        assertEquals(UpdateAction.CHANGE_FLAVOR, offer.action)
        assertFalse(offer.isUpdateAvailable)
    }

    @Test
    fun anOlderReleaseIsNeverOffered() {
        listOf(false, true).forEach { isSwitch ->
            val offer = UpdateInfo.offer(release("23.2"), "23.3-beta.1", isSwitch) { release("23.3-beta.1") }!!
            assertEquals("23.3-beta.1", offer.versionName)
            val missing = UpdateInfo.offer(release("23.2"), "23.3-beta.1", isSwitch) { null }!!
            assertNull(missing.action)
            assertFalse(missing.isFlavorSwitch)
        }
    }

    @Test
    fun anUpdateWithoutAnApkStillShows() {
        val offer = UpdateInfo.offer(release("23.4", isNewer = true, url = ""), "23.3", isFlavorSwitch = false) { error("not needed") }!!
        assertTrue(offer.isUpdateAvailable)
        assertNull(offer.action)
    }
}
