package com.sameerasw.essentials.island.ui

import androidx.compose.animation.EnterTransition
import com.sameerasw.essentials.island.model.QueueRotation
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import androidx.compose.runtime.MutableState
import androidx.compose.animation.Crossfade
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.animation.animateColorAsState
import com.sameerasw.essentials.island.ui.components.islandAccent

import com.sameerasw.essentials.island.model.SideBubble
import androidx.compose.ui.graphics.lerp
import com.sameerasw.essentials.island.ui.components.LocalIslandIconColor
import com.sameerasw.essentials.island.model.CompactCell
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.sameerasw.essentials.R
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.runtime.getValue
import com.sameerasw.essentials.island.ui.components.LocalIslandBitmapFlat
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.carousel.HorizontalUncontainedCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.constrain
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.island.model.StackIcon
import com.sameerasw.essentials.island.model.QueueOverflow
import kotlin.math.roundToInt

private const val PILL_MAX_ICONS = 5

private class QueueEntry(
    val icon: StackIcon,
    val visibility: MutableTransitionState<Boolean>,
    val leaving: Boolean,
    val onExited: () -> Unit = {},
)

@Composable
private fun rememberQueueEntries(icons: List<StackIcon>): List<QueueEntry> {
    val transitions = remember { HashMap<String, MutableTransitionState<Boolean>>() }
    val previous = remember { arrayListOf<StackIcon>() }
    val settled = remember { booleanArrayOf(false) }
    val exits = remember { mutableIntStateOf(0) }
    exits.intValue
    val currentKeys = icons.mapTo(HashSet()) { it.key }
    val leaving = previous.mapNotNull { icon ->
        if (icon.key in currentKeys) return@mapNotNull null
        val state = transitions[icon.key] ?: return@mapNotNull null
        if (state.isIdle && !state.currentState) {
            transitions.remove(icon.key)
            return@mapNotNull null
        }
        state.targetState = false
        QueueEntry(icon, state, leaving = true, onExited = { exits.intValue++ })
    }
    val current = icons.map { icon ->
        val state = transitions.getOrPut(icon.key) { MutableTransitionState(!settled[0]) }
        state.targetState = true
        QueueEntry(icon, state, leaving = false)
    }
    previous.clear()
    previous.addAll(icons + leaving.map { it.icon })
    SideEffect { settled[0] = true }
    return current + leaving
}

@Composable
private fun QueueExitWatcher(entry: QueueEntry) {
    if (!entry.leaving) return
    LaunchedEffect(entry.visibility) {
        snapshotFlow { entry.visibility.isIdle && !entry.visibility.currentState }.first { it }
        entry.onExited()
    }
}

private val QueueEnter = scaleIn(IslandMotion.expressiveFastSpatial(), initialScale = 0.4f) + fadeIn(IslandMotion.expressiveFastEffects())
private val QueueExit = scaleOut(IslandMotion.expressiveSlowSpatial(), targetScale = 0.3f) + fadeOut(IslandMotion.expressiveSlowEffects())

val LocalBubbleIconFraction = androidx.compose.runtime.compositionLocalOf { 0.72f }
val LocalIslandCellSize = androidx.compose.runtime.compositionLocalOf { 24.dp }

@Composable
fun IslandQueueCount(
    count: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    outlineColor: Color? = null,
    outlineThickness: Dp = 1.dp,
    bond: LiquidBond? = null,
) {
    val liquid = rememberLiquidBody(LiquidSpec.Droplet, bond)
    Box(
        modifier = modifier
            .liquid(liquid)
            .size(size)
            .clip(CircleShape)
            .background(Color.Black)
            .islandOutline(outlineColor, outlineThickness, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        QueueOverflowCounter(count, size * 0.7f)
    }
}

const val OVERLAP_MAX = 3

private fun queueVisible(icons: List<StackIcon>, max: Int, overflow: QueueOverflow = QueueOverflow.Number): List<StackIcon> {
    if (icons.size <= max) return icons
    if (overflow == QueueOverflow.None || max <= 1) return icons.take(max)
    val drawn = icons.take(max - 1)
    return drawn + queueOverflowIcon(icons.size - drawn.size, overflow == QueueOverflow.Dot)
}

private const val OVERFLOW_KEY = "queue_overflow"

@Composable
private fun overflowBackground(): Color = lerp(LocalIslandIconColor.current ?: Color.White, Color.Black, 0.65f)

private fun queueOverflowIcon(count: Int, dot: Boolean) = StackIcon(OVERFLOW_KEY) { size ->
    if (dot) QueueOverflowDot(size) else QueueOverflowCounter(count, size)
}

@Composable
private fun QueueOverflowDot(size: Dp) {
    Box(Modifier.size(size * 0.7f).clip(CircleShape).background(com.sameerasw.essentials.island.ui.components.islandAccent()))
}

@Composable
private fun QueueOverflowCounter(count: Int, size: Dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(overflowBackground()),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = count,
            transitionSpec = {
                val up = targetState > initialState
                (slideInVertically(IslandMotion.expressiveFastSpatial()) { if (up) it else -it } + fadeIn(IslandMotion.expressiveFastEffects()))
                    .togetherWith(slideOutVertically(IslandMotion.expressiveFastEffects()) { if (up) -it else it } + fadeOut(IslandMotion.expressiveFastEffects()))
            },
            label = "queueOverflow",
        ) { shownCount ->
            Text(
                text = "+$shownCount",
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                fontWeight = FontWeight.Bold,
                fontSize = with(LocalDensity.current) { (size * if (shownCount > 9) 0.32f else 0.4f).toSp() },
            )
        }
    }
}

private const val OVERLAP_STEP = 0.55f

// Slightly overlapped, so the liquid neck to the counter holds through a bounce
private const val OVERFLOW_STEP = 0.85f

private fun dotBox(size: Dp) = size * 0.42f

private fun dotBase(size: Dp) = dotBox(size) - size * 0.08f

// The +N counter gets a slot of its own so the next icon doesn't sit on top of it
fun stackOverlapWidth(count: Int, size: Dp, maxIcons: Int = OVERLAP_MAX, overflow: QueueOverflow = QueueOverflow.Number): Dp {
    val overflow = if (maxIcons <= 1) QueueOverflow.None else overflow
    if (count > maxIcons && overflow == QueueOverflow.Dot) {
        return dotBase(size) + if (maxIcons > 1) size + size * OVERLAP_STEP * (maxIcons - 2) else 0.dp
    }
    val gap = if (count > maxIcons && overflow != QueueOverflow.None) size * (OVERFLOW_STEP - OVERLAP_STEP) else 0.dp
    return size + size * OVERLAP_STEP * (count.coerceIn(1, maxIcons) - 1) + gap
}

fun overlapSlots(icons: List<StackIcon>, maxIcons: Int): Int =
    if (maxIcons <= 0) 1 else (maxIcons - icons.take(maxIcons).count { it.widthFactor > 1f }).coerceAtLeast(1)

fun overlapOverflow(maxIcons: Int, overflow: QueueOverflow): QueueOverflow = if (maxIcons <= 0) QueueOverflow.None else overflow

fun overlapMinFactor(icons: List<StackIcon>): Float =
    (icons.firstOrNull()?.widthFactor ?: 1f).coerceAtLeast(1f) + if (icons.size > 1) OVERFLOW_STEP else 0f

fun overlapLeadFactor(icons: List<StackIcon>): Float =
    (icons.firstOrNull()?.widthFactor ?: 1f).coerceAtLeast(1f)

fun overlapExtraWidth(icons: List<StackIcon>, size: Dp, maxIcons: Int = OVERLAP_MAX, overflow: QueueOverflow = QueueOverflow.Number): Dp =
    queueVisible(icons, overlapSlots(icons, maxIcons), overflow).fold(0.dp) { acc, icon -> acc + size * (icon.widthFactor - 1f).coerceAtLeast(0f) }

@Composable
fun IslandStackOverlap(
    icons: List<StackIcon>,
    size: Dp,
    modifier: Modifier = Modifier,
    outlineColor: Color? = null,
    outlineThickness: Dp = 1.dp,
    bond: LiquidBond? = null,
    maxIcons: Int = OVERLAP_MAX,
    overflow: QueueOverflow = QueueOverflow.Number,
    spread: () -> Float = { 1f },
    gatherToEnd: Boolean = true,
    side: (() -> Float)? = null,
    sideTarget: Boolean = false,
    travel: () -> Float = { 0f },
    rotation: QueueRotation? = null,
) {
    val seenRotation = remember { intArrayOf(rotation?.id ?: 0) }
    val turn = rotation?.takeIf { it.id != seenRotation[0] }
    SideEffect { seenRotation[0] = rotation?.id ?: 0 }
    val slots = overlapSlots(icons, maxIcons)
    val overflow = overlapOverflow(maxIcons, overflow)
    val shown = queueVisible(icons, slots, overflow)
    val width by animateDpAsState(
        stackOverlapWidth(icons.size, size, slots, overflow) + overlapExtraWidth(icons, size, maxIcons, overflow),
        IslandMotion.expressiveSlowSpatial(),
        label = "overlapWidth",
    )
    val liquid = rememberLiquidBody(LiquidSpec.Droplet, bond)
    val field = remember { LiquidField() }
    field.reach = with(LocalDensity.current) { size.toPx() } * 0.3f
    val dismissPull = LocalDismissPull.current
    Box(
        modifier
            .liquid(liquid) { dismissPull() <= 0f }
            .layout { measurable, constraints ->
                val bounds = constraints.constrain(IntSize(width.roundToPx(), size.roundToPx()))
                val placeable = measurable.measure(Constraints.fixed(bounds.width, bounds.height))
                layout(bounds.width, bounds.height) { placeable.place(0, 0) }
            },
    ) {
        LiquidBridges(field)
        CompositionLocalProvider(LocalLiquidField provides field) {
            val order = shown.asReversed()
            val step = size * OVERLAP_STEP
            rememberQueueEntries(order).forEach { entry ->
                key(entry.icon.key) {
                    QueueExitWatcher(entry)
                    val held = remember { arrayOf(0.dp) }
                    val index = order.indexOfFirst { it.key == entry.icon.key }
                    val present = index >= 0
                    val counterGap = if (icons.size > slots && overflow != QueueOverflow.None && entry.icon.key != OVERFLOW_KEY) size * (OVERFLOW_STEP - OVERLAP_STEP) else 0.dp
                    val dotMode = icons.size > slots && overflow == QueueOverflow.Dot
                    val isDot = dotMode && entry.icon.key == OVERFLOW_KEY
                    val boxSize = if (isDot) dotBox(size) else size
                    val boxWidth by animateDpAsState(
                        boxSize * entry.icon.widthFactor.coerceAtLeast(1f),
                        IslandMotion.expressiveSlowSpatial(),
                        label = "overlapEntryWidth",
                    )
                    fun liveWidth() = lerp(boxWidth.coerceAtLeast(boxSize), boxSize, dismissPull().coerceIn(0f, 1f))
                    val widePrefix = if (present) order.take(index).fold(0.dp) { acc, icon -> acc + size * (icon.widthFactor - 1f).coerceAtLeast(0f) } else 0.dp
                    val exitTo = remember { arrayOf<Dp?>(null) }
                    if (present) exitTo[0] = null else if (turn != null) exitTo[0] = held[0] + step * turn.step
                    val target = if (present) {
                        ((if (dotMode) (if (isDot) 0.dp else dotBase(size) + step * (index - 1)) else step * index + counterGap) + widePrefix).also { held[0] = it }
                    } else {
                        exitTo[0] ?: held[0]
                    }
                    val spawn = remember {
                        when {
                            entry.visibility.currentState -> target
                            turn != null -> target - step * turn.step
                            else -> step * (index - 1).coerceAtLeast(0)
                        }
                    }
                    val x = remember { Animatable(spawn, Dp.VectorConverter) }
                    val wrap = remember { arrayOf<QueueRotation?>(null) }
                    val wasPresent = remember { booleanArrayOf(entry.visibility.currentState) }
                    val arrival = remember { arrayOf<QueueRotation?>(null) }
                    if (!present) arrival[0] = null else if (turn != null && !wasPresent[0]) arrival[0] = turn
                    if (turn != null && turn.key == entry.icon.key && present && wasPresent[0]) wrap[0] = turn
                    wasPresent[0] = present
                    val wrapped = remember { intArrayOf(0) }
                    val arrived = remember { intArrayOf(0) }
                    val wrapAlpha = remember { Animatable(if (arrival[0] != null) 0f else 1f) }
                    LaunchedEffect(target, wrap[0]?.id, arrival[0]?.id) {
                        val entering = arrival[0]?.takeIf { it.id != arrived[0] }
                        if (entering != null) {
                            arrived[0] = entering.id
                            wrapAlpha.snapTo(0f)
                            x.snapTo(target - step * entering.step)
                        }
                        val around = wrap[0]?.takeIf { it.id != wrapped[0] }
                        if (around != null) {
                            wrapped[0] = around.id
                            coroutineScope {
                                launch { wrapAlpha.animateTo(0f, IslandMotion.expressiveFastEffects()) }
                                x.animateTo(x.value + step * around.step, IslandMotion.expressiveFastEffects())
                            }
                            x.snapTo(target - step * around.step)
                        }
                        launch { wrapAlpha.animateTo(1f, IslandMotion.expressiveDefaultEffects()) }
                        x.animateTo(target, IslandMotion.expressiveSlowSpatial())
                    }
                    val presence = animateFloatAsState(if (present) 1f else 0f, IslandMotion.expressiveSlowEffects(), label = "overlapPresence")
                    val entryBond = remember {
                        LiquidBond("overlap_${entry.icon.key}", presence = {
                            if (presence.value < 0.999f) presence.value * wrapAlpha.value else 0f
                        })
                    }
                    val entryLiquid = rememberLiquidBody(LiquidSpec.Droplet, entryBond)
                    AnimatedVisibility(
                        visibleState = entry.visibility,
                        enter = if (arrival[0] != null) EnterTransition.None else QueueEnter,
                        exit = QueueExit,
                        modifier = Modifier
                            .offset {
                                val s = spread().coerceIn(0f, 1f)
                                val endAnchor = (width - boxWidth).toPx()
                                val lost = (boxWidth - liveWidth()).toPx()
                                val px = if (side == null) {
                                    val anchor = if (gatherToEnd) endAnchor + lost else 0f
                                    val laid = x.value.toPx() + if (gatherToEnd) lost else 0f
                                    anchor + (laid - anchor) * s
                                } else {
                                    val global = side()
                                    val rank = (order.size - 1 - index).coerceAtLeast(0)
                                    val lag = SIDE_STAGGER * rank
                                    val span = 1f + SIDE_STAGGER * (order.size - 1).coerceAtLeast(0)
                                    val local = if (sideTarget) {
                                        (global * span - lag).coerceIn(0f, 1f)
                                    } else {
                                        1f - ((1f - global) * span - lag).coerceIn(0f, 1f)
                                    }
                                    val anchor = (endAnchor + lost) * (1f - local)
                                    val leftX = x.value.toPx()
                                    val laid = leftX + (endAnchor - leftX - leftX) * local + lost * (1f - local)
                                    anchor + (laid - anchor) * s + travel() * (local - global)
                                }
                                IntOffset(px.roundToInt(), if (isDot) ((size - boxSize) / 2).roundToPx() else 0)
                            }
                            .graphicsLayer {
                                val shownAlpha = wrapAlpha.value.coerceIn(0f, 1f)
                                alpha = shownAlpha
                                scaleX = 0.6f + 0.4f * shownAlpha
                                scaleY = 0.6f + 0.4f * shownAlpha
                            }
                            .liquid(entryLiquid) { dismissPull() <= 0f },
                    ) {
                        val ringColor = islandAccent()
                        val ringAlpha by animateFloatAsState(if (entry.icon.highlight) 1f else 0f, IslandMotion.expressiveDefaultEffects(), label = "overlapRing")
                        Box(
                            Modifier
                                .layout { measurable, _ ->
                                    val w = liveWidth().roundToPx()
                                    val h = boxSize.roundToPx()
                                    val placeable = measurable.measure(Constraints.fixed(w, h))
                                    layout(w, h) { placeable.place(0, 0) }
                                }
                                .clip(CircleShape)
                                .background(Color.Black)
                                .islandOutline(outlineColor, outlineThickness, CircleShape)
                                .then(
                                    if (entry.icon.onSelect != null && !entry.leaving) {
                                        Modifier.pointerInput(entry.icon.key) { detectTapGestures { entry.icon.onSelect.invoke() } }
                                    } else {
                                        Modifier
                                    },
                                )
                                .drawWithContent {
                                    drawContent()
                                    if (ringAlpha > 0f) {
                                        val stroke = 2.5.dp.toPx()
                                        drawRoundRect(
                                            ringColor.copy(alpha = ringAlpha),
                                            topLeft = androidx.compose.ui.geometry.Offset(stroke / 2f, stroke / 2f),
                                            size = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke),
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(this.size.height / 2f),
                                            style = Stroke(stroke),
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            val iconSize = if (entry.icon.fill) boxSize else boxSize * LocalBubbleIconFraction.current
                            val contentWidth = if (entry.icon.fill) boxWidth else iconSize
                            val wide = entry.icon.widthFactor > 1f
                            val variants = remember { HashMap<Boolean, MutableState<StackIcon>>() }
                            variants.getOrPut(wide) { mutableStateOf(entry.icon) }.value = entry.icon
                            val fade = if (wide) {
                                Modifier.graphicsLayer { alpha = (1.2f - dismissPull() * 1.5f).coerceIn(0f, 1f) }
                            } else {
                                Modifier
                            }
                            Box(Modifier.size(contentWidth, iconSize).then(fade), contentAlignment = Alignment.Center) {
                                Crossfade(wide, animationSpec = IslandMotion.expressiveDefaultEffects(), label = "overlapVariant") { shownWide ->
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { variants[shownWide]?.value?.content?.invoke(iconSize) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class ClearMode { Off, Actions, Snooze }

private fun formatSnooze(minutes: Int): String = when {
    minutes >= 60 && minutes % 60 == 0 -> "${minutes / 60}h"
    minutes >= 60 -> "${minutes / 60}h ${minutes % 60}m"
    else -> "${minutes}m"
}

private fun readSnoozeOptions(context: android.content.Context): Pair<Int, List<Int>> {
    var default = 60
    var options = listOf(15, 30, 60, 120)
    val raw = runCatching { android.provider.Settings.Global.getString(context.contentResolver, "notification_snooze_options") }.getOrNull().orEmpty()
    raw.split(",").forEach { pair ->
        val parts = pair.split("=", limit = 2)
        if (parts.size != 2) return@forEach
        when (parts[0].trim()) {
            "default" -> default = parts[1].trim().toIntOrNull() ?: default
            "options_array" -> options = parts[1].split(":").mapNotNull { it.trim().toIntOrNull() }.ifEmpty { options }
        }
    }
    return default to options
}

private fun <S> androidx.compose.animation.AnimatedContentTransitionScope<S>.clearTransition(): androidx.compose.animation.ContentTransform =
    (fadeIn(IslandMotion.expressiveDefaultEffects()) togetherWith fadeOut(IslandMotion.expressiveFastEffects()))
        .using(androidx.compose.animation.SizeTransform(clip = false) { _, _ -> androidx.compose.animation.core.snap() })

@Composable
private fun ClearActions(
    snoozing: Boolean,
    height: Dp,
    itemHeight: Dp,
    ring: Color,
    container: Color,
    outlineColor: Color?,
    outlineThickness: Dp,
    canSnooze: Boolean,
    onClear: () -> Unit,
    onCancel: () -> Unit,
    onOpenSnooze: () -> Unit,
    onSnooze: (Int) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val field = remember { LiquidField() }
    field.reach = with(density) { height.toPx() } * 0.3f
    val leftLiquid = rememberLiquidBody(LiquidSpec.Droplet, remember { LiquidBond("clear_left") }, field)
    val rightLiquid = rememberLiquidBody(LiquidSpec.Droplet, remember { LiquidBond("clear_right") }, field)
    val (defaultMinutes, options) = remember { readSnoozeOptions(context) }
    val tint = ring.copy(alpha = 0.16f)
    val snoozeState = rememberCarouselState { options.size }
    Box(Modifier.height(height)) {
        LiquidBridges(field, container, Modifier.matchParentSize())
        Row(
            Modifier.height(height),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .liquid(leftLiquid)
                    .height(height)
                    .clip(CircleShape)
                    .background(container)
                    .background(tint)
                    .islandOutline(outlineColor, outlineThickness, CircleShape)
                    .animateContentSize(IslandMotion.compactSize)
                    .pointerInput(snoozing) {
                        detectTapGestures {
                            IslandHaptics.button(context)
                            if (snoozing) onCancel() else onClear()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(targetState = snoozing, transitionSpec = { clearTransition() }, label = "clearLeft") { snooze ->
                    if (snooze) {
                        Box(Modifier.size(height), contentAlignment = Alignment.Center) {
                            androidx.compose.material3.Icon(
                                painter = androidx.compose.ui.res.painterResource(R.drawable.rounded_close_24),
                                contentDescription = null,
                                tint = ring,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else {
                        Row(
                            Modifier.height(height).padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            androidx.compose.material3.Icon(
                                painter = androidx.compose.ui.res.painterResource(R.drawable.rounded_delete_24),
                                contentDescription = null,
                                tint = ring,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.label_clear_all),
                                color = ring,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            if (canSnooze) {
                Box(
                    Modifier
                        .liquid(rightLiquid)
                        .height(height)
                        .clip(CircleShape)
                        .background(container)
                        .background(tint)
                        .islandOutline(outlineColor, outlineThickness, CircleShape)
                        .animateContentSize(IslandMotion.compactSize)
                        .pointerInput(snoozing) {
                            if (!snoozing) detectTapGestures { IslandHaptics.button(context); onOpenSnooze() }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(targetState = snoozing, transitionSpec = { clearTransition() }, label = "clearRight") { snooze ->
                        if (snooze) {
                            val optionWidth = 56.dp
                            val slots = options.size.coerceAtMost(3)
                            ScrollTickHaptics(snoozeState, { snoozeState.currentItem }, { snoozeState.isScrollInProgress })
                            HorizontalUncontainedCarousel(
                                state = snoozeState,
                                itemWidth = optionWidth,
                                itemSpacing = 2.dp,
                                contentPadding = PaddingValues(horizontal = 6.dp),
                                modifier = Modifier
                                    .width(optionWidth * slots + 2.dp * (slots - 1).coerceAtLeast(0) + 12.dp)
                                    .height(itemHeight),
                            ) { index ->
                                val minutes = options[index]
                                val shape = RoundedCornerShape(14.dp)
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .maskClip(shape)
                                        .maskBorder(BorderStroke(2.dp, ring.copy(alpha = if (minutes == defaultMinutes) 1f else 0f)), shape)
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .pointerInput(minutes) {
                                            detectTapGestures {
                                                IslandHaptics.button(context)
                                                onSnooze(minutes)
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = formatSnooze(minutes),
                                        color = ring,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                    )
                                }
                            }
                        } else {
                            Box(Modifier.size(height), contentAlignment = Alignment.Center) {
                                androidx.compose.material3.Icon(
                                    painter = androidx.compose.ui.res.painterResource(R.drawable.rounded_notifications_paused_24),
                                    contentDescription = null,
                                    tint = ring,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IslandStackPill(
    icons: List<StackIcon>,
    selectedKey: String?,
    iconSize: Dp,
    interactive: Boolean,
    modifier: Modifier = Modifier,
    outlineColor: Color? = null,
    outlineThickness: Dp = 1.dp,
    accent: Color? = null,
    reversed: Boolean = false,
    onClearAll: (() -> Unit)? = null,
    onSnoozeAll: ((Int) -> Unit)? = null,
    onInteraction: () -> Unit = {},
    onExpandAll: (() -> Unit)? = null,
) {
    val ring by animateColorAsState(accent ?: islandAccent(), label = "stackRing")
    var mode by remember { mutableStateOf(ClearMode.Off) }
    val keysSignature = icons.joinToString("|") { it.key }
    LaunchedEffect(selectedKey, keysSignature, interactive) { mode = ClearMode.Off }
    var touching by remember { mutableStateOf(false) }
    var activity by remember { mutableIntStateOf(0) }
    LaunchedEffect(mode) {
        while (mode != ClearMode.Off) {
            onInteraction()
            delay(500)
        }
    }
    LaunchedEffect(mode, touching, activity) {
        if (mode != ClearMode.Off && !touching) {
            delay(8000)
            mode = ClearMode.Off
        }
    }
    val container by animateColorAsState(
        if (accent != null) androidx.compose.ui.graphics.lerp(Color.Black, accent, 0.22f) else Color.Black,
        label = "stackContainer",
    )
    val pillAlpha by animateFloatAsState(if (mode == ClearMode.Off) 1f else 0f, IslandMotion.expressiveFastEffects(), label = "pillAlpha")
    val liquid = rememberLiquidBody()
    val itemWidth = iconSize + 8.dp
    val spacing = 2.dp
    val selectedIndex = icons.indexOfFirst { it.key == selectedKey }
    val carouselState = rememberCarouselState(initialItem = selectedIndex.coerceAtLeast(0)) { icons.size }
    val hapticContext = LocalContext.current
    val programmatic = remember { booleanArrayOf(false) }
    LaunchedEffect(selectedKey, keysSignature) {
        if (selectedIndex < 0 || carouselState.currentItem == selectedIndex) return@LaunchedEffect
        programmatic[0] = true
        try {
            carouselState.animateScrollToItem(selectedIndex)
        } finally {
            programmatic[0] = false
        }
    }
    LaunchedEffect(carouselState) {
        var last = carouselState.currentItem
        snapshotFlow { carouselState.currentItem }.collect {
            if (it != last) {
                last = it
                if (!programmatic[0]) {
                    IslandHaptics.scrollTick(hapticContext)
                    onInteraction()
                }
            }
        }
    }
    LaunchedEffect(carouselState) {
        snapshotFlow { carouselState.isScrollInProgress }.collect { scrolling ->
            while (scrolling && carouselState.isScrollInProgress && !programmatic[0]) {
                onInteraction()
                delay(300)
            }
        }
    }
    val startClear: (() -> Unit)? = if (interactive && onClearAll != null) {
        { IslandHaptics.button(hapticContext); onInteraction(); mode = ClearMode.Actions }
    } else {
        null
    }
    val visibleSlots = icons.size.coerceAtMost(PILL_MAX_ICONS)
    val carouselWidth by animateDpAsState(itemWidth * visibleSlots + spacing * (visibleSlots - 1).coerceAtLeast(0) + 12.dp, IslandMotion.expressiveDefaultSpatial(), label = "pillWidth")
    Box(
        modifier = modifier
            .liquid(liquid)
            .background(container.copy(alpha = container.alpha * pillAlpha), CircleShape)
            .islandOutline(outlineColor?.let { it.copy(alpha = it.alpha * pillAlpha) }, outlineThickness, CircleShape)
            .then(
                if (startClear != null) Modifier.pointerInput(Unit) { detectTapGestures(onLongPress = { startClear() }) } else Modifier,
            )
            .animateContentSize(IslandMotion.compactSize),
    ) {
        AnimatedContent(
            targetState = mode != ClearMode.Off,
            transitionSpec = { clearTransition() },
            label = "stackClearAll",
        ) { clearing ->
        if (clearing) {
            Box(
                Modifier.pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                            val down = event.changes.any { it.pressed }
                            if (touching && !down) activity++
                            touching = down
                        }
                    }
                },
            ) {
            ClearActions(
                snoozing = mode == ClearMode.Snooze,
                height = itemWidth + 10.dp,
                itemHeight = itemWidth,
                ring = ring,
                container = container,
                outlineColor = outlineColor,
                outlineThickness = outlineThickness,
                canSnooze = onSnoozeAll != null,
                onClear = {
                    mode = ClearMode.Off
                    onClearAll?.invoke()
                },
                onCancel = { mode = ClearMode.Off },
                onOpenSnooze = {
                    onInteraction()
                    mode = ClearMode.Snooze
                },
                onSnooze = { minutes ->
                    mode = ClearMode.Off
                    onSnoozeAll?.invoke(minutes)
                },
            )
            }
        } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.clip(CircleShape)) {
        CompositionLocalProvider(LocalLayoutDirection provides if (reversed) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        HorizontalUncontainedCarousel(
            state = carouselState,
            itemWidth = itemWidth,
            itemSpacing = spacing,
            contentPadding = PaddingValues(horizontal = 6.dp),
            modifier = Modifier
                .padding(vertical = 5.dp)
                .width(carouselWidth)
                .height(itemWidth),
        ) { index ->
            val icon = icons[index]
            val selected by animateFloatAsState(if (icon.key == selectedKey) 1f else 0f, IslandMotion.float(), label = "stackSelected")
            val shape = RoundedCornerShape(14.dp)
            Box(
                Modifier
                    .fillMaxSize()
                    .maskClip(shape)
                    .maskBorder(BorderStroke(2.dp, ring.copy(alpha = selected)), shape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .then(
                        if (interactive && icon.onSelect != null) {
                            Modifier.pointerInput(icon.key) {
                                detectTapGestures(
                                    onLongPress = startClear?.let { start -> { _ -> start() } },
                                    onTap = { IslandHaptics.button(hapticContext); onInteraction(); icon.onSelect.invoke() },
                                )
                            }
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(
                    LocalIslandBitmapFlat provides true,
                    LocalIslandIconColor provides if (accent != null) ring else LocalIslandIconColor.current,
                    LocalLayoutDirection provides LayoutDirection.Ltr,
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { icon.content(itemWidth) }
                }
            }
        }
        }
        }
        if (onExpandAll != null) {
            Box(
                Modifier
                    .padding(end = 5.dp)
                    .size(itemWidth)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .pointerInput(Unit) {
                        detectTapGestures {
                            IslandHaptics.button(hapticContext)
                            onExpandAll()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Icon(
                    painter = androidx.compose.ui.res.painterResource(R.drawable.rounded_keyboard_arrow_down_24),
                    contentDescription = null,
                    tint = ring,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        }
        }
        }
    }
}

@Composable
fun IslandSideBubble(
    ownerKey: String?,
    bubbleFor: (String) -> SideBubble?,
    size: Dp,
    modifier: Modifier = Modifier,
    outlineColor: Color? = null,
    outlineThickness: Dp = 1.dp,
    maxIcons: Int = OVERLAP_MAX,
    overflow: QueueOverflow = QueueOverflow.Number,
    spread: () -> Float = { 1f },
    gatherToEnd: Boolean = true,
    side: (() -> Float)? = null,
    sideTarget: Boolean = false,
    travel: () -> Float = { 0f },
) {
    Box(modifier.height(size)) {
        AnimatedContent(
            targetState = ownerKey,
            transitionSpec = {
                (fadeIn(IslandMotion.expressiveDefaultEffects()) + scaleIn(IslandMotion.expressiveFastSpatial(), initialScale = 0.7f))
                    .togetherWith(fadeOut(IslandMotion.expressiveFastEffects()) + scaleOut(IslandMotion.expressiveFastEffects(), targetScale = 0.8f))
            },
            label = "sideBubble",
        ) { key ->
            val bubble = key?.let(bubbleFor)
            if (bubble != null) {
                val content = bubble.content
                if (content != null) {
                    Box(
                        Modifier
                            .size(size)
                            .clip(CircleShape)
                            .background(Color.Black)
                            .islandOutline(outlineColor, outlineThickness, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { content(size * LocalBubbleIconFraction.current) }
                } else {
                    IslandStackOverlap(
                        bubble.icons,
                        size,
                        outlineColor = outlineColor,
                        outlineThickness = outlineThickness,
                        maxIcons = maxIcons,
                        overflow = overflow,
                        spread = spread,
                        gatherToEnd = gatherToEnd,
                        side = side,
                        sideTarget = sideTarget,
                        travel = travel,
                        rotation = bubble.rotation,
                    )
                }
            }
        }
    }
}

fun inlineBubbleCell(bubble: SideBubble, ownerKey: String): CompactCell = CompactCell("bubble.inline.$ownerKey") {
    val tap = Modifier.pointerInput(bubble) { detectTapGestures { bubble.onOpen() } }
    val content = bubble.content
    val cell = LocalIslandCellSize.current
    if (content != null) {
        Box(tap.size(cell * 0.92f).clip(CircleShape).background(Color.Black), contentAlignment = Alignment.Center) {
            content(cell * 0.67f)
        }
    } else {
        IslandStackOverlap(bubble.icons, cell * 0.92f, modifier = tap)
    }
}

private const val SIDE_STAGGER = 0.18f
