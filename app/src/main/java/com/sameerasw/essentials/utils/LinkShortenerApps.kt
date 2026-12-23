package com.sameerasw.essentials.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.graphics.drawable.toBitmap
import com.sameerasw.essentials.BuildConfig
import com.sameerasw.essentials.data.repository.SettingsRepository

object LinkShortenerApps {
    const val ACTION = "com.sameerasw.essentials.action.SHORTEN_LINK"

    private const val EXTRA_DIRECT_SHORTEN = "com.sameerasw.essentials.extra.DIRECT_SHORTEN"

    val enabled: Boolean get() = BuildConfig.LINK_SHORTENER_ENABLED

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

    fun defaultPackage(context: Context, apps: List<App>): String? {
        val settings = SettingsRepository(context)
        val saved = settings.getLinkShortenerDefaultPackage()
        if (apps.any { it.packageName == saved }) return saved
        val only = apps.singleOrNull()?.packageName ?: return null
        settings.setLinkShortenerDefaultPackage(only)
        return only
    }

    fun rememberDefault(context: Context, packageName: String) {
        SettingsRepository(context).setLinkShortenerDefaultPackage(packageName)
    }

    fun send(context: Context, packageName: String, url: String, direct: Boolean = false): Boolean {
        val clean = outgoing(url) ?: return false
        val intent = Intent(ACTION)
            .setPackage(packageName)
            .putExtra(Intent.EXTRA_TEXT, clean)
            .putExtra(EXTRA_DIRECT_SHORTEN, direct)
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

    private fun outgoing(url: String): String? {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", true) && !trimmed.startsWith("https://", true)) return null
        if (trimmed.any { it.isISOControl() }) return null
        return stripTracking(trimmed)
    }

    private fun stripTracking(url: String): String =
        try {
            val uri = Uri.parse(url)
            val builder = uri.buildUpon().clearQuery()
            for (param in uri.queryParameterNames) {
                if (param.lowercase() !in TRACKING_KEYS) {
                    for (value in uri.getQueryParameters(param)) {
                        builder.appendQueryParameter(param, value)
                    }
                }
            }
            builder.build().toString()
        } catch (_: Exception) {
            url
        }

    private val TRACKING_KEYS = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "fbclid", "gclid", "dclid", "igshid", "si", "ref", "ref_src", "feature",
        "_ga", "_gl", "mc_cid", "mc_eid", "yclid", "mkt_tok", "trk",
    )
}
