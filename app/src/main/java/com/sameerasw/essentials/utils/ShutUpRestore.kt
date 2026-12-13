package com.sameerasw.essentials.utils

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.model.ShutUpAppConfig
import com.sameerasw.essentials.services.receivers.ShutUpRestoreReceiver
import com.sameerasw.essentials.utils.ShizukuUtils.toggleShizuku
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

object ShutUpRestore {
    const val ACTION_RESTORE_NOW = "com.sameerasw.essentials.ACTION_RESTORE_NOW"
    const val EXTRA_PACKAGE_NAME = "package_name"
    const val EXTRA_AUTO_ARCHIVE_PACKAGE = "auto_archive_package"

    private const val CHANNEL_ID = "shutup_restore_channel"
    private const val NOTIFICATION_ID = 9999

    suspend fun restore(
        context: Context,
        config: ShutUpAppConfig?,
    ) {
        val repository = SettingsRepository(context)
        val originalSettings = repository.getShutUpOriginalSettings()
        cancelNotification(context)
        if (originalSettings.isEmpty()) return

        val canWriteSecure = PermissionUtils.canWriteSecureSettings(context)
        val canWriteSystem = Settings.System.canWrite(context)
        val hiddenDebugging = repository.getBoolean(SettingsRepository.KEY_HIDDEN_DEBUGGING_SUPPORT, false)
        val hiddenDebuggingKeys = setOf("global:development_settings_enabled", "global:adb_enabled")

        originalSettings.forEach { (prefixedKey, value) ->
            try {
                if (hiddenDebugging && prefixedKey in hiddenDebuggingKeys) return@forEach
                val parts = prefixedKey.split(":", limit = 2)
                if (parts.size < 2) return@forEach

                val (table, key) = parts
                when (table) {
                    "global" -> if (canWriteSecure) ShellUtils.putGlobalSetting(context, key, value)
                    "secure" -> if (canWriteSecure) Settings.Secure.putString(context.contentResolver, key, value)
                    "system" -> if (canWriteSystem) Settings.System.putString(context.contentResolver, key, value)
                }
            } catch (e: Exception) {
                Log.e("ShutUpRestore", "Failed to restore setting $prefixedKey", e)
            }
        }

        repository.saveShutUpOriginalSettings(emptyMap())

        // Restart Shizuku as ADB might have been toggled back on
        if (config != null && config.disableWirelessDebugging && repository.isShutUpAttemptShizukuRestartEnabled()) {
            delay(1000.milliseconds)
            toggleShizuku(context, true)
        }

        Toast
            .makeText(context, context.getString(R.string.shut_up_toast_restored), Toast.LENGTH_SHORT)
            .show()
    }

    fun showNotification(
        context: Context,
        packageName: String?,
        autoArchivePackage: String?,
    ) {
        createChannel(context)
        val restoreIntent =
            Intent(context, ShutUpRestoreReceiver::class.java).apply {
                action = ACTION_RESTORE_NOW
                if (packageName != null) putExtra(EXTRA_PACKAGE_NAME, packageName)
                if (autoArchivePackage != null) putExtra(EXTRA_AUTO_ARCHIVE_PACKAGE, autoArchivePackage)
            }
        val restorePendingIntent =
            PendingIntent.getBroadcast(
                context,
                12345,
                restoreIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val title = context.getString(R.string.shut_up_active_title)
        val text = context.getString(R.string.shut_up_restore_prompt)
        val criticalText = context.getString(R.string.shut_up_restore_now)

        val notification =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val builder =
                    Notification
                        .Builder(context, CHANNEL_ID)
                        .setSmallIcon(R.drawable.rounded_code_24)
                        .setContentTitle(title)
                        .setContentText(text)
                        .setCategory(Notification.CATEGORY_SERVICE)
                        .setVisibility(Notification.VISIBILITY_PUBLIC)
                        .setOnlyAlertOnce(true)
                        .setOngoing(true)
                        .addAction(
                            Notification.Action
                                .Builder(
                                    Icon.createWithResource(context, R.drawable.rounded_code_24),
                                    criticalText,
                                    restorePendingIntent,
                                ).build(),
                        )

                try {
                    val setShortCriticalText =
                        builder.javaClass.getMethod("setShortCriticalText", CharSequence::class.java)
                    setShortCriticalText.invoke(builder, criticalText)
                } catch (_: Throwable) {
                }

                builder.addExtras(promotedExtras(criticalText))
                builder.build()
            } else {
                NotificationCompat
                    .Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.rounded_code_24)
                    .setContentTitle(title)
                    .setContentText(text)
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setCategory(NotificationCompat.CATEGORY_SERVICE)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setOnlyAlertOnce(true)
                    .setOngoing(true)
                    .addAction(R.drawable.rounded_code_24, criticalText, restorePendingIntent)
                    .addExtras(promotedExtras(criticalText))
                    .build()
            }

        notificationManager(context).notify(NOTIFICATION_ID, notification)
    }

    fun cancelNotification(context: Context) = notificationManager(context).cancel(NOTIFICATION_ID)

    private fun promotedExtras(criticalText: String) =
        Bundle().apply {
            putBoolean("android.requestPromotedOngoing", true)
            putString("android.shortCriticalText", criticalText)
        }

    private fun notificationManager(context: Context) = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.shut_up_restore_channel_name),
                NotificationManager.IMPORTANCE_MAX,
            ).apply {
                description = context.getString(R.string.shut_up_restore_channel_desc)
                enableVibration(false)
                setSound(null, null)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        notificationManager(context).createNotificationChannel(channel)
    }
}
