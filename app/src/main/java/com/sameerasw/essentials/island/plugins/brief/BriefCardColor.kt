package com.sameerasw.essentials.island.plugins.brief

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.sameerasw.essentials.island.ui.components.islandSectionBackground

private const val TRANSLUCENT_ALPHA = 0.55f

internal val LocalBriefTranslucentCards = compositionLocalOf { false }

@Composable
internal fun briefCardColor(accent: Color): Color {
    val solid = islandSectionBackground(accent)
    return if (LocalBriefTranslucentCards.current) solid.copy(alpha = TRANSLUCENT_ALPHA) else solid
}
