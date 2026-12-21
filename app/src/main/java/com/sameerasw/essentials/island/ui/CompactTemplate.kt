package com.sameerasw.essentials.island.ui

import com.sameerasw.essentials.island.state.CompactCellWidths
import com.sameerasw.essentials.island.model.SideBubble
import kotlin.math.roundToInt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.animation.togetherWith
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.island.ui.components.LocalIslandChipInk
import com.sameerasw.essentials.island.ui.components.LocalIslandIconColor
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import com.sameerasw.essentials.island.state.CompactSideLimits
import androidx.compose.ui.layout.Placeable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Constraints
import com.sameerasw.essentials.island.model.CompactCell
import com.sameerasw.essentials.island.state.IslandUiState

@Composable
private fun ChipUnit(color: Color, spec: IslandLayoutSpec, startNeighbor: Boolean, endNeighbor: Boolean, content: @Composable () -> Unit) {
    val container by animateColorAsState(color, label = "islandChip")
    val ink = Color.Black
    val full = spec.cellSize / 2
    val startRadius by animateDpAsState(if (startNeighbor) 6.dp else full, IslandMotion.float(), label = "chipStart")
    val endRadius by animateDpAsState(if (endNeighbor) 6.dp else full, IslandMotion.float(), label = "chipEnd")
    CompositionLocalProvider(
        LocalIslandIconColor provides ink,
        LocalIslandTextColor provides ink,
        LocalIslandChipInk provides ink,
    ) {
        Row(
            modifier = Modifier
                .height(spec.cellSize)
                .defaultMinSize(minWidth = spec.cellSize)
                .clip(RoundedCornerShape(topStart = startRadius, bottomStart = startRadius, topEnd = endRadius, bottomEnd = endRadius))
                .background(container)
                .padding(horizontal = spec.contentGap / 2),
            horizontalArrangement = Arrangement.spacedBy(spec.cellSpacing / 2),
            verticalAlignment = Alignment.CenterVertically,
        ) { content() }
    }
}

@Composable
private fun ScaledCell(scale: Float, content: @Composable () -> Unit) {
    val base = LocalDensity.current
    Box(Modifier.fitHeight()) {
        if (scale == 1f) {
            content()
        } else {
            CompositionLocalProvider(LocalDensity provides Density(base.density * scale, base.fontScale / scale)) { content() }
        }
    }
}

private fun Modifier.fitHeight(): Modifier =
    layout { measurable, c ->
        val placeable = measurable.measure(c.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        val limit = c.maxHeight
        val factor = if (limit != Constraints.Infinity && placeable.height > limit) limit.toFloat() / placeable.height else 1f
        val width = (placeable.width * factor).roundToInt().coerceIn(c.minWidth, c.maxWidth)
        val height = (placeable.height * factor).roundToInt().coerceIn(c.minHeight, c.maxHeight)
        layout(width, height) {
            val x = (width - placeable.width * factor) / 2f
            val y = (height - placeable.height * factor) / 2f
            placeable.placeWithLayer(x.roundToInt(), y.roundToInt()) {
                scaleX = factor
                scaleY = factor
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }

private fun slotChipped(i: Int, beforeSlots: Int, beforeUnits: List<SlotUnit>, afterUnits: List<SlotUnit>): Boolean {
    val unit = if (i < beforeSlots) beforeUnits.getOrNull(beforeSlots - 1 - i) else afterUnits.getOrNull(i - beforeSlots)
    return unit?.chipColor != null
}

private class CellEntry(val itemKey: String, val cell: CompactCell)

private class SlotUnit(
    val key: String,
    val itemKey: String,
    val priority: Int,
    val before: Boolean,
    val cells: List<CellEntry>,
    val chipColor: Color?,
    val sideKeys: List<String>,
)

class CompactBubble(
    val progress: () -> Float = { 0f },
    val side: () -> Float = { 0f },
    val extent: () -> Int = { 0 },
)

@Composable
fun CompactTemplate(
    state: IslandUiState,
    spec: IslandLayoutSpec,
    onCellTap: (String) -> Unit,
    onCellLongPress: (String) -> Unit,
    bubble: CompactBubble = CompactBubble(),
    splitBubble: CompactBubble = CompactBubble(),
    onSlack: (Int) -> Unit = {},
    onBaseWidth: (Int) -> Unit = {},
    onNeed: (bubbleSide: Int, splitSide: Int) -> Unit = { _, _ -> },
) {
    val cellScale = spec.fontScale.coerceIn(0.8f, 1.3f)
    val iconColor = LocalIslandIconColor.current
    val primary = MaterialTheme.colorScheme.primary
    val cells = buildMap {
        state.items.values.forEach { item -> item.compact.forEach { put(it.key, item.key to it) } }
    }
    val splitAcrossCamera = spec.growDirection == 0 && state.arrangement.visibleItems.size == 1 &&
        state.arrangement.before.isNotEmpty() && state.arrangement.after.isNotEmpty()
    fun chipColorOf(itemKey: String): Color? =
        state.items[itemKey]?.takeIf { spec.chips && it.chip && !splitAcrossCamera }?.let { it.accent ?: iconColor ?: primary }

    fun group(keys: List<String>, before: Boolean): List<SlotUnit> {
        val units = mutableListOf<MutableList<CellEntry>>()
        keys.forEach { k ->
            val (itemKey, cell) = cells[k] ?: return@forEach
            val last = units.lastOrNull()
            if (chipColorOf(itemKey) != null && last != null && last[0].itemKey == itemKey) {
                last.add(CellEntry(itemKey, cell))
            } else {
                units.add(mutableListOf(CellEntry(itemKey, cell)))
            }
        }
        val ids = units.map { it[0].cell.key }
        return units.map {
            SlotUnit(it[0].cell.key, it[0].itemKey, state.items[it[0].itemKey]?.effectivePriority ?: 0, before, it, chipColorOf(it[0].itemKey), ids)
        }
    }

    val beforeUnits = group(state.arrangement.before.reversed(), true).reversed()
    val afterUnits = group(state.arrangement.after, false)

    val known = remember { HashMap<String, SlotUnit>() }
    (beforeUnits + afterUnits).forEach { known[it.key] = it }
    val multiPart = (beforeUnits + afterUnits).flatMap { u -> u.cells.map { u.itemKey } }
        .groupingBy { it }.eachCount().filterValues { it > 1 }.keys
    val settled = remember { booleanArrayOf(false) }
    val lingerBefore = remember { intArrayOf(0) }
    val lingerAfter = remember { intArrayOf(0) }
    val trim = remember { androidx.compose.runtime.mutableIntStateOf(0) }
    trim.intValue
    lingerBefore[0] = maxOf(lingerBefore[0], beforeUnits.size)
    lingerAfter[0] = maxOf(lingerAfter[0], afterUnits.size)
    val beforeSlots = lingerBefore[0]
    val afterSlots = lingerAfter[0]
    val beforeCount = beforeSlots

    @Composable
    fun Slot(before: Boolean, index: Int, units: List<SlotUnit>, linger: IntArray) {
        val target = units.getOrNull(index)?.key
        var shown by remember { mutableStateOf(if (settled[0]) null else target) }
        androidx.compose.runtime.LaunchedEffect(target) { shown = target }
        androidx.compose.runtime.LaunchedEffect(index >= units.size, units.size) {
            if (index >= units.size) {
                kotlinx.coroutines.delay(IslandMotion.COMPACT_MS + IslandMotion.wall(80L))
                if (linger[0] > units.size) {
                    linger[0] = units.size
                    trim.intValue++
                }
            }
        }
        val cameraOnEnd = if (spec.growDirection != 0) spec.growDirection < 0 else before
        val towardCamera: (Int) -> Int = { if (cameraOnEnd) it / 2 else -it / 2 }
        val edgeAnchored = spec.growDirection != 0
        AnimatedContent(
            targetState = shown,
            transitionSpec = {
                val from = initialState?.let { known[it] }
                val to = targetState?.let { known[it] }
                val swap = from != null && to != null && from.key !in to.sideKeys && to.key !in from.sideKeys
                val up = (to?.priority ?: 0) < (from?.priority ?: 0)
                val morph = from != null && to != null && from.itemKey == to.itemKey
                val spec2 = when {
                    morph -> fadeIn(motionTween(240, delayMillis = 40)) + scaleIn(IslandMotion.compactFloat(), initialScale = 0.9f) togetherWith
                        fadeOut(motionTween(180)) + scaleOut(IslandMotion.compactFloat(), targetScale = 0.9f)
                    swap -> (fadeIn(IslandMotion.contentIn()) + slideInVertically(IslandMotion.compactOffset) { if (up) it else -it })
                        .togetherWith(fadeOut(IslandMotion.contentOut()) + slideOutVertically(IslandMotion.compactOffset) { if (up) -it else it })
                    else -> (
                        fadeIn(motionTween(260, delayMillis = 60)) +
                            (if (edgeAnchored) EnterTransition.None else slideInHorizontally(IslandMotion.compactOffset, towardCamera)) +
                            scaleIn(IslandMotion.compactFloat(), initialScale = 0.5f)
                        ).togetherWith(
                            fadeOut(motionTween(220)) +
                                (if (edgeAnchored) ExitTransition.None else slideOutHorizontally(IslandMotion.compactOffset, towardCamera)) +
                                scaleOut(IslandMotion.compactFloat(), targetScale = 0.5f),
                        )
                }
                spec2.using(SizeTransform(clip = true) { _, _ -> IslandMotion.compactSize })
            },
            contentAlignment = Alignment.Center,
            label = "compactSlot",
            modifier = Modifier
                .animatePlacement(fromEnd = spec.growDirection == 0 && !before)
                .height(spec.cellSize),
        ) { k ->
            val unit = k?.let { known[it] }
            val live = k != null && k == target
            if (unit != null) {
                val tap = Modifier.pointerInput(unit.itemKey) {
                    detectTapGestures(
                        onTap = { onCellTap(unit.itemKey) },
                        onLongPress = { onCellLongPress(unit.itemKey) },
                    )
                }
                val measured = tap.clipToBounds().layout { measurable, c ->
                    val p = measurable.measure(c.copy(maxWidth = Constraints.Infinity))
                    if (live) com.sameerasw.essentials.island.state.CompactCellWidths.record(unit.cells.map { it.cell.key }, p.width)
                    if (p.width > c.maxWidth && c.minWidth == 0) {
                        layout(0, 0) {}
                    } else {
                        val w = p.width.coerceIn(c.minWidth, c.maxWidth)
                        layout(w, p.height) { p.place(0, 0) }
                    }
                }
                if (unit.chipColor != null) {
                    Box(measured) {
                        val at = units.indexOfFirst { it.key == unit.key }
                        val innerNeighbor = at > 0 && units[at - 1].chipColor != null
                        val outerNeighbor = at >= 0 && units.getOrNull(at + 1)?.chipColor != null
                        ChipUnit(unit.chipColor, spec, startNeighbor = if (before) outerNeighbor else innerNeighbor, endNeighbor = if (before) innerNeighbor else outerNeighbor) {
                            unit.cells.forEachIndexed { memberIndex, member ->
                                Box(
                                    modifier = Modifier
                                        .height(spec.cellSize)
                                        .then(
                                            if (member.cell.key.endsWith(".art") || member.cell.key.endsWith(".avatar")) {
                                                Modifier
                                            } else if (unit.itemKey in multiPart || unit.cells.size > 1) {
                                                Modifier.padding(
                                                    start = if (memberIndex == 0) spec.contentGap * 2 / 3 else 0.dp,
                                                    end = if (memberIndex == unit.cells.lastIndex) spec.contentGap * 2 / 3 else 0.dp,
                                                )
                                            } else {
                                                Modifier.defaultMinSize(minWidth = spec.cellSize).padding(horizontal = spec.contentGap * 2 / 3)
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) { ScaledCell(cellScale) { member.cell.content() } }
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = if (unit.itemKey in multiPart) measured.height(spec.cellSize) else measured.height(spec.cellSize).defaultMinSize(minWidth = spec.cellSize),
                        contentAlignment = Alignment.Center,
                    ) { ScaledCell(cellScale) { unit.cells[0].cell.content() } }
                }
            }
        }
    }

    val dismissPull = LocalDismissPull.current
    fun Placeable.PlacementScope.tucked(cell: Placeable, x: Int, y: Int, camera: Float) {
        cell.placeWithLayer(x, y) {
            val pull = dismissPull().coerceIn(0f, 1f)
            translationX = (camera - (x + cell.width / 2f)) * pull
            alpha = if (pull >= DISMISS_TUCKED) 0f else 1f
        }
    }

    Layout(
        modifier = Modifier.height(spec.compactHeight),
        content = {
            for (i in beforeSlots - 1 downTo 0) key("b$i") { Slot(true, i, beforeUnits, lingerBefore) }
            for (i in 0 until afterSlots) key("a$i") { Slot(false, i, afterUnits, lingerAfter) }
            SideEffect { settled[0] = true }
        },
    ) { measurables, constraints ->
        val spacing = spec.cellSpacing.roundToPx()
        val cameraSlot = spec.cameraSlotWidth.roundToPx()
        val limitLeft = CompactSideLimits.left.intValue
        val limitRight = CompactSideLimits.right.intValue
        val reserve = spacing + spec.edgeInset.roundToPx()
        val bubbleNow = if (state.sideBubble != null) bubble.extent().coerceAtLeast(0) else 0
        CompactCellWidths.bubbleExtent =
            if (state.sideBubble != null) maxOf(bubbleNow, CompactCellWidths.bubbleExtent) else 0
        val splitNow = if (state.splitBubble != null) splitBubble.extent().coerceAtLeast(0) else 0
        CompactCellWidths.splitBubbleExtent =
            if (state.splitBubble != null) maxOf(splitNow, CompactCellWidths.splitBubbleExtent) else 0
        val centered = spec.growDirection == 0
        val side = if (centered) bubble.side().coerceIn(0f, 1f) else 0f
        val bubbleOnRight = side >= 0.5f
        val splitSide = if (centered) splitBubble.side().coerceIn(0f, 1f) else 0f
        val splitOnRight = splitSide >= 0.5f
        fun reserveOf(hub: SideBubble?, now: Int, slot: CompactBubble): Int = hub?.let {
            minOf(now, (spec.compactHeight.toPx() * overlapMinFactor(it.icons)).roundToInt() + spec.contentGap.roundToPx())
        } ?: (slot.extent().coerceAtLeast(0) * slot.progress().coerceIn(0f, 1f)).roundToInt()
        val hubReserve = reserveOf(state.sideBubble, bubbleNow, bubble)
        val activityReserve = if (centered) reserveOf(state.splitBubble, splitNow, splitBubble) else 0
        val reserveLeft = (if (bubbleOnRight) 0 else hubReserve) + (if (splitOnRight) 0 else activityReserve)
        val reserveRight = (if (bubbleOnRight) hubReserve else 0) + (if (splitOnRight) activityReserve else 0)
        fun bodyLimit(limit: Int, taken: Int) = if (limit == Int.MAX_VALUE) limit else (limit - taken).coerceAtLeast(0)
        val symmetric = spec.splitBubbles && centered && state.splitBubble != null && state.sideBubble != null
        val roomLeft = bodyLimit(limitLeft, reserveLeft)
        val roomRight = bodyLimit(limitRight, reserveRight)
        val bodyLimitLeft = if (symmetric) minOf(roomLeft, roomRight) else roomLeft
        val bodyLimitRight = if (symmetric) minOf(roomLeft, roomRight) else roomRight
        val measuredSlots = arrayOfNulls<Placeable>(measurables.size)
        fun measureBudgeted(order: List<Int>, limit: Int) {
            var budget = if (limit == Int.MAX_VALUE) Int.MAX_VALUE else (limit - reserve).coerceAtLeast(0)
            order.forEach { i ->
                val max = if (budget == Int.MAX_VALUE) Constraints.Infinity else budget
                val p = measurables[i].measure(Constraints(maxWidth = max, maxHeight = constraints.maxHeight))
                measuredSlots[i] = p
                if (budget != Int.MAX_VALUE && p.width > 0) budget = (budget - p.width - spacing).coerceAtLeast(0)
            }
        }
        val all = measurables.indices.toList()
        when {
            cameraSlot == 0 -> measureBudgeted(all, Int.MAX_VALUE)
            spec.growDirection > 0 -> measureBudgeted(all, limitRight)
            spec.growDirection < 0 -> measureBudgeted(all.reversed(), limitLeft)
            else -> {
                measureBudgeted((beforeCount - 1 downTo 0).toList(), bodyLimitLeft)
                measureBudgeted((beforeCount until measurables.size).toList(), bodyLimitRight)
            }
        }
        val placeables = measuredSlots.map { it!! }
        val chipPlaceables = placeables.filterIndexed { i, _ -> slotChipped(i, beforeSlots, beforeUnits, afterUnits) }.toSet()
        val left = placeables.take(beforeCount).filter { it.width > 0 }
        val right = placeables.drop(beforeCount).filter { it.width > 0 }
        val chipGap = 2.dp.roundToPx()
        val itemOf = HashMap<Placeable, String>()
        val padded = HashSet<Placeable>()
        placeables.forEachIndexed { i, p ->
            val unit = if (i < beforeSlots) beforeUnits.getOrNull(beforeSlots - 1 - i) else afterUnits.getOrNull(i - beforeSlots)
            if (unit != null) itemOf[p] = unit.itemKey
            if (unit?.cells?.any { it.cell.edgePadded } == true) padded.add(p)
        }
        val siblingGap = spacing / 2
        fun gapAfter(list: List<Placeable>, i: Int) = when {
            i >= list.lastIndex -> spacing
            list[i] in chipPlaceables && list[i + 1] in chipPlaceables -> chipGap
            itemOf[list[i]] != null && itemOf[list[i]] == itemOf[list[i + 1]] -> siblingGap
            else -> spacing
        }
        fun content(list: List<Placeable>) = if (list.isEmpty()) 0 else list.sumOf { it.width } + list.indices.sumOf { if (it < list.lastIndex) gapAfter(list, it) else 0 }
        val height = spec.compactHeight.roundToPx()
        
        val squareCell = spec.cellSize.roundToPx()
        val opticalInset = spec.edgeInset.roundToPx()
        fun edgeInset(outer: Placeable?) =
            if (outer != null && outer !in chipPlaceables && (outer.width > squareCell || itemOf[outer] in multiPart || outer in padded)) opticalInset else 0
        if (cameraSlot == 0) {
            val cells = left + right
            onSlack(if (spec.balanceCompact) bubble.extent().coerceAtLeast(0) else 0)
            if (cells.isEmpty()) return@Layout layout(0, height) {}
            val pad = ((height - squareCell) / 2).coerceAtLeast(0)
            val startInset = edgeInset(cells.first())
            val endInset = edgeInset(cells.last())
            val width = pad * 2 + startInset + endInset + content(cells)
            onBaseWidth(width)
            onNeed(-1, -1)
            return@Layout layout(width, height) {
                var x = pad + startInset
                cells.forEachIndexed { index, it ->
                    tucked(it, x, (height - it.height) / 2, width / 2f)
                    x += it.width + gapAfter(cells, index)
                }
            }
        }
        if (spec.growDirection != 0) {
            val cells = left + right
            val inset = edgeInset(if (spec.growDirection > 0) cells.lastOrNull() else cells.firstOrNull())
            val body = content(cells) + if (cells.isEmpty()) 0 else spacing + inset
            val width = cameraSlot + body
            onBaseWidth(width)
            onNeed(-1, -1)
            return@Layout layout(width, height) {
                var x = if (spec.growDirection > 0) cameraSlot else spacing + inset
                val camera = if (spec.growDirection > 0) cameraSlot / 2f else width - cameraSlot / 2f
                cells.forEachIndexed { index, it ->
                    tucked(it, x, (height - it.height) / 2, camera)
                    x += it.width + gapAfter(cells, index)
                }
            }
        }
        // Cells hug the outer ends with the same edge padding on both sides; the slack sits around the camera.
        val leftInset = edgeInset(left.firstOrNull())
        val rightInset = edgeInset(right.lastOrNull())
        val hasCells = left.isNotEmpty() || right.isNotEmpty()
        val edge = if (hasCells) spacing else 0
        val needLeft = content(left) + leftInset + edge
        val needRight = content(right) + rightInset + edge
        val t = if (!hasCells) 0f else if (spec.balanceCompact) bubble.progress().coerceIn(0f, 1f) else 1f
        val mirrored = maxOf(needLeft, needRight)
        val extent = if (spec.balanceCompact) bubble.extent().coerceAtLeast(0) else 0
        val splitProgress = splitBubble.progress().coerceIn(0f, 1f)
        onSlack(if (spec.balanceCompact) extent else if (symmetric) 0 else needRight - needLeft)
        var leftSide: Int
        var rightSide: Int
        if (spec.balanceCompact && splitProgress > 0.001f) {
            val main = extent * bubble.progress().coerceIn(0f, 1f)
            val activity = splitBubble.extent().coerceAtLeast(0) * splitProgress
            val onLeft = main * (1f - side) + activity * (1f - splitSide)
            val onRight = main * side + activity * splitSide
            val total = if (hasCells) maxOf(needLeft + onLeft, needRight + onRight) else 0f
            leftSide = (total - onLeft).roundToInt().coerceIn(0, bodyLimitLeft)
            rightSide = (total - onRight).roundToInt().coerceIn(0, bodyLimitRight)
        } else {
            val leftNear = maxOf(needLeft, needRight - extent)
            val rightNear = maxOf(needRight, needLeft - extent)
            val balancedLeft = if (spec.balanceCompact) leftNear + (rightNear + extent - leftNear) * side else needLeft.toFloat()
            val balancedRight = if (spec.balanceCompact) leftNear + extent + (rightNear - leftNear - extent) * side else needRight.toFloat()
            leftSide = (mirrored + (balancedLeft - mirrored) * t).roundToInt().coerceAtMost(bodyLimitLeft)
            rightSide = (mirrored + (balancedRight - mirrored) * t).roundToInt().coerceAtMost(bodyLimitRight)
        }
        // Eased by the bubbles themselves, so the island never snaps as the second one arrives or leaves
        val paired = if (spec.splitBubbles && centered) minOf(bubble.progress(), splitProgress).coerceIn(0f, 1f) else 0f
        leftSide = (leftSide + (mirrored.coerceAtMost(bodyLimitLeft) - leftSide) * paired).roundToInt()
        rightSide = (rightSide + (mirrored.coerceAtMost(bodyLimitRight) - rightSide) * paired).roundToInt()
        onBaseWidth(minOf(mirrored, bodyLimitLeft, bodyLimitRight) * 2 + cameraSlot)
        onNeed(
            if (symmetric) mirrored else if (bubbleOnRight) needRight else needLeft,
            if (symmetric) mirrored else if (splitOnRight) needRight else needLeft,
        )
        CompactCellWidths.nearSide = minOf(leftSide, rightSide)
        val width = leftSide + rightSide + cameraSlot
        layout(width, height) {
            val camera = leftSide + cameraSlot / 2f
            var x = spacing + leftInset
            left.forEachIndexed { index, it ->
                tucked(it, x, (height - it.height) / 2, camera)
                x += it.width + gapAfter(left, index)
            }
            x = width - spacing - rightInset - content(right)
            right.forEachIndexed { index, it ->
                tucked(it, x, (height - it.height) / 2, camera)
                x += it.width + gapAfter(right, index)
            }
        }
    }
}

internal const val OPTICAL_INSET_RATIO = 0.15f

internal const val DISMISS_TUCKED = 0.97f

internal val LocalDismissPull = staticCompositionLocalOf<() -> Float> { { 0f } }
