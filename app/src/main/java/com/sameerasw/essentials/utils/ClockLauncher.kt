/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Utilities
 * File: ClockLauncher.kt
 * Description: Opens the device clock app, preferring the Samsung clock when installed.
 */

package com.sameerasw.essentials.utils

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock

object ClockLauncher {
    private val SAMSUNG_CLOCK_PACKAGES = listOf("com.sec.android.app.clockpackage", "com.samsung.android.app.clockface")

    fun open(context: Context) {
        val samsungClock = SAMSUNG_CLOCK_PACKAGES.firstNotNullOfOrNull { context.packageManager.getLaunchIntentForPackage(it) }
        try {
            val intent = samsungClock ?: Intent(AlarmClock.ACTION_SHOW_ALARMS)
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }
}
