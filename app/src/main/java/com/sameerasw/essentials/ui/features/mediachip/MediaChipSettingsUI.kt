/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - Media Chip
 * File: MediaChipSettingsUI.kt
 * Description: Settings for the system media chip shown on new tracks and resume.
 */

package com.sameerasw.essentials.ui.features.mediachip

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.AppSelectionSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandPrefToggle
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.viewmodels.MainViewModel
import kotlin.math.roundToInt

@Composable
fun MediaChipSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val context = LocalContext.current
    val settings = remember { SettingsRepository(context) }
    var duration by remember {
        mutableIntStateOf(settings.getInt(SettingsRepository.KEY_MEDIA_CHIP_DURATION, SettingsRepository.MEDIA_CHIP_DEFAULT_DURATION))
    }
    var showSkipAppsSheet by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        RoundedCardContainer(
            modifier = Modifier,
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            IslandPrefToggle(
                settingKey = SettingsRepository.KEY_MEDIA_CHIP_NEW_TRACK,
                iconRes = R.drawable.rounded_music_note_24,
                title = stringResource(R.string.media_chip_new_track),
                defaultValue = true,
                modifier = Modifier.highlight(SettingsRepository.KEY_MEDIA_CHIP_NEW_TRACK, highlightSetting),
            )
            IslandPrefToggle(
                settingKey = SettingsRepository.KEY_MEDIA_CHIP_RESUME,
                iconRes = R.drawable.rounded_play_arrow_24,
                title = stringResource(R.string.media_chip_resume),
                defaultValue = true,
                modifier = Modifier.highlight(SettingsRepository.KEY_MEDIA_CHIP_RESUME, highlightSetting),
            )
            ConfigSliderItem(
                title = stringResource(R.string.media_chip_duration),
                value = duration.toFloat(),
                onValueChange = {
                    val seconds = it.roundToInt()
                    if (seconds != duration) {
                        duration = seconds
                        settings.putInt(SettingsRepository.KEY_MEDIA_CHIP_DURATION, seconds)
                    }
                },
                valueRange = 2f..15f,
                steps = 12,
                increment = 1f,
                valueFormatter = { "${it.roundToInt()}s" },
                iconRes = R.drawable.rounded_timer_24,
                modifier = Modifier.highlight(SettingsRepository.KEY_MEDIA_CHIP_DURATION, highlightSetting),
            )
            IslandPrefToggle(
                settingKey = SettingsRepository.KEY_MEDIA_CHIP_HAPTICS,
                iconRes = R.drawable.rounded_mobile_vibrate_24,
                title = stringResource(R.string.media_chip_haptics),
                defaultValue = true,
                modifier = Modifier.highlight(SettingsRepository.KEY_MEDIA_CHIP_HAPTICS, highlightSetting),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_app_registration_24,
                title = stringResource(R.string.duo_media_skip_apps_title),
                showToggle = false,
                onClick = { showSkipAppsSheet = true },
            )
        }
    }

    if (showSkipAppsSheet) {
        AppSelectionSheet(
            title = stringResource(R.string.duo_media_skip_apps_title),
            onDismissRequest = { showSkipAppsSheet = false },
            onLoadApps = { viewModel.loadIslandMediaApps(it) },
            onSaveApps = { ctx, apps -> viewModel.saveIslandMediaApps(ctx, apps) },
            onAppToggle = { ctx, pkg, enabled -> viewModel.updateIslandMediaAppEnabled(ctx, pkg, enabled) },
            context = context,
        )
    }
}
