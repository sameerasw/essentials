/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - Hardware
 * File: FlashlightPulseSettingsUI.kt
 * Description: UI component and settings composable for Hardware feature domain.
 */

package com.sameerasw.essentials.ui.features.system

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.AppSelectionSheet
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.ui.modifiers.linkKey
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.viewmodels.MainViewModel

import com.sameerasw.essentials.domain.registry.PermissionRegistry
import com.sameerasw.essentials.ui.core.sheets.PermissionItem
import com.sameerasw.essentials.ui.core.sheets.PermissionsBottomSheet

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FlashlightPulseSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current

    var showAppSelectionSheet by remember { mutableStateOf(false) }
    var showPermissionsSheet by remember { mutableStateOf(false) }
    val isNotificationListenerEnabled by viewModel.isNotificationListenerEnabled

    Column(modifier = modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TranslatableText(
            stringResId = R.string.settings_section_flashlight_pulse,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        RoundedCardContainer {
            IconToggleItem(
                iconRes = R.drawable.rounded_flashlight_on_24,
                title = stringResource(R.string.flashlight_pulse_title),
                isChecked = viewModel.isFlashlightPulseEnabled.value,
                enabled = isNotificationListenerEnabled,
                onDisabledClick = { showPermissionsSheet = true },
                onCheckedChange = { checked ->
                    viewModel.setFlashlightPulseEnabled(checked, context)
                },
                modifier = Modifier.linkKey("flashlight_pulse").highlight(highlightSetting == "flashlight_pulse" || highlightSetting == "flashlight_pulse_enabled"),
            )
            if (viewModel.isFlashlightPulseEnabled.value) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_mobile_text_24,
                    title = stringResource(R.string.flashlight_pulse_facedown_title),
                    isChecked = viewModel.isFlashlightPulseFacedownOnly.value,
                    onCheckedChange = { checked ->
                        viewModel.setFlashlightPulseFacedownOnly(checked, context)
                    },
                    modifier =
                        Modifier.linkKey("flashlight_pulse_facedown").highlight(
                            highlightSetting == "flashlight_pulse_facedown" || highlightSetting == "flashlight_pulse_facedown_only",
                        ),
                )

                IconToggleItem(
                    iconRes = R.drawable.rounded_do_not_disturb_on_24,
                    title = stringResource(R.string.flashlight_pulse_disable_on_dnd_title),
                    isChecked = viewModel.isFlashlightPulseDisableOnDnd.value,
                    onCheckedChange = { checked ->
                        viewModel.setFlashlightPulseDisableOnDnd(checked, context)
                    },
                    modifier = Modifier.highlight("flashlight_pulse_disable_on_dnd", highlightSetting),
                )

                ConfigSliderItem(
                    title = stringResource(R.string.flashlight_pulse_max_brightness),
                    value = viewModel.flashlightPulseMaxIntensity.floatValue,
                    onValueChange = { viewModel.setFlashlightPulseMaxIntensity(it) },
                    valueRange = 0.01f..1f,
                    valueFormatter = { "${Math.round(it * 100)}%" },
                    increment = 0.01f,
                    modifier = Modifier.highlight("flashlight_pulse_max_intensity", highlightSetting),
                )
            }
            IconToggleItem(
                iconRes = R.drawable.rounded_apps_24,
                title = stringResource(R.string.flashlight_pulse_same_as_lighting_title),
                isChecked = viewModel.isFlashlightPulseUseLightingApps.value,
                onCheckedChange = { checked ->
                    viewModel.setFlashlightPulseUseLightingApps(checked, context)
                },
                modifier = Modifier.highlight("flashlight_pulse_same_apps", highlightSetting),
            )
        }

        // App Selection Sheet Button
        Button(
            onClick = {
                HapticUtil.performVirtualKeyHaptic(view)
                showAppSelectionSheet = true
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = viewModel.isFlashlightPulseEnabled.value && !viewModel.isFlashlightPulseUseLightingApps.value,
        ) {
            TranslatableText(R.string.action_select_apps)
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (viewModel.isFlashlightPulseEnabled.value) {
            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.previewFlashlightPulse(context)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                TranslatableText(R.string.flashlight_pulse_preview)
            }
        }

        Spacer(modifier = Modifier.height(80.dp))

        if (showAppSelectionSheet) {
            AppSelectionSheet(
                onDismissRequest = { showAppSelectionSheet = false },
                onLoadApps = { viewModel.loadFlashlightPulseSelectedApps(it) },
                onSaveApps = { ctx, apps -> viewModel.saveFlashlightPulseSelectedApps(ctx, apps) },
                onAppToggle = { ctx, pkg, enabled ->
                    viewModel.updateFlashlightPulseAppEnabled(
                        ctx,
                        pkg,
                        enabled,
                    )
                },
                context = context,
            )
        }

        if (showPermissionsSheet) {
            PermissionsBottomSheet(
                onDismissRequest = { showPermissionsSheet = false },
                featureTitle = R.string.flashlight_pulse_title,
                permissions =
                    listOf(
                        PermissionItem(
                            iconRes = R.drawable.rounded_notifications_unread_24,
                            title = R.string.perm_notif_listener_title,
                            description = R.string.perm_notif_listener_desc_lighting,
                            dependentFeatures = PermissionRegistry.getFeatures("NOTIFICATION_LISTENER"),
                            actionLabel = R.string.perm_action_grant,
                            action = { viewModel.requestNotificationListenerPermission(context) },
                            isGranted = isNotificationListenerEnabled,
                        ),
                    ),
            )
        }
    }
}
