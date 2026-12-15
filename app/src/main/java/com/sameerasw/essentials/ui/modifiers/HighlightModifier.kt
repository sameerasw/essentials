/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Module
 * File: HighlightModifier.kt
 * Description: UI layout element for HighlightModifier.kt.
 */

package com.sameerasw.essentials.ui.modifiers

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.repeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.delay
import kotlin.math.max

val LocalHighlightSetting = staticCompositionLocalOf<String?> { null }

private const val HIGHLIGHT_SCROLL_WINDOW_FRACTION = 0.6f

fun Modifier.highlight(
    key: String,
    current: String?,
    color: Color = Color.Unspecified,
    shape: Shape = RectangleShape,
): Modifier = linkKey(key).whatsNewSetting(key).highlight(current == key, color, shape)

fun Modifier.highlight(
    key: String,
    color: Color = Color.Unspecified,
    shape: Shape = RectangleShape,
): Modifier = linkKey(key).whatsNewSetting(key).composed { highlight(LocalHighlightSetting.current == key, color, shape) }

fun Modifier.highlight(
    enabled: Boolean,
    color: Color = Color.Unspecified,
    shape: Shape = RectangleShape,
): Modifier =
    composed {
        if (!enabled) return@composed Modifier

        val highlightColor =
            if (color == Color.Unspecified) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                color
            }

        val alpha = remember { Animatable(0f) }
        val bringIntoViewRequester = remember { BringIntoViewRequester() }
        val windowInfo = LocalWindowInfo.current
        var itemSize by remember { mutableStateOf(IntSize.Zero) }

        LaunchedEffect(enabled) {
            if (enabled) {
                delay(300)
                val size = itemSize.toSize()
                val targetHeight = max(size.height, windowInfo.containerSize.height * HIGHLIGHT_SCROLL_WINDOW_FRACTION)
                val margin = (targetHeight - size.height) / 2f
                bringIntoViewRequester.bringIntoView(Rect(0f, -margin, size.width, size.height + margin))
                bringIntoViewRequester.bringIntoView()
                alpha.animateTo(
                    targetValue = 0.7f,
                    animationSpec =
                        repeatable(
                            iterations = 3,
                            animation = tween(800, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                        ),
                )
                alpha.animateTo(0f) // Reset to 0 after pulses
            }
        }

        this.onSizeChanged { itemSize = it }.bringIntoViewRequester(bringIntoViewRequester).drawWithContent {
            drawContent()
            val outline = shape.createOutline(size, layoutDirection, this)
            drawOutline(
                outline = outline,
                color = highlightColor.copy(alpha = alpha.value),
            )
        }
    }
