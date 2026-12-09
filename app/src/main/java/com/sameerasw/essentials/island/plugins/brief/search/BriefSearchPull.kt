package com.sameerasw.essentials.island.plugins.brief.search

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import com.sameerasw.essentials.R
import com.sameerasw.essentials.island.model.IslandExpandedScope
import com.sameerasw.essentials.island.ui.IslandHaptics
import com.sameerasw.essentials.island.ui.IslandMotion
import com.sameerasw.essentials.island.ui.components.IslandIcon
import com.sameerasw.essentials.island.ui.components.LocalIslandIconColor
import com.sameerasw.essentials.island.ui.components.cameraClearance
import com.sameerasw.essentials.island.ui.components.islandAccent
import com.sameerasw.essentials.island.ui.components.islandSectionBackground
import com.sameerasw.essentials.island.ui.motionTween
import com.sameerasw.essentials.utils.AmbientMusicShapeHelper
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

@Composable
internal fun PullToSearch(enabled: Boolean, scope: IslandExpandedScope, morphModifier: Modifier, leaving: Boolean, onOpen: () -> Unit, content: @Composable () -> Unit) {
    if (!enabled) {
        content()
        return
    }
    val context = LocalContext.current
    val threshold = with(LocalDensity.current) { PULL_THRESHOLD.toPx() }
    val offset = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    Box(
        propagateMinConstraints = true,
        modifier = Modifier.pointerInput(Unit) {
            awaitEachGesture {
                var crossed = false
                var step = 0
                val released = claimDrag(
                    accept = { it.y > 0f && abs(it.y) >= abs(it.x) },
                    onClaim = { scope.keepAlive() },
                ) { total ->
                    val pull = total.y.coerceAtLeast(0f)
                    coroutineScope.launch { offset.snapTo(pull) }
                    val now = (pull / threshold * PULL_HAPTIC_STEPS).toInt().coerceAtMost(PULL_HAPTIC_STEPS)
                    if (now > step && now < PULL_HAPTIC_STEPS) IslandHaptics.pullStep(context, now.toFloat() / PULL_HAPTIC_STEPS)
                    step = now
                    if ((pull > threshold) != crossed) {
                        crossed = pull > threshold
                        if (crossed) IslandHaptics.thresholdReached(context) else IslandHaptics.thresholdLeft(context)
                    }
                } ?: return@awaitEachGesture
                if (released && crossed) {
                    IslandHaptics.commit(context)
                    onOpen()
                } else {
                    coroutineScope.launch { offset.animateTo(0f, IslandMotion.release()) }
                }
            }
        },
    ) {
        content()
        Box(Modifier.matchParentSize(), contentAlignment = Alignment.TopCenter) {
            PullSearchIndicator(
                progress = { offset.value / threshold },
                morphModifier = morphModifier,
                iconHidden = leaving,
                modifier = Modifier.padding(top = scope.cameraClearance - 8.dp),
            )
        }
    }
}

@Composable
private fun PullSearchIndicator(progress: () -> Float, morphModifier: Modifier, iconHidden: Boolean, modifier: Modifier = Modifier) {
    val accent = islandAccent()
    val ready by remember { derivedStateOf { progress() >= 1f } }
    val ink = if (accent.luminance() > 0.179f) Color.Black else Color.White
    val idleContainer = islandSectionBackground(accent).compositeOver(Color.Black)
    val container by animateColorAsState(if (ready) accent else idleContainer, label = "pullSearchContainer")
    val iconTint by animateColorAsState(if (ready) ink else accent, label = "pullSearchIcon")
    val iconAlpha by animateFloatAsState(if (iconHidden) 0f else 1f, motionTween(90), label = "pullSearchIconAlpha")
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(ready) {
        if (ready) {
            pulse.snapTo(0f)
            pulse.animateTo(1f, tween(480))
        } else {
            pulse.snapTo(0f)
        }
    }
    var shapeKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        snapshotFlow { progress() > 0f }.collect { pulling -> if (!pulling) shapeKey++ }
    }
    val morph = remember(shapeKey) {
        Morph(PULL_SHAPES.random(), MaterialShapes.Circle)
    }
    val shapePath = remember { android.graphics.Path() }
    val composePath = remember { shapePath.asComposePath() }
    Box(
        modifier = modifier
            .offset {
                val y = PULL_INDICATOR_TRAVEL.toPx() * progress().coerceAtMost(1.25f) - PULL_INDICATOR_SIZE.toPx()
                IntOffset(0, y.roundToInt())
            }
            .then(if (ready) morphModifier else Modifier)
            .size(PULL_INDICATOR_SIZE)
            .graphicsLayer {
                val p = progress()
                alpha = (p / 0.25f).coerceIn(0f, 1f)
                scaleX = 1f + 0.12f * sin(PI.toFloat() * pulse.value)
                scaleY = scaleX
            }
            .drawBehind {
                val p = pulse.value
                if (p <= 0f || p >= 1f) return@drawBehind
                val grow = 10.dp.toPx() * p
                drawRoundRect(
                    color = accent.copy(alpha = 0.7f * (1f - p)),
                    topLeft = Offset(-grow, -grow),
                    size = size.copy(width = size.width + grow * 2, height = size.height + grow * 2),
                    cornerRadius = CornerRadius(size.minDimension / 2 + grow),
                    style = Stroke(2.dp.toPx()),
                )
            }
            .drawBehind {
                val t = progress().coerceIn(0f, 1f)
                if (t >= 1f) {
                    drawRoundRect(container, cornerRadius = CornerRadius(size.minDimension / 2))
                    return@drawBehind
                }
                AmbientMusicShapeHelper.updatePathFromMorph(morph, t * t, size.minDimension, shapePath, rotation = 120f * (1f - t))
                drawPath(composePath, container)
            },
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalIslandIconColor provides null) {
            IslandIcon(
                R.drawable.rounded_search_24,
                tint = iconTint,
                size = 20.dp,
                modifier = Modifier.graphicsLayer {
                    val p = (progress() / 0.6f).coerceIn(0f, 1f)
                    alpha = p * iconAlpha
                    scaleX = 0.4f + 0.6f * p
                    scaleY = scaleX
                    rotationZ = -90f * (1f - p)
                },
            )
        }
    }
}

private val PULL_THRESHOLD = 96.dp
internal const val BRIEF_SEARCH_KEY = "briefSearch"
private val PULL_SHAPES = listOf(
    MaterialShapes.Clover4Leaf,
    MaterialShapes.Clover8Leaf,
    MaterialShapes.Sunny,
    MaterialShapes.VerySunny,
    MaterialShapes.SoftBurst,
    MaterialShapes.Burst,
    MaterialShapes.SoftBoom,
)
private val PULL_INDICATOR_SIZE = 40.dp
private val PULL_INDICATOR_TRAVEL = 48.dp
private const val PULL_HAPTIC_STEPS = 6

internal suspend fun AwaitPointerEventScope.claimDrag(
    accept: (Offset) -> Boolean,
    onClaim: () -> Unit,
    onMove: (Offset) -> Unit,
): Boolean? {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    var total = Offset.Zero
    var claimed = false
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val change = event.changes.firstOrNull { it.id == down.id }
            ?: return if (claimed) false else null
        if (change.isConsumed) {
            return if (claimed) false else null
        }
        if (!change.pressed) {
            if (!claimed) return null
            change.consume()
            return true
        }
        total += change.positionChange()
        if (!claimed) {
            if (total.getDistance() <= viewConfiguration.touchSlop) continue
            if (!accept(total)) return null
            claimed = true
            onClaim()
        }
        change.consume()
        onMove(total)
    }
}
