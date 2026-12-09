package com.sameerasw.essentials.liveupdates

import android.app.PendingIntent
import android.graphics.Bitmap
import androidx.annotation.DrawableRes

data class LiveUpdateAction(
    @DrawableRes val iconRes: Int,
    val title: String,
    val intent: PendingIntent,
)

data class LiveUpdateProgress(
    val value: Int,
    val max: Int,
    val color: Int? = null,
    val indeterminate: Boolean = false,
)

data class LiveUpdate(
    val sourceId: String,
    @DrawableRes val iconRes: Int,
    val title: String,
    val chipText: String? = null,
    val text: String? = null,
    val subText: String? = null,
    val iconBitmap: Bitmap? = null,
    val largeIcon: Bitmap? = null,
    val progress: LiveUpdateProgress? = null,
    val actions: List<LiveUpdateAction> = emptyList(),
    val contentIntent: PendingIntent? = null,
    val color: Int? = null,
)
