package com.sameerasw.essentials.island.plugins.brief

import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository

enum class BriefSection(val id: String, val titleRes: Int, val iconRes: Int) {
    BATTERY("battery", R.string.island_devices_battery_title, R.drawable.rounded_battery_android_frame_alert_24),
    CARDS("cards", R.string.island_brief_section_cards, R.drawable.rounded_bubble_24),
    CALENDAR("calendar", R.string.diy_category_calendar, R.drawable.rounded_calendar_today_24),
    ;

    companion object {
        fun ordered(settings: SettingsRepository): List<BriefSection> {
            val saved = settings.getIslandBriefSectionOrder().mapNotNull { id -> entries.firstOrNull { it.id == id } }
            return (saved + entries).distinct()
        }

        fun visible(settings: SettingsRepository): List<BriefSection> {
            val hidden = settings.getIslandBriefHiddenSections()
            return ordered(settings).filterNot { it.id in hidden }
        }
    }
}
