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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.services.CalendarSyncManager
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.pickers.ColorSpectrumPicker
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.viewmodels.MainViewModel
import com.sameerasw.island.plugins.calendar.CalendarIcons
import com.sameerasw.island.plugins.calendar.rememberCalendarIconRes
import com.sameerasw.island.ui.core.pickers.IconGridPicker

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

    val repository = remember { SettingsRepository(context) }
    var icons by remember { mutableStateOf(repository.getCalendarSyncIcons()) }
    var colors by remember { mutableStateOf(repository.getCalendarSyncColors()) }
    var editedCalendar by remember { mutableStateOf<MainViewModel.CalendarAccount?>(null) }

    LaunchedEffect(Unit) {
        viewModel.fetchCalendars(context)
    }

    editedCalendar?.let { calendar ->
        CalendarStyleSheet(
            calendarName = calendar.name,
            icon = icons[calendar.id] ?: CalendarIcons.default,
            colorHex = colors[calendar.id],
            onIconSelected = {
                repository.setCalendarSyncIcon(calendar.id, it)
                icons = repository.getCalendarSyncIcons()
                CalendarSyncManager.syncStyles(context)
            },
            onColorSelected = {
                repository.setCalendarSyncColor(calendar.id, it)
                colors = repository.getCalendarSyncColors()
                CalendarSyncManager.syncStyles(context)
            },
            onDismissRequest = { editedCalendar = null },
        )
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
                            icon = icons[calendar.id],
                            colorHex = colors[calendar.id],
                            onEdit = { editedCalendar = calendar },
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
    icon: String?,
    colorHex: String?,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
) {
    val view = LocalView.current
    IconToggleItem(
        title = calendar.name,
        leadingIcon = {
            Icon(
                painter = painterResource(rememberCalendarIconRes(icon)),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = parseColor(colorHex) ?: MaterialTheme.colorScheme.primary,
            )
        },
        isChecked = calendar.isSelected,
        onCheckedChange = {
            HapticUtil.performVirtualKeyHaptic(view)
            onToggle()
        },
        enabled = isEnabled,
        onSettingsClick = onEdit,
        settingsIconRes = R.drawable.rounded_edit_24,
    )
}

private fun parseColor(colorHex: String?): Color? = colorHex?.let { runCatching { Color(it.toColorInt()) }.getOrNull() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarStyleSheet(
    calendarName: String,
    icon: String,
    colorHex: String?,
    onIconSelected: (String) -> Unit,
    onColorSelected: (String?) -> Unit,
    onDismissRequest: () -> Unit,
) {
    EssentialsBottomSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = calendarName,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp),
            )
            RoundedCardContainer {
                ColorSpectrumPicker(
                    selectedColorHex = colorHex ?: "auto",
                    onColorSelected = { hex -> onColorSelected(hex.takeUnless { it.equals("auto", ignoreCase = true) }) },
                    allowAuto = true,
                    autoColor = MaterialTheme.colorScheme.primary,
                )
            }
            IconGridPicker(
                categories = CalendarIcons.categories,
                selectedIconName = icon,
                onIconSelected = onIconSelected,
                contentPadding = PaddingValues(bottom = 32.dp),
            )
        }
    }
}
