package com.sameerasw.essentials.ui.features.liveupdates

import android.content.Intent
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
import com.sameerasw.essentials.FeatureSettingsActivity
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveUpdatesDevicesOptionsBottomSheet(onDismissRequest: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val settings = remember { SettingsRepository(context) }
    var battery by remember { mutableStateOf(settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_DEVICES_BATTERY, false)) }
    var onlyLow by remember { mutableStateOf(settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_DEVICES_ONLY_LOW, false)) }

    EssentialsBottomSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TranslatableText(
                stringResId = R.string.island_show_devices_title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
            )

            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_battery_charging_60_24,
                    title = stringResource(R.string.island_devices_battery_title),
                    isChecked = battery,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        battery = it
                        settings.putBoolean(SettingsRepository.KEY_LIVE_UPDATES_DEVICES_BATTERY, it)
                    },
                    modifier = Modifier.highlight("live_updates_devices_options_island_devices_battery_title"),
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_battery_android_frame_alert_24,
                    title = stringResource(R.string.island_battery_only_low_title),
                    isChecked = onlyLow,
                    enabled = battery,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        onlyLow = it
                        settings.putBoolean(SettingsRepository.KEY_LIVE_UPDATES_DEVICES_ONLY_LOW, it)
                    },
                    modifier = Modifier.highlight("live_updates_devices_options_island_battery_only_low_title"),
                )
            }

            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_devices_24,
                    title = stringResource(R.string.island_devices_manage_in_batteries),
                    showToggle = false,
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        context.startActivity(
                            Intent(context, FeatureSettingsActivity::class.java).putExtra("feature", "Batteries"),
                        )
                        onDismissRequest()
                    },
                    modifier = Modifier.highlight("live_updates_devices_options_island_devices_manage_in_batteries"),
                )
            }
        }
    }
}
