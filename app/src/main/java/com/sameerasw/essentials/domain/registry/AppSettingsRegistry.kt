/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Registries
 * File: AppSettingsRegistry.kt
 * Description: Keys for rows in the app's own Settings tab, used by search, deep links and highlighting.
 */

package com.sameerasw.essentials.domain.registry

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.sameerasw.essentials.R

data class AppSetting(
    val key: String,
    @StringRes val title: Int,
    @DrawableRes val iconRes: Int,
    @StringRes val description: Int? = null,
)

object AppSettingsRegistry {
    const val FEATURE_KEY = "App settings"

    const val AUTO_CHECK_UPDATES = "auto_check_updates"
    const val PRE_RELEASES = "pre_releases"
    const val UPDATE_NOTIFICATIONS = "update_notifications"
    const val FLAVOR = "flavor"
    const val APP_ICON = "app_icon"
    const val APP_COLOR = "app_color"
    const val UI_DESIGN = "ui_design"
    const val SYSTEM_FONT = "system_font"
    const val PITCH_BLACK_THEME = "pitch_black_theme"
    const val TOOLBAR = "toolbar"
    const val BLUR = "blur"
    const val RIPPLE_ANIMATION = "ripple_animation"
    const val MOTION_BLUR = "motion_blur"
    const val MARQUEE_SPEED = "marquee_speed"
    const val SEASONAL_EFFECTS = "seasonal_effects"
    const val HAPTICS = "haptics"
    const val LANGUAGE = "language"
    const val PERMISSIONS = "permissions"
    const val HIDDEN_DEBUGGING = "hidden_debugging"
    const val USAGE_ACCESS = "usage_access"
    const val ONLINE_HELP_MEDIA = "online_help_media"
    const val SHAKE_FOR_HELP = "shake_for_help"
    const val UNSUPPORTED_FEATURES = "unsupported_features"
    const val LEGACY_FEATURES = "legacy_features"
    const val BACKUP = "backup"
    const val TRANSLATION_MODE = "translation_mode"
    const val RESTART_SYSTEMUI = "restart_systemui"
    const val HELP_GUIDE = "help_guide"
    const val MOTION_BLUR_AMOUNT = "motion_blur_amount"
    const val GENAI_AUTOMATION = "genai_automation"
    const val FORCE_FLASHLIGHT_CONTROLS = "force_flashlight_controls"
    const val AUTO_ACCESSIBILITY = "auto_accessibility"
    const val UI_MARGIN_OVERLAY = "ui_margin_overlay"
    const val CHECK_FOR_UPDATES = "check_for_updates"
    const val PRIVILEGED_MODE = "privileged_mode"
    const val CRASH_REPORTING = "crash_reporting"
    const val PERMISSION_PREFIX = "permission_"

    val ALL =
        listOf(
            AppSetting(AUTO_CHECK_UPDATES, R.string.label_auto_check_updates, R.drawable.rounded_mobile_check_24, R.string.desc_auto_check_updates),
            AppSetting(PRE_RELEASES, R.string.check_pre_releases_label, R.drawable.rounded_experiment_24, R.string.check_pre_releases_desc),
            AppSetting(UPDATE_NOTIFICATIONS, R.string.label_notify_new_updates, R.drawable.rounded_notifications_unread_24),
            AppSetting(FLAVOR, R.string.flavor_title, R.drawable.rounded_apps_24),
            AppSetting(APP_ICON, R.string.setting_app_icon_title, R.drawable.rounded_apps_24, R.string.setting_app_icon_desc),
            AppSetting(APP_COLOR, R.string.setting_app_color_title, R.drawable.rounded_palette_24),
            AppSetting(UI_DESIGN, R.string.label_ui_design, R.drawable.rounded_styler_24),
            AppSetting(SYSTEM_FONT, R.string.setting_use_system_font_title, R.drawable.rounded_format_size_24),
            AppSetting(PITCH_BLACK_THEME, R.string.setting_pitch_black_theme_title, R.drawable.rounded_invert_colors_24),
            AppSetting(TOOLBAR, R.string.label_toolbar, R.drawable.rounded_bottom_navigation_24),
            AppSetting(BLUR, R.string.label_use_blur, R.drawable.rounded_blur_on_24),
            AppSetting(RIPPLE_ANIMATION, R.string.label_ripple_animation, R.drawable.rounded_blur_linear_24),
            AppSetting(MOTION_BLUR, R.string.label_motion_blur, R.drawable.rounded_settings_motion_mode_24),
            AppSetting(MARQUEE_SPEED, R.string.label_marquee_speed, R.drawable.rounded_speed_24),
            AppSetting(SEASONAL_EFFECTS, R.string.label_seasonal_effects, R.drawable.rounded_snowflake_24),
            AppSetting(HAPTICS, R.string.label_haptics_title, R.drawable.rounded_mobile_vibrate_24),
            AppSetting(LANGUAGE, R.string.label_app_language, R.drawable.rounded_language_24),
            AppSetting(PERMISSIONS, R.string.settings_section_permissions, R.drawable.rounded_shield_24),
            AppSetting(HIDDEN_DEBUGGING, R.string.setting_hidden_debugging_title, R.drawable.rounded_adb_24),
            AppSetting(USAGE_ACCESS, R.string.setting_use_usage_access_title, R.drawable.rounded_data_usage_24, R.string.setting_use_usage_access_desc),
            AppSetting(ONLINE_HELP_MEDIA, R.string.label_online_help_media, R.drawable.rounded_music_video_24),
            AppSetting(SHAKE_FOR_HELP, R.string.label_shake_for_help, R.drawable.rounded_mobile_vibrate_24),
            AppSetting(UNSUPPORTED_FEATURES, R.string.setting_enable_unsupported_features_title, R.drawable.rounded_release_alert_24, R.string.setting_enable_unsupported_features_desc),
            AppSetting(LEGACY_FEATURES, R.string.setting_show_legacy_features_title, R.drawable.rounded_archive_24, R.string.setting_show_legacy_features_desc),
            AppSetting(BACKUP, R.string.btn_export_config, R.drawable.rounded_download_24),
            AppSetting(TRANSLATION_MODE, R.string.settings_translate_mode, R.drawable.rounded_translate_24),
            AppSetting(RESTART_SYSTEMUI, R.string.action_restart_systemui, R.drawable.rounded_refresh_24, R.string.desc_restart_systemui),
        )

    fun find(key: String?): AppSetting? = ALL.find { it.key == key }
}
