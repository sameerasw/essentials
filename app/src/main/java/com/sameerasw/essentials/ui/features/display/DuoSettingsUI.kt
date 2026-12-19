/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - Display
 * File: DuoSettingsUI.kt
 * Description: UI settings composable for Duo ambient camera indicator feature.
 */

package com.sameerasw.essentials.ui.features.display

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import com.sameerasw.essentials.ui.core.pickers.SegmentedPicker
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.ui.features.automation.components.ActionPickerHeader
import com.sameerasw.essentials.ui.features.automation.components.copyAction
import com.sameerasw.essentials.ui.features.display.sheets.IslandShadowOptionsBottomSheet
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.diy.ActionRegistry
import com.sameerasw.essentials.domain.model.AppSelection
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.components.CategoryExpandableSection
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.pickers.ColorSwatchPicker
import com.sameerasw.essentials.ui.core.sheets.AppSelectionSheet
import com.sameerasw.essentials.ui.core.sheets.CustomSettingsSheet
import com.sameerasw.essentials.ui.core.sheets.DeviceEffectsSettingsSheet
import com.sameerasw.essentials.ui.core.sheets.DimWallpaperSettingsSheet
import com.sameerasw.essentials.ui.core.sheets.DuoAdaptiveContrastInfoBottomSheet
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.ui.core.sheets.FreezeTagSettingsSheet
import com.sameerasw.essentials.ui.core.sheets.HilightEffectSettingsSheet
import com.sameerasw.essentials.ui.core.sheets.PermissionsBottomSheet
import com.sameerasw.essentials.ui.core.sheets.ScreenOffSettingsSheet
import com.sameerasw.essentials.ui.core.sheets.OpenActivityPicker
import com.sameerasw.essentials.ui.core.sheets.SingleAppSelectionSheet
import com.sameerasw.essentials.ui.core.sheets.SometimesEssentialsSettingsSheet
import com.sameerasw.essentials.ui.core.sheets.SoundModeSettingsSheet
import com.sameerasw.essentials.ui.features.audio.sheets.SetModeSettingsSheet
import com.sameerasw.essentials.ui.features.apps.sheets.KeyboardSelectionSheet
import com.sameerasw.essentials.ui.features.audio.sheets.SetVolumeSettingsSheet
import com.sameerasw.essentials.ui.features.automation.sheets.ExternalAppSettingsSheet
import com.sameerasw.essentials.ui.features.display.sheets.DuoBatteryOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.DuoBatteryPercentageOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.DuoNetworkOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.DuoTimeOptionsBottomSheet
import com.sameerasw.essentials.ui.features.system.LikeSongSettingsSheet
import com.sameerasw.essentials.ui.features.system.RemapActionItem
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.PermissionUIHelper
import com.sameerasw.essentials.utils.ShellUtils
import com.sameerasw.essentials.utils.backdrop.BackdropLumaSampler
import com.sameerasw.essentials.viewmodels.MainViewModel
import androidx.compose.foundation.rememberScrollState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DuoSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val displayConfiguration = androidx.compose.ui.platform.LocalConfiguration.current
    LaunchedEffect(displayConfiguration.screenWidthDp, displayConfiguration.screenHeightDp,
        displayConfiguration.orientation) {
        viewModel.refreshDuoCameraPlacement()
    }

    var requestingPermissionsFor by remember { mutableStateOf<Pair<Int, List<String>>?>(null) }
    var showBatteryOptionsSheet by remember { mutableStateOf(highlightSetting?.startsWith("duo_battery_options_") == true || highlightSetting?.startsWith("battery_color_options_") == true) }
    var showBatteryPercentageOptionsSheet by remember { mutableStateOf(highlightSetting?.startsWith("duo_battery_percentage_options_") == true) }
    var showNetworkOptionsSheet by remember { mutableStateOf(highlightSetting?.startsWith("duo_network_options_") == true) }
    var showTimeOptionsSheet by remember { mutableStateOf(highlightSetting?.startsWith("duo_time_options_") == true) }
    var showMediaAppSelectionSheet by remember { mutableStateOf(false) }
    var showShadowSheet by remember { mutableStateOf(false) }
    if (showShadowSheet) {
        IslandShadowOptionsBottomSheet(viewModel = viewModel, onDismissRequest = { showShadowSheet = false }, showWhen = false)
    }

    var pickingActionForGesture by remember { mutableStateOf<String?>(null) }
    var activeConfigGesture by remember { mutableStateOf<String?>(null) }
    var showSlideModeSheet by remember { mutableStateOf(false) }
    var showContrastInfo by remember { mutableStateOf(false) }

    var showFlashlightOptions by remember { mutableStateOf(false) }
    val showLikeSongOptions = remember { mutableStateOf(false) }

    var showDimSettings by remember { mutableStateOf(false) }
    var showScreenOffSettings by remember { mutableStateOf(false) }
    var showDeviceEffectsSettings by remember { mutableStateOf(false) }
    var showSoundModeSettings by remember { mutableStateOf(false) }
    var showSetModeSettings by remember { mutableStateOf(false) }
    var showSometimesEssentialsSettings by remember { mutableStateOf(false) }
    var showFreezeTagSettings by remember { mutableStateOf(false) }
    var showOpenAppSettings by remember { mutableStateOf(false) }
    var showExternalAppSettings by remember { mutableStateOf(false) }
    var showOpenActivitySettings by remember { mutableStateOf(false) }
    var showFreezeAppsSettings by remember { mutableStateOf(false) }
    var temporarySelectedAppsForAction by remember { mutableStateOf<List<String>>(emptyList()) }
    var showSetKeyboardSheet by remember { mutableStateOf(false) }
    var showCustomSettingsSettings by remember { mutableStateOf(false) }
    var showSetVolumeSettings by remember { mutableStateOf(false) }
    var showHilightSettings by remember { mutableStateOf(false) }
    var configAction by remember { mutableStateOf<Action?>(null) }

    var showPermissionSheet by remember { mutableStateOf(false) }
    var permissionKeysToShow by remember { mutableStateOf<List<String>>(emptyList()) }
    var permissionFeatureTitle by remember { mutableStateOf<Any>("") }

    LaunchedEffect(Unit) {
        viewModel.check(context)
    }

    fun getMissingPermissionsHelper(action: Action?): List<String> {
        if (action == null) return emptyList()
        val resolvedPermissions = action.permissions.map { permKey ->
            if (permKey == "SHIZUKU" || permKey == "ROOT") {
                if (ShellUtils.isRootEnabled(context)) "ROOT" else "SHIZUKU"
            } else {
                permKey
            }
        }.distinct()

        return resolvedPermissions.filter { permKey ->
            when (permKey) {
                "SHIZUKU" -> !viewModel.isShizukuPermissionGranted.value
                "ROOT" -> !viewModel.isRootPermissionGranted.value
                "WRITE_SETTINGS" -> !viewModel.isWriteSettingsEnabled.value
                "NOTIFICATION_POLICY" -> !viewModel.isNotificationPolicyAccessGranted.value
                "WRITE_SECURE_SETTINGS" -> !viewModel.isWriteSecureSettingsEnabled.value
                "DRAW_OVERLAYS" -> !viewModel.isOverlayPermissionGranted.value
                "ACCESSIBILITY" -> !viewModel.isAccessibilityEnabled.value
                else -> false
            }
        }
    }

    fun applyActionForGesture(gesture: String?, action: Action?) {
        when (gesture) {
            "tap" -> viewModel.setDuoTapAction(action)
            "double_tap" -> viewModel.setDuoDoubleTapAction(action)
            "long_press" -> viewModel.setDuoLongPressAction(action)
            "swipe_down" -> viewModel.setDuoSwipeDownAction(action)
        }
    }

    if (requestingPermissionsFor != null) {
        val (featureTitle, permKeys) = requestingPermissionsFor!!
        val permissionItems = PermissionUIHelper.getPermissionItems(permKeys, context, viewModel)
        PermissionsBottomSheet(
            onDismissRequest = {
                requestingPermissionsFor = null
                viewModel.check(context)
            },
            featureTitle = featureTitle,
            permissions = permissionItems,
        )
    }

    if (showContrastInfo) {
        DuoAdaptiveContrastInfoBottomSheet(onDismissRequest = { showContrastInfo = false })
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            IconToggleItem(
                iconRes = R.drawable.rounded_motion_play_24,
                title = stringResource(R.string.duo_enable_title),
                description = stringResource(R.string.duo_enable_desc),
                isChecked = viewModel.isDuoEnabled.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    if (checked && !viewModel.isAccessibilityEnabled.value) {
                        requestingPermissionsFor = Pair(R.string.duo_title, listOf("ACCESSIBILITY"))
                    } else {
                        viewModel.setDuoEnabled(checked)
                    }
                },
                modifier = Modifier.highlight("duo_enabled", highlightSetting),
            )
        }

        TranslatableText(
            stringResId = R.string.duo_section_position,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )

        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            if (viewModel.isFoldableCameraDevice.value) {
                TranslatableText(
                    stringResId = R.string.foldable_camera_profile_hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_center_focus_strong_24,
                    title = stringResource(R.string.foldable_orientation_profiles_title),
                    isChecked = viewModel.isDuoOrientationProfiles.value,
                    onCheckedChange = { viewModel.setDuoOrientationProfiles(it) },
                    modifier = Modifier.highlight("foldable_orientation_profiles_title", highlightSetting),
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_visibility_off_24,
                    title = stringResource(R.string.foldable_hide_current_orientation_title),
                    isChecked = viewModel.isDuoHiddenInCurrentOrientation.value,
                    onCheckedChange = { viewModel.setDuoHiddenInCurrentOrientation(it) },
                    modifier = Modifier.highlight("foldable_hide_current_orientation_title", highlightSetting),
                )
            }
            IconToggleItem(
                iconRes = R.drawable.rounded_center_focus_strong_24,
                title = stringResource(R.string.duo_auto_detect_title),
                description = stringResource(R.string.duo_auto_detect_desc),
                isChecked = viewModel.isDuoAutoDetect.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setDuoAutoDetect(checked)
                },
                modifier = Modifier.highlight("duo_use_auto_detect", highlightSetting),
            )

            AnimatedVisibility(
                visible = !viewModel.isDuoAutoDetect.value,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ConfigSliderItem(
                        title = stringResource(R.string.duo_camera_offset_x_title),
                        value = viewModel.duoCameraOffsetX.floatValue,
                        onValueChange = {
                            HapticUtil.performUIHaptic(view)
                            viewModel.setDuoCameraOffsetX(it)
                        },
                        valueRange = 0f..100f,
                        increment = 1f,
                        iconRes = R.drawable.rounded_border_left_24,
                        valueFormatter = { "${it.toInt()}%" },
                        modifier = Modifier.highlight("duo_camera_offset_x_title", highlightSetting),
                    )
                    ConfigSliderItem(
                        title = stringResource(R.string.duo_camera_offset_y_title),
                        value = viewModel.duoCameraOffsetY.floatValue,
                        onValueChange = {
                            HapticUtil.performUIHaptic(view)
                            viewModel.setDuoCameraOffsetY(it)
                        },
                        valueRange = 0f..20f,
                        increment = 0.5f,
                        iconRes = R.drawable.rounded_border_top_24,
                        valueFormatter = { "%.1f%%".format(it) },
                        modifier = Modifier.highlight("duo_camera_offset_y_title", highlightSetting),
                    )
                }
            }

            AnimatedVisibility(
                visible = viewModel.hasMultipleDuoDisplays.value,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                TranslatableText(
                    stringResId = R.string.duo_per_display_hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            ConfigSliderItem(
                title = stringResource(R.string.duo_camera_size_title),
                value = viewModel.duoCameraSize.floatValue,
                onValueChange = {
                    HapticUtil.performUIHaptic(view)
                    viewModel.setDuoCameraSize(it)
                },
                valueRange = 0.05f..2.0f,
                increment = 0.05f,
                iconRes = R.drawable.rounded_arrows_outward_24,
                valueFormatter = { "%.2fx".format(it) },
                modifier = Modifier.highlight("duo_camera_size_title", highlightSetting),
            )
        }

        TranslatableText(
            stringResId = R.string.duo_section_style,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )

        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            ConfigSliderItem(
                title = stringResource(R.string.duo_ring_radius_title),
                value = viewModel.duoRingRadius.floatValue,
                onValueChange = {
                    HapticUtil.performUIHaptic(view)
                    viewModel.setDuoRingRadius(it)
                },
                valueRange = 0.1f..1.6f,
                increment = 0.05f,
                iconRes = R.drawable.rounded_circle_24,
                valueFormatter = { "%.2fx".format(it) },
                modifier = Modifier.highlight("duo_ring_radius_title", highlightSetting),
            )
            ConfigSliderItem(
                title = stringResource(R.string.duo_arc_thickness_title),
                value = viewModel.duoArcThickness.floatValue,
                onValueChange = {
                    HapticUtil.performUIHaptic(view)
                    viewModel.setDuoArcThickness(it)
                },
                valueRange = 0.5f..10f,
                increment = 0.5f,
                iconRes = R.drawable.rounded_line_weight_24,
                valueFormatter = { if (it % 1f == 0f) "${it.toInt()} dp" else "%.1f dp".format(it) },
                modifier = Modifier.highlight("duo_arc_thickness_title", highlightSetting),
            )
            ConfigSliderItem(
                title = stringResource(R.string.duo_dot_size_title),
                value = viewModel.duoDotSize.floatValue,
                onValueChange = {
                    HapticUtil.performUIHaptic(view)
                    viewModel.setDuoDotSize(it)
                },
                valueRange = 0.5f..8f,
                increment = 0.5f,
                iconRes = R.drawable.rounded_circles_24,
                valueFormatter = { if (it % 1f == 0f) "${it.toInt()} dp" else "%.1f dp".format(it) },
                modifier = Modifier.highlight("duo_dot_size_title", highlightSetting),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_circle_24,
                title = stringResource(R.string.duo_outline_title),
                isChecked = viewModel.isDuoOutline.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setDuoOutline(checked)
                },
                modifier = Modifier.highlight("duo_outline", highlightSetting),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_tonality_24,
                title = stringResource(R.string.duo_shadow_title),
                isChecked = viewModel.isDuoShadow.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setDuoShadow(checked)
                },
                onSettingsClick = { showShadowSheet = true },
                modifier = Modifier.highlight("duo_shadow", highlightSetting),
            )
            AnimatedVisibility(
                visible = viewModel.isDuoOutline.value,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall)
                                .padding(top = 12.dp),
                    ) {
                        TranslatableText(
                            stringResId = R.string.duo_outline_color_title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        val autoLabel = stringResource(R.string.duo_outline_color_auto)
                        val darkLabel = stringResource(R.string.duo_outline_color_dark)
                        val lightLabel = stringResource(R.string.duo_outline_color_light)
                        SegmentedPicker(
                            items = listOf(0, 1, 2),
                            selectedItem = viewModel.duoOutlineColorMode.intValue,
                            onItemSelected = {
                                HapticUtil.performVirtualKeyHaptic(view)
                                viewModel.setDuoOutlineColorMode(it)
                            },
                            labelProvider = {
                                when (it) {
                                    1 -> darkLabel
                                    2 -> lightLabel
                                    else -> autoLabel
                                }
                            },
                            title = R.string.duo_outline_color_title,
                            modifier = Modifier.fillMaxWidth().highlight("duo_outline_color_light_picker", highlightSetting),
                        )
                    }
                    ConfigSliderItem(
                        title = stringResource(R.string.duo_outline_thickness_title),
                        value = viewModel.duoOutlineThickness.floatValue,
                        onValueChange = {
                            HapticUtil.performUIHaptic(view)
                            viewModel.setDuoOutlineThickness(it)
                        },
                        valueRange = 0.5f..6f,
                        increment = 0.5f,
                        iconRes = R.drawable.rounded_line_weight_24,
                        valueFormatter = { if (it % 1f == 0f) "${it.toInt()} dp" else "%.1f dp".format(it) },
                        modifier = Modifier.highlight("duo_outline_thickness_title", highlightSetting),
                    )
                    ConfigSliderItem(
                        title = stringResource(R.string.duo_outline_opacity_title),
                        value = viewModel.duoOutlineOpacity.floatValue,
                        onValueChange = {
                            HapticUtil.performUIHaptic(view)
                            viewModel.setDuoOutlineOpacity(it)
                        },
                        valueRange = 0.1f..1f,
                        increment = 0.05f,
                        iconRes = R.drawable.rounded_circle_24,
                        valueFormatter = { "${(it * 100).roundToInt()}%" },
                        modifier = Modifier.highlight("duo_outline_opacity_title", highlightSetting),
                    )
                }
            }
        }

        TranslatableText(
            stringResId = R.string.duo_section_what_to_show,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )

        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            IconToggleItem(
                iconRes = R.drawable.rounded_battery_charging_60_24,
                title = stringResource(R.string.duo_show_battery_title),
                isChecked = viewModel.isDuoShowBattery.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setDuoShowBattery(checked)
                },
                onSettingsClick = {
                    showBatteryOptionsSheet = true
                },
                modifier = Modifier.highlight("duo_show_battery", highlightSetting),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_battery_android_frame_6_24,
                title = stringResource(R.string.duo_show_battery_percentage_title),
                isChecked = viewModel.isDuoShowBatteryPercentage.value,
                enabled = viewModel.isDuoShowBattery.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setDuoShowBatteryPercentage(checked)
                },
                onSettingsClick = {
                    showBatteryPercentageOptionsSheet = true
                },
                modifier = Modifier.highlight("duo_show_battery_percentage", highlightSetting),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_signal_cellular_alt_24,
                title = stringResource(R.string.duo_show_networks_title),
                isChecked = viewModel.isDuoShowNetworks.value,
                enabled = viewModel.isDuoShowBattery.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setDuoShowNetworks(checked)
                },
                onSettingsClick = {
                    showNetworkOptionsSheet = true
                },
                modifier = Modifier.highlight("duo_show_networks", highlightSetting),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_schedule_24,
                title = stringResource(R.string.duo_show_time_title),
                isChecked = viewModel.isDuoShowTime.value,
                enabled = viewModel.isDuoShowBattery.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setDuoShowTime(checked)
                },
                onSettingsClick = {
                    showTimeOptionsSheet = true
                },
                modifier = Modifier.highlight("duo_show_time", highlightSetting),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_motion_play_24,
                title = stringResource(R.string.duo_show_media_title),
                isChecked = viewModel.isDuoShowMedia.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    if (checked && !viewModel.isNotificationListenerEnabled.value) {
                        requestingPermissionsFor = Pair(R.string.duo_title, listOf("NOTIFICATION_LISTENER"))
                    } else {
                        viewModel.setDuoShowMedia(checked)
                    }
                },
                onSettingsClick = {
                    showMediaAppSelectionSheet = true
                },
                modifier = Modifier.highlight("duo_show_media", highlightSetting),
            )
            AnimatedVisibility(
                visible = viewModel.isDuoShowMedia.value,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_rotate_right_24,
                    title = stringResource(R.string.duo_rotate_album_art_title),
                    isChecked = viewModel.isDuoRotateAlbumArt.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setDuoRotateAlbumArt(checked)
                    },
                    modifier = Modifier.highlight("duo_rotate_album_art", highlightSetting),
                )
            }
            IconToggleItem(
                iconRes = R.drawable.rounded_downloading_24,
                title = stringResource(R.string.duo_show_progress_title),
                isChecked = viewModel.isDuoShowProgress.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    if (checked && !viewModel.isNotificationListenerEnabled.value) {
                        requestingPermissionsFor = Pair(R.string.duo_title, listOf("NOTIFICATION_LISTENER"))
                    } else {
                        viewModel.setDuoShowProgress(checked)
                    }
                },
                modifier = Modifier.highlight("duo_show_progress", highlightSetting),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_flashlight_on_24,
                title = stringResource(R.string.duo_show_flashlight_title),
                isChecked = viewModel.isDuoShowFlashlight.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setDuoShowFlashlight(checked)
                },
                modifier = Modifier.highlight("duo_show_flashlight", highlightSetting),
            )
        }

        TranslatableText(
            stringResId = R.string.duo_section_behavior,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )

        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            IconToggleItem(
                iconRes = R.drawable.rounded_colorize_24,
                title = stringResource(R.string.duo_match_island_colors_title),
                isChecked = viewModel.isDuoMatchIslandColors.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setDuoMatchIslandColors(checked)
                },
                modifier = Modifier.highlight("duo_match_island_colors", highlightSetting),
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val isContrastSupported = BackdropLumaSampler.isSupported(context)
                val hasShellPermission =
                    if (ShellUtils.isRootEnabled(context)) {
                        viewModel.isRootPermissionGranted.value
                    } else {
                        viewModel.isShizukuPermissionGranted.value
                    }
                IconToggleItem(
                    iconRes = R.drawable.rounded_invert_colors_24,
                    title = stringResource(R.string.duo_adaptive_contrast_title),
                    isChecked = viewModel.isDuoAdaptiveContrast.value && isContrastSupported && hasShellPermission,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        when {
                            !isContrastSupported -> showContrastInfo = true
                            checked && !hasShellPermission ->
                                requestingPermissionsFor =
                                    Pair(
                                        R.string.duo_adaptive_contrast_title,
                                        listOf(if (ShellUtils.isRootEnabled(context)) "ROOT" else "SHIZUKU"),
                                    )
                            else -> viewModel.setDuoAdaptiveContrast(checked)
                        }
                    },
                    onInfoClick = { showContrastInfo = true },
                    modifier = Modifier.highlight("duo_adaptive_contrast", highlightSetting),
                )
            }
            IconToggleItem(
                iconRes = R.drawable.rounded_palette_24,
                title = stringResource(R.string.duo_material_you_title),
                isChecked = viewModel.isDuoUseMaterialYou.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setDuoUseMaterialYou(checked)
                },
                modifier = Modifier.highlight("duo_use_material_you", highlightSetting),
            )
            AnimatedVisibility(
                visible = !viewModel.isDuoUseMaterialYou.value,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                ColorSwatchPicker(
                    selectedColorHex = viewModel.duoCustomColor.value,
                    onColorSelected = { hex ->
                        viewModel.setDuoCustomColor(hex)
                    },
                )
            }
            IconToggleItem(
                iconRes = R.drawable.rounded_pinch_24,
                title = stringResource(R.string.island_hide_on_shade_title),
                isChecked = viewModel.isDuoHideOnShade.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setDuoHideOnShade(checked)
                },
                modifier = Modifier.highlight("duo_hide_on_shade", highlightSetting),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_fullscreen_portrait_24,
                title = stringResource(R.string.keep_in_full_screen_title),
                isChecked = viewModel.isDuoKeepInFullscreen.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setDuoKeepInFullscreen(checked)
                },
                modifier = Modifier.highlight("duo_keep_in_fullscreen", highlightSetting),
            )
            val areUnsupportedFeaturesEnabled = viewModel.isEnableUnsupportedFeatures.value
            IconToggleItem(
                iconRes = R.drawable.rounded_mobile_off_24,
                title = stringResource(R.string.duo_hide_when_screen_off_title),
                isChecked = if (areUnsupportedFeaturesEnabled) viewModel.isDuoHideWhenScreenOff.value else true,
                enabled = areUnsupportedFeaturesEnabled,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setDuoHideWhenScreenOff(checked)
                },
                modifier = Modifier.highlight("duo_hide_when_screen_off", highlightSetting),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_nightlight_24,
                title = stringResource(R.string.duo_hide_when_screen_off_only_idle_title),
                isChecked = if (areUnsupportedFeaturesEnabled) viewModel.isDuoHideWhenScreenOffOnlyIdle.value else false,
                enabled = areUnsupportedFeaturesEnabled && viewModel.isDuoHideWhenScreenOff.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setDuoHideWhenScreenOffOnlyIdle(checked)
                },
                modifier = Modifier.highlight("duo_hide_when_screen_off_only_idle", highlightSetting),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_mobile_lock_portrait_24,
                title = stringResource(R.string.duo_hide_when_locked_title),
                isChecked = viewModel.isDuoHideWhenLocked.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setDuoHideWhenLocked(checked)
                },
                modifier = Modifier.highlight("duo_hide_when_locked", highlightSetting),
            )
        }

        if (!viewModel.isEnableUnsupportedFeatures.value) {
            TranslatableText(
                stringResId = R.string.duo_aod_burn_in_protection_desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
            )
        }

        TranslatableText(
            stringResId = R.string.duo_section_actions,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )

        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            AnimatedVisibility(
                visible = viewModel.isDuoKeepInFullscreen.value,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_do_not_touch_24,
                    title = stringResource(R.string.disable_interactions_in_full_screen_title),
                    isChecked = viewModel.isDuoDisableInteractionsInFullscreen.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setDuoDisableInteractionsInFullscreen(checked)
                    },
                    modifier = Modifier.highlight("duo_disable_interactions_in_fullscreen", highlightSetting),
                )
            }
            val tapAction = viewModel.duoTapAction.value
            val tapForBriefActive = viewModel.isDuoIslandCombined.value && viewModel.isDuoTapForBrief.value
            IconToggleItem(
                iconRes = R.drawable.rounded_pan_tool_alt_24,
                title = stringResource(R.string.duo_action_tap_title),
                description = tapAction?.let { stringResource(it.title) } ?: stringResource(R.string.duo_action_none),
                showToggle = false,
                enabled = !tapForBriefActive,
                onClick = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    pickingActionForGesture = "tap"
                },
                modifier = Modifier.highlight("duo_tap_action", highlightSetting),
            )

            AnimatedVisibility(
                visible = viewModel.isDuoIslandCombined.value,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_calendar_today_24,
                    title = stringResource(R.string.duo_tap_for_brief_title),
                    isChecked = viewModel.isDuoTapForBrief.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setDuoTapForBrief(checked)
                    },
                    modifier = Modifier.highlight("duo_tap_for_brief", highlightSetting),
                )
            }

            val doubleTapAction = viewModel.duoDoubleTapAction.value
            IconToggleItem(
                iconRes = R.drawable.rounded_touch_app_24,
                title = stringResource(R.string.duo_action_double_tap_title),
                description = doubleTapAction?.let { stringResource(it.title) } ?: stringResource(R.string.duo_action_none),
                showToggle = false,
                onClick = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    pickingActionForGesture = "double_tap"
                },
                modifier = Modifier.highlight("duo_double_tap_action", highlightSetting),
            )

            val longPressAction = viewModel.duoLongPressAction.value
            IconToggleItem(
                iconRes = R.drawable.rounded_front_hand_24,
                title = stringResource(R.string.duo_action_long_press_title),
                description = longPressAction?.let { stringResource(it.title) } ?: stringResource(R.string.duo_action_none),
                showToggle = false,
                onClick = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    pickingActionForGesture = "long_press"
                },
                modifier = Modifier.highlight("duo_long_press_action", highlightSetting),
            )

            val swipeDownAction = viewModel.duoSwipeDownAction.value
            IconToggleItem(
                iconRes = R.drawable.rounded_south_24,
                title = stringResource(R.string.duo_action_swipe_down_title),
                description = swipeDownAction?.let { stringResource(it.title) } ?: stringResource(R.string.duo_action_none),
                showToggle = false,
                onClick = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    pickingActionForGesture = "swipe_down"
                },
                modifier = Modifier.highlight("duo_swipe_down_action", highlightSetting),
            )

            val baseSlideDescription = when (viewModel.duoSlideMode.value) {
                "volume" -> stringResource(R.string.duo_action_horizontal_slide_volume)
                "brightness" -> stringResource(R.string.duo_action_horizontal_slide_brightness)
                "sound_mode" -> stringResource(R.string.duo_action_horizontal_slide_sound_mode)
                else -> stringResource(R.string.duo_action_horizontal_slide_none)
            }
            val slideModeDescription = if (viewModel.isDuoSlideTrack.value) {
                if (viewModel.duoSlideMode.value != "none") {
                    "$baseSlideDescription • " + stringResource(R.string.duo_action_horizontal_slide_track)
                } else {
                    stringResource(R.string.duo_action_horizontal_slide_track)
                }
            } else {
                baseSlideDescription
            }
            IconToggleItem(
                iconRes = R.drawable.rounded_compare_arrows_24,
                title = stringResource(R.string.duo_action_horizontal_slide_title),
                description = slideModeDescription,
                showToggle = false,
                onClick = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    showSlideModeSheet = true
                },
                modifier = Modifier.highlight("duo_slide_mode", highlightSetting),
            )

            val isMirrorableMode = viewModel.isDuoSlideTrack.value || viewModel.duoSlideMode.value == "sound_mode"
            AnimatedVisibility(
                visible = isMirrorableMode,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_compare_arrows_24,
                    title = stringResource(R.string.duo_slide_mirror_direction_title),
                    isChecked = viewModel.isDuoSlideInvertDirection.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setDuoSlideInvertDirection(checked)
                    },
                    modifier = Modifier.highlight("duo_slide_invert_direction", highlightSetting),
                )
            }
        }

        AnimatedVisibility(
            visible = viewModel.isDuoEnabled.value && viewModel.isIslandEnabled.value,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            RoundedCardContainer(
                spacing = 2.dp,
                cornerRadius = 24.dp,
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_link_24,
                    title = stringResource(R.string.duo_combine_with_island),
                    isChecked = viewModel.isDuoIslandCombined.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setDuoIslandCombined(checked)
                    },
                    modifier = Modifier.highlight("duo_island_combined", highlightSetting),
                )
                DuoIslandCombineModePicker(viewModel)
            AnimatedVisibility(
                visible = !viewModel.isDuoIslandCombined.value && viewModel.isIslandDismissible.value,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_visibility_24,
                    title = stringResource(R.string.duo_show_when_island_dismissed_title),
                    isChecked = viewModel.isDuoShowWhenIslandDismissed.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setDuoShowWhenIslandDismissed(checked)
                    },
                    modifier = Modifier.highlight("duo_show_when_island_dismissed", highlightSetting),
                )
            }
            }
        }
    }

    if (showSlideModeSheet) {
        EssentialsBottomSheet(
            onDismissRequest = { showSlideModeSheet = false },
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TranslatableText(
                    stringResId = R.string.duo_action_horizontal_slide_title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                RoundedCardContainer(spacing = 2.dp) {
                    val modes = listOf(
                        Triple("none", R.string.duo_action_horizontal_slide_none, R.drawable.rounded_do_not_disturb_on_24),
                        Triple("volume", R.string.duo_action_horizontal_slide_volume, R.drawable.rounded_volume_up_24),
                        Triple("brightness", R.string.duo_action_horizontal_slide_brightness, R.drawable.rounded_brightness_6_24),
                        Triple("sound_mode", R.string.duo_action_horizontal_slide_sound_mode, R.drawable.rounded_mobile_sound_24),
                    )

                    modes.forEach { (modeKey, titleRes, iconRes) ->
                        RemapActionItem(
                            title = stringResource(titleRes),
                            iconRes = iconRes,
                            isSelected = viewModel.duoSlideMode.value == modeKey,
                            onClick = {
                                viewModel.setDuoSlideMode(modeKey)
                                showSlideModeSheet = false
                            },
                        )
                    }
                }

                RoundedCardContainer(spacing = 2.dp) {
                    IconToggleItem(
                        iconRes = R.drawable.rounded_skip_next_24,
                        title = stringResource(R.string.duo_action_horizontal_slide_track),
                        description = stringResource(R.string.duo_action_horizontal_slide_track_desc),
                        isChecked = viewModel.isDuoSlideTrack.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setDuoSlideTrackEnabled(checked)
                        },
                        modifier = Modifier.highlight("duo_action_horizontal_slide_track", highlightSetting),
                    )
                }
            }
        }
    }

    if (pickingActionForGesture != null) {
        val currentGesture = pickingActionForGesture
        val currentAction = when (currentGesture) {
            "tap" -> viewModel.duoTapAction.value
            "double_tap" -> viewModel.duoDoubleTapAction.value
            "long_press" -> viewModel.duoLongPressAction.value
            "swipe_down" -> viewModel.duoSwipeDownAction.value
            else -> null
        }

        EssentialsBottomSheet(
            onDismissRequest = { pickingActionForGesture = null },
            scrollState = rememberScrollState(),
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ActionPickerHeader(
                    categories = remember { ActionRegistry.getCategories() },
                    onPaste = { action ->
                        applyActionForGesture(currentGesture, action)
                        pickingActionForGesture = null
                        val missing = getMissingPermissionsHelper(action)
                        if (missing.isNotEmpty()) {
                            permissionKeysToShow = missing
                            permissionFeatureTitle = action.title
                            showPermissionSheet = true
                        }
                    },
                ) {
                    TranslatableText(
                        stringResId = R.string.duo_action_pick_title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                RoundedCardContainer(spacing = 2.dp) {
                    RemapActionItem(
                        title = stringResource(R.string.duo_action_none),
                        isSelected = currentAction == null,
                        onClick = {
                            applyActionForGesture(currentGesture, null)
                            pickingActionForGesture = null
                        },
                        iconRes = R.drawable.rounded_do_not_disturb_on_24,
                    )
                }

                val actionCategories = remember {
                    ActionRegistry.getCategories()
                }

                var expandedActionCategory by remember {
                    mutableStateOf<Int?>(
                        actionCategories.firstOrNull { category ->
                            category.actions.any { currentAction != null && it::class == currentAction::class }
                        }?.titleRes ?: actionCategories.firstOrNull()?.titleRes
                    )
                }

                actionCategories.forEach { category ->
                    CategoryExpandableSection(
                        title = stringResource(category.titleRes),
                        itemCount = category.actions.size,
                        isExpanded = expandedActionCategory == category.titleRes,
                        onToggleExpand = {
                            expandedActionCategory =
                                if (expandedActionCategory == category.titleRes) null else category.titleRes
                        },
                    ) {
                        category.actions.forEach { action ->
                            val resolvedAction =
                                if (currentAction != null && currentAction::class == action::class) currentAction else action
                            val isSelected =
                                currentAction != null && currentAction::class == resolvedAction::class
                            val missing = getMissingPermissionsHelper(resolvedAction)
                            val needsTarget =
                                (resolvedAction is Action.OpenActivity && resolvedAction.className.isBlank()) ||
                                    (resolvedAction is Action.OpenApp && resolvedAction.packageName.isBlank()) ||
                                    (resolvedAction is Action.ExternalApp && !resolvedAction.isSet)

                            fun showMissingPermissionSheet() {
                                permissionKeysToShow = missing
                                permissionFeatureTitle = resolvedAction.title
                                showPermissionSheet = true
                            }

                            RemapActionItem(
                                title = stringResource(resolvedAction.title),
                                iconRes = resolvedAction.icon,
                                isSelected = isSelected,
                                hasSettings = resolvedAction.isConfigurable ||
                                    resolvedAction is Action.ToggleFlashlight ||
                                    resolvedAction is Action.LikeCurrentSong,
                                onClick = {
                                    if (needsTarget && missing.isEmpty()) {
                                        activeConfigGesture = currentGesture
                                        configAction = resolvedAction
                                        pickingActionForGesture = null
                                        when (resolvedAction) {
                                            is Action.OpenActivity -> showOpenActivitySettings = true
                                            is Action.ExternalApp -> showExternalAppSettings = true
                                            else -> showOpenAppSettings = true
                                        }
                                        return@RemapActionItem
                                    }
                                    applyActionForGesture(currentGesture, resolvedAction)
                                    pickingActionForGesture = null
                                    if (missing.isNotEmpty()) {
                                        showMissingPermissionSheet()
                                    }
                                },
                                onCopyClick = { copyAction(context, resolvedAction) },
                                onRemoveClick = {
                                    applyActionForGesture(currentGesture, null)
                                    pickingActionForGesture = null
                                },
                                onSettingsClick = {
                                    activeConfigGesture = currentGesture
                                    if (resolvedAction is Action.ToggleFlashlight) {
                                        showFlashlightOptions = true
                                        return@RemapActionItem
                                    }
                                    if (resolvedAction is Action.LikeCurrentSong) {
                                        showLikeSongOptions.value = true
                                        return@RemapActionItem
                                    }
                                    if (missing.isNotEmpty()) {
                                        showMissingPermissionSheet()
                                        return@RemapActionItem
                                    }

                                    configAction = resolvedAction
                                    when (resolvedAction) {
                                        is Action.DimWallpaper -> showDimSettings = true
                                        is Action.ScreenOff -> showScreenOffSettings = true
                                        is Action.DeviceEffects -> showDeviceEffectsSettings = true
                                        is Action.SoundMode -> showSoundModeSettings = true
                                        is Action.SetMode -> showSetModeSettings = true
                                        is Action.SometimesEssentials -> showSometimesEssentialsSettings = true
                                        is Action.FreezeTag -> showFreezeTagSettings = true
                                        is Action.ExternalApp -> showExternalAppSettings = true
                                        is Action.OpenApp -> showOpenAppSettings = true
                                        is Action.OpenActivity -> showOpenActivitySettings = true
                                        is Action.FreezeApps -> {
                                            temporarySelectedAppsForAction = resolvedAction.packageNames
                                            showFreezeAppsSettings = true
                                        }
                                        is Action.UnfreezeApps -> {
                                            temporarySelectedAppsForAction = resolvedAction.packageNames
                                            showFreezeAppsSettings = true
                                        }
                                        is Action.Keyboard -> showSetKeyboardSheet = true
                                        is Action.SetVolume -> showSetVolumeSettings = true
                                        is Action.Hilight -> showHilightSettings = true
                                        is Action.CustomSettings -> showCustomSettingsSettings = true
                                        else -> {}
                                    }
                                },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    if (showLikeSongOptions.value) {
        LikeSongSettingsSheet(
            onDismiss = { showLikeSongOptions.value = false },
            viewModel = viewModel,
            context = context,
        )
    }

    if (showFlashlightOptions) {
        EssentialsBottomSheet(
            onDismissRequest = { showFlashlightOptions = false },
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TranslatableText(
                    stringResId = R.string.flashlight_options_title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                RoundedCardContainer(spacing = 2.dp) {
                    IconToggleItem(
                        iconRes = R.drawable.rounded_blur_on_24,
                        title = stringResource(R.string.flashlight_fade_title),
                        description = stringResource(R.string.flashlight_fade_desc),
                        isChecked = viewModel.isFlashlightFadeEnabled.value,
                        onCheckedChange = { viewModel.setFlashlightFadeEnabled(it, context) },
                        modifier = Modifier.highlight("flashlight_fade_title", highlightSetting),
                    )

                    IconToggleItem(
                        iconRes = R.drawable.rounded_flashlight_on_24,
                        title = stringResource(R.string.flashlight_always_off_title),
                        description = stringResource(R.string.flashlight_always_off_desc),
                        isChecked = viewModel.isFlashlightAlwaysTurnOffEnabled.value,
                        onCheckedChange = {
                            viewModel.setFlashlightAlwaysTurnOffEnabled(it, context)
                        },
                        modifier = Modifier.highlight("flashlight_always_off_title", highlightSetting),
                    )
                }

                Button(
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        showFlashlightOptions = false
                    },
                    modifier = Modifier
                        .fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                ) {
                    TranslatableText(R.string.action_done)
                }
            }
        }
    }

    if (showDimSettings && configAction is Action.DimWallpaper) {
        DimWallpaperSettingsSheet(
            initialAction = configAction as Action.DimWallpaper,
            onDismiss = { showDimSettings = false },
            onSave = { newAction ->
                showDimSettings = false
                applyActionForGesture(activeConfigGesture, newAction)
                configAction = null
            },
        )
    }

    if (showScreenOffSettings && configAction is Action.ScreenOff) {
        ScreenOffSettingsSheet(
            initialAction = configAction as Action.ScreenOff,
            onDismiss = { showScreenOffSettings = false },
            onSave = { newAction ->
                showScreenOffSettings = false
                applyActionForGesture(activeConfigGesture, newAction)
                configAction = null
            },
        )
    }

    if (showDeviceEffectsSettings && configAction is Action.DeviceEffects) {
        DeviceEffectsSettingsSheet(
            initialAction = configAction as Action.DeviceEffects,
            onDismiss = { showDeviceEffectsSettings = false },
            onSave = { newAction ->
                showDeviceEffectsSettings = false
                applyActionForGesture(activeConfigGesture, newAction)
                configAction = null
            },
        )
    }

    if (showSoundModeSettings && configAction is Action.SoundMode) {
        SoundModeSettingsSheet(
            initialAction = configAction as Action.SoundMode,
            onDismiss = { showSoundModeSettings = false },
            onSave = { newAction ->
                showSoundModeSettings = false
                applyActionForGesture(activeConfigGesture, newAction)
                configAction = null
            },
        )
    }

    if (showSetModeSettings && configAction is Action.SetMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        SetModeSettingsSheet(
            initialAction = configAction as Action.SetMode,
            onDismiss = { showSetModeSettings = false },
            onSave = { newAction ->
                showSetModeSettings = false
                applyActionForGesture(activeConfigGesture, newAction)
                configAction = null
            },
        )
    }

    if (showSetVolumeSettings && configAction is Action.SetVolume) {
        SetVolumeSettingsSheet(
            initialAction = configAction as Action.SetVolume,
            onDismiss = { showSetVolumeSettings = false },
            onSave = { newAction ->
                showSetVolumeSettings = false
                applyActionForGesture(activeConfigGesture, newAction)
                configAction = null
            },
        )
    }

    if (showHilightSettings && configAction is Action.Hilight) {
        HilightEffectSettingsSheet(
            initialAction = configAction as Action.Hilight,
            onDismiss = { showHilightSettings = false },
            onSave = { newAction ->
                showHilightSettings = false
                applyActionForGesture(activeConfigGesture, newAction)
                configAction = null
            },
        )
    }

    if (showSometimesEssentialsSettings && configAction is Action.SometimesEssentials) {
        SometimesEssentialsSettingsSheet(
            initialAction = configAction as Action.SometimesEssentials,
            onDismiss = { showSometimesEssentialsSettings = false },
            onSave = { newAction ->
                showSometimesEssentialsSettings = false
                applyActionForGesture(activeConfigGesture, newAction)
                configAction = null
            },
        )
    }

    if (showFreezeTagSettings && configAction is Action.FreezeTag) {
        val availableTags = remember {
            SettingsRepository(context).getFreezeTags()
        }
        FreezeTagSettingsSheet(
            initialAction = configAction as Action.FreezeTag,
            availableTags = availableTags,
            onDismiss = { showFreezeTagSettings = false },
            onSave = { newAction ->
                showFreezeTagSettings = false
                applyActionForGesture(activeConfigGesture, newAction)
                configAction = null
            },
        )
    }

    if (showExternalAppSettings && configAction is Action.ExternalApp) {
        ExternalAppSettingsSheet(
            initialAction = configAction as Action.ExternalApp,
            onDismiss = { showExternalAppSettings = false },
            onSave = { newAction ->
                showExternalAppSettings = false
                applyActionForGesture(activeConfigGesture, newAction)
                configAction = null
            },
        )
    }

    if (showOpenAppSettings) {
        SingleAppSelectionSheet(
            includeSelf = true,
            onDismissRequest = { showOpenAppSettings = false },
            onAppSelected = { app ->
                val newAction = Action.OpenApp(packageName = app.packageName)
                applyActionForGesture(activeConfigGesture, newAction)
                configAction = null
            },
        )
    }

    if (showOpenActivitySettings) {
        OpenActivityPicker(
            onDismiss = { showOpenActivitySettings = false },
            onActivitySelected = { newAction ->
                applyActionForGesture(activeConfigGesture, newAction)
                configAction = null
            },
        )
    }

    if (showFreezeAppsSettings && (configAction is Action.FreezeApps || configAction is Action.UnfreezeApps)) {
        AppSelectionSheet(
            onDismissRequest = {
                val finalAction = when (val action = configAction) {
                    is Action.FreezeApps -> action.copy(packageNames = temporarySelectedAppsForAction)
                    is Action.UnfreezeApps -> action.copy(packageNames = temporarySelectedAppsForAction)
                    else -> configAction
                }
                if (finalAction != null) {
                    applyActionForGesture(activeConfigGesture, finalAction)
                }
                showFreezeAppsSettings = false
                configAction = null
            },
            onLoadApps = {
                temporarySelectedAppsForAction.map { AppSelection(it, true) }
            },
            onSaveApps = { _, selections ->
                temporarySelectedAppsForAction = selections.filter { it.isEnabled }.map { it.packageName }
            },
        )
    }

    if (showSetKeyboardSheet && configAction is Action.Keyboard) {
        KeyboardSelectionSheet(
            onDismissRequest = { newIme ->
                showSetKeyboardSheet = false
                applyActionForGesture(activeConfigGesture, Action.Keyboard(newIme))
                configAction = null
            },
            selectedIme = (configAction as? Action.Keyboard)?.inputMethodId,
        )
    }

    if (showCustomSettingsSettings && configAction is Action.CustomSettings) {
        CustomSettingsSheet(
            initialAction = configAction as Action.CustomSettings,
            onDismiss = { showCustomSettingsSettings = false },
            onSave = { newAction ->
                showCustomSettingsSettings = false
                applyActionForGesture(activeConfigGesture, newAction)
                configAction = null
            },
        )
    }

    if (showPermissionSheet) {
        val permissionItems = PermissionUIHelper.getPermissionItems(
            permissionKeysToShow,
            context,
            viewModel,
        )
        if (permissionItems.isNotEmpty()) {
            PermissionsBottomSheet(
                onDismissRequest = {
                    showPermissionSheet = false
                    permissionKeysToShow = emptyList()
                },
                featureTitle = permissionFeatureTitle,
                permissions = permissionItems,
            )
        }
    }

    if (showBatteryOptionsSheet) {
        DuoBatteryOptionsBottomSheet(
            viewModel = viewModel,
            onDismissRequest = { showBatteryOptionsSheet = false },
        )
    }

    if (showTimeOptionsSheet) {
        DuoTimeOptionsBottomSheet(
            viewModel = viewModel,
            onDismissRequest = { showTimeOptionsSheet = false },
        )
    }

    if (showBatteryPercentageOptionsSheet) {
        DuoBatteryPercentageOptionsBottomSheet(
            viewModel = viewModel,
            onDismissRequest = { showBatteryPercentageOptionsSheet = false },
        )
    }

    if (showNetworkOptionsSheet) {
        DuoNetworkOptionsBottomSheet(
            viewModel = viewModel,
            onDismissRequest = { showNetworkOptionsSheet = false },
        )
    }

    if (showMediaAppSelectionSheet) {
        AppSelectionSheet(
            title = stringResource(R.string.duo_media_skip_apps_title),
            onDismissRequest = { showMediaAppSelectionSheet = false },
            onLoadApps = { viewModel.loadAodWallpaperMediaApps(it) },
            onSaveApps = { ctx, apps ->
                viewModel.saveAodWallpaperMediaApps(
                    ctx,
                    apps,
                )
            },
            onAppToggle = { ctx, pkg, enabled ->
                viewModel.updateAodWallpaperMediaAppEnabled(
                    ctx,
                    pkg,
                    enabled,
                )
            },
            context = context,
        )
    }
}
