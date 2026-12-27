/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: WearOS Companion
 * File: WatchfaceSettingsUI.kt
 * Description: Composable settings screen for configuring Essentials Watchface preferences.
 */

package com.sameerasw.essentials.ui.features.watch

import com.sameerasw.essentials.viewmodels.WatchViewModel
import com.sameerasw.essentials.data.repository.SettingsRepository
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import android.content.SharedPreferences
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.services.DeviceInfoSyncManager
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenuItem
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.ConfigPickerItem
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.pickers.SegmentedPicker
import com.sameerasw.essentials.ui.modifiers.highlight
import java.util.Calendar

@Composable
fun rememberBuiltInFaceActive(): Boolean? {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE) }
    val key = SettingsRepository.KEY_WATCH_BUILTIN_FACE_ACTIVE

    fun read() = if (prefs.contains(key)) prefs.getBoolean(key, false) else null

    var active by remember { mutableStateOf(read()) }
    DisposableEffect(prefs) {
        val listener =
            SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
                if (changed == key) active = read()
            }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return active
}

@Composable
private fun WatchfaceNotice(isActive: Boolean?) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(24.dp))
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isActive == false) {
            TranslatableText(
                stringResId = R.string.watchface_inactive_notice,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        TranslatableText(
            stringResId = R.string.watchface_builtin_notice,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
fun WatchfaceSettingsUI(
    viewModel: WatchViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isActive = rememberBuiltInFaceActive()
    val enabled = isActive != false
    LaunchedEffect(Unit) { viewModel.check(context) }
    val prefs = remember {
        context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
    }

    var hideBattery by remember {
        mutableStateOf(prefs.getBoolean("watchface_hide_battery", false))
    }
    var hideDeviceIcons by remember {
        mutableStateOf(prefs.getBoolean("watchface_hide_device_icons", false))
    }
    var showComplications by remember {
        mutableStateOf(prefs.getBoolean("watchface_show_complications", true))
    }
    var complicationsOnAod by remember {
        mutableStateOf(prefs.getBoolean("watchface_complications_on_aod", true))
    }
    var complicationOutline by remember {
        mutableStateOf(prefs.getBoolean("watchface_complication_outline", true))
    }
    var leftComplication by remember {
        mutableStateOf(prefs.getString("watchface_left_complication", "HEART_RATE") ?: "HEART_RATE")
    }
    var rightComplication by remember {
        mutableStateOf(prefs.getString("watchface_right_complication", "STEPS") ?: "STEPS")
    }
    var clockFont by remember {
        mutableStateOf(prefs.getString("watchface_clock_font", "FLEX") ?: "FLEX")
    }
    var clockFontSize by remember {
        mutableIntStateOf(prefs.getInt("watchface_clock_font_size", 100))
    }
    var clockDualTone by remember {
        mutableStateOf(prefs.getBoolean("watchface_clock_dual_tone", false))
    }
    var clock24h by remember {
        mutableStateOf(prefs.getBoolean("watchface_clock_24h", false))
    }
    var clockOutline by remember {
        mutableStateOf(prefs.getBoolean("watchface_clock_outline", false))
    }
    var clockOutlineThickness by remember {
        mutableIntStateOf(prefs.getInt("watchface_clock_outline_thickness", 2))
    }

    val clockFontOptions = listOf("FLEX", "GROWTH", "INFLATE", "ROTATION")
    val calendar = remember { Calendar.getInstance() }
    val is24Hour = clock24h
    val rawHour = calendar.get(Calendar.HOUR)
    val hour = if (is24Hour) calendar.get(Calendar.HOUR_OF_DAY) else if (rawHour == 0) 12 else rawHour
    val minute = calendar.get(Calendar.MINUTE)
    val timePreview = String.format("%02d:%02d", hour, minute)

    val fontFamilyMap = remember {
        mapOf(
            "FLEX" to FontFamily(Font(R.font.google_sans_flex)),
            "GROWTH" to FontFamily(Font(R.font.growth)),
            "INFLATE" to FontFamily(Font(R.font.inflate_vf)),
            "ROTATION" to FontFamily(Font(R.font.rotation_gx)),
        )
    }

    val complicationOptions = listOf(
        "DYNAMIC",
        "HEART_RATE",
        "STEPS",
        "DISTANCE",
        "CALORIES",
        "NOTIFICATIONS",
        "NOW_PLAYING",
        "SOUND_MODE",
        "WATCH_BATTERY",
        "PHONE_BATTERY",
        "NONE"
    )
    val complicationLabels = mapOf(
        "DYNAMIC" to stringResource(R.string.watchface_comp_dynamic),
        "HEART_RATE" to stringResource(R.string.watchface_comp_heart_rate),
        "STEPS" to stringResource(R.string.watchface_comp_steps),
        "DISTANCE" to stringResource(R.string.watchface_comp_distance),
        "CALORIES" to stringResource(R.string.watchface_comp_calories),
        "NOTIFICATIONS" to stringResource(R.string.watchface_comp_notifications),
        "NOW_PLAYING" to stringResource(R.string.watchface_comp_now_playing),
        "SOUND_MODE" to stringResource(R.string.watchface_comp_sound_mode),
        "WATCH_BATTERY" to stringResource(R.string.watchface_comp_watch_battery),
        "PHONE_BATTERY" to stringResource(R.string.watchface_comp_phone_battery),
        "NONE" to stringResource(R.string.watchface_comp_none),
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        WatchfaceNotice(isActive)

        // Section 0: Clock
        TranslatableText(
            stringResId = R.string.watchface_category_clock,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp),
        )
        RoundedCardContainer(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
        ) {
            SegmentedPicker(
                items = clockFontOptions,
                selectedItem = clockFont,
                onItemSelected = select@{ font ->
                    if (!enabled) return@select
                    clockFont = font
                    prefs.edit().putString("watchface_clock_font", font).apply()
                    DeviceInfoSyncManager.forceSync(context)
                },
                labelProvider = { font ->
                    timePreview
                },
                iconProvider = null,
                textStyleProvider = { font ->
                    TextStyle(
                        fontFamily = fontFamilyMap[font],
                        fontWeight = FontWeight.W400,
                    )
                },
                modifier = Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.5f).highlight("watchface_category_clock_picker"),
            )

            ConfigSliderItem(
                title = stringResource(R.string.watchface_clock_font_size),
                value = clockFontSize.toFloat(),
                onValueChange = {
                    clockFontSize = it.toInt()
                    prefs.edit().putInt("watchface_clock_font_size", it.toInt()).apply()
                },
                onValueChangeFinished = {
                    DeviceInfoSyncManager.forceSync(context)
                },
                valueRange = 70f..130f,
                increment = 5f,
                enabled = enabled,
                iconRes = R.drawable.rounded_draw_24,
                modifier = Modifier.highlight("watchface_clock_font_size"),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_av_timer_24,
                title = stringResource(R.string.watchface_clock_24h_title),
                isChecked = clock24h,
                enabled = enabled,
                onCheckedChange = {
                    clock24h = it
                    prefs.edit().putBoolean("watchface_clock_24h", it).apply()
                    DeviceInfoSyncManager.forceSync(context)
                },
                modifier = Modifier.highlight("watchface_clock_24h_title"),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_palette_24,
                title = stringResource(R.string.watchface_clock_dual_tone_title),
                description = stringResource(R.string.watchface_clock_dual_tone_desc),
                isChecked = clockDualTone,
                enabled = enabled,
                onCheckedChange = {
                    clockDualTone = it
                    prefs.edit().putBoolean("watchface_clock_dual_tone", it).apply()
                    DeviceInfoSyncManager.forceSync(context)
                },
                modifier = Modifier.highlight("watchface_clock_dual_tone_title"),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_circles_24,
                title = stringResource(R.string.watchface_clock_outline_title),
                description = stringResource(R.string.watchface_clock_outline_desc),
                isChecked = clockOutline,
                enabled = enabled,
                onCheckedChange = {
                    clockOutline = it
                    prefs.edit().putBoolean("watchface_clock_outline", it).apply()
                    DeviceInfoSyncManager.forceSync(context)
                },
                modifier = Modifier.highlight("watchface_clock_outline_title"),
            )

            if (clockOutline) {
                ConfigSliderItem(
                    title = stringResource(R.string.watchface_clock_outline_thickness),
                    value = clockOutlineThickness.toFloat(),
                    onValueChange = {
                        clockOutlineThickness = it.toInt()
                        prefs.edit().putInt("watchface_clock_outline_thickness", it.toInt()).apply()
                    },
                    onValueChangeFinished = {
                        DeviceInfoSyncManager.forceSync(context)
                    },
                    valueRange = 1f..10f,
                    increment = 1f,
                    enabled = enabled,
                    iconRes = R.drawable.rounded_line_weight_24,
                    modifier = Modifier.highlight("watchface_clock_outline_thickness"),
                )
            }
        }

        // Section 1: Battery & Icons
        TranslatableText(
            stringResId = R.string.watchface_category_battery,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp),
        )
        RoundedCardContainer(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
        ) {
            IconToggleItem(
                iconRes = R.drawable.rounded_battery_android_frame_6_24,
                title = stringResource(R.string.watchface_hide_battery_title),
                description = stringResource(R.string.watchface_hide_battery_desc),
                isChecked = hideBattery,
                enabled = enabled,
                onCheckedChange = {
                    hideBattery = it
                    prefs.edit().putBoolean("watchface_hide_battery", it).apply()
                    DeviceInfoSyncManager.forceSync(context)
                },
                modifier = Modifier.highlight("watchface_hide_battery_title"),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_mobile_24,
                title = stringResource(R.string.watchface_hide_device_icons_title),
                description = stringResource(R.string.watchface_hide_device_icons_desc),
                isChecked = hideDeviceIcons,
                enabled = enabled,
                onCheckedChange = {
                    hideDeviceIcons = it
                    prefs.edit().putBoolean("watchface_hide_device_icons", it).apply()
                    DeviceInfoSyncManager.forceSync(context)
                },
                modifier = Modifier.highlight("watchface_hide_device_icons_title"),
            )
        }

        // Section 2: Complications
        TranslatableText(
            stringResId = R.string.watchface_category_builtin_complications,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp),
        )
        RoundedCardContainer(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
        ) {
            IconToggleItem(
                iconRes = R.drawable.rounded_widgets_24,
                title = stringResource(R.string.watchface_show_complications_title),
                description = stringResource(R.string.watchface_show_complications_desc),
                isChecked = showComplications,
                enabled = enabled,
                onCheckedChange = {
                    showComplications = it
                    prefs.edit().putBoolean("watchface_show_complications", it).apply()
                    DeviceInfoSyncManager.forceSync(context)
                },
                modifier = Modifier.highlight("watchface_show_complications_title"),
            )
            if (showComplications) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_circles_24,
                    title = stringResource(R.string.watchface_complication_outline_title),
                    description = stringResource(R.string.watchface_complication_outline_desc),
                    isChecked = complicationOutline,
                    enabled = enabled,
                    onCheckedChange = {
                        complicationOutline = it
                        prefs.edit().putBoolean("watchface_complication_outline", it).apply()
                        DeviceInfoSyncManager.forceSync(context)
                    },
                    modifier = Modifier.highlight("watchface_complication_outline_title"),
                )
                ConfigPickerItem(
                    title = stringResource(R.string.watchface_left_complication_title),
                    selectedValue = complicationLabels[leftComplication] ?: leftComplication,
                    isEnabled = enabled,
                    iconRes = when (leftComplication) {
                        "DYNAMIC" -> R.drawable.rounded_auto_awesome_24
                        "HEART_RATE" -> R.drawable.rounded_favorite_24
                        "STEPS" -> R.drawable.rounded_steps_24
                        "DISTANCE" -> R.drawable.rounded_distance_24
                        "CALORIES" -> R.drawable.rounded_local_fire_department_24
                        "NOTIFICATIONS" -> R.drawable.rounded_notifications_unread_24
                        "NOW_PLAYING" -> R.drawable.rounded_music_note_24
                        "SOUND_MODE" -> R.drawable.rounded_volume_up_24
                        "WATCH_BATTERY" -> R.drawable.rounded_watch_24
                        "PHONE_BATTERY" -> R.drawable.rounded_mobile_24
                        else -> R.drawable.rounded_widgets_24
                    },
                    modifier = Modifier.highlight("watchface_left_complication_title"),
                ) {
                    complicationOptions.forEach { option ->
                        val label = complicationLabels[option] ?: option
                        SegmentedDropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                leftComplication = option
                                prefs.edit().putString("watchface_left_complication", option).apply()
                                DeviceInfoSyncManager.forceSync(context)
                            },
                        )
                    }
                }
                ConfigPickerItem(
                    title = stringResource(R.string.watchface_right_complication_title),
                    selectedValue = complicationLabels[rightComplication] ?: rightComplication,
                    isEnabled = enabled,
                    iconRes = when (rightComplication) {
                        "DYNAMIC" -> R.drawable.rounded_auto_awesome_24
                        "HEART_RATE" -> R.drawable.rounded_favorite_24
                        "STEPS" -> R.drawable.rounded_steps_24
                        "DISTANCE" -> R.drawable.rounded_distance_24
                        "CALORIES" -> R.drawable.rounded_local_fire_department_24
                        "NOTIFICATIONS" -> R.drawable.rounded_notifications_unread_24
                        "NOW_PLAYING" -> R.drawable.rounded_music_note_24
                        "SOUND_MODE" -> R.drawable.rounded_volume_up_24
                        "WATCH_BATTERY" -> R.drawable.rounded_watch_24
                        "PHONE_BATTERY" -> R.drawable.rounded_mobile_24
                        else -> R.drawable.rounded_widgets_24
                    },
                    modifier = Modifier.highlight("watchface_right_complication_title"),
                ) {
                    complicationOptions.forEach { option ->
                        val label = complicationLabels[option] ?: option
                        SegmentedDropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                rightComplication = option
                                prefs.edit().putString("watchface_right_complication", option).apply()
                                DeviceInfoSyncManager.forceSync(context)
                            },
                        )
                    }
                }
            }
        }

        TranslatableText(
            stringResId = R.string.watchface_category_complications,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp),
        )
        RoundedCardContainer(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
        ) {
            IconToggleItem(
                iconRes = R.drawable.rounded_dark_mode_24,
                title = stringResource(R.string.watchface_complications_on_aod_title),
                description = stringResource(R.string.watchface_complications_on_aod_desc),
                isChecked = complicationsOnAod,
                enabled = enabled,
                onCheckedChange = {
                    complicationsOnAod = it
                    prefs.edit().putBoolean("watchface_complications_on_aod", it).apply()
                    DeviceInfoSyncManager.forceSync(context)
                },
                modifier = Modifier.highlight("watchface_complications_on_aod_title"),
            )
        }
    }
}
