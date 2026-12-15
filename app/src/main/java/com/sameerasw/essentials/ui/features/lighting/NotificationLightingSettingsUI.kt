/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - Lighting
 * File: NotificationLightingSettingsUI.kt
 * Description: UI component and settings composable for Lighting feature domain.
 */

package com.sameerasw.essentials.ui.features.system

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.model.NotificationLightingColorMode
import com.sameerasw.essentials.domain.model.NotificationLightingRipplePosition
import com.sameerasw.essentials.domain.model.NotificationLightingStyle
import com.sameerasw.essentials.domain.model.NotificationLightingSweepPosition
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.activities.RipplePositionPickerActivity
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.FeatureCard
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.pickers.GlowSidesPicker
import com.sameerasw.essentials.ui.core.pickers.NotificationLightingColorModePicker
import com.sameerasw.essentials.ui.core.pickers.NotificationLightingStylePicker
import com.sameerasw.essentials.ui.core.pickers.NotificationLightingSystemModePicker
import com.sameerasw.essentials.ui.core.sheets.AppColorSelectionSheet
import com.sameerasw.essentials.ui.core.sheets.AppSelectionSheet
import com.sameerasw.essentials.ui.core.sheets.PermissionItem
import com.sameerasw.essentials.ui.core.sheets.PermissionsBottomSheet
import com.sameerasw.essentials.ui.core.sheets.SweepShapesBottomSheet
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.ShellUtils
import com.sameerasw.essentials.viewmodels.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NotificationLightingSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current

    // App selection Logic
    var showAppSelectionSheet by remember { mutableStateOf(false) }
    var showPermissionsSheet by remember { mutableStateOf(false) }
    var showSweepShapesSheet by remember { mutableStateOf(false) }
    var showAppColorsSheet by remember { mutableStateOf(false) }

    // Corner radius state

    // Corner radius state
    var cornerRadiusDp by remember {
        mutableFloatStateOf(
            viewModel.loadNotificationLightingCornerRadius(
                context,
            ),
        )
    }
    var strokeThicknessDp by remember {
        mutableFloatStateOf(
            viewModel.loadNotificationLightingStrokeThickness(
                context,
            ),
        )
    }

    var indicatorX by remember { mutableFloatStateOf(viewModel.notificationLightingIndicatorX.value) }
    var indicatorY by remember { mutableFloatStateOf(viewModel.notificationLightingIndicatorY.value) }
    var indicatorScale by remember { mutableFloatStateOf(viewModel.notificationLightingIndicatorScale.value) }

    val coroutineScope = rememberCoroutineScope()

    val previewRipple: () -> Unit = {
        viewModel.triggerNotificationLightingForRipple(context)
        coroutineScope.launch {
            delay(5000)
            viewModel.removePreviewOverlay(context)
        }
    }

    val previewDash: () -> Unit = {
        viewModel.triggerNotificationLightingForDash(context)
        coroutineScope.launch {
            delay(5000)
            viewModel.removePreviewOverlay(context)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.removePreviewOverlay(context)
        }
    }

    val isNotificationLightingEnabled by viewModel.isNotificationLightingEnabled

    Column(modifier = modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        RoundedCardContainer {
            IconToggleItem(
                iconRes = R.drawable.rounded_magnify_fullscreen_24,
                title = stringResource(R.string.feat_notification_lighting_title),
                isChecked = isNotificationLightingEnabled,
                onCheckedChange = { checked ->
                    viewModel.setNotificationLightingEnabled(checked, context)
                },
                modifier = Modifier.highlight("feat_notification_lighting_title", highlightSetting),
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        RoundedCardContainer {
            IconToggleItem(
                iconRes = R.drawable.rounded_power_settings_new_24,
                title = stringResource(R.string.notification_lighting_screen_off_title),
                isChecked = viewModel.onlyShowWhenScreenOff.value,
                onCheckedChange = { checked ->
                    viewModel.setOnlyShowWhenScreenOff(checked, context)
                },
                enabled = isNotificationLightingEnabled,
                modifier = Modifier.highlight("only_screen_off", highlightSetting),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_notifications_off_24,
                title = stringResource(R.string.notification_lighting_skip_silent_title),
                isChecked = viewModel.skipSilentNotifications.value,
                onCheckedChange = { checked ->
                    viewModel.setSkipSilentNotifications(checked, context)
                },
                modifier = Modifier.highlight("skip_silent_notifications", highlightSetting),
            )
            IconToggleItem(
                iconRes = R.drawable.outline_circle_notifications_24,
                title = stringResource(R.string.notification_lighting_skip_persistent_title),
                isChecked = viewModel.skipPersistentNotifications.value,
                onCheckedChange = { checked ->
                    viewModel.setSkipPersistentNotifications(checked, context)
                },
                modifier = Modifier.highlight("skip_persistent_notifications", highlightSetting),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // App Selection Sheet Button
        Button(
            onClick = {
                HapticUtil.performVirtualKeyHaptic(view)
                showAppSelectionSheet = true
            },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(64.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.rounded_apps_24),
                    contentDescription = stringResource(R.string.tab_apps),
                )
                TranslatableText(R.string.action_select_apps)
            }
        }

        // Style Picker
        TranslatableText(
            stringResId = R.string.settings_section_style,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        NotificationLightingStylePicker(
            selectedStyle = viewModel.notificationLightingStyle.value,
            onStyleSelected = { style ->
                if (style == NotificationLightingStyle.SYSTEM && !ShellUtils.hasPermission(context)) {
                    showPermissionsSheet = true
                    return@NotificationLightingStylePicker
                }
                viewModel.setNotificationLightingStyle(style, context)
                if (style.usesRestrictedColorModes &&
                    viewModel.notificationLightingColorMode.value == NotificationLightingColorMode.CUSTOM
                ) {
                    viewModel.setNotificationLightingColorMode(
                        NotificationLightingColorMode.SYSTEM,
                        context,
                    )
                }
                viewModel.triggerNotificationLighting(context)
            },
        )

        val style = viewModel.notificationLightingStyle.value

        // System Mode Sector (Only for SYSTEM style)
        if (style == NotificationLightingStyle.SYSTEM) {
            TranslatableText(
                stringResId = R.string.notification_lighting_system_mode_title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            NotificationLightingSystemModePicker(
                selectedMode = viewModel.notificationLightingSystemMode.intValue,
                onModeSelected = { mode ->
                    viewModel.setNotificationLightingSystemMode(mode, context)
                    viewModel.triggerNotificationLightingSystem(context)
                },
            )

            // Show placement sliders for custom system ripple
            if (viewModel.notificationLightingSystemMode.intValue == 2) {
                TranslatableText(
                    stringResId = R.string.notification_lighting_indicator_adjustment_section,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                RoundedCardContainer(modifier = Modifier) {
                    ConfigSliderItem(
                        title = stringResource(R.string.notification_lighting_h_pos_title),
                        value = indicatorX,
                        onValueChange = { newValue ->
                            indicatorX = newValue
                            HapticUtil.performSliderHaptic(view)
                            viewModel.triggerNotificationLightingSystem(context)
                        },
                        valueRange = 0f..100f,
                        valueFormatter = { "%.1f%%".format(it) },
                        onValueChangeFinished = {
                            viewModel.saveNotificationLightingIndicatorX(context, indicatorX)
                        },
                        modifier = Modifier.highlight("notification_lighting_h_pos_title", highlightSetting),
                    )

                    ConfigSliderItem(
                        title = stringResource(R.string.notification_lighting_v_pos_title),
                        value = indicatorY,
                        onValueChange = { newValue ->
                            indicatorY = newValue
                            HapticUtil.performSliderHaptic(view)
                            viewModel.triggerNotificationLightingSystem(context)
                        },
                        valueRange = 0f..100f,
                        valueFormatter = { "%.1f%%".format(it) },
                        onValueChangeFinished = {
                            viewModel.saveNotificationLightingIndicatorY(context, indicatorY)
                        },
                        modifier = Modifier.highlight("notification_lighting_v_pos_title", highlightSetting),
                    )
                }
            }
        }

        // Stroke Adjustment Section (For STROKE and DASH styles, which share the outline)
        if (style == NotificationLightingStyle.STROKE || style == NotificationLightingStyle.DASH) {
            TranslatableText(
                stringResId = R.string.notification_lighting_stroke_adjustment_section,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            RoundedCardContainer(modifier = Modifier) {
                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_corner_radius_title),
                    value = cornerRadiusDp,
                    onValueChange = { newValue ->
                        cornerRadiusDp = newValue
                        HapticUtil.performSliderHaptic(view)
                        // Show preview overlay while dragging
                        viewModel.triggerNotificationLightingWithRadiusAndThickness(
                            context,
                            newValue,
                            strokeThicknessDp,
                        )
                    },
                    valueRange = 0f..75f,
                    valueFormatter = { "%.1f".format(it) },
                    onValueChangeFinished = {
                        // Save the corner radius
                        viewModel.saveNotificationLightingCornerRadius(context, cornerRadiusDp)
                        // Wait 5 seconds then remove preview overlay
                        coroutineScope.launch {
                            delay(5000)
                            viewModel.removePreviewOverlay(context)
                        }
                    },
                    modifier = Modifier.highlight("corner_radius", highlightSetting),
                )

                if (style == NotificationLightingStyle.STROKE) {
                    ConfigSliderItem(
                        title = stringResource(R.string.notification_lighting_stroke_thickness_title),
                        value = strokeThicknessDp,
                        onValueChange = { newValue ->
                            strokeThicknessDp = newValue
                            HapticUtil.performSliderHaptic(view)
                            // Show preview overlay while dragging
                            viewModel.triggerNotificationLightingWithRadiusAndThickness(
                                context,
                                cornerRadiusDp,
                                newValue,
                            )
                        },
                        modifier = Modifier.highlight("stroke_thickness", highlightSetting),
                        valueRange = 1f..20f,
                        valueFormatter = { "%.1f".format(it) },
                        onValueChangeFinished = {
                            // Save the stroke thickness
                            viewModel.saveNotificationLightingStrokeThickness(
                                context,
                                strokeThicknessDp,
                            )
                            // Wait 5 seconds then remove preview overlay
                            coroutineScope.launch {
                                delay(5000)
                                viewModel.removePreviewOverlay(context)
                            }
                        },
                    )
                }
            }
        }

        if (style == NotificationLightingStyle.DASH) {
            TranslatableText(
                stringResId = R.string.notification_lighting_dash_adjustment_section,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            RoundedCardContainer(modifier = Modifier) {
                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_stroke_thickness_title),
                    value = viewModel.dash.thickness.floatValue,
                    onValueChange = { newValue ->
                        viewModel.dash.thickness.floatValue = newValue
                        HapticUtil.performSliderHaptic(view)
                    },
                    valueRange = 1f..20f,
                    increment = 0.5f,
                    valueFormatter = { "%.1f".format(it) },
                    onValueChangeFinished = {
                        viewModel.dash.saveThickness(viewModel.dash.thickness.floatValue)
                        previewDash()
                    },
                    modifier = Modifier.highlight("notification_lighting_stroke_thickness_title", highlightSetting),
                )

                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_dash_length_title),
                    value = viewModel.dash.length.floatValue,
                    onValueChange = { newValue ->
                        viewModel.dash.length.floatValue = newValue
                        HapticUtil.performSliderHaptic(view)
                    },
                    valueRange = 5f..100f,
                    increment = 1f,
                    valueFormatter = { "%.0f%%".format(it) },
                    onValueChangeFinished = {
                        viewModel.dash.saveLength(viewModel.dash.length.floatValue)
                        previewDash()
                    },
                    modifier = Modifier.highlight("notification_lighting_dash_length_title", highlightSetting),
                )

                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_dash_glow_title),
                    value = viewModel.dash.glow.floatValue,
                    onValueChange = { newValue ->
                        viewModel.dash.glow.floatValue = newValue
                        HapticUtil.performSliderHaptic(view)
                    },
                    valueRange = 0f..3f,
                    increment = 0.1f,
                    valueFormatter = { "%.1fx".format(it) },
                    onValueChangeFinished = {
                        viewModel.dash.saveGlow(viewModel.dash.glow.floatValue)
                        previewDash()
                    },
                    modifier = Modifier.highlight("notification_lighting_dash_glow_title", highlightSetting),
                )

                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_dash_glow_length_title),
                    value = viewModel.dash.glowLength.floatValue,
                    onValueChange = { newValue ->
                        viewModel.dash.glowLength.floatValue = newValue
                        HapticUtil.performSliderHaptic(view)
                    },
                    valueRange = 1f..3f,
                    increment = 0.1f,
                    valueFormatter = { "%.1fx".format(it) },
                    onValueChangeFinished = {
                        viewModel.dash.saveGlowLength(viewModel.dash.glowLength.floatValue)
                        previewDash()
                    },
                    modifier = Modifier.highlight("notification_lighting_dash_glow_length_title", highlightSetting),
                )

                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_pulse_overlap_title),
                    value = viewModel.dash.overlap.floatValue,
                    onValueChange = { newValue ->
                        viewModel.dash.overlap.floatValue = newValue
                        HapticUtil.performSliderHaptic(view)
                    },
                    valueRange = 0f..90f,
                    increment = 5f,
                    valueFormatter = { "%.0f%%".format(it) },
                    enabled = viewModel.notificationLightingPulseCount.value > 1f,
                    onValueChangeFinished = {
                        viewModel.dash.saveOverlap(viewModel.dash.overlap.floatValue)
                        previewDash()
                    },
                    modifier = Modifier.highlight("notification_lighting_pulse_overlap_title", highlightSetting),
                )
            }
        }

        // Glow Adjustment Section (For GLOW style)
        if (style == NotificationLightingStyle.GLOW) {
            TranslatableText(
                stringResId = R.string.notification_lighting_glow_adjustment_section,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            RoundedCardContainer(modifier = Modifier) {
                GlowSidesPicker(
                    selectedSides = viewModel.notificationLightingGlowSides.value,
                    onSideToggled = { side, isChecked ->
                        val current = viewModel.notificationLightingGlowSides.value.toMutableSet()
                        if (isChecked) current.add(side) else current.remove(side)
                        viewModel.setNotificationLightingGlowSides(current, context)
                        viewModel.triggerNotificationLighting(context)
                    },
                )

                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_glow_spread_title),
                    value = strokeThicknessDp,
                    onValueChange = { newValue ->
                        strokeThicknessDp = newValue
                        HapticUtil.performSliderHaptic(view)
                        viewModel.triggerNotificationLightingWithRadiusAndThickness(
                            context,
                            cornerRadiusDp,
                            newValue,
                        )
                    },
                    valueRange = 1f..10f,
                    valueFormatter = { "%.1f".format(it) },
                    onValueChangeFinished = {
                        viewModel.saveNotificationLightingStrokeThickness(
                            context,
                            strokeThicknessDp,
                        )
                        coroutineScope.launch {
                            delay(2000)
                            viewModel.removePreviewOverlay(context)
                        }
                    },
                    modifier = Modifier.highlight("notification_lighting_glow_spread_title", highlightSetting),
                )
            }
        }

        // Sweep Adjustment
        if (style == NotificationLightingStyle.SWEEP) {
            TranslatableText(
                stringResId = R.string.notification_lighting_sweep_position_title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            RoundedCardContainer(modifier = Modifier) {
                SweepPositionPicker(
                    selectedPosition = viewModel.notificationLightingSweepPosition.value,
                    onPositionSelected = { pos ->
                        viewModel.setNotificationLightingSweepPosition(pos, context)
                        viewModel.triggerNotificationLightingForSweep(
                            context,
                            pos,
                            viewModel.notificationLightingSweepThickness.floatValue,
                        )
                        // Auto remove preview
                        coroutineScope.launch {
                            delay(5000)
                            viewModel.removePreviewOverlay(context)
                        }
                    },
                )

                IconToggleItem(
                    iconRes = R.drawable.rounded_interests_24,
                    title = stringResource(R.string.notification_lighting_sweep_random_shapes_title),
                    isChecked = viewModel.notificationLightingSweepRandomShapes.value,
                    onCheckedChange = { checked ->
                        viewModel.saveNotificationLightingSweepRandomShapes(context, checked)
                        HapticUtil.performSliderHaptic(view)
                        viewModel.triggerNotificationLightingForSweep(
                            context,
                            viewModel.notificationLightingSweepPosition.value,
                            viewModel.notificationLightingSweepThickness.floatValue,
                        )
                        coroutineScope.launch {
                            delay(5000)
                            viewModel.removePreviewOverlay(context)
                        }
                    },
                    modifier = Modifier.highlight("notification_lighting_sweep_random_shapes_title", highlightSetting),
                )

                if (viewModel.notificationLightingSweepRandomShapes.value) {
                    FeatureCard(
                        title = stringResource(R.string.notification_lighting_sweep_select_shapes_title),
                        description = stringResource(R.string.notification_lighting_sweep_select_shapes_desc),
                        iconRes = R.drawable.rounded_circles_24,
                        isEnabled = true,
                        showToggle = false,
                        hasMoreSettings = true,
                        onToggle = {},
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            showSweepShapesSheet = true
                        },
                        modifier = Modifier.highlight("notification_lighting_sweep_select_shapes_title", highlightSetting),
                    )
                }

                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_sweep_thickness_title),
                    value = viewModel.notificationLightingSweepThickness.floatValue,
                    onValueChange = { newValue ->
                        viewModel.notificationLightingSweepThickness.floatValue = newValue
                        HapticUtil.performSliderHaptic(view)
                        viewModel.triggerNotificationLightingForSweep(
                            context,
                            viewModel.notificationLightingSweepPosition.value,
                            newValue,
                        )
                    },
                    valueRange = 1f..50f,
                    valueFormatter = { "%.1f".format(it) },
                    onValueChangeFinished = {
                        viewModel.saveNotificationLightingSweepThickness(
                            context,
                            viewModel.notificationLightingSweepThickness.floatValue,
                        )
                        coroutineScope.launch {
                            delay(5000)
                            viewModel.removePreviewOverlay(context)
                        }
                    },
                    modifier = Modifier.highlight("notification_lighting_sweep_thickness_title", highlightSetting),
                )
            }
        }

        if (style == NotificationLightingStyle.RIPPLE) {
            TranslatableText(
                stringResId = R.string.notification_lighting_ripple_position_section,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            RoundedCardContainer(modifier = Modifier) {
                RipplePositionPicker(
                    selectedPosition = viewModel.ripple.position.value,
                    onPositionSelected = { position ->
                        viewModel.ripple.savePosition(position)
                        if (position == NotificationLightingRipplePosition.MANUAL) {
                            context.startActivity(
                                Intent(context, RipplePositionPickerActivity::class.java),
                            )
                        } else {
                            previewRipple()
                        }
                    },
                )

                if (viewModel.ripple.position.value ==
                    NotificationLightingRipplePosition.MANUAL
                ) {
                    FeatureCard(
                        title = stringResource(R.string.notification_lighting_ripple_position_pick_title),
                        description = stringResource(R.string.notification_lighting_ripple_position_pick_desc),
                        iconRes = R.drawable.rounded_target_24,
                        isEnabled = true,
                        showToggle = false,
                        hasMoreSettings = true,
                        onToggle = {},
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            context.startActivity(
                                Intent(context, RipplePositionPickerActivity::class.java),
                            )
                        },
                        modifier = Modifier.highlight("notification_lighting_ripple_position_pick_title", highlightSetting),
                    )
                }
            }

            TranslatableText(
                stringResId = R.string.notification_lighting_ripple_adjustment_section,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            RoundedCardContainer(modifier = Modifier) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_auto_awesome_24,
                    title = stringResource(R.string.notification_lighting_ripple_sparkle_title),
                    isChecked = viewModel.ripple.sparklesEnabled.value,
                    onCheckedChange = { checked ->
                        viewModel.ripple.saveSparklesEnabled(checked)
                        HapticUtil.performSliderHaptic(view)
                        previewRipple()
                    },
                    modifier = Modifier.highlight("notification_lighting_ripple_sparkle_title", highlightSetting),
                )

                if (viewModel.ripple.sparklesEnabled.value) {
                    ConfigSliderItem(
                        title = stringResource(R.string.notification_lighting_ripple_sparkle_count_title),
                        value = viewModel.ripple.sparkleCount.floatValue,
                        onValueChange = { newValue ->
                            viewModel.ripple.sparkleCount.floatValue = newValue
                            HapticUtil.performSliderHaptic(view)
                        },
                        valueRange = 0f..1000f,
                        increment = 10f,
                        valueFormatter = { "%.0f".format(it) },
                        onValueChangeFinished = {
                            viewModel.ripple.saveSparkleCount(viewModel.ripple.sparkleCount.floatValue)
                            previewRipple()
                        },
                        modifier = Modifier.highlight("notification_lighting_ripple_sparkle_count_title", highlightSetting),
                    )

                    ConfigSliderItem(
                        title = stringResource(R.string.notification_lighting_ripple_sparkle_size_title),
                        value = viewModel.ripple.sparkleSize.floatValue,
                        onValueChange = { newValue ->
                            viewModel.ripple.sparkleSize.floatValue = newValue
                            HapticUtil.performSliderHaptic(view)
                        },
                        valueRange = 0.1f..3f,
                        increment = 0.1f,
                        valueFormatter = { "%.1fx".format(it) },
                        onValueChangeFinished = {
                            viewModel.ripple.saveSparkleSize(viewModel.ripple.sparkleSize.floatValue)
                            previewRipple()
                        },
                        modifier = Modifier.highlight("notification_lighting_ripple_sparkle_size_title", highlightSetting),
                    )
                }

                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_ripple_speed_title),
                    value = viewModel.ripple.speed.floatValue,
                    onValueChange = { newValue ->
                        viewModel.ripple.speed.floatValue = newValue
                        HapticUtil.performSliderHaptic(view)
                    },
                    valueRange = 0.5f..3f,
                    increment = 0.1f,
                    valueFormatter = { "%.1fx".format(it) },
                    onValueChangeFinished = {
                        viewModel.ripple.saveSpeed(viewModel.ripple.speed.floatValue)
                        previewRipple()
                    },
                    modifier = Modifier.highlight("notification_lighting_ripple_speed_title", highlightSetting),
                )

                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_ripple_repeat_count_title),
                    value = viewModel.ripple.repeatCount.floatValue,
                    onValueChange = { newValue ->
                        viewModel.ripple.repeatCount.floatValue = newValue
                        HapticUtil.performSliderHaptic(view)
                    },
                    valueRange = 1f..10f,
                    steps = 8,
                    increment = 1f,
                    valueFormatter = { "%.0f".format(it) },
                    onValueChangeFinished = {
                        viewModel.ripple.saveRepeatCount(viewModel.ripple.repeatCount.floatValue)
                        previewRipple()
                    },
                    modifier = Modifier.highlight("notification_lighting_ripple_repeat_count_title", highlightSetting),
                )

                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_pulse_overlap_title),
                    value = viewModel.ripple.overlap.floatValue,
                    onValueChange = { newValue ->
                        viewModel.ripple.overlap.floatValue = newValue
                        HapticUtil.performSliderHaptic(view)
                    },
                    valueRange = 0f..90f,
                    increment = 5f,
                    valueFormatter = { "%.0f%%".format(it) },
                    enabled = viewModel.ripple.repeatCount.floatValue > 1f,
                    onValueChangeFinished = {
                        viewModel.ripple.saveOverlap(viewModel.ripple.overlap.floatValue)
                        previewRipple()
                    },
                    modifier = Modifier.highlight("notification_lighting_pulse_overlap_title_2", highlightSetting),
                )

                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_ripple_wave_size_title),
                    value = viewModel.ripple.waveSize.floatValue,
                    onValueChange = { newValue ->
                        viewModel.ripple.waveSize.floatValue = newValue
                        HapticUtil.performSliderHaptic(view)
                    },
                    valueRange = 0.5f..8f,
                    increment = 0.1f,
                    valueFormatter = { "%.1fx".format(it) },
                    onValueChangeFinished = {
                        viewModel.ripple.saveWaveSize(viewModel.ripple.waveSize.floatValue)
                        previewRipple()
                    },
                    modifier = Modifier.highlight("notification_lighting_ripple_wave_size_title", highlightSetting),
                )

                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_ripple_opacity_title),
                    value = viewModel.ripple.opacity.floatValue,
                    onValueChange = { newValue ->
                        viewModel.ripple.opacity.floatValue = newValue
                        HapticUtil.performSliderHaptic(view)
                    },
                    valueRange = 0.2f..2f,
                    increment = 0.1f,
                    valueFormatter = { "%.1fx".format(it) },
                    onValueChangeFinished = {
                        viewModel.ripple.saveOpacity(viewModel.ripple.opacity.floatValue)
                        previewRipple()
                    },
                    modifier = Modifier.highlight("notification_lighting_ripple_opacity_title", highlightSetting),
                )
            }
        }

        // Indicator Adjustment Section (For INDICATOR style)
        if (style == NotificationLightingStyle.INDICATOR) {
            TranslatableText(
                stringResId = R.string.notification_lighting_placement_section,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            RoundedCardContainer(modifier = Modifier) {
                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_h_pos_title),
                    value = indicatorX,
                    onValueChange = { newValue ->
                        indicatorX = newValue
                        HapticUtil.performSliderHaptic(view)
                        viewModel.triggerNotificationLightingForIndicator(
                            context,
                            newValue,
                            indicatorY,
                            indicatorScale,
                        )
                    },
                    valueRange = 0f..100f,
                    valueFormatter = { "%.1f%%".format(it) },
                    onValueChangeFinished = {
                        viewModel.saveNotificationLightingIndicatorX(context, indicatorX)
                        coroutineScope.launch {
                            delay(5000)
                            viewModel.removePreviewOverlay(context)
                        }
                    },
                    modifier = Modifier.highlight("notification_lighting_h_pos_title_2", highlightSetting),
                )

                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_v_pos_title),
                    value = indicatorY,
                    onValueChange = { newValue ->
                        indicatorY = newValue
                        HapticUtil.performSliderHaptic(view)
                        viewModel.triggerNotificationLightingForIndicator(
                            context,
                            indicatorX,
                            newValue,
                            indicatorScale,
                        )
                    },
                    valueRange = 0f..100f,
                    valueFormatter = { "%.1f%%".format(it) },
                    onValueChangeFinished = {
                        viewModel.saveNotificationLightingIndicatorY(context, indicatorY)
                        coroutineScope.launch {
                            delay(5000)
                            viewModel.removePreviewOverlay(context)
                        }
                    },
                    modifier = Modifier.highlight("notification_lighting_v_pos_title_2", highlightSetting),
                )
            }

            TranslatableText(
                stringResId = R.string.notification_lighting_indicator_adjustment_section,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            RoundedCardContainer(modifier = Modifier) {
                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_scale_title),
                    value = indicatorScale,
                    onValueChange = { newValue ->
                        indicatorScale = newValue
                        HapticUtil.performSliderHaptic(view)
                        viewModel.triggerNotificationLightingForIndicator(
                            context,
                            indicatorX,
                            indicatorY,
                            newValue,
                        )
                    },
                    valueRange = 0.5f..3f,
                    valueFormatter = { "%.1fx".format(it) },
                    onValueChangeFinished = {
                        viewModel.saveNotificationLightingIndicatorScale(context, indicatorScale)
                        coroutineScope.launch {
                            delay(5000)
                            viewModel.removePreviewOverlay(context)
                        }
                    },
                    modifier = Modifier.highlight("notification_lighting_scale_title", highlightSetting),
                )

                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_duration_title),
                    value = viewModel.notificationLightingPulseDuration.value,
                    onValueChange = {
                        viewModel.saveNotificationLightingPulseDuration(context, it)
                        HapticUtil.performSliderHaptic(view)
                    },
                    valueRange = 1000f..10000f,
                    increment = 100f,
                    valueFormatter = { "%.1fs".format(it / 1000f) },
                    onValueChangeFinished = { viewModel.triggerNotificationLighting(context) },
                    modifier = Modifier.highlight("notification_lighting_duration_title", highlightSetting),
                )
            }
        }

        // Animation Settings (Only for STROKE, GLOW, SWEEP and DASH)
        if (style == NotificationLightingStyle.STROKE ||
            style == NotificationLightingStyle.GLOW ||
            style == NotificationLightingStyle.SWEEP ||
            style == NotificationLightingStyle.DASH
        ) {
            TranslatableText(
                stringResId = R.string.settings_section_animation,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            RoundedCardContainer(modifier = Modifier) {
                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_pulse_count_title),
                    value = viewModel.notificationLightingPulseCount.value,
                    onValueChange = {
                        viewModel.saveNotificationLightingPulseCount(context, it)
                        HapticUtil.performSliderHaptic(view)
                    },
                    valueRange = 1f..5f,
                    steps = 3,
                    increment = 1f,
                    valueFormatter = { "%.1f".format(it) },
                    onValueChangeFinished = { viewModel.triggerNotificationLighting(context) },
                    modifier = Modifier.highlight("notification_lighting_pulse_count_title", highlightSetting),
                )

                ConfigSliderItem(
                    title = stringResource(R.string.notification_lighting_pulse_duration_title),
                    value = viewModel.notificationLightingPulseDuration.value,
                    onValueChange = {
                        viewModel.saveNotificationLightingPulseDuration(context, it)
                        HapticUtil.performSliderHaptic(view)
                    },
                    valueRange = 100f..10000f,
                    increment = 100f,
                    valueFormatter = { "%.1fs".format(it / 1000f) },
                    onValueChangeFinished = { viewModel.triggerNotificationLighting(context) },
                    modifier = Modifier.highlight("notification_lighting_pulse_duration_title", highlightSetting),
                )
            }
        }

        // Color Mode section
        if (style != NotificationLightingStyle.SYSTEM) {
            TranslatableText(
                stringResId = R.string.settings_section_color_mode,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            RoundedCardContainer(
                modifier = Modifier,
            ) {
                NotificationLightingColorModePicker(
                    selectedMode = viewModel.notificationLightingColorMode.value,
                    onModeSelected = { mode ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setNotificationLightingColorMode(mode, context)
                        viewModel.triggerNotificationLighting(context)
                    },
                    options =
                        if (style.usesRestrictedColorModes) {
                            listOf(
                                R.string.color_mode_material_you to NotificationLightingColorMode.SYSTEM,
                                R.string.color_mode_app_specific to NotificationLightingColorMode.APP_SPECIFIC,
                            )
                        } else {
                            listOf(
                                R.string.color_mode_system to NotificationLightingColorMode.SYSTEM,
                                R.string.color_mode_custom to NotificationLightingColorMode.CUSTOM,
                                R.string.color_mode_app_specific to NotificationLightingColorMode.APP_SPECIFIC,
                            )
                        },
                )

                if (viewModel.notificationLightingColorMode.value ==
                    NotificationLightingColorMode.APP_SPECIFIC
                ) {
                    FeatureCard(
                        title = stringResource(R.string.app_colors_card_title),
                        description = stringResource(R.string.app_colors_card_desc),
                        iconRes = R.drawable.rounded_palette_24,
                        isEnabled = true,
                        showToggle = false,
                        hasMoreSettings = true,
                        onToggle = {},
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            showAppColorsSheet = true
                        },
                        modifier = Modifier.highlight("app_colors_card_title", highlightSetting),
                    )
                }

                if (viewModel.notificationLightingColorMode.value == NotificationLightingColorMode.CUSTOM) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .background(
                                    color = MaterialTheme.colorScheme.surfaceBright,
                                    shape = RoundedCornerShape(MaterialTheme.shapes.extraSmall.bottomEnd),
                                ).padding(bottom = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val allColors =
                            remember {
                                val colors = mutableListOf<Int>()
                                val totalColumns = 21

                                for (page in 0..2) {
                                    val row1 = mutableListOf<Int>()
                                    val row2 = mutableListOf<Int>()
                                    val row3 = mutableListOf<Int>()

                                    for (col in 0..6) {
                                        val globalCol = page * 7 + col
                                        val hue = (globalCol.toFloat() / totalColumns) * 360f

                                        // Row 1: Light
                                        row1.add(
                                            android.graphics.Color.HSVToColor(
                                                floatArrayOf(
                                                    hue,
                                                    0.4f,
                                                    1.0f,
                                                ),
                                            ),
                                        )
                                        // Row 2: Regular
                                        row2.add(
                                            android.graphics.Color.HSVToColor(
                                                floatArrayOf(
                                                    hue,
                                                    0.85f,
                                                    1.0f,
                                                ),
                                            ),
                                        )
                                        // Row 3: Dark
                                        row3.add(
                                            android.graphics.Color.HSVToColor(
                                                floatArrayOf(
                                                    hue,
                                                    1.0f,
                                                    0.55f,
                                                ),
                                            ),
                                        )
                                    }
                                    colors.addAll(row1)
                                    colors.addAll(row2)
                                    colors.addAll(row3)
                                }
                                colors
                            }

                        val pages = allColors.chunked(21)
                        val pagerState = rememberPagerState(pageCount = { pages.size })
                        val currentCustomColor = viewModel.notificationLightingCustomColor.intValue

                        HorizontalPager(
                            state = pagerState,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(170.dp),
                        ) { pageIndex ->
                            val pageColors = pages[pageIndex]
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                val rows = pageColors.chunked(7)
                                rows.forEach { rowColors ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                    ) {
                                        rowColors.forEach { colorInt ->
                                            ColorCircle(
                                                color = Color(colorInt),
                                                isSelected = currentCustomColor == colorInt,
                                                size = 36.dp,
                                                onClick = {
                                                    HapticUtil.performVirtualKeyHaptic(view)
                                                    viewModel.setNotificationLightingCustomColor(
                                                        colorInt,
                                                        context,
                                                    )
                                                    viewModel.triggerNotificationLighting(context)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Pager Indicator
                        Row(
                            Modifier
                                .height(8.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            repeat(pages.size) { iteration ->
                                val color =
                                    if (pagerState.currentPage ==
                                        iteration
                                    ) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                Box(
                                    modifier =
                                        Modifier
                                            .padding(horizontal = 4.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                            .size(8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (style != NotificationLightingStyle.SYSTEM) {
            TranslatableText(
                stringResId = R.string.settings_section_ambient_display,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            TranslatableText(
                stringResId = R.string.ambient_display_hint,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            RoundedCardContainer {
                IconToggleItem(
                    iconRes = R.drawable.rounded_nightlight_24,
                    title = stringResource(R.string.ambient_display_title),
                    description = stringResource(R.string.ambient_display_desc),
                    isChecked = viewModel.isAmbientDisplayEnabled.value,
                    onCheckedChange = { checked ->
                        viewModel.setAmbientDisplayEnabled(checked, context)
                    },
                    modifier = Modifier.highlight("ambient_display", highlightSetting),
                )
                if (viewModel.isAmbientDisplayEnabled.value) {
                    IconToggleItem(
                        iconRes = R.drawable.rounded_mobile_lock_portrait_24,
                        title = stringResource(R.string.ambient_show_lock_screen_title),
                        description = stringResource(R.string.ambient_show_lock_screen_desc),
                        isChecked = viewModel.isAmbientShowLockScreenEnabled.value,
                        onCheckedChange = { checked ->
                            viewModel.setAmbientShowLockScreenEnabled(checked, context)
                        },
                        modifier = Modifier.highlight("ambient_show_lock_screen", highlightSetting),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))

        if (showAppSelectionSheet) {
            AppSelectionSheet(
                onDismissRequest = { showAppSelectionSheet = false },
                onLoadApps = { viewModel.loadNotificationLightingSelectedApps(it) },
                onSaveApps = { ctx, apps ->
                    viewModel.saveNotificationLightingSelectedApps(
                        ctx,
                        apps,
                    )
                },
                onAppToggle = { ctx, pkg, enabled ->
                    viewModel.updateNotificationLightingAppEnabled(
                        ctx,
                        pkg,
                        enabled,
                    )
                },
                context = context,
            )
        }

        if (showAppColorsSheet) {
            AppColorSelectionSheet(
                onDismissRequest = { showAppColorsSheet = false },
                onLoadAllowedApps = { viewModel.loadNotificationLightingSelectedApps(it) },
            )
        }

        if (showSweepShapesSheet) {
            SweepShapesBottomSheet(
                viewModel = viewModel,
                onDismissRequest = { showSweepShapesSheet = false },
            )
        }

        if (showPermissionsSheet) {
            PermissionsBottomSheet(
                onDismissRequest = { showPermissionsSheet = false },
                featureTitle = R.string.notification_lighting_style_system,
                permissions =
                    listOf(
                        PermissionItem(
                            iconRes = R.drawable.rounded_adb_24,
                            title = R.string.perm_shizuku_title,
                            description = R.string.perm_shizuku_desc,
                            dependentFeatures = listOf(R.string.notification_lighting_style_system),
                            actionLabel = R.string.perm_shizuku_install_action,
                            action = {
                                val intent =
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://github.com/rushiranpise/Shizuku-Next"),
                                    )
                                context.startActivity(intent)
                            },
                            secondaryActionLabel = R.string.action_refresh,
                            secondaryAction = { viewModel.check(context) },
                            isGranted = viewModel.isShizukuPermissionGranted.value,
                        ),
                    ),
            )
        }

        if (style == NotificationLightingStyle.SYSTEM) {
            TranslatableText(
                stringResId = R.string.notification_lighting_system_disclaimer,
                style = MaterialTheme.typography.bodySmall,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ColorCircle(
    color: Color,
    isSelected: Boolean,
    size: Dp = 40.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(color)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (isSelected) {
            Box(
                modifier =
                    Modifier
                        .size(size * 0.4f)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.8f)),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RipplePositionPicker(
    selectedPosition: NotificationLightingRipplePosition,
    onPositionSelected: (NotificationLightingRipplePosition) -> Unit,
    modifier: Modifier = Modifier,
) {
    val positions =
        listOf(
            NotificationLightingRipplePosition.AUTO,
            NotificationLightingRipplePosition.CENTER,
            NotificationLightingRipplePosition.MANUAL,
        )
    val labels =
        listOf(
            stringResource(R.string.notification_lighting_ripple_position_auto),
            stringResource(R.string.notification_lighting_ripple_position_center),
            stringResource(R.string.notification_lighting_ripple_position_manual),
        )
    val view = LocalView.current

    val selectedIndex = positions.indexOf(selectedPosition).coerceAtLeast(0)

    Row(
        modifier =
            modifier
                .background(
                    color = MaterialTheme.colorScheme.surfaceBright,
                ).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        val modifiers = List(positions.size) { Modifier.weight(1f) }

        positions.forEachIndexed { index, pos ->
            ToggleButton(
                checked = selectedIndex == index,
                onCheckedChange = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    onPositionSelected(pos)
                },
                modifier = modifiers[index].semantics { role = Role.RadioButton },
                shapes =
                    when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        positions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
            ) {
                Text(
                    text = labels[index],
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SweepPositionPicker(
    selectedPosition: NotificationLightingSweepPosition,
    onPositionSelected: (NotificationLightingSweepPosition) -> Unit,
    modifier: Modifier = Modifier,
) {
    val positions =
        listOf(
            NotificationLightingSweepPosition.LEFT,
            NotificationLightingSweepPosition.CENTER,
            NotificationLightingSweepPosition.RIGHT,
        )
    val labels =
        listOf(
            stringResource(R.string.notification_lighting_sweep_pos_left),
            stringResource(R.string.notification_lighting_sweep_pos_center),
            stringResource(R.string.notification_lighting_sweep_pos_right),
        )
    val view = LocalView.current

    val selectedIndex = positions.indexOf(selectedPosition).coerceAtLeast(0)

    Row(
        modifier =
            modifier
                .background(
                    color = MaterialTheme.colorScheme.surfaceBright,
                ).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        val modifiers = List(positions.size) { Modifier.weight(1f) }

        positions.forEachIndexed { index, pos ->
            ToggleButton(
                checked = selectedIndex == index,
                onCheckedChange = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    onPositionSelected(pos)
                },
                modifier = modifiers[index].semantics { role = Role.RadioButton },
                shapes =
                    when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        positions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
            ) {
                Text(
                    text = labels[index],
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
