/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Models & Registries
 * File: ActionToggle.kt
 * Description: Groups related on, off and toggle actions with a way to read their current state.
 */

package com.sameerasw.essentials.domain.diy

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import androidx.annotation.StringRes
import com.sameerasw.essentials.R
import com.sameerasw.essentials.bridge.OverlaySwitch
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.modes.ModeFeature
import com.sameerasw.essentials.services.DeviceInfoSyncManager
import com.sameerasw.essentials.services.automation.executors.CombinedActionExecutor

enum class ActionToggle(
    @StringRes val title: Int,
    private val toggle: Action? = null,
    private val on: Action? = null,
    private val off: Action? = null,
) {
    WIFI(R.string.island_network_wifi, Action.ToggleWifi, Action.TurnOnWifi, Action.TurnOffWifi),
    BLUETOOTH(R.string.icon_bluetooth, Action.ToggleBluetooth, Action.TurnOnBluetooth, Action.TurnOffBluetooth),
    MOBILE_DATA(R.string.mode_feature_mobile_data, Action.ToggleCellularData, Action.TurnOnCellularData, Action.TurnOffCellularData),
    LOCATION(R.string.perm_location_title, Action.ToggleLocation, Action.TurnOnLocation, Action.TurnOffLocation),
    HOTSPOT(R.string.icon_hotspot, Action.ToggleHotspot, Action.TurnOnHotspot, Action.TurnOffHotspot),
    DARK_THEME(R.string.diy_action_dark_theme_toggle, Action.ToggleDarkTheme, Action.TurnOnDarkTheme, Action.TurnOffDarkTheme),
    SHOW_TAPS(R.string.mode_feature_show_taps, Action.ToggleShowTaps, Action.TurnOnShowTaps, Action.TurnOffShowTaps),
    AUTO_BRIGHTNESS(
        R.string.tile_adaptive_brightness,
        Action.ToggleAutoBrightness,
        Action.TurnOnAutoBrightness,
        Action.TurnOffAutoBrightness,
    ),
    FLASHLIGHT(R.string.tile_flashlight, Action.ToggleFlashlight, Action.TurnOnFlashlight, Action.TurnOffFlashlight),
    ISLAND(R.string.island_title, Action.ToggleIsland, Action.TurnOnIsland, Action.TurnOffIsland),
    DUO(R.string.duo_title, Action.ToggleDuo, Action.TurnOnDuo, Action.TurnOffDuo),
    STATUS_GLANCE(R.string.feat_status_glance_title, Action.ToggleStatusGlance, Action.TurnOnStatusGlance, Action.TurnOffStatusGlance),
    BATTERY_SAVER(R.string.island_battery_state_saver, on = Action.TurnOnLowPower, off = Action.TurnOffLowPower),
    CAFFEINATE(R.string.feat_caffeinate_title, on = Action.TurnOnCaffeinate, off = Action.TurnOffCaffeinate),
    BACK_GESTURE(R.string.feat_back_gesture_title, on = Action.TurnOnBackGesture, off = Action.TurnOffBackGesture),
    DO_NOT_DISTURB(R.string.icon_dnd, Action.ToggleDoNotDisturb),
    MUTE(R.string.island_call_mute, Action.ToggleMute),
    VIBRATE(R.string.sound_mode_vibrate, Action.ToggleVibrate),
    ;

    val icon: Int get() = (toggle ?: on)?.icon ?: R.drawable.rounded_interests_24

    fun nextAction(context: Context): Action? = toggle ?: if (isOn(context) == true) off else on

    fun isOn(context: Context): Boolean? =
        runCatching {
            when (this) {
                WIFI -> ModeFeature.WIFI.read(context)
                BLUETOOTH -> CombinedActionExecutor.isBluetoothEnabled(context)
                MOBILE_DATA -> ModeFeature.MOBILE_DATA.read(context)
                LOCATION -> ModeFeature.LOCATION.read(context)
                HOTSPOT -> ModeFeature.HOTSPOT.read(context)
                DARK_THEME -> CombinedActionExecutor.isDarkTheme(context.applicationContext)
                SHOW_TAPS -> ModeFeature.SHOW_TAPS.read(context)
                AUTO_BRIGHTNESS -> ModeFeature.AUTO_BRIGHTNESS.read(context)
                FLASHLIGHT -> DeviceInfoSyncManager.isTorchOn
                ISLAND -> OverlaySwitch.ISLAND.isOn(SettingsRepository(context))
                DUO -> OverlaySwitch.DUO.isOn(SettingsRepository(context))
                STATUS_GLANCE -> ModeFeature.STATUS_GLANCE.read(context)
                BATTERY_SAVER -> ModeFeature.BATTERY_SAVER.read(context)
                CAFFEINATE -> ModeFeature.CAFFEINATE.read(context)
                BACK_GESTURE -> isBackGestureOn(context)
                DO_NOT_DISTURB ->
                    context.getSystemService(NotificationManager::class.java).currentInterruptionFilter >
                        NotificationManager.INTERRUPTION_FILTER_ALL
                MUTE -> ringerMode(context) == AudioManager.RINGER_MODE_SILENT
                VIBRATE -> ringerMode(context) == AudioManager.RINGER_MODE_VIBRATE
            }
        }.getOrNull()

    private fun ringerMode(context: Context): Int = context.getSystemService(AudioManager::class.java).ringerMode

    private fun isBackGestureOn(context: Context): Boolean =
        listOf(
            SettingsRepository.SECURE_BACK_GESTURE_INSET_SCALE_LEFT,
            SettingsRepository.SECURE_BACK_GESTURE_INSET_SCALE_RIGHT,
        ).any { Settings.Secure.getFloat(context.contentResolver, it, 1f) > 0f }

    companion object {
        fun of(actions: List<Action>): ActionToggle? {
            val action = actions.singleOrNull() ?: return null
            return entries.find { action == it.toggle || action == it.on || action == it.off }
        }
    }
}
