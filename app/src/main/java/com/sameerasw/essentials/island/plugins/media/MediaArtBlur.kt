package com.sameerasw.essentials.island.plugins.media

import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import com.sameerasw.essentials.island.ui.rememberPowerSaveMode

private val STROKE_BLUR = 28.dp
private val STROKE_PAD_X = 18.dp
private val STROKE_PAD_Y = 4.dp
private val STROKE_FEATHER = 14.dp
private const val MASK_SCALE = 0.125f

@Composable
internal fun Modifier.textStrokeBlur(lines: List<Rect>): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || rememberPowerSaveMode() || lines.isEmpty()) return this
    val density = LocalDensity.current
    val spec = remember(density, lines) { textStrokeSpec(lines) }
    return blur {
        edgeTreatment = BlurredEdgeTreatment.Rectangle
        radius = spec
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun textStrokeSpec(lines: List<Rect>): BlurRadiusSpec {
    var cached: Pair<Size, Shader>? = null
    return BlurRadiusSpec.shader(STROKE_BLUR) { size ->
        cached?.takeIf { it.first == size }?.second ?: textStrokeMask(size, lines).also { cached = size to it }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Density.textStrokeMask(size: Size, lines: List<Rect>): Shader {
    val bitmap = createBitmap(
        (size.width * MASK_SCALE).toInt().coerceAtLeast(1),
        (size.height * MASK_SCALE).toInt().coerceAtLeast(1),
    )
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        maskFilter = BlurMaskFilter(STROKE_FEATHER.toPx() * MASK_SCALE, BlurMaskFilter.Blur.NORMAL)
    }
    val canvas = Canvas(bitmap)
    val padX = STROKE_PAD_X.toPx()
    val padY = STROKE_PAD_Y.toPx()
    lines.forEach { line ->
        val radius = (line.height / 2f + padY) * MASK_SCALE
        canvas.drawRoundRect(
            (line.left - padX) * MASK_SCALE,
            (line.top - padY) * MASK_SCALE,
            (line.right + padX) * MASK_SCALE,
            (line.bottom + padY) * MASK_SCALE,
            radius,
            radius,
            paint,
        )
    }
    return BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        filterMode = BitmapShader.FILTER_MODE_LINEAR
        setLocalMatrix(Matrix().apply { setScale(1f / MASK_SCALE, 1f / MASK_SCALE) })
    }
}
