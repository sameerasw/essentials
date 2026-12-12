package com.sameerasw.essentials.island.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.StackIcon
import com.sameerasw.essentials.island.ui.components.islandAccent

private val GLYPH_KEYS = listOf(".icon", ".avatar", ".maneuver")

internal fun activityBubbleIcons(item: IslandItem, onSelect: () -> Unit): Pair<StackIcon, StackIcon?> {
    val glyph = item.compact.firstOrNull { cell -> GLYPH_KEYS.any { cell.key.endsWith(it) } } ?: item.compact.first()
    val progress = item.chipProgress
    val round = StackIcon(item.key, onSelect = onSelect, fill = true) { _ ->
        val accent = item.accent ?: islandAccent()
        Box(Modifier.fillMaxSize().drawBehind { progress?.let { drawPillProgress(it, accent) } }, contentAlignment = Alignment.Center) {
            glyph.content()
        }
    }
    val label = item.chipLabel?.takeIf { it.isNotBlank() } ?: return round to null
    val factor = (1.05f + 0.2f * label.length).coerceIn(1.6f, 3.2f)
    val wide = StackIcon(item.key, onSelect = onSelect, fill = true, widthFactor = factor) { height ->
        ActivityPill(label, progress, item.accent ?: islandAccent(), height) { glyph.content() }
    }
    return round to wide
}

@Composable
private fun ActivityPill(label: String, progress: Float?, accent: Color, height: Dp, glyph: @Composable () -> Unit) {
    Row(
        Modifier
            .fillMaxSize()
            .drawBehind { progress?.let { drawPillProgress(it, accent) } }
            .padding(horizontal = height * 0.19f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(height * 0.12f, Alignment.CenterHorizontally),
    ) {
        glyph()
        Text(
            text = label,
            color = accent,
            maxLines = 1,
            softWrap = false,
            fontWeight = FontWeight.Bold,
            fontSize = with(LocalDensity.current) { (height * 0.36f).toSp() },
        )
    }
}

private fun DrawScope.drawPillProgress(progress: Float, color: Color) {
    val stroke = size.height * 0.1f
    val inset = stroke / 2f
    val w = size.width - stroke
    val h = size.height - stroke
    val r = h / 2f
    val path = Path().apply {
        moveTo(inset + w / 2f, inset)
        lineTo(inset + w - r, inset)
        arcTo(Rect(Offset(inset + w - 2 * r, inset), Size(2 * r, h)), -90f, 180f, false)
        lineTo(inset + r, inset + h)
        arcTo(Rect(Offset(inset, inset), Size(2 * r, h)), 90f, 180f, false)
        close()
    }
    drawPath(path, color.copy(alpha = 0.25f), style = Stroke(stroke))
    val measure = PathMeasure().apply { setPath(path, false) }
    val segment = Path()
    measure.getSegment(0f, measure.length * progress.coerceIn(0f, 1f), segment, true)
    drawPath(segment, color, style = Stroke(stroke, cap = StrokeCap.Round))
}
