package com.sameerasw.essentials.island.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.island.model.IslandShade
import androidx.compose.ui.util.lerp
import kotlin.math.abs

private val JOIN_RADIUS = 18.dp
private val STOPS = floatArrayOf(0f, 0.3f, 0.5f, 0.7f, 0.87f, 1f)

internal class ShadeWindowFrame(val bounds: Rect, val corner: Float)

internal fun shadePhase(value: Float, start: Float, end: Float): Float =
    ((value - start) / (end - start)).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

internal const val ISLAND_REACH = 0.2f
private const val GULP_SQUASH = 0.22f

internal fun islandTug(absorb: Float): Float = shadePhase(absorb, 0.2f, 0.75f) * (1f - shadePhase(absorb, 0.82f, 0.95f))

internal fun Modifier.islandSwallow(gulp: () -> Float): Modifier = graphicsLayer {
    val tug = islandTug(IslandShade.pull)
    val wobble = gulp()
    scaleX = (1f - ISLAND_REACH * 0.25f * tug) * (1f + GULP_SQUASH * wobble)
    scaleY = (1f + ISLAND_REACH * tug) * (1f - GULP_SQUASH * 0.8f * wobble)
    transformOrigin = TransformOrigin(0.5f, 0f)
}

// Concave fillets that make the window read as poured into the island's underside
internal fun DrawScope.drawLiquidJoin(window: ShadeWindowFrame, island: Rect, color: Color) {
    val bounds = window.bounds
    val flatStart = island.left + island.height * 0.3f
    val flatEnd = island.right - island.height * 0.3f
    if (bounds.top > island.bottom) return
    val y = island.bottom - 1f
    val room = bounds.bottom - island.bottom - window.corner * 0.5f
    val radius = minOf(JOIN_RADIUS.toPx(), room, bounds.left - flatStart, flatEnd - bounds.right)
    if (radius <= 0f) return
    val path = Path().apply {
        moveTo(bounds.left - radius, y)
        quadraticTo(bounds.left, y, bounds.left, y + radius)
        lineTo(bounds.left + 1f, y)
        close()
        moveTo(bounds.right + radius, y)
        quadraticTo(bounds.right, y, bounds.right, y + radius)
        lineTo(bounds.right - 1f, y)
        close()
    }
    drawPath(path, color)
}

internal fun roundedPath(bounds: Rect, corner: Float): Path =
    Path().apply { addRoundRect(RoundRect(bounds, CornerRadius(corner))) }

// Monotone cubic through the keyframes, so the motion has no kinks and never overshoots
private fun keyframes(at: Float, values: FloatArray): Float {
    val index = (STOPS.indexOfLast { it <= at }).coerceIn(0, STOPS.size - 2)
    fun slope(i: Int) = (values[i + 1] - values[i]) / (STOPS[i + 1] - STOPS[i])
    fun tangent(i: Int): Float {
        if (i == 0) return slope(0)
        if (i == STOPS.lastIndex) return slope(i - 1)
        val before = slope(i - 1)
        val after = slope(i)
        return if (before * after <= 0f) 0f else 2f * before * after / (before + after)
    }
    val span = STOPS[index + 1] - STOPS[index]
    val t = ((at - STOPS[index]) / span).coerceIn(0f, 1f)
    val t2 = t * t
    val t3 = t2 * t
    return (2 * t3 - 3 * t2 + 1) * values[index] + (t3 - 2 * t2 + t) * span * tangent(index) +
        (-2 * t3 + 3 * t2) * values[index + 1] + (t3 - t2) * span * tangent(index + 1)
}

internal fun shadeWindowFrame(window: Rect, startCorner: Float, island: Rect, absorb: Float): ShadeWindowFrame {
    val width = keyframes(
        absorb,
        floatArrayOf(window.width, window.width * 0.62f, window.width * 0.42f, island.width * 0.92f, island.width * 0.72f, island.width * 0.5f),
    )
    val top = keyframes(
        absorb,
        floatArrayOf(window.top, window.top, island.bottom - island.height * 0.15f, island.center.y, island.center.y, island.center.y),
    )
    val bottom = keyframes(
        absorb,
        floatArrayOf(
            window.bottom,
            window.top + window.height * 0.72f,
            window.top + window.height * 0.5f,
            island.bottom + island.width * 1.1f,
            island.bottom + island.height * 0.55f,
            island.center.y,
        ),
    )
    val centerX = lerp(window.center.x, island.center.x, shadePhase(absorb, 0f, 0.6f))
    val height = abs(bottom - top)
    val corner = minOf(lerp(startCorner, width * 0.4f, shadePhase(absorb, 0f, 0.7f)), width / 2f, height / 2f)
    return ShadeWindowFrame(Rect(centerX - width / 2f, top, centerX + width / 2f, maxOf(top, bottom)), corner)
}
