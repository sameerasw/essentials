package com.sameerasw.essentials.island.remote

import android.graphics.Bitmap
import androidx.compose.foundation.background
import com.sameerasw.essentials.island.ui.components.islandAccent
import com.sameerasw.essentials.island.ui.components.islandSectionBackground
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
fun RemoteBriefCardRow(card: RemoteBriefCard, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val payload = card.payload
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(islandSectionBackground(islandAccent()))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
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

private val CardShape = RoundedCornerShape(16.dp)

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
fun RemoteBriefCardGroup(cards: List<RemoteBriefCard>, onClick: (RemoteBriefCard) -> Unit, modifier: Modifier = Modifier) {
    val first = cards.first()
    if (!first.isSquare) {
        RemoteBriefCardRow(first, { onClick(first) }, modifier)
        return
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        cards.forEach { card -> RemoteBriefCardSquare(card, { onClick(card) }, Modifier.weight(1f)) }
        if (cards.size == 1) Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun RemoteBriefCardSquare(card: RemoteBriefCard, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val payload = card.payload
    Column(
        modifier = modifier
            .aspectRatio(1f)
            .clip(CardShape)
            .background(islandSectionBackground(islandAccent()))
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RemoteIcon(payload.iconId?.let(card.assets::get), payload.tone, 36.dp)
            Spacer(Modifier.weight(1f))
            payload.trailingIconId?.let { id -> RemoteIcon(card.assets[id], payload.trailingTone, 16.dp) }
            payload.trailingText?.let {
                Spacer(Modifier.width(4.dp))
                Text(it, style = IslandTextStyles.body.copy(fontSize = 12.sp), maxLines = 1)
            }
        }
        Spacer(Modifier.weight(1f))
        Text(payload.title, style = IslandTextStyles.title.copy(fontSize = 28.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            text = payload.subtitle.orEmpty(),
            style = IslandTextStyles.body.copy(color = islandTextColor(), fontSize = 14.sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
