package com.sameerasw.essentials.island.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

@Stable
internal class IslandMotionBlur {
    val content = Animatable(0f)
    val outgoing = Animatable(0f)
    private var speed by mutableFloatStateOf(0f)

    private val contentCache = BlurCache()
    private val outgoingCache = BlurCache()
    private val surfaceCache = BlurCache()

    fun contentEffect(density: Density): BlurEffect? =
        contentCache.of(with(density) { (CONTENT_DP * content.value + SPEED_CONTENT_DP * speed).dp.toPx() })

    fun outgoingEffect(density: Density): BlurEffect? =
        outgoingCache.of(with(density) { (CONTENT_DP * outgoing.value).dp.toPx() })

    fun surfaceEffect(density: Density): BlurEffect? =
        surfaceCache.of(with(density) { (SPEED_SURFACE_DP * speed).dp.toPx() })

    suspend fun reset() {
        speed = 0f
        content.snapTo(0f)
        outgoing.snapTo(0f)
    }

    // Blurs with how fast the surface resizes, until it comes to rest
    suspend fun followResize(target: IntSize, density: Density, size: () -> IntSize) {
        try {
            var last = size()
            val distance = (abs(target.width - last.width) + abs(target.height - last.height)) / density.density
            if (last == IntSize.Zero || distance < MIN_DISTANCE_DP) return
            val start = withFrameNanos { it }
            var lastFrame = start
            var resting = false
            while (!resting) {
                resting = withFrameNanos { now ->
                    val seconds = ((now - lastFrame) / 1_000_000_000f).coerceAtLeast(0.001f)
                    val current = size()
                    val moved = (abs(current.width - last.width) + abs(current.height - last.height)) / density.density
                    speed = speed * 0.55f + (moved / seconds / FULL_SPEED).coerceIn(0f, 1f) * 0.45f
                    last = current
                    lastFrame = now
                    now - start > SETTLE_NANOS && speed < 0.02f
                }
            }
        } finally {
            speed = 0f
        }
    }

    private class BlurCache {
        private var radius = 0f
        private var effect: BlurEffect? = null

        fun of(px: Float): BlurEffect? {
            if (px <= MIN_RADIUS_PX) return null
            val rounded = (px * 2f).roundToInt() / 2f
            if (rounded != radius || effect == null) {
                radius = rounded
                effect = BlurEffect(rounded, rounded, TileMode.Decal)
            }
            return effect
        }
    }

    private companion object {
        const val CONTENT_DP = 16f
        const val SPEED_CONTENT_DP = 3.5f
        const val SPEED_SURFACE_DP = 1f
        const val FULL_SPEED = 1200f
        const val MIN_DISTANCE_DP = 24f
        const val MIN_RADIUS_PX = 0.5f
        const val SETTLE_NANOS = 150_000_000L
    }
}
