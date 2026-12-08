package com.sameerasw.essentials.liveupdates

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.liveupdates.sources.BatteryLiveSource
import com.sameerasw.essentials.liveupdates.sources.MediaLiveSource
import com.sameerasw.essentials.liveupdates.sources.TimeLiveSource

object LiveUpdatesPlugins {
    const val MEDIA = "media"
    const val BATTERY = "battery"
    const val TIME = "time"

    class Entry(
        val id: String,
        @StringRes val titleRes: Int,
        @DrawableRes val iconRes: Int,
        val defaultEnabled: Boolean,
        val create: () -> LiveUpdateSource,
    )

    // Default priority order, highest first
    val all: List<Entry> = listOf(
        Entry(MEDIA, R.string.duo_show_media_title, R.drawable.rounded_motion_play_24, true) { MediaLiveSource() },
        Entry(BATTERY, R.string.island_show_battery_title, R.drawable.rounded_battery_charging_60_24, true) { BatteryLiveSource() },
        Entry(TIME, R.string.island_show_time_title, R.drawable.rounded_schedule_24, false) { TimeLiveSource() },
    )

    private val byId = all.associateBy { it.id }

    val defaultOrder: List<String> = all.map { it.id }

    fun entry(id: String): Entry? = byId[id]

    fun isEnabled(settings: SettingsRepository, id: String): Boolean {
        val entry = byId[id] ?: return false
        return settings.isLiveUpdatesPluginEnabled(id, entry.defaultEnabled)
    }

    fun normalize(saved: List<String>?): List<String> {
        val known = saved.orEmpty().filter { it in byId }.distinct().toMutableList()
        defaultOrder.forEachIndexed { index, id ->
            if (id in known) return@forEachIndexed
            val before = known.indexOfFirst { defaultOrder.indexOf(it) > index }
            if (before >= 0) known.add(before, id) else known.add(id)
        }
        return known
    }

    fun order(settings: SettingsRepository): List<String> = normalize(settings.getLiveUpdatesPriorityOrder())
}
