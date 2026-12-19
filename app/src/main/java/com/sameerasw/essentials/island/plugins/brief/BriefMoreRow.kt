package com.sameerasw.essentials.island.plugins.brief

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.ui.IslandHaptics
import com.sameerasw.essentials.island.ui.IslandMotion
import com.sameerasw.essentials.island.ui.components.IslandIcon
import com.sameerasw.essentials.island.ui.components.islandAccent
import com.sameerasw.essentials.island.ui.islandOutline

internal object BriefMore {
    var items by mutableStateOf<List<BriefCarouselItem>>(emptyList())
    var open by mutableStateOf(false)
    var owner: Any? = null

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
    shadow: Modifier,
    outlineColor: Color?,
    outlineThickness: Dp,
    onInteraction: () -> Unit,
    stack: (@Composable () -> Unit)?,
) {
    val context = LocalContext.current
    var lastItems by remember { mutableStateOf(items) }
    if (items.isNotEmpty()) lastItems = items
    val arrival = remember { MutableTransitionState(false) }
    arrival.targetState = items.isNotEmpty()
    val open = items.isNotEmpty() && (BriefMore.open || stack == null)
    val progress by animateFloatAsState(if (open) 1f else 0f, IslandMotion.expressiveDefaultSpatial(), label = "briefMore")
    val toggle = { value: Boolean ->
        IslandHaptics.button(context)
        onInteraction()
        BriefMore.open = value
        SettingsRepository(context).putBoolean(SettingsRepository.KEY_ISLAND_BRIEF_CAROUSEL_LAST_HIDDEN, value)
    }

    val interaction by rememberUpdatedState(onInteraction)
    Row(
        modifier = Modifier
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    do {
                        interaction()
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                    interaction()
                }
            }
            .pointerInput(Unit) { detectTapGestures {} },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (stack != null) {
            Capsule(
                collapse = { progress },
                collapsed = open,
                iconRes = R.drawable.rounded_notifications_unread_24,
                shadow = shadow,
                outlineColor = outlineColor,
                outlineThickness = outlineThickness,
                onExpand = { toggle(false) },
                content = stack,
            )
        }
        AnimatedVisibility(
            visibleState = arrival,
            enter = fadeIn(IslandMotion.contentIn()) +
                scaleIn(IslandMotion.expressiveDefaultSpatial(), initialScale = 0.6f) +
                expandHorizontally(IslandMotion.expressiveDefaultSpatial(), expandFrom = Alignment.Start, clip = false),
            exit = fadeOut(IslandMotion.contentOut()) +
                scaleOut(IslandMotion.expressiveDefaultSpatial(), targetScale = 0.6f) +
                shrinkHorizontally(IslandMotion.expressiveDefaultSpatial(), shrinkTowards = Alignment.Start, clip = false),
        ) {
            Box(Modifier.padding(start = if (stack != null) Gap else 0.dp)) {
                Capsule(
                    collapse = { 1f - progress },
                    collapsed = !open,
                    iconRes = R.drawable.rounded_add_24,
                    shadow = shadow,
                    outlineColor = outlineColor,
                    outlineThickness = outlineThickness,
                    onExpand = { toggle(true) },
                ) {
                    val natural = ItemWidth * lastItems.size + ItemGap * (lastItems.size - 1).coerceAtLeast(0) + Inset * 2
                    val room = if (stack != null) maxWidth - ButtonSize - Gap else maxWidth
                    val width by animateDpAsState(natural.coerceIn(ButtonSize, room), IslandMotion.expressiveDefaultSpatial(), label = "briefMoreWidth")
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(Color.Black)
                            .islandOutline(outlineColor, outlineThickness, CircleShape)
                            .width(width.coerceAtLeast(ButtonSize))
                            .padding(Inset),
                    ) {
                        BriefItemsCarousel(lastItems, ButtonSize - Inset * 2)
                    }
                }
            }
        }
    }
}

// Content keeps its full size and gets clipped by the shrinking capsule, so nothing reflows mid-animation
@Composable
private fun Capsule(
    collapse: () -> Float,
    collapsed: Boolean,
    iconRes: Int,
    shadow: Modifier,
    outlineColor: Color?,
    outlineThickness: Dp,
    onExpand: () -> Unit,
    content: @Composable () -> Unit,
) {
    val latestCollapse by rememberUpdatedState(collapse)
    val morphing by remember { derivedStateOf { latestCollapse() > 0.001f } }
    val surface = if (morphing) {
        Modifier
            .clip(CircleShape)
            .background(Color.Black)
            .islandOutline(outlineColor, outlineThickness, CircleShape)
    } else {
        Modifier
    }
    Layout(
        modifier = shadow.then(surface),
        content = {
            Box(Modifier.graphicsLayer { alpha = (1f - latestCollapse() / 0.6f).coerceIn(0f, 1f) }) { content() }
            Box(
                if (collapsed) Modifier.clickable(onClick = onExpand) else Modifier,
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.graphicsLayer {
                        val shown = ((latestCollapse() - 0.4f) / 0.6f).coerceIn(0f, 1f)
                        scaleX = shown
                        scaleY = shown
                        alpha = shown
                    },
                ) {
                    IslandIcon(iconRes, tint = islandAccent(), size = 20.dp)
                }
            }
        },
    ) { measurables, _ ->
        val body = measurables[0].measure(Constraints())
        val button = ButtonSize.roundToPx()
        val width = lerp(body.width, button, latestCollapse()).coerceAtLeast(button)
        val height = body.height.coerceAtLeast(button)
        val cover = measurables[1].measure(Constraints.fixed(width, height))
        layout(width, height) {
            body.place(0, (height - body.height) / 2)
            cover.place(0, 0)
        }
    }
}
