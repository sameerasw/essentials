/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Island
 * File: InlinePeekCells.kt
 * Description: Compact cells shown while an alert peeks inside the main island.
 */

package com.sameerasw.essentials.island.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.island.model.CompactCell
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.ui.components.MarqueeText

private val INLINE_TEXT_MAX_WIDTH = 104.dp

internal fun inlinePeekCells(item: IslandItem): List<CompactCell> {
    val line = item.line ?: return item.compact
    val text = line.inlineText ?: line.end
    val endSlot = line.endSlot
    val trailing =
        CompactCell("${item.key}.inline.text", edgePadded = true) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (text.isNotBlank()) {
                    val style = IslandTextStyles.compact
                    val measurer = rememberTextMeasurer()
                    val density = LocalDensity.current
                    val width = remember(text, style, density) {
                        with(density) { measurer.measure(text, style, maxLines = 1, softWrap = false).size.width.toDp() + 2.dp }
                    }
                    MarqueeText(
                        text = text,
                        style = style,
                        modifier = Modifier.width(width.coerceAtMost(INLINE_TEXT_MAX_WIDTH)),
                    )
                }
                endSlot?.invoke()
            }
        }.takeIf { text.isNotBlank() || endSlot != null }
    return listOfNotNull(item.compact.firstOrNull { !it.soloOnly }, trailing).ifEmpty { item.compact }
}
