/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - System
 * File: CalendarSyncSettingsUI.kt
 * Description: UI component and settings composable for System feature domain.
 */

package com.sameerasw.essentials.ui.features.system

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.viewmodels.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarSyncSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightKey: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val calendars = viewModel.availableCalendars
    val isPeriodicEnabled by viewModel.isCalendarSyncPeriodicEnabled
    val isEnabled by viewModel.isCalendarSyncEnabled

    LaunchedEffect(Unit) {
        viewModel.fetchCalendars(context)
    }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RoundedCardContainer {
            IconToggleItem(
                iconRes = R.drawable.rounded_calendar_today_24,
                title = stringResource(R.string.feat_calendar_sync_title),
                isChecked = isEnabled,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setCalendarSyncEnabled(checked, context)
                },
                modifier = Modifier.highlight("feat_calendar_sync_title", highlightKey),
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        TranslatableText(
            stringResId = R.string.calendar_sync_settings_title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        RoundedCardContainer {
            IconToggleItem(
                iconRes = R.drawable.rounded_sync_24,
                title = stringResource(R.string.calendar_sync_periodic_title),
                description = stringResource(R.string.calendar_sync_periodic_desc),
                isChecked = isPeriodicEnabled,
                onCheckedChange = { viewModel.setCalendarSyncPeriodicEnabled(it, context) },
                enabled = isEnabled,
                modifier = Modifier.highlight("periodic_sync", highlightKey),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_sync_24,
                title = stringResource(R.string.calendar_sync_sync_now),
                description = stringResource(R.string.calendar_sync_manual_sync_desc),
                isChecked = false,
                onCheckedChange = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.triggerCalendarSyncNow(context)
                    Toast
                        .makeText(context, R.string.calendar_sync_sync_started, Toast.LENGTH_SHORT)
                        .show()
                },
                enabled = isEnabled,
                showToggle = false,
                modifier = Modifier.highlight("sync_now", highlightKey),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        TranslatableText(
            stringResId = R.string.calendar_sync_select_calendars,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, bottom = 4.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (calendars.isEmpty()) {
            TranslatableText(
                stringResId = R.string.calendar_sync_no_calendars,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val groupedCalendars = calendars.groupBy { it.accountName }

            groupedCalendars.forEach { (accountName, accountCalendars) ->
                Text(
                    text = accountName,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp),
                    color = MaterialTheme.colorScheme.primary,
                )

                RoundedCardContainer {
                    accountCalendars.forEach { calendar ->
                        CalendarSelectionItem(
                            calendar = calendar,
                            isEnabled = isEnabled,
                            onToggle = { viewModel.toggleCalendarSelection(calendar.id, context) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CalendarSelectionItem(
    calendar: MainViewModel.CalendarAccount,
    isEnabled: Boolean,
    onToggle: () -> Unit,
) {
    val view = LocalView.current
    IconToggleItem(
        title = calendar.name,
        iconRes = R.drawable.rounded_calendar_today_24,
        isChecked = calendar.isSelected,
        onCheckedChange = {
            HapticUtil.performVirtualKeyHaptic(view)
            onToggle()
        },
        enabled = isEnabled,
    )
}
