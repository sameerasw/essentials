package com.sameerasw.essentials.island.plugins.brief.search

import org.junit.Assert.assertEquals
import org.junit.Test

class BriefAppMatchTest {
    private val labels = listOf("Chrome", "Google Settings", "Messages", "Settings", "Sesame", "Phone")

    @Test
    fun ranksPrefixThenWordThenContainsAndCapsAtThree() {
        assertEquals(listOf(3, 4, 1), matchApps(labels, "se"))
        assertEquals(listOf(2, 0, 4), matchApps(labels, "ME"))
        assertEquals(emptyList<Int>(), matchApps(labels, "  "))
        assertEquals(listOf(5), matchApps(labels, "pho"))
    }
}
