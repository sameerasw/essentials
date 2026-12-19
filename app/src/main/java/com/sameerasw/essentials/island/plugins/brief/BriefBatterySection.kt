package com.sameerasw.essentials.island.plugins.brief

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.island.ui.IslandTextStyles
import com.sameerasw.essentials.island.ui.ScrollTickHaptics
import com.sameerasw.essentials.island.ui.components.IslandIcon
import com.sameerasw.essentials.island.ui.motionSpring

internal data class BriefDevice(
    val key: String,
    val iconRes: Int,
    val level: Int,
    val charging: Boolean = false,
    val shielded: Boolean = false,
    val color: Color? = null,
)

private val TileSize = 76.dp
private val TileGap = 6.dp
private val TileShape = RoundedCornerShape(22.dp)
private const val PERCENT_GAP_DEGREES = 80f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BriefBatterySection(
    devices: List<BriefDevice>,
    accent: Color,
    showPercentage: Boolean,
    onClick: (BriefDevice) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth().height(TileSize)) {
        val fits = TileSize * devices.size + TileGap * (devices.size - 1).coerceAtLeast(0) <= maxWidth
        if (fits) {
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(TileGap, Alignment.CenterHorizontally),
            ) {
                devices.forEach { device ->
                    BatteryTile(device, accent, showPercentage, Modifier.size(TileSize).clip(TileShape).clickable { onClick(device) })
                }
            }
        } else {
            val state = rememberCarouselState { devices.size }
            ScrollTickHaptics(state, { state.currentItem }, { state.isScrollInProgress })
            HorizontalMultiBrowseCarousel(
                state = state,
                modifier = Modifier.fillMaxSize(),
                preferredItemWidth = TileSize,
                itemSpacing = TileGap,
                contentPadding = PaddingValues(0.dp),
            ) { index ->
                val device = devices[index]
                BatteryTile(device, accent, showPercentage, Modifier.fillMaxSize().maskClip(TileShape).clickable { onClick(device) })
            }
        }
    }
}

@Composable
private fun BatteryTile(device: BriefDevice, accent: Color, showPercentage: Boolean, modifier: Modifier) {
    val ringColor = when {
        device.level <= 10 -> Color(0xFFFF5449)
        device.level < 20 -> Color(0xFFFFD54F)
        else -> device.color ?: accent
    }
    val status = when {
        device.shielded -> R.drawable.rounded_shield_filled_24
        device.charging -> R.drawable.rounded_bolt_filled_24
        else -> null
    }
    val gap = if (showPercentage || status != null) PERCENT_GAP_DEGREES else 0f
    val fraction by animateFloatAsState(device.level.coerceIn(0, 100) / 100f, motionSpring(), label = "briefBattery")
    Box(modifier.background(briefCardColor(accent)).padding(10.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.09f
            val diameter = size.minDimension - stroke
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arc = Size(diameter, diameter)
            val start = -90f + gap / 2f
            val sweep = 360f - gap
            val style = Stroke(stroke, cap = StrokeCap.Round)
            drawArc(Color.White.copy(alpha = 0.16f), start, sweep, false, topLeft, arc, style = style)
            if (fraction > 0f) drawArc(ringColor, start, sweep * fraction, false, topLeft, arc, style = style)
        }
        IslandIcon(device.iconRes, tint = Color.White, size = 24.dp)
        Row(
            Modifier.align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            status?.let { IslandIcon(it, tint = ringColor, size = 10.dp) }
            if (showPercentage) {
                Text(
                    "${device.level}",
                    style = IslandTextStyles.compact.copy(fontSize = 10.sp, lineHeight = 10.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
            }
        }
    }
}
