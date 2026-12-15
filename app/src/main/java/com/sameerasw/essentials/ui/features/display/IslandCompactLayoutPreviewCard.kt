/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - Display
 * File: IslandCompactLayoutPreviewCard.kt
 * Description: Simple shape simulation of balanced compact layout and persistent ordering.
 */

package com.sameerasw.essentials.ui.features.display

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val IslandHeight = 48.dp
private val CameraSize = 30.dp
private val ItemHeight = 28.dp
private val SidePad = 8.dp
private val WideItem = 64.dp
private val SmallItem = 30.dp

@Composable
fun IslandCompactLayoutPreviewCard(
    balance: Boolean,
    persistentOrder: Boolean,
    modifier: Modifier = Modifier,
) {
    val leftId = if (persistentOrder) 1 else 2
    fun itemWidth(id: Int) = if (id == 1) WideItem else SmallItem
    val naturalLeft = itemWidth(leftId) + SidePad * 2
    val naturalRight = itemWidth(3 - leftId) + SidePad * 2
    val leftSide = if (balance) maxOf(naturalLeft, naturalRight) else naturalLeft
    val rightSide = if (balance) maxOf(naturalLeft, naturalRight) else naturalRight

    val pillLeft by animateDpAsState(leftSide, label = "pillLeft")
    val pillRight by animateDpAsState(rightSide, label = "pillRight")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall)
            .padding(vertical = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .offset(x = (pillRight - pillLeft) / 2)
                .width(pillLeft + pillRight + CameraSize)
                .height(IslandHeight)
                .background(MaterialTheme.colorScheme.inverseSurface, CircleShape),
        )
        Box(
            Modifier
                .size(CameraSize)
                .background(Color.Black, CircleShape)
                .border(2.dp, MaterialTheme.colorScheme.surfaceBright, CircleShape),
        )
        PreviewItem(1, if (leftId == 1) -1 else 1, if (leftId == 1) leftSide else rightSide, balance)
        PreviewItem(2, if (leftId == 2) -1 else 1, if (leftId == 2) leftSide else rightSide, balance)
    }
}

@Composable
private fun PreviewItem(id: Int, direction: Int, sideWidth: Dp, balance: Boolean) {
    val width = if (id == 1) WideItem else SmallItem
    val gap = if (balance) sideWidth - SidePad - width else SidePad
    val x by animateDpAsState((CameraSize / 2 + gap + width / 2) * direction, label = "item$id")
    val container = if (id == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
    val content = if (id == 1) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onTertiary
    Box(
        modifier = Modifier
            .offset(x = x)
            .size(width, ItemHeight)
            .background(container, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = id.toString(), color = content, style = MaterialTheme.typography.labelLarge)
    }
}
