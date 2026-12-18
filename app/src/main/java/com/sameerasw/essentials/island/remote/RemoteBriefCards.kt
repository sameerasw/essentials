package com.sameerasw.essentials.island.remote

import android.graphics.Bitmap
import android.os.Build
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
import androidx.compose.foundation.layout.aspectRatio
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
private val CardCorner = 24.dp
private val CardShape = RoundedCornerShape(CardCorner)
private val WideHeight = 64.dp

fun RemoteBriefCard.withShape(shape: String?): RemoteBriefCard =
    if (shape == null || shape == payload.shape) this else RemoteBriefCard(packageName, payload.copy(shape = shape), assets, handler)

fun List<RemoteBriefCard>.toBriefRows(): List<List<RemoteBriefCard>> {
    val rows = mutableListOf<MutableList<RemoteBriefCard>>()
    forEach { card ->
        val open = rows.lastOrNull()?.takeIf { card.isSquare && it.size == 1 && it.first().isSquare }
        if (open != null) open += card else rows += mutableListOf(card)
    }
    return rows
}

private val RemoteBriefCard.isSquare: Boolean get() = payload.shape == IslandCardShape.SQUARE

@Composable
fun RemoteBriefCardGroup(
    cards: List<RemoteBriefCard>,
    scope: IslandExpandedScope,
    onClick: (RemoteBriefCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    val first = cards.first()
    if (!first.isSquare) {
        val height = if (first.payload.drawsContent) Modifier.height(WideHeight) else Modifier
        CardSlot(first, scope, { onClick(first) }, modifier.fillMaxWidth().then(height)) { WideTemplate(first) }
        return
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        cards.forEach { card ->
            CardSlot(card, scope, { onClick(card) }, Modifier.weight(1f).aspectRatio(1f)) { SquareTemplate(card) }
        }
        if (cards.size == 1) Spacer(Modifier.weight(1f))
    }
}

// The app draws the slot when it can, the template covers the time before its first frame
@Composable
private fun CardSlot(
    card: RemoteBriefCard,
    scope: IslandExpandedScope,
    onClick: () -> Unit,
    modifier: Modifier,
    template: @Composable () -> Unit,
) {
    Box(
        modifier
            .clip(CardShape)
            .background(briefCardColor(islandAccent()))
            .clickable(onClick = onClick),
    ) {
        val session = if (card.payload.drawsContent) card.handler.surfaceSession(card.contentKey) else null
        if (session == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            template()
        } else {
            val density = LocalDensity.current
            val accent = scope.accent
            val live = rememberSurfaceLive(scope)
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
