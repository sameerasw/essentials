/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: WearOS Companion
 * File: ComplicationsSettingsUI.kt
 * Description: Composable settings screen for configuring WearOS complication preferences.
 */

package com.sameerasw.essentials.ui.features.watch

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.services.DeviceInfoSyncManager
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenuItem
import com.sameerasw.essentials.ui.core.cards.ConfigPickerItem
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.pickers.ColorSpectrumPicker
import com.sameerasw.essentials.ui.core.pickers.SpectrumTone
import com.sameerasw.essentials.ui.modifiers.highlight

@Composable
fun ComplicationsSettingsUI(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
    }

    var glanceBatteryAlerts by remember {
        mutableStateOf(prefs.getBoolean("watchface_glance_battery_alerts", true))
    }
    var glanceTravel by remember {
        mutableStateOf(prefs.getBoolean("watchface_glance_travel", true))
    }
    var glanceEvents by remember {
        mutableStateOf(prefs.getBoolean("watchface_glance_events", true))
    }
    var eventsNowOnly by remember {
        mutableStateOf(prefs.getBoolean("watchface_events_now_only", false))
    }
    var glanceAlarm by remember {
        mutableStateOf(prefs.getBoolean("watchface_glance_alarm", true))
    }
    var showGlow by remember {
        mutableStateOf(prefs.getBoolean("watchface_show_glow", true))
    }
    var materialYou by remember {
        mutableStateOf(prefs.getBoolean("watchface_material_you", false))
    }
    var customColor by remember {
        mutableStateOf(prefs.getString("watchface_custom_color", null))
    }
    var glowStyle by remember {
        mutableStateOf(prefs.getString("watchface_glow_style", "IMAGE") ?: "IMAGE")
    }
    var glowDynamicColor by remember {
        mutableStateOf(prefs.getBoolean("watchface_glow_dynamic_color", true))
    }
    var glowShape by remember {
        mutableStateOf(prefs.getString("watchface_glow_shape", "CIRCLE") ?: "CIRCLE")
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TranslatableText(
            stringResId = R.string.watchface_glance_complications_desc,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp),
        )
        RoundedCardContainer(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
        ) {
            IconToggleItem(
                iconRes = R.drawable.rounded_battery_alert_24,
                title = stringResource(R.string.watchface_glance_comp_battery_alerts_title),
                description = stringResource(R.string.watchface_glance_comp_battery_alerts_desc),
                isChecked = glanceBatteryAlerts,
                onCheckedChange = {
                    glanceBatteryAlerts = it
                    prefs.edit().putBoolean("watchface_glance_battery_alerts", it).apply()
                    DeviceInfoSyncManager.forceSync(context)
                },
                modifier = Modifier.highlight("watchface_glance_comp_battery_alerts_title"),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_distance_24,
                title = stringResource(R.string.watchface_glance_comp_travel_title),
                description = stringResource(R.string.watchface_glance_comp_travel_desc),
                isChecked = glanceTravel,
                onCheckedChange = {
                    glanceTravel = it
                    prefs.edit().putBoolean("watchface_glance_travel", it).apply()
                    DeviceInfoSyncManager.forceSync(context)
                },
                modifier = Modifier.highlight("watchface_glance_comp_travel_title"),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_calendar_today_24,
                title = stringResource(R.string.watchface_glance_comp_events_title),
                description = stringResource(R.string.watchface_glance_comp_events_desc),
                isChecked = glanceEvents,
                onCheckedChange = {
                    glanceEvents = it
                    prefs.edit().putBoolean("watchface_glance_events", it).apply()
                    DeviceInfoSyncManager.forceSync(context)
                },
                modifier = Modifier.highlight("watchface_glance_comp_events_title"),
            )
            val todayLabel = stringResource(R.string.status_glance_calendar_timeframe_today)
            val nowLabel = stringResource(R.string.status_glance_calendar_event_now)
            ConfigPickerItem(
                title = stringResource(R.string.status_glance_calendar_timeframe_title),
                selectedValue = if (eventsNowOnly) nowLabel else todayLabel,
                iconRes = R.drawable.rounded_schedule_24,
                modifier = Modifier.fillMaxWidth().highlight("status_glance_calendar_timeframe_title"),
            ) {
                listOf(false to todayLabel, true to nowLabel).forEach { (nowOnly, label) ->
                    SegmentedDropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            eventsNowOnly = nowOnly
                            prefs.edit().putBoolean("watchface_events_now_only", nowOnly).apply()
                            DeviceInfoSyncManager.forceSync(context)
                        },
                    )
                }
            }
            IconToggleItem(
                iconRes = R.drawable.rounded_alarm_24,
                title = stringResource(R.string.watchface_glance_comp_alarm_title),
                description = stringResource(R.string.watchface_glance_comp_alarm_desc),
                isChecked = glanceAlarm,
                onCheckedChange = {
                    glanceAlarm = it
                    prefs.edit().putBoolean("watchface_glance_alarm", it).apply()
                    DeviceInfoSyncManager.forceSync(context)
                },
                modifier = Modifier.highlight("watchface_glance_comp_alarm_title"),
            )
        }
        RoundedCardContainer(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
        ) {
            IconToggleItem(
                iconRes = R.drawable.rounded_blur_on_24,
                title = stringResource(R.string.watchface_show_glow_title),
                description = stringResource(R.string.watchface_show_glow_desc),
                isChecked = showGlow,
                onCheckedChange = {
                    showGlow = it
                    prefs.edit().putBoolean("watchface_show_glow", it).apply()
                    DeviceInfoSyncManager.forceSync(context)
                },
                modifier = Modifier.highlight("watchface_show_glow_title"),
            )
        }
        Text(
            text = stringResource(R.string.label_color),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp),
        )
        RoundedCardContainer(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
        ) {
            IconToggleItem(
                iconRes = R.drawable.rounded_colorize_24,
                title = stringResource(R.string.duo_material_you_title),
                isChecked = materialYou,
                onCheckedChange = {
                    materialYou = it
                    prefs.edit().putBoolean("watchface_material_you", it).apply()
                    DeviceInfoSyncManager.forceSync(context)
                },
            )
            if (!materialYou) {
                ColorSpectrumPicker(
                    selectedColorHex = customColor ?: "auto",
                    onColorSelected = { hex ->
                        customColor = hex.takeUnless { it.equals("auto", ignoreCase = true) }
                        prefs.edit().putString("watchface_custom_color", customColor).apply()
                        DeviceInfoSyncManager.forceSync(context)
                    },
                    allowAuto = true,
                    autoColor = MaterialTheme.colorScheme.primary,
                    tone = SpectrumTone.PASTEL,
                )
            }
        }
        Text(
            text = stringResource(R.string.watchface_glow_section),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp),
        )
        RoundedCardContainer(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
        ) {
            val imageLabel = stringResource(R.string.activity_icon_source_custom)
            val tintLabel = stringResource(R.string.watchface_glow_style_tint)
            ConfigPickerItem(
                title = stringResource(R.string.settings_section_style),
                selectedValue = if (glowStyle == "TINT") tintLabel else imageLabel,
                iconRes = R.drawable.rounded_brush_24,
                modifier = Modifier.fillMaxWidth(),
            ) {
                listOf("IMAGE" to imageLabel, "TINT" to tintLabel).forEach { (style, label) ->
                    SegmentedDropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            glowStyle = style
                            prefs.edit().putString("watchface_glow_style", style).apply()
                            DeviceInfoSyncManager.forceSync(context)
                        },
                    )
                }
            }
            IconToggleItem(
                iconRes = R.drawable.rounded_palette_24,
                title = stringResource(R.string.island_border_outline_dynamic_title),
                isChecked = glowDynamicColor,
                onCheckedChange = {
                    glowDynamicColor = it
                    prefs.edit().putBoolean("watchface_glow_dynamic_color", it).apply()
                    DeviceInfoSyncManager.forceSync(context)
                },
            )
            if (glowStyle != "TINT") {
                val roundLabel = stringResource(R.string.shape_round)
                val squircleLabel = stringResource(R.string.watchface_glow_shape_squircle)
                ConfigPickerItem(
                    title = stringResource(R.string.watchface_glow_shape_title),
                    selectedValue = if (glowShape == "SQUIRCLE") squircleLabel else roundLabel,
                    iconRes = R.drawable.rounded_rounded_corner_24,
                    modifier = Modifier.fillMaxWidth().highlight("watchface_glow_shape_title"),
                ) {
                    listOf("CIRCLE" to roundLabel, "SQUIRCLE" to squircleLabel).forEach { (shape, label) ->
                        SegmentedDropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                glowShape = shape
                                prefs.edit().putString("watchface_glow_shape", shape).apply()
                                DeviceInfoSyncManager.forceSync(context)
                            },
                        )
                    }
                }
            }
        }
    }
}
