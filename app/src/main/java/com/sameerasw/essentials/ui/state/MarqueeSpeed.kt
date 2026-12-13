package com.sameerasw.essentials.ui.state

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import com.sameerasw.essentials.data.repository.SettingsRepository

object MarqueeSpeed {
    val RANGE = 0.25f..3f

    var multiplier by mutableFloatStateOf(1f)
        private set

    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun init(context: Context) {
        if (listener != null) return
        val prefs = context.applicationContext.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
        fun read() {
            multiplier = prefs.getFloat(SettingsRepository.KEY_MARQUEE_SPEED, 1f).coerceIn(RANGE)
        }
        read()
        val l =
            SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == null || key == SettingsRepository.KEY_MARQUEE_SPEED) read()
            }
        listener = l
        prefs.registerOnSharedPreferenceChangeListener(l)
    }
}
