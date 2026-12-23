/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Island
 * File: IslandShadow.kt
 * Description: Soft drop shadow drawn behind pill shaped island parts such as bubbles and the carousel.
 */

package com.sameerasw.essentials.island.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb

internal const val SHADOW_BLUR_SCALE = 0.866f

internal fun Modifier.pillShadow(
    spec: IslandLayoutSpec,
    color: () -> Color,
    factor: () -> Float,
    intensity: () -> Float = { 1f },
): Modifier =
    drawWithCache {
        val blurPx = spec.shadowBlur.toPx() * SHADOW_BLUR_SCALE
        val spreadPx = spec.shadowSpread.toPx()
        val dy = spec.shadowOffsetY.toPx()
        onDrawBehind {
            val bloom = factor()
            val alpha = spec.shadowOpacity * bloom * intensity()
            if (alpha <= 0f) return@onDrawBehind
            val spread = spreadPx * bloom
            val r = size.height / 2f + spread
            drawIntoCanvas {
                SoftRoundRect.draw(
                    it.nativeCanvas,
                    -spread, -spread + dy * bloom, size.width + spread, size.height + spread + dy * bloom,
                    corner = r, blur = blurPx * bloom, color = color().copy(alpha = alpha).toArgb(),
                )
            }
        }
    }
