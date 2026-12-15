package com.sameerasw.essentials.ui.features.liveupdates

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.pickers.SegmentedPicker
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveUpdatesStarlinkOptionsBottomSheet(onDismissRequest: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val settings = remember { SettingsRepository(context) }
    var speed by remember { mutableStateOf(settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_STARLINK_SPEED, true)) }
    var onlyOffline by remember { mutableStateOf(settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_STARLINK_ONLY_OFFLINE, false)) }
    var mode by remember { mutableStateOf(settings.getLiveUpdatesStarlinkSpeedMode()) }
    val modeLabels = mapOf(
        SettingsRepository.LIVE_UPDATES_STARLINK_SPEED_SUM to stringResource(R.string.island_starlink_speed_combined),
        SettingsRepository.LIVE_UPDATES_STARLINK_SPEED_BOTH to stringResource(R.string.status_glance_battery_mode_both),
    )
    val both = mode == SettingsRepository.LIVE_UPDATES_STARLINK_SPEED_BOTH
    var hideUnit by remember { mutableStateOf(settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_STARLINK_HIDE_UNIT, false)) }

    EssentialsBottomSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TranslatableText(
                stringResId = R.string.island_show_starlink_title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
            )

            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_cloud_off_24,
                    title = stringResource(R.string.live_updates_starlink_only_offline_title),
                    isChecked = onlyOffline,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        onlyOffline = it
                        settings.putBoolean(SettingsRepository.KEY_LIVE_UPDATES_STARLINK_ONLY_OFFLINE, it)
                    },
                    modifier = Modifier.highlight("live_updates_starlink_options_live_updates_starlink_only_offline_title"),
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_speed_24,
                    title = stringResource(R.string.live_updates_starlink_speed_chip_title),
                    isChecked = speed,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        speed = it
                        settings.putBoolean(SettingsRepository.KEY_LIVE_UPDATES_STARLINK_SPEED, it)
                    },
                    modifier = Modifier.highlight("live_updates_starlink_options_live_updates_starlink_speed_chip_title"),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall)
                        .padding(top = 12.dp),
                ) {
                    TranslatableText(
                        stringResId = R.string.island_starlink_speed_mode_title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    SegmentedPicker(
                        items = modeLabels.keys.toList(),
                        selectedItem = mode,
                        onItemSelected = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            mode = it
                            settings.setLiveUpdatesStarlinkSpeedMode(it)
                        },
                        labelProvider = { modeLabels[it].orEmpty() },
                        title = R.string.island_starlink_speed_mode_title,
                        modifier = Modifier.fillMaxWidth().highlight("live_updates_starlink_options_island_starlink_speed_mode_title_picker"),
                    )
                }
                IconToggleItem(
                    iconRes = R.drawable.rounded_visibility_off_24,
                    title = stringResource(R.string.island_starlink_hide_unit_title),
                    isChecked = hideUnit || both,
                    enabled = speed && !both,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        hideUnit = it
                        settings.putBoolean(SettingsRepository.KEY_LIVE_UPDATES_STARLINK_HIDE_UNIT, it)
                    },
                    modifier = Modifier.highlight("live_updates_starlink_options_island_starlink_hide_unit_title"),
                )
            }
        }
    }
}
