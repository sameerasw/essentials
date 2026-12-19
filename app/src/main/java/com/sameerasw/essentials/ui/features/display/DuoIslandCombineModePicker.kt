/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Display Settings
 * File: DuoIslandCombineModePicker.kt
 * Description: Picker for how Duo and Island share the camera area when combined.
 */

package com.sameerasw.essentials.ui.features.display

import com.sameerasw.essentials.ui.modifiers.whatsNewSetting
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.ui.core.pickers.SegmentedPicker
import com.sameerasw.essentials.viewmodels.MainViewModel

@Composable
fun DuoIslandCombineModePicker(viewModel: MainViewModel) {
    val singleLabel = stringResource(R.string.duo_island_combine_mode_single)
    val dynamicLabel = stringResource(R.string.duo_island_combine_mode_dynamic)
    AnimatedVisibility(
        visible = viewModel.isDuoIslandCombined.value,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        SegmentedPicker(
            items = listOf(SettingsRepository.DUO_ISLAND_COMBINED_MODE_SINGLE, SettingsRepository.DUO_ISLAND_COMBINED_MODE_DYNAMIC),
            selectedItem = viewModel.duoIslandCombinedMode.value,
            onItemSelected = { viewModel.setDuoIslandCombinedMode(it) },
            labelProvider = { if (it == SettingsRepository.DUO_ISLAND_COMBINED_MODE_DYNAMIC) dynamicLabel else singleLabel },
            title = R.string.duo_island_combine_mode_title,
            modifier = Modifier.fillMaxWidth().whatsNewSetting("duo_island_combine_mode", "Duo"),
        )
    }
}
