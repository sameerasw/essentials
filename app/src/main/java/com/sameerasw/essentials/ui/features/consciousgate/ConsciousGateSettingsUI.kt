/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - Conscious Gate
 * File: ConsciousGateSettingsUI.kt
 * Description: Composable UI for configuring Conscious Gate's target applications, pause
 * delay, reappear-after-usage timer, countdown style, pause-screen icon/text, and a live
 * preview of the resulting pause screen.
 */

package com.sameerasw.essentials.ui.features.consciousgate

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sameerasw.essentials.R
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.PermissionUtils
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenuItem
import com.sameerasw.essentials.ui.core.cards.ConfigPickerItem
import com.sameerasw.essentials.ui.core.cards.FeatureCard
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.AppSelectionSheet
import com.sameerasw.essentials.ui.core.sheets.PermissionsBottomSheet
import com.sameerasw.essentials.utils.AppUtil
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.PermissionUIHelper
import com.sameerasw.essentials.viewmodels.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val CONSCIOUS_GATE_FEATURE_ID = "Conscious gate"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsciousGateSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightKey: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var isAppSelectionSheetOpen by remember { mutableStateOf(false) }
    var appsReloadTrigger by remember { mutableStateOf(0) }
    var selectedAppLabels by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedAppPackages by remember { mutableStateOf<List<String>>(emptyList()) }
    var isPreviewOpen by remember { mutableStateOf(false) }
    var showPermissionSheet by remember { mutableStateOf(false) }

    val isConsciousGateEnabled by viewModel.isConsciousGateEnabled
    val isUseUsageAccess by viewModel.isUseUsageAccess
    val isAccessibilityEnabled by viewModel.isAccessibilityEnabled
    val isUsageStatsPermissionGranted by viewModel.isUsageStatsPermissionGranted
    val canEnableConsciousGate =
        if (isUseUsageAccess) isUsageStatsPermissionGranted else isAccessibilityEnabled
    val delaySeconds by viewModel.consciousGateDelaySeconds
    val reappearMinutes by viewModel.consciousGateReappearMinutes
    val isConsciousGateFeelEverySecondEnabled by viewModel.isConsciousGateFeelEverySecondEnabled
    val title by viewModel.consciousGateTitle
    val message by viewModel.consciousGateMessage

    LaunchedEffect(appsReloadTrigger) {
        withContext(Dispatchers.IO) {
            val apps =
                viewModel
                    .loadConsciousGateSelectedApps(context)
                    .filter { it.isEnabled }
            val labels = apps.map { AppUtil.getAppLabel(context, it.packageName) }
            val packages = apps.map { it.packageName }
            withContext(Dispatchers.Main) {
                selectedAppLabels = labels
                selectedAppPackages = packages
            }
        }
    }

    val selectedAppsDescription =
        if (selectedAppLabels.isEmpty()) {
            stringResource(R.string.conscious_gate_select_apps_desc)
        } else {
            val shown = selectedAppLabels.take(3)
            val extra = selectedAppLabels.size - shown.size
            if (extra > 0) {
                shown.joinToString(", ") + " " + stringResource(R.string.conscious_gate_selected_apps_more_suffix, extra)
            } else {
                shown.joinToString(", ")
            }
        }

    val delaySecondsOptions = listOf(3, 5, 10)
    val reappearPresetMinutes = listOf(0, 5, 10, 15)
    val reappearPresetLabels =
        listOf(
            stringResource(R.string.conscious_gate_reappear_off),
            stringResource(R.string.conscious_gate_reappear_5min),
            stringResource(R.string.conscious_gate_reappear_10min),
            stringResource(R.string.conscious_gate_reappear_15min),
        )
    val customOptionLabel = stringResource(R.string.conscious_gate_custom_option_label)

    var isDelayCustom by remember { mutableStateOf(delaySeconds !in delaySecondsOptions) }
    var isReappearCustom by remember { mutableStateOf(reappearMinutes !in reappearPresetMinutes) }

    val delaySelectedLabel = stringResource(R.string.conscious_gate_delay_seconds_value, delaySeconds)
    val reappearSelectedLabel =
        if (isReappearCustom) {
            stringResource(R.string.conscious_gate_reappear_minutes_value, reappearMinutes)
        } else {
            reappearPresetMinutes.indexOf(reappearMinutes).let { presetIndex ->
                if (presetIndex >= 0) reappearPresetLabels[presetIndex] else stringResource(R.string.conscious_gate_reappear_minutes_value, reappearMinutes)
            }
        }

    var customDelayText by remember(delaySeconds) { mutableStateOf(delaySeconds.toString()) }
    var customReappearText by remember(reappearMinutes) { mutableStateOf(reappearMinutes.toString()) }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TranslatableText(
            stringResId = R.string.feat_conscious_gate_title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        RoundedCardContainer(
            modifier = Modifier,
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            IconToggleItem(
                iconRes = R.drawable.rounded_pause_24,
                title = stringResource(R.string.conscious_gate_enable_title),
                isChecked = isConsciousGateEnabled,
                onCheckedChange = { enabled ->
                    if (canEnableConsciousGate) {
                        viewModel.setConsciousGateEnabled(enabled, context)
                        if (enabled && !PermissionUtils.canStartFromBackgroundOnXiaomi(context)) showPermissionSheet = true
                    } else {
                        showPermissionSheet = true
                    }
                },
                enabled = canEnableConsciousGate,
                onDisabledClick = { showPermissionSheet = true },
                modifier = Modifier.highlight("conscious_gate_enabled", highlightKey),
            )

            FeatureCard(
                title = stringResource(R.string.conscious_gate_select_apps_title),
                description = selectedAppsDescription,
                iconRes = R.drawable.rounded_apps_24,
                isEnabled = isConsciousGateEnabled,
                showToggle = false,
                hasMoreSettings = true,
                onToggle = {},
                onClick = { isAppSelectionSheetOpen = true },
                modifier = Modifier.highlight("conscious_gate_selected_apps", highlightKey),
            )

            ConfigPickerItem(
                title = stringResource(R.string.conscious_gate_delay_title),
                description = stringResource(R.string.conscious_gate_delay_desc),
                iconRes = R.drawable.rounded_timer_24,
                isEnabled = isConsciousGateEnabled,
                selectedValue = delaySelectedLabel,
                modifier = Modifier.highlight("conscious_gate_delay_seconds", highlightKey),
            ) {
                delaySecondsOptions.forEach { seconds ->
                    SegmentedDropdownMenuItem(
                        text = { TranslatableText(R.string.conscious_gate_delay_seconds_value, formatArgs = listOf(seconds)) },
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            isDelayCustom = false
                            viewModel.setConsciousGateDelaySeconds(seconds)
                        },
                    )
                }
                SegmentedDropdownMenuItem(
                    text = { Text(customOptionLabel) },
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        isDelayCustom = true
                    },
                )
            }

            if (isDelayCustom) {
                ConsciousGateTextFieldRow(
                    value = customDelayText,
                    onValueChange = { newValue ->
                        val filtered = newValue.filter { it.isDigit() }.take(3)
                        customDelayText = filtered
                        filtered.toIntOrNull()?.let { seconds ->
                            if (seconds in 1..999) viewModel.setConsciousGateDelaySeconds(seconds)
                        }
                    },
                    label = stringResource(R.string.conscious_gate_delay_custom_label),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = isConsciousGateEnabled,
                )
            }

            ConfigPickerItem(
                title = stringResource(R.string.conscious_gate_reappear_title),
                description = stringResource(R.string.conscious_gate_reappear_desc),
                iconRes = R.drawable.rounded_lock_clock_24,
                isEnabled = isConsciousGateEnabled,
                selectedValue = reappearSelectedLabel,
                modifier = Modifier.highlight("conscious_gate_reappear_minutes", highlightKey),
            ) {
                reappearPresetMinutes.forEachIndexed { index, minutes ->
                    SegmentedDropdownMenuItem(
                        text = { Text(reappearPresetLabels[index]) },
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            isReappearCustom = false
                            viewModel.setConsciousGateReappearMinutes(minutes)
                        },
                    )
                }
                SegmentedDropdownMenuItem(
                    text = { Text(customOptionLabel) },
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        isReappearCustom = true
                    },
                )
            }

            if (isReappearCustom) {
                ConsciousGateTextFieldRow(
                    value = customReappearText,
                    onValueChange = { newValue ->
                        val filtered = newValue.filter { it.isDigit() }.take(4)
                        customReappearText = filtered
                        filtered.toIntOrNull()?.let { minutes ->
                            if (minutes in 0..1440) viewModel.setConsciousGateReappearMinutes(minutes)
                        }
                    },
                    label = stringResource(R.string.conscious_gate_reappear_custom_label),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = isConsciousGateEnabled,
                )
            }

            IconToggleItem(
                iconRes = R.drawable.rounded_mobile_vibrate_24,
                title = stringResource(R.string.conscious_gate_feel_every_second_title),
                isChecked = isConsciousGateFeelEverySecondEnabled,
                onCheckedChange = { enabled ->
                    viewModel.setConsciousGateFeelEverySecondEnabled(enabled)
                },
                enabled = isConsciousGateEnabled,
                modifier = Modifier.highlight("conscious_gate_feel_every_second", highlightKey),
            )
        }

        TranslatableText(
            stringResId = R.string.conscious_gate_appearance_title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        RoundedCardContainer(modifier = Modifier) {
            ConsciousGateTextFieldRow(
                value = title,
                onValueChange = { viewModel.setConsciousGateTitle(it) },
                label = stringResource(R.string.conscious_gate_title_label),
                placeholder = stringResource(R.string.conscious_gate_default_title),
                singleLine = true,
            )

            ConsciousGateTextFieldRow(
                value = message,
                onValueChange = { viewModel.setConsciousGateMessage(it) },
                label = stringResource(R.string.conscious_gate_message_label),
                placeholder = stringResource(R.string.conscious_gate_default_message),
            )

            FeatureCard(
                title = stringResource(R.string.conscious_gate_preview_button),
                description = null,
                iconRes = R.drawable.round_play_arrow_24,
                isEnabled = isConsciousGateEnabled,
                showToggle = false,
                hasMoreSettings = true,
                onToggle = {},
                onClick = { isPreviewOpen = true },
                modifier = Modifier.highlight("conscious_gate_preview_button", highlightKey),
            )
        }

        TranslatableText(
            stringResId = R.string.conscious_gate_description,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (isPreviewOpen) {
            Dialog(
                onDismissRequest = { isPreviewOpen = false },
                properties =
                    DialogProperties(
                        usePlatformDefaultWidth = false,
                        decorFitsSystemWindows = false,
                    ),
            ) {
                ConsciousGatePreview(
                    title = title.takeIf { it.isNotBlank() } ?: stringResource(R.string.conscious_gate_default_title),
                    message = message.takeIf { it.isNotBlank() } ?: stringResource(R.string.conscious_gate_default_message),
                    targetAppLabel = selectedAppLabels.firstOrNull() ?: stringResource(R.string.conscious_gate_preview_placeholder_app),
                    targetAppPackage = selectedAppPackages.firstOrNull(),
                    delaySeconds = delaySeconds,
                    onExit = { isPreviewOpen = false },
                )
            }
        }

        if (isAppSelectionSheetOpen) {
            AppSelectionSheet(
                onDismissRequest = {
                    isAppSelectionSheetOpen = false
                    appsReloadTrigger++
                },
                onLoadApps = { viewModel.loadConsciousGateSelectedApps(it) },
                onSaveApps = { ctx, apps -> viewModel.saveConsciousGateSelectedApps(ctx, apps) },
                onAppToggle = { ctx, pkg, enabled ->
                    viewModel.updateConsciousGateAppEnabled(ctx, pkg, enabled)
                },
            )
        }

        if (showPermissionSheet) {
            val permissionKeys =
                if (isUseUsageAccess) {
                    listOf("USAGE_STATS", "ACCESSIBILITY", "XIAOMI_BACKGROUND_POPUP")
                } else {
                    listOf("ACCESSIBILITY", "XIAOMI_BACKGROUND_POPUP")
                }
            PermissionsBottomSheet(
                onDismissRequest = {
                    showPermissionSheet = false
                    viewModel.check(context)
                },
                featureTitle = R.string.feat_conscious_gate_title,
                permissions = PermissionUIHelper.getPermissionItems(permissionKeys, context, viewModel),
            )
        }
    }
}

@Composable
private fun ConsciousGateTextFieldRow(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        singleLine = singleLine,
        enabled = enabled,
        keyboardOptions = keyboardOptions,
        shape = MaterialTheme.shapes.large,
        modifier =
            modifier
                .fillMaxWidth()
                .background(
                    color = MaterialTheme.colorScheme.surfaceBright,
                    shape = RoundedCornerShape(MaterialTheme.shapes.extraSmall.bottomEnd),
                ).padding(4.dp),
    )
}
