/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - System
 * File: NavigationSettingsUI.kt
 * Description: UI component and settings composable for System feature domain.
 */

package com.sameerasw.essentials.ui.features.system

import com.sameerasw.essentials.bridge.ExternalIsland
import androidx.compose.material3.MaterialTheme
import com.sameerasw.essentials.translation.TranslatableText
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sameerasw.essentials.FeatureSettingsActivity
import com.sameerasw.essentials.R
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.FeatureCard
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.PermissionItem
import com.sameerasw.essentials.ui.core.sheets.PermissionsBottomSheet
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.PermissionUtils
import com.sameerasw.essentials.viewmodels.MainViewModel

@Composable
fun NavigationSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var requestingPermissionFor by remember { mutableStateOf(PermissionModule.NONE) }

    if (requestingPermissionFor != PermissionModule.NONE) {
        val isShizukuAvailable = viewModel.isShizukuAvailable.value
        val isShizukuGranted = viewModel.isShizukuPermissionGranted.value
        val isRootAvailable = viewModel.isRootAvailable.value
        val isRootGranted = viewModel.isRootPermissionGranted.value
        val isShellGranted =
            (isShizukuAvailable && isShizukuGranted) || (isRootAvailable && isRootGranted)
        val isAccessibilityEnabled = viewModel.isAccessibilityEnabled.value
        val isUsageStatsGranted = viewModel.isUsageStatsPermissionGranted.value
        val useUsageAccess = viewModel.isUseUsageAccess.value

        val shizukuPermission =
            PermissionItem(
                iconRes = R.drawable.rounded_adb_24,
                title = if (!isShizukuAvailable) R.string.perm_shizuku_title else R.string.perm_shizuku_grant_title,
                description = if (!isShizukuAvailable) R.string.perm_shizuku_desc else R.string.perm_shizuku_grant_desc,
                dependentFeatures =
                    listOf(
                        R.string.feat_hide_gesture_bar_title,
                        R.string.feat_hide_gesture_bar_on_launcher_title,
                        R.string.feat_circle_to_search_gesture_title,
                        R.string.feat_split_screen_gesture_title,
                        R.string.feat_transparent_navigation_bar_title,
                    ),
                actionLabel =
                    if (!isShizukuAvailable) {
                        R.string.perm_shizuku_install_action
                    } else if (isShellGranted) {
                        R.string.perm_action_granted
                    } else {
                        R.string.perm_action_grant
                    },
                action = {
                    if (!isShizukuAvailable) {
                        val intent =
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://github.com/rushiranpise/Shizuku-Next"),
                            )
                        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        context.startActivity(intent)
                    } else {
                        viewModel.requestShizukuPermission()
                    }
                },
                isGranted = isShellGranted,
            )

        val accessibilityPermission =
            PermissionItem(
                iconRes = R.drawable.rounded_accessibility_new_24,
                title = R.string.perm_accessibility_title,
                description = R.string.perm_accessibility_desc_common,
                dependentFeatures =
                    listOf(
                        R.string.feat_hide_gesture_bar_on_launcher_title,
                        R.string.feat_circle_to_search_gesture_title,
                    ),
                actionLabel = if (isAccessibilityEnabled) R.string.label_enabled else R.string.perm_action_enable,
                action = {
                    PermissionUtils.openAccessibilitySettings(context)
                },
                isGranted = isAccessibilityEnabled,
            )

        val usageStatsPermission =
            PermissionItem(
                iconRes = R.drawable.rounded_data_usage_24,
                title = R.string.perm_usage_stats_title,
                description = R.string.perm_usage_stats_desc_app_lock,
                dependentFeatures = listOf(R.string.feat_hide_gesture_bar_on_launcher_title),
                actionLabel = if (isUsageStatsGranted) R.string.perm_action_granted else R.string.perm_action_enable,
                action = { PermissionUtils.openUsageStatsSettings(context) },
                isGranted = isUsageStatsGranted,
            )

        val permissionsToShow =
            when (requestingPermissionFor) {
                PermissionModule.HIDE_GESTURE_BAR -> listOf(shizukuPermission)
                PermissionModule.SHOW_ON_LAUNCHER -> {
                    val appDetectionPermission =
                        if (useUsageAccess) usageStatsPermission else accessibilityPermission
                    listOf(shizukuPermission, appDetectionPermission)
                }

                PermissionModule.CIRCLE_TO_SEARCH -> listOf(shizukuPermission, accessibilityPermission)
                PermissionModule.TRANSPARENT_NAVIGATION_BAR -> listOf(shizukuPermission)
                PermissionModule.SPLIT_SCREEN_GESTURE -> listOf(shizukuPermission)
                else -> emptyList()
            }

        PermissionsBottomSheet(
            onDismissRequest = { requestingPermissionFor = PermissionModule.NONE },
            featureTitle = R.string.cat_navigation,
            permissions = permissionsToShow,
        )
    }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val isShizukuGranted =
            viewModel.isShizukuAvailable.value && viewModel.isShizukuPermissionGranted.value
        val isRootGranted =
            viewModel.isRootAvailable.value && viewModel.isRootPermissionGranted.value
        val isShellGranted = isShizukuGranted || isRootGranted
        val isAccessibilityEnabled = viewModel.isAccessibilityEnabled.value
        val isUsageStatsGranted = viewModel.isUsageStatsPermissionGranted.value
        val isAppDetectionGranted =
            if (viewModel.isUseUsageAccess.value) isUsageStatsGranted else isAccessibilityEnabled

        RoundedCardContainer(
            modifier = Modifier,
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, viewModel.isCircleToSearchGestureEnabled.value) {
                val observer =
                    LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.setCircleToSearchPreviewEnabled(viewModel.isCircleToSearchGestureEnabled.value)
                            viewModel.refreshTransparentNavigationBarState(context)
                            viewModel.refreshSplitScreenGestureState(context)
                        } else if (event == Lifecycle.Event.ON_PAUSE) {
                            viewModel.setCircleToSearchPreviewEnabled(false)
                        }
                    }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    viewModel.setCircleToSearchPreviewEnabled(false)
                }
            }

            IconToggleItem(
                title = stringResource(R.string.feat_hide_gesture_bar_title),
                description = stringResource(R.string.feat_hide_gesture_bar_desc),
                isChecked = viewModel.isHideGestureBarEnabled.value,
                onCheckedChange = { enabled ->
                    if (isShellGranted) {
                        viewModel.setHideGestureBarEnabled(enabled, context)
                    } else {
                        requestingPermissionFor = PermissionModule.HIDE_GESTURE_BAR
                    }
                },
                enabled = true,
                onDisabledClick = {
                    if (!isShellGranted) {
                        requestingPermissionFor = PermissionModule.HIDE_GESTURE_BAR
                    }
                },
                iconRes = R.drawable.rounded_home_24,
                modifier = Modifier.highlight("hide_gesture_bar_toggle", highlightSetting),
            )

            IconToggleItem(
                title = stringResource(R.string.feat_hide_gesture_bar_on_launcher_title),
                description = stringResource(R.string.feat_hide_gesture_bar_on_launcher_desc),
                isChecked = viewModel.isHideGestureBarOnLauncherEnabled.value,
                onCheckedChange = { enabled ->
                    if (isShellGranted && isAppDetectionGranted) {
                        viewModel.setHideGestureBarOnLauncherEnabled(enabled, context)
                    } else {
                        requestingPermissionFor = PermissionModule.SHOW_ON_LAUNCHER
                    }
                },
                enabled = true,
                onDisabledClick = {
                    if (!isShellGranted || !isAppDetectionGranted) {
                        requestingPermissionFor = PermissionModule.SHOW_ON_LAUNCHER
                    }
                },
                iconRes = R.drawable.rounded_home_health_24,
                modifier = Modifier.highlight("hide_gesture_bar_launcher_toggle", highlightSetting),
            )

            IconToggleItem(
                title = stringResource(R.string.feat_circle_to_search_gesture_title),
                description = stringResource(R.string.feat_circle_to_search_gesture_desc),
                isChecked = viewModel.isCircleToSearchGestureEnabled.value,
                onCheckedChange = { enabled ->
                    HapticUtil.performUIHaptic(view)
                    if (isShellGranted && isAccessibilityEnabled) {
                        viewModel.setCircleToSearchGestureEnabled(enabled, context)
                    } else {
                        requestingPermissionFor = PermissionModule.CIRCLE_TO_SEARCH
                    }
                },
                enabled = isShellGranted && isAccessibilityEnabled,
                onDisabledClick = {
                    requestingPermissionFor = PermissionModule.CIRCLE_TO_SEARCH
                },
                iconRes = R.drawable.rounded_touch_app_24,
                modifier = Modifier.highlight("circle_to_search_gesture_toggle", highlightSetting),
            )

            IconToggleItem(
                title = stringResource(R.string.feat_split_screen_gesture_title),
                description = stringResource(R.string.feat_split_screen_gesture_desc),
                isChecked = viewModel.isSplitScreenGestureEnabled.value,
                onCheckedChange = { enabled ->
                    HapticUtil.performUIHaptic(view)
                    if (isShellGranted) {
                        viewModel.setSplitScreenGestureEnabled(enabled, context)
                    } else {
                        requestingPermissionFor = PermissionModule.SPLIT_SCREEN_GESTURE
                    }
                },
                enabled = true,
                onDisabledClick = {
                    if (!isShellGranted) {
                        requestingPermissionFor = PermissionModule.SPLIT_SCREEN_GESTURE
                    }
                },
                iconRes = R.drawable.rounded_splitscreen_24,
                modifier = Modifier.highlight("split_screen_gesture_toggle", highlightSetting),
            )

            IconToggleItem(
                title = stringResource(R.string.feat_transparent_navigation_bar_title),
                description = stringResource(R.string.feat_transparent_navigation_bar_desc),
                isChecked = viewModel.isTransparentNavigationBarEnabled.value,
                onCheckedChange = { enabled ->
                    if (isShellGranted) {
                        viewModel.setTransparentNavigationBarEnabled(enabled, context)
                    } else {
                        requestingPermissionFor = PermissionModule.TRANSPARENT_NAVIGATION_BAR
                    }
                },
                enabled = true,
                onDisabledClick = {
                    if (!isShellGranted) {
                        requestingPermissionFor = PermissionModule.TRANSPARENT_NAVIGATION_BAR
                    }
                },
                iconRes = R.drawable.rounded_bottom_navigation_24,
                modifier = Modifier.highlight("transparent_navigation_bar_toggle", highlightSetting),
            )

            AnimatedVisibility(
                visible = viewModel.isCircleToSearchGestureEnabled.value,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                ConfigSliderItem(
                    title = stringResource(R.string.feat_circle_to_search_gesture_height_title),
                    value = viewModel.circleToSearchGestureHeight.floatValue,
                    onValueChange = { viewModel.setCircleToSearchGestureHeight(it) },
                    valueRange = 14f..120f,
                    increment = 2f,
                    iconRes = R.drawable.rounded_border_bottom_24,
                    description = stringResource(R.string.feat_circle_to_search_gesture_height_desc),
                    valueFormatter = { "${it.toInt()} dp" },
                    modifier = Modifier.highlight("feat_circle_to_search_gesture_height_title", highlightSetting),
                )
            }

            AnimatedVisibility(
                visible = viewModel.isCircleToSearchGestureEnabled.value,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                ConfigSliderItem(
                    title = stringResource(R.string.feat_circle_to_search_gesture_width_title),
                    value = viewModel.circleToSearchGestureWidth.floatValue,
                    onValueChange = { viewModel.setCircleToSearchGestureWidth(it) },
                    valueRange = 80f..280f,
                    increment = 4f,
                    iconRes = R.drawable.rounded_border_bottom_24,
                    description = stringResource(R.string.feat_circle_to_search_gesture_width_desc),
                    valueFormatter = { "${it.toInt()} dp" },
                    modifier = Modifier.highlight("feat_circle_to_search_gesture_width_title", highlightSetting),
                )
            }

            AnimatedVisibility(
                visible = viewModel.isCircleToSearchGestureEnabled.value,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                val shadeSettings = remember { SettingsRepository(context) }
                var hideOnShade by remember { mutableStateOf(shadeSettings.getBoolean(SettingsRepository.KEY_CIRCLE_TO_SEARCH_HIDE_ON_SHADE, false)) }
                IconToggleItem(
                    title = stringResource(R.string.feat_circle_to_search_gesture_hide_on_shade),
                    isChecked = hideOnShade,
                    onCheckedChange = { checked ->
                        HapticUtil.performUIHaptic(view)
                        hideOnShade = checked
                        shadeSettings.putBoolean(SettingsRepository.KEY_CIRCLE_TO_SEARCH_HIDE_ON_SHADE, checked)
                    },
                    iconRes = R.drawable.rounded_visibility_off_24,
                    modifier = Modifier.highlight("feat_circle_to_search_gesture_hide_on_shade", highlightSetting),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        TranslatableText(
            stringResId = R.string.tile_bubbles,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
        )
        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            IconToggleItem(
                title = stringResource(R.string.feat_swipe_up_bubble_title),
                isChecked = viewModel.isSwipeUpBubbleEnabled.value,
                onCheckedChange = { enabled ->
                    HapticUtil.performUIHaptic(view)
                    if (isShellGranted && isAccessibilityEnabled) {
                        viewModel.setSwipeUpBubbleEnabled(enabled)
                    } else {
                        requestingPermissionFor = PermissionModule.CIRCLE_TO_SEARCH
                    }
                },
                enabled = isShellGranted && isAccessibilityEnabled,
                onDisabledClick = {
                    requestingPermissionFor = PermissionModule.CIRCLE_TO_SEARCH
                },
                iconRes = R.drawable.rounded_bubble_24,
                modifier = Modifier.highlight("swipe_up_bubble_toggle", highlightSetting),
            )

            val islandUsable =
                ExternalIsland.active || com.sameerasw.essentials.data.repository.SettingsRepository(context).isIslandEnabled()
            if (viewModel.isSwipeUpBubbleEnabled.value && islandUsable) {
                IconToggleItem(
                    title = stringResource(R.string.feat_swipe_up_bubble_island_title),
                    isChecked = viewModel.isSwipeUpBubbleUsingIsland.value,
                    onCheckedChange = { enabled ->
                        HapticUtil.performUIHaptic(view)
                        viewModel.setSwipeUpBubbleUsingIsland(enabled)
                    },
                    iconRes = R.drawable.rounded_touch_app_24,
                    modifier = Modifier.highlight("swipe_up_bubble_island_toggle", highlightSetting),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            FeatureCard(
                title = R.string.feat_back_gesture_title,
                description = R.string.feat_back_gesture_desc,
                iconRes = R.drawable.rounded_arrow_back_24,
                isEnabled = true,
                showToggle = false,
                onToggle = {},
                onClick = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    context.startActivity(
                        Intent(context, FeatureSettingsActivity::class.java).apply {
                            putExtra("feature", BACK_GESTURE_FEATURE_ID)
                        },
                    )
                },
                modifier = Modifier.highlight("feat_back_gesture_title", highlightSetting),
            )
        }
    }
}
