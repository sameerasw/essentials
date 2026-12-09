package com.sameerasw.essentials.island.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import com.sameerasw.essentials.island.model.IslandAttachment
import com.sameerasw.island.sdk.IslandAnchor
import kotlin.math.roundToInt

@Composable
fun IslandAttachmentSlot(
    attachment: IslandAttachment?,
    shown: Boolean,
    presence: () -> Float,
    widthPx: Int,
    centerX: () -> Float,
    top: () -> Float,
    collapse: () -> Float,
    outlineColor: Color?,
    outlineThickness: Dp,
    onSizeChanged: (IntSize) -> Unit,
    glow: Color,
    spec: IslandLayoutSpec,
    active: Boolean,
    positionMs: (() -> Long)?,
) {
    val last = remember { arrayOfNulls<IslandAttachment>(1) }
    if (attachment != null) last[0] = attachment
    val current = last[0] ?: return
    val latestPresence by rememberUpdatedState(presence)
    val latestCollapse by rememberUpdatedState(collapse)
    val gone by remember { derivedStateOf { latestPresence() <= 0.001f } }
    if (gone && !shown) return
    val playerSource = remember(shown, active, current, positionMs) {
        if (shown && active && current.anchor == IslandAnchor.MEDIA) {
            MovingGlowSource(current.beat?.takeIf { positionMs != null }, positionMs, current.movingLights)
        } else {
            null
        }
    }
    DisposableEffect(playerSource) {
        MovingGlowLink.player = playerSource
        onDispose { if (MovingGlowLink.player === playerSource) MovingGlowLink.player = null }
    }
    fun seam(): Float = latestPresence().coerceIn(0f, 1f)
    fun visible(): Float = (seam() * 1.6f).coerceIn(0f, 1f) * (1f - latestCollapse() * 2f).coerceIn(0f, 1f)
    var heightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val corner = spec.expandedCorner
    val cornerPx = with(density) { corner.toPx() }
    val seamCornerPx = with(density) { IslandAttachment.SEAM_CORNER.toPx() }
    val minHeightPx = (cornerPx + seamCornerPx).roundToInt()
    fun topCornerPx(): Float = cornerPx + (minOf(seamCornerPx, cornerPx) - cornerPx) * seam()
    val outlineShape = RoundedCornerShape(
        topStart = IslandAttachment.SEAM_CORNER,
        topEnd = IslandAttachment.SEAM_CORNER,
        bottomEnd = corner,
        bottomStart = corner,
    )
    val settled by remember { derivedStateOf { latestPresence() > 0.99f && latestCollapse() <= 0.02f } }
    fun growY(): Float = 0.55f + 0.45f * latestPresence()
    fun growX(): Float = 0.94f + 0.06f * latestPresence()
    Box(Modifier.fillMaxSize()) {
        if (spec.backdropBlur) {
            val blurRadiusPx = with(density) { spec.backdropBlurRadius.toPx() }
            IslandBackdropBlur(
                {
                    val v = visible()
                    val cx = centerX()
                    val y = top()
                    val w = widthPx * growX()
                    val h = heightPx * growY()
                    IslandVisualFrame(
                        bounds = Rect(cx - w / 2f, y, cx + w / 2f, y + h),
                        cornerRadius = topCornerPx(),
                        alpha = if (heightPx > 0) v else 0f,
                        pulse = 0f,
                        cameraCenter = Offset.Zero,
                        cameraRadius = 0f,
                        bottomCornerRadius = cornerPx,
                    )
                },
                blurRadiusPx,
                Modifier.matchParentSize(),
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .layout { measurable, constraints ->
                    val p = measurable.measure(Constraints(minWidth = widthPx, maxWidth = widthPx, minHeight = minHeightPx))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        p.placeWithLayer((centerX() - p.width / 2f).roundToInt(), top().roundToInt()) {
                            alpha = visible()
                            scaleX = growX()
                            scaleY = growY()
                            transformOrigin = TransformOrigin(0.5f, 0f)
                            val t = topCornerPx()
                            shape = RoundedCornerShape(t, t, cornerPx, cornerPx)
                            clip = true
                        }
                    }
                }
                .onSizeChanged {
                    heightPx = it.height
                    onSizeChanged(it)
                }
                .islandOutline(outlineColor, outlineThickness, outlineShape),
        ) {
            IslandAttachmentSurface(
                accent = glow,
                corner = corner,
                topCorner = { topCornerPx() },
                spec = spec,
                active = active,
                lights = current.movingLights,
                beat = current.beat?.takeIf { positionMs != null },
                positionMs = positionMs,
                modifier = Modifier.matchParentSize(),
            )
            current.content(widthPx, settled, cornerPx)
        }
    }
}
