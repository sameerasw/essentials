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
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.pickers.SegmentedPicker
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil

private val LEAD_MINUTES = listOf(SettingsRepository.LIVE_UPDATES_CALENDAR_LEAD_NOW, 15, 30, 60, 120, 0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveUpdatesCalendarOptionsBottomSheet(
    onDismissRequest: () -> Unit,
    onOpenCalendars: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val settings = remember { SettingsRepository(context) }
    var lead by remember { mutableIntStateOf(settings.getLiveUpdatesCalendarLeadMinutes()) }
    var ongoing by remember { mutableStateOf(settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_CALENDAR_ONGOING, true)) }

    EssentialsBottomSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TranslatableText(
                stringResId = R.string.status_glance_show_calendar_title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
            )

            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall)
                        .padding(top = 12.dp),
                ) {
                    TranslatableText(
                        stringResId = R.string.live_updates_calendar_lead_title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    SegmentedPicker(
                        items = LEAD_MINUTES,
                        selectedItem = lead,
                        onItemSelected = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            lead = it
                            settings.setLiveUpdatesCalendarLeadMinutes(it)
                        },
                        labelProvider = {
                            when {
                                it == SettingsRepository.LIVE_UPDATES_CALENDAR_LEAD_NOW -> context.getString(R.string.status_glance_calendar_event_now)
                                it == 0 -> context.getString(R.string.live_updates_any_time)
                                it >= 60 -> context.getString(R.string.island_calendar_priority_hours, it / 60)
                                else -> context.getString(R.string.island_calendar_priority_minutes, it)
                            }
                        },
                        title = R.string.live_updates_calendar_lead_title,
                        modifier = Modifier.fillMaxWidth().highlight("live_updates_calendar_options_live_updates_calendar_lead_title_picker"),
                    )
                }

                if (lead != SettingsRepository.LIVE_UPDATES_CALENDAR_LEAD_NOW) {
                    IconToggleItem(
                        iconRes = R.drawable.rounded_schedule_24,
                        title = stringResource(R.string.island_calendar_show_ongoing_title),
                        isChecked = ongoing,
                        onCheckedChange = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            ongoing = it
                            settings.putBoolean(SettingsRepository.KEY_LIVE_UPDATES_CALENDAR_ONGOING, it)
                        },
                        modifier = Modifier.highlight("live_updates_calendar_options_island_calendar_show_ongoing_title"),
                    )
                }
            }

            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_calendar_today_24,
                    title = stringResource(R.string.status_glance_calendar_options_title),
                    showToggle = false,
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        onOpenCalendars()
                    },
                    modifier = Modifier.highlight("live_updates_calendar_options_status_glance_calendar_options_title"),
                )
            }
        }
    }
}
