package com.sameerasw.essentials.island.plugins.brief

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import com.sameerasw.essentials.island.ui.LocalIslandTextColor
import com.sameerasw.essentials.island.ui.ScrollTickHaptics
import com.sameerasw.essentials.island.ui.components.LocalIslandChipInk
import com.sameerasw.essentials.island.ui.components.LocalIslandIconColor
import com.sameerasw.essentials.island.ui.components.islandAccent
import com.sameerasw.essentials.island.ui.components.islandSectionBackground
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

internal class BriefCarouselItem(
    val key: String,
    val onClick: (() -> Unit)?,
    val container: Color? = null,
    val content: @Composable () -> Unit,
)

private val PillWidth = 96.dp
private val PillGap = 6.dp
private const val SETTLE_MS = 350L

@Composable
internal fun BriefItemsCarousel(
    entries: List<BriefCarouselItem>,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    val state = rememberLazyListState()
    ScrollTickHaptics(state, { state.firstVisibleItemIndex }, { state.isScrollInProgress })
    LazyRow(
        state = state,
        modifier = modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(50)),
        horizontalArrangement = Arrangement.spacedBy(PillGap, Alignment.CenterHorizontally),
    ) {
        items(entries, key = { it.key }) { entry ->
            CarouselPill(entry, Modifier.animateItem().width(PillWidth).fillMaxHeight())
        }
    }
}

@Composable
internal fun rememberSettledItems(entries: List<BriefCarouselItem>): List<BriefCarouselItem> {
    val latest = entries.distinctBy { it.key }
    var settled by remember { mutableStateOf(latest) }
    val current by rememberUpdatedState(latest)
    LaunchedEffect(latest.map { it.key }) {
        delay(SETTLE_MS)
        settled = current
    }
    val live = latest.associateBy { it.key }
    return settled.map { live[it.key] ?: it }
}

@Composable
private fun CarouselPill(entry: BriefCarouselItem, modifier: Modifier) {
    val container = entry.container?.takeIf { it.luminance() <= 0.4f }
    val ink = if (container != null) Color.White else null
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(container ?: islandSectionBackground(entry.container ?: islandAccent()))
            .clickable(enabled = entry.onClick != null) { entry.onClick?.invoke() }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(
            LocalIslandIconColor provides ink,
            LocalIslandTextColor provides ink,
            LocalIslandChipInk provides ink,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                entry.content()
            }
        }
    }
}
