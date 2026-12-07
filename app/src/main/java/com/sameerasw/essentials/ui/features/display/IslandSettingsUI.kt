/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - Display
 * File: IslandSettingsUI.kt
 * Description: UI settings composable for Island dynamic notifications feature.
 */

package com.sameerasw.essentials.ui.features.display

import androidx.compose.runtime.key
import androidx.compose.material3.IconButton
import com.sameerasw.essentials.translation.TranslatableText
import sh.calvin.reorderable.ReorderableColumn
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.IslandPriorityEntries
import com.sameerasw.essentials.island.remote.ProviderDiscovery
import com.sameerasw.essentials.island.remote.ProviderPriorities
import com.sameerasw.essentials.island.remote.ProviderTrustStore
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.background
import com.sameerasw.essentials.ui.core.pickers.ColorSwatchPicker
import com.sameerasw.essentials.ui.core.pickers.SegmentedPicker
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.sameerasw.essentials.ui.core.cards.LocalIconToggleStatus
import com.sameerasw.essentials.island.state.IslandPresence
import com.sameerasw.essentials.island.state.IslandItemsState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.Text
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.border
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import android.content.Intent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material3.Button
import android.widget.Toast
import com.sameerasw.essentials.FeatureSettingsActivity
import com.sameerasw.essentials.R
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.FeatureCard
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.AppSelectionSheet
import com.sameerasw.essentials.ui.core.sheets.PermissionsBottomSheet
import com.sameerasw.essentials.ui.features.consciousgate.CONSCIOUS_GATE_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.actions.GestureActionPickerSheet
import com.sameerasw.essentials.ui.features.display.actions.HorizontalSlideModeSheet
import com.sameerasw.essentials.services.handlers.SoundModeHandler
import com.sameerasw.essentials.ui.features.display.actions.horizontalSlideDescription
import com.sameerasw.essentials.ui.features.display.sheets.IslandAlarmOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandBatteryOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandBorderOutlineOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandBriefOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandAppOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandCallOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandDevicesBatteryBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandPulseShadowOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandNavigationOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandSoundModeOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandLiveUpdatesOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandStarlinkOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandTimeOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandCaffeinateOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandSignalOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandTimerOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.StatusGlanceCalendarOptionsBottomSheet
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.PermissionUIHelper
import com.sameerasw.essentials.utils.PermissionUtils
import com.sameerasw.essentials.utils.ShellUtils
import com.sameerasw.essentials.viewmodels.MainViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IslandSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var requestingPermissionsFor by remember { mutableStateOf<Pair<Int, List<String>>?>(null) }

    val prioritySettings = remember { SettingsRepository(context) }
    var reorderMode by remember { mutableStateOf(false) }
    var providerVersion by remember { mutableIntStateOf(0) }
    var providerOptionsFor by remember { mutableStateOf<Pair<String, String>?>(null) }
    var entryOptionsFor by remember { mutableStateOf<String?>(null) }
    val providerEntries = remember(providerVersion) { ProviderPriorities.entries(context, prioritySettings) }
    var savedRaw by remember { mutableStateOf(prioritySettings.getIslandPriorityOrder().orEmpty()) }
    val savedOrder = remember(savedRaw, providerEntries) { IslandPriorityEntries.normalize(savedRaw, providerEntries) }
    var workingOrder by remember { mutableStateOf(savedOrder) }
    var savedHidden by remember { mutableStateOf(prioritySettings.getIslandHiddenEntries()) }
    val setEntryEnabled: (String, Boolean) -> Unit = { id, enabled ->
        when (id) {
            "live_updates" -> viewModel.setIslandNotifKeepProgress(enabled)
            "notifications" -> viewModel.setIslandShowNotifications(enabled)
            "time" -> viewModel.setIslandShowTimeBattery(enabled)
            "battery" -> viewModel.setIslandShowBattery(enabled)
            "flashlight" -> viewModel.setIslandShowFlashlight(enabled)
            "timer" -> viewModel.setIslandShowTimers(enabled)
            "media" -> viewModel.setIslandShowMedia(enabled)
            "conscious_gate" -> viewModel.setIslandShowConsciousGate(enabled)
            "caffeinate" -> viewModel.setIslandShowCaffeinate(enabled)
            "travel" -> viewModel.setIslandShowTravel(enabled)
            "calendar" -> viewModel.setIslandShowCalendar(enabled)
            "sound_mode" -> viewModel.setIslandShowSoundMode(enabled)
            "network" -> viewModel.setIslandShowNetwork(enabled)
            "alarm" -> viewModel.setIslandShowAlarm(enabled)
            "navigation" -> viewModel.setIslandShowNavigation(enabled)
            "hotspot" -> viewModel.setIslandShowHotspot(enabled)
            "device_state" -> viewModel.setIslandShowDeviceState(enabled)
            "starlink" -> viewModel.setIslandShowStarlink(enabled)
            "devices" -> viewModel.setIslandShowDevices(enabled)
            else -> if (IslandPriorityEntries.isProvider(id)) {
                ProviderTrustStore(prioritySettings).setHiddenFromIsland(IslandPriorityEntries.providerPackage(id), !enabled)
                providerVersion++
            }
        }
    }
    var showMediaAppSelectionSheet by remember { mutableStateOf(false) }
    var showCalendarOptionsSheet by remember { mutableStateOf(false) }
    var showSoundModeOptionsSheet by remember { mutableStateOf(false) }
    var showLiveUpdatesOptionsSheet by remember { mutableStateOf(false) }
    var showDevicesBatterySheet by remember { mutableStateOf(false) }
    var showTimeOptionsSheet by remember { mutableStateOf(false) }
    var showStarlinkOptionsSheet by remember { mutableStateOf(false) }
    var showBatteryOptionsSheet by remember { mutableStateOf(false) }
    var showTimerOptionsSheet by remember { mutableStateOf(false) }
    var showCaffeinateOptionsSheet by remember { mutableStateOf(false) }
    var showCallOptionsSheet by remember { mutableStateOf(false) }
    var showSignalOptionsSheet by remember { mutableStateOf(false) }
    var showAlarmOptionsSheet by remember { mutableStateOf(false) }
    var showNavigationOptionsSheet by remember { mutableStateOf(false) }
    var showBriefOptionsSheet by remember { mutableStateOf(highlightSetting == "island_brief_show_alarm") }

    if (requestingPermissionsFor != null) {
        val (titleRes, permKeys) = requestingPermissionsFor!!
        val permissionItems = PermissionUIHelper.getPermissionItems(permKeys, context, viewModel)
        PermissionsBottomSheet(
            onDismissRequest = {
                requestingPermissionsFor = null
                viewModel.check(context)
            },
            featureTitle = stringResource(titleRes),
            permissions = permissionItems,
        )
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
                iconRes = R.drawable.rounded_notifications_unread_24,
                title = stringResource(R.string.island_enable_title),
                isChecked = viewModel.isIslandEnabled.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    if (checked) {
                        if (!viewModel.isAccessibilityEnabled.value) {
                            requestingPermissionsFor = Pair(R.string.island_title, listOf("ACCESSIBILITY", "NOTIFICATION_LISTENER"))
                        } else {
                            viewModel.setIslandEnabled(true)
                        }
                    } else {
                        viewModel.setIslandEnabled(false)
                    }
                },
                modifier = Modifier.highlight("island_enabled", highlightSetting),
            )
        }

        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            ISLAND_SUB_PAGES.forEach { (featureId, titleRes, iconRes) ->
                FeatureCard(
                    whatsNewId = featureId,
                    title = titleRes,
                    iconRes = iconRes,
                    isEnabled = true,
                    showToggle = false,
                    onToggle = {},
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        context.startActivity(
                            Intent(context, FeatureSettingsActivity::class.java).apply {
                                putExtra("feature", featureId)
                            },
                        )
                    },
                )
            }
        }

        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            IconToggleItem(
                iconRes = R.drawable.rounded_calendar_today_24,
                title = stringResource(R.string.island_brief_title),
                description = stringResource(R.string.island_brief_desc),
                isChecked = viewModel.isIslandBriefEnabled.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandBriefEnabled(checked)
                },
                onSettingsClick = { showBriefOptionsSheet = true },
                modifier = Modifier.highlight("island_brief_enabled", highlightSetting),
            )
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall)
                    .padding(top = 12.dp)
                    .highlight("island_max_items", highlightSetting),
            ) {
                TranslatableText(
                    stringResId = R.string.island_max_items_title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                SegmentedPicker(
                    items = listOf(1, 2, 3, 4, 5, 6),
                    selectedItem = viewModel.islandMaxItems.value,
                    onItemSelected = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandMaxItems(it)
                    },
                    labelProvider = { it.toString() },
                    title = R.string.island_max_items_title,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            val renderEntryBody: @Composable (String, (@Composable () -> Unit)?) -> Unit = { entryId, handle ->
                when (entryId) {
                    "calls" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.rounded_call_24,
                        title = stringResource(R.string.island_show_calls_title),
                        isChecked = viewModel.isIslandShowCalls.value && PermissionUtils.hasCallPermissions(context),
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            if (checked && !PermissionUtils.hasCallPermissions(context)) {
                                requestingPermissionsFor = Pair(R.string.island_title, listOf("READ_PHONE_STATE", "ANSWER_PHONE_CALLS", "READ_CONTACTS"))
                            } else {
                                viewModel.setIslandShowCalls(checked)
                            }
                        },
                        onSettingsClick = { showCallOptionsSheet = true },
                        modifier = Modifier.highlight("island_show_calls", highlightSetting),
                    )
                    "live_updates" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.rounded_downloading_24,
                        title = stringResource(R.string.island_live_updates_title),
                        isChecked = viewModel.isIslandNotifKeepProgress.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandNotifKeepProgress(checked)
                        },
                        onSettingsClick = { showLiveUpdatesOptionsSheet = true },
                        modifier = Modifier.highlight("island_notif_keep_progress", highlightSetting),
                    )
                    "notifications" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.rounded_notifications_unread_24,
                        title = stringResource(R.string.island_section_notifications),
                        isChecked = viewModel.isIslandShowNotifications.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandShowNotifications(checked)
                        },
                        onSettingsClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            context.startActivity(
                                Intent(context, FeatureSettingsActivity::class.java).apply {
                                    putExtra("feature", ISLAND_NOTIFICATIONS_FEATURE_ID)
                                },
                            )
                        },
                        modifier = Modifier.highlight("island_show_notifications", highlightSetting),
                    )
                    "time" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.rounded_schedule_24,
                        title = stringResource(R.string.island_show_time_title),
                        isChecked = viewModel.isIslandShowTimeBattery.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandShowTimeBattery(checked)
                        },
                        onSettingsClick = { showTimeOptionsSheet = true },
                        modifier = Modifier.highlight("island_show_time_battery", highlightSetting),
                    )
                    "battery" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.rounded_battery_android_0_24,
                        title = stringResource(R.string.island_show_battery_title),
                        isChecked = viewModel.isIslandShowBattery.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandShowBattery(checked)
                        },
                        onSettingsClick = { showBatteryOptionsSheet = true },
                        modifier = Modifier.highlight("island_show_battery", highlightSetting),
                    )
                    "flashlight" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.rounded_flashlight_on_24,
                        title = stringResource(R.string.feat_flashlight_title),
                        isChecked = viewModel.isIslandShowFlashlight.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandShowFlashlight(checked)
                        },
                        onSettingsClick = { entryOptionsFor = "flashlight" },
                        modifier = Modifier.highlight("island_show_flashlight", highlightSetting),
                    )
                    "timer" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.rounded_timer_24,
                        title = stringResource(R.string.island_show_timers_title),
                        isChecked = viewModel.isIslandShowTimers.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandShowTimers(checked)
                        },
                        onSettingsClick = { showTimerOptionsSheet = true },
                        modifier = Modifier.highlight("island_show_timers", highlightSetting),
                    )
                    "media" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.rounded_motion_play_24,
                        title = stringResource(R.string.duo_show_media_title),
                        isChecked = viewModel.isIslandShowMedia.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandShowMedia(checked)
                        },
                        onSettingsClick = { showMediaAppSelectionSheet = true },
                        modifier = Modifier.highlight("island_show_media", highlightSetting),
                    )
                    "conscious_gate" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.rounded_pause_24,
                        title = stringResource(R.string.feat_conscious_gate_title),
                        isChecked = viewModel.isIslandShowConsciousGate.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandShowConsciousGate(checked)
                        },
                        onSettingsClick = { entryOptionsFor = "conscious_gate" },
                        modifier = Modifier.highlight("island_show_conscious_gate", highlightSetting),
                    )
                    "caffeinate" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.rounded_coffee_24,
                        title = stringResource(R.string.feat_caffeinate_title),
                        isChecked = viewModel.isIslandShowCaffeinate.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandShowCaffeinate(checked)
                        },
                        onSettingsClick = { showCaffeinateOptionsSheet = true },
                        modifier = Modifier.highlight("island_show_caffeinate", highlightSetting),
                    )
                    "travel" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.round_navigation_24,
                        title = stringResource(R.string.feat_location_reached_title),
                        isChecked = viewModel.isIslandShowTravel.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandShowTravel(checked)
                        },
                        onSettingsClick = { entryOptionsFor = "travel" },
                        modifier = Modifier.highlight("island_show_travel", highlightSetting),
                    )
                    "calendar" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.rounded_calendar_today_24,
                        title = stringResource(R.string.status_glance_show_calendar_title),
                        isChecked = viewModel.isIslandShowCalendar.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            if (checked && !viewModel.isCalendarPermissionGranted.value) {
                                requestingPermissionsFor = Pair(R.string.island_title, listOf("READ_CALENDAR"))
                            } else {
                                viewModel.setIslandShowCalendar(checked)
                            }
                        },
                        onSettingsClick = { showCalendarOptionsSheet = true },
                        modifier = Modifier.highlight("island_show_calendar", highlightSetting),
                    )
                    "sound_mode" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.rounded_volume_up_24,
                        title = stringResource(R.string.island_show_sound_mode_title),
                        isChecked = viewModel.isIslandShowSoundMode.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandShowSoundMode(checked)
                        },
                        onSettingsClick = { showSoundModeOptionsSheet = true },
                        modifier = Modifier.highlight("island_show_sound_mode", highlightSetting),
                    )
                    "network" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.rounded_android_wifi_3_bar_24,
                        title = stringResource(R.string.island_show_network_title),
                        isChecked = viewModel.isIslandShowNetwork.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandShowNetwork(checked)
                        },
                        onSettingsClick = { showSignalOptionsSheet = true },
                        modifier = Modifier.highlight("island_show_network", highlightSetting),
                    )
                    "alarm" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.rounded_alarm_24,
                        title = stringResource(R.string.island_show_alarm_title),
                        isChecked = viewModel.isIslandShowAlarm.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandShowAlarm(checked)
                        },
                        onSettingsClick = { showAlarmOptionsSheet = true },
                        modifier = Modifier.highlight("island_show_alarm", highlightSetting),
                    )
                    "navigation" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.round_navigation_24,
                        title = stringResource(R.string.island_show_navigation_title),
                        isChecked = viewModel.isIslandShowNavigation.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandShowNavigation(checked)
                        },
                        onSettingsClick = { showNavigationOptionsSheet = true },
                        modifier = Modifier.highlight("island_show_navigation", highlightSetting),
                    )
                    "hotspot" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.rounded_wifi_tethering_24,
                        title = stringResource(R.string.island_show_hotspot_title),
                        isChecked = viewModel.isIslandShowHotspot.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandShowHotspot(checked)
                            if (checked) {
                                val missing = mutableListOf<String>()
                                if (!PermissionUtils.hasUsageStatsPermission(context)) missing.add("USAGE_STATS")
                                if (!ShellUtils.isAvailable(context) || !ShellUtils.hasPermission(context)) missing.add("SHIZUKU")
                                if (missing.isNotEmpty()) requestingPermissionsFor = Pair(R.string.island_title, missing)
                            }
                        },
                        onSettingsClick = { entryOptionsFor = "hotspot" },
                        modifier = Modifier.highlight("island_show_hotspot", highlightSetting),
                    )
                    "starlink" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.ic_starlink_24,
                        title = stringResource(R.string.island_show_starlink_title),
                        isChecked = viewModel.isIslandShowStarlink.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandShowStarlink(checked)
                        },
                        onSettingsClick = { showStarlinkOptionsSheet = true },
                        modifier = Modifier.highlight("island_show_starlink", highlightSetting),
                    )
                    "device_state" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.rounded_lock_24,
                        title = stringResource(R.string.island_show_device_state_title),
                        isChecked = viewModel.isIslandShowDeviceState.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandShowDeviceState(checked)
                        },
                        onSettingsClick = { entryOptionsFor = "device_state" },
                        modifier = Modifier.highlight("island_show_device_state", highlightSetting),
                    )
                    "devices" -> IconToggleItem(
                        dragHandle = handle,
                        iconRes = R.drawable.rounded_bluetooth_24,
                        title = stringResource(R.string.island_show_devices_title),
                        isChecked = viewModel.isIslandShowDevices.value && PermissionUtils.hasBluetoothPermission(context),
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            if (checked && !PermissionUtils.hasBluetoothPermission(context)) {
                                requestingPermissionsFor = Pair(R.string.island_title, listOf("BLUETOOTH_CONNECT", "BLUETOOTH_SCAN"))
                            } else {
                                viewModel.setIslandShowDevices(checked)
                            }
                        },
                        onSettingsClick = { showDevicesBatterySheet = true },
                        modifier = Modifier.highlight("island_show_devices", highlightSetting),
                    )
                    else -> if (IslandPriorityEntries.isProvider(entryId)) {
                        val packageName = IslandPriorityEntries.providerPackage(entryId)
                        val provider = remember(packageName, providerVersion) { ProviderDiscovery.find(context, packageName) }
                        if (provider != null) {
                            IconToggleItem(
                                dragHandle = handle,
                                leadingIcon = ProviderAppIcon(provider.packageName),
                                title = provider.label,
                                isChecked = !ProviderTrustStore(prioritySettings).isHiddenFromIsland(packageName),
                                onCheckedChange = { checked ->
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    ProviderTrustStore(prioritySettings).setHiddenFromIsland(packageName, !checked)
                                    providerVersion++
                                },
                                onSettingsClick = { providerOptionsFor = provider.packageName to provider.label },
                                modifier = Modifier.highlight("island_provider_show_on_update", highlightSetting),
                            )
                        }
                    }
                }
            }
            val presenceMap by IslandItemsState.presence.collectAsState()
            val renderEntry: @Composable (String, (@Composable () -> Unit)?) -> Unit = { entryId, handle ->
                val groups = if (entryId == "calls") setOf("call") else IslandPriorityEntries.entries(providerEntries).firstOrNull { it.id == entryId }?.pluginIds.orEmpty()
                val presence = groups.mapNotNull { presenceMap[it] }.let { found ->
                    found.firstOrNull { it == IslandPresence.Shown } ?: found.firstOrNull()
                }
                CompositionLocalProvider(LocalIconToggleStatus provides { IslandPresenceDot(presence) }) { renderEntryBody(entryId, handle) }
            }
            renderEntry("calls", null)
            ReorderableColumn(
                list = if (reorderMode) workingOrder else savedOrder.filter { it !in savedHidden },
                onSettle = { from, to -> workingOrder = workingOrder.toMutableList().apply { add(to, removeAt(from)) } },
                verticalArrangement = Arrangement.spacedBy(2.dp),
                onMove = { HapticUtil.performVirtualKeyHaptic(view) },
            ) { index, entryId, _ ->
                key(entryId) {
                    ReorderableItem {
                        if (entryId == IslandPriorityEntries.HIDE_LINE) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                HorizontalDivider(modifier = Modifier.weight(1f))
                                Text(
                                    text = stringResource(R.string.island_reorder_hide_line),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                HorizontalDivider(modifier = Modifier.weight(1f))
                            }
                            return@ReorderableItem
                        }
                        val belowLine = reorderMode && index > workingOrder.indexOf(IslandPriorityEntries.HIDE_LINE)
                        Box(modifier = Modifier.alpha(if (belowLine) 0.45f else 1f)) {
                        renderEntry(
                            entryId,
                            if (reorderMode) {
                                {
                                    IconButton(
                                        modifier = Modifier.draggableHandle(),
                                        onClick = {},
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.rounded_drag_handle_24),
                                            contentDescription = stringResource(R.string.content_desc_drag_reorder),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                            } else {
                                null
                            },
                        )
                        }
                    }
                }
            }
        }

        IslandPriorityActions(
            editing = reorderMode,
            onStart = {
                workingOrder = savedOrder.filter { it !in savedHidden } +
                    IslandPriorityEntries.HIDE_LINE +
                    savedOrder.filter { it in savedHidden }
                reorderMode = true
            },
            onSave = {
                val lineIndex = workingOrder.indexOf(IslandPriorityEntries.HIDE_LINE)
                val order = workingOrder - IslandPriorityEntries.HIDE_LINE
                val hidden = workingOrder.drop(lineIndex + 1).toSet()
                (hidden - savedHidden).forEach { setEntryEnabled(it, false) }
                (savedHidden - hidden).forEach { setEntryEnabled(it, true) }
                prioritySettings.setIslandHiddenEntries(hidden)
                prioritySettings.setIslandPriorityOrder(order.takeIf { it != IslandPriorityEntries.defaultOrder(providerEntries) })
                savedRaw = order
                savedHidden = hidden
                reorderMode = false
            },
            onReset = {
                val default = IslandPriorityEntries.defaultOrder(providerEntries)
                val hidden = SettingsRepository.DEFAULT_ISLAND_HIDDEN_ENTRIES
                workingOrder = default.filter { it !in hidden } + IslandPriorityEntries.HIDE_LINE + default.filter { it in hidden }
            },
        )

        IslandProvidersSection(onChanged = { providerVersion++ })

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
                    title = stringResource(R.string.island_combine_with_duo),
                    isChecked = viewModel.isDuoIslandCombined.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setDuoIslandCombined(checked)
                    },
                    modifier = Modifier.highlight("duo_island_combined", highlightSetting),
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }

    if (showMediaAppSelectionSheet) {
        AppSelectionSheet(
            title = stringResource(R.string.island_media_config_title),
            onDismissRequest = { showMediaAppSelectionSheet = false },
            onLoadApps = { viewModel.loadIslandMediaApps(it) },
            onSaveApps = { ctx, apps -> viewModel.saveIslandMediaApps(ctx, apps) },
            onAppToggle = { ctx, pkg, enabled -> viewModel.updateIslandMediaAppEnabled(ctx, pkg, enabled) },
            context = context,
            headerContent = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    com.sameerasw.essentials.ui.features.display.sheets.IslandVisibilityOptions("media")
                    Column(
                        modifier = Modifier.highlight("island_media_player_style", highlightSetting),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TranslatableText(
                            stringResId = R.string.island_media_player_style_title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                        com.sameerasw.essentials.ui.features.display.sheets.MediaPlayerStylePicker(
                            selected = viewModel.islandMediaPlayerStyle.value,
                            onSelect = viewModel::setIslandMediaPlayerStyle,
                        )
                    }
                    RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                        AnimatedVisibility(
                            visible = viewModel.isIslandLineStageEnabled.value,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            IconToggleItem(
                                iconRes = R.drawable.rounded_music_note_24,
                                title = stringResource(R.string.island_media_peek_song_change_title),
                                isChecked = viewModel.isIslandMediaPeekSongChange.value,
                                onCheckedChange = { checked ->
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    viewModel.setIslandMediaPeekSongChange(checked)
                                },
                                modifier = Modifier.highlight("island_media_peek_song_change", highlightSetting),
                            )
                        }
                        IconToggleItem(
                            iconRes = R.drawable.rounded_pause_24,
                            title = stringResource(R.string.island_media_keep_when_paused_title),
                            isChecked = viewModel.isIslandMediaKeepWhenPaused.value,
                            onCheckedChange = { checked ->
                                HapticUtil.performVirtualKeyHaptic(view)
                                viewModel.setIslandMediaKeepWhenPaused(checked)
                            },
                            modifier = Modifier.highlight("island_media_keep_when_paused", highlightSetting),
                        )
                        IconToggleItem(
                            iconRes = R.drawable.rounded_skip_previous_24,
                            title = stringResource(R.string.island_media_show_previous_title),
                            isChecked = viewModel.isIslandMediaShowPrevious.value,
                            onCheckedChange = { checked ->
                                HapticUtil.performVirtualKeyHaptic(view)
                                viewModel.setIslandMediaShowPrevious(checked)
                            },
                            modifier = Modifier.highlight("island_media_show_previous", highlightSetting),
                        )
                        IconToggleItem(
                            iconRes = R.drawable.rounded_favorite_24,
                            title = stringResource(R.string.island_media_show_like_title),
                            isChecked = viewModel.isIslandMediaShowLike.value,
                            onCheckedChange = { checked ->
                                HapticUtil.performVirtualKeyHaptic(view)
                                viewModel.setIslandMediaShowLike(checked)
                            },
                            modifier = Modifier.highlight("island_media_show_like", highlightSetting),
                        )
                        IconToggleItem(
                            iconRes = R.drawable.rounded_palette_24,
                            title = stringResource(R.string.island_media_use_art_color_title),
                            isChecked = viewModel.isIslandMediaUseArtColor.value,
                            onCheckedChange = { checked ->
                                HapticUtil.performVirtualKeyHaptic(view)
                                viewModel.setIslandMediaUseArtColor(checked)
                            },
                            modifier = Modifier.highlight("island_media_use_art_color", highlightSetting),
                        )
                    }
                    if (viewModel.isIslandSecondaryBubble.value) {
                        RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                            IconToggleItem(
                                iconRes = R.drawable.rounded_bubble_24,
                                title = stringResource(R.string.island_media_bubble_title),
                                isChecked = viewModel.isIslandMediaBubble.value,
                                onCheckedChange = { checked ->
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    viewModel.setIslandMediaBubble(checked)
                                },
                                modifier = Modifier.highlight("island_media_bubble", highlightSetting),
                            )
                            AnimatedVisibility(
                                visible = viewModel.isIslandMediaBubble.value,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut(),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    IconToggleItem(
                                        iconRes = R.drawable.rounded_pill_24,
                                        title = stringResource(R.string.island_media_bubble_wide_title),
                                        isChecked = viewModel.isIslandMediaBubbleWide.value,
                                        onCheckedChange = { checked ->
                                            HapticUtil.performVirtualKeyHaptic(view)
                                            viewModel.setIslandMediaBubbleWide(checked)
                                        },
                                        modifier = Modifier.highlight("island_media_bubble_wide", highlightSetting),
                                    )
                                    AnimatedVisibility(
                                        visible = viewModel.isIslandMediaBubbleWide.value,
                                        enter = expandVertically() + fadeIn(),
                                        exit = shrinkVertically() + fadeOut(),
                                    ) {
                                        IconToggleItem(
                                            iconRes = R.drawable.rounded_image_24,
                                            title = stringResource(R.string.island_media_bubble_fill_art_title),
                                            isChecked = viewModel.isIslandMediaBubbleFillArt.value,
                                            onCheckedChange = { checked ->
                                                HapticUtil.performVirtualKeyHaptic(view)
                                                viewModel.setIslandMediaBubbleFillArt(checked)
                                            },
                                            modifier = Modifier.highlight("island_media_bubble_fill_art", highlightSetting),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                        IconToggleItem(
                            iconRes = R.drawable.rounded_push_pin_24,
                            title = stringResource(R.string.island_media_keep_expanded_title),
                            isChecked = viewModel.isIslandMediaKeepExpanded.value,
                            onCheckedChange = { checked ->
                                HapticUtil.performVirtualKeyHaptic(view)
                                viewModel.setIslandMediaKeepExpanded(checked)
                            },
                            modifier = Modifier.highlight("island_media_keep_expanded", highlightSetting),
                        )
                    }
                    TranslatableText(
                        stringResId = R.string.duo_media_skip_apps_title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            },
        )
    }

    if (showBriefOptionsSheet) {
        IslandBriefOptionsBottomSheet(
            viewModel = viewModel,
            onDismissRequest = { showBriefOptionsSheet = false },
            highlightSetting = highlightSetting,
        )
    }

    if (showLiveUpdatesOptionsSheet) {
        IslandLiveUpdatesOptionsBottomSheet(onDismissRequest = { showLiveUpdatesOptionsSheet = false })
    }

    if (showSoundModeOptionsSheet) {
        IslandSoundModeOptionsBottomSheet(
            viewModel = viewModel,
            onDismissRequest = { showSoundModeOptionsSheet = false },
        )
    }

    if (showNavigationOptionsSheet) {
        IslandNavigationOptionsBottomSheet(
            viewModel = viewModel,
            onDismissRequest = { showNavigationOptionsSheet = false },
        )
    }

    if (showAlarmOptionsSheet) {
        IslandAlarmOptionsBottomSheet(
            viewModel = viewModel,
            onDismissRequest = { showAlarmOptionsSheet = false },
        )
    }

    if (showSignalOptionsSheet) {
        IslandSignalOptionsBottomSheet(onDismissRequest = { showSignalOptionsSheet = false })
    }

    providerOptionsFor?.let { (pkg, label) ->
        IslandAppOptionsBottomSheet(packageName = pkg, label = label, onDismissRequest = { providerOptionsFor = null })
    }
    entryOptionsFor?.let { entryId ->
        com.sameerasw.essentials.ui.features.display.sheets.IslandEntryOptionsBottomSheet(
            entryId = entryId,
            onDismissRequest = { entryOptionsFor = null },
            moreSettingsTitle = if (entryId == "conscious_gate") stringResource(R.string.feat_conscious_gate_title) else null,
            onMoreSettings =
                if (entryId == "conscious_gate") {
                    {
                        entryOptionsFor = null
                        context.startActivity(
                            Intent(context, FeatureSettingsActivity::class.java).apply {
                                putExtra("feature", CONSCIOUS_GATE_FEATURE_ID)
                            },
                        )
                    }
                } else {
                    null
                },
        )
    }

    if (showCallOptionsSheet) {
        IslandCallOptionsBottomSheet(onDismissRequest = { showCallOptionsSheet = false })
    }

    if (showTimerOptionsSheet) {
        IslandTimerOptionsBottomSheet(
            viewModel = viewModel,
            onDismissRequest = { showTimerOptionsSheet = false },
        )
    }

    if (showCaffeinateOptionsSheet) {
        IslandCaffeinateOptionsBottomSheet(onDismissRequest = { showCaffeinateOptionsSheet = false })
    }

    if (showStarlinkOptionsSheet) {
        IslandStarlinkOptionsBottomSheet(
            onDismissRequest = { showStarlinkOptionsSheet = false },
        )
    }

    if (showTimeOptionsSheet) {
        IslandTimeOptionsBottomSheet(
            onDismissRequest = { showTimeOptionsSheet = false },
        )
    }

    if (showBatteryOptionsSheet) {
        IslandBatteryOptionsBottomSheet(
            viewModel = viewModel,
            onDismissRequest = { showBatteryOptionsSheet = false },
        )
    }

    if (showDevicesBatterySheet) {
        IslandDevicesBatteryBottomSheet(
            viewModel = viewModel,
            onDismissRequest = { showDevicesBatterySheet = false },
        )
    }

    if (showCalendarOptionsSheet) {
        StatusGlanceCalendarOptionsBottomSheet(
            viewModel = viewModel,
            onDismissRequest = { showCalendarOptionsSheet = false },
            allowIconEdit = true,
        )
    }
}

@Composable
private fun IslandPresenceDot(presence: IslandPresence?) {
    val color = MaterialTheme.colorScheme.primary
    Box(Modifier.size(10.dp), contentAlignment = Alignment.Center) {
        when (presence) {
            IslandPresence.Shown -> Box(Modifier.size(8.dp).background(color, CircleShape))
            IslandPresence.Hidden -> Box(Modifier.size(8.dp).border(1.5.dp, color, CircleShape))
            null -> Unit
        }
    }
}
