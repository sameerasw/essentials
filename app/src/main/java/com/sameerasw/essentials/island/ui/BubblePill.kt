package com.sameerasw.essentials.island.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.island.ui.components.MarqueeText
import com.sameerasw.essentials.island.ui.components.RollingText
import com.sameerasw.essentials.island.ui.components.isClockTime

const val BUBBLE_PILL_WIDTH = 2.3f

private const val ICON_ONLY_OVERFLOW = 2f

@Composable
internal fun BubblePillContent(
    label: String,
    color: Color,
    height: Dp,
    stacked: Boolean = false,
    icon: (@Composable () -> Unit)?,
) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = height * 0.19f), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val style = LocalTextStyle.current.copy(
            color = color,
            fontWeight = FontWeight.Bold,
            fontSize = with(density) { (height * 0.36f).toSp() },
        )
        val gap = height * 0.12f
        val dot = height * 0.14f
        val room = maxWidth - (if (icon != null) height * 0.66f + gap else 0.dp) - (if (stacked) dot + gap else 0.dp)
        val measurer = rememberTextMeasurer()
        val textWidth = with(density) { measurer.measure(label, style, maxLines = 1, softWrap = false).size.width.toDp() }
        val showText = label.isNotEmpty() && textWidth <= room * ICON_ONLY_OVERFLOW
        Row(
            Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
        ) {
            icon?.invoke()
            if (showText && label.isClockTime) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { RollingText(label, style = style) }
            } else if (showText) {
                AnimatedContent(
                    targetState = label,
                    contentKey = { if (it.any(Char::isDigit)) "" else it },
                    transitionSpec = { fadeIn(IslandMotion.expressiveFastEffects()) togetherWith fadeOut(IslandMotion.expressiveFastEffects()) },
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.weight(1f),
                    label = "bubblePillLabel",
                ) { shown ->
                    MarqueeText(shown, style, textAlign = TextAlign.Center, fadeWidth = height * 0.18f)
                }
            }
            if (stacked) Box(Modifier.size(dot).clip(CircleShape).background(color))
        }
    }
}
