package com.sameerasw.essentials.island.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import com.sameerasw.essentials.island.model.IslandShade

private const val COMMIT = 0.3f
private const val FLING_VELOCITY = -2500f

// Scrolling past the end of the list scrubs the same collapse as the back gesture
internal class ShadeOverscroll(private val distancePx: Float) : NestedScrollConnection {
    private var pulled = 0f

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (pulled <= 0f || available.y <= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
        val used = minOf(available.y, pulled)
        update(pulled - used)
        return Offset(0f, used)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (available.y >= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
        update(pulled - available.y)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (pulled <= 0f) return Velocity.Zero
        release(available.y)
        return available
    }

    // For drags the list leaves alone, such as when it is too short to scroll
    fun drag(deltaY: Float) {
        if (pulled > 0f || deltaY < 0f) update((pulled - deltaY).coerceAtLeast(0f))
    }

    fun release(velocityY: Float) {
        if (pulled <= 0f) return
        if (pulled / distancePx >= COMMIT || velocityY < FLING_VELOCITY) IslandShade.close()
        pulled = 0f
        IslandShade.backGesture = null
    }

    private fun update(value: Float) {
        pulled = value
        IslandShade.backGesture = if (value > 0f) (value / distancePx).coerceAtMost(1f) else null
    }
}
