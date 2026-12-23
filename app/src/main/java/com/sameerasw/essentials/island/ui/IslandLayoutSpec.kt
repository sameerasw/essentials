package com.sameerasw.essentials.island.ui

import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.state.CameraAnchor
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class IslandLayoutSpec(
    val cameraDiameter: Dp = 28.dp,
    val cameraGap: Dp = 6.dp,
    val contentGap: Dp = 6.dp,
    val verticalGap: Dp = 6.dp,
    val surfaceTop: Dp = 8.dp,
    val lineWidth: Dp = 360.dp,
    val peekWidth: Dp = lineWidth,
    val expandedWidth: Dp = 360.dp,
    val expandedCorner: Dp = 24.dp,
    val expandedPadding: Dp = 16.dp,
    val expandedTopPadding: Dp = 0.dp,
    val expandedOffsetY: Dp = 0.dp,
    val expandedBottomPadding: Dp = 12.dp,
    val expandedScale: Float = 1f,
    val carouselScale: Float = 1f,
    val fontScale: Float = 1f,
    val expandedOutset: Dp = 0.dp,
    val maxExpandedHeight: Dp = Dp.Unspecified,
    val cameraPresence: Float = 1f,
    val bondEdge: Boolean = false,
    val swipeDismiss: Boolean = false,
    val bondScale: Float = 0.7f,
    val bondFlatExpanded: Boolean = false,
    val bondKeepGap: Boolean = false,
    val bondRemoveGap: Boolean = false,
    val balanceCompact: Boolean = true,
    val dismissDown: Boolean = false,
    val gestureHints: Boolean = true,
    val neuralExpressive: Boolean = false,
    val neuralExpressiveAlways: Boolean = false,
    val glowIntensity: Float = 1f,
    val glowSize: Float = 1f,
    val glowColor: Color? = null,
    val transparency: Boolean = true,
    val transparencyIntensity: Float = 1f,
    val backdropBlur: Boolean = false,
    val backdropBlurRadius: Dp = 40.dp,
    val progressiveBlur: Boolean = true,
    val motionBlur: Boolean = false,
    val landscape: Boolean = false,
    val cameraAnchor: CameraAnchor = CameraAnchor.Center,
    val outlineColor: Color? = null,
    val outlineDynamic: Boolean = false,
    val outlineThickness: Dp = 1.dp,
    val outlineHiddenWhenExpanded: Boolean = false,
    val shadow: Boolean = false,
    val shadowBlur: Dp = 16.dp,
    val shadowSpread: Dp = 0.dp,
    val shadowOffsetY: Dp = 4.dp,
    val shadowOpacity: Float = 0.5f,
    val shadowDynamic: Boolean = false,
    val shadowInvertDark: Boolean = false,
    val shadowWhen: String = SettingsRepository.ISLAND_SHADOW_WHEN_ALWAYS,
    val pulseShadow: Boolean = false,
    val pulseBlur: Dp = 20.dp,
    val pulseSpread: Dp = 6.dp,
    val pulseOffsetY: Dp = 1.dp,
    val pulseOpacity: Float = 0.35f,
    val pulseDurationMs: Int = 1450,
    val queueInline: Boolean = false,
    val bubbleOnRight: Boolean = false,
    val splitBubbles: Boolean = false,
    val iconColorCustom: Color? = null,
    val iconDynamic: Boolean = true,
    val themedText: Boolean = false,
    val chips: Boolean = false,
    val iconMaterialYou: Boolean = true,
) {
    val compactHeight: Dp get() = cameraDiameter + verticalGap * 2
    val cameraSlotWidth: Dp get() = (cameraDiameter + cameraGap * 2) * cameraPresence
    val cellSize: Dp get() = (cameraDiameter + (verticalGap - contentGap) * 2).coerceAtLeast(cameraDiameter * 0.5f)
    val cellSpacing: Dp get() = contentGap
    val edgeInset: Dp get() = (compactHeight * OPTICAL_INSET_RATIO * (contentGap / 6.dp)).coerceAtLeast(cellSize / 4 - contentGap)

    val growDirection: Int get() = when (cameraAnchor) {
        CameraAnchor.Start -> 1
        CameraAnchor.End -> -1
        CameraAnchor.Center -> 0
    }
}
