package com.sameerasw.essentials.liveupdates

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.liveupdates.sources.BatteryLiveSource
import com.sameerasw.essentials.liveupdates.sources.CalendarLiveSource
import com.sameerasw.essentials.liveupdates.sources.DevicesLiveSource
import com.sameerasw.essentials.liveupdates.sources.MediaLiveSource
import com.sameerasw.essentials.liveupdates.sources.SoundModeLiveSource
import com.sameerasw.essentials.liveupdates.sources.StarlinkLiveSource
import com.sameerasw.essentials.liveupdates.sources.TimeLiveSource
import com.sameerasw.essentials.liveupdates.sources.WeatherLiveSource

object LiveUpdatesPlugins {
    const val SOUND_MODE = "sound_mode"
    const val MEDIA = "media"
    const val CALENDAR = "calendar"
    const val BATTERY = "battery"
    const val TIME = "time"
    const val DEVICES = "devices"
    const val STARLINK = "starlink"
    const val WEATHER = "weather"

    class Entry(
        val id: String,
        @StringRes val titleRes: Int,
        @DrawableRes val iconRes: Int,
        val defaultEnabled: Boolean,
        val create: () -> LiveUpdateSource,
    )

    // Default priority order, highest first
    val all: List<Entry> = listOf(
        Entry(SOUND_MODE, R.string.island_show_sound_mode_title, R.drawable.rounded_volume_up_24, true) { SoundModeLiveSource() },
        Entry(MEDIA, R.string.duo_show_media_title, R.drawable.rounded_motion_play_24, true) { MediaLiveSource() },
        Entry(DEVICES, R.string.island_show_devices_title, R.drawable.rounded_devices_24, true) { DevicesLiveSource() },
        Entry(CALENDAR, R.string.status_glance_show_calendar_title, R.drawable.rounded_calendar_today_24, false) { CalendarLiveSource() },
        Entry(BATTERY, R.string.island_show_battery_title, R.drawable.rounded_battery_charging_60_24, true) { BatteryLiveSource() },
        Entry(STARLINK, R.string.island_show_starlink_title, R.drawable.ic_starlink_24, false) { StarlinkLiveSource() },
        Entry(WEATHER, R.string.lock_screen_clock_weather, R.drawable.rounded_partly_cloudy_day_24, false) { WeatherLiveSource() },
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
