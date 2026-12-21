package com.sameerasw.essentials.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap

object LinkShortenerApps {
    const val ACTION = "com.sameerasw.essentials.action.SHORTEN_LINK"

    data class App(
        val packageName: String,
        val label: String,
        val icon: Bitmap,
    )

    fun installed(context: Context): List<App> {
        val pm = context.packageManager
        return pm.queryIntentActivities(Intent(ACTION), PackageManager.MATCH_DEFAULT_ONLY)
            .mapNotNull { it.activityInfo }
            .filter { it.exported && it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .map {
                App(
                    packageName = it.packageName,
                    label = it.applicationInfo.loadLabel(pm).toString(),
                    icon = it.applicationInfo.loadIcon(pm).toBitmap(96, 96),
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    fun send(context: Context, packageName: String, url: String): Boolean {
        val clean = outgoing(context, url) ?: return false
        val intent = Intent(ACTION)
            .setPackage(packageName)
            .putExtra(Intent.EXTRA_TEXT, clean)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    fun open(context: Context, packageName: String) {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
        }
    }

    private fun outgoing(context: Context, url: String): String? {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", true) && !trimmed.startsWith("https://", true)) return null
        if (trimmed.any { it.isISOControl() }) return null
        return if (UrlShortener.isAutoStripTrackingEnabled(context)) {
            UrlShortener.cleanTrackingParameters(trimmed)
        } else {
            trimmed
        }
    }
}
