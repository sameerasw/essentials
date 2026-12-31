package com.sameerasw.essentials.liveupdates

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import com.sameerasw.essentials.R
import com.sameerasw.essentials.utils.AppIconUtil

object LiveUpdatesNotifier {
    const val CHANNEL_ID = "live_updates"
    const val FEATURE_ID = "Live updates"
    private const val TAG = "LiveUpdatesNotifier"
    private const val NOTIFICATION_TAG = "live_updates"
    private const val NOTIFICATION_ID = 1
    const val MAX_CHIP_CHARS = 8

    @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.BAKLAVA)
    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA

    fun canPostPromoted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return false
        return context.getSystemService(NotificationManager::class.java)?.canPostPromotedNotifications() ?: false
    }

    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return false
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return manager.areNotificationsEnabled() && manager.canPostPromotedNotifications()
    }

    fun promotionSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun openPromotionSettings(context: Context) {
        val candidates = listOf(
            promotionSettingsIntent(context),
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        for (intent in candidates) {
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
    }

    fun activityIntent(context: Context, requestCode: Int, intent: Intent): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun post(context: Context, update: LiveUpdate): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA || !canPost(context)) return false
        ensureChannel(context)
        return try {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return false
            manager.notify(NOTIFICATION_TAG, NOTIFICATION_ID, build(context, update))
            true
        } catch (e: Exception) {
            Log.e(TAG, "post failed", e)
            false
        }
    }

    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_TAG, NOTIFICATION_ID)
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.island_live_updates_title),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_SECRET
        }
        manager.createNotificationChannel(channel)
    }

    @RequiresApi(Build.VERSION_CODES.BAKLAVA)
    private fun build(context: Context, update: LiveUpdate): Notification {
        val smallIcon = update.iconBitmap?.let { Icon.createWithBitmap(it) } ?: Icon.createWithResource(context, update.iconRes)
        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(smallIcon)
            .setContentTitle(update.title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setLocalOnly(true)
            .setCategory(Notification.CATEGORY_STATUS)
            .setVisibility(Notification.VISIBILITY_SECRET)
            .setRequestPromotedOngoing(true)
            .setContentIntent(update.contentIntent ?: defaultIntent(context))
        update.text?.let { builder.setContentText(it) }
        update.subText?.let { builder.setSubText(it) }
        update.chipText?.let(::chipSafe)?.let { builder.setShortCriticalText(it) }
        update.largeIcon?.let { builder.setLargeIcon(it) }
        update.color?.let { builder.setColor(it) }
        update.actions.forEach { action ->
            builder.addAction(
                Notification.Action.Builder(Icon.createWithResource(context, action.iconRes), action.title, action.intent).build(),
            )
        }
        update.progress?.let { progress ->
            val max = progress.max.coerceAtLeast(1)
            val segment = Notification.ProgressStyle.Segment(max).apply { progress.color?.let { setColor(it) } }
            builder.setStyle(
                Notification.ProgressStyle()
                    .setStyledByProgress(true)
                    .setProgressSegments(listOf(segment))
                    .setProgressIndeterminate(progress.indeterminate)
                    .setProgress(progress.value.coerceIn(0, max)),
            )
        }
        return builder.build()
    }

    // The status bar drops short critical text past roughly 7 characters, so longer text gets cut with an ellipsis
    fun chipSafe(text: String): String? {
        val trimmed = text.trim().replace(Regex("\\s+"), " ")
        if (trimmed.isEmpty()) return null
        if (trimmed.codePointCount(0, trimmed.length) <= MAX_CHIP_CHARS) return trimmed
        val end = trimmed.offsetByCodePoints(0, MAX_CHIP_CHARS)
        return trimmed.substring(0, end).trimEnd()
    }

    private fun defaultIntent(context: Context): PendingIntent =
        activityIntent(context, 0, AppIconUtil.mainIntent(context).putExtra("feature", FEATURE_ID))
}
