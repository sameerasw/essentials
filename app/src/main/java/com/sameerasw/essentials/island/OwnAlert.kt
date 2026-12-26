package com.sameerasw.essentials.island

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.island.service.EssentialsAlerts

// Essentials' own notifications that the built-in island can show
enum class OwnAlert(
    val settingKey: String,
    @param:StringRes val title: Int,
    @param:DrawableRes val icon: Int,
) {
    SEND_NOTIFICATION(
        SettingsRepository.KEY_ISLAND_ALERT_SEND_NOTIFICATION, R.string.diy_action_send_notification,
        R.drawable.rounded_notifications_unread_24,
    ),
    AUTOMATIONS(
        SettingsRepository.KEY_ISLAND_ALERT_AUTOMATIONS, R.string.automation_channel_name,
        R.drawable.rounded_bolt_24,
    ),
    MODES(
        SettingsRepository.KEY_ISLAND_ALERT_MODES, R.string.tab_modes,
        R.drawable.rounded_do_not_disturb_on_24,
    ),
    SHUT_UP(
        SettingsRepository.KEY_ISLAND_ALERT_SHUT_UP, R.string.shut_up_restore_channel_name,
        R.drawable.rounded_volume_off_24,
    ),
    AUTO_FREEZE(
        SettingsRepository.KEY_ISLAND_ALERT_AUTO_FREEZE, R.string.shut_up_auto_archive_notif_title,
        R.drawable.rounded_snowflake_24,
    ),
    APP_UPDATES(
        SettingsRepository.KEY_ISLAND_ALERT_APP_UPDATES, R.string.update_channel_name,
        R.drawable.rounded_update_24,
    ),
    SCREENSHOTS(
        SettingsRepository.KEY_ISLAND_ALERT_SCREENSHOTS, R.string.feat_screenshots_title,
        R.drawable.rounded_screenshot_region_24,
    ),
    TRAVEL(
        SettingsRepository.KEY_ISLAND_ALERT_TRAVEL, R.string.feat_location_reached_title,
        R.drawable.round_navigation_24,
    ),
    SHIZUKU(
        SettingsRepository.KEY_ISLAND_ALERT_SHIZUKU, R.string.shizuku_status_alerts_channel_name,
        R.drawable.rounded_adb_24,
    ),
    ;

    companion object {
        fun of(channelId: String?): OwnAlert? {
            val key = EssentialsAlerts.keyFor(channelId) ?: return null
            return entries.firstOrNull { it.settingKey == key }
        }
    }
}
