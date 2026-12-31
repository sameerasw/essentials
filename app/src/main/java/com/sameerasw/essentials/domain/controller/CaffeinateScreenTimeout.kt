/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Models & Registries
 * File: CaffeinateScreenTimeout.kt
 * Description: Raises the system screen timeout while caffeinated and restores it afterwards.
 */

package com.sameerasw.essentials.domain.controller

import android.content.Context
import android.provider.Settings
import androidx.core.content.edit

object CaffeinateScreenTimeout {
    private const val KEY_PREVIOUS = "previous_screen_timeout"
    private const val KEY_APPLIED = "applied_screen_timeout"

    fun apply(context: Context) {
        if (!Settings.System.canWrite(context)) return
        val prefs = context.getSharedPreferences("caffeinate_prefs", Context.MODE_PRIVATE)
        runCatching {
            val resolver = context.contentResolver
            if (!prefs.contains(KEY_PREVIOUS)) {
                val current = Settings.System.getInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT)
                prefs.edit(commit = true) { putInt(KEY_PREVIOUS, current) }
            }
            Settings.System.putInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT, Int.MAX_VALUE)
            val applied = Settings.System.getInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT)
            prefs.edit(commit = true) { putInt(KEY_APPLIED, applied) }
        }
    }

    fun restore(context: Context) {
        val prefs = context.getSharedPreferences("caffeinate_prefs", Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_PREVIOUS) || !Settings.System.canWrite(context)) return
        runCatching {
            val resolver = context.contentResolver
            val current = Settings.System.getInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT)
            if (current == prefs.getInt(KEY_APPLIED, Int.MAX_VALUE)) {
                Settings.System.putInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT, prefs.getInt(KEY_PREVIOUS, current))
            }
            prefs.edit(commit = true) {
                remove(KEY_PREVIOUS)
                remove(KEY_APPLIED)
            }
        }
    }
}
