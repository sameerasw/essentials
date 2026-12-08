package com.sameerasw.essentials.utils

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Region
import com.sameerasw.essentials.services.LiveWallpaperClock
import kotlin.math.abs
import kotlin.math.roundToInt

object WallpaperClockPlacement {
    private const val REFERENCE_TEXT = "08:08"

    private const val MIN_COVERAGE = 0.04f
    private const val TARGET_COVERAGE = 0.16f
    private const val MAX_COVERAGE = 0.32f
    private const val MAX_DIGIT_COVERAGE = 0.5f
    private const val TOP_LIMIT = 0.07f
    private const val BOTTOM_LIMIT = 0.72f
    private const val MAX_WIDTH = 0.94f
    private const val Y_STEP = 0.015f
    private const val SAMPLE_COLUMNS = 12
    private const val SAMPLE_ROWS = 18
    private val SIZE_STEPS = floatArrayOf(1f, 1.1f, 0.9f, 1.2f, 0.8f, 1.3f, 1.4f, 0.7f)

    private class Candidate(
        val style: LiveWallpaperClock.Style,
        val coverage: Float,
        val drift: Float,
    )

    fun place(
        paint: Paint,
        subject: Bitmap,
        style: LiveWallpaperClock.Style,
        width: Int,
        height: Int,
        imageToScreen: Matrix,
    ): LiveWallpaperClock.Style? {
        val screenToImage = Matrix()
        if (width <= 0 || height <= 0 || !imageToScreen.invert(screenToImage)) return null
        val values = FloatArray(9).also { screenToImage.getValues(it) }
        val readable = mutableListOf<Candidate>()

        for (step in SIZE_STEPS) {
            val sized = style.copy(sizePx = style.sizePx * step, yFraction = 0.5f)
            val bounds = RectF()
            val digits = mutableListOf<FloatArray>()
            val path = Path()
            for (index in REFERENCE_TEXT.indices) {
                LiveWallpaperClock.buildCharPath(paint, REFERENCE_TEXT, index, sized, width, height, 0f, path)
                val glyph = RectF().also { path.computeBounds(it, true) }
                bounds.union(glyph)
                if (!REFERENCE_TEXT[index].isDigit()) continue
                val points = samplePoints(path, glyph)
                screenToImage.mapPoints(points)
                digits.add(points)
            }
            if (bounds.width() > width * MAX_WIDTH || bounds.left < 0f || bounds.right > width) continue

            var y = TOP_LIMIT
            while (y <= BOTTOM_LIMIT) {
                val offset = (y - 0.5f) * height
                if (bounds.top + offset >= height * TOP_LIMIT && bounds.bottom + offset <= height * BOTTOM_LIMIT) {
                    var covered = 0
                    var total = 0
                    var worst = 0f
                    for (points in digits) {
                        val hits = countCovered(subject, points, offset * values[Matrix.MSCALE_Y])
                        val count = points.size / 2
                        covered += hits
                        total += count
                        if (count > 0) worst = maxOf(worst, hits.toFloat() / count)
                    }
                    val coverage = if (total > 0) covered.toFloat() / total else 0f
                    if (coverage <= MAX_COVERAGE && worst <= MAX_DIGIT_COVERAGE) {
                        val drift = abs(step - 1f) * 0.5f + abs(y - style.yFraction)
                        readable.add(Candidate(sized.copy(yFraction = y), coverage, drift))
                    }
                }
                y += Y_STEP
            }
        }

        val layered = readable.filter { it.coverage >= MIN_COVERAGE }
        return if (layered.isNotEmpty()) {
            layered.minByOrNull { abs(it.coverage - TARGET_COVERAGE) * 2f + it.drift }?.style
        } else {
            readable.minByOrNull { it.drift }?.style
        }
    }

    private fun samplePoints(
        path: Path,
        bounds: RectF,
    ): FloatArray {
        val area = Rect().also { bounds.roundOut(it) }
        val region = Region().apply { setPath(path, Region(area)) }
        val points = ArrayList<Float>(SAMPLE_COLUMNS * SAMPLE_ROWS * 2)
        for (column in 0 until SAMPLE_COLUMNS) {
            for (row in 0 until SAMPLE_ROWS) {
                val x = bounds.left + bounds.width() * (column + 0.5f) / SAMPLE_COLUMNS
                val y = bounds.top + bounds.height() * (row + 0.5f) / SAMPLE_ROWS
                if (region.contains(x.roundToInt(), y.roundToInt())) {
                    points.add(x)
                    points.add(y)
                }
            }
        }
        return points.toFloatArray()
    }

    private fun countCovered(
        subject: Bitmap,
        points: FloatArray,
        offsetY: Float,
    ): Int {
        var covered = 0
        for (i in points.indices step 2) {
            val x = points[i].toInt()
            val y = (points[i + 1] + offsetY).toInt()
            if (x in 0 until subject.width && y in 0 until subject.height && Color.alpha(subject.getPixel(x, y)) > 127) covered++
        }
        return covered
    }
}
