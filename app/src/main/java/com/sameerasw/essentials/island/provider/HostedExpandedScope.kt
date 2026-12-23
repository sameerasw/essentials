package com.sameerasw.essentials.island.provider

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.island.model.IslandExpandedScope
import com.sameerasw.essentials.island.state.CameraAnchor
import com.sameerasw.essentials.island.ui.IslandLayoutSpec
import com.sameerasw.island.sdk.HostInfo

internal class HostedExpandedScope(
    override val spec: IslandLayoutSpec,
    override val accent: Color,
    private val onCollapse: () -> Unit,
    private val onOpen: () -> Unit,
    private val onKeepAlive: () -> Unit,
) : IslandExpandedScope {
    override fun collapse() = onCollapse()

    override fun dismiss() = onCollapse()

    override fun openApp() = onOpen()

    override fun setTextInput(active: Boolean) {}

    override fun keepAlive() = onKeepAlive()
}

internal fun HostInfo.toLayoutSpec(): IslandLayoutSpec {
    fun px(value: Int) = (value / density.coerceAtLeast(0.1f)).dp
    val verticalGap = 6.dp
    val diameter = (px(compactHeightPx) - verticalGap * 2).coerceAtLeast(1.dp)
    return IslandLayoutSpec(
        cameraDiameter = diameter,
        cameraGap = ((px(cameraSlotWidthPx) - diameter) / 2).coerceAtLeast(0.dp),
        verticalGap = verticalGap,
        expandedWidth = px(expandedWidthPx),
        expandedCorner = px(cornerPx),
        expandedPadding = px(expandedPaddingPx),
        expandedTopPadding = px(cameraClearancePx - outsetPx - compactHeightPx).coerceAtLeast(0.dp),
        expandedOutset = px(outsetPx),
        cameraPresence = if (cameraSlotWidthPx > 0) 1f else 0f,
        cameraAnchor = when {
            growDirection > 0 -> CameraAnchor.Start
            growDirection < 0 -> CameraAnchor.End
            else -> CameraAnchor.Center
        },
    )
}
