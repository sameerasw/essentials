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
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit

object MediaChip {
    private const val TAG = "MediaChip"
    private const val STATE_RECEIVER_TRIGGERED = 2
    private const val STATE_RECEIVER_SUCCEEDED = 4
    private const val STATE_FAR_FROM_RECEIVER = 8

    // The chip expires on its own after about 5 seconds, resending the succeeded state refreshes that
    private const val KEEP_ALIVE_MS = 4000L

    // Sent back to back the spinner never renders, so the chip fades in once
    private const val STEP_DELAY_MS = 60L

    private val executor =
        ScheduledThreadPoolExecutor(1) { Thread(it, "media-chip") }.apply { removeOnCancelPolicy = true }
    private var pending: List<ScheduledFuture<*>> = emptyList()

    fun show(
        context: Context,
        packageName: String,
        title: String,
        durationMs: Long,
    ) {
        val appContext = context.applicationContext
        executor.execute {
            pending.forEach { it.cancel(false) }
            runCatching {
                if (!ShizukuUtils.hasPermission()) return@runCatching
                val name = "${appLabel(appContext, packageName)} · $title"
                send(STATE_RECEIVER_TRIGGERED, name, packageName)
                Thread.sleep(STEP_DELAY_MS)
                send(STATE_RECEIVER_SUCCEEDED, name, packageName)
                pending = schedule(name, packageName, durationMs)
            }.onFailure { Log.w(TAG, "Could not show media chip", it) }
        }
    }

    private fun schedule(
        name: String,
        packageName: String,
        durationMs: Long,
    ): List<ScheduledFuture<*>> {
        val tasks = mutableListOf<ScheduledFuture<*>>()
        var at = KEEP_ALIVE_MS
        while (at < durationMs) {
            tasks += executor.schedule({ runCatching { send(STATE_RECEIVER_SUCCEEDED, name, packageName) } }, at, TimeUnit.MILLISECONDS)
            at += KEEP_ALIVE_MS
        }
        tasks += executor.schedule({ runCatching { send(STATE_FAR_FROM_RECEIVER, name, packageName) } }, durationMs, TimeUnit.MILLISECONDS)
        return tasks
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
