package com.sameerasw.essentials.utils

import android.content.Context

object FaceUnlockPillPosition {
    const val DEFAULT = -1
    private const val DEFAULT_BOTTOM_DP = 24f
    private const val MIN_BOTTOM_DP = -48f
    private const val PILL_WINDOW_DP = 104f

    private fun maxBottomPx(context: Context): Float {
        val metrics = context.resources.displayMetrics
        return metrics.heightPixels - PILL_WINDOW_DP * metrics.density
    }

    private fun minBottomPx(context: Context): Float = MIN_BOTTOM_DP * context.resources.displayMetrics.density

    fun bottomPx(context: Context, stored: Int): Int {
        if (stored == DEFAULT) return (DEFAULT_BOTTOM_DP * context.resources.displayMetrics.density).toInt()
        val min = minBottomPx(context)
        return (min + (maxBottomPx(context) - min) * stored.coerceIn(0, 100) / 100f).toInt()
    }

    fun toPercent(context: Context, stored: Int): Float {
        if (stored != DEFAULT) return stored.coerceIn(0, 100).toFloat()
        val min = minBottomPx(context)
        val default = DEFAULT_BOTTOM_DP * context.resources.displayMetrics.density
        return ((default - min) / (maxBottomPx(context) - min) * 100f).coerceIn(0f, 100f)
    }
}
