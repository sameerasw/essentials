package com.sameerasw.essentials.island.ui

import androidx.compose.animation.core.Animatable
import kotlin.math.roundToInt
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.derivedStateOf
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import com.sameerasw.essentials.island.model.ShadeSection
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.sameerasw.essentials.island.model.IslandShade
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private val SIDE_PADDING = 14.dp
private val SHELF_HEIGHT = 50.dp
private val OVERSCROLL_DISTANCE = 240.dp
private val ITEM_GAP = 2.dp
private val SECTION_GAP = 12.dp
private val MAX_LIST_WIDTH = 560.dp
private val FAN_STEP = 20.dp
private val BOTTOM_GAP = 30.dp
private val SCROLL_END_SPACE = 96.dp
private const val FAN_ITEMS = 6

private const val BLUR_SCRIM = 0f
private const val SOLID_SCRIM = 0.9f
private val SHEET_CORNER = 32.dp
private const val MERGE_AT = 0.86f
private const val BACK_ABSORB = 0.35f
private const val ABSORB_STIFFNESS = 180f
private const val WINDOW_ALPHA = 0.97f
private const val BLUR_BANDS = 6
private val BLUR_FEATHER = 56.dp
private val WINDOW_CORNER = 32.dp

@Composable
fun IslandShadeLayer(spec: IslandLayoutSpec, windowTop: Dp, anchor: () -> Rect, onExited: () -> Unit) {
    val open = IslandShade.isOpen
    val context = LocalContext.current
    val progress = remember { Animatable(0f) }
    val absorb = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        snapshotFlow { IslandShade.backGesture }.collectLatest { gesture ->
            when {
                gesture != null -> absorb.snapTo(BACK_ABSORB * (1f - (1f - gesture) * (1f - gesture)))
                IslandShade.isOpen -> absorb.animateTo(0f, IslandMotion.release())
            }
        }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { IslandShade.backGesture != null }.collect { previewing ->
            if (previewing) IslandHaptics.swipeDetach(context)
        }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { !IslandShade.isOpen && absorb.value >= MERGE_AT }.collect { merged ->
            if (merged) IslandHaptics.shadeMerge(context)
        }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { absorb.value }.collect { IslandShade.pull = it.coerceIn(0f, 1f) }
    }
    LaunchedEffect(open) {
        if (open) {
            launch { absorb.animateTo(0f, IslandMotion.release()) }
            progress.animateTo(1f, IslandMotion.expressiveDefaultSpatial())
        } else {
            IslandHaptics.commit(context)
            absorb.animateTo(1f, motionSpring(Spring.DampingRatioNoBouncy, ABSORB_STIFFNESS))
            onExited()
        }
    }

    val density = LocalDensity.current
    val restTop = spec.surfaceTop + spec.compactHeight + 12.dp
    val restTopPx = with(density) { restTop.toPx() }
    val cornerPx = with(density) { SHEET_CORNER.toPx() }
    val windowCornerPx = with(density) { WINDOW_CORNER.toPx() }
    val featherPx = with(density) { BLUR_FEATHER.toPx() }
    val blurRadiusPx = with(density) { spec.backdropBlurRadius.toPx() }
    val blurred = remember { IslandBackdropBlurSupport.status(context) == IslandBackdropBlurSupport.Status.Available }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val groups = IslandShade.groups
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }
    val listState = rememberLazyListState()
    val revealPx = with(density) { SHELF_REVEAL.toPx() }
    val shelfSpacePx = with(density) { (SHELF_HEIGHT + BOTTOM_GAP).toPx() }
    val applied = remember { FloatArray(1) }
    val demand by remember {
        derivedStateOf { shelfDemand(IslandShade.groups.size, listState, revealPx, applied[0] * shelfSpacePx) }
    }
    val shelf by animateFloatAsState(demand, IslandMotion.expressiveDefaultEffects(), label = "shadeShelf")
    applied[0] = shelf.coerceIn(0f, 1f)
    val viewport = remember { ShadeViewport() }
    val overscrollPx = with(LocalDensity.current) { OVERSCROLL_DISTANCE.toPx() }
    val overscroll = remember(overscrollPx) { ShadeOverscroll(overscrollPx) }
    val swipeScope = rememberCoroutineScope()
    val swipe = remember { ShadeSwipe(swipeScope) }
    val order = groups.flatMap { group ->
        val children = group.entries.map { it.key }
        when {
            !group.collapsible -> children
            expandedGroups[group.key] == true -> listOf(group.key) + children
            else -> listOf(group.key)
        }
    }
    SideEffect { swipe.order = order }
    val windowTopPx = with(density) { windowTop.toPx() }
    val restSheetPx = with(density) { (spec.compactHeight + 4.dp).toPx() }
    fun presence(): Float = progress.value.coerceIn(0f, 1f)
    fun travel(): Float = (IslandShade.originPx - restTopPx) * (1f - progress.value)

    fun island(): Rect = anchor().translate(0f, -windowTopPx)

    fun amount(): Float = absorb.value.coerceIn(0f, 1f)
    fun sheetTop(): Float = restSheetPx + travel().coerceAtLeast(0f)
    fun frame(): ShadeWindowFrame {
        val overhang = windowCornerPx * (1f - shadePhase(amount(), 0f, 0.15f))
        val window = Rect(0f, sheetTop(), size.width.toFloat(), maxOf(sheetTop(), size.height + overhang))
        return shadeWindowFrame(window, windowCornerPx, island(), amount())
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .pointerInput(Unit) { detectTapGestures { IslandShade.close() } }
            .pointerInput(overscroll) {
                val velocity = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = { velocity.resetTracking() },
                    onDragEnd = { overscroll.release(velocity.calculateVelocity().y) },
                    onDragCancel = { overscroll.release(0f) },
                ) { change, amount ->
                    velocity.addPosition(change.uptimeMillis, change.position)
                    change.consume()
                    overscroll.drag(amount)
                }
            },
    ) {
        if (blurred) {
            // Bands of rising radius, so the blur has no visible top edge once the tint has left it
            repeat(BLUR_BANDS + 1) { band ->
                val last = band == BLUR_BANDS
                val strength = shadePhase((band + 1f) / (BLUR_BANDS + 1f), 0f, 1f)
                IslandBackdropBlur(
                    frame = {
                        val top = sheetTop() + featherPx * band / BLUR_BANDS
                        val bottom = if (last) size.height + cornerPx else top + featherPx / BLUR_BANDS
                        IslandVisualFrame(
                            bounds = Rect(0f, top, size.width.toFloat(), bottom),
                            cornerRadius = 0f,
                            alpha = presence() * (1f - amount()),
                            pulse = 0f,
                            cameraCenter = Offset.Zero,
                            cameraRadius = 0f,
                        )
                    },
                    radiusPx = blurRadiusPx * strength,
                    modifier = Modifier.matchParentSize(),
                    radiusScale = { presence() * (1f - amount()) },
                )
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val resting = if (blurred) BLUR_SCRIM else SOLID_SCRIM
                    val tint = lerp(resting, WINDOW_ALPHA, shadePhase(amount(), 0f, 0.3f)) * presence()
                    if (tint <= 0f) return@drawBehind
                    val window = frame()
                    val target = island()
                    clipPath(roundedPath(target.deflate(1f), target.height / 2f), ClipOp.Difference) {
                        drawPath(roundedPath(window.bounds, window.corner), Color.Black.copy(alpha = tint))
                    }
                    val reached = target.copy(bottom = target.bottom + target.height * ISLAND_REACH * islandTug(amount()))
                    drawLiquidJoin(window, reached, Color.Black.copy(alpha = tint))
                },
        )
        Box(
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    val window = frame()
                    val target = island()
                    clipPath(roundedPath(target, target.height / 2f), ClipOp.Difference) {
                        clipPath(roundedPath(window.bounds, window.corner)) { this@drawWithContent.drawContent() }
                    }
                },
        ) {
            Column(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = restTop - windowTop, bottom = with(density) { WindowInsets.ime.getBottom(density).toDp() }.let { keyboard -> if (keyboard > 0.dp) keyboard + 8.dp else BOTTOM_GAP * applied[0] })
                    .widthIn(max = MAX_LIST_WIDTH)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val window = frame()
                        val ready = size.width > 0 && amount() > 0f
                        val scale = if (ready) (window.bounds.width / size.width).coerceIn(0.1f, 1f) else 1f
                        alpha = presence() * (1f - shadePhase(amount(), 0.3f, 0.7f))
                        scaleX = scale
                        scaleY = scale
                        translationX = if (ready) window.bounds.center.x - size.width / 2f else 0f
                        translationY = if (ready) window.bounds.top - restSheetPx else travel()
                        transformOrigin = TransformOrigin(0.5f, 0f)
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val shown = groups
                CompositionLocalProvider(
                    LocalContentColor provides MaterialTheme.colorScheme.onSurface,
                    LocalShadeViewport provides viewport,
                    LocalShadeSwipe provides swipe,
                ) {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(start = SIDE_PADDING, end = SIDE_PADDING, bottom = SCROLL_END_SPACE),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .nestedScroll(overscroll)
                            .onGloballyPositioned { viewport.coordinates = it },
                    ) {
                        itemsIndexed(shown, key = { _, group -> group.key }) { index, group ->
                            val position = index.coerceAtMost(FAN_ITEMS)
                            val isolated = group.section == ShadeSection.Priority
                            val first = isolated || shown.getOrNull(index - 1)?.section != group.section
                            val last = isolated || shown.getOrNull(index + 1)?.section != group.section
                            val gap = if (index == 0) 0.dp else if (first) SECTION_GAP else ITEM_GAP
                            Box(
                                Modifier
                                    .animateItem(
                                        fadeInSpec = IslandMotion.expressiveDefaultEffects(),
                                        placementSpec = IslandMotion.expressiveDefaultSpatial(),
                                        fadeOutSpec = IslandMotion.expressiveFastEffects(),
                                    )
                                    .padding(top = gap)
                                    .graphicsLayer { translationY = -FAN_STEP.toPx() * position * (1f - progress.value) },
                            ) {
                                ShadeGroupCards(
                                    group = group,
                                    first = first,
                                    last = last,
                                    expandFirst = index == 0 && isolated && group.entries.firstOrNull()?.conversation == true,
                                    expanded = expandedGroups[group.key] == true,
                                    onToggle = { expandedGroups[group.key] = expandedGroups[group.key] != true },
                                )
                            }
                        }
                        item(key = "actions") { ShadeListActions(SECTION_GAP) }
                    }
                }
                Box(
                    Modifier
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            layout(placeable.width, (placeable.height * applied[0]).roundToInt()) { placeable.place(0, 0) }
                        }
                        .padding(top = ITEM_GAP * 3, start = SIDE_PADDING, end = SIDE_PADDING),
                ) {
                    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                        ShadeShelf(shown, listState)
                    }
                }
            }
        }
    }
}
