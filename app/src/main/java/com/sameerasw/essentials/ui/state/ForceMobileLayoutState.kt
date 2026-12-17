/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Module
 * File: ForceMobileLayoutState.kt
 * Description: Process-wide observable state for forcing the mobile layout outside landscape.
 */

package com.sameerasw.essentials.ui.state

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sameerasw.essentials.data.repository.SettingsRepository

object ForceMobileLayoutState {
    private const val KEY = "force_mobile_layout"

    var enabled by mutableStateOf(false)
        private set

    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)

    fun init(context: Context) {
        if (listener != null) return
        val prefs = prefs(context)
        enabled = prefs.getBoolean(KEY, false)
        val l =
            SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
                if (key == KEY) enabled = p.getBoolean(key, false)
            }
        listener = l
        prefs.registerOnSharedPreferenceChangeListener(l)
    }

    fun setEnabled(
        context: Context,
        value: Boolean,
    ) {
        enabled = value
        prefs(context).edit().putBoolean(KEY, value).apply()
    }
}
