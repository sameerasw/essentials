package com.sameerasw.essentials.island.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.island.model.IslandShade
import com.sameerasw.essentials.island.model.ShadeEntry
import com.sameerasw.essentials.island.model.ShadeGroup
import com.sameerasw.essentials.island.plugins.notifications.rememberTimeAgo
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val OUTER_CORNER = 24.dp
private val INNER_CORNER = 4.dp
private val ITEM_GAP = 2.dp
private val GROUP_GAP = 10.dp
private val FAN_STEP = 20.dp
private const val FAN_ITEMS = 6

private const val PREVIEW_LINES = 2
private const val BLUR_SCRIM = 0.5f
private const val SOLID_SCRIM = 0.9f
private val SHEET_CORNER = 32.dp
private const val BACK_ABSORB = 0.35f
private const val ABSORB_STIFFNESS = 180f
private const val WINDOW_ALPHA = 0.97f
private const val BLUR_BANDS = 6
private val BLUR_FEATHER = 56.dp
private val WINDOW_CORNER = 32.dp

@Composable
fun IslandShadeLayer(spec: IslandLayoutSpec, windowTop: Dp, anchor: () -> Rect, onExited: () -> Unit) {
    val open = IslandShade.isOpen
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
        snapshotFlow { absorb.value }.collect { IslandShade.pull = it.coerceIn(0f, 1f) }
    }
    LaunchedEffect(open) {
        if (open) {
            launch { absorb.animateTo(0f, IslandMotion.release()) }
            progress.animateTo(1f, IslandMotion.expressiveDefaultSpatial())
        } else {
            absorb.animateTo(1f, motionSpring(Spring.DampingRatioNoBouncy, ABSORB_STIFFNESS))
            onExited()
        }
    }

    val context = LocalContext.current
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
            .pointerInput(Unit) { detectTapGestures { IslandShade.close() } },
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
                    .padding(top = restTop - windowTop, bottom = 8.dp, start = 8.dp, end = 8.dp)
                    .width(spec.expandedWidth * spec.expandedScale)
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
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).clip(RoundedCornerShape(OUTER_CORNER))) {
                    itemsIndexed(groups, key = { _, group -> group.key }) { index, group ->
                        val position = index.coerceAtMost(FAN_ITEMS)
                        Box(
                            Modifier
                                .animateItem(
                                    fadeInSpec = IslandMotion.expressiveDefaultEffects(),
                                    placementSpec = IslandMotion.expressiveDefaultSpatial(),
                                    fadeOutSpec = IslandMotion.expressiveFastEffects(),
                                )
                                .padding(top = if (index > 0) GROUP_GAP else 0.dp)
                                .graphicsLayer { translationY = -FAN_STEP.toPx() * position * (1f - progress.value) },
                        ) {
                            ShadeGroupCards(
                                group = group,
                                expanded = expandedGroups[group.key] == true,
                                onToggle = { expandedGroups[group.key] = expandedGroups[group.key] != true },
                            )
                        }
                    }
                }
                ShadeFooter()
            }
        }
    }
}

@Composable
private fun ShadeFooter() {
    val context = LocalContext.current
    Row(
        Modifier.padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(ITEM_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val container = MaterialTheme.colorScheme.surfaceContainerHigh
        val content = MaterialTheme.colorScheme.onSurface
        Box(
            Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(OUTER_CORNER, INNER_CORNER, INNER_CORNER, OUTER_CORNER))
                .background(container)
                .clickable {
                    IslandHaptics.button(context)
                    IslandShade.host?.clearAll()
                }
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.label_clear_all), color = content, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        Box(
            Modifier
                .height(48.dp)
                .width(56.dp)
                .clip(RoundedCornerShape(INNER_CORNER, OUTER_CORNER, OUTER_CORNER, INNER_CORNER))
                .background(container)
                .clickable {
                    IslandHaptics.button(context)
                    IslandShade.close()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.rounded_keyboard_arrow_up_24), contentDescription = null, tint = content)
        }
    }
}

@Composable
private fun ShadeGroupCards(group: ShadeGroup, expanded: Boolean, onToggle: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        if (group.collapsible) {
            ShadeGroupHeader(group, expanded, onToggle)
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(IslandMotion.expressiveDefaultSpatial()) + fadeIn(IslandMotion.contentIn()),
                exit = shrinkVertically(IslandMotion.expressiveDefaultSpatial()) + fadeOut(IslandMotion.contentOut()),
            ) {
                Column {
                    group.entries.forEachIndexed { index, entry ->
                        key(entry.key) {
                            Box(Modifier.padding(top = ITEM_GAP)) {
                                ShadeCard(entry, first = false, last = index == group.entries.lastIndex)
                            }
                        }
                    }
                }
            }
        } else {
            group.entries.forEachIndexed { index, entry ->
                key(entry.key) {
                    Box(Modifier.padding(top = if (index > 0) ITEM_GAP else 0.dp)) {
                        ShadeCard(entry, first = index == 0, last = index == group.entries.lastIndex)
                    }
                }
            }
        }
    }
}

@Composable
private fun ShadeGroupHeader(group: ShadeGroup, expanded: Boolean, onToggle: () -> Unit) {
    val context = LocalContext.current
    val newest = group.entries.firstOrNull() ?: return
    val bottom by animateDpAsState(if (expanded) INNER_CORNER else OUTER_CORNER, IslandMotion.expressiveDefaultSpatial(), label = "shadeGroupBottom")
    val corner = bottom.coerceAtLeast(0.dp)
    fun toggle() {
        IslandHaptics.button(context)
        onToggle()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OUTER_CORNER, OUTER_CORNER, corner, corner))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable { toggle() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { newest.icon(36.dp) }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp).heightIn(min = 32.dp), verticalArrangement = Arrangement.Center) {
            Text(
                text = "${newest.appName} · ${group.entries.size}",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            AnimatedVisibility(
                visible = !expanded,
                enter = expandVertically(IslandMotion.expressiveDefaultSpatial()) + fadeIn(IslandMotion.contentIn()),
                exit = shrinkVertically(IslandMotion.expressiveDefaultSpatial()) + fadeOut(IslandMotion.contentOut()),
            ) {
                Column {
                    group.entries.take(PREVIEW_LINES).forEach { entry ->
                        Text(
                            text = listOf(entry.title, entry.message).filter { it.isNotBlank() }.joinToString("  "),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        ShadeExpandButton(expanded) { toggle() }
    }
}

@Composable
private fun ShadeExpandButton(expanded: Boolean, onClick: () -> Unit) {
    val arrow by animateFloatAsState(if (expanded) 180f else 0f, IslandMotion.expressiveDefaultSpatial(), label = "shadeArrow")
    Box(
        Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.rounded_keyboard_arrow_down_24),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = arrow },
        )
    }
}

@Composable
private fun ShadeCard(entry: ShadeEntry, first: Boolean, last: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(false) }
    var widthPx by remember { mutableIntStateOf(0) }
    val offset = remember { Animatable(0f) }
    val height = remember { Animatable(1f) }
    val top by animateDpAsState(if (first) OUTER_CORNER else INNER_CORNER, IslandMotion.expressiveDefaultSpatial(), label = "shadeTop")
    val bottom by animateDpAsState(if (last) OUTER_CORNER else INNER_CORNER, IslandMotion.expressiveDefaultSpatial(), label = "shadeBottom")
    val shape = RoundedCornerShape(top.coerceAtLeast(0.dp), top.coerceAtLeast(0.dp), bottom.coerceAtLeast(0.dp), bottom.coerceAtLeast(0.dp))
    val drag = rememberDraggableState { delta ->
        scope.launch { offset.snapTo(offset.value + if (entry.dismissible) delta else delta * 0.2f) }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, (placeable.height * height.value.coerceIn(0f, 1f)).roundToInt()) { placeable.place(0, 0) }
            }
            .onSizeChanged { widthPx = it.width }
            .graphicsLayer {
                translationX = offset.value
                alpha = if (widthPx > 0) 1f - (abs(offset.value) / widthPx).coerceIn(0f, 1f) else 1f
            }
            .draggable(
                state = drag,
                orientation = Orientation.Horizontal,
                onDragStopped = { velocity ->
                    if (entry.dismissible && (abs(offset.value) > widthPx * 0.4f || abs(velocity) > 2500f)) {
                        IslandHaptics.commit(context)
                        offset.animateTo(if (offset.value >= 0f) widthPx.toFloat() else -widthPx.toFloat(), IslandMotion.fling())
                        height.animateTo(0f, IslandMotion.collapseFloat())
                        IslandShade.host?.dismiss(entry.key)
                    } else {
                        offset.animateTo(0f, IslandMotion.release())
                    }
                },
            )
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable {
                IslandHaptics.tap(context)
                IslandShade.host?.open(entry.key)
            }
            .animateContentSize(IslandMotion.size)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { entry.icon(36.dp) }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                val time = rememberTimeAgo(entry.timestamp)
                Text(
                    text = if (first) "${entry.appName} · $time" else time,
                    color = entry.accent ?: MaterialTheme.colorScheme.primary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = entry.title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val message = if (expanded) entry.fullMessage else entry.message
                if (message.isNotBlank()) {
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        maxLines = if (expanded) 12 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            ShadeExpandButton(expanded) {
                IslandHaptics.button(context)
                expanded = !expanded
            }
        }
        AnimatedVisibility(
            visible = expanded && (entry.image != null || entry.actions.isNotEmpty()),
            enter = fadeIn(IslandMotion.contentIn()) + expandVertically(IslandMotion.expressiveDefaultSpatial()),
            exit = fadeOut(IslandMotion.contentOut()) + shrinkVertically(IslandMotion.expressiveDefaultSpatial()),
        ) {
            ShadeDetails(entry)
        }
    }
}

@Composable
private fun ShadeDetails(entry: ShadeEntry) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        entry.image?.let { picture ->
            val image = remember(picture) { picture.asImageBitmap() }
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(16.dp)),
            )
        }
        if (entry.actions.isNotEmpty()) {
            Row(
                Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(ITEM_GAP),
            ) {
                entry.actions.forEachIndexed { index, action ->
                    val start: Dp = if (index == 0) 18.dp else INNER_CORNER
                    val end: Dp = if (index == entry.actions.lastIndex) 18.dp else INNER_CORNER
                    Box(
                        Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(start, end, end, start))
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .clickable {
                                IslandHaptics.button(context)
                                IslandShade.host?.runAction(entry.key, action)
                            }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(action.title, color = MaterialTheme.colorScheme.onSecondaryContainer, fontSize = 13.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}
