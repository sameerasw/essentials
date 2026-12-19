package com.sameerasw.essentials.services.handlers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VivoDockBoundsCalculatorTest {
    @Test
    fun emptyItemsReturnsNull() {
        assertNull(VivoDockBoundsCalculator.compute(emptyList(), null, null, null))
    }

    @Test
    fun fiveIconsWithFolderAndQsbExpandsClippedLeftAndTightensToFolderIcon() {
        val items =
            listOf(
                DockRect(97, 1977, 287, 2258), // Phone (clipped left edge: width 190 vs 253)
                DockRect(224, 1977, 477, 2258),
                DockRect(414, 1977, 667, 2258),
                DockRect(604, 1977, 857, 2258),
                DockRect(794, 1977, 1047, 2258),
            )
        val folderIcon = DockRect(466, 1993, 615, 2142)

        val result = VivoDockBoundsCalculator.compute(items, folderIcon, null, qsbWidgetTop = 2167)

        assertEquals(DockRect(86, 1993, 995, 2142), result)
    }

    @Test
    fun threeIconsWithoutFolderUsesWorkspaceFolderSize() {
        val items =
            listOf(
                DockRect(105, 2117, 358, 2392),
                DockRect(413, 2117, 666, 2392),
                DockRect(721, 2117, 974, 2392),
            )

        val result = VivoDockBoundsCalculator.compute(items, null, fallbackIconSize = 149, qsbWidgetTop = null)

        assertEquals(DockRect(157, 2132, 922, 2281), result)
    }

    @Test
    fun threeIconsWithoutFolderAndWithQsbExcludesSearchBar() {
        val items =
            listOf(
                DockRect(105, 1977, 358, 2258),
                DockRect(413, 1977, 666, 2258),
                DockRect(721, 1977, 974, 2258),
            )

        val result = VivoDockBoundsCalculator.compute(items, null, fallbackIconSize = 149, qsbWidgetTop = 2167)

        assertEquals(DockRect(157, 1992, 922, 2141), result)
    }

    @Test
    fun tallCellsWithoutAnyWorkspaceFolderFallBackToWidthRatio() {
        val items =
            listOf(
                DockRect(105, 2117, 358, 2392),
                DockRect(413, 2117, 666, 2392),
                DockRect(721, 2117, 974, 2392),
            )

        val result = VivoDockBoundsCalculator.compute(items, null, fallbackIconSize = null, qsbWidgetTop = null)

        assertEquals(DockRect(157, 2132, 922, 2281), result)
    }

    @Test
    fun clippedRightEdgeIsExpandedByMedianWidth() {
        val items =
            listOf(
                DockRect(33, 1977, 286, 2258),
                DockRect(223, 1977, 476, 2258),
                DockRect(413, 1977, 603, 2258), // clipped right edge: width 190 vs 253
            )

        val result = VivoDockBoundsCalculator.compute(items, null, fallbackIconSize = 149, qsbWidgetTop = null)

        assertEquals(DockRect(85, 1992, 614, 2141), result)
    }

    @Test
    fun singleIconWithSquareCellStaysUnchanged() {
        val items = listOf(DockRect(414, 1990, 667, 2243))

        val result = VivoDockBoundsCalculator.compute(items, null, fallbackIconSize = null, qsbWidgetTop = null)

        assertEquals(DockRect(414, 1990, 667, 2243), result)
    }
}
