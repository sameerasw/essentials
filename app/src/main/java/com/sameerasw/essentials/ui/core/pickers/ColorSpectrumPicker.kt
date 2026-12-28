/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Core UI Pickers
 * File: ColorSpectrumPicker.kt
 * Description: Reusable pastel spectrum slider with an optional auto button and live preview.
 */

package com.sameerasw.essentials.ui.core.pickers

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.toColorInt
import com.sameerasw.essentials.R
import com.sameerasw.essentials.utils.HapticUtil

private const val MAX_HUE = 359f
private const val HAPTIC_STEP = 12f

private fun pastel(hue: Float): Color = Color.hsl(hue.coerceIn(0f, 360f), 0.85f, 0.8f)

private fun Color.toHex(): String = String.format("#%06X", 0xFFFFFF and toArgb())

private fun hueOf(colorHex: String): Float? =
    runCatching {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(colorHex.toColorInt(), hsl)
        hsl[0].coerceIn(0f, MAX_HUE)
    }.getOrNull()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorSpectrumPicker(
    selectedColorHex: String,
    onColorSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    allowAuto: Boolean = false,
    autoColor: Color = MaterialTheme.colorScheme.primary,
) {
    val view = LocalView.current
    val isAuto = allowAuto && selectedColorHex.equals("auto", ignoreCase = true)
    var hue by remember { mutableFloatStateOf(hueOf(selectedColorHex) ?: 0f) }
    var isDragging by remember { mutableStateOf(false) }
    val isActive = isDragging || !isAuto

    val surface = MaterialTheme.colorScheme.surfaceBright
    val background by animateColorAsState(
        if (isDragging) pastel(hue).copy(alpha = 0.35f).compositeOver(surface) else surface,
        label = "spectrumBackground",
    )
    val thumbScale by animateFloatAsState(if (isDragging) 1.25f else 1f, label = "spectrumThumb")
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val spectrum =
        remember(isRtl) {
            val colors = (0..12).map { pastel(it * MAX_HUE / 12f) }
            Brush.horizontalGradient(if (isRtl) colors.reversed() else colors)
        }
    val sliderDescription = stringResource(R.string.label_color)

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.extraSmall)
                .background(background)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (allowAuto) {
            val contentColor = if (autoColor.luminance() > 0.5f) Color.Black else Color.White
            Box(
                modifier =
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(autoColor)
                        .clickable {
                            HapticUtil.performVirtualKeyHaptic(view)
                            onColorSelected("auto")
                        },
                contentAlignment = Alignment.Center,
            ) {
                if (isAuto && !isDragging) {
                    Icon(
                        painter = painterResource(R.drawable.rounded_check_24),
                        contentDescription = stringResource(R.string.duo_battery_charging_color_auto),
                        tint = contentColor,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Text(
                        text = "A",
                        color = contentColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                }
            }
        }
        Slider(
            value = hue,
            onValueChange = {
                if ((it / HAPTIC_STEP).toInt() != (hue / HAPTIC_STEP).toInt()) HapticUtil.performSliderHaptic(view)
                isDragging = true
                hue = it
            },
            onValueChangeFinished = {
                isDragging = false
                onColorSelected(pastel(hue).toHex())
            },
            valueRange = 0f..MAX_HUE,
            modifier =
                Modifier
                    .weight(1f)
                    .semantics { contentDescription = sliderDescription },
            thumb = {
                Box(
                    modifier =
                        Modifier
                            .size(36.dp)
                            .graphicsLayer {
                                scaleX = thumbScale
                                scaleY = thumbScale
                                alpha = if (isActive) 1f else 0.5f
                            }.clip(CircleShape)
                            .background(pastel(hue))
                            .border(3.dp, Color.White, CircleShape),
                )
            },
            track = {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .graphicsLayer { alpha = if (isActive) 1f else 0.6f }
                            .clip(CircleShape)
                            .background(spectrum),
                )
            },
        )
    }
}
