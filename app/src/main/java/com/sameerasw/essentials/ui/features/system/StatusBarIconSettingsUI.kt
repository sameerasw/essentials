/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: System Customization
 * File: StatusBarIconSettingsUI.kt
 * Description: Composable screen for system status bar icon blacklist controls.
 */

package com.sameerasw.essentials.ui.features.system

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.StatusBarIconRegistry
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.pickers.NetworkTypePicker
import com.sameerasw.essentials.ui.core.pickers.SegmentedPicker
import com.sameerasw.essentials.ui.core.sheets.HideStatusBarInfoBottomSheet
import com.sameerasw.essentials.ui.core.sheets.PermissionItem
import com.sameerasw.essentials.ui.core.sheets.PermissionsBottomSheet
import com.sameerasw.essentials.ui.modifiers.CopyLinkHost
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.ui.modifiers.linkKey
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.PermissionUtils
import com.sameerasw.essentials.viewmodels.MainViewModel
import com.sameerasw.essentials.viewmodels.StatusBarIconViewModel

@Composable
fun StatusBarIconSettingsUI(
    viewModel: StatusBarIconViewModel,
    mainViewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val isMasterEnabled = mainViewModel.isStatusBarIconControlEnabled.value
    val isPermissionGranted =
        viewModel.isWriteSecureSettingsEnabled.value || viewModel.isShellPermissionGranted.value
    val hasWriteSettings = viewModel.isWriteSettingsEnabled.value
    val batteryPermissionGranted = isPermissionGranted || hasWriteSettings

    var showPermissionSheet by remember { mutableStateOf(false) }
    var showAdvancedPermissionSheet by remember { mutableStateOf(false) }
    var showLauncherPermissionSheet by remember { mutableStateOf(false) }
    val useUsageAccess = mainViewModel.isUseUsageAccess.value
    val isAppDetectionGranted =
        if (useUsageAccess) mainViewModel.isUsageStatsPermissionGranted.value else mainViewModel.isAccessibilityEnabled.value
    var showHideStatusBarInfo by remember { mutableStateOf(false) }

    // Refresh permission state when composable is shown
    LaunchedEffect(Unit) {
        viewModel.check(context)
    }

    if (showHideStatusBarInfo) {
        HideStatusBarInfoBottomSheet(onDismissRequest = { showHideStatusBarInfo = false })
    }

    // Permission sheet for Smart Data
    if (showPermissionSheet) {
        PermissionsBottomSheet(
            onDismissRequest = { showPermissionSheet = false },
            featureTitle = R.string.smart_data_title,
            permissions =
                listOf(
                    PermissionItem(
                        iconRes = R.drawable.rounded_android_cell_dual_4_bar_24,
                        title = R.string.permission_read_phone_state_title,
                        description = R.string.permission_read_phone_state_desc,
                        dependentFeatures = listOf(R.string.smart_data_title),
                        actionLabel = R.string.permission_grant_action,
                        action = {
                            com.sameerasw.essentials.utils.PermissionUtils.requestPermissionsSafely(
                                context as ComponentActivity,
                                arrayOf(Manifest.permission.READ_PHONE_STATE),
                                1001,
                            )
                        },
                        isGranted =
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.READ_PHONE_STATE,
                            ) == PackageManager.PERMISSION_GRANTED,
                    ),
                ),
        )
    }

    if (showAdvancedPermissionSheet) {
        PermissionsBottomSheet(
            onDismissRequest = { showAdvancedPermissionSheet = false },
            featureTitle = R.string.stb_advanced_flags_title,
            permissions =
                listOf(
                    PermissionItem(
                        iconRes = R.drawable.rounded_adb_24,
                        title = R.string.perm_shizuku_title,
                        description = R.string.perm_shizuku_desc,
                        dependentFeatures = listOf(R.string.stb_advanced_flags_title),
                        actionLabel = R.string.perm_shizuku_install_action,
                        action = {
                            val intent =
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://github.com/rushiranpise/Shizuku-Next"),
                                )
                            context.startActivity(intent)
                        },
                        isGranted = viewModel.isShellPermissionGranted.value,
                    ),
                ),
        )
    }

    if (showLauncherPermissionSheet) {
        PermissionsBottomSheet(
            onDismissRequest = { showLauncherPermissionSheet = false },
            featureTitle = R.string.hide_clock_on_launcher_title,
            permissions =
                listOf(
                    PermissionItem(
                        iconRes = R.drawable.rounded_adb_24,
                        title = R.string.perm_shizuku_title,
                        description = R.string.perm_shizuku_desc,
                        dependentFeatures = listOf(R.string.hide_clock_on_launcher_title),
                        actionLabel = R.string.perm_shizuku_install_action,
                        action = {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/rushiranpise/Shizuku-Next")),
                            )
                        },
                        isGranted = viewModel.isShellPermissionGranted.value,
                    ),
                    PermissionItem(
                        iconRes = if (useUsageAccess) R.drawable.rounded_data_usage_24 else R.drawable.rounded_accessibility_new_24,
                        title = if (useUsageAccess) R.string.perm_usage_stats_title else R.string.perm_accessibility_title,
                        description = if (useUsageAccess) R.string.perm_usage_stats_desc_app_lock else R.string.perm_accessibility_desc_common,
                        dependentFeatures = listOf(R.string.hide_clock_on_launcher_title),
                        actionLabel = if (isAppDetectionGranted) R.string.perm_action_granted else R.string.perm_action_enable,
                        action = {
                            if (useUsageAccess) {
                                PermissionUtils.openUsageStatsSettings(context)
                            } else {
                                PermissionUtils.openAccessibilitySettings(context)
                            }
                        },
                        isGranted = isAppDetectionGranted,
                    ),
                ),
        )
    }

    // Categorized icons
    val categories =
        listOf(
            StatusBarIconRegistry.CAT_CONNECTIVITY,
            StatusBarIconRegistry.CAT_PHONE_NETWORK,
            StatusBarIconRegistry.CAT_AUDIO_MEDIA,
            StatusBarIconRegistry.CAT_SYSTEM_STATUS,
            StatusBarIconRegistry.CAT_OEM_SPECIFIC,
        )

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        RoundedCardContainer {
            IconToggleItem(
                iconRes = R.drawable.rounded_signal_cellular_alt_24,
                title = stringResource(R.string.feat_statusbar_icons_title),
                isChecked = isMasterEnabled,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    mainViewModel.setStatusBarIconControlEnabled(checked, context)
                },
                modifier = Modifier.highlight("feat_statusbar_icons_title", highlightSetting),
            )
        }

        if (isMasterEnabled) {
            // Iterate through categories
            categories.forEach { categoryRes ->
                val iconsInCat =
                    StatusBarIconRegistry.ALL_ICONS.filter { it.categoryRes == categoryRes }
                if (iconsInCat.isNotEmpty()) {
                    TranslatableText(
                        stringResId = categoryRes,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    RoundedCardContainer(
                        modifier = Modifier,
                        spacing = 2.dp,
                        cornerRadius = 24.dp,
                    ) {
                        iconsInCat.forEach { icon ->
                            val isChecked =
                                viewModel.getIconVisibility(icon.id)?.value ?: icon.defaultVisible
                            IconToggleItem(
                                iconRes = icon.iconRes ?: R.drawable.rounded_info_24,
                                title = stringResource(icon.displayNameRes),
                                isChecked = isChecked,
                                onCheckedChange = { checked ->
                                    viewModel.setIconVisibility(icon.id, checked, context)
                                },
                                enabled = isPermissionGranted,
                                infoText =
                                    icon.infoRes
                                        ?.takeIf { Build.VERSION.SDK_INT >= icon.infoMinSdk }
                                        ?.let { stringResource(it) },
                                modifier =
                                    Modifier.linkKey(icon.id).highlight(
                                        highlightSetting == icon.id ||
                                            highlightSetting == context.getString(icon.displayNameRes),
                                    ),
                            )
                        }
                    }
                }
            }

            // Smart Visibility Category
            TranslatableText(
                stringResId = R.string.settings_section_smart_visibility,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            RoundedCardContainer(
                modifier = Modifier,
                spacing = 2.dp,
                cornerRadius = 24.dp,
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_cell_wifi_24,
                    title = stringResource(R.string.smart_wifi_title),
                    description = stringResource(R.string.smart_wifi_desc),
                    isChecked = viewModel.isSmartWiFiEnabled.value,
                    onCheckedChange = { isChecked ->
                        viewModel.setSmartWiFiEnabled(isChecked, context)
                    },
                    enabled = isPermissionGranted && viewModel.isMobileDataVisible.value,
                    modifier = Modifier.highlight("smart_wifi", highlightSetting),
                )

                Box(
                    modifier =
                        Modifier
                            .highlight("smart_data", highlightSetting)
                            .clickable {
                                HapticUtil.performUIHaptic(view)
                                val hasPermission =
                                    ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.READ_PHONE_STATE,
                                    ) == PackageManager.PERMISSION_GRANTED

                                if (!hasPermission) {
                                    showPermissionSheet = true
                                }
                            },
                ) {
                    IconToggleItem(
                        iconRes = R.drawable.rounded_android_cell_dual_5_bar_alert_24,
                        title = stringResource(R.string.smart_data_title),
                        description = stringResource(R.string.smart_data_desc),
                        isChecked = viewModel.isSmartDataEnabled.value,
                        onCheckedChange = { isChecked ->
                            val hasPermission =
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.READ_PHONE_STATE,
                                ) == PackageManager.PERMISSION_GRANTED

                            if (isChecked && !hasPermission) {
                                showPermissionSheet = true
                            } else {
                                viewModel.setSmartDataEnabled(isChecked, context)
                            }
                        },
                        enabled =
                            isPermissionGranted &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.READ_PHONE_STATE,
                                ) == PackageManager.PERMISSION_GRANTED &&
                                viewModel.isMobileDataVisible.value,
                        onDisabledClick = {
                            val hasPermission =
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.READ_PHONE_STATE,
                                ) == PackageManager.PERMISSION_GRANTED

                            if (!hasPermission) {
                                showPermissionSheet = true
                            }
                        },
                        modifier = Modifier.highlight("smart_data_title", highlightSetting),
                    )

                    val isSwitchDisabled =
                        !(
                            isPermissionGranted &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.READ_PHONE_STATE,
                                ) == PackageManager.PERMISSION_GRANTED
                        )

                    if (isSwitchDisabled) {
                        Box(
                            modifier =
                                Modifier
                                    .matchParentSize()
                                    .clickable {
                                        HapticUtil.performUIHaptic(view)
                                        val hasPermission =
                                            ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.READ_PHONE_STATE,
                                            ) == PackageManager.PERMISSION_GRANTED

                                        if (!hasPermission) {
                                            showPermissionSheet = true
                                        }
                                    },
                        )
                    }
                }

                // Network Type Picker (only show when Smart Data is enabled)
                if (viewModel.isSmartDataEnabled.value) {
                    Column {
                        NetworkTypePicker(
                            selectedTypes = viewModel.selectedNetworkTypes.value,
                            onTypesSelected = { selectedTypes ->
                                viewModel.selectedNetworkTypes.value = selectedTypes
                                // Save to preferences
                                val prefs =
                                    context.getSharedPreferences(
                                        "essentials_prefs",
                                        Context.MODE_PRIVATE,
                                    )
                                prefs.edit {
                                    putStringSet(
                                        "selected_network_types",
                                        selectedTypes.map { it.name }.toSet(),
                                    )
                                }
                            },
                        )
                    }
                }
            }

            // Advanced Status Bar Settings
            TranslatableText(
                stringResId = R.string.status_bar_section_advanced,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            RoundedCardContainer(
                modifier = Modifier,
                spacing = 2.dp,
                cornerRadius = 24.dp,
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_nest_clock_farsight_analog_24,
                    title = stringResource(R.string.stb_clock_seconds),
                    isChecked = viewModel.isClockSecondsEnabled.value,
                    onCheckedChange = { checked ->
                        viewModel.setClockSecondsEnabled(checked, context)
                    },
                    enabled = isPermissionGranted,
                    modifier = Modifier.highlight("clock_seconds", highlightSetting),
                )

                CopyLinkHost(modifier = Modifier.fillMaxWidth().background(
                                color = MaterialTheme.colorScheme.surfaceBright,
                                shape =
                                    androidx.compose.foundation.shape.RoundedCornerShape(
                                        MaterialTheme.shapes.extraSmall.bottomEnd,
                                    ),
                            ).highlight("clock_position", highlightSetting)) {
                    Column() {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 16.dp, start = 20.dp, end = 16.dp, bottom = 2.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        ) {
                            TranslatableText(
                                stringResId = R.string.stb_clock_position,
                                style = MaterialTheme.typography.titleSmall,
                                color =
                                    if (isPermissionGranted) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurface.copy(
                                            alpha = 0.38f,
                                        )
                                    },
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            val clockPositionInfo = stringResource(R.string.stb_info_not_effective)
                            IconButton(
                                onClick = {
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    Toast.makeText(context, clockPositionInfo, Toast.LENGTH_LONG).show()
                                },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.rounded_info_24),
                                    contentDescription = clockPositionInfo,
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        SegmentedPicker(
                            items = listOf(1, 2, 3),
                            selectedItem = viewModel.clockPosition.value,
                            onItemSelected = { pos ->
                                viewModel.setClockPosition(pos, context)
                            },
                            labelProvider = { pos ->
                                when (pos) {
                                    1 -> context.getString(R.string.stb_clock_position_left)
                                    2 -> context.getString(R.string.stb_clock_position_center)
                                    3 -> context.getString(R.string.stb_clock_position_right)
                                    else -> ""
                                }
                            },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .then(if (!isPermissionGranted) Modifier.alpha(0.5f) else Modifier).highlight("stb_info_not_effective_picker", highlightSetting),
                        )
                    }
                }

                IconToggleItem(
                    iconRes = R.drawable.rounded_security_24,
                    title = stringResource(R.string.stb_privacy_chip),
                    isChecked = viewModel.isPrivacyChipEnabled.value,
                    onCheckedChange = { checked ->
                        viewModel.setPrivacyChipEnabled(checked, context)
                    },
                    enabled = isPermissionGranted,
                    modifier = Modifier.highlight("privacy_chip", highlightSetting),
                )

                CopyLinkHost(modifier = Modifier.fillMaxWidth().background(
                                color = MaterialTheme.colorScheme.surfaceBright,
                                shape =
                                    androidx.compose.foundation.shape.RoundedCornerShape(
                                        MaterialTheme.shapes.extraSmall.bottomEnd,
                                    ),
                            ).highlight("battery_percentage", highlightSetting)) {
                    Column() {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 16.dp, start = 20.dp, end = 16.dp, bottom = 2.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        ) {
                            TranslatableText(
                                stringResId = R.string.stb_battery_percentage,
                                style = MaterialTheme.typography.titleSmall,
                                color =
                                    if (batteryPermissionGranted) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurface.copy(
                                            alpha = 0.38f,
                                        )
                                    },
                            )
                            if (!viewModel.isShellPermissionGranted.value) {
                                Spacer(modifier = Modifier.weight(1f))
                                TranslatableText(
                                    stringResId = R.string.req_shizuku,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        SegmentedPicker(
                            items = listOf(0, 1, 2), // 0: Never, 1: Always, 2: Charging
                            selectedItem = viewModel.batteryPercentageMode.value,
                            onItemSelected = { mode ->
                                viewModel.setBatteryPercentageMode(mode, context)
                            },
                            labelProvider = { mode ->
                                when (mode) {
                                    0 -> context.getString(R.string.stb_battery_percentage_never)
                                    1 -> context.getString(R.string.stb_battery_percentage_always)
                                    2 -> context.getString(R.string.stb_battery_percentage_charging)
                                    else -> ""
                                }
                            },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .then(if (!batteryPermissionGranted) Modifier.alpha(0.5f) else Modifier).highlight("req_shizuku_picker", highlightSetting),
                        )
                    }
                }
            }

            // Reset All Icons Button
            CopyLinkHost(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp).highlight("reset_icons", highlightSetting)) {
                Button(
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.resetAllIcons(context)
                    },                enabled = isPermissionGranted,
                ) {
                    TranslatableText(R.string.action_reset_all_icons)
                }
            }
        }

        // Advanced Status Bar Flags Section
        TranslatableText(
            stringResId = R.string.stb_advanced_flags_title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val isAdvancedEnabled = viewModel.isShellPermissionGranted.value

        RoundedCardContainer(
            modifier = Modifier,
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            IconToggleItem(
                iconRes = R.drawable.rounded_android_24,
                title = stringResource(R.string.hide_all_system_icons_title),
                description = stringResource(R.string.hide_all_system_icons_desc),
                isChecked = viewModel.isHideSystemIconsEnabled.value ||
                    com.sameerasw.essentials.data.repository.SettingsRepository.ISLAND_HIDE_ICON_SYSTEM in viewModel.islandHiddenIcons.value,
                onCheckedChange = { checked ->
                    if (!isAdvancedEnabled) {
                        showAdvancedPermissionSheet = true
                    } else {
                        viewModel.setAdvancedFlagEnabled(
                            context,
                            StatusBarIconViewModel.PREF_HIDE_SYSTEM_ICONS,
                            checked,
                        )
                    }
                },
                enabled = true,
                onDisabledClick = {
                    if (!isAdvancedEnabled) {
                        showAdvancedPermissionSheet = true
                    }
                },
                modifier = Modifier.highlight("hide_system_icons", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_lock_clock_24,
                title = stringResource(R.string.hide_system_icons_locked_only_title),
                description = stringResource(R.string.hide_system_icons_locked_only_desc),
                isChecked = viewModel.isHideSystemIconsLockedOnlyEnabled.value,
                onCheckedChange = { checked ->
                    if (!isAdvancedEnabled) {
                        showAdvancedPermissionSheet = true
                    } else {
                        viewModel.setAdvancedFlagEnabled(
                            context,
                            StatusBarIconViewModel.PREF_HIDE_SYSTEM_ICONS_LOCKED_ONLY,
                            checked,
                        )
                    }
                },
                enabled = viewModel.isHideSystemIconsEnabled.value,
                onDisabledClick = {
                    if (!isAdvancedEnabled) {
                        showAdvancedPermissionSheet = true
                    }
                },
                modifier = Modifier.highlight("hide_system_icons_locked", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_nest_clock_farsight_analog_24,
                title = stringResource(R.string.hide_clock_title),
                description = stringResource(R.string.hide_clock_desc),
                isChecked = viewModel.isHideClockEnabled.value ||
                    com.sameerasw.essentials.data.repository.SettingsRepository.ISLAND_HIDE_ICON_CLOCK in viewModel.islandHiddenIcons.value,
                onCheckedChange = { checked ->
                    if (!isAdvancedEnabled) {
                        showAdvancedPermissionSheet = true
                    } else {
                        viewModel.setAdvancedFlagEnabled(
                            context,
                            StatusBarIconViewModel.PREF_HIDE_CLOCK,
                            checked,
                        )
                    }
                },
                enabled = true,
                onDisabledClick = {
                    if (!isAdvancedEnabled) {
                        showAdvancedPermissionSheet = true
                    }
                },
                modifier = Modifier.highlight("hide_clock", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_home_24,
                title = stringResource(R.string.hide_clock_on_launcher_title),
                isChecked = viewModel.isHideClockOnLauncherEnabled.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    if (checked && (!isAdvancedEnabled || !isAppDetectionGranted)) {
                        showLauncherPermissionSheet = true
                    } else {
                        viewModel.setHideClockOnLauncherEnabled(context, checked)
                    }
                },
                modifier = Modifier.highlight("hide_clock_on_launcher", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.outline_circle_notifications_24,
                title = stringResource(R.string.hide_notification_icons_title),
                description = stringResource(R.string.hide_notification_icons_desc),
                isChecked = viewModel.isHideNotificationIconsEnabled.value ||
                    com.sameerasw.essentials.data.repository.SettingsRepository.ISLAND_HIDE_ICON_NOTIFICATIONS in viewModel.islandHiddenIcons.value,
                onCheckedChange = { checked ->
                    if (!isAdvancedEnabled) {
                        showAdvancedPermissionSheet = true
                    } else {
                        viewModel.setAdvancedFlagEnabled(
                            context,
                            StatusBarIconViewModel.PREF_HIDE_NOTIFICATION_ICONS,
                            checked,
                        )
                    }
                },
                enabled = true,
                onDisabledClick = {
                    if (!isAdvancedEnabled) {
                        showAdvancedPermissionSheet = true
                    }
                },
                modifier = Modifier.highlight("hide_notifications", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_notifications_off_24,
                title = stringResource(R.string.hide_notification_alerts_title),
                description = stringResource(R.string.hide_notification_alerts_desc),
                isChecked = viewModel.isHideNotificationAlertsEnabled.value ||
                    SettingsRepository.ISLAND_HIDE_ICON_ALERTS in viewModel.islandHiddenIcons.value,
                onCheckedChange = { checked ->
                    if (!isAdvancedEnabled) {
                        showAdvancedPermissionSheet = true
                    } else {
                        viewModel.setAdvancedFlagEnabled(
                            context,
                            StatusBarIconViewModel.PREF_HIDE_NOTIFICATION_ALERTS,
                            checked,
                        )
                    }
                },
                enabled = true,
                onDisabledClick = {
                    if (!isAdvancedEnabled) {
                        showAdvancedPermissionSheet = true
                    }
                },
                modifier = Modifier.highlight("hide_notification_alerts", highlightSetting),
            )
        }

        TranslatableText(
            stringResId = R.string.stb_hide_entire_status_bar_title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        RoundedCardContainer(
            modifier = Modifier,
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            IconToggleItem(
                iconRes = R.drawable.rounded_visibility_off_24,
                title = stringResource(R.string.island_hide_status_bar_title),
                onInfoClick = { showHideStatusBarInfo = true },
                isChecked = mainViewModel.isIslandHideStatusBarInsets.value && isAdvancedEnabled,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    if (checked && !isAdvancedEnabled) {
                        showAdvancedPermissionSheet = true
                    } else {
                        mainViewModel.setIslandHideStatusBarInsets(checked, context)
                    }
                },
                modifier = Modifier.highlight("island_hide_status_bar_insets", highlightSetting),
            )
        }

        TranslatableText(
            stringResId = R.string.status_bar_icons_disclaimer,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
