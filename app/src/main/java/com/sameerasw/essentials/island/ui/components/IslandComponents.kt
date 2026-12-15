package com.sameerasw.essentials.island.ui.components

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Typeface
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.sameerasw.essentials.island.state.IslandStillness
import com.sameerasw.essentials.island.ui.IslandFontFamily
import com.sameerasw.essentials.island.ui.IslandMotion
import com.sameerasw.essentials.island.ui.IslandTextStyles
import com.sameerasw.essentials.island.ui.motionTween
import com.sameerasw.essentials.island.ui.squareFit
import com.sameerasw.essentials.utils.AppIconUtil
import kotlinx.coroutines.delay
import kotlin.random.Random
import androidx.compose.runtime.State
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PathMeasure

@Composable
fun NotificationGlyph(
    themedIcon: Bitmap?,
    smallIcon: Bitmap?,
    color: Color?,
    size: Dp,
    modifier: Modifier = Modifier,
    fallbackRes: Int,
) {
    val background = color ?: MaterialTheme.colorScheme.primary
    val glyph = lerp(background, if (background.luminance() > 0.179f) Color.Black else Color.White, 0.8f)
    Box(
        modifier
            .sizeIn(maxWidth = size, maxHeight = size)
            .aspectRatio(1f, matchHeightConstraintsFirst = true)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        val icon = themedIcon ?: smallIcon
        if (icon != null) {
            Image(
                bitmap = remember(icon) { icon.asImageBitmap() },
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(glyph),
                modifier = Modifier.fillMaxSize(if (themedIcon != null) 1f else 0.6f),
            )
        } else {
            Icon(painterResource(fallbackRes), null, tint = glyph, modifier = Modifier.fillMaxSize(0.6f))
        }
    }
}

@Composable
fun IslandBitmap(
    bitmap: Bitmap?,
    size: Dp,
    modifier: Modifier = Modifier,
    circle: Boolean = false,
    fallbackRes: Int? = null,
    tint: Color? = null,
) {
    val shape = when {
        LocalIslandBitmapFlat.current -> RectangleShape
        circle -> CircleShape
        else -> RoundedCornerShape(percent = 28)
    }
    AnimatedContent(
        targetState = bitmap,
        transitionSpec = { fadeIn(IslandMotion.contentIn()) togetherWith fadeOut(IslandMotion.contentOut()) },
        label = "islandBitmap",
        modifier = modifier
            .sizeIn(maxWidth = size, maxHeight = size)
            .aspectRatio(1f, matchHeightConstraintsFirst = true)
            .clip(shape),
    ) { bmp ->
        when {
            bmp != null -> {
                val iconColor = LocalIslandIconColor.current ?: MaterialTheme.colorScheme.primary
                val themedMode = remember(bmp) { AppIconUtil.themedMode(bmp) }
                Image(
                    bitmap = remember(bmp) { bmp.asImageBitmap() },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = if (tint != null) ColorFilter.tint(tint, BlendMode.SrcIn) else when (themedMode) {
                        AppIconUtil.ThemedMode.MONO -> ColorFilter.tint(iconColor, BlendMode.SrcIn)
                        AppIconUtil.ThemedMode.DUO -> duotoneFilter(iconColor)
                        null -> null
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            fallbackRes != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(painterResource(fallbackRes), null, tint = LocalIslandChipInk.current ?: Color.White, modifier = Modifier.fillMaxSize(0.8f))
            }
            else -> Box(Modifier.fillMaxSize())
        }
    }
}

private fun duotoneFilter(accent: Color): ColorFilter {
    val dark = lerp(accent, Color.Black, 0.6f)
    val light = lerp(accent, Color.White, 0.45f)
    fun row(low: Float, high: Float) = floatArrayOf((high - low), (high - low), (high - low), 0f, low * 255f)
    return ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                *row(dark.red, light.red).also { it[1] = 0f; it[2] = 0f },
                *row(dark.green, light.green).also { it[0] = 0f; it[2] = 0f },
                *row(dark.blue, light.blue).also { it[0] = 0f; it[1] = 0f },
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
}

val LocalIslandBitmapFlat = compositionLocalOf { false }

val LocalIslandChipInk = compositionLocalOf<Color?> { null }

val LocalIslandIconColor = compositionLocalOf<Color?> { null }

@Composable
fun islandAccent(): Color = LocalIslandIconColor.current ?: MaterialTheme.colorScheme.primary

fun islandSectionBackground(accent: Color): Color = accent.copy(alpha = 0.14f).compositeOver(Color.Black)

@Composable
fun resolveIconTint(tint: Color): Color {
    val override = LocalIslandIconColor.current ?: return tint
    if (tint.red == 0f && tint.green == 0f && tint.blue == 0f) return tint
    return override.copy(alpha = override.alpha * tint.alpha)
}

@Composable
fun IslandIcon(res: Int, tint: Color = Color.White, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    Icon(painterResource(res), contentDescription = null, tint = resolveIconTint(tint), modifier = modifier.squareFit(size))
}

@Composable
fun islandStill(): Boolean = IslandStillness.still.collectAsState().value

@Composable
fun rememberLoopValue(active: Boolean, target: Float, durationMs: Int): State<Float> {
    val value = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (true) {
            value.animateTo(target, motionTween(((1f - value.value / target) * durationMs).toInt().coerceAtLeast(1), easing = LinearEasing))
            value.snapTo(0f)
        }
    }
    return value.asState()
}

@Composable
fun EqualizerBars(
    playing: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    outline: Color? = null,
) {
    val barColor = if (LocalIslandChipInk.current != null) Color.Black else color
    val levels = remember { mutableStateListOf(0.16f, 0.16f, 0.16f) }
    val still = islandStill()
    LaunchedEffect(playing, still) {
        if (!playing) {
            for (i in levels.indices) levels[i] = 0.16f
            return@LaunchedEffect
        }
        if (still) {
            levels[0] = 0.5f
            levels[1] = 0.85f
            levels[2] = 0.65f
            return@LaunchedEffect
        }
        val random = Random(System.nanoTime())
        while (true) {
            for (i in levels.indices) levels[i] = 0.15f + random.nextFloat() * 0.85f
            delay(180L + random.nextLong(160L))
        }
    }
    val animated = levels.mapIndexed { i, level ->
        animateFloatAsState(level, IslandMotion.float(), label = "eq$i")
    }
    Canvas(modifier.squareFit(size)) {
        val barWidth = this.size.width / 5f
        animated.forEachIndexed { i, level ->
            val h = this.size.height * level.value
            if (outline != null) {
                val pad = barWidth * 0.3f
                drawRoundRect(
                    color = outline,
                    topLeft = Offset(barWidth * (i * 2f) - pad, (this.size.height - h) / 2f - pad),
                    size = Size(barWidth + pad * 2f, h + pad * 2f),
                    cornerRadius = CornerRadius(barWidth / 2f + pad),
                )
            }
            drawRoundRect(
                color = barColor,
                topLeft = Offset(barWidth * (i * 2f), (this.size.height - h) / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

@Composable
fun BatteryRing(
    level: Int,
    color: Color,
    modifier: Modifier = Modifier,
    showLevel: Boolean = false,
    size: Dp = if (showLevel) 24.dp else 18.dp,
    charging: Boolean = false,
    powerSave: Boolean = false,
    limited: Boolean = false,
) {
    val symbol = when {
        limited -> 3
        charging -> 1
        powerSave -> 2
        else -> 0
    }
    val sweep by animateFloatAsState(360f * level.coerceIn(0, 100) / 100f, IslandMotion.float(), label = "batterySweep")
    val ringColor by animateColorAsState(color, label = "batteryColor")
    val ringTrack = LocalIslandChipInk.current?.copy(alpha = 0.2f) ?: Color.White.copy(alpha = 0.25f)
    var ringPx by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    Box(modifier.squareFit(size).onSizeChanged { ringPx = minOf(it.width, it.height) }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val diameter = this.size.minDimension
            val stroke = diameter * (if (showLevel) 0.12f else 0.16f)
            val topLeft = Offset((this.size.width - diameter + stroke) / 2f, (this.size.height - diameter + stroke) / 2f)
            val arcSize = Size(diameter - stroke, diameter - stroke)
            drawArc(ringTrack, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke * 0.5f))
            if (sweep > 0.5f) {
                drawArc(ringColor, -90f, sweep, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        if (symbol != 0) {
            Canvas(Modifier.fillMaxSize(0.46f)) {
                when (symbol) {
                    1 -> drawPath(batteryBoltPath(this.size.width, this.size.height), ringColor)
                    3 -> drawPath(batteryShieldPath(this.size.width, this.size.height), ringColor)
                    else -> {
                        val arm = this.size.width * 0.42f
                        val c = center
                        val w = this.size.width * 0.2f
                        drawLine(ringColor, Offset(c.x - arm, c.y), Offset(c.x + arm, c.y), w, StrokeCap.Round)
                        drawLine(ringColor, Offset(c.x, c.y - arm), Offset(c.x, c.y + arm), w, StrokeCap.Round)
                    }
                }
            }
        } else if (showLevel && ringPx > 0) {
            val label = level.coerceIn(0, 100).toString()
            val innerPx = ringPx * (1f - 2f * 0.12f) * 0.8f
            val fontPx = minOf(innerPx / (label.length * 0.62f), innerPx * 0.75f)
            val fontSp = with(density) { fontPx.toSp() }
            Text(
                text = label,
                style = IslandTextStyles.compact.copy(fontSize = fontSp, lineHeight = fontSp, fontWeight = FontWeight.Bold),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}


@Composable
fun BatteryGlyph(
    level: Int,
    color: Color,
    modifier: Modifier = Modifier,
    showLevel: Boolean = true,
    charging: Boolean = false,
    powerSave: Boolean = false,
    limited: Boolean = false,
) {
    val fraction by animateFloatAsState(level.coerceIn(0, 100) / 100f, IslandMotion.float(), label = "batteryFill")
    val fillColor by animateColorAsState(color, label = "batteryGlyphColor")
    val chipInk = LocalIslandChipInk.current
    val contrast = chipInk ?: Color.White
    val trackColor = chipInk?.copy(alpha = 0.4f) ?: Color.White.copy(alpha = 0.45f)
    val label = level.coerceIn(0, 100).toString()
    val fontResolver = LocalFontFamilyResolver.current
    val typeface = remember(fontResolver) {
        fontResolver.resolve(IslandFontFamily, FontWeight.Bold).value as? Typeface
    }
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = android.graphics.PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
    }
    val fillLabelPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val bounds = remember { android.graphics.Rect() }
    val symbol = when {
        limited -> 3
        charging -> 1
        powerSave -> 2
        else -> 0
    }
    Row(
        modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .sizeIn(maxWidth = 28.dp, maxHeight = 15.dp)
                .aspectRatio(28f / 15f, matchHeightConstraintsFirst = true)
                .clip(RoundedCornerShape(32))
                .drawBehind {
                    drawRect(trackColor)
                    val fillEdge = size.width * fraction
                    drawRect(fillColor, size = Size(fillEdge, size.height))
                    if (!showLevel) return@drawBehind
                    paint.typeface = typeface
                    paint.textSize = size.height * (if (label.length > 2) 0.74f else 0.84f)
                    paint.letterSpacing = -0.04f
                    paint.getTextBounds(label, 0, label.length, bounds)
                    val textX = size.width / 2f - paint.measureText(label) / 2f
                    val textY = size.height / 2f - bounds.exactCenterY()
                    val canvas = drawContext.canvas.nativeCanvas
                    canvas.drawText(label, textX, textY, paint)
                    if (chipInk != null && fillColor != chipInk) {
                        fillLabelPaint.set(paint)
                        fillLabelPaint.xfermode = null
                        fillLabelPaint.color = chipInk.toArgb()
                        canvas.drawText(label, textX, textY, fillLabelPaint)
                    }
                },
        )
        Canvas(Modifier.size(width = 2.5.dp, height = 6.dp)) {
            drawRoundRect(
                color = if (fraction >= 0.99f) fillColor else trackColor,
                topLeft = Offset(size.width * 0.2f, 0f),
                size = Size(size.width * 0.8f, size.height),
                cornerRadius = CornerRadius(size.width, size.width),
            )
        }
        if (symbol != 0) {
            Canvas(
                Modifier
                    .layout { measurable, constraints ->
                        val overlap = 7.dp.roundToPx()
                        val placeable = measurable.measure(constraints.offset(horizontal = overlap))
                        layout((placeable.width - overlap).coerceAtLeast(0), placeable.height) { placeable.place(-overlap, 0) }
                    }
                    .then(if (symbol == 2) Modifier.size(11.dp, 13.dp) else Modifier.size(9.dp, 11.dp)),
            ) {
                val stroke = 1.8.dp.toPx()
                val gap = 0.8.dp.toPx()
                val outline = stroke * 0.7f
                val cutout = { path: Path ->
                    drawPath(path, Color.Black, style = Stroke(gap * 3 + outline, join = StrokeJoin.Round), blendMode = BlendMode.Clear)
                    drawPath(path, Color.Black, blendMode = BlendMode.Clear)
                    drawPath(path, contrast, style = Stroke(outline, join = StrokeJoin.Round))
                }
                if (symbol == 2) {
                    val arm = size.width * 0.42f
                    val c = center
                    for ((width, paintColor, mode) in listOf(
                        Triple(stroke + gap * 3, Color.Black, BlendMode.Clear),
                        Triple(stroke, contrast, BlendMode.SrcOver),
                    )) {
                        drawLine(paintColor, Offset(c.x - arm, c.y), Offset(c.x + arm, c.y), width, StrokeCap.Round, blendMode = mode)
                        drawLine(paintColor, Offset(c.x, c.y - arm), Offset(c.x, c.y + arm), width, StrokeCap.Round, blendMode = mode)
                    }
                } else if (symbol == 3) {
                    val w = size.width
                    val h = size.height
                    val shield = batteryShieldPath(w, h)
                    cutout(shield)
                    clipRect(right = w * 0.5f) { drawPath(shield, contrast) }
                } else {
                    val w = size.width
                    val h = size.height
                    val bolt = batteryBoltPath(w, h)
                    cutout(bolt)
                    drawPath(bolt, contrast)
                }
            }
        }
    }
}

private fun batteryShieldPath(w: Float, h: Float) = Path().apply {
    moveTo(w * 0.5f, h * 0.04f)
    lineTo(w * 0.94f, h * 0.2f)
    lineTo(w * 0.94f, h * 0.5f)
    cubicTo(w * 0.94f, h * 0.76f, w * 0.74f, h * 0.92f, w * 0.5f, h * 0.98f)
    cubicTo(w * 0.26f, h * 0.92f, w * 0.06f, h * 0.76f, w * 0.06f, h * 0.5f)
    lineTo(w * 0.06f, h * 0.2f)
    close()
}

private fun batteryBoltPath(w: Float, h: Float) = Path().apply {
    moveTo(w * 0.62f, 0f)
    lineTo(w * 0.08f, h * 0.58f)
    lineTo(w * 0.46f, h * 0.58f)
    lineTo(w * 0.36f, h)
    lineTo(w * 0.92f, h * 0.40f)
    lineTo(w * 0.54f, h * 0.40f)
    close()
}

@Preview(backgroundColor = 0xFF000000, showBackground = true)
@Composable
private fun BatteryGlyphPreview() {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BatteryGlyph(87, Color(0xFF3DDC84))
        BatteryGlyph(87, Color(0xFF3DDC84), charging = true)
        BatteryGlyph(45, Color(0xFFFFC107), powerSave = true)
        BatteryGlyph(80, Color(0xFF3DDC84), limited = true)
        BatteryGlyph(100, Color(0xFF3DDC84), charging = true)
        BatteryGlyph(15, Color(0xFFFF5252), showLevel = false, charging = true)
    }
}

fun Modifier.pillProgressOutline(color: Color, drawSegments: (PathMeasure, Path) -> Unit): Modifier = drawWithCache {
    val width = size.height * 0.1f
    val inset = width / 2f
    val w = size.width - width
    val h = size.height - width
    val r = h / 2f
    val path = Path().apply {
        moveTo(inset + w / 2f, inset)
        lineTo(inset + w - r, inset)
        arcTo(Rect(inset + w - 2 * r, inset, inset + w, inset + h), -90f, 180f, false)
        lineTo(inset + r, inset + h)
        arcTo(Rect(inset, inset, inset + 2 * r, inset + h), 90f, 180f, false)
        close()
    }
    val measure = PathMeasure().apply { setPath(path, false) }
    val segment = Path()
    val track = Stroke(width)
    val stroke = Stroke(width, cap = StrokeCap.Round)
    onDrawBehind {
        drawPath(path, color.copy(alpha = 0.25f), style = track)
        segment.reset()
        drawSegments(measure, segment)
        drawPath(segment, color, style = stroke)
    }
}
