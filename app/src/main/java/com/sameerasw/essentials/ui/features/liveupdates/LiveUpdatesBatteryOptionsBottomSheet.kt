package com.sameerasw.essentials.ui.features.liveupdates

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveUpdatesBatteryOptionsBottomSheet(onDismissRequest: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val settings = remember { SettingsRepository(context) }
    var charging by remember { mutableStateOf(settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_BATTERY_CHARGING, true)) }
    var low by remember { mutableStateOf(settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_BATTERY_LOW, true)) }
    var lowLevel by remember { mutableIntStateOf(settings.getLiveUpdatesBatteryLowLevel()) }
    var powerSave by remember { mutableStateOf(settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_BATTERY_POWER_SAVE, false)) }
    var always by remember { mutableStateOf(settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_BATTERY_ALWAYS, false)) }

    EssentialsBottomSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TranslatableText(
                stringResId = R.string.duo_battery_options_title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
            )

            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                IconToggleItem(
                    iconRes = R.drawable.battery_android_frame_full_24px,
                    title = stringResource(R.string.live_updates_battery_always_title),
                    isChecked = always,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        always = it
                        settings.putBoolean(SettingsRepository.KEY_LIVE_UPDATES_BATTERY_ALWAYS, it)
                    },
                    modifier = Modifier.highlight("live_updates_battery_options_live_updates_battery_always_title"),
                )
            }

            AnimatedVisibility(
                visible = !always,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                    IconToggleItem(
                        iconRes = R.drawable.battery_android_frame_bolt_24px,
                        title = stringResource(R.string.island_battery_charging),
                        isChecked = charging,
                        onCheckedChange = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            charging = it
                            settings.putBoolean(SettingsRepository.KEY_LIVE_UPDATES_BATTERY_CHARGING, it)
                        },
                        modifier = Modifier.highlight("live_updates_battery_options_island_battery_charging"),
                    )
                    IconToggleItem(
                        iconRes = R.drawable.rounded_battery_android_frame_plus_24,
                        title = stringResource(R.string.island_battery_state_saver),
                        isChecked = powerSave,
                        onCheckedChange = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            powerSave = it
                            settings.putBoolean(SettingsRepository.KEY_LIVE_UPDATES_BATTERY_POWER_SAVE, it)
                        },
                        modifier = Modifier.highlight("live_updates_battery_options_island_battery_state_saver"),
                    )
                    IconToggleItem(
                        iconRes = R.drawable.rounded_battery_android_frame_alert_24,
                        title = stringResource(R.string.island_battery_state_low),
                        isChecked = low,
                        onCheckedChange = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            low = it
                            settings.putBoolean(SettingsRepository.KEY_LIVE_UPDATES_BATTERY_LOW, it)
                        },
                        modifier = Modifier.highlight("live_updates_battery_options_island_battery_state_low"),
                    )
                    AnimatedVisibility(
                        visible = low,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        ConfigSliderItem(
                            title = stringResource(R.string.duo_battery_low_level_title),
                            value = lowLevel.toFloat(),
                            onValueChange = {
                                HapticUtil.performUIHaptic(view)
                                lowLevel = it.toInt().coerceIn(5, 50)
                            },
                            onValueChangeFinished = { settings.setLiveUpdatesBatteryLowLevel(lowLevel) },
                            valueRange = 5f..50f,
                            increment = 5f,
                            iconRes = R.drawable.rounded_percent_24,
                            valueFormatter = { "${it.toInt()}%" },
                            modifier = Modifier.highlight("live_updates_battery_options_duo_battery_low_level_title"),
                        )
                    }
                }
            }
        }
    }
}
