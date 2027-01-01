/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Core Utilities
 * File: ShellUtils.kt
 * Description: Executes shell commands with root or Shizuku fallback.
 */

package com.sameerasw.essentials.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository

object ShellUtils {
    private var lastAlertTime = 0L
    private const val ALERT_COOLDOWN = 180000L // 3 minutes

    fun getSelectedMode(context: Context): PrivilegedMode {
        val prefs =
            context.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getString(SettingsRepository.KEY_PRIVILEGED_MODE, null)
        if (stored != null) return PrivilegedMode.fromKey(stored)
        return if (prefs.getBoolean(SettingsRepository.KEY_USE_ROOT, false)) {
            PrivilegedMode.ROOT
        } else {
            PrivilegedMode.AUTO
        }
    }

    fun resolveMode(context: Context): PrivilegedMode {
        val selected = getSelectedMode(context)
        if (selected != PrivilegedMode.AUTO) return selected
        return when {
            ShizukuUtils.isShizukuInstalled(context) -> PrivilegedMode.SHIZUKU
            ShizukuUtils.isPorterInstalled(context) -> PrivilegedMode.PORTER
            ShizukuUtils.isDhizukuInstalled(context) -> PrivilegedMode.DHIZUKU
            else -> PrivilegedMode.SHIZUKU
        }
    }

    fun isRootEnabled(context: Context): Boolean = resolveMode(context) == PrivilegedMode.ROOT

    fun usesShizukuBinder(context: Context): Boolean =
        resolveMode(context).let { it == PrivilegedMode.SHIZUKU || it == PrivilegedMode.PORTER }

    fun usesAuthToken(context: Context): Boolean =
        when (resolveMode(context)) {
            PrivilegedMode.SHIZUKU -> !ShizukuUtils.isSheveryFork(context)
            PrivilegedMode.PORTER -> true
            else -> false
        }

    fun isAvailable(context: Context): Boolean =
        if (isRootEnabled(context)) {
            RootUtils.isRootAvailable()
        } else {
            ShizukuUtils.isShizukuAvailable()
        }

    fun hasPermission(context: Context): Boolean =
        if (isRootEnabled(context)) {
            RootUtils.isRootPermissionGranted()
        } else {
            ShizukuUtils.hasPermission()
        }

    private val commandExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "shell-commands") }

    fun runCommand(
        context: Context,
        command: String,
        featureName: String? = null,
        notifyOnError: Boolean = true,
    ): Boolean {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            commandExecutor.execute { runCommandBlocking(context, command, featureName, notifyOnError) }
            return true
        }
        return runCommandBlocking(context, command, featureName, notifyOnError)
    }

    private fun runCommandBlocking(
        context: Context,
        command: String,
        featureName: String?,
        notifyOnError: Boolean,
    ): Boolean {
        if (isRootEnabled(context)) {
            return RootUtils.runCommand(command)
        } else {
            if (!ShizukuUtils.isShizukuAvailable()) {
                if (notifyOnError) {
                    val message = if (!featureName.isNullOrBlank()) {
                        context.getString(R.string.shizuku_not_running_feature_desc, featureName)
                    } else {
                        context.getString(R.string.shizuku_not_running_desc)
                    }
                    notifyShizukuError(
                        context,
                        context.getString(R.string.shizuku_not_running_title),
                        message,
                    )
                }
                return false
            }
            if (!ShizukuUtils.hasPermission()) {
                if (notifyOnError) {
                    val message = if (!featureName.isNullOrBlank()) {
                        context.getString(R.string.shizuku_permission_missing_feature_desc, featureName)
                    } else {
                        context.getString(R.string.shizuku_permission_missing_desc)
                    }
                    notifyShizukuError(
                        context,
                        context.getString(R.string.shizuku_permission_missing_title),
                        message,
                    )
                }
                return false
            }
            return ShizukuUtils.runCommand(command)
        }
    }

    private const val MAX_OUTPUT_CHARS = 2_000_000
    private const val OUTPUT_TIMEOUT_MS = 10_000L

    private val watchdog =
        java.util.concurrent.Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "shell-watchdog").apply { isDaemon = true }
        }

    private fun java.io.Reader.readCapped(limit: Int): String {
        val sb = StringBuilder()
        val buf = CharArray(8192)
        while (sb.length < limit) {
            val n = read(buf, 0, minOf(buf.size, limit - sb.length))
            if (n < 0) break
            sb.append(buf, 0, n)
        }
        return sb.toString()
    }

    fun putGlobalSetting(
        context: Context,
        key: String,
        value: String,
    ): Boolean {
        try {
            android.provider.Settings.Global.putString(context.contentResolver, key, value)
            return true
        } catch (e: SecurityException) {
            if (!hasPermission(context)) return false
        }
        return runCommandWithOutput(context, "settings put global $key ${quoteArg(value)}", notifyOnError = false) != null
    }

    fun quoteArg(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    fun runCommandWithOutput(
        context: Context,
        command: String,
        featureName: String? = null,
        notifyOnError: Boolean = true,
    ): String? =
        try {
            val process = newProcess(context, arrayOf("sh", "-c", command), featureName, notifyOnError)
            process?.let {
                val timeout = watchdog.schedule({ it.destroy() }, OUTPUT_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS)
                try {
                    it.inputStream.bufferedReader().use { reader -> reader.readCapped(MAX_OUTPUT_CHARS) }.trim()
                } finally {
                    timeout.cancel(false)
                    it.destroy()
                }
            }
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            null
        }

    fun newProcess(
        context: Context,
        command: Array<String>,
        featureName: String? = null,
        notifyOnError: Boolean = true,
    ): Process? {
        return if (isRootEnabled(context)) {
            RootUtils.newProcess(command)
        } else {
            if (!ShizukuUtils.isShizukuAvailable()) {
                if (notifyOnError) {
                    val message = if (!featureName.isNullOrBlank()) {
                        context.getString(R.string.shizuku_not_running_feature_desc, featureName)
                    } else {
                        context.getString(R.string.shizuku_not_running_desc)
                    }
                    notifyShizukuError(
                        context,
                        context.getString(R.string.shizuku_not_running_title),
                        message,
                    )
                }
                return null
            }
            if (!ShizukuUtils.hasPermission()) {
                if (notifyOnError) {
                    val message = if (!featureName.isNullOrBlank()) {
                        context.getString(R.string.shizuku_permission_missing_feature_desc, featureName)
                    } else {
                        context.getString(R.string.shizuku_permission_missing_desc)
                    }
                    notifyShizukuError(
                        context,
                        context.getString(R.string.shizuku_permission_missing_title),
                        message,
                    )
                }
                return null
            }
            try {
                com.sameerasw.essentials.shizuku.ShizukuProcessHelper
                    .newProcess(command)
            } catch (e: Exception) {
                if (notifyOnError) {
                    notifyShizukuError(
                        context,
                        "Shizuku execution error",
                        "An error occurred while running command: ${e.localizedMessage}",
                    )
                }
                null
            }
        }
    }

    private fun notifyShizukuError(
        context: Context,
        title: String,
        message: String,
    ) {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastAlertTime < ALERT_COOLDOWN) return
        lastAlertTime = currentTime

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return

        val channelId = "shizuku_status_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel =
                NotificationChannel(
                    channelId,
                    context.getString(R.string.shizuku_status_alerts_channel_name),
                    NotificationManager.IMPORTANCE_HIGH,
                )
            notificationManager.createNotificationChannel(channel)
        }

        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val pendingIntent =
            PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val restartIntent =
            Intent(
                context,
                com.sameerasw.essentials.services.receivers.ShizukuActionReceiver::class.java,
            ).apply {
                action = "com.sameerasw.essentials.ACTION_RESTART_SHIZUKU"
            }
        val restartPendingIntent =
            PendingIntent.getBroadcast(
                context,
                9001,
                restartIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val builder =
            NotificationCompat
                .Builder(context, channelId)
                .setSmallIcon(R.drawable.app_logo)
                .setContentTitle(title)
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .addAction(
                    R.drawable.rounded_power_settings_new_24,
                    context.getString(R.string.action_restart_shizuku),
                    restartPendingIntent,
                )

        notificationManager.notify(9001, builder.build())
    }
}
