/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - Display
 * File: IslandTimerOptionsBottomSheet.kt
 * Description: Bottom sheet for configuring Island timer and stopwatch options.
 */

package com.sameerasw.essentials.ui.features.display.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.AppSelectionSheet
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.viewmodels.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IslandTimerOptionsBottomSheet(
    viewModel: MainViewModel,
    onDismissRequest: () -> Unit,
) {
    val view = LocalView.current
    val context = LocalContext.current
    var showAppSelectionSheet by remember { mutableStateOf(false) }
    var showStackInfo by remember { mutableStateOf(false) }

    if (showStackInfo) {
        TimerStackInfoBottomSheet(onDismissRequest = { showStackInfo = false })
    }

    EssentialsBottomSheet(
        onDismissRequest = onDismissRequest,
        scrollState = rememberScrollState(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TranslatableText(
                stringResId = R.string.island_timer_options_title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
            )

            RoundedCardContainer(
                spacing = 2.dp,
                cornerRadius = 24.dp,
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_fiber_smart_record_24,
                    title = stringResource(R.string.island_timers_show_screen_recorder_title),
                    isChecked = viewModel.isIslandTimersShowScreenRecorder.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandTimersShowScreenRecorder(checked)
                    },
                    modifier = Modifier.highlight("island_timer_options_island_timers_show_screen_recorder_title"),
                )
                IslandPrefToggle(
                    settingKey = SettingsRepository.KEY_ISLAND_TIMERS_PEEK_ON_START,
                    iconRes = R.drawable.rounded_timer_24,
                    title = stringResource(R.string.island_timers_peek_on_start_title),
                    defaultValue = true,
                    modifier = Modifier.highlight("island_timer_options_island_timers_peek_on_start_title"),
                )
                IslandPrefToggle(
                    settingKey = SettingsRepository.KEY_ISLAND_TIMERS_STACK,
                    iconRes = R.drawable.rounded_av_timer_24,
                    title = stringResource(R.string.island_timers_stack_title),
                    onInfoClick = { showStackInfo = true },
                    modifier = Modifier.highlight("island_timer_options_island_timers_stack_title"),
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_apps_24,
                    title = stringResource(R.string.island_timers_filter_apps_title),
                    isChecked = viewModel.isIslandTimersFilterApps.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandTimersFilterApps(checked)
                    },
                    modifier = Modifier.highlight("island_timer_options_island_timers_filter_apps_title"),
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_apps_24,
                    title = stringResource(R.string.action_select_apps),
                    showToggle = false,
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        showAppSelectionSheet = true
                    },
                    modifier = Modifier.highlight("island_timer_options_action_select_apps"),
                )
            }
            IslandVisibilityOptions("timer")
        }
    }

    if (showAppSelectionSheet) {
        AppSelectionSheet(
            onDismissRequest = { showAppSelectionSheet = false },
            onLoadApps = { viewModel.loadIslandTimersSelectedApps(it) },
            onSaveApps = { ctx, apps -> viewModel.saveIslandTimersSelectedApps(ctx, apps) },
            onAppToggle = { ctx, pkg, enabled -> viewModel.updateIslandTimersAppEnabled(ctx, pkg, enabled) },
            context = context,
        )
    }
}
