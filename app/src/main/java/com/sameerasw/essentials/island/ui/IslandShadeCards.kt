package com.sameerasw.essentials.island.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.sameerasw.essentials.domain.model.NotificationActionItem
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.BasicTextField
import com.sameerasw.essentials.R
import com.sameerasw.essentials.island.model.IslandShade
import com.sameerasw.essentials.island.model.ShadeEntry
import com.sameerasw.essentials.island.model.ShadeGroup
import com.sameerasw.essentials.island.model.ShadeSection
import com.sameerasw.essentials.island.plugins.notifications.ShadeSummaries
import com.sameerasw.essentials.island.plugins.notifications.SummaryChip
import com.sameerasw.essentials.island.plugins.notifications.rememberTimeAgo
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val OUTER_CORNER = 28.dp
private val INNER_CORNER = 4.dp
private val ITEM_GAP = 2.dp
private val ICON_SIZE = 42.dp
private const val SHELF_ICONS = 8
private const val CARD_ALPHA = 0.80f
private val DISMISS_DISTANCE = 104.dp
private val RUMBLE_DEAD_ZONE = 3.dp
private val SHELF_SLOT = 32.dp
internal val SHELF_REVEAL = 56.dp

@Composable
private fun cardColor() = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = CARD_ALPHA)

@Composable
internal fun ShadeGroupCards(
    group: ShadeGroup,
    first: Boolean,
    last: Boolean,
    expandFirst: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        if (group.collapsible) {
            if (group.section == ShadeSection.Silent) {
                SilentSectionHeader(group, first, last && !expanded, expanded, onToggle)
            } else {
                ShadeGroupHeader(group, first, last && !expanded, expanded, onToggle)
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(IslandMotion.expressiveDefaultSpatial()) + fadeIn(IslandMotion.contentIn()),
                exit = shrinkVertically(IslandMotion.expressiveDefaultSpatial()) + fadeOut(IslandMotion.contentOut()),
            ) {
                Column {
                    group.entries.forEachIndexed { index, entry ->
                        key(entry.key) {
                            Box(Modifier.padding(top = ITEM_GAP)) {
                                ShadeCard(entry, first = false, last = last && index == group.entries.lastIndex, startExpanded = false)
                            }
                        }
                    }
                }
            }
        } else {
            group.entries.forEach { entry ->
                key(entry.key) { ShadeCard(entry, first, last, startExpanded = expandFirst) }
            }
        }
    }
}

@Composable
private fun animatedShape(key: String, first: Boolean, last: Boolean): RoundedCornerShape {
    val swipe = LocalShadeSwipe.current
    val top by animateDpAsState(if (first) OUTER_CORNER else INNER_CORNER, IslandMotion.expressiveDefaultSpatial(), label = "shadeTop")
    val bottom by animateDpAsState(if (last) OUTER_CORNER else INNER_CORNER, IslandMotion.expressiveDefaultSpatial(), label = "shadeBottom")
    val upper = lerp(top.coerceAtLeast(0.dp), OUTER_CORNER, swipe?.roundTop(key) ?: 0f)
    val lower = lerp(bottom.coerceAtLeast(0.dp), OUTER_CORNER, swipe?.roundBottom(key) ?: 0f)
    return RoundedCornerShape(upper, upper, lower, lower)
}

@Composable
private fun ShadeIcon(entry: ShadeEntry) {
    Box(Modifier.size(ICON_SIZE + 4.dp)) {
        Box(Modifier.size(ICON_SIZE), contentAlignment = Alignment.Center) { entry.icon(ICON_SIZE) }
        entry.badge?.let { badge ->
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                contentAlignment = Alignment.Center,
            ) { badge(16.dp) }
        }
    }
}

@Composable
private fun ExpandPill(expanded: Boolean, count: Int?, onClick: () -> Unit) {
    val arrow by animateFloatAsState(if (expanded) 180f else 0f, IslandMotion.expressiveDefaultSpatial(), label = "shadeArrow")
    Row(
        Modifier
            .height(24.dp)
            .widthIn(min = 30.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (count != null) {
            Text("$count", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Spacer(Modifier.width(2.dp))
        }
        Icon(
            painterResource(R.drawable.rounded_keyboard_arrow_down_24),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = arrow },
        )
    }
}

@Composable
private fun HeaderLine(appName: String, timestamp: Long) {
    Text(
        text = "$appName • ${rememberTimeAgo(timestamp)}",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 14.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun Modifier.shadeSwipeToDismiss(
    key: String,
    dismissible: Boolean,
    onDismiss: () -> Unit,
): Modifier {
    val context = LocalContext.current
    var widthPx by remember { mutableIntStateOf(0) }
    val swipe = LocalShadeSwipe.current
    val density = LocalDensity.current
    val thresholdPx = with(density) { DISMISS_DISTANCE.toPx() }
    val deadZonePx = with(density) { RUMBLE_DEAD_ZONE.toPx() }
    val height = remember { Animatable(1f) }
    val drag = rememberDraggableState { delta -> swipe?.drag(context, delta) }
    return this
        .layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            layout(placeable.width, (placeable.height * height.value.coerceIn(0f, 1f)).roundToInt()) { placeable.place(0, 0) }
        }
        .onSizeChanged { widthPx = it.width }
        .graphicsLayer {
            val shift = swipe?.offsetFor(key) ?: 0f
            translationX = shift
            alpha = if (widthPx > 0 && swipe?.activeKey == key) 1f - (abs(shift) / widthPx).coerceIn(0f, 1f) else 1f
        }
        .draggable(
            state = drag,
            orientation = Orientation.Horizontal,
            onDragStarted = { swipe?.start(key, dismissible, thresholdPx, deadZonePx) },
            onDragStopped = { velocity ->
                val active = swipe ?: return@draggable
                if (!active.detached) active.stopRumble(context)
                val flung = abs(velocity) > 2500f && velocity * active.raw > 0f
                if (dismissible && (active.detached || flung)) {
                    if (!active.detached) IslandHaptics.swipeDetach(context)
                    active.flingOut(widthPx.toFloat())
                    height.animateTo(0f, IslandMotion.collapseFloat())
                    active.finish()
                    onDismiss()
                } else {
                    active.release()
                }
            },
        )
}

@Composable
private fun ShadeGroupHeader(group: ShadeGroup, first: Boolean, last: Boolean, expanded: Boolean, onToggle: () -> Unit) {
    val context = LocalContext.current
    val newest = group.entries.firstOrNull() ?: return
    val dismissible = group.entries.any { it.dismissible }
    fun toggle() {
        IslandHaptics.button(context)
        onToggle()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .shadeSwipeToDismiss(group.key, dismissible) {
                IslandShade.host?.dismissGroup(group.entries.filter { it.dismissible }.map { it.key })
            }
            .roundAtListEdges()
            .clip(animatedShape(group.key, first, last))
            .background(cardColor())
            .clickable { toggle() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        ShadeIcon(newest)
        Column(Modifier.weight(1f).padding(start = 10.dp, end = 8.dp).heightIn(min = ICON_SIZE), verticalArrangement = Arrangement.Center) {
            HeaderLine(newest.appName, newest.timestamp)
            AnimatedVisibility(
                visible = !expanded,
                enter = expandVertically(IslandMotion.expressiveDefaultSpatial()) + fadeIn(IslandMotion.contentIn()),
                exit = shrinkVertically(IslandMotion.expressiveDefaultSpatial()) + fadeOut(IslandMotion.contentOut()),
            ) {
                val summary = ShadeSummaries.summaries[group.key]
                Column {
                    if (summary?.chips?.isNotEmpty() == true) SummaryChips(summary.chips)
                    if (summary?.ai == true) {
                        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                painterResource(R.drawable.rounded_auto_awesome_24),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 2.dp).size(16.dp),
                            )
                            Text(
                                text = summary.text,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                                fontStyle = FontStyle.Italic,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        Column {
                            group.entries.take(IslandShade.previewLines).forEach { entry ->
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(entry.title) }
                                        if (entry.message.isNotBlank()) append("  ${entry.message.replace('\n', ' ')}")
                                    },
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            ExpandPill(expanded, group.entries.size) { toggle() }
            if (ShadeSummaries.summaries[group.key]?.stale == true) {
                Box(Modifier.padding(top = 10.dp, end = 8.dp).size(7.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
            }
        }
    }
}

@Composable
private fun SilentSectionHeader(group: ShadeGroup, first: Boolean, last: Boolean, expanded: Boolean, onToggle: () -> Unit) {
    val context = LocalContext.current
    val dismissible = group.entries.any { it.dismissible }
    fun toggle() {
        IslandHaptics.button(context)
        onToggle()
    }
    Column(
        Modifier
            .fillMaxWidth()
            .shadeSwipeToDismiss(group.key, dismissible) {
                IslandShade.host?.dismissGroup(group.entries.filter { it.dismissible }.map { it.key })
            }
            .roundAtListEdges()
            .clip(animatedShape(group.key, first, last))
            .background(cardColor())
            .clickable { toggle() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.island_sound_mode_silent),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            ExpandPill(expanded, group.entries.size) { toggle() }
        }
        AnimatedVisibility(
            visible = !expanded,
            enter = expandVertically(IslandMotion.expressiveDefaultSpatial()) + fadeIn(IslandMotion.contentIn()),
            exit = shrinkVertically(IslandMotion.expressiveDefaultSpatial()) + fadeOut(IslandMotion.contentOut()),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                group.entries.forEach { entry ->
                    key(entry.key) {
                        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                            entry.shelfIcon(20.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShadeCard(entry: ShadeEntry, first: Boolean, last: Boolean, startExpanded: Boolean) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(startExpanded) }
    Row(
        Modifier
            .fillMaxWidth()
            .shadeSwipeToDismiss(entry.key, entry.dismissible) {
                IslandShade.host?.dismiss(entry.key)
            }
            .roundAtListEdges()
            .clip(animatedShape(entry.key, first, last))
            .background(cardColor())
            .combinedClickable(
                onLongClick = {
                    IslandHaptics.longPress(context)
                    if (IslandShade.tapToExpand) IslandShade.host?.open(entry.key) else expanded = !expanded
                },
            ) {
                IslandHaptics.tap(context)
                if (IslandShade.tapToExpand) expanded = !expanded else IslandShade.host?.open(entry.key)
            }
            .animateContentSize(IslandMotion.size)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        ShadeIcon(entry)
        Column(Modifier.weight(1f).padding(start = 10.dp, end = 8.dp)) {
            val title = MaterialTheme.colorScheme.onSurface
            if (expanded) {
                HeaderLine(entry.appName, entry.timestamp)
                Text(entry.title, color = title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (entry.fullMessage.isNotBlank()) {
                    Text(
                        text = entry.fullMessage,
                        color = title,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        maxLines = 12,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
                ShadeDetails(entry)
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = entry.title,
                        color = title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = " • ${rememberTimeAgo(entry.timestamp)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        maxLines = 1,
                    )
                }
                if (entry.message.isNotBlank()) {
                    Text(
                        text = entry.message.replace('\n', ' '),
                        color = title,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (!expanded) {
            entry.thumbnail?.let { picture ->
                val image = remember(picture) { picture.asImageBitmap() }
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.padding(end = 8.dp).size(44.dp).clip(RoundedCornerShape(10.dp)),
                )
            }
        }
        ExpandPill(expanded, null) {
            IslandHaptics.button(context)
            expanded = !expanded
        }
    }
}

@Composable
private fun ShadeDetails(entry: ShadeEntry) {
    val context = LocalContext.current
    entry.image?.let { picture ->
        val image = remember(picture) { picture.asImageBitmap() }
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.padding(top = 10.dp).fillMaxWidth().height(160.dp).clip(RoundedCornerShape(16.dp)),
        )
    }
    if (entry.actions.isEmpty() && !entry.snoozable) return
    var replying by remember { mutableStateOf<NotificationActionItem?>(null) }
    replying?.let { action ->
        ShadeReply(
            onSend = { text ->
                replying = null
                IslandShade.host?.reply(entry.key, action, text)
            },
            onCancel = { replying = null },
        )
        return
    }
    val accent = MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            entry.actions.forEach { action ->
                Text(
                    text = action.title,
                    color = accent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            IslandHaptics.button(context)
                            if (action.isQuickReply) replying = action else IslandShade.host?.runAction(entry.key, action)
                        }
                        .padding(vertical = 8.dp),
                )
            }
        }
        if (entry.snoozable) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable {
                        IslandHaptics.button(context)
                        IslandShade.host?.snooze(entry.key)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.rounded_snooze_24), contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
        }
    }
}

internal class ShadeViewport {
    var coordinates by mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy())
}

internal val LocalShadeViewport = staticCompositionLocalOf { ShadeViewport() }

// Rounds a card against the list edges instead of letting them slice it flat
@Composable
private fun Modifier.roundAtListEdges(): Modifier {
    val viewport = LocalShadeViewport.current
    var card by remember { mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy()) }
    return onGloballyPositioned { card = it }.drawWithContent {
        val list = viewport.coordinates
        val own = card
        if (list == null || own == null || !list.isAttached || !own.isAttached) {
            drawContent()
            return@drawWithContent
        }
        val cardTop = list.localPositionOf(own, Offset.Zero).y
        val listHeight = list.size.height.toFloat()
        val start = (-cardTop).coerceAtLeast(0f)
        val end = (listHeight - cardTop).coerceAtMost(size.height)
        if (end <= start) return@drawWithContent
        val corner = OUTER_CORNER.toPx()
        val limit = (end - start) / 2f
        val top = (corner - cardTop).coerceIn(0f, corner).coerceAtMost(limit)
        val bottom = (cardTop + size.height - (listHeight - corner)).coerceIn(0f, corner).coerceAtMost(limit)
        val path = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(0f, start, size.width, end),
                    topLeft = CornerRadius(top),
                    topRight = CornerRadius(top),
                    bottomRight = CornerRadius(bottom),
                    bottomLeft = CornerRadius(bottom),
                ),
            )
        }
        clipPath(path) { this@drawWithContent.drawContent() }
    }
}

// How much of each card is still below the fold, from 1 (hidden) to 0 (scrolled into view)
private fun belowFold(state: LazyListState, index: Int, revealPx: Float, extraPx: Float = 0f): Float {
    val info = state.layoutInfo
    val visible = info.visibleItemsInfo
    if (visible.isEmpty()) return 0f
    val item = visible.firstOrNull { it.index == index } ?: return if (index > visible.last().index) 1f else 0f
    val shown = (info.viewportEndOffset + extraPx - item.offset) / minOf(revealPx, item.size.toFloat()).coerceAtLeast(1f)
    return (1f - shown).coerceIn(0f, 1f)
}

// Judged against the list as if the shelf took no room, so showing it cannot flip the answer back
internal fun shelfDemand(count: Int, state: LazyListState, revealPx: Float, takenPx: Float): Float {
    var sum = 0f
    for (index in 0 until count) sum += belowFold(state, index, revealPx, takenPx)
    return sum.coerceIn(0f, 1f)
}

@Composable
internal fun ShadeShelf(groups: List<ShadeGroup>, state: LazyListState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val revealPx = with(LocalDensity.current) { SHELF_REVEAL.toPx() }
    fun hidden(index: Int): Float = belowFold(state, index, revealPx)
    fun total(until: Int): Float {
        var sum = 0f
        for (i in 0 until until) sum += hidden(i)
        return sum
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .graphicsLayer { alpha = total(groups.size).coerceIn(0f, 1f) }
            .clip(CircleShape)
            .background(cardColor())
            .clickable {
                val next = groups.indices.firstOrNull { hidden(it) > 0.5f } ?: return@clickable
                IslandHaptics.button(context)
                scope.launch { state.animateScrollToItem(next) }
            }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        groups.forEachIndexed { index, group ->
            val entry = group.entries.firstOrNull() ?: return@forEachIndexed
            key(group.key) {
                ShelfSlot(SHELF_SLOT, { minOf(hidden(index), (SHELF_ICONS - total(index)).coerceAtLeast(0f)) }) {
                    if (group.section == ShadeSection.Silent) {
                        Icon(
                            painterResource(R.drawable.rounded_notifications_off_24),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        entry.shelfIcon(18.dp)
                    }
                }
            }
        }
        ShelfSlot(16.dp, { (total(groups.size) - SHELF_ICONS).coerceIn(0f, 1f) }) {
            Box(Modifier.size(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface))
        }
    }
}

@Composable
private fun ShelfSlot(width: Dp, presence: () -> Float, content: @Composable () -> Unit) {
    Box(
        Modifier
            .layout { measurable, constraints ->
                val full = width.roundToPx()
                val placeable = measurable.measure(constraints.copy(minWidth = full, maxWidth = full))
                val shown = (full * presence()).roundToInt()
                layout(shown, placeable.height) { placeable.place((shown - full) / 2, 0) }
            }
            .graphicsLayer {
                val p = presence()
                alpha = p
                scaleX = 0.5f + 0.5f * p
                scaleY = 0.5f + 0.5f * p
            },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
internal fun ShadeListActions(top: Dp) {
    Row(Modifier.fillMaxWidth().padding(top = top), verticalAlignment = Alignment.CenterVertically) {
        AnimatedVisibility(
            visible = IslandShade.undoCount > 0,
            enter = fadeIn(IslandMotion.contentIn()),
            exit = fadeOut(IslandMotion.contentOut()),
        ) {
            ShadeButton(R.drawable.ic_undo, stringResource(R.string.screenshot_action_undo), IslandShade.undoCount) { IslandShade.host?.undo() }
        }
        Spacer(Modifier.weight(1f))
        ShadeButton(R.drawable.rounded_delete_24, stringResource(R.string.label_clear_all), requireLongPress = true) { IslandShade.host?.clearAll() }
    }
}

@Composable
private fun ShadeButton(iconRes: Int, label: String, count: Int = 0, requireLongPress: Boolean = false, onClick: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val wiggle = remember { Animatable(0f) }
    val interactionModifier = if (requireLongPress) {
        Modifier.combinedClickable(
            onClick = {
                scope.launch {
                    listOf(5f, -5f, 4f, -4f, 0f).forEach { target ->
                        if (target != 0f) IslandHaptics.wiggle(context)
                        wiggle.animateTo(target, tween(45))
                    }
                }
            },
            onLongClick = {
                IslandHaptics.commit(context)
                onClick()
            },
        )
    } else {
        Modifier.clickable {
            IslandHaptics.button(context)
            onClick()
        }
    }
    Row(
        Modifier
            .height(40.dp)
            .graphicsLayer { translationX = wiggle.value.dp.toPx() }
            .clip(CircleShape)
            .background(cardColor())
            .then(interactionModifier)
            .padding(start = 16.dp, end = if (count > 0) 8.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val content = MaterialTheme.colorScheme.onSurface
        Icon(painterResource(iconRes), contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
        Text(label, color = content, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        if (count > 0) {
            Box(
                Modifier
                    .height(24.dp)
                    .widthIn(min = 24.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(horizontal = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("$count", color = content, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ShadeReply(onSend: (String) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var text by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }
    fun finish() {
        IslandHaptics.button(context)
        keyboard?.hide()
        val value = text.trim()
        if (value.isEmpty()) onCancel() else onSend(value)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (text.isEmpty()) {
                Text(stringResource(R.string.island_reply_hint), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp, maxLines = 1)
            }
            @Suppress("DEPRECATION")
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send, capitalization = KeyboardCapitalization.Sentences),
                keyboardActions = KeyboardActions(onSend = { finish() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .clickable { finish() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(if (text.isBlank()) R.drawable.rounded_close_24 else R.drawable.rounded_send_24),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun SummaryChips(chips: List<SummaryChip>) {
    Row(
        Modifier.padding(top = 6.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        chips.forEach { chip ->
            val container = if (chip.urgent) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
            val content = if (chip.urgent) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
            Row(
                Modifier.height(26.dp).clip(CircleShape).background(container).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    painterResource(chip.icon),
                    contentDescription = stringResource(chip.label, chip.count),
                    tint = content,
                    modifier = Modifier.size(14.dp),
                )
                Text("${chip.count}", color = content, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}
