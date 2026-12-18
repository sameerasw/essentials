/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - Display
 * File: IslandBriefSettingsUI.kt
 * Description: Settings page for Island Brief.
 */

package com.sameerasw.essentials.ui.features.display

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.plugins.brief.BriefPlugin
import com.sameerasw.essentials.island.plugins.brief.BriefSection
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.PermissionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandModeDropdownItem
import com.sameerasw.essentials.ui.features.display.sheets.IslandPrefToggle
import com.sameerasw.essentials.ui.features.display.sheets.IslandVisibilityOptions
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.ui.modifiers.whatsNewSetting
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.PermissionUIHelper
import com.sameerasw.essentials.utils.PermissionUtils
import com.sameerasw.essentials.viewmodels.MainViewModel
import sh.calvin.reorderable.ReorderableColumn
import kotlin.math.roundToInt

private const val HIDE_LINE = "hide_line"

@Composable
fun IslandBriefSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val view = LocalView.current
    val context = LocalContext.current
    val settings = remember { SettingsRepository(context) }
    var wifiName by remember { mutableStateOf(settings.getBoolean(SettingsRepository.KEY_ISLAND_BRIEF_WIFI_NAME, false)) }
    var carouselPrefers by remember { mutableStateOf(settings.getIslandBriefCarouselPrefers()) }
    var requestingLocation by remember { mutableStateOf(false) }

    if (requestingLocation) {
        PermissionsBottomSheet(
            onDismissRequest = {
                requestingLocation = false
                viewModel.check(context)
            },
            featureTitle = stringResource(R.string.island_brief_title),
            permissions = PermissionUIHelper.getPermissionItems(listOf("LOCATION", "BACKGROUND_LOCATION"), context, viewModel),
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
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
                settingKey = SettingsRepository.KEY_ISLAND_BRIEF_SHOW_SECONDS,
                iconRes = R.drawable.rounded_schedule_24,
                title = stringResource(R.string.island_time_show_seconds_title),
            )
            IslandPrefToggle(
                settingKey = SettingsRepository.KEY_ISLAND_BRIEF_WIDE_FONT,
                iconRes = R.drawable.rounded_format_size_24,
                title = stringResource(R.string.island_brief_wide_font_title),
                modifier = Modifier.highlight("island_brief_wide_font", highlightSetting),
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
            IslandPrefToggle(
                settingKey = SettingsRepository.KEY_ISLAND_BRIEF_PHONE_BATTERY,
                iconRes = R.drawable.rounded_mobile_24,
                title = stringResource(R.string.island_brief_phone_battery_title),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_android_wifi_3_bar_24,
                title = stringResource(R.string.island_brief_wifi_name_title),
                isChecked = wifiName,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    val granted = PermissionUtils.hasLocationPermission(context) && PermissionUtils.hasBackgroundLocationPermission(context)
                    if (checked && !granted) {
                        requestingLocation = true
                    } else {
                        wifiName = checked
                        settings.putBoolean(SettingsRepository.KEY_ISLAND_BRIEF_WIFI_NAME, checked)
                    }
                },
                modifier = Modifier.highlight("island_brief_wifi_name", highlightSetting),
            )
            IslandModeDropdownItem(
                iconRes = R.drawable.rounded_add_24,
                title = stringResource(R.string.island_brief_carousel_prefers_title),
                selected = carouselPrefers,
                options = listOf(
                    SettingsRepository.ISLAND_BRIEF_CAROUSEL_LAST to stringResource(R.string.island_brief_carousel_last),
                    SettingsRepository.ISLAND_BRIEF_CAROUSEL_NOTIFICATIONS to stringResource(R.string.island_section_notifications),
                    SettingsRepository.ISLAND_BRIEF_CAROUSEL_HIDDEN to stringResource(R.string.island_notif_lock_hidden_title),
                ),
                onSelected = {
                    carouselPrefers = it
                    settings.setIslandBriefCarouselPrefers(it)
                },
                modifier = Modifier.highlight("island_brief_carousel_prefers", highlightSetting),
            )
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

        TranslatableText(
            stringResId = R.string.island_brief_sections_title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
        BriefSectionEditor(Modifier.highlight("island_brief_section_order", highlightSetting))

        IslandVisibilityOptions(
            entryId = BriefPlugin.ITEM_KEY,
            showChip = false,
            showBriefOnly = false,
            lockTitleRes = R.string.island_available_when_title,
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun BriefSectionEditor(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = LocalView.current
    val settings = remember { SettingsRepository(context) }
    var saved by remember { mutableStateOf(BriefSection.ordered(settings).map { it.id }) }
    var hidden by remember { mutableStateOf(settings.getIslandBriefHiddenSections()) }
    var editing by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(saved) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
            ReorderableColumn(
                list = if (editing) working else saved,
                onSettle = { from, to -> working = working.toMutableList().apply { add(to, removeAt(from)) } },
                verticalArrangement = Arrangement.spacedBy(2.dp),
                onMove = { HapticUtil.performVirtualKeyHaptic(view) },
            ) { index, id, _ ->
                key(id) {
                    ReorderableItem {
                        val section = BriefSection.entries.firstOrNull { it.id == id }
                        if (section == null) {
                            HideLine()
                        } else {
                            val below = editing && index > working.indexOf(HIDE_LINE)
                            Box(Modifier.alpha(if (below) 0.45f else 1f)) {
                                IconToggleItem(
                                    iconRes = section.iconRes,
                                    title = stringResource(section.titleRes),
                                    isChecked = id !in hidden,
                                    onCheckedChange = { checked ->
                                        HapticUtil.performVirtualKeyHaptic(view)
                                        hidden = if (checked) hidden - id else hidden + id
                                        settings.setIslandBriefHiddenSections(hidden)
                                    },
                                    dragHandle = if (editing) {
                                        {
                                            IconButton(modifier = Modifier.draggableHandle(), onClick = {}) {
                                                Icon(
                                                    painter = painterResource(R.drawable.rounded_drag_handle_24),
                                                    contentDescription = stringResource(R.string.content_desc_drag_reorder),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(24.dp),
                                                )
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        IslandPriorityActions(
            editing = editing,
            onStart = {
                working = saved.filterNot { it in hidden } + HIDE_LINE + saved.filter { it in hidden }
                editing = true
            },
            onSave = {
                val line = working.indexOf(HIDE_LINE)
                saved = working - HIDE_LINE
                hidden = working.drop(line + 1).toSet()
                settings.setIslandBriefSectionOrder(saved)
                settings.setIslandBriefHiddenSections(hidden)
                editing = false
            },
            onReset = { working = BriefSection.entries.map { it.id } + HIDE_LINE },
        )
    }
}

@Composable
private fun HideLine() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f))
        Text(
            text = stringResource(R.string.island_reorder_hide_line),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider(modifier = Modifier.weight(1f))
    }
}
