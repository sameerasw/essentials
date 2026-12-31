/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Registries
 * File: PermissionRegistry.kt
 * Description: Registry containing system permission declarations, intent actions, and guidance strings.
 */

package com.sameerasw.essentials.domain.registry

import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.model.AppPermission

object PermissionRegistry {
    private val registry = mutableMapOf<String, MutableList<Int>>()

    fun register(
        permission: AppPermission,
        featureTitleRes: Int,
    ) {
        register(permission.name, featureTitleRes)
    }

    fun register(
        permissionKey: String,
        featureTitleRes: Int,
    ) {
        val list = registry.getOrPut(permissionKey) { mutableListOf() }
        if (!list.contains(featureTitleRes)) list.add(featureTitleRes)
    }

    fun getFeatures(permission: AppPermission): List<Int> {
        val direct = registry[permission.name] ?: emptyList()
        val aliasMatches = permission.aliases.flatMap { registry[it] ?: emptyList() }
        return (direct + aliasMatches).distinct()
    }

    fun getFeatures(permissionKey: String): List<Int> {
        val perm = AppPermission.fromKey(permissionKey)
        return if (perm != null) {
            getFeatures(perm)
        } else {
            registry[permissionKey]?.toList() ?: emptyList()
        }
    }
}

// Register existing dependencies
fun initPermissionRegistry() {
    // Accessibility permission
    PermissionRegistry.register("ACCESSIBILITY", R.string.feat_screen_off_widget_title)
    PermissionRegistry.register("ACCESSIBILITY", R.string.feat_notification_lighting_title)
    PermissionRegistry.register("ACCESSIBILITY", R.string.feat_face_unlock_brightness_title)
    PermissionRegistry.register("SHIZUKU", R.string.feat_face_unlock_brightness_title)
    PermissionRegistry.register("SHIZUKU", R.string.hide_clock_on_launcher_title)
    PermissionRegistry.register("ACCESSIBILITY", R.string.hide_clock_on_launcher_title)
    PermissionRegistry.register("USAGE_STATS", R.string.hide_clock_on_launcher_title)
    PermissionRegistry.register("ROOT", R.string.feat_face_unlock_brightness_title)
    PermissionRegistry.register("ACCESSIBILITY", R.string.feat_dynamic_night_light_title)
    PermissionRegistry.register("ACCESSIBILITY", R.string.feat_app_lock_title)
    PermissionRegistry.register("ACCESSIBILITY", R.string.feat_essentials_on_display_title)
    PermissionRegistry.register("ACCESSIBILITY", R.string.feat_aod_wallpaper_title)
    PermissionRegistry.register("ACCESSIBILITY", R.string.feat_live_wallpaper_title)
    PermissionRegistry.register("ACCESSIBILITY", R.string.duo_title)
    PermissionRegistry.register("ACCESSIBILITY", R.string.feat_status_glance_title)
    PermissionRegistry.register("READ_CALENDAR", R.string.feat_status_glance_title)
    PermissionRegistry.register("ACCESSIBILITY", R.string.feat_conscious_gate_title)
    PermissionRegistry.register("ACCESSIBILITY", R.string.feat_text_snippets_title)

    // Write secure settings permission
    PermissionRegistry.register("WRITE_SECURE_SETTINGS", R.string.feat_statusbar_icons_title)
    PermissionRegistry.register("WRITE_SECURE_SETTINGS", R.string.feat_sound_mode_tile_title)
    PermissionRegistry.register("WRITE_SECURE_SETTINGS", R.string.feat_dynamic_night_light_title)
    PermissionRegistry.register("WRITE_SECURE_SETTINGS", R.string.tile_developer_options)
    PermissionRegistry.register("WRITE_SECURE_SETTINGS", R.string.tile_charge_optimization)
    PermissionRegistry.register("WRITE_SECURE_SETTINGS", R.string.feat_lock_screen_clock_title)
    PermissionRegistry.register(
        "WRITE_SECURE_SETTINGS",
        R.string.feat_allow_overlays_in_settings_title,
    )
    PermissionRegistry.register("WRITE_SECURE_SETTINGS", R.string.feat_networks_title)
    PermissionRegistry.register(
        "WRITE_SECURE_SETTINGS",
        R.string.feat_network_download_rate_limit_title,
    )
    PermissionRegistry.register("WRITE_SECURE_SETTINGS", R.string.feat_mobile_data_always_on_title)
    PermissionRegistry.register(
        "WRITE_SECURE_SETTINGS",
        R.string.feat_wireless_display_certification_title,
    )

    // Shizuku permission
    PermissionRegistry.register("SHIZUKU", R.string.feat_freeze_title)
    PermissionRegistry.register("SHIZUKU", R.string.feat_maps_power_saving_title)
    PermissionRegistry.register("SHIZUKU", R.string.feat_screen_locked_security_title)
    PermissionRegistry.register("SHIZUKU", R.string.feat_screen_refresh_rate_title)
    PermissionRegistry.register("SHIZUKU", R.string.tile_refresh_rate)
    PermissionRegistry.register("SHIZUKU", R.string.feat_prefer_gpu_composing_title)
    PermissionRegistry.register("SHIZUKU", R.string.feat_networks_title)
    PermissionRegistry.register("SHIZUKU", R.string.feat_sim_names_title)
    PermissionRegistry.register("SHIZUKU", R.string.feat_stay_on_weak_wifi_title)
    PermissionRegistry.register("SHIZUKU", R.string.feat_transparent_navigation_bar_title)
    PermissionRegistry.register("SHIZUKU", R.string.feat_standby_apps_title)
    PermissionRegistry.register("SHIZUKU", R.string.island_dynamic_hide_status_bar_title)
    PermissionRegistry.register("SHIZUKU", R.string.island_hide_live_updates_title)
    PermissionRegistry.register("SHIZUKU", R.string.island_show_hotspot_title)
    PermissionRegistry.register("USAGE_STATS", R.string.feat_freeze_title)
    PermissionRegistry.register("USAGE_STATS", R.string.feat_app_lock_title)
    PermissionRegistry.register("USAGE_STATS", R.string.feat_dynamic_night_light_title)
    PermissionRegistry.register("USAGE_STATS", R.string.feat_conscious_gate_title)
    PermissionRegistry.register("XIAOMI_BACKGROUND_POPUP", R.string.feat_conscious_gate_title)
    PermissionRegistry.register("XIAOMI_BACKGROUND_POPUP", R.string.feat_app_lock_title)
    PermissionRegistry.register("USAGE_STATS", R.string.island_show_hotspot_title)
    PermissionRegistry.register("NOTIFICATION_LISTENER", R.string.feat_freeze_title)

    // Root permission
    PermissionRegistry.register("ROOT", R.string.feat_maps_power_saving_title)
    PermissionRegistry.register("ROOT", R.string.feat_freeze_title)
    PermissionRegistry.register("ROOT", R.string.feat_button_remap_title)
    PermissionRegistry.register("ROOT", R.string.feat_prefer_gpu_composing_title)
    PermissionRegistry.register("ROOT", R.string.feat_transparent_navigation_bar_title)
    PermissionRegistry.register("ROOT", R.string.feat_standby_apps_title)
    PermissionRegistry.register("ROOT", R.string.feat_screen_locked_security_title)
    PermissionRegistry.register("ROOT", R.string.island_dynamic_hide_status_bar_title)
    PermissionRegistry.register("ROOT", R.string.island_hide_live_updates_title)
    PermissionRegistry.register("ROOT", R.string.feat_prefer_gpu_composing_title)

    // Notification listener permission
    PermissionRegistry.register("NOTIFICATION_LISTENER", R.string.feat_maps_power_saving_title)
    PermissionRegistry.register("NOTIFICATION_LISTENER", R.string.feat_notification_lighting_title)
    PermissionRegistry.register("NOTIFICATION_LISTENER", R.string.feat_call_vibrations_title)
    PermissionRegistry.register("NOTIFICATION_LISTENER", R.string.feat_essentials_on_display_title)
    PermissionRegistry.register("NOTIFICATION_LISTENER", R.string.feat_aod_wallpaper_use_album_art)
    PermissionRegistry.register("NOTIFICATION_LISTENER", R.string.feat_live_wallpaper_title)
    PermissionRegistry.register("NOTIFICATION_LISTENER", R.string.feat_aod_wallpaper_extended_media)
    PermissionRegistry.register("WRITE_SECURE_SETTINGS", R.string.feat_aod_wallpaper_extended_media)
    PermissionRegistry.register("NOTIFICATION_LISTENER", R.string.duo_title)
    PermissionRegistry.register("NOTIFICATION_LISTENER", R.string.feat_status_glance_title)

    // Bluetooth permissions
    PermissionRegistry.register("BLUETOOTH_CONNECT", R.string.feat_batteries_title)
    PermissionRegistry.register("BLUETOOTH_SCAN", R.string.feat_batteries_title)
    PermissionRegistry.register("BLUETOOTH_CONNECT", R.string.feat_battery_notification_title)
    PermissionRegistry.register("BLUETOOTH_SCAN", R.string.feat_battery_notification_title)

    // Draw over other apps permission
    PermissionRegistry.register("DRAW_OVER_OTHER_APPS", R.string.feat_notification_lighting_title)
    PermissionRegistry.register("DRAW_OVER_OTHER_APPS", R.string.feat_widget_stack_title)

    // Post notifications permission
    PermissionRegistry.register("POST_NOTIFICATIONS", R.string.feat_caffeinate_title)
    PermissionRegistry.register("POST_NOTIFICATIONS", R.string.island_live_updates_title)
    PermissionRegistry.register("SHIZUKU", R.string.feat_media_chip_title)
    PermissionRegistry.register("NOTIFICATION_LISTENER", R.string.feat_media_chip_title)
    PermissionRegistry.register("NOTIFICATION_LISTENER", R.string.island_live_updates_title)
    PermissionRegistry.register("READ_CALENDAR", R.string.island_live_updates_title)
    PermissionRegistry.register("BLUETOOTH_CONNECT", R.string.island_live_updates_title)
    PermissionRegistry.register("BLUETOOTH_SCAN", R.string.island_live_updates_title)
    PermissionRegistry.register("SENSITIVE_NOTIFICATIONS", R.string.island_otp_section)
    PermissionRegistry.register("POST_NOTIFICATIONS", R.string.feat_battery_notification_title)

    // Read phone state permission
    PermissionRegistry.register("READ_PHONE_STATE", R.string.search_smart_data_title)
    PermissionRegistry.register("READ_PHONE_STATE", R.string.feat_call_vibrations_title)
    PermissionRegistry.register("READ_PHONE_STATE", R.string.feat_sim_names_title)

    // Device Admin permission

    // Location permission
    PermissionRegistry.register("LOCATION", R.string.feat_location_reached_title)
    PermissionRegistry.register("BACKGROUND_LOCATION", R.string.feat_location_reached_title)
    PermissionRegistry.register("LOCATION", R.string.island_brief_title)
    PermissionRegistry.register("BACKGROUND_LOCATION", R.string.island_brief_title)
    PermissionRegistry.register("USE_FULL_SCREEN_INTENT", R.string.feat_location_reached_title)

    // Battery optimization permission
    PermissionRegistry.register("BATTERY_OPTIMIZATION", R.string.feat_caffeinate_title)

    // Modify system settings permission
    PermissionRegistry.register("WRITE_SETTINGS", R.string.feat_caffeinate_title)
    PermissionRegistry.register("WRITE_SETTINGS", R.string.feat_qs_tiles_title)

    // Calendar sync permission
    PermissionRegistry.register("READ_CALENDAR", R.string.feat_calendar_sync_title)

    // Notification policy permission
    PermissionRegistry.register("NOTIFICATION_POLICY", R.string.feat_sound_modes_title)
    PermissionRegistry.register("NOTIFICATION_POLICY", R.string.tab_modes)
    PermissionRegistry.register("SHIZUKU", R.string.tab_modes)
    PermissionRegistry.register("ROOT", R.string.tab_modes)

    // Default browser permission
    PermissionRegistry.register("DEFAULT_BROWSER", R.string.feat_link_actions_title)

    // Shut-Up! feature
    PermissionRegistry.register("WRITE_SECURE_SETTINGS", R.string.feat_shut_up_title)
    PermissionRegistry.register("WRITE_SETTINGS", R.string.feat_shut_up_title)
    PermissionRegistry.register("USAGE_STATS", R.string.feat_shut_up_title)

    // Power and Battery feature
    PermissionRegistry.register("WRITE_SECURE_SETTINGS", R.string.feat_power_battery_title)

    // Safe Volume Warning feature
    PermissionRegistry.register("WRITE_SECURE_SETTINGS", R.string.feat_safe_volume_title)

    // Install unknown packages feature
    // Watch Call Sync & Notification Sync
    PermissionRegistry.register("READ_PHONE_STATE", R.string.watch_call_sync_title)
    PermissionRegistry.register("READ_PHONE_STATE", R.string.island_title)
    PermissionRegistry.register("ANSWER_PHONE_CALLS", R.string.island_title)
    PermissionRegistry.register("READ_CONTACTS", R.string.island_title)
    PermissionRegistry.register("ANSWER_PHONE_CALLS", R.string.watch_call_sync_title)
    PermissionRegistry.register("READ_CONTACTS", R.string.watch_call_sync_title)
    PermissionRegistry.register("READ_CALL_LOG", R.string.watch_call_sync_title)
    PermissionRegistry.register("NOTIFICATION_LISTENER", R.string.watch_notif_sync_title)

    // DIY Automations feature
    PermissionRegistry.register("WRITE_SECURE_SETTINGS", R.string.tab_diy)
    PermissionRegistry.register("WRITE_SETTINGS", R.string.tab_diy)

    // AOD Wallpaper feature
    PermissionRegistry.register("STORAGE", R.string.feat_aod_wallpaper_title)

    // Screenshots feature
    PermissionRegistry.register("ACCESSIBILITY", R.string.feat_screenshots_title)
    PermissionRegistry.register("STORAGE", R.string.feat_screenshots_title)
    PermissionRegistry.register("POST_NOTIFICATIONS", R.string.feat_screenshots_title)

    // Pixel Search features
    PermissionRegistry.register("STORAGE", R.string.pixel_search_results_files_title)
    PermissionRegistry.register("READ_CONTACTS", R.string.pixel_search_results_contacts_title)

    // Floating Bubbles preview
    PermissionRegistry.register("NOTIFICATION_BUBBLES", R.string.preview_web_title)
}
