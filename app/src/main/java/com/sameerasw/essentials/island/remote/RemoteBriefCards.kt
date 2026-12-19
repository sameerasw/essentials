package com.sameerasw.essentials.island.remote

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import com.sameerasw.essentials.island.model.IslandLiveCard
import com.sameerasw.essentials.island.ui.ScrollTickHaptics
import com.sameerasw.essentials.island.ui.components.RollingText
import com.sameerasw.essentials.island.ui.components.isClockTime
import com.sameerasw.essentials.island.ui.components.islandSectionBackground
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalDensity
import com.sameerasw.essentials.island.model.IslandExpandedScope
import androidx.compose.foundation.background
import com.sameerasw.essentials.island.ui.components.islandAccent
import com.sameerasw.essentials.island.plugins.brief.briefCardColor
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sameerasw.essentials.island.ui.IslandTextStyles
import com.sameerasw.essentials.island.ui.islandTextColor
import com.sameerasw.island.sdk.BriefCardPayload
import com.sameerasw.island.sdk.IslandCardShape
import com.sameerasw.island.sdk.IslandSurfaceKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

class RemoteBriefCard(
    val packageName: String,
    val payload: BriefCardPayload,
    val assets: Map<String, Bitmap>,
    val handler: RemoteItemHandler,
) {
    val key: String get() = "$packageName:${payload.key}"
    val surfaceKey: String get() = IslandSurfaceKey.brief(payload.key)
    val contentKey: String get() = IslandSurfaceKey.card(payload.key, payload.shape)
    val hasPage: Boolean get() = payload.pageHeightDp != null
}

object RemoteBriefCards {
    private val byPackage = MutableStateFlow<Map<String, List<RemoteBriefCard>>>(emptyMap())

    val cards: StateFlow<Map<String, List<RemoteBriefCard>>> = byPackage

    fun set(packageName: String, cards: List<RemoteBriefCard>) {
        byPackage.update { if (cards.isEmpty()) it - packageName else it + (packageName to cards) }
    }

    fun all(): List<RemoteBriefCard> = byPackage.value.values.flatten()
}

@Composable
private fun WideTemplate(card: RemoteBriefCard) {
    val payload = card.payload
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = WideHeight).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RemoteIcon(payload.iconId?.let(card.assets::get), payload.tone, 36.dp)
        Spacer(Modifier.width(12.dp))
        Text(payload.title, style = IslandTextStyles.title.copy(fontSize = 28.sp))
        Spacer(Modifier.width(12.dp))
        Text(
            text = payload.subtitle.orEmpty(),
            style = IslandTextStyles.body.copy(color = islandTextColor(), fontSize = 14.sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        payload.trailingIconId?.let { id ->
            RemoteIcon(card.assets[id], payload.trailingTone, if (payload.trailingText == null) 20.dp else 16.dp)
        }
        payload.trailingText?.let {
            Spacer(Modifier.width(4.dp))
            Text(it, style = IslandTextStyles.body.copy(fontSize = 12.sp))
        }
    }
}

private const val TEMPLATE_FALLBACK_MS = 1500L
private val SquareGap = 8.dp
private val SquarePeek = 48.dp
private const val COVER_SOLID_AT = 0.2f
private const val COVER_GONE_AT = 0.6f
private val CardCorner = 24.dp
private val CardShape = RoundedCornerShape(CardCorner)
private val WideHeight = 64.dp

fun RemoteBriefCard.withShape(shape: String?): RemoteBriefCard =
    if (shape == null || shape == payload.shape) this else RemoteBriefCard(packageName, payload.copy(shape = shape), assets, handler)

fun RemoteBriefCard.activate(scope: IslandExpandedScope, openPage: () -> Unit) {
    val tap = payload.onTap
    if (tap == null) {
        if (hasPage) openPage()
    } else if (handler.invoke(tap, payload.key, emptySet())) {
        scope.collapse()
    }
}

val RemoteBriefCard.isSquare: Boolean get() = payload.shape == IslandCardShape.SQUARE

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteBriefCardGroup(
    cards: List<RemoteBriefCard>,
    scope: IslandExpandedScope,
    onClick: (RemoteBriefCard) -> Unit,
    modifier: Modifier = Modifier,
    tiles: List<IslandLiveCard> = emptyList(),
    tilesAt: Int = cards.size,
) {
    val first = cards.firstOrNull()
    if (first == null && tiles.isEmpty()) return
    if (first != null && !first.isSquare) {
        val height = if (first.payload.drawsContent) Modifier.height(WideHeight) else Modifier
        CardSlot(first, scope, { onClick(first) }, modifier.fillMaxWidth().then(height).clip(CardShape)) { WideTemplate(first) }
        return
    }
    if (cards.size + tiles.size == 1) {
        if (first == null) {
            LiveWideCards(tiles, modifier)
        } else {
            val wide = first.withShape(IslandCardShape.WIDE)
            RemoteBriefCardGroup(listOf(wide), scope, { onClick(first) }, modifier)
        }
        return
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val at = tilesAt.coerceIn(0, cards.size)
        val slots: List<Any> = cards.take(at) + tiles + cards.drop(at)
        val total = slots.size
        if (total == 2) {
            val size = (maxWidth - SquareGap) / 2
            Row(horizontalArrangement = Arrangement.spacedBy(SquareGap)) {
                slots.forEach { slot ->
                    val shape = Modifier.size(size).clip(CardShape)
                    when (slot) {
                        is RemoteBriefCard -> CardSlot(slot, scope, { onClick(slot) }, shape) { SquareTemplate(slot) }
                        is IslandLiveCard -> LiveSquare(slot, shape)
                    }
                }
            }
        } else {
            // Two whole squares, with room left for a sliver of the next
            val size = (maxWidth - SquareGap * 2 - SquarePeek) / 2
            val state = rememberCarouselState { total }
            ScrollTickHaptics(state, { state.currentItem }, { state.isScrollInProgress })
            HorizontalMultiBrowseCarousel(
                state = state,
                modifier = Modifier.fillMaxWidth().height(size),
                preferredItemWidth = size,
                itemSpacing = SquareGap,
                minSmallItemWidth = SquarePeek,
                maxSmallItemWidth = SquarePeek,
            ) { index ->
                val slot = slots.getOrNull(index)
                if (slot is IslandLiveCard) LiveSquare(slot, Modifier.fillMaxSize().maskClip(CardShape))
                val card = slot as? RemoteBriefCard ?: return@HorizontalMultiBrowseCarousel
                val info = carouselItemDrawInfo
                val whole by remember(info) { derivedStateOf { info.size >= info.maxSize - 1f } }
                val cover = {
                    val range = info.maxSize - info.minSize
                    val shown = if (range > 0f) (info.size - info.minSize) / range else 1f
                    ((COVER_GONE_AT - shown) / (COVER_GONE_AT - COVER_SOLID_AT)).coerceIn(0f, 1f)
                }
                CardSlot(
                    card = card,
                    scope = scope,
                    onClick = { onClick(card) },
                    modifier = Modifier.fillMaxSize().maskClip(CardShape),
                    whole = whole,
                    moving = state.isScrollInProgress,
                    cover = cover,
                ) { SquareTemplate(card) }
            }
        }
    }
}

@Composable
private fun LiveSquare(tile: IslandLiveCard, modifier: Modifier) {
    Column(
        modifier
            .background(briefCardColor(islandAccent()))
            .clickable { tile.onClick?.invoke() }
            .padding(14.dp),
    ) {
        Box(Modifier.fillMaxWidth().weight(1f)) { tile.icon() }
        LiveValue(tile.value)
        Text(
            text = tile.label,
            style = IslandTextStyles.body.copy(color = islandTextColor(), fontSize = 14.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun LiveWideCards(tiles: List<IslandLiveCard>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(SquareGap)) {
        tiles.forEach { tile ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(briefCardColor(islandAccent()))
                    .clickable { tile.onClick?.invoke() }
                    .heightIn(min = WideHeight)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tile.icon()
                Spacer(Modifier.width(12.dp))
                LiveValue(tile.value)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = tile.label,
                    style = IslandTextStyles.body.copy(color = islandTextColor(), fontSize = 14.sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun LiveValue(value: String) {
    val style = IslandTextStyles.title.copy(fontSize = 28.sp)
    if (value.isClockTime) {
        RollingText(value, style = style)
    } else {
        Text(value, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CardCover(packageName: String) {
    val context = LocalContext.current
    val icon = remember(packageName) {
        runCatching { context.packageManager.getApplicationIcon(packageName).toBitmap(96, 96).asImageBitmap() }.getOrNull()
    }
    Box(Modifier.fillMaxSize().background(islandSectionBackground(islandAccent())), contentAlignment = Alignment.Center) {
        icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(28.dp)) }
    }
}

// The app draws the slot when it can, the template covers the time before its first frame
@Composable
private fun CardSlot(
    card: RemoteBriefCard,
    scope: IslandExpandedScope,
    onClick: () -> Unit,
    modifier: Modifier,
    whole: Boolean = true,
    moving: Boolean = false,
    cover: (() -> Float)? = null,
    template: @Composable () -> Unit,
) {
    Box(
        modifier
            .background(briefCardColor(islandAccent()))
            .clickable(onClick = onClick),
    ) {
        val session = if (card.payload.drawsContent) card.handler.surfaceSession(card.contentKey) else null
        if (session == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            template()
        } else {
            val density = LocalDensity.current
            val accent = scope.accent
            val live = rememberSurfaceLive(scope) && whole && !moving
            val snapshot = card.handler.snapshot(card.contentKey)
            LaunchedEffect(scope.spec, density.density, accent) { card.handler.onLayout(scope.spec, density.density, accent) }
            // The template looks different from the app's own drawing, so only fall back to it if nothing ever arrives
            var waited by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                delay(TEMPLATE_FALLBACK_MS)
                waited = true
            }
            if (waited && snapshot == null && !session.hasSurface) template()
            BoxWithConstraints(Modifier.fillMaxSize()) {
                RemoteSurfaceBox(
                    session = session,
                    widthPx = constraints.maxWidth,
                    heightPx = constraints.maxHeight,
                    cornerPx = with(density) { CardCorner.toPx() },
                    showLive = live && session.hasSurface,
                    snapshot = snapshot,
                    modifier = Modifier.fillMaxSize(),
                    holdSnapshot = true,
                )
            }
        }
        if (cover != null) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = cover() }) { CardCover(card.packageName) }
        }
    }
}

@Composable
private fun SquareTemplate(card: RemoteBriefCard) {
    val payload = card.payload
    Column(Modifier.fillMaxSize().padding(14.dp)) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                RemoteIcon(payload.iconId?.let(card.assets::get), payload.tone, minOf(maxWidth, maxHeight))
            }
            Row(Modifier.align(Alignment.TopEnd), verticalAlignment = Alignment.CenterVertically) {
                payload.trailingIconId?.let { id -> RemoteIcon(card.assets[id], payload.trailingTone, 16.dp) }
                payload.trailingText?.let {
                    Spacer(Modifier.width(4.dp))
                    Text(it, style = IslandTextStyles.body.copy(fontSize = 12.sp), maxLines = 1)
                }
            }
        }
        Text(payload.title, style = IslandTextStyles.title.copy(fontSize = 28.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            text = payload.subtitle.orEmpty(),
            style = IslandTextStyles.body.copy(color = islandTextColor(), fontSize = 14.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
