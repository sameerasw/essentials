package com.sameerasw.essentials.island.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import kotlin.math.roundToInt

private const val WIDE = 2.4f

// Stretches out of the bubble while it is held, then hands over to the shade
@Composable
internal fun ShadeHoldPill(progress: () -> Float, bubbleWidth: () -> Int, size: Dp) {
    Box(
        Modifier
            .layout { measurable, _ ->
                val height = size.roundToPx()
                val full = maxOf(bubbleWidth(), (height * WIDE).roundToInt())
                val width = (height + (full - height) * progress()).roundToInt().coerceAtLeast(height)
                val placeable = measurable.measure(Constraints.fixed(width, height))
                layout(bubbleWidth(), height) { placeable.place((bubbleWidth() - width) / 2, 0) }
            }
            .graphicsLayer { alpha = (progress() * 4f).coerceIn(0f, 1f) }
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.rounded_notifications_unread_24),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(20.dp).graphicsLayer {
                val scale = 0.6f + 0.4f * progress()
                scaleX = scale
                scaleY = scale
                rotationZ = kotlin.math.sin(progress() * 18f) * 14f * (1f - progress().coerceIn(0f, 1f))
            },
        )
    }
}
