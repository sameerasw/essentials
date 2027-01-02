/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Registries
 * File: FeatureRegistry.kt
 * Description: Central registry defining all app features, categories, permission requirements, and toggles.
 */

package com.sameerasw.essentials.domain.registry

import com.sameerasw.essentials.bridge.OverlaySwitch
import com.sameerasw.essentials.bridge.IslandAppFeature
import com.sameerasw.island.ui.features.display.ISLAND_BEHAVIOR_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_DURATION_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_BRIEF_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_INTERACTIONS_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_MEDIA_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_NOTIFICATIONS_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_NOTCH_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_PLACEMENT_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_STATUSBAR_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_SECONDARY_BUBBLES_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_SUB_PAGE_IDS
import com.sameerasw.island.ui.features.display.ISLAND_VISUALS_FEATURE_ID
import android.content.Context
import android.widget.Toast
import android.content.Intent
import android.os.Build
import com.sameerasw.essentials.EssentialsApp
import com.sameerasw.essentials.FeatureSettingsActivity
import com.sameerasw.essentials.BuildConfig
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.controller.CaffeinateController
import com.sameerasw.essentials.domain.model.Feature
import com.sameerasw.essentials.domain.model.SearchSetting
import com.sameerasw.essentials.domain.model.SystemShortcutsState
import com.sameerasw.essentials.liveupdates.LiveUpdatesNotifier
import com.sameerasw.essentials.ui.activities.PixelSearchbarSettingsActivity
import com.sameerasw.essentials.ui.activities.WatermarkActivity
import com.sameerasw.essentials.ui.features.consciousgate.CONSCIOUS_GATE_FEATURE_ID
import com.sameerasw.essentials.ui.features.system.BACK_GESTURE_FEATURE_ID
import com.sameerasw.essentials.utils.BiometricHelper
import com.sameerasw.essentials.utils.DeviceUtils
import com.sameerasw.essentials.utils.hardware.HilightLights
import com.sameerasw.essentials.utils.ShellUtils
import com.sameerasw.essentials.viewmodels.MainViewModel

object FeatureRegistry {
    fun getFilteredFeatures(
        context: Context,
        includeUnsupported: Boolean,
        includeLegacy: Boolean = true,
    ): List<Feature> {
        val featureMap = ALL_FEATURES.associateBy { it.id }
        val supportCache = mutableMapOf<String, Boolean>()

        fun isVisible(feature: Feature): Boolean {
            supportCache[feature.id]?.let { return it }

            val supported = includeUnsupported || feature.isDeviceSupported(context)
            val visible =
                supported &&
                    (includeLegacy || !feature.isLegacy) &&
                    (
                        feature.parentFeatureId?.let { parentId ->
                            featureMap[parentId]?.let { parent -> isVisible(parent) } ?: true
                        } ?: true
                    )

            supportCache[feature.id] = visible
            return visible
        }

        return ALL_FEATURES.filter { isVisible(it) }
    }

    fun getUnsupportedFeatures(context: Context): List<Feature> = ALL_FEATURES.filter { !it.isDeviceSupported(context) }

    val ALL_FEATURES =
        listOf(
            // Sound Group Children
            object : Feature(
                id = "Sound mode tile",
                title = R.string.feat_sound_modes_title, // Renamed
                iconRes = R.drawable.rounded_volume_up_24,
                category = R.string.cat_system,
                description = R.string.feat_sound_modes_desc,
                aboutDescription = R.string.about_desc_sound_mode_tile,
                permissionKeys = listOf("NOTIFICATION_POLICY"),
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.search_sound_mode_show_slider_title,
                            R.string.search_sound_mode_show_slider_desc,
                            "sound_mode_show_slider",
                        ),
                        SearchSetting(
                            R.string.search_sound_mode_behavior_title,
                            R.string.search_sound_mode_behavior_desc,
                            "sound_mode_cycle_behavior",
                        ),
                    ),
                showToggle = false,
                parentFeatureId = "Sound",
                animationRes = R.raw.sound_animation,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Call vibrations",
                title = R.string.feat_call_vibrations_title,
                iconRes = R.drawable.rounded_mobile_vibrate_24,
                category = R.string.cat_system,
                description = R.string.feat_call_vibrations_desc,
                aboutDescription = R.string.about_desc_call_vibrations,
                permissionKeys = listOf("READ_PHONE_STATE", "NOTIFICATION_LISTENER"),
                hasMoreSettings = false,
                parentFeatureId = "Sound",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isCallVibrationsEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isReadPhoneStateEnabled.value && viewModel.isNotificationListenerEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setCallVibrationsEnabled(enabled)

                override fun onClick(
                    context: Context,
                    viewModel: MainViewModel,
                ) {}
            },
            object : Feature(
                id = "Disable safe volume warning",
                title = R.string.feat_safe_volume_title,
                iconRes = R.drawable.rounded_sound_detection_loud_sound_24,
                category = R.string.cat_system,
                description = R.string.feat_safe_volume_desc,
                aboutDescription = R.string.about_desc_safe_volume,
                permissionKeys = listOf("WRITE_SECURE_SETTINGS"),
                hasMoreSettings = false,
                parentFeatureId = "Sound",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isAudioSafeVolumeDisabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isWriteSecureSettingsEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setAudioSafeVolumeDisabled(context, enabled)

                override fun onClick(
                    context: Context,
                    viewModel: MainViewModel,
                ) {}
            },
            object : Feature(
                id = "Sound",
                title = R.string.feat_sound_haptics_title,
                iconRes = R.drawable.rounded_mobile_sound_24,
                category = R.string.cat_system,
                description = R.string.feat_sound_haptics_desc,
                showToggle = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Security",
                title = R.string.feat_security_privacy_title,
                iconRes = R.drawable.rounded_security_24,
                category = R.string.cat_system,
                description = R.string.feat_security_privacy_desc,
                showToggle = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Notifications",
                title = R.string.feat_notifications_alerts_title,
                iconRes = R.drawable.rounded_notification_sound_24,
                category = R.string.cat_system,
                description = R.string.feat_notifications_alerts_desc,
                showToggle = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Input",
                title = R.string.feat_input_actions_title,
                iconRes = R.drawable.rounded_mobile_hand_24,
                category = R.string.cat_interaction,
                description = R.string.feat_input_actions_desc,
                showToggle = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Power and battery",
                title = R.string.feat_power_battery_title,
                iconRes = R.drawable.rounded_battery_charging_60_24,
                category = R.string.cat_system,
                description = R.string.feat_power_battery_desc,
                showToggle = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Widgets",
                title = R.string.feat_widgets_title,
                iconRes = R.drawable.rounded_widgets_24,
                category = R.string.cat_interface,
                description = R.string.feat_widgets_desc,
                showToggle = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Display",
                title = R.string.feat_display_visuals_title,
                iconRes = R.drawable.rounded_mobile_layout_24,
                category = R.string.cat_interface,
                description = R.string.feat_display_visuals_desc,
                showToggle = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Navigation",
                title = R.string.cat_navigation,
                iconRes = R.drawable.rounded_bottom_navigation_24,
                category = R.string.cat_interaction,
                description = R.string.feat_navigation_desc,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.feat_split_screen_gesture_title,
                            R.string.feat_split_screen_gesture_desc,
                            "split_screen_gesture_toggle",
                        ),
                    ),
                showToggle = false,
                parentFeatureId = "Input",
                animationRes = R.raw.navigation_animation,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = BACK_GESTURE_FEATURE_ID,
                contributors = listOf("jawzf"),
                title = R.string.feat_back_gesture_title,
                iconRes = R.drawable.rounded_arrow_back_24,
                category = R.string.cat_interface,
                description = R.string.feat_back_gesture_desc,
                aboutDescription = R.string.about_desc_back_gesture,
                permissionKeys = listOf("WRITE_SECURE_SETTINGS"),
                showToggle = false,
                parentFeatureId = "Navigation",
                isVisibleInMain = false,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.feat_back_gesture_left_title,
                            R.string.feat_back_gesture_width_desc,
                            "back_gesture_left_width",
                            R.array.keywords_back_gesture,
                        ),
                        SearchSetting(
                            R.string.feat_back_gesture_right_title,
                            R.string.feat_back_gesture_width_desc,
                            "back_gesture_right_width",
                            R.array.keywords_back_gesture,
                        ),
                        SearchSetting(
                            R.string.back_gesture_add_app,
                            R.string.back_gesture_add_app_desc,
                            "back_gesture_apps",
                            R.array.keywords_back_gesture,
                        ),
                    ),
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Essentials On Display",
                title = R.string.feat_essentials_on_display_title,
                iconRes = R.drawable.rounded_music_video_24,
                category = R.string.cat_interface,
                description = R.string.feat_essentials_on_display_desc,
                aboutDescription = R.string.about_desc_essentials_on_display,
                permissionKeys = listOf("ACCESSIBILITY", "NOTIFICATION_LISTENER"),
                hasMoreSettings = true,
                showToggle = true,
                isLegacy = true,
                parentFeatureId = "Display",
                animationRes = R.raw.aod_animation,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.ambientGlance.enabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isNotificationListenerEnabled.value && viewModel.isAccessibilityEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.ambientGlance.setEnabled(enabled)
            },
            object : Feature(
                id = "Always on Display",
                title = R.string.feat_always_on_display_title,
                iconRes = R.drawable.rounded_mobile_text_2_24,
                category = R.string.cat_interface,
                description = R.string.feat_always_on_display_desc,
                aboutDescription = R.string.about_desc_aod,
                permissionKeys = listOf("WRITE_SECURE_SETTINGS"),
                showToggle = true,
                parentFeatureId = "Display",
                animationRes = R.raw.aod_animation,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isAodEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isWriteSecureSettingsEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {
                    viewModel.setAodEnabled(enabled)
                }
            },
            object : Feature(
                id = "AOD wallpaper",
                title = R.string.feat_aod_wallpaper_title,
                iconRes = R.drawable.rounded_wallpaper_24,
                category = R.string.cat_interface,
                description = R.string.feat_aod_wallpaper_desc,
                aboutDescription = R.string.about_desc_aod_wallpaper,
                permissionKeys = listOf("ACCESSIBILITY", "STORAGE"),
                hasMoreSettings = true,
                showToggle = true,
                parentFeatureId = "Display",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isAodWallpaperEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isAccessibilityEnabled.value && viewModel.isStoragePermissionGranted.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {
                    viewModel.toggleAodWallpaperEnabled(enabled)
                    if (enabled) viewModel.loadCurrentWallpaperBitmap(context)
                }
            },
            object : Feature(
                id = "Text and animations",
                title = R.string.feat_text_animations_title,
                iconRes = R.drawable.rounded_mobile_text_24,
                category = R.string.cat_interface,
                description = R.string.feat_text_animations_desc,
                aboutDescription = R.string.about_desc_text_animations,
                permissionKeys = listOf("WRITE_SETTINGS", "WRITE_SECURE_SETTINGS"),
                showToggle = false,
                parentFeatureId = "Display",
                animationRes = R.raw.scale_animation,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Screen refresh rate",
                contributors = listOf("DDOneApps"),
                title = R.string.feat_screen_refresh_rate_title,
                iconRes = R.drawable.rounded_shutter_speed_24,
                category = R.string.cat_interface,
                description = R.string.feat_screen_refresh_rate_desc,
                aboutDescription = R.string.about_desc_screen_refresh_rate,
                permissionKeys = listOf("SHIZUKU"),
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.search_refresh_rate_mode_title,
                            R.string.search_refresh_rate_mode_desc,
                            "refresh_rate_mode",
                        ),
                        SearchSetting(
                            R.string.search_refresh_rate_fixed_title,
                            R.string.search_refresh_rate_fixed_desc,
                            "refresh_rate_fixed",
                        ),
                        SearchSetting(
                            R.string.search_refresh_rate_range_title,
                            R.string.search_refresh_rate_range_desc,
                            "refresh_rate_range",
                        ),
                        SearchSetting(
                            R.string.search_refresh_rate_reset_title,
                            R.string.search_refresh_rate_reset_desc,
                            "refresh_rate_reset",
                            R.array.keywords_restore_default,
                        ),
                    ),
                showToggle = false,
                parentFeatureId = "Display",
                animationRes = R.raw.refresh_animation,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}

                override fun isDeviceSupported(context: Context) = DeviceUtils.isGoogleDevice()
            },
            object : Feature(
                id = "Lock screen clock",
                title = R.string.feat_lock_screen_clock_title,
                iconRes = R.drawable.rounded_nest_clock_farsight_analog_24,
                category = R.string.cat_interface,
                description = R.string.feat_lock_screen_clock_desc,
                aboutDescription = R.string.about_desc_lock_screen_clock,
                permissionKeys = listOf("WRITE_SECURE_SETTINGS"),
                showToggle = false,
                parentFeatureId = "Display",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}

                override fun isDeviceSupported(context: Context) = DeviceUtils.isGoogleDevice()
            },
            object : Feature(
                id = "Networks",
                title = R.string.feat_networks_title,
                iconRes = R.drawable.rounded_cell_wifi_24,
                category = R.string.cat_connectivity,
                description = R.string.feat_networks_desc,
                aboutDescription = R.string.about_desc_networks,
                showToggle = false,
                hasMoreSettings = true,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Network download rate limit",
                title = R.string.feat_network_download_rate_limit_title,
                iconRes = R.drawable.rounded_cell_wifi_24,
                category = R.string.cat_connectivity,
                description = R.string.feat_network_download_rate_limit_desc,
                aboutDescription = R.string.about_desc_network_download_rate_limit,
                permissionKeys = listOf("WRITE_SECURE_SETTINGS"),
                parentFeatureId = "Networks",
                hasMoreSettings = false,
                showToggle = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.networkDownloadRateLimit.intValue != -1

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Mobile data always on",
                title = R.string.feat_mobile_data_always_on_title,
                iconRes = R.drawable.rounded_mobile_24,
                category = R.string.cat_connectivity,
                description = R.string.feat_mobile_data_always_on_desc,
                aboutDescription = R.string.about_desc_mobile_data_always_on,
                permissionKeys = listOf("WRITE_SECURE_SETTINGS"),
                parentFeatureId = "Networks",
                hasMoreSettings = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isMobileDataAlwaysOnEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setMobileDataAlwaysOnEnabled(enabled, context)
            },
            object : Feature(
                id = "Wireless display certification",
                title = R.string.feat_wireless_display_certification_title,
                iconRes = R.drawable.rounded_cast_24,
                category = R.string.cat_connectivity,
                description = R.string.feat_wireless_display_certification_desc,
                aboutDescription = R.string.about_desc_wireless_display_certification,
                permissionKeys = listOf("WRITE_SECURE_SETTINGS"),
                parentFeatureId = "Networks",
                hasMoreSettings = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isWirelessDisplayCertificationEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setWirelessDisplayCertificationEnabled(enabled, context)
            },
            object : Feature(
                id = "Stay on weak Wi-Fi",
                title = R.string.feat_stay_on_weak_wifi_title,
                iconRes = R.drawable.rounded_wifi_24,
                category = R.string.cat_connectivity,
                description = R.string.feat_stay_on_weak_wifi_desc,
                aboutDescription = R.string.about_desc_stay_on_weak_wifi,
                permissionKeys = listOf("SHIZUKU"),
                parentFeatureId = "Networks",
                hasMoreSettings = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isStayOnWeakWifiEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setStayOnWeakWifiEnabled(enabled)
            },
            object : Feature(
                id = "SIM names",
                title = R.string.feat_sim_names_title,
                iconRes = R.drawable.rounded_android_cell_dual_4_bar_24,
                category = R.string.cat_connectivity,
                description = R.string.feat_sim_names_desc,
                aboutDescription = R.string.about_desc_sim_names,
                permissionKeys = listOf("SHIZUKU", "READ_PHONE_STATE"),
                parentFeatureId = "Networks",
                hasMoreSettings = false,
                showToggle = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Watch",
                title = R.string.feat_watch_title,
                iconRes = R.drawable.rounded_watch_24,
                category = R.string.cat_tools,
                description = R.string.feat_watch_desc,
                aboutDescription = R.string.about_desc_watch,
                showToggle = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Screen off widget",
                title = R.string.feat_screen_off_widget_title,
                iconRes = R.drawable.rounded_widgets_24,
                category = R.string.cat_interface,
                description = R.string.feat_screen_off_widget_desc,
                aboutDescription = R.string.about_desc_screen_off_widget,
                permissionKeys = listOf("ACCESSIBILITY"),
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.search_haptic_title,
                            R.string.search_haptic_desc,
                            "haptic_picker",
                            R.array.keywords_haptic,
                        ),
                    ),
                showToggle = false,
                parentFeatureId = "Widgets",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Pixel Searchbar",
                title = R.string.feat_pixel_searchbar_title,
                iconRes = R.drawable.rounded_search_24,
                category = R.string.cat_interface,
                description = R.string.feat_pixel_searchbar_desc,
                aboutDescription = R.string.about_desc_pixel_searchbar,
                permissionKeys = listOf("WRITE_SECURE_SETTINGS"),
                showToggle = true,
                hasMoreSettings = true,
                isBeta = true,
                parentFeatureId = "Widgets",
                animationRes = R.raw.searchbar_motion,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isPixelSearchbarEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isWriteSecureSettingsEnabled.value ||
                    viewModel.isShizukuPermissionGranted.value ||
                    viewModel.isRootPermissionGranted.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {
                    viewModel.setPixelSearchbarEnabled(enabled, context)
                }

                override fun onClick(
                    context: Context,
                    viewModel: MainViewModel,
                ) {
                    context.startActivity(Intent(context, PixelSearchbarSettingsActivity::class.java))
                }

                override fun isDeviceSupported(context: Context) = DeviceUtils.isGoogleDevice()
            },
            object : Feature(
                id = "Statusbar icons",
                title = R.string.feat_statusbar_icons_title,
                iconRes = R.drawable.rounded_signal_cellular_alt_24, // Use requested icon
                category = R.string.cat_system,
                description = R.string.feat_statusbar_icons_desc,
                aboutDescription = R.string.about_desc_statusbar_icons,
                permissionKeys = listOf("WRITE_SECURE_SETTINGS", "WRITE_SETTINGS"),
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.search_smart_wifi_title,
                            R.string.search_smart_wifi_desc,
                            "smart_wifi",
                            R.array.keywords_network_visibility,
                        ),
                        SearchSetting(
                            R.string.search_smart_data_title,
                            R.string.search_smart_data_desc,
                            "smart_data",
                            R.array.keywords_network_visibility,
                        ),
                        SearchSetting(
                            R.string.search_reset_icons_title,
                            R.string.search_reset_icons_desc,
                            "reset_icons",
                            R.array.keywords_restore_default,
                        ),
                        SearchSetting(
                            R.string.search_clock_seconds_title,
                            R.string.search_clock_seconds_desc,
                            "clock_seconds",
                        ),
                        SearchSetting(
                            R.string.search_battery_percentage_title,
                            R.string.search_battery_percentage_desc,
                            "battery_percentage",
                        ),
                        SearchSetting(
                            R.string.search_privacy_chip_title,
                            R.string.search_privacy_chip_desc,
                            "privacy_chip",
                        ),
                    ),
                showToggle = true,
                parentFeatureId = "Display",
                animationRes = R.raw.status_animation,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isStatusBarIconControlEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isWriteSecureSettingsEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setStatusBarIconControlEnabled(enabled, context)
            },
            object : Feature(
                id = "Status glance",
                title = R.string.feat_status_glance_title,
                iconRes = R.drawable.rounded_ad_units_24,
                category = R.string.cat_interface,
                description = R.string.feat_status_glance_desc,
                aboutDescription = R.string.about_desc_status_glance,
                permissionKeys = listOf("ACCESSIBILITY"),
                hasMoreSettings = true,
                showToggle = true,
                isLegacy = true,
                parentFeatureId = "Display",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isStatusGlanceEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isAccessibilityEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setStatusGlanceEnabled(enabled)
            },
            object : Feature(
                id = "Duo",
                title = R.string.duo_title,
                iconRes = R.drawable.rounded_motion_play_24,
                category = R.string.cat_interface,
                description = R.string.duo_desc,
                aboutDescription = R.string.about_desc_duo,
                permissionKeys = listOf("ACCESSIBILITY"),
                hasMoreSettings = true,
                showToggle = true,
                parentFeatureId = "Display",
                animationRes = R.raw.duo_motion,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isDuoEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isAccessibilityEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setDuoEnabled(enabled)
            },
            object : Feature(
                id = "Island",
                title = R.string.island_title,
                iconRes = R.drawable.rounded_upcoming_24,
                category = R.string.cat_interface,
                description = R.string.island_desc,
                aboutDescription = R.string.about_desc_island,
                permissionKeys = listOf("ACCESSIBILITY", "NOTIFICATION_LISTENER"),
                hasMoreSettings = true,
                showToggle = true,
                animationRes = R.raw.island_motion,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.island_show_time_title,
                            R.string.island_show_time_title,
                            "island_show_time_battery",
                        ),
                        SearchSetting(
                            R.string.island_time_tap_opens_clock_title,
                            R.string.island_show_time_title,
                            "island_show_time_battery",
                        ),
                        SearchSetting(
                            R.string.island_show_battery_title,
                            R.string.island_battery_style_title,
                            "island_show_battery",
                            R.array.keywords_battery,
                        ),
                        SearchSetting(
                            R.string.island_show_timers_title,
                            R.string.island_stopwatch_default,
                            "island_show_timers",
                        ),
                        SearchSetting(
                            R.string.island_show_navigation_title,
                            R.string.island_navigation_desc,
                            "island_show_navigation",
                        ),
                        SearchSetting(
                            R.string.island_show_hotspot_title,
                            R.string.island_hotspot_desc,
                            "island_show_hotspot",
                        ),
                        SearchSetting(
                            R.string.island_show_device_state_title,
                            R.string.island_device_state_desc,
                            "island_show_device_state",
                        ),
                        SearchSetting(
                            R.string.island_show_starlink_title,
                            R.string.island_starlink_desc,
                            "island_show_starlink",
                        ),
                        SearchSetting(
                            R.string.feat_caffeinate_title,
                            R.string.caffeinate_notification_desc,
                            "island_show_caffeinate",
                        ),
                        SearchSetting(
                            R.string.feat_location_reached_title,
                            R.string.island_travel_pause,
                            "island_show_travel",
                        ),
                        SearchSetting(
                            R.string.island_show_alarm_title,
                            R.string.island_alarm_window_title,
                            "island_show_alarm",
                        ),
                        SearchSetting(
                            R.string.island_alarm_show_remaining_title,
                            R.string.island_show_alarm_title,
                            "island_show_alarm",
                        ),
                        SearchSetting(
                            R.string.island_show_sound_mode_title,
                            R.string.island_sound_mode_vibrate,
                            "island_show_sound_mode",
                        ),
                        SearchSetting(
                            R.string.island_live_updates_title,
                            R.string.island_notif_keep_progress_desc,
                            "island_notif_keep_progress",
                        ),
                        SearchSetting(
                            R.string.island_brief_title,
                            R.string.island_brief_desc,
                            "island_brief_enabled",
                        ),
                        SearchSetting(
                            R.string.island_show_devices_title,
                            R.string.island_devices_connected,
                            "island_show_devices",
                        ),
                        SearchSetting(
                            R.string.island_show_network_title,
                            R.string.island_network_connected_to,
                            "island_show_network",
                        ),
                        SearchSetting(
                            R.string.island_section_notifications,
                            R.string.island_notification_options_title,
                            "island_show_notifications",
                        ),
                        SearchSetting(
                            R.string.island_notif_hub_title,
                            R.string.island_notification_options_title,
                            "island_notif_hub",
                        ),
                        SearchSetting(
                            R.string.island_notif_themed_bubble_title,
                            R.string.island_notif_hub_title,
                            "island_notif_hub",
                        ),
                        SearchSetting(
                            R.string.island_notif_force_dismiss_on_open,
                            R.string.island_notif_hub_title,
                            "island_notif_hub",
                        ),
                        SearchSetting(
                            R.string.island_show_calls_title,
                            R.string.island_call_incoming,
                            "island_show_calls",
                        ),
                        SearchSetting(
                            R.string.island_show_on_update_title,
                            R.string.island_providers_title,
                            "island_provider_show_on_update",
                        ),
                    ),
                parentFeatureId = "Display",
                contributors = listOf("Slayemus"),
                creditsLabel = R.string.label_feature_designed_by,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isIslandEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isAccessibilityEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setIslandEnabled(enabled)
            },
            object : Feature(
                id = ISLAND_STATUSBAR_FEATURE_ID,
                title = R.string.island_section_custom_statusbar,
                iconRes = R.drawable.rounded_signal_cellular_alt_24,
                category = R.string.cat_interface,
                description = R.string.island_section_custom_statusbar,
                showToggle = false,
                parentFeatureId = "Island",
                isVisibleInMain = false,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.island_replicate_statusbar_title,
                            R.string.island_section_custom_statusbar,
                            "island_statusbar_replicate",
                        ),
                        SearchSetting(
                            R.string.island_replicate_time_placement_title,
                            R.string.island_section_custom_statusbar,
                            "island_statusbar_replicate_time_side",
                        ),
                        SearchSetting(
                            R.string.island_replicate_theme_title,
                            R.string.island_section_custom_statusbar,
                            "island_statusbar_replicate_theme",
                        ),
                        SearchSetting(
                            R.string.island_replicate_items_title,
                            R.string.island_section_custom_statusbar,
                            "island_statusbar_replicate_items",
                        ),
                        SearchSetting(
                            R.string.island_replicate_push_ends_title,
                            R.string.island_section_custom_statusbar,
                            "island_statusbar_replicate_push_ends",
                        ),
                    ),
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = ISLAND_PLACEMENT_FEATURE_ID,
                title = R.string.island_section_placement,
                iconRes = R.drawable.rounded_center_focus_strong_24,
                category = R.string.cat_interface,
                description = R.string.island_section_placement,
                showToggle = false,
                parentFeatureId = "Island",
                isVisibleInMain = false,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.island_max_width_title,
                            R.string.island_max_width_desc,
                            "island_max_width",
                        ),
                        SearchSetting(
                            R.string.island_peek_width_title,
                            R.string.island_section_placement,
                            "island_peek_width",
                        ),
                        SearchSetting(
                            R.string.island_camera_position_title,
                            R.string.island_camera_position_center,
                            "island_camera_position",
                        ),
                        SearchSetting(
                            R.string.island_statusbar_aware_width_title,
                            R.string.island_section_placement,
                            "island_statusbar_aware_width",
                        ),
                        SearchSetting(
                            R.string.island_expanded_scale_title,
                            R.string.island_expanded_scale_desc,
                            "island_expanded_scale",
                        ),
                        SearchSetting(
                            R.string.island_carousel_scale_title,
                            R.string.island_carousel_scale_title,
                            "island_carousel_scale",
                        ),
                    ),
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = ISLAND_SECONDARY_BUBBLES_FEATURE_ID,
                title = R.string.island_secondary_bubble_title,
                iconRes = R.drawable.rounded_bubble_24,
                category = R.string.cat_interface,
                description = R.string.island_secondary_bubble_title,
                showToggle = false,
                parentFeatureId = "Island",
                isVisibleInMain = false,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.island_secondary_bubble_title,
                            R.string.island_secondary_bubble_title,
                            "island_secondary_bubble",
                        ),
                        SearchSetting(
                            R.string.island_secondary_bubble_side_title,
                            R.string.island_secondary_bubble_title,
                            "island_secondary_bubble_side",
                        ),
                        SearchSetting(
                            R.string.island_secondary_bubbles_count_title,
                            R.string.island_secondary_bubble_title,
                            "island_secondary_bubbles_count",
                        ),
                        SearchSetting(
                            R.string.island_move_live_activities_search_title,
                            R.string.island_secondary_bubble_title,
                            "island_move_live_activities",
                        ),
                    ),
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = ISLAND_NOTCH_FEATURE_ID,
                title = R.string.island_section_notch,
                iconRes = R.drawable.rounded_arrow_drop_down_24,
                category = R.string.cat_interface,
                description = R.string.island_section_notch,
                showToggle = false,
                parentFeatureId = "Island",
                isVisibleInMain = false,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.island_bond_edge_title,
                            R.string.island_section_notch,
                            "island_bond_edge",
                        ),
                        SearchSetting(
                            R.string.island_bond_scale_title,
                            R.string.island_section_notch,
                            "island_bond_scale",
                        ),
                        SearchSetting(
                            R.string.island_always_bond_title,
                            R.string.island_section_notch,
                            "island_always_bond",
                        ),
                    ),
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = ISLAND_VISUALS_FEATURE_ID,
                title = R.string.island_section_visuals,
                iconRes = R.drawable.rounded_palette_24,
                category = R.string.cat_interface,
                description = R.string.island_section_visuals,
                showToggle = false,
                parentFeatureId = "Island",
                isVisibleInMain = false,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.island_balance_compact_title,
                            R.string.island_section_visuals,
                            "island_balance_compact",
                        ),
                        SearchSetting(
                            R.string.island_persistent_order_title,
                            R.string.island_section_visuals,
                            "island_persistent_order",
                        ),
                        SearchSetting(
                            R.string.label_motion_blur,
                            R.string.island_section_visuals,
                            "island_motion_blur",
                        ),
                    ),
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = ISLAND_DURATION_FEATURE_ID,
                title = R.string.island_section_duration,
                iconRes = R.drawable.rounded_timer_24,
                category = R.string.cat_interface,
                description = R.string.island_section_duration,
                showToggle = false,
                parentFeatureId = "Island",
                isVisibleInMain = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = ISLAND_BEHAVIOR_FEATURE_ID,
                title = R.string.island_section_behavior,
                iconRes = R.drawable.rounded_settings_motion_mode_24,
                category = R.string.cat_interface,
                description = R.string.island_section_behavior,
                showToggle = false,
                parentFeatureId = "Island",
                isVisibleInMain = false,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.island_notif_condensed_info_title,
                            R.string.island_notif_peek_style_search_desc,
                            "island_notif_peek_style",
                        ),
                        SearchSetting(
                            R.string.island_inline_peek_title,
                            R.string.island_inline_peek_info,
                            "island_inline_peek",
                        ),
                        SearchSetting(
                            R.string.island_suppress_system_heads_up_title,
                            R.string.island_suppress_system_heads_up_desc,
                            "island_suppress_system_heads_up",
                        ),
                        SearchSetting(
                            R.string.island_swipe_switch_bubbles_title,
                            R.string.island_secondary_bubble_title,
                            "island_swipe_switch_bubbles",
                        ),
                    ),
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = ISLAND_INTERACTIONS_FEATURE_ID,
                title = R.string.island_section_interactions,
                iconRes = R.drawable.rounded_touch_app_24,
                category = R.string.cat_interface,
                description = R.string.island_section_interactions,
                showToggle = false,
                parentFeatureId = "Island",
                isVisibleInMain = false,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.island_dismissible_title,
                            R.string.island_section_interactions,
                            "island_dismissible",
                        ),
                        SearchSetting(
                            R.string.island_dismiss_direction_title,
                            R.string.island_section_interactions,
                            "island_dismiss_direction",
                        ),
                        SearchSetting(
                            R.string.island_tap_to_open_expanded_title,
                            R.string.island_section_interactions,
                            "island_tap_to_open_expanded",
                        ),
                        SearchSetting(
                            R.string.island_dismiss_on_outside_title,
                            R.string.island_section_interactions,
                            "island_dismiss_on_outside",
                        ),
                        SearchSetting(
                            R.string.island_gesture_hints_title,
                            R.string.island_section_interactions,
                            "island_gesture_hints",
                        ),
                    ),
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = ISLAND_BRIEF_FEATURE_ID,
                title = R.string.island_brief_title,
                iconRes = R.drawable.rounded_grid_view_24,
                category = R.string.cat_interface,
                description = R.string.island_brief_desc,
                showToggle = false,
                parentFeatureId = "Island",
                isVisibleInMain = false,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.island_brief_app_search_title,
                            R.string.island_brief_options_title,
                            "island_brief_app_search",
                        ),
                        SearchSetting(
                            R.string.island_brief_sections_title,
                            R.string.island_brief_options_title,
                            "island_brief_section_order",
                        ),
                    ),
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = ISLAND_MEDIA_FEATURE_ID,
                title = R.string.duo_show_media_title,
                iconRes = R.drawable.rounded_motion_play_24,
                category = R.string.cat_interface,
                description = R.string.duo_show_media_title,
                showToggle = false,
                parentFeatureId = "Island",
                isVisibleInMain = false,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.island_media_player_style_title,
                            R.string.duo_show_media_title,
                            "island_media_player_style",
                        ),
                        SearchSetting(
                            R.string.island_media_peek_song_change_title,
                            R.string.duo_show_media_title,
                            "island_media_peek_song_change",
                        ),
                        SearchSetting(
                            R.string.island_media_keep_when_paused_title,
                            R.string.duo_show_media_title,
                            "island_media_keep_when_paused",
                        ),
                        SearchSetting(
                            R.string.island_media_use_art_color_title,
                            R.string.duo_show_media_title,
                            "island_media_use_art_color",
                        ),
                        SearchSetting(
                            R.string.island_media_keep_expanded_title,
                            R.string.duo_show_media_title,
                            "island_media_keep_expanded",
                        ),
                        SearchSetting(
                            R.string.island_media_show_previous_title,
                            R.string.duo_show_media_title,
                            "island_media_show_previous",
                        ),
                        SearchSetting(
                            R.string.island_media_show_like_title,
                            R.string.duo_show_media_title,
                            "island_media_show_like",
                        ),
                        SearchSetting(
                            R.string.island_media_button_shuffle_title,
                            R.string.duo_show_media_title,
                            "island_media_button_shuffle",
                        ),
                        SearchSetting(
                            R.string.island_media_button_repeat_title,
                            R.string.duo_show_media_title,
                            "island_media_button_repeat",
                        ),
                        SearchSetting(
                            R.string.island_media_button_dislike_title,
                            R.string.duo_show_media_title,
                            "island_media_button_dislike",
                        ),
                        SearchSetting(
                            R.string.island_media_button_playlist_title,
                            R.string.duo_show_media_title,
                            "island_media_button_playlist",
                        ),
                        SearchSetting(
                            R.string.island_media_button_radio_title,
                            R.string.duo_show_media_title,
                            "island_media_button_radio",
                        ),
                        SearchSetting(
                            R.string.island_media_show_other_actions_title,
                            R.string.duo_show_media_title,
                            "island_media_show_other_actions",
                        ),
                    ),
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = ISLAND_NOTIFICATIONS_FEATURE_ID,
                title = R.string.island_section_notifications,
                iconRes = R.drawable.rounded_notifications_unread_24,
                category = R.string.cat_interface,
                description = R.string.island_notification_options_title,
                showToggle = false,
                parentFeatureId = "Island",
                isVisibleInMain = false,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.island_notif_filter_apps_title,
                            R.string.action_select_apps,
                            "island_notif_filter_apps",
                        ),
                        SearchSetting(
                            R.string.island_notif_skip_silent_title,
                            R.string.island_notif_skip_silent_desc,
                            "island_notif_skip_silent",
                        ),
                        SearchSetting(
                            R.string.island_notif_show_time_title,
                            R.string.island_notif_show_time_title,
                            "island_notif_show_time",
                        ),
                        SearchSetting(
                            R.string.island_notif_follow_dnd_title,
                            R.string.island_notif_follow_dnd_desc,
                            "island_notif_follow_dnd",
                        ),
                        SearchSetting(
                            R.string.island_notif_expand_apps_title,
                            R.string.island_notif_section_heads_up,
                            "island_notif_expand_apps",
                        ),
                        SearchSetting(
                            R.string.island_notif_queue_title,
                            R.string.island_notif_queue_desc,
                            "island_notif_queue",
                        ),
                        SearchSetting(
                            R.string.island_catch_up_title,
                            R.string.island_catch_up_desc,
                            "island_catch_up",
                        ),
                        SearchSetting(
                            R.string.island_otp_enabled_title,
                            R.string.island_otp_enabled_desc,
                            "island_otp_enabled",
                        ),
                        SearchSetting(
                            R.string.island_otp_tap_to_copy_title,
                            R.string.island_otp_tap_to_copy_desc,
                            "island_otp_tap_to_copy",
                        ),
                        SearchSetting(
                            R.string.island_otp_dismiss_after_copy_title,
                            R.string.island_otp_section,
                            "island_otp_dismiss_after_copy",
                        ),
                        SearchSetting(
                            R.string.island_otp_timeout_title,
                            R.string.island_otp_section,
                            "island_otp_timeout_ms",
                        ),
                        SearchSetting(
                            R.string.island_otp_bypass_filter_title,
                            R.string.island_otp_bypass_filter_desc,
                            "island_otp_bypass_filter",
                        ),
                    ),
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isIslandEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Maps power saving mode",
                title = R.string.feat_maps_power_saving_title,
                iconRes = R.drawable.rounded_navigation_24,
                category = R.string.cat_interface,
                description = R.string.feat_maps_power_saving_desc,
                aboutDescription = R.string.about_desc_maps_power_saving,
                parentFeatureId = "Display",
                isVisibleInMain = false,
                hasMoreSettings = false,
            ) {
                override val permissionKeys: List<String>
                    get() =
                        if (ShellUtils.isRootEnabled(EssentialsApp.context)) {
                            listOf(
                                "ROOT",
                                "NOTIFICATION_LISTENER",
                            )
                        } else {
                            listOf("SHIZUKU", "NOTIFICATION_LISTENER")
                        }

                override fun isEnabled(viewModel: MainViewModel) = viewModel.isMapsPowerSavingEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = ShellUtils.hasPermission(context) && viewModel.isNotificationListenerEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setMapsPowerSavingEnabled(enabled, context)

                override fun onClick(
                    context: Context,
                    viewModel: MainViewModel,
                ) {}
            },
            object : Feature(
                id = "Caffeinate",
                title = R.string.feat_caffeinate_title,
                iconRes = R.drawable.rounded_coffee_24,
                category = R.string.cat_tools,
                description = R.string.feat_caffeinate_desc,
                aboutDescription = R.string.about_desc_caffeinate,
                permissionKeys = listOf("POST_NOTIFICATIONS", "WRITE_SETTINGS"),
                searchableSettings =
                    listOf(
                        SearchSetting(
                            title = R.string.search_caffeinate_abort_screen_off_title,
                            description = R.string.search_caffeinate_abort_screen_off_desc,
                            targetSettingHighlightKey = "abort_screen_off",
                        ),
                    ),
                showToggle = true,
                parentFeatureId = "Display",
                animationRes = R.raw.caffeinate_animation,
            ) {
                override fun isEnabled(viewModel: MainViewModel) =
                    viewModel.isCaffeinateActive.value ||
                        CaffeinateController.isActive.value ||
                        CaffeinateController.isStarting.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {
                    if (enabled) {
                        viewModel.startCaffeinate(context)
                    } else {
                        viewModel.stopCaffeinate(
                            context,
                        )
                    }
                }
            },
            object : Feature(
                id = "Notification lighting",
                title = R.string.feat_notification_lighting_title,
                iconRes = R.drawable.rounded_magnify_fullscreen_24,
                category = R.string.cat_interface,
                description = R.string.feat_notification_lighting_desc,
                permissionKeys = listOf("DRAW_OVERLAYS", "ACCESSIBILITY", "NOTIFICATION_LISTENER"),
                aboutDescription = R.string.about_desc_notification_lighting,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.search_lighting_style_title,
                            R.string.search_lighting_style_desc,
                            "style",
                            R.array.keywords_visual_style,
                        ),
                        SearchSetting(
                            R.string.search_corner_radius_title,
                            R.string.search_corner_radius_desc,
                            "corner_radius",
                            R.array.keywords_round_shape,
                        ),
                        SearchSetting(
                            R.string.search_skip_silent_title,
                            R.string.search_skip_silent_desc,
                            "skip_silent_notifications",
                            R.array.keywords_quiet_filter,
                        ),
                    ),
                showToggle = true,
                parentFeatureId = "Notifications",
                animationRes = R.raw.lighting_animation,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isNotificationLightingEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isOverlayPermissionGranted.value &&
                    viewModel.isNotificationLightingAccessibilityEnabled.value &&
                    viewModel.isNotificationListenerEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setNotificationLightingEnabled(enabled, context)
            },
            object : Feature(
                id = LiveUpdatesNotifier.FEATURE_ID,
                title = R.string.island_live_updates_title,
                iconRes = R.drawable.rounded_downloading_24,
                category = R.string.cat_system,
                description = R.string.feat_live_updates_desc,
                isBeta = true,
                animationRes = R.raw.live_updates_motion,
                permissionKeys = listOf("NOTIFICATION_LISTENER", "POST_NOTIFICATIONS"),
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.live_updates_enable_title,
                            R.string.feat_live_updates_desc,
                            SettingsRepository.KEY_LIVE_UPDATES_ENABLED,
                        ),
                    ),
                showToggle = true,
                parentFeatureId = "Notifications",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isLiveUpdatesEnabled.value

                override fun isDeviceSupported(context: Context) = LiveUpdatesNotifier.isSupported()

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isNotificationListenerEnabled.value && viewModel.isPostNotificationsEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setLiveUpdatesEnabled(enabled)
            },
            object : Feature(
                id = "Media chip",
                title = R.string.feat_media_chip_title,
                iconRes = R.drawable.rounded_music_note_24,
                category = R.string.cat_system,
                description = R.string.feat_media_chip_desc,
                aboutDescription = R.string.about_desc_media_chip,
                isBeta = true,
                permissionKeys = listOf("SHIZUKU", "NOTIFICATION_LISTENER"),
                showToggle = true,
                parentFeatureId = "Notifications",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isMediaChipEnabled.value

                override fun isDeviceSupported(context: Context) = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isShizukuPermissionGranted.value && viewModel.isNotificationListenerEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setMediaChipEnabled(enabled)
            },
            object : Feature(
                id = "Hilight",
                contributors = listOf("jawzf"),
                title = R.string.feat_hilight_title,
                iconRes = R.drawable.rounded_auto_awesome_24,
                category = R.string.cat_interface,
                description = R.string.feat_hilight_desc,
                permissionKeys = listOf("SHIZUKU", "NOTIFICATION_LISTENER"),
                aboutDescription = R.string.about_desc_hilight,
                parentFeatureId = "Notifications",
                showToggle = false,
                animationRes = R.raw.flash_animation,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun isDeviceSupported(context: Context) = DeviceUtils.isHilightDevice()

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Hilight notifications",
                contributors = listOf("jawzf"),
                title = R.string.feat_hilight_notifications_title,
                iconRes = R.drawable.rounded_notifications_unread_24,
                category = R.string.cat_interface,
                description = R.string.hilight_notifications_desc,
                permissionKeys = listOf("SHIZUKU", "NOTIFICATION_LISTENER"),
                aboutDescription = R.string.about_desc_hilight,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.search_hilight_notifications_title,
                            R.string.search_hilight_notifications_desc,
                            "hilight_notifications",
                        ),
                    ),
                parentFeatureId = "Hilight",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isHilightNotificationsEnabled.value

                override fun isDeviceSupported(context: Context) = DeviceUtils.isHilightDevice()

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = DeviceUtils.isHilightDevice() &&
                    HilightLights.isModeSupported(context) &&
                    viewModel.isShizukuPermissionGranted.value &&
                    viewModel.isNotificationListenerEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setHilightNotificationsEnabled(enabled)
            },
            object : Feature(
                id = "Hilight live progress",
                contributors = listOf("jawzf"),
                title = R.string.hilight_progress_title,
                iconRes = R.drawable.rounded_downloading_24,
                category = R.string.cat_interface,
                description = R.string.feat_hilight_progress_desc,
                permissionKeys = listOf("SHIZUKU", "NOTIFICATION_LISTENER"),
                aboutDescription = R.string.about_desc_hilight_progress,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.search_hilight_progress_title,
                            R.string.search_hilight_progress_desc,
                            "hilight_progress",
                        ),
                    ),
                parentFeatureId = "Hilight",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isHilightProgressEnabled.value

                override fun isDeviceSupported(context: Context) = DeviceUtils.isHilightDevice()

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = DeviceUtils.isHilightDevice() &&
                    HilightLights.isModeSupported(context) &&
                    viewModel.isShizukuPermissionGranted.value &&
                    viewModel.isNotificationListenerEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setHilightProgressEnabled(enabled)
            },
            object : Feature(
                id = "Flashlight pulse",
                title = R.string.flashlight_pulse_title,
                iconRes = R.drawable.rounded_flashlight_on_24,
                category = R.string.cat_system,
                description = R.string.feat_flashlight_pulse_desc,
                aboutDescription = R.string.about_desc_flashlight_pulse,
                permissionKeys = listOf("NOTIFICATION_LISTENER"),
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.search_flashlight_pulse_title,
                            R.string.search_flashlight_pulse_desc,
                            "flashlight_pulse",
                            R.array.keywords_flashlight_pulse,
                        ),
                        SearchSetting(
                            R.string.search_only_facing_down_title,
                            R.string.search_only_facing_down_desc,
                            "flashlight_pulse_facedown",
                            R.array.keywords_proximity_sensor,
                        ),
                    ),
                showToggle = true,
                parentFeatureId = "Notifications",
                animationRes = R.raw.flash_animation,
            ) {
                override fun isDeviceSupported(context: Context) = !DeviceUtils.isTorchRestrictedDevice()

                override fun isEnabled(viewModel: MainViewModel) = viewModel.isFlashlightPulseEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isNotificationListenerEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setFlashlightPulseEnabled(enabled, context)
            },
            object : Feature(
                id = "Activity launcher",
                contributors = listOf("jawzf"),
                title = R.string.feat_activity_launcher_title,
                iconRes = R.drawable.rounded_app_registration_24,
                category = R.string.cat_interaction,
                description = R.string.feat_activity_launcher_desc,
                aboutDescription = R.string.about_desc_activity_launcher,
                showToggle = false,
                parentFeatureId = "Input",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = false

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Link actions",
                title = R.string.feat_link_actions_title,
                iconRes = R.drawable.rounded_link_24,
                category = R.string.cat_interaction,
                description = R.string.feat_link_actions_desc,
                aboutDescription = R.string.about_desc_link_actions,
                showToggle = false,
                parentFeatureId = "Input",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = false

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Link shorteners",
                title = R.string.feat_link_shorteners_title,
                iconRes = R.drawable.rounded_smart_button_24,
                category = R.string.cat_interaction,
                description = R.string.feat_link_shorteners_desc,
                aboutDescription = R.string.about_desc_link_shorteners,
                showToggle = false,
                parentFeatureId = "Input",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = false

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}

                override fun onClick(
                    context: Context,
                    viewModel: MainViewModel,
                ) {
                    context.startActivity(
                        Intent(context, com.sameerasw.essentials.ui.activities.LinkShortenerSheetActivity::class.java),
                    )
                }
            },
            object : Feature(
                id = "Power and Battery",
                title = R.string.feat_power_saving_title,
                iconRes = R.drawable.rounded_battery_charging_60_24,
                category = R.string.cat_system,
                description = R.string.feat_power_saving_desc,
                aboutDescription = R.string.about_desc_power_battery,
                parentFeatureId = "Power and battery",
                showToggle = false,
                hasMoreSettings = true,
                permissionKeys = listOf("WRITE_SECURE_SETTINGS"),
                animationRes = R.raw.battery_motion,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}

                override fun onClick(
                    context: Context,
                    viewModel: MainViewModel,
                ) {
                    val intent =
                        Intent(
                            context,
                            com.sameerasw.essentials.FeatureSettingsActivity::class.java,
                        ).apply {
                            putExtra("feature", "Power and Battery")
                        }
                    context.startActivity(intent)
                }
            },
            object : Feature(
                id = "Flashlight",
                title = R.string.feat_flashlight_title,
                iconRes = R.drawable.rounded_flashlight_on_24,
                category = R.string.cat_interaction,
                description = R.string.feat_flashlight_desc,
                aboutDescription = R.string.about_desc_flashlight,
                parentFeatureId = "Input",
                showToggle = false,
                hasMoreSettings = true,
                animationRes = R.raw.flash_animation,
            ) {
                override fun isDeviceSupported(context: Context) = !DeviceUtils.isTorchRestrictedDevice()

                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}

                override fun onClick(
                    context: Context,
                    viewModel: MainViewModel,
                ) {
                    val intent =
                        Intent(
                            context,
                            com.sameerasw.essentials.FeatureSettingsActivity::class.java,
                        ).apply {
                            putExtra("feature", "Flashlight")
                        }
                    context.startActivity(intent)
                }
            },
            object : Feature(
                id = "Standby apps",
                title = R.string.feat_standby_apps_title,
                iconRes = R.drawable.rounded_app_registration_24,
                category = R.string.cat_system,
                description = R.string.feat_standby_apps_desc,
                aboutDescription = R.string.about_desc_standby_apps,
                permissionKeys = listOf("SHIZUKU"),
                parentFeatureId = "Power and battery",
                showToggle = false,
                hasMoreSettings = true,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Snooze system notifications",
                title = R.string.feat_snooze_notifications_title,
                iconRes = R.drawable.rounded_snooze_24,
                category = R.string.cat_interface,
                description = R.string.feat_snooze_notifications_desc,
                aboutDescription = R.string.about_desc_snooze_notifications,
                permissionKeys = listOf("NOTIFICATION_LISTENER"),
                showToggle = true,
                searchableSettings = emptyList(),
                parentFeatureId = "Notifications",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isSnoozeHeadsUpEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isNotificationListenerEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setSnoozeHeadsUpEnabled(
                    enabled,
                    context = context,
                )
            },
            object : Feature(
                id = "Notification snoozing",
                title = R.string.feat_notification_snoozing_title,
                iconRes = R.drawable.rounded_notifications_paused_24,
                category = R.string.cat_interface,
                description = R.string.feat_notification_snoozing_desc,
                aboutDescription = R.string.about_desc_notification_snoozing,
                permissionKeys = listOf("WRITE_SECURE_SETTINGS"),
                showToggle = true,
                hasMoreSettings = true,
                parentFeatureId = "Notifications",
                animationRes = R.raw.snooze_motion,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isShowNotificationSnoozeEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isWriteSecureSettingsEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setShowNotificationSnoozeEnabled(context, enabled)

                override fun onClick(
                    context: Context,
                    viewModel: MainViewModel,
                ) {
                    val intent =
                        Intent(
                            context,
                            com.sameerasw.essentials.FeatureSettingsActivity::class.java,
                        ).apply {
                            putExtra("feature", "Notification snoozing")
                        }
                    context.startActivity(intent)
                }
            },
            object : Feature(
                id = "Quick settings tiles",
                title = R.string.feat_qs_tiles_title,
                iconRes = R.drawable.rounded_tile_small_24,
                category = R.string.cat_system,
                description = R.string.feat_qs_tiles_desc,
                aboutDescription = R.string.about_desc_quick_settings_tiles,
                permissionKeys = listOf("WRITE_SETTINGS"),
                showToggle = false,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.qs_secure_sensitive_tiles_title,
                            R.string.qs_secure_sensitive_tiles_desc,
                            "Secure sensitive tiles",
                            R.array.keywords_privacy,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.search_qs_blur_title,
                            R.string.search_qs_blur_desc,
                            "UI Blur",
                            R.array.keywords_blur_glass,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.search_qs_bubbles_title,
                            R.string.search_qs_bubbles_desc,
                            "Bubbles",
                            R.array.keywords_float_window,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.search_qs_sensitive_title,
                            R.string.search_qs_sensitive_desc,
                            "Sensitive Content",
                            R.array.keywords_privacy,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.search_qs_wake_title,
                            R.string.search_qs_wake_desc,
                            "Tap to Wake",
                            R.array.keywords_wake_display,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.search_qs_aod_title,
                            R.string.search_qs_aod_desc,
                            "AOD",
                            R.array.keywords_always_display,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.search_qs_caffeinate_title,
                            R.string.search_qs_caffeinate_desc,
                            "Caffeinate",
                            R.array.keywords_timeout,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.search_qs_sound_title,
                            R.string.search_qs_sound_desc,
                            "Sound Mode",
                            R.array.keywords_audio_mute,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.search_qs_lighting_title,
                            R.string.search_qs_lighting_desc,
                            "Notification Lighting",
                            R.array.keywords_notification_lighting,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.search_qs_night_light_title,
                            R.string.search_qs_night_light_desc,
                            "Dynamic Night Light",
                            R.array.keywords_blue_filter,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.search_qs_locked_sec_title,
                            R.string.search_qs_locked_sec_desc,
                            "Locked Security",
                            R.array.keywords_network_visibility,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.search_disable_qs_locked_title,
                            R.string.search_disable_qs_locked_desc,
                            "Disable QS Locked",
                            R.array.keywords_network_visibility,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.search_qs_mono_title,
                            R.string.search_qs_mono_desc,
                            "Mono Audio",
                            R.array.keywords_sound_accessibility,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.search_qs_flashlight_title,
                            R.string.search_qs_flashlight_desc,
                            "Flashlight",
                            R.array.keywords_flashlight,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.search_qs_freeze_title,
                            R.string.search_qs_freeze_desc,
                            "App Freezing",
                            R.array.keywords_app_freezing,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.search_qs_pulse_title,
                            R.string.search_qs_pulse_desc,
                            "Flashlight Pulse",
                            R.array.keywords_flashlight_pulse,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.tile_stay_awake,
                            R.string.search_qs_stay_awake_desc,
                            "Stay awake",
                            R.array.keywords_qs_stay_awake,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.search_qs_private_dns_title,
                            R.string.search_qs_private_dns_desc,
                            "Private DNS",
                            R.array.keywords_network_visibility,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.tile_charge_optimization,
                            R.string.about_desc_charge_optimization,
                            "Charge optimization",
                            R.array.keywords_battery,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.search_qs_usb_debugging_title,
                            R.string.search_qs_usb_debugging_desc,
                            "USB Debugging",
                            R.array.keywords_adb_debug,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.search_qs_refresh_rate_title,
                            R.string.search_qs_refresh_rate_desc,
                            "Refresh Rate",
                            R.array.keywords_visual_style,
                            R.string.feat_qs_tiles_title,
                        ),
                        SearchSetting(
                            R.string.tile_lockdown_mode,
                            R.string.tile_lockdown_mode_desc,
                            "Lockdown",
                            R.array.keywords_float_window,
                            R.string.feat_qs_tiles_title,
                        ),
                    ),
            ) {
                override fun isEnabled(viewModel: MainViewModel) = false

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Button remap",
                title = R.string.feat_button_remap_title,
                iconRes = R.drawable.rounded_switch_access_3_24,
                category = R.string.cat_interaction,
                description = R.string.feat_button_remap_desc,
                aboutDescription = R.string.about_desc_button_remap,
                showToggle = true,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.search_remap_enable_title,
                            R.string.search_remap_enable_desc,
                            "enable_remap",
                            R.array.keywords_switch_master,
                        ),
                        SearchSetting(
                            R.string.search_remap_haptic_title,
                            R.string.search_remap_haptic_desc,
                            "remap_haptic",
                            R.array.keywords_vibration,
                        ),
                        SearchSetting(
                            R.string.search_remap_flashlight_title,
                            R.string.search_remap_flashlight_desc,
                            "flashlight_toggle",
                            R.array.keywords_flashlight,
                        ),
                        SearchSetting(
                            R.string.search_remap_power_camera_flip_title,
                            R.string.search_remap_power_camera_flip_desc,
                            "power_camera_flip",
                            R.array.keywords_power_camera_flip,
                        ),
                        SearchSetting(
                            R.string.search_remap_power_hold_title,
                            R.string.search_remap_power_hold_desc,
                            "power_hold",
                            R.array.keywords_power_hold,
                        ),
                        SearchSetting(
                            R.string.search_flashlight_pocket_title,
                            R.string.search_flashlight_pocket_desc,
                            "flashlight_options",
                            R.array.keywords_pocket_detection,
                        ),
                    ),
                parentFeatureId = "Input",
                animationRes = R.raw.button_animation,
            ) {
                override val permissionKeys: List<String>
                    get() =
                        if (ShellUtils.isRootEnabled(EssentialsApp.context)) {
                            listOf(
                                "ACCESSIBILITY",
                                "ROOT",
                            )
                        } else {
                            listOf("ACCESSIBILITY", "SHIZUKU")
                        }

                override fun isEnabled(viewModel: MainViewModel) = viewModel.isButtonRemapEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isAccessibilityEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setButtonRemapEnabled(enabled, context)
            },
            object : Feature(
                id = "Lock screen shortcuts",
                contributors = listOf("jawzf"),
                title = R.string.feat_lockscreen_shortcuts_title,
                iconRes = R.drawable.rounded_mobile_lock_portrait_24,
                category = R.string.cat_interaction,
                description = R.string.feat_lockscreen_shortcuts_desc,
                aboutDescription = R.string.about_desc_lockscreen_shortcuts,
                permissionKeys = listOf("ACCESSIBILITY"),
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.search_lockscreen_shortcuts_enable_title,
                            R.string.search_lockscreen_shortcuts_enable_desc,
                            "enable_lockscreen_shortcuts",
                            R.array.keywords_switch_master,
                        ),
                    ),
                parentFeatureId = "Input",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isLockscreenShortcutsEnabled.value

                // Only blocked once system shortcuts are found; until the lock screen is checked the buttons just stay hidden
                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isAccessibilityEnabled.value &&
                    (
                        viewModel.isLockscreenShortcutsEnabled.value ||
                            viewModel.lockscreenSystemShortcutsState.value != SystemShortcutsState.PRESENT
                    )

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setLockscreenShortcutsEnabled(enabled)
            },
            object : Feature(
                id = "Volume steps",
                contributors = listOf("jawzf"),
                title = R.string.feat_volume_steps_title,
                iconRes = R.drawable.rounded_volume_up_24,
                category = R.string.cat_system,
                description = R.string.feat_volume_steps_desc,
                aboutDescription = R.string.about_desc_volume_steps,
                permissionKeys = listOf("ACCESSIBILITY"),
                showToggle = true,
                animationRes = R.raw.vol_steps_motion,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.search_volume_steps_enable_title,
                            R.string.search_volume_steps_enable_desc,
                            "enable_volume_steps",
                            R.array.keywords_switch_master,
                        ),
                        SearchSetting(
                            R.string.volume_steps_per_press_title,
                            R.string.search_volume_steps_per_press_desc,
                            "volume_steps_per_press",
                        ),
                    ),
                parentFeatureId = "Sound",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isVolumeStepsEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isAccessibilityEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setVolumeStepsEnabled(enabled)
            },
            object : Feature(
                id = "App volume",
                contributors = listOf("jawzf"),
                title = R.string.feat_app_volume_title,
                iconRes = R.drawable.rounded_speaker_group_24,
                category = R.string.cat_system,
                description = R.string.feat_app_volume_desc,
                aboutDescription = R.string.about_desc_app_volume,
                permissionKeys = listOf("SHIZUKU", "ACCESSIBILITY"),
                showToggle = true,
                animationRes = R.raw.app_vol_motion,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.search_app_volume_enable_title,
                            R.string.search_app_volume_enable_desc,
                            "enable_app_volume",
                            R.array.keywords_switch_master,
                        ),
                        SearchSetting(
                            R.string.app_volume_apps_section,
                            R.string.search_app_volume_apps_desc,
                            "app_volume_apps",
                        ),
                        SearchSetting(
                            R.string.app_volume_overlay_title,
                            R.string.search_app_volume_overlay_desc,
                            "app_volume_overlay",
                            R.array.keywords_switch_master,
                        ),
                    ),
                parentFeatureId = "Sound",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isAppVolumeEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isAccessibilityEnabled.value && viewModel.isShizukuPermissionGranted.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setAppVolumeEnabled(enabled)
            },
            object : Feature(
                id = "Dynamic night light",
                title = R.string.feat_dynamic_night_light_title,
                iconRes = R.drawable.rounded_nightlight_24,
                category = R.string.cat_display,
                description = R.string.feat_dynamic_night_light_desc,
                aboutDescription = R.string.about_desc_dynamic_night_light,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.search_night_light_enable_title,
                            R.string.search_night_light_enable_desc,
                            "dynamic_night_light_toggle",
                            R.array.keywords_switch_master,
                        ),
                    ),
                showToggle = true,
                parentFeatureId = "Display",
                animationRes = R.raw.night_animation,
            ) {
                override val permissionKeys: List<String>
                    get() =
                        if (com.sameerasw.essentials.data.repository
                                .SettingsRepository(
                                    EssentialsApp.context,
                                ).getBoolean(com.sameerasw.essentials.data.repository.SettingsRepository.KEY_USE_USAGE_ACCESS)
                        ) {
                            listOf("USAGE_STATS", "WRITE_SECURE_SETTINGS")
                        } else {
                            listOf(
                                "ACCESSIBILITY",
                                "WRITE_SECURE_SETTINGS",
                            )
                        }

                override fun isEnabled(viewModel: MainViewModel) = viewModel.isDynamicNightLightEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = (
                    if (viewModel.isUseUsageAccess.value) {
                        viewModel.isUsageStatsPermissionGranted.value
                    } else {
                        viewModel.isAccessibilityEnabled.value
                    }
                ) &&
                    viewModel.isWriteSecureSettingsEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setDynamicNightLightEnabled(enabled, context)
            },
            object : Feature(
                id = "Smart pixels",
                title = R.string.feat_smart_pixels_title,
                iconRes = R.drawable.rounded_grain_24,
                category = R.string.cat_display,
                description = R.string.feat_smart_pixels_desc,
                aboutDescription = R.string.about_desc_smart_pixels,
                animationRes = R.raw.smart_pixel_motion,
                permissionKeys = listOf("ACCESSIBILITY"),
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.search_smart_pixels_enable_title,
                            R.string.search_smart_pixels_enable_desc,
                            "smart_pixels_enable_toggle",
                            R.array.keywords_switch_master,
                        ),
                        SearchSetting(
                            R.string.search_smart_pixels_intensity_title,
                            R.string.search_smart_pixels_intensity_desc,
                            "smart_pixels_intensity_slider",
                        ),
                        SearchSetting(
                            R.string.smart_pixels_disable_on_cast_title,
                            R.string.smart_pixels_disable_on_cast_desc,
                            "smart_pixels_disable_on_cast_toggle",
                            R.array.keywords_switch_master,
                        ),
                    ),
                showToggle = true,
                hasMoreSettings = true,
                parentFeatureId = "Display",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isSmartPixelsEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isAccessibilityEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setSmartPixelsEnabled(context, enabled)
            },
            object : Feature(
                id = "LiveWallpaper",
                title = R.string.feat_live_wallpaper_title,
                iconRes = R.drawable.rounded_slow_motion_video_24,
                category = R.string.cat_interface,
                description = R.string.feat_live_wallpaper_desc,
                aboutDescription = R.string.about_desc_live_wallpaper,
                showToggle = false,
                isVisibleInMain = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Other customizations",
                title = R.string.feat_other_customizations_title,
                iconRes = R.drawable.rounded_home_24,
                category = R.string.cat_display,
                description = R.string.feat_other_customizations_desc,
                aboutDescription = R.string.about_desc_other_customizations,
                showToggle = false,
                hasMoreSettings = true,
                parentFeatureId = "Display",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Screen locked security",
                title = R.string.feat_screen_locked_security_title,
                iconRes = R.drawable.rounded_security_24,
                category = R.string.cat_protection,
                description = R.string.screen_locked_security_desc,
                aboutDescription = R.string.about_desc_screen_locked_security,
                parentFeatureId = "Security",
                animationRes = R.raw.lock_animation,
            ) {
                override val permissionKeys: List<String>
                    get() =
                        if (ShellUtils.isRootEnabled(EssentialsApp.context)) {
                            listOf(
                                "ROOT",
                            )
                        } else {
                            listOf("SHIZUKU")
                        }

                override fun isEnabled(viewModel: MainViewModel) = viewModel.isScreenLockedSecurityEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = ShellUtils.hasPermission(context)

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setScreenLockedSecurityEnabled(enabled, context)
            },
            object : Feature(
                id = "App Ops",
                title = R.string.feat_app_ops_title,
                iconRes = R.drawable.rounded_admin_panel_settings_24,
                category = R.string.cat_tools,
                description = R.string.feat_app_ops_desc,
                aboutDescription = R.string.about_desc_app_ops,
                parentFeatureId = "Security",
                showToggle = false,
                hasMoreSettings = true,
            ) {
                override val permissionKeys: List<String>
                    get() = listOf(if (ShellUtils.isRootEnabled(EssentialsApp.context)) "ROOT" else "SHIZUKU")

                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "App lock",
                title = R.string.feat_app_lock_title,
                iconRes = R.drawable.rounded_apps_24,
                category = R.string.cat_protection,
                description = R.string.feat_app_lock_desc,
                aboutDescription = R.string.about_desc_app_lock,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.search_app_lock_enable_title,
                            R.string.search_app_lock_enable_desc,
                            "app_lock_enabled",
                            R.array.keywords_privacy,
                        ),
                        SearchSetting(
                            R.string.search_app_lock_pick_title,
                            R.string.search_app_lock_pick_desc,
                            "app_lock_selected_apps",
                            R.array.keywords_selection,
                        ),
                    ),
                parentFeatureId = "Security",
                animationRes = R.raw.applock_animation,
            ) {
                override val permissionKeys: List<String>
                    get() =
                        if (com.sameerasw.essentials.data.repository
                                .SettingsRepository(
                                    EssentialsApp.context,
                                ).getBoolean(com.sameerasw.essentials.data.repository.SettingsRepository.KEY_USE_USAGE_ACCESS)
                        ) {
                            listOf("USAGE_STATS", "ACCESSIBILITY")
                        } else {
                            listOf("ACCESSIBILITY")
                        }

                override fun isEnabled(viewModel: MainViewModel) = viewModel.isAppLockEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = (
                    if (viewModel.isUseUsageAccess.value) {
                        viewModel.isUsageStatsPermissionGranted.value && viewModel.isAccessibilityEnabled.value
                    } else {
                        viewModel.isAccessibilityEnabled.value
                    }
                )

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setAppLockEnabled(enabled, context)
            },
            object : Feature(
                id = "Biometrics only",
                title = R.string.feat_biometrics_only_title,
                iconRes = R.drawable.rounded_shield_lock_24,
                category = R.string.cat_protection,
                description = R.string.feat_biometrics_only_desc,
                hasMoreSettings = false,
                parentFeatureId = "Security",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isBiometricsOnlyEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = BiometricHelper.canUseBiometrics(context)

                override fun onDisabledToggleClick(context: Context): Boolean {
                    Toast.makeText(context, R.string.biometrics_unavailable_toast, Toast.LENGTH_SHORT).show()
                    return true
                }

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setBiometricsOnlyEnabled(enabled)
            },
            object : Feature(
                id = CONSCIOUS_GATE_FEATURE_ID,
                contributors = listOf("thomasborgogno"),
                title = R.string.feat_conscious_gate_title,
                iconRes = R.drawable.rounded_pause_24,
                category = R.string.cat_interaction,
                description = R.string.feat_conscious_gate_desc,
                aboutDescription = R.string.about_desc_conscious_gate,
                parentFeatureId = "Input",
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.search_conscious_gate_enable_title,
                            R.string.search_conscious_gate_enable_desc,
                            "conscious_gate_enabled",
                            R.array.keywords_privacy,
                        ),
                        SearchSetting(
                            R.string.search_conscious_gate_pick_title,
                            R.string.search_conscious_gate_pick_desc,
                            "conscious_gate_selected_apps",
                            R.array.keywords_selection,
                        ),
                        SearchSetting(
                            R.string.search_conscious_gate_delay_title,
                            R.string.search_conscious_gate_delay_desc,
                            "conscious_gate_delay_seconds",
                        ),
                    ),
            ) {
                override val permissionKeys: List<String>
                    get() =
                        if (com.sameerasw.essentials.data.repository
                                .SettingsRepository(
                                    EssentialsApp.context,
                                ).getBoolean(com.sameerasw.essentials.data.repository.SettingsRepository.KEY_USE_USAGE_ACCESS)
                        ) {
                            listOf("USAGE_STATS", "ACCESSIBILITY")
                        } else {
                            listOf("ACCESSIBILITY")
                        }

                override fun isEnabled(viewModel: MainViewModel) = viewModel.consciousGate.enabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = (
                    if (viewModel.isUseUsageAccess.value) {
                        viewModel.isUsageStatsPermissionGranted.value
                    } else {
                        viewModel.isAccessibilityEnabled.value
                    }
                )

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setConsciousGateEnabled(enabled, context)
            },
            object : Feature(
                id = "Shut-Up!",
                title = R.string.feat_shut_up_title,
                iconRes = R.drawable.rounded_domino_mask_24,
                category = R.string.cat_system,
                description = R.string.feat_shut_up_desc,
                aboutDescription = R.string.shut_up_description,
                howToUse = R.string.shut_up_how_to_use,
                permissionKeys = listOf("WRITE_SECURE_SETTINGS", "USAGE_STATS"),
                showToggle = false,
                hasMoreSettings = true,
                parentFeatureId = "Security",
                animationRes = R.raw.shutup_animation,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Pocket mode",
                title = R.string.feat_pocket_mode_title,
                iconRes = R.drawable.ic_pocket_mode,
                category = R.string.cat_display,
                description = R.string.feat_pocket_mode_desc,
                permissionKeys = listOf("ACCESSIBILITY"),
                aboutDescription = R.string.about_desc_pocket_mode,
                parentFeatureId = "Display",
                hasMoreSettings = true,
                contributors = listOf("Mudit200408"),
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isPocketModeEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setPocketModeEnabled(enabled)

                override fun isDeviceSupported(context: Context) = !DeviceUtils.isGoogleDevice()
            },
            object : Feature(
                id = "Location reached",
                title = R.string.feat_location_reached_title,
                iconRes = R.drawable.rounded_navigation_24,
                category = R.string.cat_tools,
                description = R.string.feat_location_reached_desc,
                aboutDescription = R.string.about_desc_location_reached,
                permissionKeys = listOf("LOCATION", "BACKGROUND_LOCATION", "USE_FULL_SCREEN_INTENT"),
                showToggle = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Freeze",
                title = R.string.feat_freeze_title,
                iconRes = R.drawable.rounded_mode_cool_24,
                category = R.string.cat_tools,
                description = R.string.feat_freeze_desc,
                aboutDescription = R.string.about_desc_freeze,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.search_freeze_pick_title,
                            R.string.search_freeze_pick_desc,
                            "freeze_selected_apps",
                            R.array.keywords_selection,
                        ),
                        SearchSetting(
                            R.string.search_freeze_all_title,
                            R.string.search_freeze_all_desc,
                            "freeze_all_manual",
                            R.array.keywords_manual_now,
                        ),
                        SearchSetting(
                            R.string.search_freeze_locked_title,
                            R.string.search_freeze_locked_desc,
                            "freeze_when_locked_enabled",
                            R.array.keywords_automation_lock,
                        ),
                        SearchSetting(
                            R.string.search_freeze_delay_title,
                            R.string.search_freeze_delay_desc,
                            "freeze_lock_delay_index",
                            R.array.keywords_timer,
                        ),
                    ),
                showToggle = false,
                isVisibleInMain = false,
            ) {
                override val permissionKeys: List<String>
                    get() =
                        if (ShellUtils.isRootEnabled(EssentialsApp.context)) {
                            listOf(
                                "ROOT",
                                "USAGE_STATS",
                                "NOTIFICATION_LISTENER",
                            )
                        } else {
                            listOf("SHIZUKU", "USAGE_STATS", "NOTIFICATION_LISTENER")
                        }

                override fun isEnabled(viewModel: MainViewModel) = true

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = ShellUtils.hasPermission(context)

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "System Keyboard",
                title = R.string.feat_system_keyboard_title,
                iconRes = R.drawable.rounded_keyboard_24,
                category = R.string.cat_system,
                description = R.string.feat_system_keyboard_desc,
                aboutDescription = R.string.about_desc_system_keyboard,
                hasMoreSettings = true,
                showToggle = false,
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.search_keyboard_height_title,
                            R.string.search_keyboard_height_desc,
                            "keyboard_height",
                            R.array.keywords_keyboard,
                        ),
                        SearchSetting(
                            R.string.search_keyboard_padding_title,
                            R.string.search_keyboard_padding_desc,
                            "keyboard_bottom_padding",
                            R.array.keywords_keyboard,
                        ),
                        SearchSetting(
                            R.string.search_keyboard_haptics_title,
                            R.string.search_keyboard_haptics_desc,
                            "keyboard_haptics",
                            R.array.keywords_vibration,
                        ),
                    ),
                parentFeatureId = "Input",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Text Snippets",
                title = R.string.feat_text_snippets_title,
                iconRes = R.drawable.rounded_edit_note_24,
                category = R.string.cat_interaction,
                description = R.string.feat_text_snippets_desc,
                aboutDescription = R.string.about_desc_text_snippets,
                howToUse = R.string.text_snippets_how_to_use,
                contributors = listOf("Balajitechlabs"),
                permissionKeys = listOf("ACCESSIBILITY"),
                hasMoreSettings = true,
                parentFeatureId = "Input",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isTextSnippetsEnabled.value && viewModel.isAccessibilityEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {
                    viewModel.setTextSnippetsEnabled(enabled)
                }
            },
            object : Feature(
                id = "Batteries",
                title = R.string.feat_batteries_title,
                iconRes = R.drawable.rounded_battery_charging_60_24,
                category = R.string.cat_system,
                description = R.string.feat_batteries_desc,
                aboutDescription = R.string.about_desc_batteries,
                permissionKeys = listOf("POST_NOTIFICATIONS", "BLUETOOTH_CONNECT", "BLUETOOTH_SCAN"),
                showToggle = false,
                hasMoreSettings = true,
                parentFeatureId = "Power and battery",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Widget stack",
                contributors = listOf("jawzf"),
                title = R.string.feat_widget_stack_title,
                iconRes = R.drawable.rounded_widgets_24,
                category = R.string.cat_interface,
                description = R.string.feat_widget_stack_desc,
                aboutDescription = R.string.about_desc_widget_stack,
                permissionKeys = listOf("DRAW_OVERLAYS"),
                showToggle = false,
                hasMoreSettings = true,
                parentFeatureId = "Widgets",
                animationRes = R.raw.widget_stacks_motion,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Watermark",
                title = R.string.feat_watermark_title,
                iconRes = R.drawable.rounded_draw_24,
                category = R.string.cat_tools,
                description = R.string.feat_watermark_desc,
                aboutDescription = R.string.about_desc_watermark,
                showToggle = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}

                override fun onClick(
                    context: Context,
                    viewModel: MainViewModel,
                ) {
                    context.startActivity(Intent(context, WatermarkActivity::class.java))
                }
            },
            object : Feature(
                id = "Daily Wallpaper",
                title = R.string.feat_daily_wallpaper_title,
                iconRes = R.drawable.rounded_wallpaper_24,
                category = R.string.cat_tools,
                description = R.string.feat_daily_wallpaper_desc,
                aboutDescription = R.string.about_desc_daily_wallpaper,
                showToggle = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}

                override fun onClick(
                    context: Context,
                    viewModel: MainViewModel,
                ) {
                    context.startActivity(
                        Intent(
                            context,
                            com.sameerasw.essentials.ui.activities.WallpaperActivity::class.java,
                        ),
                    )
                }
            },
            object : Feature(
                id = "Calendar Sync",
                title = R.string.feat_calendar_sync_title,
                iconRes = R.drawable.rounded_calendar_today_24,
                category = R.string.cat_tools,
                description = R.string.feat_calendar_sync_desc,
                aboutDescription = R.string.about_desc_calendar_sync,
                permissionKeys = listOf("READ_CALENDAR"),
                parentFeatureId = "Watch",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isCalendarSyncEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setCalendarSyncEnabled(enabled, context)
            },
            object : Feature(
                id = "Lock from Watch",
                title = R.string.feat_lock_from_watch_title,
                iconRes = R.drawable.rounded_lock_24,
                category = R.string.cat_tools,
                description = R.string.feat_lock_from_watch_desc,
                aboutDescription = R.string.about_desc_lock_from_watch,
                parentFeatureId = "Watch",
                hasMoreSettings = true,
                showToggle = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Watch Controls",
                title = R.string.feat_watch_controls_title,
                iconRes = R.drawable.rounded_edit_24,
                category = R.string.cat_tools,
                description = R.string.feat_watch_controls_desc,
                aboutDescription = R.string.about_desc_watch_controls,
                parentFeatureId = "Watch",
                hasMoreSettings = true,
                showToggle = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Watchface",
                title = R.string.watch_builtin_watchface_title,
                iconRes = R.drawable.rounded_watch_24,
                category = R.string.cat_tools,
                description = R.string.watch_watchface_desc,
                aboutDescription = R.string.about_desc_watchface,
                parentFeatureId = "Watch",
                hasMoreSettings = true,
                showToggle = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Complications",
                title = R.string.watch_complications_title,
                iconRes = R.drawable.rounded_widgets_24,
                category = R.string.cat_tools,
                description = R.string.watch_complications_desc,
                aboutDescription = R.string.about_desc_complications,
                parentFeatureId = "Watch",
                hasMoreSettings = true,
                showToggle = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Notification Sync",
                title = R.string.watch_notif_sync_title,
                iconRes = R.drawable.rounded_notification_settings_24,
                category = R.string.cat_tools,
                description = R.string.watch_notif_sync_desc,
                aboutDescription = R.string.about_desc_notification_sync,
                permissionKeys = listOf("NOTIFICATION_LISTENER"),
                parentFeatureId = "Watch",
                hasMoreSettings = true,
                showToggle = true,
                isLegacy = true,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isNotificationSyncEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = viewModel.isNotificationListenerEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setNotificationSyncEnabled(enabled, context)
            },
            object : Feature(
                id = "Call Sync",
                title = R.string.watch_call_sync_title,
                iconRes = R.drawable.rounded_call_24,
                category = R.string.cat_tools,
                description = R.string.watch_call_sync_desc,
                aboutDescription = R.string.about_desc_call_sync,
                permissionKeys = listOf("READ_PHONE_STATE", "ANSWER_PHONE_CALLS", "READ_CONTACTS", "READ_CALL_LOG"),
                parentFeatureId = "Watch",
                hasMoreSettings = false,
                showToggle = true,
                isLegacy = true,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isCallSyncEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ) = com.sameerasw.essentials.utils.PermissionUtils
                    .hasCallPermissions(context)

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setCallSyncEnabled(enabled, context)
            },
            object : Feature(
                id = "Watch eSIM Installer",
                title = R.string.watch_esim_install_title,
                iconRes = R.drawable.rounded_sim_card_24,
                category = R.string.cat_tools,
                description = R.string.watch_esim_install_desc,
                aboutDescription = R.string.about_desc_watch_esim_install,
                parentFeatureId = "Watch",
                hasMoreSettings = false,
                showToggle = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = false

                override fun isDeviceSupported(context: Context) =
                    context
                        .getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
                        .getString("watch_node_name", "")
                        .orEmpty()
                        .contains("pixel watch", ignoreCase = true)

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Sync sound mode",
                title = R.string.feat_sync_sound_mode_title,
                iconRes = R.drawable.rounded_volume_up_24,
                category = R.string.cat_tools,
                description = R.string.feat_sync_sound_mode_desc,
                aboutDescription = R.string.about_desc_sync_sound_mode,
                parentFeatureId = "Watch",
                hasMoreSettings = false,
                showToggle = true,
            ) {
                override fun isEnabled(viewModel: MainViewModel): Boolean {
                    val context = EssentialsApp.context
                    val prefs = context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
                    return prefs.getBoolean("watch_sync_sound_mode_enabled", false)
                }

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {
                    val prefs = context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
                    prefs.edit().putBoolean("watch_sync_sound_mode_enabled", enabled).apply()
                    // Force sync to sync new sound mode status to watch if enabled
                    com.sameerasw.essentials.services.DeviceInfoSyncManager
                        .forceSync(context)
                }
            },
            object : Feature(
                id = "Sync location reached status",
                title = R.string.feat_sync_location_reached_title,
                iconRes = R.drawable.rounded_navigation_24,
                category = R.string.cat_tools,
                description = R.string.feat_sync_location_reached_desc,
                aboutDescription = R.string.about_desc_sync_location_reached,
                parentFeatureId = "Watch",
                hasMoreSettings = false,
                showToggle = true,
            ) {
                override fun isEnabled(viewModel: MainViewModel): Boolean {
                    val context = EssentialsApp.context
                    val prefs = context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
                    return prefs.getBoolean("watch_sync_location_reached_enabled", false)
                }

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {
                    val prefs = context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
                    prefs.edit().putBoolean("watch_sync_location_reached_enabled", enabled).apply()
                    // Force sync to update status
                    com.sameerasw.essentials.services.DeviceInfoSyncManager
                        .forceSync(context)
                }
            },
            object : Feature(
                id = "App updates",
                title = R.string.feat_app_updates_title,
                iconRes = R.drawable.rounded_downloading_24,
                category = R.string.cat_tools,
                description = R.string.feat_app_updates_desc,
                aboutDescription = R.string.about_desc_app_updates,
                showToggle = false,
                isVisibleInMain = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}

                override fun onClick(
                    context: Context,
                    viewModel: MainViewModel,
                ) {
                    context.startActivity(
                        Intent(
                            context,
                            com.sameerasw.essentials.ui.activities.YourAndroidActivity::class.java,
                        ),
                    )
                }
            },
            // QS specific features for permission tracking
            object : Feature(
                id = "UI Blur tile",
                title = R.string.tile_ui_blur,
                iconRes = R.drawable.rounded_blur_on_24,
                category = R.string.cat_system,
                description = R.string.feat_qs_tiles_desc,
                searchTargetFeatureId = "Quick settings tiles",
                permissionKeys = listOf("WRITE_SECURE_SETTINGS"),
                showToggle = false,
                isVisibleInMain = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = false

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "AOD tile",
                title = R.string.tile_aod,
                iconRes = R.drawable.rounded_mobile_text_2_24,
                category = R.string.cat_system,
                description = R.string.feat_qs_tiles_desc,
                searchTargetFeatureId = "Quick settings tiles",
                permissionKeys = listOf("WRITE_SECURE_SETTINGS"),
                showToggle = false,
                isVisibleInMain = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = false

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Mono Audio tile",
                title = R.string.tile_mono_audio,
                iconRes = R.drawable.rounded_headphones_24,
                category = R.string.cat_system,
                description = R.string.feat_qs_tiles_desc,
                aboutDescription = R.string.about_desc_mono_audio_tile,
                searchTargetFeatureId = "Quick settings tiles",
                showToggle = false,
                isVisibleInMain = false,
            ) {
                override val permissionKeys: List<String>
                    get() =
                        if (ShellUtils.isRootEnabled(EssentialsApp.context)) {
                            listOf("ROOT")
                        } else {
                            listOf(
                                "SHIZUKU",
                            )
                        }

                override fun isEnabled(viewModel: MainViewModel) = false

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Adaptive Brightness tile",
                title = R.string.tile_adaptive_brightness,
                iconRes = R.drawable.rounded_brightness_auto_24,
                category = R.string.cat_system,
                description = R.string.feat_qs_tiles_desc,
                searchTargetFeatureId = "Quick settings tiles",
                permissionKeys = listOf("WRITE_SETTINGS"),
                showToggle = false,
                isVisibleInMain = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = false

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Private DNS tile",
                title = R.string.tile_private_dns,
                iconRes = R.drawable.rounded_dns_24,
                category = R.string.cat_system,
                description = R.string.feat_qs_tiles_desc,
                searchTargetFeatureId = "Quick settings tiles",
                permissionKeys = listOf("WRITE_SECURE_SETTINGS"),
                showToggle = false,
                isVisibleInMain = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = false

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "USB Debugging tile",
                title = R.string.tile_usb_debugging,
                iconRes = R.drawable.rounded_adb_24,
                category = R.string.cat_system,
                description = R.string.feat_qs_tiles_desc,
                searchTargetFeatureId = "Quick settings tiles",
                permissionKeys = listOf("WRITE_SECURE_SETTINGS"),
                showToggle = false,
                isVisibleInMain = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = false

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Developer Options tile",
                title = R.string.tile_developer_options,
                iconRes = R.drawable.rounded_mobile_code_24,
                category = R.string.cat_system,
                description = R.string.feat_qs_tiles_desc,
                searchTargetFeatureId = "Quick settings tiles",
                aboutDescription = R.string.about_desc_developer_options,
                permissionKeys = listOf("WRITE_SECURE_SETTINGS"),
                showToggle = false,
                isVisibleInMain = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = false

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}
            },
            object : Feature(
                id = "Charge optimization tile",
                title = R.string.tile_charge_optimization,
                iconRes = R.drawable.rounded_battery_android_frame_shield_24,
                category = R.string.cat_system,
                description = R.string.feat_qs_tiles_desc,
                searchTargetFeatureId = "Quick settings tiles",
                aboutDescription = R.string.about_desc_charge_optimization,
                permissionKeys = listOf("WRITE_SECURE_SETTINGS"),
                showToggle = false,
                isVisibleInMain = false,
            ) {
                override fun isEnabled(viewModel: MainViewModel) = false

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}

                override fun isDeviceSupported(context: Context) = DeviceUtils.isGoogleDevice()
            },
            object : Feature(
                id = "Face unlock brightness",
                title = R.string.feat_face_unlock_brightness_title,
                iconRes = R.drawable.rounded_face_24,
                category = R.string.cat_tools,
                description = R.string.feat_face_unlock_brightness_desc,
                aboutDescription = R.string.about_desc_face_illumination,
                permissionKeys = listOf("ACCESSIBILITY"),
                searchableSettings =
                    listOf(
                        SearchSetting(
                            R.string.flashlight_pulse_max_brightness,
                            R.string.feat_face_unlock_brightness_title,
                            "face_unlock_max_brightness",
                        ),
                        SearchSetting(
                            R.string.face_unlock_ambient_threshold_title,
                            R.string.feat_face_unlock_brightness_title,
                            "face_unlock_ambient_threshold",
                        ),
                        SearchSetting(
                            R.string.face_unlock_button_position_title,
                            R.string.feat_face_unlock_brightness_title,
                            "face_unlock_button_position",
                        ),
                        SearchSetting(
                            R.string.face_unlock_auto_illuminate_title,
                            R.string.feat_face_unlock_brightness_title,
                            "face_unlock_auto_illuminate",
                        ),
                        SearchSetting(
                            R.string.face_unlock_trigger_unlock_title,
                            R.string.feat_face_unlock_brightness_title,
                            "face_unlock_trigger_unlock",
                        ),
                        SearchSetting(
                            R.string.face_unlock_light_tint_title,
                            R.string.feat_face_unlock_brightness_title,
                            "face_unlock_light_tint",
                        ),
                    ),
                parentFeatureId = "Security",
            ) {
                override fun isEnabled(viewModel: MainViewModel) = viewModel.isFaceUnlockBrightnessEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.setFaceUnlockBrightnessEnabled(enabled)
            },
            object : Feature(
                id = "Screenshots",
                title = R.string.feat_screenshots_title,
                iconRes = R.drawable.rounded_screenshot_region_24,
                category = R.string.cat_tools,
                description = R.string.feat_screenshots_desc,
                aboutDescription = R.string.about_desc_screenshots,
                contributors = listOf("jawzf"),
                permissionKeys = listOf("ACCESSIBILITY", "STORAGE"),
                showToggle = false,
                searchableSettings =
                    buildList {
                        if (DeviceUtils.isGoogleDevice()) {
                            add(
                                SearchSetting(
                                    R.string.feat_screenshot_share_cleanup_title,
                                    R.string.feat_screenshots_title,
                                    "screenshot_share_cleanup_enabled",
                                ),
                            )
                            add(
                                SearchSetting(
                                    R.string.screenshot_share_cleanup_delay_title,
                                    R.string.feat_screenshots_title,
                                    "screenshot_share_cleanup_delay",
                                ),
                            )
                        }
                        add(
                            SearchSetting(
                                R.string.screenshot_auto_clean_title,
                                R.string.feat_screenshots_title,
                                "screenshot_auto_clean_enabled",
                            ),
                        )
                        add(
                            SearchSetting(
                                R.string.screenshot_auto_clean_days_title,
                                R.string.feat_screenshots_title,
                                "screenshot_auto_clean_days",
                            ),
                        )
                    },
                parentFeatureId = "Security",
            ) {
                override fun isEnabled(viewModel: MainViewModel) =
                    viewModel.isScreenshotShareCleanupEnabled.value || viewModel.isScreenshotAutoCleanEnabled.value

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) {}

                override fun isDeviceSupported(context: Context) = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
            },
            object : Feature(
                id = "Lockdown mode",
                title = R.string.tile_lockdown_mode,
                iconRes = R.drawable.rounded_lock_24,
                category = R.string.cat_tools,
                description = R.string.tile_lockdown_mode_desc,
                aboutDescription = R.string.tile_lockdown_mode_about_desc,
                contributors = listOf("thekrdev"),
                permissionKeys = listOf("DEVICE_ADMIN"),
                showToggle = true,
                isVisibleInMain = true,
                hasMoreSettings = false,
                parentFeatureId = "Security",
            ) {
                override fun isEnabled(viewModel: MainViewModel): Boolean = viewModel.isLockdownModeEnabled.value

                override fun isToggleEnabled(
                    viewModel: MainViewModel,
                    context: Context,
                ): Boolean = true

                override fun onToggle(
                    viewModel: MainViewModel,
                    context: Context,
                    enabled: Boolean,
                ) = viewModel.toggleLockdownMode()
            },
        ).filter { it.id != "Link shorteners" || BuildConfig.LINK_SHORTENER_ENABLED }
            .mapNotNull {
                when {
                    BuildConfig.BUILT_IN_ISLAND || !isIslandPage(it.id) -> it
                    it.id == "Island" -> IslandAppFeature(it, OverlaySwitch.ISLAND)
                    it.id == "Duo" -> IslandAppFeature(it, OverlaySwitch.DUO)
                    else -> null
                }
            }

    fun isIslandPage(featureId: String): Boolean = featureId == "Island" || featureId == "Duo" || featureId in ISLAND_SUB_PAGE_IDS
}
