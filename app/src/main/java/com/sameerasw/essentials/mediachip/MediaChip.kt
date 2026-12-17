/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Media Chip
 * File: MediaChip.kt
 * Description: Shows SystemUI's media transfer chip with an app icon and a track title through the hidden status bar service.
 */

package com.sameerasw.essentials.mediachip

import android.content.Context
import android.content.pm.PackageManager
import android.os.IBinder
import android.util.Log
import com.sameerasw.essentials.utils.ShizukuUtils
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.util.concurrent.Executors

object MediaChip {
    private const val TAG = "MediaChip"
    private const val STATE_RECEIVER_TRIGGERED = 2
    private const val STATE_RECEIVER_SUCCEEDED = 4
    private const val STEP_DELAY_MS = 500L

    private val executor = Executors.newSingleThreadExecutor { Thread(it, "media-chip") }

    fun show(
        context: Context,
        packageName: String,
        title: String,
    ) {
        val appContext = context.applicationContext
        executor.execute {
            runCatching {
                if (!ShizukuUtils.hasPermission()) return@runCatching
                val name = "${appLabel(appContext, packageName)} · $title"
                send(STATE_RECEIVER_TRIGGERED, name, packageName)
                Thread.sleep(STEP_DELAY_MS)
                send(STATE_RECEIVER_SUCCEEDED, name, packageName)
            }.onFailure { Log.w(TAG, "Could not show media chip", it) }
        }
    }

    private fun appLabel(
        context: Context,
        packageName: String,
    ): String =
        try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            packageName
        }

    private fun send(
        state: Int,
        name: String,
        packageName: String,
    ) {
        HiddenApiBypass.addHiddenApiExemptions("L")
        val route = buildRoute(name, packageName)
        val binder = requireNotNull(SystemServiceHelper.getSystemService("statusbar")) { "statusbar service not found" }
        val stub = Class.forName("com.android.internal.statusbar.IStatusBarService\$Stub")
        val service = stub.getMethod("asInterface", IBinder::class.java).invoke(null, ShizukuBinderWrapper(binder))!!
        service.javaClass.methods
            .first { it.name == "updateMediaTapToTransferSenderDisplay" }
            .invoke(service, state, route, null)
    }

    private fun buildRoute(
        name: String,
        packageName: String,
    ): Any {
        val builderClass = Class.forName("android.media.MediaRoute2Info\$Builder")
        val builder = builderClass.getConstructor(String::class.java, CharSequence::class.java).newInstance("essentials_media_chip", name)
        builderClass.getMethod("addFeature", String::class.java).invoke(builder, "android.media.route.feature.REMOTE_PLAYBACK")
        builderClass.getMethod("setClientPackageName", String::class.java).invoke(builder, packageName)
        return builderClass.getMethod("build").invoke(builder)!!
    }
}
