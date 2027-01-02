/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Core UI Pickers
 * File: ColorSpectrumPicker.kt
 * Description: Reusable hue and neutral slider with an optional auto button and a live preview bubble while dragging.
 */

package com.sameerasw.essentials.ui.core.pickers

import android.graphics.Matrix
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.toColorInt
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.toPath
import com.sameerasw.essentials.R
import com.sameerasw.essentials.utils.HapticUtil
import kotlin.math.abs
import kotlin.math.acos

private const val MAX_HUE = 359f
private const val NEUTRAL_SPAN = 40f
private const val NEUTRAL_BLEND = 8f
private const val NEUTRAL_SATURATION = 0.08f
private const val HAPTIC_STEP = 12f
private const val LIVE_INTERVAL_MS = 50L
private const val DETENT_RADIUS = 8f
private const val DETENT_GRIP = 0.4f

private val STANDARD_HUES = listOf(4f, 36f, 54f, 122f, 187f, 207f, 291f, 340f)

private const val WHITE = "#FFFFFF"

enum class SpectrumTone(
    val saturation: Float,
    val lightness: Float,
) {
    PASTEL(0.85f, 0.8f),
    VIVID(0.9f, 0.55f),
    ;

    fun colorAt(hue: Float): Color = Color.hsl(hue.coerceIn(0f, MAX_HUE), saturation, lightness)
}

private fun Color.toHex(): String = String.format("#%06X", 0xFFFFFF and toArgb())

private fun colorOf(colorHex: String): Color? = runCatching { Color(colorHex.toColorInt()) }.getOrNull()

private fun positionOf(
    color: Color,
    neutrals: List<Color>,
): Float {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color.toArgb(), hsl)
    val isNeutral = hsl[1] < NEUTRAL_SATURATION || hsl[2] > 0.98f
    if (!isNeutral || neutrals.isEmpty()) return hsl[0].coerceIn(0f, MAX_HUE)
    val nearest = neutrals.indices.minBy { abs(neutrals[it].luminance() - color.luminance()) }
    return MAX_HUE + NEUTRAL_SPAN * (nearest + 0.5f)
}

private fun withFriction(
    raw: Float,
    detents: List<Float>,
): Float {
    val detent = detents.minBy { abs(raw - it) }
    val offset = raw - detent
    if (abs(offset) >= DETENT_RADIUS) return raw
    return detent + offset * (DETENT_GRIP + (1f - DETENT_GRIP) * abs(offset) / DETENT_RADIUS)
}

private class MorphShape(
    private val morph: Morph,
    private val progress: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path = morph.toPath(progress)
        path.transform(Matrix().apply { setScale(size.width, size.height) })
        return Outline.Generic(path.asComposePath())
    }
}

private fun spectrumStops(
    tone: SpectrumTone,
    neutrals: List<Color>,
    isRtl: Boolean,
): Array<Pair<Float, Color>> {
    val total = MAX_HUE + NEUTRAL_SPAN * neutrals.size
    val hues = (0..12).map { it * MAX_HUE / 12f }.map { it / total to tone.colorAt(it) }
    val ends =
        neutrals.flatMapIndexed { index, color ->
            val start = MAX_HUE + NEUTRAL_SPAN * index
            listOf((start + NEUTRAL_BLEND) / total to color, (start + NEUTRAL_SPAN) / total to color)
        }
    val stops = hues + ends
    return (if (isRtl) stops.asReversed().map { 1f - it.first to it.second } else stops).toTypedArray()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorSpectrumPicker(
    selectedColorHex: String,
    onColorSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    allowAuto: Boolean = false,
    autoColor: Color? = null,
    tone: SpectrumTone = SpectrumTone.VIVID,
    neutrals: List<String> = listOf(WHITE),
    liveUpdates: Boolean = false,
) {
    val view = LocalView.current
    val isAuto = allowAuto && selectedColorHex.equals("auto", ignoreCase = true)
    val savedColor = remember(selectedColorHex) { colorOf(selectedColorHex) }
    val neutralColors = remember(neutrals) { neutrals.mapNotNull(::colorOf) }
    val maxPosition = MAX_HUE + NEUTRAL_SPAN * neutralColors.size
    var position by remember {
        mutableFloatStateOf(savedColor?.let { positionOf(it, neutralColors) } ?: 0f)
    }
    val lastLiveUpdate = remember { longArrayOf(0L) }
    fun colorAt(value: Float): Color =
        if (value <= MAX_HUE) {
            tone.colorAt(value)
        } else {
            neutralColors[((value - MAX_HUE) / NEUTRAL_SPAN).toInt().coerceAtMost(neutralColors.lastIndex)]
        }
    val pickedColor = colorAt(position)
    var isDragging by remember { mutableStateOf(false) }
    LaunchedEffect(selectedColorHex, neutralColors) {
        if (!isDragging && !colorAt(position).toHex().equals(selectedColorHex, ignoreCase = true)) {
            position = savedColor?.let { positionOf(it, neutralColors) } ?: 0f
        }
    }
    val isActive = isDragging || !isAuto
    val thumbColor = savedColor?.takeUnless { isDragging } ?: pickedColor
    var isPressed by remember { mutableStateOf(false) }
    val thumbScale by animateFloatAsState(
        if (isPressed || isDragging) 1.3f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "spectrumThumb",
    )
    val morph = remember { Morph(MaterialShapes.Square, MaterialShapes.Cookie4Sided) }
    val morphProgress by animateFloatAsState(
        if (isPressed || isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "spectrumMorph",
    )
    val thumbShape = MorphShape(morph, morphProgress)
    val detents =
        remember(neutralColors) {
            STANDARD_HUES + neutralColors.indices.map { MAX_HUE + NEUTRAL_SPAN * (it + 0.5f) }
        }

    val surface = MaterialTheme.colorScheme.surfaceBright
    val background by animateColorAsState(
        if (isDragging) pickedColor.copy(alpha = 0.35f).compositeOver(surface) else surface,
        label = "spectrumBackground",
    )
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val spectrum =
        remember(tone, neutralColors, isRtl) {
            Brush.horizontalGradient(*spectrumStops(tone, neutralColors, isRtl))
        }
    val autoBrush =
        Brush.linearGradient(
            autoColor?.let { listOf(it, it) } ?: listOf(Color(0xFF00E676), Color(0xFF00E5FF)),
        )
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
            val contentColor =
                when {
                    autoColor == null -> Color(0xFF003822)
                    autoColor.luminance() > 0.5f -> Color.Black
                    else -> Color.White
                }
            Box(
                modifier =
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(autoBrush)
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
            value = position,
            onValueChange = {
                val next = withFriction(it, detents)
                if (detents.any { detent -> (position < detent) != (next < detent) }) {
                    HapticUtil.performMediumHaptic(view)
                } else if ((next / HAPTIC_STEP).toInt() != (position / HAPTIC_STEP).toInt()) {
                    HapticUtil.performSliderHaptic(view)
                }
                isDragging = true
                position = next
                val now = SystemClock.uptimeMillis()
                if (liveUpdates && now - lastLiveUpdate[0] >= LIVE_INTERVAL_MS) {
                    lastLiveUpdate[0] = now
                    onColorSelected(colorAt(next).toHex())
                }
            },
            onValueChangeFinished = {
                if (isDragging) {
                    isDragging = false
                    onColorSelected(colorAt(position).toHex())
                }
            },
            valueRange = 0f..maxPosition,
            modifier =
                Modifier
                    .weight(1f)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                isPressed = event.changes.any { it.pressed }
                            }
                        }
                    }.semantics { contentDescription = sliderDescription },
            thumb = {
                Box(modifier = Modifier.size(36.dp)) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = thumbScale
                                    scaleY = thumbScale
                                    alpha = if (isActive) 1f else 0.5f
                                }.clip(thumbShape)
                                .background(thumbColor)
                                .border(3.dp, Color.White, thumbShape),
                    )
                    ColorBubble(visible = isDragging, color = pickedColor)
                }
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

private val TeardropShape =
    GenericShape { size, _ ->
        val radius = size.width / 2f
        val tipRadius = size.width / 8f
        val tipCenter = size.height - tipRadius
        val angle = Math.toDegrees(acos((radius - tipRadius) / (tipCenter - radius)).toDouble()).toFloat()
        arcTo(Rect(0f, 0f, size.width, size.width), 90f + angle, 360f - 2 * angle, true)
        arcTo(Rect(radius - tipRadius, size.height - 2 * tipRadius, radius + tipRadius, size.height), 90f - angle, 2 * angle, false)
        close()
    }

@Composable
private fun ColorBubble(
    visible: Boolean,
    color: Color,
) {
    val state = remember { MutableTransitionState(false) }
    state.targetState = visible
    if (!state.currentState && !state.targetState) return

    val position =
        remember {
            object : PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: IntRect,
                    windowSize: IntSize,
                    layoutDirection: LayoutDirection,
                    popupContentSize: IntSize,
                ): IntOffset {
                    return IntOffset(
                        anchorBounds.center.x - popupContentSize.width / 2,
                        anchorBounds.top - popupContentSize.height,
                    )
                }
            }
        }

    Popup(
        popupPositionProvider = position,
        properties = PopupProperties(clippingEnabled = false),
    ) {
        AnimatedVisibility(
            visibleState = state,
            enter = scaleIn(transformOrigin = TransformOrigin(0.5f, 1f)) + fadeIn(),
            exit = scaleOut(transformOrigin = TransformOrigin(0.5f, 1f)) + fadeOut(),
        ) {
            Surface(
                modifier = Modifier.padding(8.dp).size(width = 48.dp, height = 58.dp),
                shape = TeardropShape,
                color = color,
                contentColor = if (color.luminance() > 0.4f) Color.Black else Color.White,
                shadowElevation = 6.dp,
            ) {
                Box(
                    modifier = Modifier.padding(bottom = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Aa",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    )
                }
            }
        }
    }
}
