package com.sameerasw.essentials.island.remote

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

object AirSyncLink {
    const val PACKAGE = "com.sameerasw.airsync"
    const val DEVICE_ITEM_KEY = "$PACKAGE:mac"
    private const val INSTALL_URL = "https://play.google.com/store/apps/details?id=com.sameerasw.airsync"

    fun isInstalled(context: Context): Boolean =
        try {
            context.packageManager.getPackageInfo(PACKAGE, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

    fun openApp(context: Context) {
        val launch = context.packageManager.getLaunchIntentForPackage(PACKAGE) ?: return
        context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openInstallPage(context: Context) {
        InlineInstall.install(context, PACKAGE, INSTALL_URL)
    }
}
