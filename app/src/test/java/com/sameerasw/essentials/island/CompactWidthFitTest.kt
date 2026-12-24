package com.sameerasw.essentials.island

import com.sameerasw.essentials.island.state.CompactWidthFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CompactWidthFitTest {
    private val fit = CompactWidthFit(leftRoom = 330, rightRoom = 200, cell = 72, spacing = 12, inset = 16, bubbleHeight = 108f, mirrored = true)

    private fun measure(before: List<String>, after: List<String>, leftHub: Float = 0f, rightHub: Float = 0f) =
        fit.measure(before, after, leftHub, rightHub) { if (it == "time") 90 else null }

    @Test fun wideBubbleDoesNotCrowdTheOtherSide() =
        assertEquals(330, measure(listOf("time"), emptyList(), leftHub = 1.85f, rightHub = 2.3f))

    @Test fun cellsBesideTheWideBubbleRunOut() =
        assertNull(measure(emptyList(), listOf("time"), leftHub = 1.85f, rightHub = 2.3f))

    @Test fun unmeasuredCellsUseTheDefaultWidth() = assertEquals(100, measure(listOf("battery"), emptyList()))

    @Test fun balancedCellsShareTheTighterRoom() {
        assertNull(measure(listOf("time", "battery"), emptyList()))
        assertEquals(202, fit.copy(mirrored = false).measure(listOf("time", "battery"), emptyList(), 0f, 0f) { if (it == "time") 90 else null })
    }
}
