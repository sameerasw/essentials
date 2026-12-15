/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - Display
 * File: EssentialsOnDisplaySettingsUI.kt
 * Description: UI component and settings composable for Display feature domain.
 */

package com.sameerasw.essentials.ui.features.system

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.pickers.AlbumArtModePicker
import com.sameerasw.essentials.ui.core.sheets.PermissionItem
import com.sameerasw.essentials.ui.core.sheets.PermissionsBottomSheet
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.PermissionUtils
import com.sameerasw.essentials.viewmodels.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EssentialsOnDisplaySettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val context = LocalContext.current
    var showPermissionSheet by remember { androidx.compose.runtime.mutableStateOf(false) }

    val isAccessibilityEnabled by viewModel.isAccessibilityEnabled
    val isNotificationListenerEnabled by viewModel.isNotificationListenerEnabled

    val isPermissionGranted = isAccessibilityEnabled && isNotificationListenerEnabled

    if (showPermissionSheet) {
        PermissionsBottomSheet(
            onDismissRequest = { showPermissionSheet = false },
            featureTitle = R.string.feat_essentials_on_display_title,
            permissions =
                listOf(
                    PermissionItem(
                        iconRes = R.drawable.rounded_settings_accessibility_24,
                        title = R.string.perm_accessibility_title,
                        description = R.string.perm_accessibility_desc_essentials_on_display,
                        dependentFeatures = listOf(R.string.feat_essentials_on_display_title),
                        actionLabel = R.string.perm_action_enable,
                        action = {
                            PermissionUtils.openAccessibilitySettings(context)
                        },
                        isGranted = isAccessibilityEnabled,
                    ),
                    PermissionItem(
                        iconRes = R.drawable.rounded_notifications_unread_24,
                        title = R.string.perm_notif_listener_title,
                        description = R.string.perm_notif_listener_desc_lighting,
                        dependentFeatures = listOf(R.string.feat_essentials_on_display_title),
                        actionLabel = R.string.perm_action_grant,
                        action = { viewModel.requestNotificationListenerPermission(context) },
                        isGranted = isNotificationListenerEnabled,
                    ),
                ),
        )
    }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(16.dp),
    ) {
        RoundedCardContainer {
            IconToggleItem(
                iconRes = R.drawable.rounded_blur_on_24,
                title = stringResource(R.string.feat_essentials_on_display_title),
                description = stringResource(R.string.feat_essentials_on_display_desc),
                isChecked = viewModel.isAmbientMusicGlanceEnabled.value,
                onCheckedChange = { viewModel.setAmbientMusicGlanceEnabled(it) },
                enabled = isPermissionGranted,
                onDisabledClick = { showPermissionSheet = true },
                modifier = Modifier.highlight("enable_essentials_on_display", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_mobile_charge_24,
                title = stringResource(R.string.essentials_on_display_docked_mode_title),
                description = stringResource(R.string.essentials_on_display_docked_mode_desc),
                isChecked = viewModel.isAmbientMusicGlanceDockedModeEnabled.value,
                onCheckedChange = { viewModel.setAmbientMusicGlanceDockedModeEnabled(it) },
                enabled = isPermissionGranted && viewModel.isAmbientMusicGlanceEnabled.value,
                onDisabledClick = { if (!isPermissionGranted) showPermissionSheet = true },
                modifier = Modifier.highlight("essentials_on_display_docked_mode", highlightSetting),
            )

            androidx.compose.animation.AnimatedVisibility(
                visible = viewModel.isAmbientMusicGlanceDockedModeEnabled.value,
                enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut(),
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_notification_sound_24,
                    title = stringResource(R.string.essentials_on_display_respect_notifications_title),
                    description = stringResource(R.string.essentials_on_display_respect_notifications_desc),
                    isChecked = viewModel.isAmbientMusicGlanceRespectNotificationsEnabled.value,
                    onCheckedChange = {
                        viewModel.setAmbientMusicGlanceRespectNotificationsEnabled(
                            it,
                        )
                    },
                    modifier = Modifier.highlight("essentials_on_display_respect_notifications_title", highlightSetting),
                )
            }
        }

        TranslatableText(
            stringResId = R.string.essentials_on_display_album_art_title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        AlbumArtModePicker(
            selectedMode = viewModel.ambientMusicGlanceAlbumArtMode.value,
            onModeSelected = { viewModel.setAmbientMusicGlanceAlbumArtMode(it) },
            modifier = Modifier.highlight("essentials_on_display_album_art", highlightSetting),
        )

        androidx.compose.animation.AnimatedVisibility(
            visible = viewModel.ambientMusicGlanceAlbumArtMode.value == "default",
            enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut(),
        ) {
            Column {
                TranslatableText(
                    stringResId = R.string.label_customization,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                RoundedCardContainer {
                    IconToggleItem(
                        iconRes = R.drawable.outline_interests_24,
                        title = stringResource(R.string.essentials_on_display_random_shapes_title),
                        description = stringResource(R.string.essentials_on_display_random_shapes_desc),
                        isChecked = viewModel.isAmbientMusicGlanceRandomShapesEnabled.value,
                        onCheckedChange = { viewModel.setAmbientMusicGlanceRandomShapesEnabled(it) },
                        modifier = Modifier.highlight("essentials_on_display_random_shapes_title", highlightSetting),
                    )
                }
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = viewModel.ambientMusicGlanceAlbumArtMode.value == "fill",
            enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut(),
        ) {
            Column {
                TranslatableText(
                    stringResId = R.string.essentials_on_display_clock_title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                RoundedCardContainer {
                    ConfigSliderItem(
                        title = stringResource(R.string.label_size),
                        value = viewModel.ambientMusicGlanceClockSize.intValue.toFloat(),
                        onValueChange = { viewModel.setAmbientMusicGlanceClockSize(it.toInt()) },
                        valueRange = 40f..150f,
                        increment = 5f,
                        valueFormatter = { it.toInt().toString() },
                        iconRes = R.drawable.rounded_mobile_text_2_24,
                        modifier = Modifier.highlight("label_size", highlightSetting),
                    )

                    ConfigSliderItem(
                        title = stringResource(R.string.label_weight),
                        value = viewModel.ambientMusicGlanceClockWeight.intValue.toFloat(),
                        onValueChange = { viewModel.setAmbientMusicGlanceClockWeight(it.toInt()) },
                        valueRange = 100f..1000f,
                        increment = 10f,
                        valueFormatter = { it.toInt().toString() },
                        iconRes = R.drawable.rounded_line_weight_24,
                        modifier = Modifier.highlight("label_weight", highlightSetting),
                    )

                    ConfigSliderItem(
                        title = stringResource(R.string.label_width),
                        value = viewModel.ambientMusicGlanceClockWidth.intValue.toFloat(),
                        onValueChange = { viewModel.setAmbientMusicGlanceClockWidth(it.toInt()) },
                        valueRange = 25f..200f,
                        increment = 5f,
                        valueFormatter = { it.toInt().toString() },
                        iconRes = R.drawable.rounded_arrows_outward_24,
                        modifier = Modifier.highlight("label_width", highlightSetting),
                    )

                    ConfigSliderItem(
                        title = stringResource(R.string.label_roundness),
                        value = viewModel.ambientMusicGlanceClockRoundness.intValue.toFloat(),
                        onValueChange = { viewModel.setAmbientMusicGlanceClockRoundness(it.toInt()) },
                        valueRange = 0f..100f,
                        increment = 5f,
                        valueFormatter = { it.toInt().toString() },
                        iconRes = R.drawable.rounded_rounded_corner_24,
                        modifier = Modifier.highlight("label_roundness", highlightSetting),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                RoundedCardContainer {
                    IconToggleItem(
                        iconRes = R.drawable.rounded_battery_android_frame_plus_24,
                        title = stringResource(R.string.essentials_on_display_force_fill_while_charging_title),
                        description = stringResource(R.string.essentials_on_display_force_fill_while_charging_desc),
                        isChecked = viewModel.isAmbientMusicGlanceForceFillWhileChargingEnabled.value,
                        onCheckedChange = {
                            viewModel.setAmbientMusicGlanceForceFillWhileChargingEnabled(
                                it,
                            )
                        },
                        modifier = Modifier.highlight("essentials_on_display_force_fill_while_charging_title", highlightSetting),
                    )
                }
            }
        }
    }
}
