package com.sameerasw.essentials.ui.features.display.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.pickers.SegmentedPicker
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.viewmodels.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IslandNotificationHubOptionsBottomSheet(
    viewModel: MainViewModel,
    onDismissRequest: () -> Unit,
) {
    val view = LocalView.current
    val context = LocalContext.current
    val themedAppIcons = remember { SettingsRepository(context).getBoolean(SettingsRepository.KEY_ISLAND_THEMED_APP_ICONS, false) }

    EssentialsBottomSheet(onDismissRequest = onDismissRequest, scrollState = rememberScrollState()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TranslatableText(
                stringResId = R.string.island_notif_hub_title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
            )

            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                val dynamicLabel = stringResource(R.string.island_notif_hub_order_dynamic)
                val priorityLabel = stringResource(R.string.island_notif_hub_order_priority)
                val recentLabel = stringResource(R.string.island_notif_hub_order_recent)
                SegmentedPicker(
                    items = listOf(
                        SettingsRepository.ISLAND_NOTIF_HUB_ORDER_DYNAMIC,
                        SettingsRepository.ISLAND_NOTIF_HUB_ORDER_PRIORITY,
                        SettingsRepository.ISLAND_NOTIF_HUB_ORDER_RECENT,
                    ),
                    selectedItem = viewModel.islandNotifHubOrder.value,
                    onItemSelected = { viewModel.setIslandNotifHubOrder(it) },
                    labelProvider = {
                        when (it) {
                            SettingsRepository.ISLAND_NOTIF_HUB_ORDER_PRIORITY -> priorityLabel
                            SettingsRepository.ISLAND_NOTIF_HUB_ORDER_RECENT -> recentLabel
                            else -> dynamicLabel
                        }
                    },
                    title = R.string.island_notif_hub_order_title,
                    modifier = Modifier.fillMaxWidth().highlight("island_notification_hub_options_island_notif_hub_order_recent_picker"),
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_notifications_off_24,
                    title = stringResource(R.string.island_notif_hub_include_silent),
                    isChecked = viewModel.isIslandNotifHubIncludeSilent.value,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandNotifHubIncludeSilent(it)
                    },
                    modifier = Modifier.highlight("island_notification_hub_options_island_notif_hub_include_silent"),
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_apps_24,
                    title = stringResource(R.string.island_notif_hub_group_apps),
                    isChecked = viewModel.isIslandNotifHubGroupByApps.value,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandNotifHubGroupByApps(it)
                    },
                    modifier = Modifier.highlight("island_notification_hub_options_island_notif_hub_group_apps"),
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_check_24,
                    title = stringResource(R.string.island_notif_force_dismiss_on_open),
                    isChecked = viewModel.isIslandNotifForceDismissOnOpen.value,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandNotifForceDismissOnOpen(it)
                    },
                    modifier = Modifier.highlight("island_notification_hub_options_island_notif_force_dismiss_on_open"),
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_person_24,
                    title = stringResource(R.string.island_notif_hub_chat_pictures),
                    isChecked = viewModel.isIslandNotifHubPreferChatPictures.value,
                    enabled = !(viewModel.isIslandNotifThemedBubble.value && themedAppIcons),
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandNotifHubPreferChatPictures(it)
                    },
                    modifier = Modifier.highlight("island_notification_hub_options_island_notif_hub_chat_pictures"),
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_invert_colors_24,
                    title = stringResource(R.string.island_notif_themed_bubble_title),
                    description = if (themedAppIcons) null else stringResource(R.string.island_notif_themed_bubble_needs_themed_icons),
                    isChecked = viewModel.isIslandNotifThemedBubble.value && themedAppIcons,
                    enabled = themedAppIcons,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandNotifThemedBubble(it)
                    },
                    modifier = Modifier.highlight("island_notification_hub_options_island_notif_themed_bubble_title"),
                )
            }

            TranslatableText(
                stringResId = R.string.island_notif_shade_section,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp),
            )
            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                ConfigSliderItem(
                    title = stringResource(R.string.island_notif_dismiss_elasticity),
                    value = viewModel.islandNotifDismissElasticity.floatValue,
                    onValueChange = {
                        HapticUtil.performSliderHaptic(view)
                        viewModel.setIslandNotifDismissElasticity(it)
                    },
                    valueRange = 0f..2f,
                    increment = 0.1f,
                    iconRes = R.drawable.rounded_notifications_off_24,
                    valueFormatter = { "%.0f%%".format(it * 100) },
                    modifier = Modifier.highlight("island_notification_hub_options_island_notif_dismiss_elasticity"),
                )
                ConfigSliderItem(
                    title = stringResource(R.string.island_notif_preview_lines_title),
                    value = viewModel.islandNotifPreviewLines.intValue.toFloat(),
                    onValueChange = {
                        HapticUtil.performSliderHaptic(view)
                        viewModel.setIslandNotifPreviewLines(it.toInt())
                    },
                    valueRange = 1f..5f,
                    increment = 1f,
                    iconRes = R.drawable.rounded_format_size_24,
                    valueFormatter = { "${it.toInt()}" },
                    modifier = Modifier.highlight("island_notification_hub_options_island_notif_preview_lines"),
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_keyboard_arrow_down_24,
                    title = stringResource(R.string.island_notif_tap_to_expand),
                    isChecked = viewModel.isIslandNotifTapToExpand.value,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandNotifTapToExpand(it)
                    },
                    modifier = Modifier.highlight("island_notification_hub_options_island_notif_tap_to_expand"),
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_apps_24,
                    title = stringResource(R.string.island_notif_summaries),
                    isChecked = viewModel.isIslandNotifSummaries.value,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandNotifSummaries(it)
                    },
                    modifier = Modifier.highlight("island_notification_hub_options_island_notif_summaries"),
                )
                IconToggleItem(
                    iconRes = R.drawable.ic_undo,
                    title = stringResource(R.string.island_notif_dismissal_undo),
                    isChecked = viewModel.isIslandNotifDismissalUndo.value,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandNotifDismissalUndo(it)
                    },
                    modifier = Modifier.highlight("island_notification_hub_options_island_notif_dismissal_undo"),
                )
            }

            TranslatableText(
                stringResId = R.string.island_notif_hub_overflow_title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp),
            )
            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                val numberLabel = stringResource(R.string.island_notif_hub_overflow_number)
                val dotLabel = stringResource(R.string.island_notif_hub_overflow_dot)
                val noneLabel = stringResource(R.string.island_notif_hub_overflow_none)
                SegmentedPicker(
                    items = com.sameerasw.essentials.island.model.QueueOverflow.entries.toList(),
                    selectedItem = viewModel.islandNotifHubOverflow.value,
                    onItemSelected = { viewModel.setIslandNotifHubOverflow(it) },
                    labelProvider = {
                        when (it) {
                            com.sameerasw.essentials.island.model.QueueOverflow.Dot -> dotLabel
                            com.sameerasw.essentials.island.model.QueueOverflow.None -> noneLabel
                            else -> numberLabel
                        }
                    },
                    title = R.string.island_notif_hub_overflow_title,
                    modifier = Modifier.fillMaxWidth().highlight("island_notification_hub_options_island_notif_hub_overflow_none_picker"),
                )
            }
        }
    }
}
