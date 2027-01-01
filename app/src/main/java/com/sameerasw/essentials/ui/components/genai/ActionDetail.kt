/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Module
 * File: ActionDetail.kt
 * Description: Short text for the values an action was configured with.
 */

package com.sameerasw.essentials.ui.components.genai

import android.content.Context
import android.view.inputmethod.InputMethodManager
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.utils.battery.ChargingMode

fun actionDetail(
    context: Context,
    action: Action,
): String? {
    fun appName(packageName: String): String =
        runCatching {
            val manager = context.packageManager
            manager.getApplicationInfo(packageName, 0).loadLabel(manager).toString()
        }.getOrDefault(packageName)

    fun onOff(enabled: Boolean) = context.getString(if (enabled) R.string.on else R.string.off)

    fun setting(
        title: Int,
        value: String,
    ) = "${context.getString(title)}: $value"

    return when (action) {
        is Action.Wait -> "${action.seconds} s"
        is Action.SendNotification ->
            listOf(action.notificationTitle, action.body).filter { it.isNotBlank() }.joinToString(" · ")
        is Action.SoundMode ->
            context.getString(
                when (action.mode) {
                    Action.SoundModeType.SOUND -> R.string.sound_mode_sound
                    Action.SoundModeType.VIBRATE -> R.string.sound_mode_vibrate
                    Action.SoundModeType.SILENT -> R.string.sound_mode_silent
                },
            )
        is Action.SetVolume -> {
            val channel =
                when (action.channel) {
                    Action.VolumeChannel.MUSIC -> R.string.diy_volume_channel_music
                    Action.VolumeChannel.RING -> R.string.diy_volume_channel_ring
                    Action.VolumeChannel.ALARM -> R.string.diy_volume_channel_alarm
                    Action.VolumeChannel.CALL -> R.string.diy_volume_channel_call
                    Action.VolumeChannel.NOTIFICATION -> R.string.diy_volume_channel_notification
                    Action.VolumeChannel.SYSTEM -> R.string.diy_volume_channel_system
                }
            "${context.getString(channel)} ${action.level}%"
        }
        is Action.DimWallpaper -> "${(action.dimAmount * 100).toInt()}%"
        is Action.DeviceEffects ->
            if (!action.enabled) {
                onOff(false)
            } else {
                listOfNotNull(
                    R.string.diy_effect_grayscale.takeIf { action.grayscale },
                    R.string.diy_effect_suppress_ambient.takeIf { action.suppressAmbient },
                    R.string.diy_effect_dim_wallpaper.takeIf { action.dimWallpaper },
                    R.string.diy_effect_night_mode.takeIf { action.nightMode },
                ).joinToString { context.getString(it) }
            }
        is Action.SetChargingMode ->
            when (action.mode) {
                ChargingMode.OFF -> onOff(false)
                else -> action.mode.name.lowercase().replaceFirstChar { it.uppercase() }
            }
        is Action.SetMode -> "${action.modeName}: ${onOff(action.active)}"
        is Action.FreezeApps -> action.packageNames.joinToString { appName(it) }
        is Action.UnfreezeApps -> action.packageNames.joinToString { appName(it) }
        is Action.FreezeTag -> {
            val tags = SettingsRepository(context).getFreezeTags()
            action.tagIds.mapNotNull { id -> tags.find { it.id == id }?.name }.joinToString()
        }
        is Action.Keyboard ->
            context
                .getSystemService(InputMethodManager::class.java)
                ?.enabledInputMethodList
                ?.find { it.id == action.inputMethodId }
                ?.loadLabel(context.packageManager)
                ?.toString()
        is Action.SometimesEssentials ->
            listOfNotNull(
                setting(R.string.feat_notification_lighting_title, onOff(action.notificationLightingEnabled))
                    .takeIf { action.changeNotificationLighting },
                setting(R.string.flashlight_pulse_title, onOff(action.flashlightPulseEnabled))
                    .takeIf { action.changeFlashlightPulse },
                setting(R.string.feat_smart_pixels_title, onOff(action.smartPixelsEnabled))
                    .takeIf { action.changeSmartPixels },
                setting(R.string.feat_always_on_display_title, action.alwaysOnDisplayMode)
                    .takeIf { action.changeAlwaysOnDisplay },
                setting(R.string.feat_essentials_on_display_title, action.essentialsOnDisplayMode)
                    .takeIf { action.changeEssentialsOnDisplay },
                setting(R.string.feat_lock_screen_clock_title, action.lockScreenClockStyle)
                    .takeIf { action.changeLockScreenClock },
            ).joinToString(" · ")
        else -> null
    }?.ifBlank { null }
}
