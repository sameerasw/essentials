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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.island.model.CompactCell
import com.sameerasw.essentials.island.model.IslandItem

private val INLINE_TEXT_MAX_WIDTH = 104.dp

internal fun inlinePeekCells(item: IslandItem): List<CompactCell> {
    val line = item.line ?: return item.compact
    val text = line.inlineText ?: line.end
    val endSlot = line.endSlot
    val trailing =
        CompactCell("${item.key}.inline.text", edgePadded = true) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (text.isNotBlank()) {
                    Text(
                        text,
                        style = IslandTextStyles.compact,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = INLINE_TEXT_MAX_WIDTH),
                    )
                }
                endSlot?.invoke()
            }
        }.takeIf { text.isNotBlank() || endSlot != null }
    return listOfNotNull(item.compact.firstOrNull { !it.soloOnly }, trailing).ifEmpty { item.compact }
}
