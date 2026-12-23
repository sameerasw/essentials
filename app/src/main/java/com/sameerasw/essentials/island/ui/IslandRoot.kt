package com.sameerasw.essentials.island.ui

import android.os.Build
import androidx.compose.animation.core.snap
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.sameerasw.essentials.island.plugins.brief.rememberSettledItems
import com.sameerasw.essentials.island.service.islandDrawViewport
import com.sameerasw.essentials.island.state.CameraGeometry
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import com.sameerasw.essentials.island.state.IslandItemsState
import com.sameerasw.essentials.translation.TranslatableText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlin.math.hypot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import kotlinx.coroutines.CancellationException
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.border
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.sameerasw.essentials.R
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.Spring
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.sameerasw.essentials.island.plugins.brief.BriefCarouselItem
import com.sameerasw.essentials.island.model.IslandShade
import com.sameerasw.essentials.island.model.SideBubblePriority
import com.sameerasw.essentials.island.plugins.notifications.NotificationsPlugin
import com.sameerasw.essentials.island.plugins.brief.BriefMore
import com.sameerasw.essentials.island.plugins.brief.BriefMoreRow
import com.sameerasw.essentials.island.plugins.brief.BriefPlugin
import com.sameerasw.essentials.island.plugins.media.MediaPlugin
import com.sameerasw.essentials.island.ui.components.LocalIslandIconColor
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntSizeAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.platform.LocalConfiguration
import com.sameerasw.essentials.data.repository.SettingsRepository
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import android.graphics.BlurMaskFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import com.sameerasw.essentials.island.gestures.CompactGestures
import com.sameerasw.essentials.island.gestures.IslandSlideFeedback
import com.sameerasw.essentials.island.gestures.SlideFeedback
import com.sameerasw.essentials.island.ui.components.SlideFeedbackCompact
import com.sameerasw.essentials.island.model.IslandAttachment
import com.sameerasw.essentials.island.model.IslandAttachments
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.ExpandedSurfaceStyle
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateMapOf
import com.sameerasw.essentials.island.plugins.media.particles.MediaVisualGeometry
import com.sameerasw.essentials.island.plugins.media.particles.MediaCameraGeometry
import com.sameerasw.essentials.island.plugins.media.particles.GeminiParticlePill
import com.sameerasw.essentials.island.plugins.media.MediaSurface
import com.sameerasw.essentials.island.ui.components.islandAccent
import com.sameerasw.essentials.island.model.IslandShake
import com.sameerasw.essentials.island.model.OutlineEffect
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import com.sameerasw.essentials.island.model.SideBubble
import com.sameerasw.essentials.island.state.CompactCellWidths
import com.sameerasw.essentials.island.model.StackIcon
import com.sameerasw.essentials.island.model.IslandStage
import com.sameerasw.essentials.island.state.IslandUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign
import kotlinx.coroutines.coroutineScope
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import kotlin.math.roundToInt

interface IslandActions {
    val rejections: Flow<Unit> get() = emptyFlow()
    fun onTap(itemKey: String?): Boolean
    fun onLongPress(itemKey: String?)
    fun onCollapse()
    fun onDismiss(): Boolean
    fun onDismissIsland() {}
    fun onOpenFocused()
    fun onInteraction()
    fun onHold(held: Boolean) {}
    fun onTextInputChanged(active: Boolean)
    fun onAdvance(): Boolean
    fun onExpandItem(itemKey: String) {}
    val compactGestures: CompactGestures get() = CompactGestures.None
}

private val LocalLineInset = compositionLocalOf { 0.dp to 0.dp }
private val LocalLineLeading = compositionLocalOf<LineLeading?> { null }

private data class ContentKey(val stage: IslandStage, val itemKey: String?)

private const val COLLAPSE_COMMIT = 0.2f

private enum class SwipeIntent { Hide, Dismiss }

// The window never moves; the surface is always horizontally centred in it (= on the camera).
// Only the surface's width/height/corner animate, read in layout/draw so frames don't recompose.
private fun readableOnDark(color: Color): Color {
    var result = color
    var steps = 0
    while (result.luminance() < 0.4f && steps < 10) {
        result = androidx.compose.ui.graphics.lerp(result, Color.White, 0.12f)
        steps++
    }
    return result
}


private const val SURFACE_PULSE_DURATION_MS = 1450
@Composable
fun IslandRoot(
    state: IslandUiState,
    targetSpec: IslandLayoutSpec,
    actions: IslandActions,
    onTargetBoundsChanged: (IntRect) -> Unit,
    registerCollapseAnimator: (((() -> Unit) -> Unit)?) -> Unit = {},
    showCameraRing: Boolean = false,
    cameraGeometry: CameraGeometry? = null,
) {
    val primary = MaterialTheme.colorScheme.primary
    val iconBase = if (targetSpec.iconMaterialYou) primary else Color.White
    fun iconFor(accent: Color?): Color =
        readableOnDark(if (targetSpec.iconDynamic) accent ?: iconBase else targetSpec.iconColorCustom ?: iconBase)
    val compactAccent = state.items[MediaPlugin.ITEM_KEY]?.accent
        ?: state.arrangement.visibleItems.firstNotNullOfOrNull { key -> state.items[key]?.accent }
    if (IslandColorBridge.enabled) {
        val bridgedColor = iconFor(state.items[state.focusedKey]?.accent ?: compactAccent)
        LaunchedEffect(bridgedColor) { IslandColorBridge.publish(bridgedColor.toArgb()) }
    }
    IslandRootContent(
        state, targetSpec, actions, onTargetBoundsChanged, registerCollapseAnimator, showCameraRing, cameraGeometry,
        iconTarget = iconFor(state.items[state.focusedKey]?.accent ?: compactAccent),
        collapsedIconTarget = iconFor(compactAccent),
    )
}

@Composable
private fun IslandRootContent(
    state: IslandUiState,
    targetSpec: IslandLayoutSpec,
    actions: IslandActions,
    onTargetBoundsChanged: (IntRect) -> Unit,
    registerCollapseAnimator: (((() -> Unit) -> Unit)?) -> Unit = {},
    showCameraRing: Boolean = false,
    cameraGeometry: CameraGeometry? = null,
    iconTarget: Color = Color.White,
    collapsedIconTarget: Color = iconTarget,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val stage = state.stage
    val key = ContentKey(stage, state.focusedKey)
    val currentState by rememberUpdatedState(state)
    val inspection = LocalInspectionMode.current
    val focusedLayered = state.items[state.focusedKey]?.expandedSurfaceStyle == ExpandedSurfaceStyle.Layered

    val bondCandidate = targetSpec.bondEdge && stage == IslandStage.Compact
    var bonded by remember { mutableStateOf(false) }
    LaunchedEffect(bondCandidate) {
        if (bondCandidate) {
            delay(BOND_DELAY_MS)
            bonded = true
        } else {
            bonded = false
        }
    }
    val bondState = animateFloatAsState(if (bonded) 1f else 0f, motionSpring(Spring.DampingRatioNoBouncy, 220f), label = "islandBond")
    val bond = bondState.value
    val presence by animateFloatAsState(targetSpec.cameraPresence, motionSpring(Spring.DampingRatioNoBouncy, 300f), label = "cameraPresence")
    val spec = if (presence == 1f && bond == 0f) {
        targetSpec
    } else {
        targetSpec.copy(
            cameraPresence = if (targetSpec.bondRemoveGap) presence * (1f - bond) else presence,
            cameraDiameter = targetSpec.cameraDiameter * (1f + (targetSpec.bondScale - 1f) * bond),
            verticalGap = targetSpec.verticalGap + (3.5.dp - targetSpec.verticalGap) * bond,
            cameraGap = when {
                targetSpec.bondKeepGap -> targetSpec.cameraGap
                targetSpec.bondRemoveGap -> targetSpec.cameraGap * (1f - bond)
                else -> targetSpec.cameraGap * (1f - 0.2f * bond)
            },
            contentGap = targetSpec.contentGap * (1f - 0.2f * bond),
        )
    }

    val lastItems = remember { HashMap<String, IslandItem>() }
    state.items.forEach { (k, v) -> lastItems[k] = v }

    val compactHeightPx = with(density) { spec.compactHeight.toPx() }
    val surfaceTopPx = with(density) { spec.surfaceTop.roundToPx() }
    val expandedCornerPx = with(density) { spec.expandedCorner.toPx() }
    val seamCornerPx = with(density) { IslandAttachment.SEAM_CORNER.toPx() }
    val attachmentPresence = remember { Animatable(0f) }
    val surfaceAnim = remember { IslandSurfaceAnimator(compactHeightPx / 2f) }
    val collapse = remember { Animatable(0f) }
    val squash = remember { Animatable(0f) }
    val dismissPull = remember { Animatable(0f) }
    fun liveCornerOverride(): Float? =
        if (surfaceAnim.initialized && collapse.value <= 0f && squash.value <= 0f && dismissPull.value <= 0f) surfaceAnim.corner.value else null
    val surfaceShape = remember(compactHeightPx, expandedCornerPx, seamCornerPx) {
        object : Shape {
            override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
                val b = bondState.value
                if (b > 0f) {
                    val t = ((size.height - compactHeightPx) / compactHeightPx).coerceIn(0f, 1f)
                    val r = (compactHeightPx / 2f + (expandedCornerPx - compactHeightPx / 2f) * t).coerceAtMost(size.height / 2f)
                    val top = CornerRadius(r * (1f - b))
                    val bottom = CornerRadius(r)
                    return Outline.Rounded(RoundRect(size.toRect(), top, top, bottom, bottom))
                }
                return seamedSurfaceOutline(size, compactHeightPx, expandedCornerPx, seamCornerPx, attachmentPresence.value, liveCornerOverride())
            }
        }
    }

    val collapsingStage = stage == IslandStage.Expanded || stage == IslandStage.Line
    // Stepped, and only read where a colour depends on it, so a collapse does not recompose the island every frame
    val collapseStep by rememberStepped { collapse.value }
    fun collapseMix(): Float = if (collapsingStage) collapseStep else 0f
    val collapsedPastHalf by remember { derivedStateOf { collapse.value >= 0.5f } }
    val justCollapsed = !collapsingStage && collapsedPastHalf

    val iconAnim = remember { androidx.compose.animation.Animatable(iconTarget) }
    LaunchedEffect(iconTarget) {
        if (justCollapsed) iconAnim.snapTo(iconTarget) else iconAnim.animateTo(iconTarget)
    }
    val iconColor = when {
        justCollapsed -> iconTarget
        iconAnim.value == collapsedIconTarget -> collapsedIconTarget
        else -> lerp(iconAnim.value, collapsedIconTarget, collapseMix())
    }

    val outlineHidden = spec.outlineHiddenWhenExpanded && stage == IslandStage.Expanded
    val outlineAlphaTarget = if (outlineHidden) 0f else 1f
    val outlineAlphaAnim = remember { Animatable(outlineAlphaTarget) }
    LaunchedEffect(outlineAlphaTarget) {
        if (justCollapsed) {
            outlineAlphaAnim.snapTo(outlineAlphaTarget)
        } else {
            outlineAlphaAnim.animateTo(outlineAlphaTarget, if (outlineHidden) IslandMotion.contentOut() else IslandMotion.contentIn())
        }
    }
    val outlineShown by rememberStepped { outlineAlphaAnim.value }
    val outlineAlpha = when {
        justCollapsed -> outlineAlphaTarget
        // While collapsing from expanded, the outline draws back in over the second half of the shrink
        stage == IslandStage.Expanded && outlineShown < 1f ->
            outlineShown + (1f - outlineShown) * ((collapseMix() - 0.5f) / 0.5f).coerceIn(0f, 1f)
        else -> outlineShown
    }

    val pulseAccent = state.items[state.focusedKey]?.accent
    val pulsePaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val pulseBlur = remember(spec.pulseBlur, density) {
        with(density) { spec.pulseBlur.toPx() }.takeIf { it > 0f }?.let { BlurMaskFilter(it * 0.866f, BlurMaskFilter.Blur.NORMAL) }
    }
    val compactOutline = state.items[MediaPlugin.ITEM_KEY]?.accent
        ?: state.arrangement.visibleItems.firstNotNullOfOrNull { key -> state.items[key]?.let { it.outlineAccent ?: it.accent } }
    val shadowPaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val shadowBlurCache = remember { ShadowBlurCache() }
    val shadowFactor = animateFloatAsState(
        when {
            !spec.shadow -> 0f
            spec.shadowWhen == SettingsRepository.ISLAND_SHADOW_WHEN_COMPACT -> if (stage == IslandStage.Expanded) 0f else 1f
            spec.shadowWhen == SettingsRepository.ISLAND_SHADOW_WHEN_EXPANDED -> if (stage == IslandStage.Expanded) 1f else 0f
            else -> 1f
        },
        animationSpec = tween(750, easing = FastOutSlowInEasing),
        label = "islandShadowFactor",
    )
    val glowInDark = spec.shadowInvertDark &&
        (LocalConfiguration.current.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
    val shadowIntensity = animateFloatAsState(if (glowInDark) 0.3f else 1f, animationSpec = tween(750, easing = FastOutSlowInEasing), label = "islandShadowIntensity")
    val shadowAccent by animateColorAsState(
        when {
            spec.shadowDynamic -> pulseAccent ?: compactOutline ?: if (glowInDark) Color.White else Color.Black
            glowInDark -> Color.White
            else -> Color.Black
        },
        label = "islandShadowColor",
    )
    val dynamicOutline: Color? = if (spec.outlineDynamic) {
        val focused = state.items[state.focusedKey]
        (focused?.outlineAccent ?: focused?.accent) ?: compactOutline
    } else {
        null
    }
    val animatedOutlineColor: Color? = spec.outlineColor?.let { base ->
        val target = dynamicOutline ?: base
        val collapsedTarget = (if (spec.outlineDynamic) compactOutline else null) ?: base
        val outlineAnim = remember { androidx.compose.animation.Animatable(target) }
        LaunchedEffect(target) {
            if (justCollapsed) outlineAnim.snapTo(target) else outlineAnim.animateTo(target)
        }
        when {
            justCollapsed -> target
            outlineAnim.value == collapsedTarget -> collapsedTarget
            else -> lerp(outlineAnim.value, collapsedTarget, collapseMix())
        }
    }
    fun outlineFor(fade: Float): Color? = animatedOutlineColor
        ?.takeIf { outlineAlpha > 0f && fade > 0f }
        ?.let { it.copy(alpha = it.alpha * outlineAlpha * fade) }
    val pulse = remember { Animatable(0f) }
    val surfacePulse = remember { Animatable(0f) }
    var quietContentChange by remember { mutableStateOf(false) }
    LaunchedEffect(state.focusedKey, state.items[state.focusedKey]?.contentId, spec.pulseShadow) {
        pulse.snapTo(0f)
        surfacePulse.snapTo(0f)
        if (quietContentChange) {
            quietContentChange = false
            return@LaunchedEffect
        }
        if (state.focusedKey == null) return@LaunchedEffect
        if (spec.pulseShadow) {
            launch {
                pulse.animateTo(1f, motionTween(250, easing = LinearEasing))
                pulse.animateTo(0f, motionTween((spec.pulseDurationMs - 250).coerceAtLeast(100), easing = LinearEasing))
            }
        }
        surfacePulse.animateTo(1f, motionTween(250, easing = LinearEasing))
        surfacePulse.animateTo(0f, motionTween(SURFACE_PULSE_DURATION_MS - 250, easing = LinearEasing))
    }
    val shakeMode = state.items.values.firstNotNullOfOrNull { it.shake }?.takeIf { stage != IslandStage.Expanded }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(shakeMode) {
        if (shakeMode == null || inspection) {
            shake.snapTo(0f)
            return@LaunchedEffect
        }
        val px = with(density) { 2.5.dp.toPx() }
        suspend fun buzz() = repeat(2) { burst ->
            if (burst > 0) delay(140)
            repeat(7) { shake.animateTo(if (it % 2 == 0) px else -px, motionTween(28, easing = LinearEasing)) }
            shake.animateTo(0f, motionTween(28, easing = LinearEasing))
        }
        if (shakeMode == IslandShake.Once) {
            buzz()
        } else {
            while (true) {
                buzz()
                delay(900)
            }
        }
    }
    val outlineEffect = state.items.values.firstNotNullOfOrNull { it.outlineEffect }
    val sweep = remember { Animatable(0f) }
    val sweepAlpha = remember { Animatable(0f) }
    var lastSweepColor by remember { mutableStateOf(Color.Transparent) }
    if (outlineEffect != null) lastSweepColor = outlineEffect.color
    val effectShadow = remember { Animatable(0f) }
    LaunchedEffect(outlineEffect) {
        if (inspection) {
            sweepAlpha.snapTo(0f)
            effectShadow.snapTo(0f)
            return@LaunchedEffect
        }
        when (outlineEffect?.style) {
            null -> {
                launch { effectShadow.animateTo(0f, motionTween(400)) }
                sweepAlpha.animateTo(0f, motionTween(700))
            }
            OutlineEffect.Style.Trace -> {
                sweep.snapTo(0f)
                sweepAlpha.snapTo(1f)
                if (outlineEffect.shadow) effectShadow.snapTo(1f)
                sweep.animateTo(1f, motionTween(1600))
                sweepAlpha.animateTo(0.2f, motionTween(180))
                sweepAlpha.animateTo(1f, motionTween(260))
            }
            OutlineEffect.Style.Pulse -> {
                sweep.snapTo(1f)
                sweepAlpha.snapTo(0f)
                repeat(3) {
                    sweepAlpha.animateTo(1f, motionTween(450))
                    sweepAlpha.animateTo(0.15f, motionTween(450))
                }
                sweepAlpha.animateTo(1f, motionTween(450))
            }
        }
        if (outlineEffect?.shadow == true) {
            if (outlineEffect.style == OutlineEffect.Style.Pulse) effectShadow.animateTo(1f, motionTween(250, easing = LinearEasing))
            effectShadow.animateTo(0f, motionTween((spec.pulseDurationMs - 250).coerceAtLeast(100), easing = LinearEasing))
        }
    }
    val minSurfaceWidth = with(density) { (if (spec.cameraPresence <= 0f) spec.cellSize + spec.cellSpacing * 2 else spec.cameraDiameter).roundToPx() }
    val minSurfaceHeight = with(density) { spec.compactHeight.roundToPx() }
    val fallbackCompact = with(density) {
        IntSize((spec.cameraSlotWidth + spec.compactHeight * 2).roundToPx(), spec.compactHeight.roundToPx())
    }

    var surfaceSize by remember { mutableStateOf(IntSize.Zero) }
    val growFrom = remember { IntArray(2) }
    val growTarget = remember { IntArray(2) }
    val growFlags = remember { BooleanArray(2) }
    val growProgress = remember { mutableFloatStateOf(1f) }
    val growKey = remember { arrayOfNulls<ContentKey>(1) }
    if (growKey[0] != key) {
        growKey[0] = key
        Snapshot.withoutReadObservation {
            growFrom[0] = surfaceSize.width
            growFrom[1] = surfaceSize.height
        }
        growFlags[0] = false
        growFlags[1] = false
    }
    fun growGate(start: Float, span: Float): Float =
        if (!growFlags[1]) 1f else ((growProgress.floatValue - start) / span).coerceIn(0f, 1f)
    fun leaveGate(end: Float): Float =
        if (!growFlags[1]) 1f else (1f - growProgress.floatValue / end).coerceIn(0f, 1f)
    fun pillGate(): Float = if (currentState.stage == IslandStage.Expanded) growGate(0.5f, 0.5f) else 1f
    val backdropSlot = remember { IslandBackdropSlot() }
    val backdropSink = remember { IslandBackdropSlot() }
    val layeredSurface = stage == IslandStage.Expanded && focusedLayered
    var visualRootCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var visualBounds by remember { mutableStateOf(Rect.Zero) }
    var visualExpandedSize by remember { mutableStateOf(IntSize.Zero) }
    val contentAlpha = remember { Animatable(1f) }
    val contentMotion = remember { Animatable(0f) }
    val wiggle = remember { Animatable(0f) }
    val context = LocalContext.current
    // Written while the expanded content is measured, so the surface reads it in the same frame (no stale height
    // from a previously expanded card).
    val expandedHeight = remember { IntArray(1) }
    val edgeShift = remember { mutableFloatStateOf(0f) }
    var previousStage by remember { mutableStateOf(stage) }
    var lastKey by remember { mutableStateOf(key) }
    var outgoing by remember { mutableStateOf<ContentKey?>(null) }
    val outgoingAlpha = remember { Animatable(0f) }
    val outgoingMotion = remember { Animatable(0f) }
    val morph = remember { IslandMorph() }
    val morphOrigin = remember { FloatArray(2) }
    val contentShiftPx = with(density) { 10.dp.toPx() }
    // Hidden: the width shrinks to a circle first, then the circle shrinks to nothing, so it never turns oval.
    val vanish = remember { Animatable(0f) }
    val holdSize = remember { IntArray(2) }
    val previewCompactSize = remember { IntArray(2) }
    val dismissOffset = remember { Animatable(0f) }
    val dropOffset = remember { Animatable(0f) }
    val carouselSnapshot = rememberGraphicsLayer()
    val carouselProgress = remember { Animatable(0f) }
    var carouselDrag by remember { mutableStateOf(false) }
    var pinnedReveal by remember { mutableStateOf<IslandItem?>(null) }
    var carouselActive by remember { mutableStateOf(false) }
    var carouselReady by remember { mutableStateOf(false) }
    var carouselDir by remember { mutableFloatStateOf(0f) }
    var carouselStart by remember { mutableFloatStateOf(0f) }
    var target by remember { mutableStateOf(IntSize.Zero) }
    var compactSize by remember { mutableStateOf(IntSize.Zero) }
    var windowWidth by remember { mutableStateOf(0) }
    var visible by remember { mutableStateOf(stage != IslandStage.Hidden) }
    var dragCommitted by remember { mutableStateOf(false) }
    // Set when a swipe threw the card away; the next transition must not replay it as outgoing content.
    var dismissCommitted by remember { mutableStateOf(false) }
    val showPreview by remember { derivedStateOf { collapse.value > 0f } }
    var swipeIntent by remember { mutableStateOf<SwipeIntent?>(null) }
    val showDismissReveal by remember { derivedStateOf { dismissOffset.value != 0f && !carouselDrag && !carouselActive } }
    val revealDirection by remember { derivedStateOf { if (dismissOffset.value >= 0f) 1f else -1f } }
    val dismissThresholdPx = with(density) { 48.dp.toPx() }
    val jelly = rememberCompactJellyState()
    val jellyRangePx = with(density) { 90.dp.toPx() }
    var compactLongPressed by remember { mutableStateOf(false) }
    var compactSettled by remember { mutableStateOf(false) }
    var sizeFromStage by remember { mutableStateOf(stage) }

    LaunchedEffect(stage) {
        compactSettled = false
        if (stage == IslandStage.Compact) {
            if (sizeFromStage == IslandStage.Hidden) compactSettled = true
            sizeFromStage = stage
            delay(IslandMotion.COLLAPSE_MS.toLong())
            compactSettled = true
        } else {
            sizeFromStage = stage
        }
    }

    LaunchedEffect(key) {
        if (inspection) return@LaunchedEffect
        if (stage != IslandStage.Hidden) {
            visible = true
        }
        if (stage != IslandStage.Compact) {
            if (stage != IslandStage.Hidden) launch { dismissPull.animateTo(0f, IslandMotion.release()) }
            launch { jelly.press.animateTo(0f, CompactJellyState.JellySpring) }
            launch { jelly.releaseStretch(0f, 0f) }
        }
        if (dismissCommitted) {
            dismissOffset.snapTo(0f)
        } else if (dismissOffset.value != 0f) {
            scope.launch { dismissOffset.animateTo(0f, IslandMotion.release()) }
        }
        if (dragCommitted && (stage == IslandStage.Expanded || stage == IslandStage.Line)) {
            dragCommitted = false
        }
        if (!dragCommitted && collapse.value != 0f) {
            launch { collapse.animateTo(0f, IslandMotion.collapseFloat()) }
        }
        if (dragCommitted) {
            previousStage = stage
            lastKey = key
            outgoing = null
            surfaceAnim.contentBlur.snapTo(0f)
            launch { contentAlpha.animateTo(1f, motionTween(durationMillis = 180)) }
            launch { contentMotion.animateTo(0f, IslandMotion.contentSpring()) }
            delay(IslandMotion.COLLAPSE_MS + IslandMotion.wall(400L))
            if (dragCommitted) {
                dragCommitted = false
                collapse.animateTo(0f, IslandMotion.settle())
            }
            return@LaunchedEffect
        }
        val growing = stage.rank >= previousStage.rank
        previousStage = stage
        val leaving = lastKey
        val thrownAway = dismissCommitted
        dismissCommitted = false
        val handOver = leaving != key && leaving.stage != IslandStage.Hidden && !thrownAway
        morph.end()
        val morphing = handOver && leaving.itemKey != null && leaving.itemKey == key.itemKey &&
            setOf(leaving.stage, key.stage) == setOf(IslandStage.Line, IslandStage.Expanded)
        if (morphing) {
            outgoingAlpha.snapTo(contentAlpha.value)
            outgoingMotion.snapTo(0f)
            surfaceAnim.outgoingBlur.snapTo(0f)
            contentMotion.snapTo(0f)
            contentAlpha.snapTo(0f)
            surfaceAnim.contentBlur.snapTo(0f)
            outgoing = leaving
            morph.begin(leaving, key)
            morph.progress.snapTo(0f)
            lastKey = key
            launch { outgoingAlpha.animateTo(0f, motionTween(durationMillis = 140)) }
            launch { contentAlpha.animateTo(1f, motionTween(durationMillis = 220, delayMillis = 80)) }
            morph.progress.animateTo(1f, IslandMotion.contentSpring())
            morph.end()
            if (outgoing == leaving) outgoing = null
            return@LaunchedEffect
        }
        // Snap before lastKey is published: until then the pending frame override below keeps drawing the handover.
        if (handOver) {
            outgoingAlpha.snapTo(contentAlpha.value)
            outgoingMotion.snapTo(contentMotion.value)
            surfaceAnim.outgoingBlur.snapTo(surfaceAnim.contentBlur.value)
        }
        // Both entering and leaving content scale & cross-blur in-place like Islet (0.84 -> 1.0 enter, 1.0 -> 0.9 exit).
        contentMotion.snapTo(-1f)
        contentAlpha.snapTo(0f)
        surfaceAnim.contentBlur.snapTo(if (handOver) 1f else 0f)
        if (handOver) {
            outgoing = leaving
            launch {
                launch { outgoingMotion.animateTo(1f, IslandMotion.contentScaleOut()) }
                launch { surfaceAnim.outgoingBlur.animateTo(1f, IslandMotion.contentBlur()) }
                outgoingAlpha.animateTo(0f, motionTween(durationMillis = if (key.stage == IslandStage.Hidden) 260 else 120))
                if (outgoing == leaving) outgoing = null
            }
        }
        lastKey = key
        launch { contentMotion.animateTo(0f, IslandMotion.contentScaleIn()) }
        launch { surfaceAnim.contentBlur.animateTo(0f, IslandMotion.contentBlur()) }
        contentAlpha.animateTo(1f, motionTween(durationMillis = 250, delayMillis = if (handOver) 70 else 0))
    }
    // Net upward lift of the expanded surface: scale outset, capped so it never rises above the screen, minus the user offset.
    val outsetPx = with(density) {
        minOf(spec.expandedOutset.toPx(), spec.surfaceTop.toPx()) - spec.expandedOffsetY.toPx()
    }
    val cameraSlotPx = with(density) { spec.cameraSlotWidth.roundToPx() }
    val layerSizes = remember { HashMap<Any, IntSize>() }
    val contentOriginX = when {
        spec.growDirection > 0 -> 0f
        spec.growDirection < 0 -> 1f
        else -> 0.5f
    }

    fun rejectTap() {
        scope.launch {
            val px = with(density) { 4.dp.toPx() }
            for ((i, x) in listOf(-px, px, -px * 0.5f, 0f).withIndex()) {
                wiggle.animateTo(x, motionTween(durationMillis = if (i == 0) 60 else 80))
                if (x != 0f) IslandHaptics.wiggle(context)
            }
        }
    }

    LaunchedEffect(actions) { actions.rejections.collect { rejectTap() } }

    fun handleTap(itemKey: String?) {
        if (actions.onTap(itemKey)) IslandHaptics.tap(context) else rejectTap()
    }

    fun handleLongPress(itemKey: String?) {
        val gestures = actions.compactGestures
        if (currentState.stage == IslandStage.Compact && gestures.hasLongPress) {
            compactLongPressed = true
            if (gestures.longPressOpensBrief) IslandHaptics.openClick(context) else IslandHaptics.commit(context)
            gestures.longPress()
            return
        }
        IslandHaptics.longPress(context)
        actions.onLongPress(itemKey)
    }

    val openSize = remember { arrayOf(IntSize.Zero) }
    val fullEffectPx = with(density) { FULL_EFFECT_HEIGHT.toPx() }
    fun expandStrength(height: Int): Float =
        MIN_EFFECT + (1f - MIN_EFFECT) * ((height - compactSize.height.coerceAtLeast(minSurfaceHeight)) / fullEffectPx).coerceIn(0f, 1f)
    fun collapseStrength(): Float = expandStrength(openSize[0].height)

    // Non-gesture collapses hand over directly to Compact so DriveSurfaceAnimator runs Islet's
    // independent staggered width/height/corner collapse springs + cross-blur.
    DisposableEffect(Unit) {
        registerCollapseAnimator { commit ->
            scope.launch {
                IslandHaptics.collapseStart(context, collapseStrength())
                if (dismissOffset.value != 0f) launch { dismissOffset.animateTo(0f, IslandMotion.release()) }
                commit()
            }
        }
        onDispose { registerCollapseAnimator(null) }
    }

    fun edgeCorrection(layerStage: IslandStage): Float =
        edgeShift.floatValue - if (layerStage == IslandStage.Expanded) outsetPx else 0f
    val bubbleSizePx = with(density) { spec.compactHeight.roundToPx() }
    val compactSlack = remember { mutableIntStateOf(0) }
    val slideFeedback by IslandSlideFeedback.state.collectAsState()
    val feedbackTakeover = slideFeedback.let {
        it is SlideFeedback.Level || it is SlideFeedback.Sound || (it != null && state.arrangement.visibleItems.isEmpty())
    }
    val slackTarget = if (feedbackTakeover && stage == IslandStage.Compact) 0 else compactSlack.intValue
    val compactBaseWidth = remember { mutableIntStateOf(0) }
    val compactNeed = remember { mutableIntStateOf(-1) }
    val compactNeedSplit = remember { mutableIntStateOf(-1) }
    val hasCompactCells = state.arrangement.before.isNotEmpty() || state.arrangement.after.isNotEmpty()
    val bubbleOnlyLayout = !hasCompactCells && spec.cameraPresence <= 0f
    val bubbleRight = spec.growDirection > 0 || (spec.growDirection == 0 && spec.bubbleOnRight)
    val splitSides = spec.splitBubbles && spec.growDirection == 0 && state.splitBubble != null && state.sideBubble != null

    @Composable
    fun rememberBubbleSlot(
        id: String,
        bubble: SideBubble?,
        bubbleKey: String?,
        right: Boolean,
        need: Int,
        current: () -> SideBubble?,
    ): IslandBubbleSlot {
        val slot = remember { IslandBubbleSlot(id, right, bubbleSizePx) }
        if (bubble != null && bubbleKey != null) {
            slot.known[bubbleKey] = bubble
            slot.lastKey = bubbleKey
        }
        val data = slot.data
        slot.right = right
        slot.shown = bubble != null && stage == IslandStage.Compact
        if (stage == IslandStage.Line || stage == IslandStage.Expanded) slot.tucking = true
        LaunchedEffect(slot.shown, stage) {
            if (inspection) {
                slot.catchUp.snapTo(if (slot.shown) 1f else 0f)
                return@LaunchedEffect
            }
            if (slot.shown) {
                if (slot.tucking && !bubbleOnlyLayout) {
                    slot.absorbing = false
                    delay(IslandMotion.BUBBLE_POP_DELAY_MS.toLong())
                    slot.catchUp.animateTo(1f, IslandMotion.splitBubble())
                } else {
                    withTimeoutOrNull(IslandMotion.COLLAPSE_MS * 2L) {
                        snapshotFlow { surfaceSize.width to compactSize.width }
                            .first { (live, target) -> target > 0 && abs(live - target) <= 6 }
                    }
                    slot.catchUp.animateTo(1f, IslandMotion.splitBubble())
                }
                slot.tucking = false
                slot.absorbing = false
            } else {
                slot.catchUp.animateTo(
                    0f,
                    when (stage) {
                        IslandStage.Hidden -> IslandMotion.squash()
                        IslandStage.Line, IslandStage.Expanded -> IslandMotion.sizeFloat()
                        else -> IslandMotion.hideBubble()
                    },
                )
                if (stage == IslandStage.Compact) {
                    slot.tucking = false
                    slot.absorbing = false
                }
            }
        }
        LaunchedEffect(stage, bubbleOnlyLayout) {
            val scrubsBubble = bubbleOnlyLayout || stage == IslandStage.Line
            if (inspection || !scrubsBubble || (stage != IslandStage.Line && stage != IslandStage.Expanded)) return@LaunchedEffect
            var driven = false
            snapshotFlow { collapse.value }.collect { c ->
                if (c > 0.001f && current() != null) {
                    driven = true
                    slot.catchUp.snapTo(((c - 0.2f) / 0.5f).coerceIn(0f, 1f))
                } else if (driven) {
                    driven = false
                    slot.catchUp.snapTo(0f)
                }
            }
        }
        val bubbleMaxIcons = data?.maxIcons?.let { chosen ->
            val gap = with(density) { spec.contentGap.toPx() }
            val needLeft = need
            val sideRoom = with(density) { spec.lineWidth.toPx() - cameraSlotPx } / 2f
            val room = if (needLeft >= 0) {
                sideRoom - needLeft - gap
            } else {
                sideRoom * 2f - maxOf(fallbackCompact.width, compactBaseWidth.intValue) - gap
            }
            val icons = data?.icons.orEmpty()
            val overflow = data?.overflow ?: com.sameerasw.essentials.island.model.QueueOverflow.Number
            fun drawnPx(max: Int): Float = with(density) {
                (stackOverlapWidth(icons.size, spec.compactHeight, overlapSlots(icons, max), overflow) +
                    overlapExtraWidth(icons, spec.compactHeight, max, overflow)).toPx()
            }
            val lowest = if (icons.size > 1) 2 else 1
            val fit = remember(icons, overflow, room, spec.compactHeight, density) { (8 downTo lowest).firstOrNull { drawnPx(it) <= room } ?: 0 }
            val cap = if (chosen > 0) chosen else fit
            minOf(cap, fit)
        } ?: OVERLAP_MAX
        val sideBubbleWidth = data
            ?.takeIf { it.content == null && it.icons.isNotEmpty() }
            ?.let {
                val overflow = overlapOverflow(bubbleMaxIcons, it.overflow)
                stackOverlapWidth(it.icons.size, spec.compactHeight, overlapSlots(it.icons, bubbleMaxIcons), overflow) +
                    overlapExtraWidth(it.icons, spec.compactHeight, bubbleMaxIcons, overflow)
            }
            ?: spec.compactHeight
        val widthPx = with(density) { sideBubbleWidth.roundToPx() }
        slot.maxIcons = bubbleMaxIcons
        slot.widthPx = widthPx
        LaunchedEffect(widthPx) {
            if (inspection) slot.widthAnim.snapTo(widthPx.toFloat()) else slot.widthAnim.animateTo(widthPx.toFloat(), IslandMotion.showBubble())
        }
        LaunchedEffect(right) {
            val to = if (right) 1f else 0f
            if (inspection || spec.growDirection != 0) slot.sideAnim.snapTo(to) else slot.sideAnim.animateTo(to, IslandMotion.expressiveSlowSpatial())
        }
        return slot
    }

    val mainSlot = rememberBubbleSlot("sideBubble", state.sideBubble, state.sideBubbleKey, bubbleRight, compactNeed.intValue) { currentState.sideBubble }
    val splitSlot = rememberBubbleSlot("splitBubble", state.splitBubble, state.splitBubbleKey, !bubbleRight, compactNeedSplit.intValue) { currentState.splitBubble }
    val slots = listOf(mainSlot, splitSlot)
    val bubblesResizing by remember {
        derivedStateOf { listOf(mainSlot, splitSlot).any { !it.tucking && (it.catchUp.isRunning || it.widthAnim.isRunning) } }
    }
    fun bubblesProgress(): Float = slots.maxOf { it.catchUp.value }.coerceIn(0f, 1f)
    val liquidField = remember { LiquidField() }
    liquidField.reach = with(density) { (spec.contentGap + 4.dp).toPx() } * 2.2f
    val bubbleOnlyLive by rememberUpdatedState(bubbleOnlyLayout)
    val surfaceBond = remember(compactHeightPx, expandedCornerPx) {
        LiquidBond(
            id = "surface",
            radius = { surfaceCornerPx(it.height, compactHeightPx, expandedCornerPx) },
            presence = {
                if (!visible || (bubbleOnlyLive && bubblesProgress() > 0.02f)) 0f else (1f - vanish.value).coerceIn(0f, 1f)
            },
        )
    }
    val surfaceLiquid = rememberLiquidBody(bond = surfaceBond, field = liquidField)
    LaunchedEffect(stage == IslandStage.Hidden) {
        if (inspection) return@LaunchedEffect
        if (stage != IslandStage.Hidden) {
            vanish.snapTo(0f)
            launch { dismissPull.animateTo(0f, IslandMotion.sizeFloat()) }
            squash.animateTo(0f, IslandMotion.sizeFloat())
            return@LaunchedEffect
        }
        if (dismissPull.value >= DISMISS_TUCKED && !spec.landscape) squash.snapTo(1f) else squash.animateTo(1f, IslandMotion.squash())
        withTimeoutOrNull(IslandMotion.HIDE_BUBBLE_MS.toLong()) {
            snapshotFlow { bubblesProgress() }.first { it <= 0.02f }
        }
        if (visible) vanish.animateTo(1f, motionTween(VANISH_MS))
        visible = false
        dismissPull.snapTo(0f)
    }
    fun hideLift(): Float = if (spec.landscape) squash.value.coerceIn(0f, 1f) * (surfaceTopPx + compactHeightPx * 1.5f) else 0f

    fun shadowPresence(): Float = (1f - maxOf(dismissPull.value, squash.value, vanish.value)).coerceIn(0f, 1f)

    fun balanceSign(): Float = if (spec.balanceCompact && spec.growDirection == 0) 1f - 2f * mainSlot.side() else 1f
    val bubbleGapPx = with(density) { (spec.contentGap + 4.dp).roundToPx() }
    fun slotProgress(slot: IslandBubbleSlot): Float =
        if (spec.growDirection == 0 && (hasCompactCells || stage == IslandStage.Hidden)) {
            slot.catchUp.value.coerceIn(0f, 1f)
        } else {
            0f
        }
    val bubblesBesideCells = spec.growDirection == 0 && (hasCompactCells || stage == IslandStage.Hidden)
    @Composable
    fun rememberCompactBubble(slot: IslandBubbleSlot): CompactBubble = remember(slot, bubblesBesideCells, bubbleGapPx) {
        CompactBubble(
            progress = { if (bubblesBesideCells) slot.catchUp.value.coerceIn(0f, 1f) else 0f },
            side = slot::side,
            extent = { bubbleGapPx + slot.widthLive() },
        )
    }
    val mainCompact = rememberCompactBubble(mainSlot)
    val splitCompact = rememberCompactBubble(splitSlot)
    val splitBlend by animateFloatAsState(
        if (feedbackTakeover && stage == IslandStage.Compact) 0f else 1f,
        motionSpring(Spring.DampingRatioNoBouncy, 300f),
        label = "splitBlend",
    )
    val slackAnim = remember { Animatable(slackTarget.toFloat()) }
    LaunchedEffect(slackTarget) {
        if (inspection) slackAnim.snapTo(slackTarget.toFloat()) else slackAnim.animateTo(slackTarget.toFloat(), IslandMotion.smoothSpatial())
    }
    val unbalancedShift by animateFloatAsState(
        if (!spec.balanceCompact && spec.growDirection == 0 && hasCompactCells && stage == IslandStage.Compact) 1f else 0f,
        motionSpring(Spring.DampingRatioNoBouncy, 300f),
        label = "unbalancedShift",
    )
    fun unsplitShiftPx(): Float {
        if (spec.balanceCompact && spec.growDirection == 0 && slotProgress(splitSlot) > 0.001f) {
            val balance = slots.sumOf { ((bubbleGapPx + it.widthLive()) * slotProgress(it) * (1f - 2f * it.side()) / 2f).toDouble() }
            return balance.toFloat() * splitBlend
        }
        return maxOf(slotProgress(mainSlot), unbalancedShift) * slackAnim.value / 2f * balanceSign()
    }
    fun pairedProgress(): Float =
        if (spec.splitBubbles && spec.growDirection == 0) minOf(slotProgress(mainSlot), slotProgress(splitSlot)) else 0f
    fun restingShiftPx(): Float = unsplitShiftPx() * (1f - pairedProgress())
    val lineShift = remember { Animatable(0f) }
    val shiftHold = remember { FloatArray(1) }
    fun widthProgress(): Float = ((squash.value - 0.2f) / 0.8f).coerceIn(0f, 1f)
    fun centering(): Float {
        val collapsing = if (currentState.arrangement.visibleItems.isEmpty()) collapse.value else 0f
        return 1f - maxOf(dismissPull.value, widthProgress(), collapsing).coerceIn(0f, 1f)
    }
    fun sideShiftPx(width: Int): Int {
        if (currentState.stage == IslandStage.Hidden) return (shiftHold[0] * (1f - widthProgress())).roundToInt()
        shiftHold[0] = (lineShift.value * (1f - collapse.value.coerceIn(0f, 1f)) + restingShiftPx()) * centering()
        val shift = shiftHold[0].roundToInt()
        if (currentState.stage != IslandStage.Compact || spec.growDirection != 0 || cameraSlotPx == 0) return shift
        val limit = ((width - cameraSlotPx) / 2 - CompactCellWidths.nearSide).coerceAtLeast(0)
        return shift.coerceIn(-limit, limit)
    }
    val liveSurfaceHeight = remember { mutableIntStateOf(0) }
    val liveSurfaceWidth = remember { mutableIntStateOf(0) }
    fun visibleWidth(): Int =
        if ((collapse.value > 0f || squash.value > 0f || dismissPull.value > 0f) && liveSurfaceWidth.intValue > 0) liveSurfaceWidth.intValue else surfaceSize.width
    fun surfaceShiftFor(width: Int): Int =
        (spec.growDirection * (width - cameraSlotPx) / 2f * (1f - dismissPull.value.coerceIn(0f, 1f))).roundToInt()
    fun surfaceLeft(width: Int): Int = windowWidth / 2 - width / 2 + surfaceShiftFor(width) +
        sideShiftPx(width)
    // Bonded to the edge, the bubble closes the gap and slightly overlaps, so the liquid neck merges both into one body
    fun bondedGapPx(): Int = (bubbleGapPx * (1f - bond) - compactHeightPx * 0.08f * bond).roundToInt()
    fun lerpSide(slot: IslandBubbleSlot, left: Int, right: Int): Int = (left + (right - left) * slot.side()).roundToInt()
    fun bubbleX(slot: IslandBubbleSlot, width: Int): Int =
        lerpSide(slot, surfaceLeft(width) - bondedGapPx() - slot.widthLive(), surfaceLeft(width) + width + bondedGapPx())
    fun cameraBubbleX(slot: IslandBubbleSlot): Int =
        lerpSide(slot, windowWidth / 2 - slot.widthLive() + bubbleSizePx / 2, windowWidth / 2 - bubbleSizePx / 2)
    fun liveBubbleX(slot: IslandBubbleSlot, width: Int): Int {
        if (stage == IslandStage.Compact) slot.anchorWidth = width
        val anchorW = if (slot.tucking && slot.anchorWidth > 0 && collapse.value <= 0f) slot.anchorWidth else width
        val endX = bubbleX(slot, anchorW)
        val startX = when {
            slot.tucking && slot.absorbing -> endX
            slot.tucking || stage == IslandStage.Hidden -> cameraBubbleX(slot)
            else -> lerpSide(slot, surfaceLeft(width), surfaceLeft(width) + width - slot.widthLive())
        }
        val x = (startX + (endX - startX) * slot.catchUp.value.coerceIn(0f, SPLIT_OVERSHOOT)).roundToInt()
        return when {
            slot.side() >= 1f -> maxOf(x, windowWidth / 2 - bubbleSizePx / 2)
            slot.side() <= 0f -> minOf(x, windowWidth / 2 + bubbleSizePx / 2 - slot.widthLive())
            else -> x
        }
    }
    fun pulledBubbleX(slot: IslandBubbleSlot, x: Int): Int = lerp(x, cameraBubbleX(slot), dismissPull.value.coerceIn(0f, 1f))
    fun bubbleOnlyX(slot: IslandBubbleSlot): Float {
        val partner = if (slot === mainSlot) splitSlot else mainSlot
        val centered = windowWidth / 2f - slot.widthLive() / 2f
        val aside = if (slot.right) windowWidth / 2f + bubbleGapPx / 2f else windowWidth / 2f - bubbleGapPx / 2f - slot.widthLive()
        return centered + (aside - centered) * partner.catchUp.value.coerceIn(0f, 1f)
    }
    fun dragDismiss(pulled: Float, range: Float): Boolean {
        val progress = (pulled / range).coerceIn(0f, 1f)
        if (jelly.press.targetValue != 0f) scope.launch { jelly.press.animateTo(0f, IslandMotion.release()) }
        scope.launch { dismissPull.animateTo(collapseEased(progress), IslandMotion.collapseFollow()) }
        return progress > COLLAPSE_COMMIT
    }
    fun releaseDismiss(crossed: Boolean, velocity: Float, range: Float) {
        val pullVelocity = velocity / range
        val commit = crossed || pullVelocity > 2f
        scope.launch {
            if (commit) {
                IslandHaptics.commit(context)
                dismissPull.animateTo(1f, IslandMotion.collapseCommit())
                actions.onDismissIsland()
            } else {
                dismissPull.animateTo(0f, IslandMotion.release(), initialVelocity = pullVelocity)
            }
        }
    }
    val focusedItem = state.focused
    val attachmentsAll by IslandAttachments.all.collectAsState()
    val attachment = focusedItem?.attachmentAnchor?.let { IslandAttachments.resolve(attachmentsAll, it, focusedItem.attachmentTitle) }
    val attachmentShown = stage == IslandStage.Expanded && attachment != null
    var attachmentSize by remember { mutableStateOf(IntSize.Zero) }
    val attachmentGapPx = with(density) { IslandAttachment.SEAM_GAP.roundToPx() }
    LaunchedEffect(attachmentShown) {
        attachmentPresence.animateTo(if (attachmentShown) 1f else 0f, IslandMotion.expressiveDefaultSpatial())
    }
    fun attachmentSeam(): Float = attachmentPresence.value.coerceIn(0f, 1f)
    fun attachmentDrop(): Float = if (attachmentSize.height > 0) (attachmentSize.height + attachmentGapPx) * attachmentSeam() else 0f

    DriveSurfaceAnimator(
        animator = surfaceAnim,
        stage = stage,
        briefFocused = stage == IslandStage.Expanded && focusedItem?.key == BriefPlugin.ITEM_KEY,
        liveResize = IslandLiveResize.active,
        bubblesResizing = bubblesResizing,
        compactSettled = compactSettled,
        snapCollapse = dragCommitted && stage == IslandStage.Compact,
        inspection = inspection,
        compactHeightPx = compactHeightPx,
        expandedCornerPx = expandedCornerPx,
        seamCornerPx = seamCornerPx,
        seam = ::attachmentSeam,
        onSettled = {
            if (dragCommitted && currentState.stage != IslandStage.Expanded && currentState.stage != IslandStage.Line) {
                dragCommitted = false
                scope.launch { collapse.snapTo(0f) }
            }
        },
    )
    
    val itemEntries by IslandItemsState.entries.collectAsState()
    val liveFocused = stage == IslandStage.Expanded && itemEntries.any { it.item.key == focusedItem?.key }
    val liveItems = rememberSettledItems(
        itemEntries.filter { !it.hiddenFromIsland && it.item.compactVisible && it.item.compact.isNotEmpty() }.map { entry ->
            val item = entry.item
            BriefCarouselItem(
                item.key,
                { if (item.expanded != null) actions.onExpandItem(item.key) else item.onOpen?.invoke() },
                item.accent,
            ) {
                item.compact.forEach { it.content() }
            }
        },
    )
    val foreignStackOwner = if (focusedItem != null && focusedItem.stack.isEmpty() && !liveFocused) {
        state.items.values.firstOrNull { it.key != focusedItem.key && it.stack.isNotEmpty() && !it.expandedQueueOnly }
    } else {
        null
    }
    val foreignStack = foreignStackOwner?.stack.orEmpty()
    val fullStack = focusedItem?.stack?.takeIf { it.isNotEmpty() } ?: foreignStack.map { StackIcon(it.key, current = false, onSelect = it.onSelect, content = it.content) }
    val queuedIcons = when {
        stage == IslandStage.Expanded && focusedItem?.hideExpandedQueue == true -> emptyList()
        stage != IslandStage.Expanded && focusedItem?.expandedQueueOnly == true -> emptyList()
        foreignStack.isNotEmpty() -> fullStack
        else -> focusedItem?.queued ?: fullStack.filterNot { it.current }
    }
    val briefFocused = stage == IslandStage.Expanded && focusedItem?.key == BriefPlugin.ITEM_KEY
    val briefMore = when {
        briefFocused -> BriefMore.items
        liveFocused -> liveItems.filterNot { it.key == focusedItem?.key }
        else -> emptyList()
    }
    val pillWanted = queuedIcons.isNotEmpty() || briefMore.isNotEmpty()
    val inlineLineQueue = spec.queueInline && stage == IslandStage.Line && queuedIcons.isNotEmpty()
    val queueShown = (stage == IslandStage.Expanded || (stage == IslandStage.Line && !spec.queueInline)) && pillWanted
    var lastFullStack by remember { mutableStateOf(emptyList<StackIcon>()) }
    var lastBriefMore by remember { mutableStateOf(emptyList<BriefCarouselItem>()) }
    var lastBriefPill by remember { mutableStateOf(false) }
    if (pillWanted) {
        lastBriefPill = briefFocused || liveFocused
        lastFullStack = fullStack
        lastBriefMore = briefMore
    }
    var pillSize by remember { mutableStateOf(IntSize.Zero) }
    var lastQueuedIcons by remember { mutableStateOf(emptyList<StackIcon>()) }
    if (queuedIcons.isNotEmpty()) lastQueuedIcons = queuedIcons
    val queueWidth = spec.compactHeight
    val queueWidthPx = with(density) { queueWidth.roundToPx() }
    val queueWidthAnim = remember { Animatable(queueWidthPx.toFloat()) }
    LaunchedEffect(queueWidthPx) {
        if (inspection) queueWidthAnim.snapTo(queueWidthPx.toFloat()) else queueWidthAnim.animateTo(queueWidthPx.toFloat(), IslandMotion.smoothSpatial())
    }
    fun queueWidthLive(): Int = queueWidthAnim.value.roundToInt()
    fun queueX(width: Int): Int =
        if (spec.growDirection > 0) surfaceLeft(width) + width + bubbleGapPx else surfaceLeft(width) - bubbleGapPx - queueWidthLive()
    val inlineQueueIcons = queuedIcons.ifEmpty { lastQueuedIcons }
    val inlineQueue = LineLeading(
        width = stackOverlapWidth(inlineQueueIcons.size, spec.cellSize),
    ) {
        val tapToAdvance = Modifier.pointerInput(Unit) {
            detectTapGestures {
                IslandHaptics.tap(context)
                if (currentState.focused?.queue != null) actions.onAdvance() else lastQueuedIcons.firstOrNull()?.onSelect?.invoke()
            }
        }
        IslandStackOverlap(inlineQueueIcons, spec.cellSize, modifier = tapToAdvance)
    }
    val lineInsetActive = queueShown && stage == IslandStage.Line
    val lineInset = if (lineInsetActive) queueWidth + spec.contentGap else 0.dp
    val lineInsets = if (spec.growDirection > 0) 0.dp to lineInset else lineInset to 0.dp
    val condensedLineActive = spec.growDirection == 0 && stage == IslandStage.Line && focusedItem?.line?.condensed == true
    LaunchedEffect(lineInsetActive, spec.growDirection, condensedLineActive, queueWidthPx) {
        val shift = if (lineInsetActive && spec.growDirection == 0 && !condensedLineActive) {
            (queueWidthPx + bubbleGapPx) / 2f
        } else {
            0f
        }
        if (inspection) lineShift.snapTo(shift) else lineShift.animateTo(shift, IslandMotion.smoothSpatial())
    }
    val queueBelow = remember { Animatable(0f) }
    val queueMostlyBelow by remember { derivedStateOf { queueBelow.value > 0.5f } }
    
    val pillReveal = remember { Animatable(0f) }
    LaunchedEffect(IslandExpandedQueue.hidden) {
        IslandExpandedQueue.lift.animateTo(if (IslandExpandedQueue.hidden) 1f else 0f, IslandMotion.float())
    }
    LaunchedEffect(queueShown) {
        when {
            queueShown -> pillReveal.animateTo(1f, IslandMotion.collapseFloat())
            collapse.value > 0.5f -> pillReveal.snapTo(0f)
            else -> pillReveal.animateTo(0f, IslandMotion.collapseFloat())
        }
    }
    LaunchedEffect(stage) {
        if (inspection) {
            queueBelow.snapTo(if (stage == IslandStage.Expanded) 1f else 0f)
            return@LaunchedEffect
        }
        when (stage) {
            IslandStage.Expanded ->
                if (pillReveal.value > 0.5f) queueBelow.animateTo(1f, IslandMotion.float()) else queueBelow.snapTo(1f)
            IslandStage.Line -> if (pillReveal.value > 0.5f) queueBelow.animateTo(0f, IslandMotion.float()) else queueBelow.snapTo(0f)
            else -> Unit
        }
    }

    LaunchedEffect(
        target, windowWidth, stage, queueShown, pillSize, lineInsetActive, mainSlot.shown, hasCompactCells,
        bubbleOnlyLayout, condensedLineActive, queueWidthPx, mainSlot.widthPx, slackTarget, bubbleRight, spec.balanceCompact, attachmentShown, attachmentSize,
        splitSlot.shown, splitSlot.widthPx, splitSides,
    ) {
        if (target == IntSize.Zero || windowWidth == 0) return@LaunchedEffect
        val g = if (stage == IslandStage.Expanded) outsetPx.roundToInt() else 0
        val shift = when {
            spec.growDirection != 0 || condensedLineActive -> 0
            lineInsetActive -> (queueWidthPx + bubbleGapPx) / 2
            splitSides -> 0
            (mainSlot.shown || (!spec.balanceCompact && stage == IslandStage.Compact)) && hasCompactCells -> if (bubbleRight && spec.balanceCompact) -slackTarget / 2 else slackTarget / 2
            else -> 0
        }
        val left = windowWidth / 2 - target.width / 2 + surfaceShiftFor(target.width) + shift
        val top = (surfaceTopPx - g).coerceAtLeast(0)
        var bounds = IntRect(left, top, left + target.width, maxOf(top, surfaceTopPx - g) + target.height)
        if (queueShown && stage == IslandStage.Line) {
            val bx = if (spec.growDirection > 0) left + target.width + bubbleGapPx else left - bubbleGapPx - queueWidthPx
            bounds = IntRect(minOf(bounds.left, bx), bounds.top, maxOf(bounds.right, bx + queueWidthPx), maxOf(bounds.bottom, surfaceTopPx + bubbleSizePx))
        }
        val shownSlots = slots.filter { it.shown }
        if (bubbleOnlyLayout && shownSlots.isNotEmpty()) {
            val xs = shownSlots.map {
                val bx = when {
                    shownSlots.size < 2 -> windowWidth / 2 - it.widthPx / 2
                    it.right -> windowWidth / 2 + bubbleGapPx / 2
                    else -> windowWidth / 2 - bubbleGapPx / 2 - it.widthPx
                }
                bx to bx + it.widthPx
            }
            bounds = IntRect(xs.minOf { it.first }, surfaceTopPx, xs.maxOf { it.second }, surfaceTopPx + bubbleSizePx)
        } else {
            shownSlots.forEach {
                val bx = if (it.right) left + target.width + bubbleGapPx else left - bubbleGapPx - it.widthPx
                bounds = IntRect(minOf(bounds.left, bx), bounds.top, maxOf(bounds.right, bx + it.widthPx), maxOf(bounds.bottom, surfaceTopPx + bubbleSizePx))
            }
        }
        if (queueShown && stage == IslandStage.Expanded && pillSize != IntSize.Zero) {
            val pillLeft = left + (target.width - pillSize.width) / 2
            bounds = IntRect(
                minOf(bounds.left, pillLeft),
                bounds.top,
                maxOf(bounds.right, pillLeft + pillSize.width),
                bounds.bottom + with(density) { 2.dp.roundToPx() } + pillSize.height,
            )
        }
        if (attachmentShown && attachmentSize != IntSize.Zero) {
            val ax = left + (target.width - attachmentSize.width) / 2
            bounds = IntRect(
                minOf(bounds.left, ax),
                bounds.top,
                maxOf(bounds.right, ax + attachmentSize.width),
                bounds.bottom + attachmentGapPx + attachmentSize.height,
            )
        }
        onTargetBoundsChanged(bounds)
    }

    LaunchedEffect(stage) {
        if (stage == IslandStage.Expanded) IslandShade.close()
    }
    val gulp = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        snapshotFlow { !IslandShade.isOpen && IslandShade.pull >= GULP_AT }.collect { swallowed ->
            if (swallowed) launch { gulp.animateTo(0f, motionSpring(0.32f, 420f), initialVelocity = GULP_VELOCITY) }
        }
    }
    val opened = stage == IslandStage.Expanded || stage == IslandStage.Line
    SideEffect { if (opened && target.height > 0) openSize[0] = target }
    LaunchedEffect(opened) {
        if (opened || openSize[0] == IntSize.Zero || stage != IslandStage.Compact) return@LaunchedEffect
        val open = openSize[0]
        val strength = collapseStrength()
        openSize[0] = IntSize.Zero
        snapshotFlow {
            val floorHeight = compactSize.height.coerceAtLeast(minSurfaceHeight)
            val floorWidth = compactSize.width.coerceAtLeast(minSurfaceWidth)
            liveSurfaceHeight.intValue <= floorHeight + (open.height - floorHeight).coerceAtLeast(0) * (1f - GULP_AT) + 1 &&
                liveSurfaceWidth.intValue <= floorWidth + (open.width - floorWidth).coerceAtLeast(0) * (1f - GULP_AT) + 1
        }.first { it }
        IslandHaptics.collapseEnd(context, strength)
    }
    val fullyExpanded = stage == IslandStage.Expanded
    LaunchedEffect(fullyExpanded) {
        if (!fullyExpanded || inspection) return@LaunchedEffect
        withFrameNanos {}
        snapshotFlow {
            val floor = compactSize.height.coerceAtLeast(minSurfaceHeight)
            expandedHeight[0] > floor && liveSurfaceHeight.intValue >= floor + (expandedHeight[0] - floor) * EXPANDED_AT
        }.first { it }
        IslandHaptics.collapseEnd(context, expandStrength(expandedHeight[0]))
    }

    val queuePresence = animateFloatAsState(if (queueShown) 1f else 0f, IslandMotion.expressiveFastEffects(), label = "queuePresence")
    val queueBond = remember {
        LiquidBond("queue", presence = {
            queuePresence.value * (1f - queueBelow.value * 2f).coerceIn(0f, 1f) * (1f - collapse.value).coerceIn(0f, 1f)
        })
    }

    var surfaceOwner by remember { mutableStateOf<String?>(null) }
    val activeOwner = if (layeredSurface) state.focusedKey else surfaceOwner
    SideEffect { if (layeredSurface) surfaceOwner = state.focusedKey }
    val reportedAccents = remember { mutableStateMapOf<String, Color>() }
    LaunchedEffect(surfaceOwner, key, state.items.keys) {
        val owner = surfaceOwner ?: return@LaunchedEffect
        val replaced = (stage == IslandStage.Expanded || stage == IslandStage.Line) && key.itemKey != owner
        if (!replaced && stage != IslandStage.Hidden && owner in state.items) return@LaunchedEffect
        if (!replaced) {
            snapshotFlow { !visible || liveSurfaceHeight.intValue <= compactSize.height.coerceAtLeast(minSurfaceHeight) + 1 }
                .first { it }
        }
        if (surfaceOwner == owner) surfaceOwner = null
    }

    fun hasDetachedSurface(): Boolean {
        val owner = activeOwner ?: return false
        return when (key.stage) {
            IslandStage.Expanded, IslandStage.Line -> key.itemKey == owner
            IslandStage.Compact, IslandStage.Hidden -> true
        }
    }
    fun detachedAmount(): Float = if (hasDetachedSurface()) {
        visualExpansionAmount(
            IntSize(liveSurfaceWidth.intValue, liveSurfaceHeight.intValue),
            IntSize(compactSize.width.coerceAtLeast(minSurfaceWidth), compactSize.height.coerceAtLeast(minSurfaceHeight)),
            visualExpandedSize,
        )
    } else {
        0f
    }
    fun visualFrame(): IslandVisualFrame {
        val bounds = visualBounds
        val shellAlpha = (if (visible) 1f else 0f) *
            (1f - if (bubbleOnlyLayout) bubblesProgress() else 0f)
        val cameraCenter = cameraGeometry?.let {
            Offset(it.centerX - islandDrawViewport(it).left, it.centerY)
        } ?: Offset(windowWidth / 2f, with(density) { (targetSpec.surfaceTop + targetSpec.compactHeight / 2).toPx() })
        val cameraRadius = cameraGeometry?.let { if (it.hasCamera) it.radius else 0f }
            ?: with(density) { targetSpec.cameraDiameter.toPx() / 2f }
        val corner = surfaceCornerPx(bounds.height, compactHeightPx, expandedCornerPx, attachmentSeam(), seamCornerPx)
        return IslandVisualFrame(
            bounds,
            corner,
            if (bounds.width > 0f && bounds.height > 0f && hasDetachedSurface()) shellAlpha else 0f,
            if (layeredSurface) surfacePulse.value else 0f,
            cameraCenter,
            cameraRadius,
            bottomCornerRadius = seamCorner(corner, seamCornerPx, attachmentSeam()),
        )
    }

    CompositionLocalProvider(
        LocalLiquidField provides liquidField,
        LocalDismissPull provides remember { { dismissPull.value } },
        LocalIslandCellSize provides spec.cellSize,
        LocalBubbleIconFraction provides (0.72f + ((6.dp - spec.contentGap) * 2) / spec.compactHeight).coerceIn(0.5f, 0.82f),
        LocalIslandIconColor provides iconColor,
        LocalIslandTextColor provides if (targetSpec.themedText) pastelOf(iconColor) else null,
    ) {
    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { windowWidth = it.width }
            .onGloballyPositioned { visualRootCoordinates = it }
            .pointerInput(stage) {
                if (stage != IslandStage.Expanded) return@pointerInput
                detectTapGestures { actions.onCollapse() }
            },
    ) {
        activeOwner?.let { owner ->
            val ownerItem = state.items[owner] ?: lastItems[owner]
            val glow by animateColorAsState(
                spec.glowColor ?: reportedAccents[owner] ?: ownerItem?.accent ?: islandAccent(),
                label = "islandSurfaceGlow",
            )
            val geometry = { visualFrame().let { MediaVisualGeometry(it.bounds, it.cornerRadius, it.bottomCornerRadius) } }
            val camera = { visualFrame().let { MediaCameraGeometry(it.cameraCenter, it.cameraRadius) } }
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    alpha = visualFrame().alpha
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                },
            ) {
                if (spec.backdropBlur) {
                    IslandBackdropBlur({ visualFrame() }, with(density) { spec.backdropBlurRadius.toPx() }, Modifier.matchParentSize())
                }
                MediaSurface(glow, spec.expandedCorner, { visualFrame().pulse }, geometry, camera, Modifier.matchParentSize(), transparent = spec.transparency, transparencyIntensity = spec.transparencyIntensity, progressiveBlur = spec.progressiveBlur, glowIntensity = spec.glowIntensity, glowSize = spec.glowSize)
                if (spec.neuralExpressive && (spec.neuralExpressiveAlways || ownerItem?.expandedParticles == true)) {
                    GeminiParticlePill(
                        modifier = Modifier.matchParentSize(),
                        color = glow,
                        cornerRadius = spec.expandedCorner,
                        activation = { visualFrame().pulse },
                        geometry = geometry,
                        protectedCamera = camera,
                    )
                }
            }
        }
        val sweepStep by rememberStepped { sweepAlpha.value }
        val outlineFade = (1f - bond) * (1f - sweepStep)
        val liveOutline = outlineFor(outlineFade)
        LiquidBridges(
            liquidField,
            metaball = true,
            outlineColor = liveOutline,
            outlineThickness = spec.outlineThickness * (0.35f + 0.65f * outlineAlpha),
        )
        val pillGapPx = with(density) { 8.dp.roundToPx() }
        AnimatedVisibility(
            visible = queueShown,
            enter = if (stage == IslandStage.Expanded) EnterTransition.None else fadeIn(IslandMotion.contentIn()),
            exit = if (stage == IslandStage.Expanded || queueMostlyBelow) {
                fadeOut(motionTween(1, delayMillis = 460))
            } else {
                fadeOut(IslandMotion.contentOut())
            },
        ) {
            
            Box(Modifier.fillMaxSize()) {
                val t = { queueBelow.value.coerceIn(0f, 1f) }
                fun Modifier.queueSlot(fromScale: Float, toScale: Float, slides: Boolean = false, alphaOf: (Float) -> Float) =
                    layout { measurable, constraints ->
                        val p = measurable.measure(Constraints())
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            val w = visibleWidth()
                            val sideX = queueX(w) + queueWidthLive() / 2f
                            val sideY = surfaceTopPx + bubbleSizePx / 2f
                            val belowX = surfaceLeft(w) + w / 2f
                            val belowY = surfaceTopPx - edgeShift.floatValue + liveSurfaceHeight.intValue + attachmentDrop() + pillGapPx + p.height / 2f
                            val k = t()
                            val cx = sideX + (belowX - sideX) * k
                            val cy = sideY + (belowY - sideY) * k
                            val reveal = if (slides) {
                                minOf(pillReveal.value, pillGate(), 1f - collapse.value).coerceIn(0f, 1f)
                            } else {
                                1f
                            }
                            val hiddenY = surfaceTopPx - edgeShift.floatValue + liveSurfaceHeight.intValue / 2f
                            val lift = if (slides) IslandExpandedQueue.lift.value else 0f
                            val y = (if (slides) hiddenY + (cy - hiddenY) * reveal else cy) - lift * (p.height / 2f + pillGapPx)
                            val fit = if (slides && p.width > 0 && p.height > 0) {
                                minOf(1f, w * 0.9f / p.width, liveSurfaceHeight.intValue * 0.9f / p.height)
                            } else {
                                1f
                            }
                            p.placeWithLayer((cx - p.width / 2f).roundToInt(), (y - p.height / 2f).roundToInt()) {
                                val s = (fromScale + (toScale - fromScale) * k) * (fit + (1f - fit) * reveal) * (1f - 0.5f * lift)
                                scaleX = s
                                scaleY = s
                                alpha = (if (slides) alphaOf(k) else alphaOf(k) * (1f - collapse.value).coerceIn(0f, 1f)) * (1f - lift)
                                compositingStrategy = CompositingStrategy.ModulateAlpha
                            }
                        }
                    }
                val queueModifier = Modifier
                    .queueSlot(1f, 0.6f) { k -> (1f - k * 2f).coerceIn(0f, 1f) }
                    .pillShadow(spec, { shadowAccent }, { shadowFactor.value * shadowPresence() }, { shadowIntensity.value })
                    .pointerInput(Unit) {
                        detectTapGestures {
                            if (currentState.stage != IslandStage.Line) return@detectTapGestures
                            IslandHaptics.tap(context)
                            if (currentState.focused?.queue != null) {
                                actions.onAdvance()
                            } else {
                                lastQueuedIcons.firstOrNull()?.onSelect?.invoke()
                            }
                        }
                    }
                IslandQueueCount(
                    count = lastQueuedIcons.size,
                    size = spec.compactHeight,
                    outlineColor = outlineFor(1f),
                    outlineThickness = spec.outlineThickness,
                    modifier = queueModifier,
                    bond = queueBond,
                )
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(baseDensity.density * spec.carouselScale, baseDensity.fontScale)) {
                    val slot = Modifier
                        .queueSlot(0.5f, 1f, slides = true) { k -> ((k - 0.3f) / 0.7f).coerceIn(0f, 1f) }
                        .onSizeChanged { pillSize = it }
                    val stackPill: @Composable (Modifier) -> Unit = { modifier ->
                        IslandStackPill(
                            icons = lastFullStack,
                            selectedKey = lastFullStack.firstOrNull { it.current }?.key,
                            iconSize = 30.dp,
                            interactive = stage == IslandStage.Expanded && !IslandExpandedQueue.hidden,
                            outlineColor = outlineFor(1f),
                            outlineThickness = spec.outlineThickness,
                            accent = focusedItem?.queueAccent,
                            reversed = bubbleRight,
                            onClearAll = if (foreignStack.isNotEmpty()) foreignStackOwner?.onClearAll else focusedItem?.onClearAll,
                            onSnoozeAll = if (foreignStack.isNotEmpty()) null else focusedItem?.onSnoozeAll,
                            onInteraction = actions::onInteraction,
                            onExpandAll = if (
                                stage == IslandStage.Expanded &&
                                (foreignStackOwner?.key ?: focusedItem?.key) == NotificationsPlugin.ITEM_KEY
                            ) {
                                {
                                    IslandShade.open(surfaceTopPx - edgeShift.floatValue + liveSurfaceHeight.intValue + pillGapPx)
                                    actions.onCollapse()
                                }
                            } else {
                                null
                            },
                            modifier = modifier,
                        )
                    }
                    val shadow = Modifier.pillShadow(spec, { shadowAccent }, { shadowFactor.value * shadowPresence() }, { shadowIntensity.value })
                    if (!lastBriefPill) {
                        stackPill(slot.then(shadow))
                    } else {
                        Box(slot) {
                            BriefMoreRow(
                                items = lastBriefMore,
                                maxWidth = with(LocalDensity.current) { (spec.expandedWidth.value * baseDensity.density).toDp() },
                                shadow = shadow,
                                outlineColor = outlineFor(1f),
                                outlineThickness = spec.outlineThickness,
                                onInteraction = actions::onInteraction,
                                stack = if (lastFullStack.isEmpty()) null else ({ stackPill(Modifier) }),
                            )
                        }
                    }
                }
            }
        }
        val attachmentGlow by animateColorAsState(
            spec.glowColor ?: focusedItem?.let { reportedAccents[it.key] ?: it.accent } ?: islandAccent(),
            label = "attachmentGlow",
        )
        IslandAttachmentSlot(
            attachment = attachment,
            shown = attachmentShown,
            presence = { attachmentPresence.value },
            widthPx = with(density) { (spec.expandedWidth + spec.expandedOutset * 2).roundToPx() },
            centerX = { val w = visibleWidth(); surfaceLeft(w) + w / 2f },
            top = { surfaceTopPx - edgeShift.floatValue + liveSurfaceHeight.intValue + attachmentGapPx },
            collapse = { collapse.value },
            outlineColor = outlineFor(1f),
            outlineThickness = spec.outlineThickness,
            onSizeChanged = { attachmentSize = it },
            glow = attachmentGlow,
            spec = spec,
            active = focusedItem?.attachmentActive ?: false,
            positionMs = focusedItem?.attachmentPositionMs,
        )
        val bondedSlots = slots.filter { it.data != null && it.mostlyShown }
        if (bond > 0.001f && bondedSlots.isNotEmpty()) {
            Box(
                Modifier
                    .layout { measurable, constraints ->
                        val w = visibleWidth()
                        val surfaceStart = surfaceLeft(w)
                        var left = if (bubbleOnlyLayout) Int.MAX_VALUE else surfaceStart
                        var right = if (bubbleOnlyLayout) Int.MIN_VALUE else surfaceStart + w
                        bondedSlots.forEach {
                            val bubbleStart = when {
                                bubbleOnlyLayout -> bubbleOnlyX(it).roundToInt()
                                else -> pulledBubbleX(it, if (it.tucking) liveBubbleX(it, w) else bubbleX(it, w))
                            }
                            left = minOf(left, bubbleStart)
                            right = maxOf(right, bubbleStart + it.widthLive())
                        }
                        val body = measurable.measure(Constraints.fixed((right - left).coerceAtLeast(0), compactHeightPx.roundToInt()))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            body.place(left, surfaceTopPx - (surfaceTopPx * bond + hideLift()).roundToInt())
                        }
                    }
                    .graphicsLayer { alpha = bond }
                    .drawBehind {
                        val r = size.height / 2f
                        drawRoundRect(Color.Black, cornerRadius = CornerRadius(r))
                        drawRect(Color.Black, size = Size(size.width, r))
                        val f = compactHeightPx * 0.4f
                        val leftFillet = Path().apply {
                            moveTo(-f, 0f)
                            lineTo(0f, 0f)
                            lineTo(0f, f)
                            arcTo(Rect(Offset(-f, f), f), 0f, -90f, false)
                            close()
                        }
                        val rightFillet = Path().apply {
                            moveTo(size.width + f, 0f)
                            lineTo(size.width, 0f)
                            lineTo(size.width, f)
                            arcTo(Rect(Offset(size.width + f, f), f), 180f, 90f, false)
                            close()
                        }
                        drawPath(leftFillet, Color.Black)
                        drawPath(rightFillet, Color.Black)
                    },
            )
        }
        @Composable
        fun BubbleLayer(slot: IslandBubbleSlot) {
            val bubbleData = slot.data
            if (bubbleData != null && slot.present) {
                val dragX = remember { Animatable(0f) }
                val shadowIn = remember { Animatable(0f) }
                val settled by remember(slot) { derivedStateOf { slot.catchUp.value > 0.99f } }
                LaunchedEffect(settled) {
                    shadowIn.animateTo(if (settled) 1f else 0f, motionTween(durationMillis = if (settled) 1200 else 150))
                }
                val liveBubble by rememberUpdatedState(bubbleData)
                val hold = remember { Animatable(0f) }
                val bubblePress = remember { Animatable(0f) }
                LaunchedEffect(bubbleData) { if (dragX.value != 0f) dragX.snapTo(0f) }
                val bubbleBond = remember {
                    LiquidBond(slot.id, presence = {
                        when {
                            bubbleOnlyLive || slot.tucking || !slot.shown || currentState.stage == IslandStage.Hidden -> slot.catchUp.value.coerceIn(0f, 1f)
                            slot.catchUp.isRunning -> 1f
                            else -> 0f
                        }
                    })
                }
                val bubbleLiquid = rememberLiquidBody(LiquidSpec.Droplet, bubbleBond, liquidField)
                val towardCamera = if (slot.right) -1f else 1f
                val maxDrag = with(density) { 56.dp.toPx() }
                val threshold = with(density) { 28.dp.toPx() }
                Box(Modifier.fillMaxSize()) {
                    if (slot.tucking && slot.absorbing && !bubbleOnlyLayout) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .drawBehind {
                                    val m = (1f - slot.catchUp.value).coerceIn(0f, 1f)
                                    val w = visibleWidth()
                                    val h = liveSurfaceHeight.intValue.toFloat()
                                    if (w <= 0 || h <= 0f) return@drawBehind
                                    val fromL = if (bubbleOnlyLayout) {
                                        bubbleOnlyX(slot)
                                    } else {
                                        bubbleX(slot, slot.anchorWidth.takeIf { it > 0 && collapse.value <= 0f } ?: w).toFloat()
                                    }
                                    val fromT = surfaceTopPx - surfaceTopPx * bond
                                    val toL = surfaceLeft(w).toFloat()
                                    val toT = surfaceTopPx - edgeShift.floatValue - surfaceTopPx * bond
                                    val l = fromL + (toL - fromL) * m
                                    val t = fromT + (toT - fromT) * m
                                    val r = fromL + slot.widthLive() + (toL + w - fromL - slot.widthLive()) * m
                                    val b = fromT + bubbleSizePx + (toT + h - fromT - bubbleSizePx) * m
                                    val corner = bubbleSizePx / 2f + (surfaceCornerPx(h, compactHeightPx, expandedCornerPx) - bubbleSizePx / 2f) * m
                                    drawRoundRect(Color.Black, Offset(l, t), Size(r - l, b - t), CornerRadius(corner))
                                },
                        )
                    }
                    CompositionLocalProvider(
                        LocalBubbleIconFraction provides (0.72f + ((6.dp - spec.contentGap) * 2) / spec.compactHeight).coerceIn(0.5f, 0.82f),
                    ) {
                    IslandSideBubble(
                        ownerKey = slot.lastKey,
                        bubbleFor = { slot.known[it] },
                        size = spec.compactHeight,
                        outlineColor = outlineFor(1f),
                        outlineThickness = spec.outlineThickness,
                        maxIcons = slot.maxIcons,
                        overflow = slot.data?.overflow ?: com.sameerasw.essentials.island.model.QueueOverflow.Number,
                        spread = { slot.catchUp.value.coerceAtMost(1f) * (1f - dismissPull.value.coerceIn(0f, 1f)) },
                        gatherToEnd = spec.growDirection <= 0,
                        side = if (spec.growDirection == 0) slot::side else null,
                        sideTarget = slot.right,
                        travel = { (visibleWidth() + bondedGapPx() * 2 + slot.widthLive()).toFloat() },
                        modifier = Modifier
                            .offset {
                                if (bubbleOnlyLayout) {
                                    IntOffset((bubbleOnlyX(slot) + dragX.value).roundToInt(), surfaceTopPx - (surfaceTopPx * bond + hideLift()).roundToInt())
                                } else {
                                    IntOffset(pulledBubbleX(slot, liveBubbleX(slot, visibleWidth())) + dragX.value.roundToInt(), surfaceTopPx - (surfaceTopPx * bond + hideLift()).roundToInt())
                                }
                            }
                            .liquid(bubbleLiquid) { dismissPull.value <= 0f }
                            .graphicsLayer {
                                val absorbing = slot.tucking && slot.absorbing
                                val fades = bubbleOnlyLayout || stage == IslandStage.Hidden || slot.tucking || !slot.shown
                                val appear = when {
                                    absorbing -> ((slot.catchUp.value - 0.65f) / 0.35f).coerceIn(0f, 1f)
                                    fades -> slot.catchUp.value.coerceIn(0f, 1f)
                                    else -> 1f
                                }
                                alpha = (1f - (abs(dragX.value) / maxDrag).coerceIn(0f, 0.8f)) * appear
                                compositingStrategy = CompositingStrategy.ModulateAlpha
                                val appearScale = (if (fades && !absorbing && dismissPull.value <= 0f) 0.6f + 0.4f * appear else 1f) *
                                    (1f + 0.08f * bubblePress.value)
                                scaleX = appearScale
                                scaleY = appearScale
                                val bubbleW = slot.widthLive().coerceAtLeast(1).toFloat()
                                val gatherX = (bubbleSizePx / 2f / bubbleW).coerceIn(0f, 1f)
                                val leftOrigin = if (spec.growDirection <= 0) 1f - gatherX else gatherX
                                transformOrigin = TransformOrigin(leftOrigin + (gatherX - leftOrigin) * slot.side(), 0.5f)
                                if (dismissPull.value >= DISMISS_TUCKED) alpha = 0f
                            }
                            .pillShadow(spec, { shadowAccent }, { shadowFactor.value * shadowPresence() }, { shadowIntensity.value * shadowIn.value })
                            // Watched before the icons see it, so the hold works anywhere on the bubble
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    if (liveBubble.priority != SideBubblePriority.NOTIFICATION || IslandShade.host == null) {
                                        return@awaitEachGesture
                                    }
                                    var opened = false
                                    val holding = scope.launch {
                                        delay(HOLD_DELAY_MS)
                                        IslandHaptics.holdRumbleStart(context, HOLD_MS.toLong())
                                        hold.animateTo(1f, motionTween(HOLD_MS, easing = FastOutSlowInEasing))
                                        opened = true
                                        IslandHaptics.holdRumbleStop(context)
                                        IslandHaptics.longPress(context)
                                        IslandShade.open((surfaceTopPx + bubbleSizePx).toFloat())
                                        hold.animateTo(0f, IslandMotion.expressiveDefaultSpatial())
                                    }
                                    while (true) {
                                        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                                        if (opened) change.consume()
                                        if (!change.pressed) break
                                        if (!opened && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                                    }
                                    if (!opened) {
                                        holding.cancel()
                                        IslandHaptics.holdRumbleStop(context)
                                        scope.launch { hold.animateTo(0f, IslandMotion.expressiveFastSpatial()) }
                                    }
                                }
                            }
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        val downAt = android.os.SystemClock.uptimeMillis()
                                        val downJob = scope.launch { bubblePress.animateTo(1f, motionSpring(0.55f, 520f)) }
                                        try {
                                            tryAwaitRelease()
                                        } finally {
                                            downJob.cancel()
                                            scope.launch {
                                                val rem = CompactJellyState.PRESS_MIN_MS - (android.os.SystemClock.uptimeMillis() - downAt)
                                                if (rem > 0L) delay(rem)
                                                bubblePress.animateTo(0f, CompactJellyState.JellySpring)
                                            }
                                        }
                                    },
                                    onTap = {
                                        IslandHaptics.tap(context)
                                        slot.absorbing = true
                                        liveBubble.onOpen()
                                        scope.launch {
                                            delay(IslandMotion.COLLAPSE_MS.toLong())
                                            if (!slot.tucking) slot.absorbing = false
                                        }
                                    },
                                )
                            }
                            .pointerInput(spec.swipeDismiss, towardCamera, stage) {
                                val collapseRange = 120.dp.toPx()
                                val tracker = VelocityTracker()
                                val itemDirection = if (spec.swipeDismiss) -towardCamera else towardCamera
                                var islandSwipe: Boolean? = null
                                var travelled = 0f
                                var crossed = false
                                var onLive = false
                                var onWide = false
                                var cycling: Boolean? = null
                                detectHorizontalDragGestures(
                                    onDragStart = { start ->
                                        val icons = liveBubble.icons
                                        val fromCamera = if (slot.right) start.x else size.width - start.x
                                        val frontFactor = icons.firstOrNull()?.widthFactor ?: 1f
                                        val liveWidth = frontFactor + 0.55f * (liveBubble.liveCount - 1)
                                        onWide = liveBubble.liveCount > 1 && frontFactor > 1f && fromCamera <= frontFactor * size.height
                                        onLive = liveBubble.onCycle != null && fromCamera <= liveWidth * size.height
                                        cycling = null
                                        tracker.resetTracking()
                                        islandSwipe = null
                                        travelled = 0f
                                        crossed = false
                                    },
                                    onHorizontalDrag = { change, amount ->
                                        if (onLive) {
                                            cycling = true
                                            change.consume()
                                            travelled -= amount * towardCamera
                                            val now = abs(travelled) > threshold
                                            if (now != crossed) {
                                                crossed = now
                                                if (now) IslandHaptics.thresholdReached(context) else IslandHaptics.thresholdLeft(context)
                                            }
                                            val give = (travelled * 0.3f).coerceIn(-10.dp.toPx(), 10.dp.toPx())
                                            scope.launch { dragX.snapTo(-towardCamera * give) }
                                            return@detectHorizontalDragGestures
                                        }
                                        val toIsland = islandSwipe ?: (!onWide && spec.swipeDismiss && stage == IslandStage.Compact && amount * towardCamera > 0f)
                                        islandSwipe = toIsland
                                        if (toIsland) {
                                            change.consume()
                                            travelled += amount * towardCamera
                                            tracker.addPosition(change.uptimeMillis, Offset(travelled, 0f))
                                            val now = dragDismiss(travelled.coerceAtLeast(0f), collapseRange)
                                            if (now != crossed) {
                                                crossed = now
                                                if (now) IslandHaptics.thresholdReached(context) else IslandHaptics.thresholdLeft(context)
                                            }
                                            return@detectHorizontalDragGestures
                                        }
                                        if (liveBubble.onDismiss == null) return@detectHorizontalDragGestures
                                        change.consume()
                                        val next = dragX.value + amount
                                        val lo = if (itemDirection > 0f) -with(density) { 8.dp.toPx() } else -maxDrag
                                        val hi = if (itemDirection > 0f) maxDrag else with(density) { 8.dp.toPx() }
                                        scope.launch { dragX.snapTo(next.coerceIn(lo, hi)) }
                                    },
                                    onDragEnd = {
                                        if (cycling == true) {
                                            if (abs(travelled) > threshold) liveBubble.onCycle?.invoke(if (travelled > 0f) -1 else 1)
                                            scope.launch { dragX.animateTo(0f, IslandMotion.float()) }
                                            return@detectHorizontalDragGestures
                                        }
                                        if (islandSwipe == true) {
                                            releaseDismiss(crossed, tracker.calculateVelocity().x, collapseRange)
                                            return@detectHorizontalDragGestures
                                        }
                                        scope.launch {
                                            if (dragX.value * itemDirection > threshold) {
                                                IslandHaptics.tap(context)
                                                dragX.animateTo(itemDirection * maxDrag, motionTween(100))
                                                liveBubble.onDismiss?.invoke()
                                            } else {
                                                dragX.animateTo(0f, IslandMotion.float())
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        if (islandSwipe == true) releaseDismiss(false, 0f, collapseRange)
                                        scope.launch { dragX.animateTo(0f, IslandMotion.float()) }
                                    },
                                )
                            },
                    )
                    }
                    if (hold.value > 0f) {
                        Box(
                            Modifier.offset {
                                IntOffset(pulledBubbleX(slot, liveBubbleX(slot, visibleWidth())), surfaceTopPx - (surfaceTopPx * bond + hideLift()).roundToInt())
                            },
                        ) {
                            ShadeHoldPill({ hold.value }, { slot.widthLive() }, spec.compactHeight)
                        }
                    }
                }
            }
        }
        BubbleLayer(mainSlot)
        BubbleLayer(splitSlot)
        val collapseEndTarget = when {
            state.arrangement.visibleItems.isEmpty() -> IntSize(minSurfaceHeight, minSurfaceHeight)
            compactSize != IntSize.Zero -> compactSize
            else -> fallbackCompact
        }
        val collapseEnd by animateIntSizeAsState(collapseEndTarget, IslandMotion.compactSize, label = "collapseEnd")
        SideEffect {
            IslandSurfaceBridge.publishOutline(
                liveOutline?.toArgb(),
                outlineFade,
                if (stage == IslandStage.Expanded) 1f - collapseMix() else 0f,
            )
        }
        // Matches how the surface itself is centred, so content stays put while the width animates
        fun centeredX(space: Int, child: Int): Int = ((windowWidth - child) / 2f).roundToInt() - ((windowWidth - space) / 2f).roundToInt()
        fun compactFloorWidth(): Int =
            if (collapse.value > 0f && previewCompactSize[0] > 0) previewCompactSize[0] else collapseEnd.width
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = spec.surfaceTop)
                .layout { measurable, constraints ->
                    val p = measurable.measure(constraints)
                    layout(p.width, p.height) {
                        val dx = surfaceShiftFor(p.width) + sideShiftPx(p.width)
                        p.place(dx, 0)
                    }
                }
                .offset { IntOffset(shake.value.roundToInt(), (-edgeShift.floatValue - surfaceTopPx * bond - hideLift()).roundToInt()) }
                .compactJelly(jelly, jellyRangePx)
                .islandSwallow { gulp.value }
                .liquid(surfaceLiquid, TransformOrigin(0.5f, 0f)) { false }
                .graphicsLayer {
                    scaleX = 1f - vanish.value
                    scaleY = 1f - vanish.value
                }
                .drawBehind {
                    val surfaceShown = if (bubbleOnlyLayout) 1f - bubblesProgress() else 1f
                    val f = compactHeightPx * 0.4f * bond * surfaceShown
                    if (f <= 0f) return@drawBehind
                    val left = Path().apply {
                        moveTo(-f, 0f)
                        lineTo(0f, 0f)
                        lineTo(0f, f)
                        arcTo(Rect(Offset(-f, f), f), 0f, -90f, false)
                        close()
                    }
                    val right = Path().apply {
                        moveTo(size.width + f, 0f)
                        lineTo(size.width, 0f)
                        lineTo(size.width, f)
                        arcTo(Rect(Offset(size.width + f, f), f), 180f, 90f, false)
                        close()
                    }
                    drawPath(left, Color.Black)
                    drawPath(right, Color.Black)
                }
                .drawBehind {
                    if (!visible) return@drawBehind
                    val bloom = shadowFactor.value * shadowPresence()
                    val shown = (if (bubbleOnlyLayout) 1f - bubblesProgress() else 1f) * bloom * shadowIntensity.value
                    if (shown <= 0f) return@drawBehind
                    val spread = spec.shadowSpread.toPx() * bloom
                    val dy = spec.shadowOffsetY.toPx() * bloom
                    val r = surfaceCornerPx(size.height, compactHeightPx, expandedCornerPx) + spread
                    shadowPaint.color = shadowAccent.copy(alpha = spec.shadowOpacity * shown).toArgb()
                    shadowPaint.maskFilter = shadowBlurCache.filter(spec.shadowBlur.toPx() * bloom)
                    drawContext.canvas.nativeCanvas.drawRoundRect(
                        -spread, -spread + dy, size.width + spread, size.height + spread + dy, r, r, shadowPaint,
                    )
                }
                .drawBehind {
                    val effectP = effectShadow.value * sweepAlpha.value
                    val p = if (effectP > 0f) effectP else if (layeredSurface) 0f else pulse.value
                    val shadowColor = if (effectP > 0f) lastSweepColor else pulseAccent
                    if (shadowColor == null || p <= 0f || !visible) return@drawBehind
                    val spread = spec.pulseSpread.toPx()
                    val dy = spec.pulseOffsetY.toPx()
                    val r = surfaceCornerPx(size.height, compactHeightPx, expandedCornerPx) + spread
                    pulsePaint.color = shadowColor.copy(alpha = spec.pulseOpacity * p).toArgb()
                    pulsePaint.maskFilter = pulseBlur
                    val reach = if (effectP > 0f) size.width * sweep.value else size.width
                    drawContext.canvas.nativeCanvas.drawRoundRect(
                        -spread, -spread + dy, reach + spread, size.height + spread + dy, r, r, pulsePaint,
                    )
                }
                .liquidNecks(liquidField, metaball = true)
                .graphicsLayer {
                    alpha = (if (visible) 1f else 0f) * (1f - if (bubbleOnlyLayout) bubblesProgress() else 0f)
                    // Corner follows the live height/spring via the remembered surfaceShape without per-frame allocations.
                    shape = surfaceShape
                    clip = true
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val edgeBlurPx = if (!layeredSurface && liquidField.gooStrength <= 0.03f && surfaceAnim.morphBlur > 0.15f) {
                            (surfaceAnim.morphBlur * MORPH_BLUR_SHAPE_DP).dp.toPx()
                        } else {
                            0f
                        }
                        renderEffect = surfaceAnim.cachedShapeBlur(edgeBlurPx)
                    }
                }
                .drawBehind {
                    val fill = maxOf(1f - detachedAmount(), collapse.value.coerceIn(0f, 1f))
                    drawRect(Color.Black.copy(alpha = fill))
                }
                .onGloballyPositioned { coordinates ->
                    if (activeOwner != null) {
                        val host = visualRootCoordinates
                        if (host != null && host.isAttached && coordinates.isAttached) {
                            val w = coordinates.size.width.toFloat()
                            val h = coordinates.size.height.toFloat()
                            val p0 = host.localPositionOf(coordinates, Offset.Zero)
                            val p1 = host.localPositionOf(coordinates, Offset(w, 0f))
                            val p2 = host.localPositionOf(coordinates, Offset(0f, h))
                            val p3 = host.localPositionOf(coordinates, Offset(w, h))
                            if (p0.x.isFinite() && p0.y.isFinite() && p1.x.isFinite() && p1.y.isFinite() &&
                                p2.x.isFinite() && p2.y.isFinite() && p3.x.isFinite() && p3.y.isFinite()
                            ) {
                                visualBounds = Rect(
                                    minOf(p0.x, p1.x, p2.x, p3.x),
                                    minOf(p0.y, p1.y, p2.y, p3.y),
                                    maxOf(p0.x, p1.x, p2.x, p3.x),
                                    maxOf(p0.y, p1.y, p2.y, p3.y),
                                )
                            }
                        }
                    }
                    if (coordinates.isAttached) {
                        val b = coordinates.boundsInWindow()
                        IslandSurfaceBridge.publish(
                            b.left, b.top, b.right, b.bottom,
                            surfaceCornerPx(coordinates.size.height.toFloat(), compactHeightPx, expandedCornerPx),
                        )
                    }
                }
                .then(
                    liveOutline
                        // The stroke draws in from hairline to full width as it fades in
                        ?.let { Modifier.border(spec.outlineThickness * (0.35f + 0.65f * outlineAlpha), it, surfaceShape) }
                        ?: Modifier,
                )
                .drawWithContent {
                    drawContent()
                    val a = sweepAlpha.value
                    if (a <= 0f) return@drawWithContent
                    val stroke = 2.dp.toPx()
                    val r = surfaceCornerPx(size.height, compactHeightPx, expandedCornerPx)
                    clipRect(right = size.width * sweep.value) {
                        drawRoundRect(
                            lastSweepColor.copy(alpha = lastSweepColor.alpha * a),
                            topLeft = Offset(stroke / 2f, stroke / 2f),
                            size = Size(size.width - stroke, size.height - stroke),
                            cornerRadius = CornerRadius((r - stroke / 2f).coerceAtLeast(0f)),
                            style = Stroke(stroke),
                        )
                    }
                }
                // Finger-driven shrink sits inside the clip/background so the pill itself follows the drag.
                .layout { measurable, constraints ->
                    val child = measurable.measure(constraints)
                    val t = collapse.value.coerceIn(0f, 1f)
                    val end = if (t > 0f && previewCompactSize[0] > 0) {
                        IntSize(previewCompactSize[0], previewCompactSize[1].coerceAtLeast(minSurfaceHeight))
                    } else {
                        collapseEnd
                    }
                    // Never smaller than the camera, whatever a spring or fling does.
                    val preW = (if (t > 0f) lerp(child.width, end.width, t) else child.width).coerceAtLeast(minSurfaceWidth)
                    val preH = (if (t > 0f) lerp(child.height, end.height, t) else child.height).coerceAtLeast(minSurfaceHeight)
                    val hiding = currentState.stage == IslandStage.Hidden
                    // While hiding, the pill keeps its last visible size until its turn to close into the camera.
                    val baseW = if (hiding && holdSize[0] > 0) holdSize[0] else preW
                    val baseH = if (hiding && holdSize[1] > 0) holdSize[1] else preH
                    val heightProgress = (squash.value / 0.4f).coerceIn(0f, 1f)
                    val widthProgress = widthProgress()
                    val pulled = dismissPull.value.coerceIn(0f, 1f)
                    val w = lerp(lerp(baseW, minSurfaceHeight, widthProgress), minSurfaceHeight, pulled)
                    val h = lerp(baseH, minSurfaceHeight, heightProgress).coerceAtLeast(minSurfaceHeight)
                    if (!hiding) {
                        holdSize[0] = preW
                        holdSize[1] = preH
                    }
                    liveSurfaceHeight.intValue = h
                    liveSurfaceWidth.intValue = w
                    val range = (expandedHeight[0] - minSurfaceHeight).toFloat()
                    val p = if (range > 0f) ((h - minSurfaceHeight) / range).coerceIn(0f, 1f) else 0f
                    edgeShift.floatValue = (outsetPx * p).roundToInt().toFloat()
                    val dw = growTarget[0] - growFrom[0]
                    val dh = growTarget[1] - growFrom[1]
                    if (!growFlags[0] && growFrom[0] > 0 && (abs(dw) > 2 || abs(dh) > 2)) {
                        val pw = if (abs(dw) > 2) ((w - growFrom[0]).toFloat() / dw).coerceIn(0f, 1f) else 1f
                        val ph = if (abs(dh) > 2) ((h - growFrom[1]).toFloat() / dh).coerceIn(0f, 1f) else 1f
                        val prog = minOf(pw, ph)
                        if (prog >= 0.98f) growFlags[0] = true
                        growFlags[1] = !growFlags[0]
                        growProgress.floatValue = if (growFlags[0]) 1f else prog
                    } else {
                        growFlags[1] = false
                        growProgress.floatValue = 1f
                    }
                    val childX = when {
                        spec.growDirection > 0 -> 0
                        spec.growDirection < 0 -> w - child.width
                        else -> centeredX(w, child.width)
                    }
                    val heldX = childX + ((restingShiftPx() + spec.growDirection * (w - cameraSlotPx) / 2f) * pulled).roundToInt()
                    layout(w, h) { child.place(heldX, 0) }
                }
                .onSizeChanged { surfaceSize = it }
                .layout { measurable, constraints ->
                    val p = measurable.measure(constraints)
                    val floorW = if (stage == IslandStage.Compact) maxOf(minSurfaceWidth, compactFloorWidth()) else minSurfaceWidth
                    val tw = p.width.coerceAtLeast(floorW)
                    val th = p.height.coerceAtLeast(minSurfaceHeight)
                    growTarget[0] = tw
                    growTarget[1] = th
                    surfaceAnim.desiredWidth = tw
                    surfaceAnim.desiredHeight = th
                    surfaceAnim.desiredStage = stage
                    val w = if (surfaceAnim.initialized) surfaceAnim.width.value.roundToInt().coerceAtLeast(floorW) else tw
                    val h = if (surfaceAnim.initialized) surfaceAnim.height.value.roundToInt().coerceAtLeast(minSurfaceHeight) else th
                    val x = when {
                        spec.growDirection > 0 -> 0
                        spec.growDirection < 0 -> w - p.width
                        else -> centeredX(w, p.width)
                    }
                    layout(w, h) { p.place(x, 0) }
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        actions.onInteraction()
                        val compact = currentState.stage == IslandStage.Compact
                        val rumble = compact && actions.compactGestures.hasLongPress
                        val holdMs = viewConfiguration.longPressTimeoutMillis
                        compactLongPressed = false
                        if (compact) {
                            IslandHaptics.touchDown(context)
                            scope.launch { jelly.pressDown() }
                        }
                        val ramp = if (rumble) {
                            if (actions.compactGestures.longPressOpensBrief) {
                                IslandHaptics.holdTickRampStart(context, holdMs)
                            } else {
                                IslandHaptics.holdRumbleStart(context, holdMs)
                            }
                            null
                        } else {
                            scope.launch {
                                IslandHaptics.RAMP_DELAYS_MS.forEachIndexed { step, wait ->
                                    delay(wait)
                                    IslandHaptics.longPressRamp(context, step)
                                }
                            }
                        }
                        var holding = true
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull() ?: break
                            if (!change.pressed) break
                            if (holding && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                holding = false
                                ramp?.cancel()
                                if (rumble && !compactLongPressed) IslandHaptics.holdRumbleStop(context)
                            }
                        }
                        ramp?.cancel()
                        // Lifting early cuts the swell; after the press lands it has already finished.
                        if (rumble && holding && !compactLongPressed) IslandHaptics.holdRumbleStop(context)
                        if (compact) scope.launch { jelly.pressUp() }
                    }
                }
                .pointerInput(stage) {
                    if (stage == IslandStage.Hidden) return@pointerInput
                    detectTapGestures(
                        onTap = { handleTap(null) },
                        onLongPress = { handleLongPress(null) },
                    )
                }
                .pointerInput(stage, spec.swipeDismiss, spec.growDirection, cameraSlotPx) {
                    if (stage != IslandStage.Compact) return@pointerInput
                    val collapseRange = 120.dp.toPx()
                    detectCompactGestures(
                        gestures = { actions.compactGestures },
                        jelly = jelly,
                        scope = scope,
                        context = context,
                        isBlocked = { compactLongPressed },
                        cameraDirection = { startX ->
                            val toCamera = windowWidth / 2f - surfaceLeft(size.width) - startX
                            when {
                                !spec.swipeDismiss || abs(toCamera) <= cameraSlotPx / 2f -> 0f
                                toCamera > 0f -> 1f
                                else -> -1f
                            }
                        },
                        onDismissDrag = { pulled -> dragDismiss(pulled, collapseRange) },
                        onDismissRelease = { crossed, velocity -> releaseDismiss(crossed, velocity, collapseRange) },
                    )
                }
                .pointerInput(stage) {
                    if (stage != IslandStage.Line && stage != IslandStage.Expanded) return@pointerInput
                    val collapseRange = 120.dp.toPx()
                    val dismissThreshold = 48.dp.toPx()
                    val flyOff = view.resources.displayMetrics.widthPixels * 0.85f
                    val tracker = VelocityTracker()
                    val peek = stage == IslandStage.Line
                    var startX = 0f
                    var dx = 0f
                    var dy = 0f
                    
                    var sliding = false
                    var dropping = false
                    var axisLocked = false
                    var lockedHorizontal = false
                    val downMode = spec.dismissDown && !peek
                    var switchMode = downMode
                    suspend fun awaitNextContent(focused: IslandItem) {
                        quietContentChange = true
                        val changed = withTimeoutOrNull(IslandMotion.wall(600L)) {
                            snapshotFlow { currentState.focused }.first {
                                it !== focused && (focused.contentId == null || it?.contentId != focused.contentId)
                            }
                        }
                        if (changed == null) quietContentChange = false
                    }
                    fun switchTarget(dir: Float): (() -> Unit)? {
                        val focused = currentState.focused ?: return null
                        val forward = if (mainSlot.sideAnim.targetValue > 0.5f) dir > 0f else dir < 0f
                        val index = focused.stack.indexOfFirst { it.current }
                        if (index >= 0) return focused.stack.getOrNull(if (forward) index + 1 else index - 1)?.onSelect
                        return if (forward) focused.queue?.let { { actions.onAdvance() } } else null
                    }
                    var crossed = false
                    var progress = 0f
                    var collapseBase = 0f
                    var dismissBase = 0f
                    var lastStep = 0f
                    val stepPx = 16.dp.toPx()
                    fun inwardSign(): Float {
                        val cameraX = when {
                            spec.growDirection > 0 -> cameraSlotPx / 2f
                            spec.growDirection < 0 -> size.width - cameraSlotPx / 2f
                            else -> size.width / 2f
                        }
                        return when {
                            startX < cameraX -> 1f
                            startX > cameraX -> -1f
                            else -> if (dx >= 0f) -1f else 1f
                        }
                    }
                    detectDragGestures(
                        onDragStart = { start ->
                            tracker.resetTracking()
                            startX = start.x
                            dx = 0f
                            dy = 0f
                            collapseBase = collapseUneased(collapse.value)
                            dismissBase = dismissOffset.value
                            scope.launch { collapse.stop() }
                            scope.launch { dismissOffset.stop() }
                            scope.launch { dropOffset.stop() }
                            dropping = false
                            axisLocked = false
                            switchMode = downMode || (!peek && currentState.focused?.dismissible != true)
                            lastStep = 0f
                            crossed = false
                            sliding = false
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            dx += amount.x
                            dy += amount.y
                            val inward = dx * inwardSign()
                            if (!axisLocked) {
                                axisLocked = true
                                lockedHorizontal = abs(dx) >= abs(dy)
                            }
                            val horizontal = lockedHorizontal
                            val dismissible = currentState.focused?.dismissible == true
                            val canSwitch = dx != 0f && switchTarget(dx) != null
                            sliding = if (peek) horizontal && inward <= 0f else horizontal
                            carouselDrag = sliding && switchMode && !carouselActive
                            dropping = downMode && !horizontal && dy > 0f
                            val slideFree = if (switchMode) canSwitch else dismissible
                            val slide = dismissBase + if (slideFree) dx else dx * 0.25f
                            val drop = if (dismissible) dy else dy * 0.25f
                            if (sliding) {
                                progress = 0f
                                if (collapse.targetValue != 0f) scope.launch { collapse.animateTo(0f, IslandMotion.release()) }
                                if (dropOffset.targetValue != 0f) scope.launch { dropOffset.animateTo(0f, IslandMotion.fling()) }
                                scope.launch { dismissOffset.snapTo(slide) }
                            } else if (dropping) {
                                progress = 0f
                                if (collapse.targetValue != 0f) scope.launch { collapse.animateTo(0f, IslandMotion.release()) }
                                if (dismissOffset.targetValue != 0f) scope.launch { dismissOffset.animateTo(0f, IslandMotion.fling()) }
                                scope.launch { dropOffset.snapTo(drop) }
                            } else {
                                val pull = if (peek) maxOf(inward, -dy) else -dy
                                progress = (collapseBase + pull / collapseRange).coerceIn(0f, 1f)
                                scope.launch { collapse.animateTo(collapseEased(progress), IslandMotion.collapseFollow()) }
                                if (dismissOffset.targetValue != 0f) scope.launch { dismissOffset.animateTo(0f, IslandMotion.fling()) }
                                if (dropOffset.targetValue != 0f) scope.launch { dropOffset.animateTo(0f, IslandMotion.fling()) }
                            }
                            val now = when {
                                sliding -> abs(slide) > dismissThreshold && slideFree
                                dropping -> drop > dismissThreshold && dismissible
                                else -> progress > COLLAPSE_COMMIT
                            }
                            swipeIntent = when {
                                !now -> null
                                sliding && switchMode -> null
                                sliding || dropping -> SwipeIntent.Dismiss
                                else -> SwipeIntent.Hide
                            }
                            if (now != crossed) {
                                crossed = now
                                if (now) IslandHaptics.thresholdReached(context) else IslandHaptics.thresholdLeft(context)
                            } else {
                                val dist = hypot(dx, dy)
                                if (abs(dist - lastStep) >= stepPx) {
                                    lastStep = dist
                                    IslandHaptics.dragStep(context)
                                }
                            }
                        },
                        onDragEnd = {
                            swipeIntent = null
                            val v = tracker.calculateVelocity()
                            if (sliding && switchMode) {
                                val focused = currentState.focused
                                val flung = abs(v.x) > 1000f && sign(v.x) == sign(dismissOffset.value)
                                val dir = if (dismissOffset.value > 0f) 1f else -1f
                                val target = switchTarget(dir)
                                val commit = target != null && focused != null && (crossed || flung)
                                val width = size.width.toFloat().coerceAtLeast(1f)
                                scope.launch {
                                    if (!commit || focused == null || target == null) {
                                        dismissOffset.animateTo(0f, IslandMotion.fling(), initialVelocity = v.x)
                                        carouselDrag = false
                                        return@launch
                                    }
                                    IslandHaptics.commit(context)
                                    carouselStart = dismissOffset.value
                                    carouselDir = dir
                                    carouselReady = false
                                    carouselProgress.snapTo(0f)
                                    carouselActive = true
                                    carouselDrag = false
                                    dismissOffset.snapTo(0f)
                                    target()
                                    actions.onInteraction()
                                    try {
                                        coroutineScope {
                                            launch {
                                                awaitNextContent(focused)
                                                carouselReady = true
                                            }
                                            val remaining = abs(dir * width - carouselStart).coerceAtLeast(1f)
                                            carouselProgress.animateTo(
                                                1f,
                                                spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
                                                initialVelocity = (abs(v.x) / remaining).coerceAtMost(6f),
                                            )
                                        }
                                    } finally {
                                        carouselActive = false
                                        carouselReady = false
                                        carouselProgress.snapTo(0f)
                                    }
                                }
                            } else if (dropping) {
                                val focused = currentState.focused
                                val flung = v.y > 1500f
                                val commit = focused?.dismissible == true && (crossed || flung)
                                scope.launch {
                                    if (!commit || focused == null) {
                                        dropOffset.animateTo(0f, IslandMotion.fling(), initialVelocity = v.y)
                                        return@launch
                                    }
                                    IslandHaptics.commit(context)
                                    val target = size.height.toFloat()
                                    val remaining = abs(target - dropOffset.value)
                                    val speed = maxOf(v.y, 2500f)
                                    val throwMs = (remaining / speed * 1000f).toInt().coerceIn(90, 200)
                                    dropOffset.animateTo(target, tween(throwMs, easing = LinearEasing))
                                    if (focused.queue != null) {
                                        actions.onDismiss()
                                        awaitNextContent(focused)
                                        dropOffset.snapTo(target * 0.3f)
                                        dropOffset.animateTo(0f, IslandMotion.fling())
                                    } else {
                                        dismissCommitted = true
                                        actions.onDismiss()
                                        dropOffset.snapTo(0f)
                                    }
                                }
                            } else if (sliding) {
                                val focused = currentState.focused
                                val flung = abs(v.x) > 1500f
                                val dir = if ((if (flung) v.x else dismissOffset.value) > 0f) 1f else -1f
                                val commit = focused?.dismissible == true && (crossed || flung)
                                scope.launch {
                                    if (!commit || focused == null) {
                                        dismissOffset.animateTo(0f, IslandMotion.fling(), initialVelocity = v.x)
                                        return@launch
                                    }
                                    IslandHaptics.commit(context)
                                    val next = focused.queue?.next
                                    val travel = if (next != null) surfaceSize.width.toFloat().coerceAtLeast(1f) else flyOff
                                    val remaining = abs(dir * travel - dismissOffset.value)
                                    val speed = maxOf(abs(v.x), 2500f)
                                    val throwMs = (remaining / speed * 1000f).toInt().coerceIn(90, 200)
                                    val throwSpec = tween<Float>(throwMs, easing = LinearEasing)
                                    if (focused.queue != null) {
                                        pinnedReveal = next
                                        try {
                                            if (next != null) {
                                                dismissOffset.animateTo(dir * travel, IslandMotion.fling(), initialVelocity = v.x)
                                            } else {
                                                dismissOffset.animateTo(dir * travel, throwSpec)
                                            }
                                            actions.onDismiss()
                                            awaitNextContent(focused)
                                        } finally {
                                            dismissOffset.snapTo(0f)
                                            pinnedReveal = null
                                        }
                                    } else {
                                        dismissOffset.animateTo(dir * travel, throwSpec)
                                        dismissCommitted = true
                                        actions.onDismiss()
                                        dismissOffset.snapTo(0f)
                                    }
                                }
                            } else {
                                val pullVelocity = (if (peek) maxOf(v.x * inwardSign(), -v.y) else -v.y) / collapseRange
                                val commit = crossed || pullVelocity > 2f
                                scope.launch {
                                    if (commit) {
                                        IslandHaptics.collapseStart(context, collapseStrength())
                                        collapse.animateTo(1f, IslandMotion.collapseCommit())
                                        dragCommitted = true
                                        actions.onCollapse()
                                    } else {
                                        collapse.animateTo(0f, IslandMotion.release(), initialVelocity = pullVelocity)
                                    }
                                }
                            }
                        },
                        onDragCancel = {
                            swipeIntent = null
                            scope.launch { collapse.animateTo(0f, IslandMotion.release()) }
                            scope.launch {
                                dismissOffset.animateTo(0f, IslandMotion.fling())
                                carouselDrag = false
                            }
                            scope.launch { dropOffset.animateTo(0f, IslandMotion.fling()) }
                        },
                    )
                },
        ) {
            IslandSurfaceBody(
                key = key,
                lastKey = lastKey,
                outgoing = outgoing,
                state = state,
                lastItems = lastItems,
                spec = spec,
                actions = actions,
                dragCommitted = dragCommitted,
                dismissCommitted = dismissCommitted,
                layeredSurface = layeredSurface,
                surfaceSize = { surfaceSize },
                minSurfaceWidth = minSurfaceWidth,
                surfaceAnim = surfaceAnim,
                collapse = collapse,
                dismissOffset = dismissOffset,
                dropOffset = dropOffset,
                wiggle = wiggle,
                contentAlpha = contentAlpha,
                contentMotion = contentMotion,
                outgoingAlpha = outgoingAlpha,
                outgoingMotion = outgoingMotion,
                carouselSnapshot = carouselSnapshot,
                carouselProgress = carouselProgress,
                carouselDrag = carouselDrag,
                carouselActive = carouselActive,
                carouselReady = carouselReady,
                carouselDir = carouselDir,
                carouselStart = carouselStart,
                pinnedReveal = pinnedReveal,
                showDismissReveal = showDismissReveal,
                revealDirection = revealDirection,
                dismissThresholdPx = dismissThresholdPx,
                backdropSlot = backdropSlot,
                backdropSink = backdropSink,
                expandedHeight = expandedHeight,
                layerSizes = layerSizes,
                previewCompactSize = previewCompactSize,
                morphOrigin = morphOrigin,
                morph = morph,
                swipeIntent = swipeIntent,
                showPreview = showPreview,
                contentShiftPx = contentShiftPx,
                contentOriginX = contentOriginX,
                lineInsets = lineInsets,
                inlineQueue = inlineQueue,
                inlineLineQueue = inlineLineQueue,
                mainCompact = mainCompact,
                splitCompact = splitCompact,
                reportedAccents = reportedAccents,
                growGate = ::growGate,
                leaveGate = ::leaveGate,
                edgeCorrection = ::edgeCorrection,
                onTargetSize = { target = it },
                onCompactSize = { compactSize = it },
                onVisualExpandedSize = { visualExpandedSize = it },
                onCellTap = ::handleTap,
                onCellLongPress = ::handleLongPress,
                onSlack = { compactSlack.intValue = it },
                onBaseWidth = { compactBaseWidth.intValue = it },
                onNeed = { main, split ->
                    compactNeed.intValue = main
                    compactNeedSplit.intValue = split
                },
            )
        }
        if (showCameraRing) {
            val ringColor = com.sameerasw.essentials.island.ui.components.islandAccent()
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 2.dp.toPx()
                val radius = spec.compactHeight.toPx() / 2f
                drawCircle(
                    color = ringColor,
                    radius = radius + stroke / 2f,
                    center = Offset(size.width / 2f, spec.surfaceTop.toPx() + radius),
                    style = Stroke(width = stroke),
                )
                val centerX = size.width / 2f
                val top = spec.surfaceTop.toPx()
                val bottom = top + spec.compactHeight.toPx()
                val widths = listOf(
                    spec.lineWidth.toPx() to 1f,
                    spec.peekWidth.toPx() to 0.6f,
                    spec.expandedWidth.toPx() * spec.expandedScale to 0.35f,
                )
                widths.forEach { (width, alpha) ->
                    listOf(centerX - width / 2f, centerX + width / 2f).forEach { x ->
                        drawLine(
                            color = ringColor.copy(alpha = alpha),
                            start = Offset(x, top),
                            end = Offset(x, bottom),
                            strokeWidth = stroke / 2f,
                        )
                    }
                }
            }
        }
    }
    }
}

private const val BOND_DELAY_MS = 3000L
private const val GULP_AT = 0.86f
private const val EXPANDED_AT = 0.97f
private const val MIN_EFFECT = 0.3f
private val FULL_EFFECT_HEIGHT = 360.dp
private const val HOLD_DELAY_MS = 120L
private const val HOLD_MS = 420
private const val GULP_VELOCITY = 13f
private const val ANIMATION_STEPS = 12
private const val MORPH_BLUR_FULL_SPEED = 1200f
private const val MORPH_BLUR_CONTENT_DP = 3.5f
private const val MORPH_BLUR_SHAPE_DP = 1.0f
private const val MORPH_BLUR_MIN_DELTA_DP = 24f
private const val CONTENT_TRANSITION_BLUR_DP = 16.0f

private fun resolveItem(
    key: String?,
    items: Map<String, IslandItem>,
    fallback: Map<String, IslandItem>,
): IslandItem? = if (key == null) null else items[key] ?: fallback[key]

@Composable
private fun BoxScope.IslandSurfaceBody(
    key: ContentKey,
    lastKey: ContentKey,
    outgoing: ContentKey?,
    state: IslandUiState,
    lastItems: Map<String, IslandItem>,
    spec: IslandLayoutSpec,
    actions: IslandActions,
    dragCommitted: Boolean,
    dismissCommitted: Boolean,
    layeredSurface: Boolean,
    surfaceSize: () -> IntSize,
    minSurfaceWidth: Int,
    surfaceAnim: IslandSurfaceAnimator,
    collapse: Animatable<Float, *>,
    dismissOffset: Animatable<Float, *>,
    dropOffset: Animatable<Float, *>,
    wiggle: Animatable<Float, *>,
    contentAlpha: Animatable<Float, *>,
    contentMotion: Animatable<Float, *>,
    outgoingAlpha: Animatable<Float, *>,
    outgoingMotion: Animatable<Float, *>,
    carouselSnapshot: androidx.compose.ui.graphics.layer.GraphicsLayer,
    carouselProgress: Animatable<Float, *>,
    carouselDrag: Boolean,
    carouselActive: Boolean,
    carouselReady: Boolean,
    carouselDir: Float,
    carouselStart: Float,
    pinnedReveal: IslandItem?,
    showDismissReveal: Boolean,
    revealDirection: Float,
    dismissThresholdPx: Float,
    backdropSlot: IslandBackdropSlot,
    backdropSink: IslandBackdropSlot,
    expandedHeight: IntArray,
    layerSizes: MutableMap<Any, IntSize>,
    previewCompactSize: IntArray,
    morphOrigin: FloatArray,
    morph: IslandMorph,
    swipeIntent: SwipeIntent?,
    showPreview: Boolean,
    contentShiftPx: Float,
    contentOriginX: Float,
    lineInsets: Pair<Dp, Dp>,
    inlineQueue: LineLeading,
    inlineLineQueue: Boolean,
    mainCompact: CompactBubble,
    splitCompact: CompactBubble,
    reportedAccents: MutableMap<String, Color>,
    growGate: (Float, Float) -> Float,
    leaveGate: (Float) -> Float,
    edgeCorrection: (IslandStage) -> Float,
    onTargetSize: (IntSize) -> Unit,
    onCompactSize: (IntSize) -> Unit,
    onVisualExpandedSize: (IntSize) -> Unit,
    onCellTap: (String) -> Unit,
    onCellLongPress: (String) -> Unit,
    onSlack: (Int) -> Unit,
    onBaseWidth: (Int) -> Unit,
    onNeed: (Int, Int) -> Unit,
) {
    val item = resolveItem(key.itemKey, state.items, lastItems)
    // The frame the key changes on is drawn before the effect above runs: draw it as the handover's first frame
    // (old content fully visible, new content transparent) instead of flashing the new content.
    val previewing = key.stage == IslandStage.Expanded || key.stage == IslandStage.Line
    val pending = key != lastKey && !(dragCommitted && !previewing)
    val shownOutgoing = (if (pending && lastKey.stage != IslandStage.Hidden && !dismissCommitted) lastKey else outgoing)
        ?.takeIf { it != key }
    val cardCorner = if (key.stage == IslandStage.Expanded) spec.expandedCorner else spec.compactHeight / 2
    val layerAlign = when {
        spec.growDirection > 0 -> Alignment.TopStart
        spec.growDirection < 0 -> Alignment.TopEnd
        else -> Alignment.TopCenter
    }
    val queuedNext = pinnedReveal ?: item?.queue?.next?.takeIf { item.dismissible }
    val slideReveal = queuedNext != null && !spec.dismissDown
    if (showDismissReveal && slideReveal && queuedNext != null) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    val offset = dismissOffset.value
                    translationX = offset - sign(offset) * size.width
                },
            contentAlignment = layerAlign,
        ) {
            StageContent(key.stage, queuedNext, state, spec, actions, interactive = false)
        }
    } else if (showDismissReveal && spec.gestureHints && item?.dismissible == true && !spec.dismissDown) {
        DismissReveal(
            fromStart = revealDirection > 0f,
            progress = { (abs(dismissOffset.value) / dismissThresholdPx).coerceIn(0f, 1f) },
            corner = cardCorner,
            modifier = Modifier.matchParentSize(),
        )
    }
    val backdrop = backdropSlot.content
    if (!layeredSurface && key.stage == IslandStage.Expanded && backdrop != null) {
        Box(
            Modifier
                .layout { measurable, _ ->
                    val sz = surfaceSize()
                    val p = measurable.measure(Constraints.fixed(sz.width.coerceAtLeast(0), sz.height.coerceAtLeast(0)))
                    layout(0, 0) { p.place(0, 0) }
                }
                .graphicsLayer {
                    val sz = surfaceSize()
                    alpha = contentAlpha.value * (1f - collapse.value * 1.6f).coerceIn(0f, 1f) *
                        if (sz.width > 0 && !slideReveal) (1f - abs(dismissOffset.value) / sz.width * 0.6f).coerceIn(0f, 1f) else 1f
                    translationX = dismissOffset.value + wiggle.value
                    val sliding = dismissOffset.value != 0f
                    shape = RoundedCornerShape(if (sliding) cardCorner.toPx() else 0f)
                    clip = sliding
                }
                .drawBehind { if (dismissOffset.value != 0f) drawRect(Color.Black) },
        ) { backdrop() }
    }
    Box(contentAlignment = layerAlign) {
        // Keyed, so the leaving layer keeps its composition (a Line marquee doesn't restart when it becomes outgoing).
        for (layerKey in listOfNotNull(shownOutgoing, key)) key(layerKey) {
            val current = layerKey == key
            val layerModifier = if (current) {
                Modifier
                    .layout { measurable, constraints ->
                        val p = measurable.measure(constraints)
                        if (key.stage == IslandStage.Expanded) {
                            expandedHeight[0] = p.height
                            if (layeredSurface) onVisualExpandedSize(IntSize(p.width, p.height))
                        }
                        layout(p.width, p.height) { p.place(0, 0) }
                    }
                    .onSizeChanged {
                        onTargetSize(it)
                        layerSizes[layerKey] = it
                        if (key.stage == IslandStage.Compact) {
                            onCompactSize(it)
                            if (dragCommitted && previewCompactSize[0] > 0) {
                                previewCompactSize[0] = it.width.coerceAtLeast(minSurfaceWidth)
                                previewCompactSize[1] = it.height
                            }
                        }
                    }
                    .graphicsLayer {
                        val sz = surfaceSize()
                        alpha = (if (pending) 0f else contentAlpha.value) *
                            (if (previewing) 1f - collapse.value * 1.6f else 1f).coerceIn(0f, 1f) *
                            (if (carouselDrag || carouselActive || slideReveal || sz.width <= 0) 1f else (1f - abs(dismissOffset.value) / sz.width * 0.6f).coerceIn(0f, 1f)) *
                            (if (sz.height > 0) (1f - dropOffset.value / sz.height).coerceIn(0f, 1f) else 1f)
                        translationX = if (carouselActive) {
                            carouselStart + (carouselDir * size.width - carouselStart) * carouselProgress.value - carouselDir * size.width
                        } else {
                            dismissOffset.value + wiggle.value
                        }
                        val m = contentMotion.value - if (previewing) collapse.value.coerceIn(0f, 1f) else 0f
                        // Islet-style in-place scale (0.84 -> 1.0 on enter) without vertical slide.
                        val scale = 1f + 0.16f * m.coerceAtMost(0f)
                        scaleX = scale
                        scaleY = scale
                        translationY = edgeCorrection(key.stage) + dropOffset.value
                        transformOrigin = TransformOrigin(contentOriginX, 0.5f)
                        val sliding = !carouselActive && !carouselDrag && (dismissOffset.value != 0f || dropOffset.value != 0f)
                        shape = RoundedCornerShape(if (sliding) cardCorner.toPx() else 0f)
                        clip = sliding
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val b = (surfaceAnim.contentBlur.value * CONTENT_TRANSITION_BLUR_DP + surfaceAnim.morphBlur * MORPH_BLUR_CONTENT_DP).dp.toPx()
                            renderEffect = surfaceAnim.cachedContentBlur(b)
                        }
                    }
                    .drawBehind { if (dismissOffset.value != 0f && backdrop == null && !layeredSurface) drawRect(Color.Black) }
                    .drawWithContent {
                        if (carouselActive) {
                            translate(left = carouselDir * size.width) { drawLayer(carouselSnapshot) }
                            if (carouselReady) drawContent()
                        } else {
                            if (carouselDrag) carouselSnapshot.record { this@drawWithContent.drawContent() }
                            drawContent()
                        }
                    }
            } else {
                Modifier
                    .layout { measurable, _ ->
                        val last = layerSizes[layerKey]
                        val p = measurable.measure(if (last != null) Constraints.fixed(last.width, last.height) else Constraints())
                        val x = when {
                            spec.growDirection > 0 -> 0
                            spec.growDirection < 0 -> -p.width
                            else -> -p.width / 2
                        }
                        layout(0, 0) { p.place(x, 0) }
                    }
                    .graphicsLayer {
                        val m = if (pending) contentMotion.value else outgoingMotion.value
                        alpha = if (pending) contentAlpha.value else outgoingAlpha.value
                        // Islet-style in-place scale-out (1.0 -> 0.90) with full overlapping cross-blur.
                        val scale = 1f - 0.10f * abs(m).coerceIn(0f, 1f)
                        scaleX = scale
                        scaleY = scale
                        translationY = edgeCorrection(layerKey.stage)
                        transformOrigin = TransformOrigin(contentOriginX, 0.5f)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val b = (surfaceAnim.outgoingBlur.value * CONTENT_TRANSITION_BLUR_DP).dp.toPx()
                            renderEffect = surfaceAnim.cachedOutgoingBlur(b)
                        }
                    }
            }
            val layerItem = if (current) item else resolveItem(layerKey.itemKey, state.items, lastItems)
            val layerLayered = layerItem?.expandedSurfaceStyle == ExpandedSurfaceStyle.Layered
            Box(layerModifier) {
                CompositionLocalProvider(
                    LocalIslandBackdropSlot provides if (layerLayered) backdropSink else backdropSlot.takeIf { current },
                    LocalIslandCollapse provides { if (current) collapse.value else 0f },
                    LocalIslandSurfaceAccent provides remember(layerKey, current) { { color: Color -> if (current) layerKey.itemKey?.let { reportedAccents[it] = color } } },
                    LocalLineInset provides if (current) lineInsets else (0.dp to 0.dp),
                    LocalLineLeading provides inlineQueue.takeIf { current && inlineLineQueue },
                    LocalIslandMorph provides remember(layerKey) { IslandMorphLayer(morph, layerKey) },
                ) {
                    StageContent(
                        layerKey.stage, layerItem, state, spec, actions, interactive = current,
                        onCellTap = onCellTap,
                        onCellLongPress = onCellLongPress,
                        bubble = mainCompact,
                        splitBubble = splitCompact,
                        onSlack = { if (current) onSlack(it) },
                        onBaseWidth = { if (current) onBaseWidth(it) },
                        onNeed = { main, split -> if (current) onNeed(main, split) },
                    )
                }
            }
        }
        Spacer(
            Modifier
                .matchParentSize()
                .onGloballyPositioned {
                    val origin = it.boundsInRoot().topLeft
                    morphOrigin[0] = origin.x
                    morphOrigin[1] = origin.y
                }
                .drawBehind { if (morph.running) morph.draw(this, Offset(morphOrigin[0], morphOrigin[1])) },
        )
        SwipeIntentChip(
            intent = if (key.stage == IslandStage.Expanded && spec.gestureHints) swipeIntent else null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = spec.expandedOutset + spec.expandedTopPadding + spec.compactHeight + 4.dp),
        )
        if (previewing && showPreview) {
            // Compact content fades in underneath the finger, so release only has to finish the motion.
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val t = collapse.value.coerceIn(0f, 1f)
                        alpha = ((t - 0.15f) / 0.45f).coerceIn(0f, 1f)
                        val m = 1f - t
                        val scale = 1f + contentScaleFor(IslandStage.Compact) * m
                        scaleX = scale
                        scaleY = scale
                        translationY = contentShiftPx * m + edgeCorrection(IslandStage.Compact)
                        transformOrigin = TransformOrigin(contentOriginX, 0f)
                    },
                contentAlignment = layerAlign,
            ) {
                Box(
                    Modifier.layout { measurable, constraints ->
                        val p = measurable.measure(Constraints(maxHeight = constraints.maxHeight))
                        val empty = state.arrangement.visibleItems.isEmpty() && state.sideBubble == null && state.splitBubble == null
                        previewCompactSize[0] = if (empty) 0 else p.width.coerceAtLeast(minSurfaceWidth)
                        previewCompactSize[1] = p.height
                        layout(p.width, p.height) { p.place(0, 0) }
                    },
                ) {
                    CompactTemplate(
                        state = state,
                        spec = spec,
                        onCellTap = {},
                        onCellLongPress = {},
                        bubble = mainCompact,
                        splitBubble = splitCompact,
                        onSlack = onSlack,
                        onBaseWidth = onBaseWidth,
                        onNeed = onNeed,
                    )
                }
            }
        }
    }
}

@androidx.compose.runtime.Stable
private class IslandSurfaceAnimator(initialCornerPx: Float) {
    val width = Animatable(0f)
    val height = Animatable(0f)
    val corner = Animatable(initialCornerPx)
    val contentBlur = Animatable(0f)
    val outgoingBlur = Animatable(0f)
    var initialized by mutableStateOf(false)
    var desiredWidth by mutableIntStateOf(0)
    var desiredHeight by mutableIntStateOf(0)
    var desiredStage by mutableStateOf<IslandStage?>(null)
    var lastTargetArea = 0f
    var morphBlur by mutableFloatStateOf(0f)

    private var cachedContentRadius = -1f
    private var cachedContentEffect: BlurEffect? = null
    private var cachedOutgoingRadius = -1f
    private var cachedOutgoingEffect: BlurEffect? = null
    private var cachedShapeRadius = -1f
    private var cachedShapeEffect: BlurEffect? = null

    fun cachedContentBlur(radiusPx: Float): BlurEffect? {
        if (radiusPx <= 0.75f) return null
        val q = radiusPx.roundToInt().toFloat()
        if (cachedContentRadius != q || cachedContentEffect == null) {
            cachedContentRadius = q
            cachedContentEffect = BlurEffect(q, q, TileMode.Decal)
        }
        return cachedContentEffect
    }

    fun cachedOutgoingBlur(radiusPx: Float): BlurEffect? {
        if (radiusPx <= 0.75f) return null
        val q = radiusPx.roundToInt().toFloat()
        if (cachedOutgoingRadius != q || cachedOutgoingEffect == null) {
            cachedOutgoingRadius = q
            cachedOutgoingEffect = BlurEffect(q, q, TileMode.Decal)
        }
        return cachedOutgoingEffect
    }

    fun cachedShapeBlur(radiusPx: Float): BlurEffect? {
        if (radiusPx <= 0.5f) return null
        val q = (radiusPx * 2f).roundToInt() / 2f
        if (cachedShapeRadius != q || cachedShapeEffect == null) {
            cachedShapeRadius = q
            cachedShapeEffect = BlurEffect(q, q, TileMode.Decal)
        }
        return cachedShapeEffect
    }
}

@Composable
private fun DriveSurfaceAnimator(
    animator: IslandSurfaceAnimator,
    stage: IslandStage,
    briefFocused: Boolean,
    liveResize: Boolean,
    bubblesResizing: Boolean,
    compactSettled: Boolean,
    snapCollapse: Boolean,
    inspection: Boolean,
    compactHeightPx: Float,
    expandedCornerPx: Float,
    seamCornerPx: Float,
    seam: () -> Float,
    onSettled: () -> Unit,
) {
    val density = LocalDensity.current
    val targetW = animator.desiredWidth
    val targetH = animator.desiredHeight
    val measuredStage = animator.desiredStage
    val shouldSnap = inspection || !animator.initialized || liveResize || snapCollapse || (stage == IslandStage.Compact && bubblesResizing)
    LaunchedEffect(targetW, targetH, measuredStage, stage, briefFocused, liveResize, bubblesResizing, snapCollapse) {
        if (targetW <= 0 || targetH <= 0 || measuredStage != stage) return@LaunchedEffect
        val targetCorner = surfaceCornerPx(targetH.toFloat(), compactHeightPx, expandedCornerPx, seam(), seamCornerPx)
        if (shouldSnap) {
            animator.width.snapTo(targetW.toFloat())
            animator.height.snapTo(targetH.toFloat())
            animator.corner.snapTo(targetCorner)
            animator.lastTargetArea = targetW.toFloat() * targetH.toFloat()
            animator.morphBlur = 0f
            animator.initialized = true
            onSettled()
            return@LaunchedEffect
        }
        val area = targetW.toFloat() * targetH.toFloat()
        val expanding = area >= animator.lastTargetArea - 0.5f
        animator.lastTargetArea = area
        val wSpec: androidx.compose.animation.core.SpringSpec<Float>
        val hSpec: androidx.compose.animation.core.SpringSpec<Float>
        val rSpec: androidx.compose.animation.core.SpringSpec<Float>
        when {
            briefFocused -> {
                wSpec = IslandMotion.steadyAxisSpec()
                hSpec = IslandMotion.steadyAxisSpec()
                rSpec = IslandMotion.steadyAxisSpec()
            }
            stage == IslandStage.Compact && compactSettled -> {
                wSpec = IslandMotion.compactAxisSpec()
                hSpec = IslandMotion.compactAxisSpec()
                rSpec = IslandMotion.compactAxisSpec()
            }
            else -> {
                wSpec = IslandMotion.widthSpec(expanding)
                hSpec = IslandMotion.heightSpec(expanding)
                rSpec = IslandMotion.radiusSpec(expanding)
            }
        }
        coroutineScope {
            launch { animator.width.animateTo(targetW.toFloat(), wSpec) }
            launch { animator.height.animateTo(targetH.toFloat(), hSpec) }
            launch { animator.corner.animateTo(targetCorner, rSpec) }
        }
        onSettled()
    }

    LaunchedEffect(targetW, targetH, measuredStage, shouldSnap) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || shouldSnap || targetW <= 0 || targetH <= 0 || measuredStage != stage) {
            animator.morphBlur = 0f
            return@LaunchedEffect
        }
        val invDensity = 1f / density.density
        val deltaDp = (abs(targetW - animator.width.value) + abs(targetH - animator.height.value)) * invDensity
        if (deltaDp < MORPH_BLUR_MIN_DELTA_DP) {
            animator.morphBlur = 0f
            return@LaunchedEffect
        }
        var lastW = animator.width.value
        var lastH = animator.height.value
        var lastT = withFrameNanos { it }
        while (true) {
            val settled = withFrameNanos { now ->
                val dt = ((now - lastT) / 1_000_000_000f).coerceAtLeast(0.001f)
                lastT = now
                val w = animator.width.value
                val h = animator.height.value
                val speedDp = (abs(w - lastW) + abs(h - lastH)) * invDensity / dt
                lastW = w
                lastH = h
                val wanted = (speedDp / MORPH_BLUR_FULL_SPEED).coerceIn(0f, 1f)
                animator.morphBlur = animator.morphBlur * 0.55f + wanted * 0.45f
                abs(w - targetW) < 0.5f && abs(h - targetH) < 0.5f && animator.morphBlur < 0.02f
            }
            if (settled) break
        }
        animator.morphBlur = 0f
    }
}

@Composable
private fun rememberStepped(read: () -> Float): State<Float> =
    remember { derivedStateOf { (read().coerceIn(0f, 1f) * ANIMATION_STEPS).roundToInt() / ANIMATION_STEPS.toFloat() } }

private fun surfaceCornerPx(height: Float, compactHeightPx: Float, expandedCornerPx: Float, seam: Float = 0f, seamCornerPx: Float = 0f): Float {
    val t = ((height - compactHeightPx) / compactHeightPx).coerceIn(0f, 1f)
    val cap = height / 2f + (height / 2f - seamCornerPx).coerceAtLeast(0f) * seam.coerceIn(0f, 1f)
    return (compactHeightPx / 2f + (expandedCornerPx - compactHeightPx / 2f) * t).coerceAtMost(cap)
}

private fun seamCorner(corner: Float, seamCornerPx: Float, seam: Float): Float = corner + (minOf(seamCornerPx, corner) - corner) * seam

private fun seamedSurfaceOutline(
    size: Size,
    compactHeightPx: Float,
    expandedCornerPx: Float,
    seamCornerPx: Float,
    seam: Float,
    cornerOverride: Float? = null,
): Outline {
    val baseR = cornerOverride?.coerceAtMost(minOf(size.width, size.height) / 2f)
        ?: surfaceCornerPx(size.height, compactHeightPx, expandedCornerPx, seam, seamCornerPx)
    val top = CornerRadius(baseR)
    val bottom = CornerRadius(seamCorner(baseR, seamCornerPx, seam.coerceIn(0f, 1f)))
    return Outline.Rounded(RoundRect(size.toRect(), top, top, bottom, bottom))
}

private fun seamedSurfaceShape(
    compactHeightPx: Float,
    expandedCornerPx: Float,
    seamCornerPx: Float,
    seam: Float,
    cornerOverride: Float? = null,
): Shape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        seamedSurfaceOutline(size, compactHeightPx, expandedCornerPx, seamCornerPx, seam, cornerOverride)
}

private fun bondedShape(progress: Float, compactHeightPx: Float, expandedCornerPx: Float): Shape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val t = ((size.height - compactHeightPx) / compactHeightPx).coerceIn(0f, 1f)
        val r = (compactHeightPx / 2f + (expandedCornerPx - compactHeightPx / 2f) * t).coerceAtMost(size.height / 2f)
        val top = CornerRadius(r * (1f - progress))
        val bottom = CornerRadius(r)
        return Outline.Rounded(RoundRect(size.toRect(), top, top, bottom, bottom))
    }
}

private const val VANISH_MS = 220
private const val SPLIT_OVERSHOOT = 1.15f

private fun lerp(a: Int, b: Int, t: Float): Int = (a + (b - a) * t).roundToInt()

@Composable
private fun DismissReveal(fromStart: Boolean, progress: () -> Float, corner: Dp, modifier: Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(Color.White.copy(alpha = 0.1f))
            .padding(horizontal = 20.dp),
        contentAlignment = if (fromStart) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.graphicsLayer {
                val p = progress()
                alpha = p
                translationX = (if (fromStart) -1f else 1f) * (1f - p) * 12.dp.toPx()
            },
        ) {
            Icon(painterResource(R.drawable.rounded_close_24), contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            TranslatableText(R.string.action_dismiss, style = IslandTextStyles.title)
        }
    }
}

private val IslandStage.rank: Int
    get() = when (this) {
        IslandStage.Hidden -> 0
        IslandStage.Compact -> 1
        IslandStage.Line -> 2
        IslandStage.Expanded -> 3
    }

private fun contentScaleFor(stage: IslandStage, flat: Boolean = false): Float = when (stage) {
    IslandStage.Hidden, IslandStage.Compact -> 0.25f
    IslandStage.Line -> 0.1f
    IslandStage.Expanded -> if (flat) 0f else IslandMotion.CONTENT_SCALE
}

private val NoActions = object : IslandActions {
    override fun onTap(itemKey: String?): Boolean = false
    override fun onLongPress(itemKey: String?) {}
    override fun onCollapse() {}
    override fun onDismiss(): Boolean = false
    override fun onOpenFocused() {}
    override fun onInteraction() {}
    override fun onTextInputChanged(active: Boolean) {}
    override fun onAdvance(): Boolean = false
}

@Composable
private fun StageContent(
    stage: IslandStage,
    item: IslandItem?,
    state: IslandUiState,
    spec: IslandLayoutSpec,
    actions: IslandActions,
    interactive: Boolean,
    onCellTap: (String) -> Unit = {},
    onCellLongPress: (String) -> Unit = {},
    bubble: CompactBubble = CompactBubble(),
    splitBubble: CompactBubble = CompactBubble(),
    onSlack: (Int) -> Unit = {},
    onBaseWidth: (Int) -> Unit = {},
    onNeed: (bubbleSide: Int, splitSide: Int) -> Unit = { _, _ -> },
) {
    val a = if (interactive) actions else NoActions
    when (stage) {
        IslandStage.Hidden -> Spacer(Modifier.size(spec.compactHeight, spec.compactHeight))
        IslandStage.Compact -> {
            val feedback by IslandSlideFeedback.state.collectAsState()
            val takeover = feedback
            if (takeover is SlideFeedback.Level || takeover is SlideFeedback.Sound || (takeover != null && state.arrangement.visibleItems.isEmpty())) {
                SlideFeedbackCompact(takeover, spec)
            } else {
                CompactTemplate(
                    state = state,
                    spec = spec,
                    onCellTap = { if (interactive) onCellTap(it) },
                    onCellLongPress = { if (interactive) onCellLongPress(it) },
                    bubble = bubble,
                    splitBubble = splitBubble,
                    onSlack = onSlack,
                    onBaseWidth = onBaseWidth,
                    onNeed = onNeed,
                )
            }
        }
        IslandStage.Line -> item?.line?.let {
            val inset = LocalLineInset.current
            LineTemplate(it, spec, inset.first, inset.second, leading = LocalLineLeading.current)
        }
            ?: Spacer(Modifier.size(spec.peekWidth, spec.compactHeight))
        IslandStage.Expanded -> item?.let {
            ExpandedHost(
                item = it,
                spec = spec,
                onCollapse = a::onCollapse,
                onDismiss = { a.onDismiss() },
                onOpen = a::onOpenFocused,
                onTextInput = a::onTextInputChanged,
                onKeepAlive = a::onInteraction,
                onHold = a::onHold,
                current = interactive,
            )
        }
    }
}

@Composable
private fun SwipeIntentChip(intent: SwipeIntent?, modifier: Modifier) {
    var shown by remember { mutableStateOf(SwipeIntent.Dismiss) }
    if (intent != null) shown = intent
    AnimatedVisibility(
        visible = intent != null,
        modifier = modifier,
        enter = fadeIn(motionTween(120)) + scaleIn(motionSpring(dampingRatio = 0.55f, stiffness = 600f), initialScale = 0.6f),
        exit = fadeOut(motionTween(100)) + scaleOut(motionTween(100), targetScale = 0.8f),
    ) {
        val hide = shown == SwipeIntent.Hide
        val container = if (hide) Color(0xFFAECBFA) else Color(0xFFF6AEA9)
        val ink = if (hide) Color(0xFF0B2A5B) else Color(0xFF5C1210)
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(container)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painterResource(if (hide) R.drawable.rounded_visibility_off_24 else R.drawable.rounded_close_24),
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(16.dp),
            )
            Text(
                stringResource(if (hide) R.string.island_action_hide else R.string.action_dismiss),
                style = IslandTextStyles.line.copy(color = ink, fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

private const val COLLAPSE_EASE_POWER = 3f

private fun collapseEased(p: Float): Float = 1f - (1f - p.coerceIn(0f, 1f)).pow(COLLAPSE_EASE_POWER)

private fun collapseUneased(s: Float): Float = 1f - (1f - s.coerceIn(0f, 1f)).pow(1f / COLLAPSE_EASE_POWER)
