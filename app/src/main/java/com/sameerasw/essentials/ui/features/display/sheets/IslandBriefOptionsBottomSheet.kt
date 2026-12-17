/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - Display
 * File: IslandBriefOptionsBottomSheet.kt
 * Description: Bottom sheet for configuring Island Brief options.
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.plugins.brief.BriefPlugin
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.ui.modifiers.whatsNewSetting
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.viewmodels.MainViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IslandBriefOptionsBottomSheet(
    viewModel: MainViewModel,
    onDismissRequest: () -> Unit,
    highlightSetting: String? = null,
) {
    val view = LocalView.current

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
                stringResId = R.string.island_brief_options_title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
            )

            RoundedCardContainer(
                spacing = 2.dp,
                cornerRadius = 24.dp,
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_alarm_24,
                    title = stringResource(R.string.island_brief_show_alarm_title),
                    isChecked = viewModel.isIslandBriefShowAlarm.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandBriefShowAlarm(checked)
                    },
                    modifier = Modifier.highlight("island_brief_show_alarm", highlightSetting),
                )

                IslandPrefToggle(
                    settingKey = SettingsRepository.KEY_ISLAND_BRIEF_TWO_LINE_HEADER,
                    iconRes = R.drawable.rounded_calendar_today_24,
                    title = stringResource(R.string.island_brief_two_line_header_title),
                )

                IslandPrefToggle(
                    settingKey = SettingsRepository.KEY_ISLAND_BRIEF_SHOW_SECONDS,
                    iconRes = R.drawable.rounded_schedule_24,
                    title = stringResource(R.string.island_time_show_seconds_title),
                )

                IconToggleItem(
                    iconRes = R.drawable.rounded_search_24,
                    title = stringResource(R.string.island_brief_app_search_title),
                    isChecked = viewModel.isIslandBriefAppSearch.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandBriefAppSearch(checked)
                    },
                    modifier = Modifier.highlight("island_brief_app_search", highlightSetting),
                )

                if (viewModel.isIslandBriefAppSearch.value) {
                    IslandPrefToggle(
                        settingKey = SettingsRepository.KEY_ISLAND_BRIEF_APP_SEARCH_BUBBLES,
                        iconRes = R.drawable.rounded_bubble_24,
                        title = stringResource(R.string.island_brief_app_search_bubbles_title),
                        modifier = Modifier.highlight("island_brief_app_search_bubbles", highlightSetting),
                    )
                }

                ConfigSliderItem(
                    modifier = Modifier.whatsNewSetting("island_brief_event_count").highlight("island_brief_event_count_title", highlightSetting),
                    title = stringResource(R.string.island_brief_event_count_title),
                    value = viewModel.islandBriefEventCount.intValue.toFloat(),
                    onValueChange = {
                        val count = it.roundToInt()
                        if (count != viewModel.islandBriefEventCount.intValue) {
                            HapticUtil.performUIHaptic(view)
                            viewModel.setIslandBriefEventCount(count)
                        }
                    },
                    valueRange = 1f..5f,
                    steps = 3,
                    increment = 1f,
                    iconRes = R.drawable.rounded_calendar_today_24,
                )
            }

            IslandVisibilityOptions(
                entryId = BriefPlugin.ITEM_KEY,
                showChip = false,
                showBriefOnly = false,
                lockTitleRes = R.string.island_available_when_title,
            )
        }
    }
}
