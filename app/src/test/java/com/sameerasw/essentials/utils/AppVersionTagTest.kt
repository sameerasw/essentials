package com.sameerasw.essentials.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTagTest {
    @Test
    fun isNewerTag_ignoresPrefixAndBuildSuffix() {
        assertFalse(AppVersion.isNewerTag("1.1.57", "android-1.1.57-51"))
        assertTrue(AppVersion.isNewerTag("1.1.56", "android-1.1.57-51"))
        assertFalse(AppVersion.isNewerTag("1.2.0", "v1.2.0-release"))
    }

    @Test
    fun isNewerTag_ranksPreReleaseBelowRelease() {
        assertTrue(AppVersion.isNewerTag("1.2.0-beta.1", "v1.2.0"))
        assertFalse(AppVersion.isNewerTag("1.2.0", "v1.2.0-rc1"))
        assertTrue(AppVersion.isNewerTag("1.2.0-beta1", "1.2.0-beta2"))
    }
}
