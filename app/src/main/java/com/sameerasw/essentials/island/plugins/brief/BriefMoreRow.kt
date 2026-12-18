package com.sameerasw.essentials.island.plugins.brief

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.island.ui.IslandHaptics
import com.sameerasw.essentials.island.ui.components.IslandIcon
import com.sameerasw.essentials.island.ui.components.islandAccent
import com.sameerasw.essentials.island.ui.islandOutline
import com.sameerasw.essentials.island.ui.motionSpring

internal object BriefMore {
    var items by mutableStateOf<List<BriefCarouselItem>>(emptyList())
    var open by mutableStateOf(false)

    fun clear() {
        items = emptyList()
        open = false
    }
}

private val Gap = 8.dp
private val ButtonSize = 48.dp
private val Inset = 5.dp
private val ItemWidth = 96.dp
private val ItemGap = 6.dp

@Composable
internal fun BriefMoreRow(
    items: List<BriefCarouselItem>,
    maxWidth: Dp,
    outlineColor: Color?,
    outlineThickness: Dp,
    onInteraction: () -> Unit,
    stack: (@Composable () -> Unit)?,
) {
    val context = LocalContext.current
    val open = BriefMore.open || stack == null
    val toggle = { value: Boolean ->
        IslandHaptics.button(context)
        onInteraction()
        BriefMore.open = value
    }
    val surface = Modifier
        .clip(CircleShape)
        .background(Color.Black)
        .islandOutline(outlineColor, outlineThickness, CircleShape)

    Row(horizontalArrangement = Arrangement.spacedBy(Gap), verticalAlignment = Alignment.CenterVertically) {
        if (stack != null) {
            Swap(open) { collapsed ->
                if (collapsed) {
                    RoundButton(surface, R.drawable.rounded_notifications_unread_24) { toggle(false) }
                } else {
                    stack()
                }
            }
        }
        Swap(!open) { collapsed ->
            if (collapsed) {
                RoundButton(surface, R.drawable.rounded_add_24) { toggle(true) }
            } else {
                val natural = ItemWidth * items.size + ItemGap * (items.size - 1).coerceAtLeast(0) + Inset * 2
                val room = if (stack != null) maxWidth - ButtonSize - Gap else maxWidth
                Box(surface.width(natural.coerceAtMost(room)).padding(Inset)) {
                    BriefItemsCarousel(items, ButtonSize - Inset * 2)
                }
            }
        }
    }
}

@Composable
private fun Swap(collapsed: Boolean, content: @Composable (Boolean) -> Unit) {
    AnimatedContent(
        targetState = collapsed,
        transitionSpec = {
            (fadeIn() + scaleIn(initialScale = 0.85f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.85f)) using
                SizeTransform(clip = false) { _, _ -> motionSpring() }
        },
        contentAlignment = Alignment.Center,
        label = "briefMore",
    ) { content(it) }
}

@Composable
private fun RoundButton(surface: Modifier, iconRes: Int, onClick: () -> Unit) {
    Box(
        Modifier.size(ButtonSize).then(surface).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        IslandIcon(iconRes, tint = islandAccent(), size = 20.dp)
    }
}
