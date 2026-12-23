package com.sameerasw.island.bridge.api

object IslandBridgeContract {
    const val VERSION = 4

    const val ACTION_BIND = "com.sameerasw.essentials.action.ISLAND_BRIDGE"
    const val ACTION_APPROVE = "com.sameerasw.essentials.action.APPROVE_ISLAND"
    const val ACTION_LONG_PRESS_SETTINGS = "com.sameerasw.essentials.action.ISLAND_LONG_PRESS_SETTINGS"
    const val ACTION_DUO_SETTINGS = "com.sameerasw.essentials.action.ISLAND_DUO_SETTINGS"
    const val EXTRA_GESTURE = "gesture"

    val HOST_PACKAGES = listOf("com.sameerasw.essentials", "com.sameerasw.essentials.debug")
    val CLIENT_PACKAGES = listOf("com.sameerasw.island", "com.sameerasw.island.debug")

    const val STATUS_FEATURES = "features"
    const val STATUS_LONG_PRESS_LABEL = "long_press_label"

    // Labels by gesture, only for gestures with an action. Missing before version 2
    const val STATUS_DUO_ACTIONS = "duo_actions"

    const val DUO_TAP = "tap"
    const val DUO_DOUBLE_TAP = "double_tap"
    const val DUO_LONG_PRESS = "long_press"
    const val DUO_SWIPE_DOWN = "swipe_down"
    val DUO_GESTURES = setOf(DUO_TAP, DUO_DOUBLE_TAP, DUO_LONG_PRESS, DUO_SWIPE_DOWN)

    const val FEATURE_STATUS_BAR = "status_bar"
    const val FEATURE_HEADS_UP = "heads_up"
    const val FEATURE_SOUND_MODE = "sound_mode"
    const val FEATURE_BUBBLES = "bubbles"
    const val FEATURE_ADAPTIVE_CONTRAST = "adaptive_contrast"

    const val BACKDROP_UNKNOWN = 0
    const val BACKDROP_DARK = 1
    const val BACKDROP_LIGHT = 2

    const val BATTERY_NAME = "name"
    const val BATTERY_ADDRESS = "address"
    const val BATTERY_LEVEL = "level"
    const val BATTERY_LEFT = "left"
    const val BATTERY_RIGHT = "right"
    const val BATTERY_CASE = "case"

    const val MODE_NAME = "name"
    const val MODE_TYPE = "type"
    const val MODE_ICON = "icon"

    const val HOTSPOT_CLIENTS = "clients"
    const val HOTSPOT_BYTES = "bytes"

    val STATUS_BAR_FLAGS = setOf("system-icons", "clock", "notification-icons")

    // Settings Island reads that Essentials keeps outside the island_ prefix
    val SHARED_SETTING_KEYS = setOf(
        "app_haptics_enabled",
        "app_haptics_mode",
        "flashlight_fade_enabled",
        "freeze_selected_apps",
        "use_system_font",
        "airsync_connection_enabled",
        "show_bluetooth_devices",
        "battery_separate_channels",
        "battery_show_percentage",
        "battery_widget_max_devices",
        "marquee_speed",
        "use_blur",
        "use_ripple",
        "motion_blur",
        "motion_blur_scale",
        "seasonal_effects",
        "pitch_black_theme_enabled",
        "app_color_seed",
        "app_color_style",
        "app_color_variant",
        "ui_design",
        "swipe_tabs",
        "status_glance_calendar_timeframe",
        "status_glance_calendar_selected_calendars",
        "status_glance_calendar_show_all_day",
    )

    fun isIslandSetting(key: String): Boolean =
        key.startsWith("island_") || key.startsWith("duo_") || key.substringBefore('@') in SHARED_SETTING_KEYS
}
