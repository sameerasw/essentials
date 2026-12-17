/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Island
 * File: IslandShadow.kt
 * Description: Soft drop shadow drawn behind pill shaped island parts such as bubbles and the carousel.
 */

package com.sameerasw.essentials.island.ui

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb

internal fun Modifier.pillShadow(
    spec: IslandLayoutSpec,
    color: () -> Color,
    factor: () -> Float,
): Modifier =
    if (!spec.shadow) {
        this
    } else {
        drawWithCache {
            val blur = spec.shadowBlur.toPx().takeIf { it > 0f }?.let { BlurMaskFilter(it * 0.866f, BlurMaskFilter.Blur.NORMAL) }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val spread = spec.shadowSpread.toPx()
            val dy = spec.shadowOffsetY.toPx()
            onDrawBehind {
                val alpha = spec.shadowOpacity * factor()
                if (alpha <= 0f) return@onDrawBehind
                paint.color = color().copy(alpha = alpha).toArgb()
                paint.maskFilter = blur
                val r = size.height / 2f + spread
                drawIntoCanvas {
                    it.nativeCanvas.drawRoundRect(-spread, -spread + dy, size.width + spread, size.height + spread + dy, r, r, paint)
                }
            }
        }
    }
