/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Utilities - General
 * File: UpdateNotificationHelper.kt
 * Description: Utility helper for UpdateNotificationHelper.kt.
 */

package com.sameerasw.essentials.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.sameerasw.essentials.FeatureSettingsActivity
import com.sameerasw.essentials.MainActivity
import com.sameerasw.essentials.R
import com.sameerasw.essentials.services.receivers.DownloadUpdateReceiver

object UpdateNotificationHelper {
    private const val CHANNEL_ID = "app_updates"
    private const val NOTIFICATION_ID = 1001
    private const val WEAR_NOTIFICATION_ID = 1002

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = context.getString(R.string.update_channel_name)
            val descriptionText = context.getString(R.string.update_channel_desc)
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel =
                NotificationChannel(CHANNEL_ID, name, importance).apply {
                    description = descriptionText
                }
            val notificationManager: NotificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun showUpdateNotification(
        context: Context,
        version: String,
        downloadUrl: String,
    ) {
        createNotificationChannel(context)

        val mainIntent =
            com.sameerasw.essentials.utils.AppIconUtil.mainIntent(context).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("show_update_sheet", true)
            }
        val contentPendingIntent =
            PendingIntent.getActivity(
                context,
                0,
                mainIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val downloadIntent =
            Intent(context, DownloadUpdateReceiver::class.java).apply {
                action = "com.sameerasw.essentials.ACTION_DOWNLOAD_UPDATE"
                putExtra("download_url", downloadUrl)
                putExtra("version", version)
            }
        val downloadPendingIntent =
            PendingIntent.getBroadcast(
                context,
                1,
                downloadIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val builder =
            NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_name)
                .setContentTitle(context.getString(R.string.notification_update_available))
                .setContentText(context.getString(R.string.notification_update_subtext, version))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setContentIntent(contentPendingIntent)
                .setAutoCancel(true)
                .addAction(
                    R.drawable.rounded_mobile_arrow_down_24,
                    context.getString(R.string.action_download),
                    downloadPendingIntent,
                )

        val notificationManager: NotificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, builder.build())
    }

    fun showWearUpdateNotification(
        context: Context,
        version: String,
    ) {
        createNotificationChannel(context)

        val contentPendingIntent =
            PendingIntent.getActivity(
                context,
                2,
                Intent(context, FeatureSettingsActivity::class.java).apply {
                    putExtra("feature", "Watch")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val notification =
            NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_name)
                .setContentTitle(context.getString(R.string.wear_update_title))
                .setContentText(context.getString(R.string.notification_update_subtext, version))
                .setContentIntent(contentPendingIntent)
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .build()

        context
            .getSystemService(NotificationManager::class.java)
            .notify(WEAR_NOTIFICATION_ID, notification)
    }

    fun cancelWearUpdateNotification(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(WEAR_NOTIFICATION_ID)
    }

    fun showDownloadProgressNotification(
        context: Context,
        version: String,
        progress: Int,
    ) {
        if (progress >= 100) {
            cancelNotification(context)
            return
        }
        createNotificationChannel(context)

        val mainIntent =
            com.sameerasw.essentials.utils.AppIconUtil.mainIntent(context).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        val contentPendingIntent =
            PendingIntent.getActivity(
                context,
                0,
                mainIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val builder =
            NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_name)
                .setContentTitle(context.getString(R.string.notification_update_available))
                .setContentText(context.getString(R.string.downloading_update_progress, progress))
                .setProgress(100, progress, false)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(contentPendingIntent)

        val notificationManager: NotificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, builder.build())
    }

    fun cancelNotification(context: Context) {
        val notificationManager: NotificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(NOTIFICATION_ID)
    }
}
