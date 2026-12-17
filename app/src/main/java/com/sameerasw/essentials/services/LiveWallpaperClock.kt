package com.sameerasw.essentials.services

import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import com.sameerasw.essentials.data.repository.SettingsRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LiveWallpaperClock {
    data class Style(
        val sizePx: Float,
        val weight: Float,
        val width: Float,
        val round: Float,
        val grade: Float,
        val slant: Float,
        val stretch: Float,
        val letterSpacing: Float,
        val xFraction: Float,
        val yFraction: Float,
    ) {
        val variation: String
            get() = "'wght' ${weight.toInt()}, 'wdth' $width, 'ROND' $round, 'GRAD' $grade, 'slnt' $slant"
    }

    fun format(
        is24h: Boolean,
        time: Date = Date(),
    ): String = SimpleDateFormat(if (is24h) "HH:mm" else "hh:mm", Locale.getDefault()).format(time)

    fun style(
        repository: SettingsRepository,
        density: Float,
    ): Style =
        Style(
            sizePx = repository.getLiveWallpaperClockSize() * density,
            weight = repository.getLiveWallpaperClockWeight(),
            width = repository.getLiveWallpaperClockWidth(),
            round = repository.getLiveWallpaperClockRound(),
            grade = repository.getLiveWallpaperClockGrade(),
            slant = repository.getLiveWallpaperClockSlant(),
            stretch = repository.getLiveWallpaperClockStretch(),
            letterSpacing = repository.getLiveWallpaperClockLetterSpacing(),
            xFraction = repository.getLiveWallpaperClockHorizontalPosition(),
            yFraction = repository.getLiveWallpaperClockPosition(),
        )

    fun buildPath(
        paint: Paint,
        text: String,
        style: Style,
        width: Int,
        height: Int,
        out: Path,
    ) {
        val origin = origin(paint, text, style, width, height)
        out.reset()
        paint.getTextPath(text, 0, text.length, origin.x, origin.y, out)
    }

    fun buildCharPath(
        paint: Paint,
        text: String,
        index: Int,
        style: Style,
        width: Int,
        height: Int,
        offsetY: Float,
        out: Path,
    ) {
        val origin = origin(paint, text, style, width, height)
        val x = origin.x + paint.measureText(text, 0, index)
        out.reset()
        paint.getTextPath(text, index, index + 1, x, origin.y + offsetY, out)
    }

    private fun origin(
        paint: Paint,
        text: String,
        style: Style,
        width: Int,
        height: Int,
    ): PointF {
        paint.textSize = style.sizePx
        paint.fontVariationSettings = style.variation
        paint.fontFeatureSettings = "'tnum'"
        paint.textScaleX = style.stretch
        paint.letterSpacing = style.letterSpacing
        // centre on a digit-independent reference so the layout doesn't shift when digits change
        val reference = text.map { if (it.isDigit()) '0' else it }.joinToString("")
        val bounds = Rect()
        paint.getTextBounds(reference, 0, reference.length, bounds)
        return PointF(width * style.xFraction - bounds.exactCenterX(), height * style.yFraction - bounds.exactCenterY())
    }
}
