package com.sameerasw.essentials.island.ui

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.island.model.IslandBeat

@Composable
internal fun IslandAttachmentSurface(
    accent: Color,
    corner: Dp,
    topCorner: () -> Float,
    spec: IslandLayoutSpec,
    active: Boolean,
    lights: Boolean,
    beat: IslandBeat?,
    positionMs: (() -> Long)?,
    modifier: Modifier = Modifier,
) {
    val accentState = rememberUpdatedState(accent)
    val beatState = rememberUpdatedState(beat)
    val positionState = rememberUpdatedState(positionMs)
    val lightsState = rememberUpdatedState(lights)
    val powerSave = rememberPowerSaveMode()
    val animate = active && !powerSave && spec.glowIntensity > 0f && (lights || beat != null)
    val animateState = rememberUpdatedState(animate)
    val clock = rememberMovingGlowClock(animate)
    val rimPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE } }
    val rimPath = remember { android.graphics.Path() }
    val hsv = remember { FloatArray(3) }
    Box(
        modifier
            .drawWithCache {
                val w = size.width
                val h = size.height
                val cornerPx = corner.toPx().coerceAtMost(minOf(w, h) / 2f)
                val body = if (spec.transparency) {
                    fun a(base: Int) = (255 - (255 - base) * spec.transparencyIntensity).toInt()
                        .coerceIn(0, 255) / 255f
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = a(0x80)),
                        0.45f to Color.Black.copy(alpha = a(0xCC)),
                        1f to Color.Black.copy(alpha = a(0xF2)),
                    )
                } else {
                    Brush.verticalGradient(listOf(Color.Black, Color.Black))
                }
                val rimWidth = 2.dp.toPx()
                rimPaint.strokeWidth = rimWidth
                rimPaint.maskFilter = BlurMaskFilter(3.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                onDrawBehind {
                    if (w <= 0f || h <= 0f) return@onDrawBehind
                    drawRect(body)
                    val color = accentState.value
                    val tame = if (color.luminance() > 0.8f) 0.4f else 1f
                    val strength = (spec.glowIntensity * tame).coerceIn(0f, 1.5f)
                    if (strength <= 0f) return@onDrawBehind
                    val frame = movingGlowFrame(clock.value, beatState.value, positionState.value, animateState.value)
                    drawMovingGlow(
                        area = Rect(0f, 0f, w, h),
                        color = color,
                        strength = strength,
                        glowSize = spec.glowSize,
                        frame = frame,
                        lights = lightsState.value,
                        fromBottom = false,
                        hsv = hsv,
                    )
                    if (spec.glowRim) {
                        rimPaint.shader = android.graphics.LinearGradient(
                            0f, 0f, 0f, h * 0.6f,
                            color.copy(alpha = ((if (frame.onBeat) 0.45f + 0.45f * frame.pulse else 0.7f) * strength).coerceAtMost(1f)).toArgb(),
                            0,
                            android.graphics.Shader.TileMode.CLAMP,
                        )
                        val inset = rimWidth / 2f
                        val rimCorner = (cornerPx - inset).coerceAtLeast(0f)
                        val rimTop = (topCorner().coerceAtMost(minOf(w, h) / 2f) - inset).coerceAtLeast(0f)
                        rimPath.rewind()
                        rimPath.addRoundRect(
                            inset, inset, w - inset, h - inset,
                            floatArrayOf(rimTop, rimTop, rimTop, rimTop, rimCorner, rimCorner, rimCorner, rimCorner),
                            android.graphics.Path.Direction.CW,
                        )
                        drawContext.canvas.nativeCanvas.drawPath(rimPath, rimPaint)
                    }
                }
            },
    )
}
