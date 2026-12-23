package com.sameerasw.essentials.ui.features.display

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.pickers.SegmentedPicker
import com.sameerasw.essentials.ui.modifiers.CopyLinkHost
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.viewmodels.MainViewModel

@Composable
fun IslandSecondaryBubblesSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val view = LocalView.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        IslandPreviewControls()

        RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
            IconToggleItem(
                iconRes = R.drawable.rounded_notifications_unread_24,
                title = stringResource(R.string.island_secondary_bubble_title),
                isChecked = viewModel.isIslandSecondaryBubble.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandSecondaryBubble(checked)
                },
                modifier = Modifier.highlight("island_secondary_bubble", highlightSetting),
            )

            val sideEnabled = viewModel.islandCameraPosition.value == SettingsRepository.ISLAND_CAMERA_POSITION_CENTER
            val sideLeftLabel = stringResource(R.string.island_camera_position_left)
            val sideRightLabel = stringResource(R.string.island_camera_position_right)
            CopyLinkHost(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall).padding(top = 12.dp).highlight("island_secondary_bubble_side", highlightSetting).alpha(if (sideEnabled) 1f else 0.38f)) {
                Column() {
                    TranslatableText(
                        stringResId = R.string.island_secondary_bubble_side_title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    SegmentedPicker(
                        items = listOf(
                            SettingsRepository.ISLAND_CAMERA_POSITION_LEFT,
                            SettingsRepository.ISLAND_CAMERA_POSITION_RIGHT,
                        ),
                        selectedItem = viewModel.islandSecondaryBubbleSide.value,
                        onItemSelected = { if (sideEnabled) viewModel.setIslandSecondaryBubbleSide(it) },
                        labelProvider = { if (it == SettingsRepository.ISLAND_CAMERA_POSITION_RIGHT) sideRightLabel else sideLeftLabel },
                        title = R.string.island_secondary_bubble_side_title,
                        modifier = Modifier.fillMaxWidth().highlight("island_secondary_bubble_side_title_picker", highlightSetting),
                    )
                }
            }

            val autoLabel = stringResource(R.string.island_notif_hub_icons_auto)
            ConfigSliderItem(
                title = stringResource(R.string.island_secondary_bubbles_count_title),
                value = viewModel.islandNotifHubIcons.intValue.toFloat(),
                onValueChange = {
                    HapticUtil.performUIHaptic(view)
                    viewModel.setIslandNotifHubIcons(it.toInt())
                },
                valueRange = 0f..8f,
                increment = 1f,
                iconRes = R.drawable.rounded_notifications_unread_24,
                valueFormatter = { if (it.toInt() == 0) autoLabel else it.toInt().toString() },
                modifier = Modifier.highlight("island_secondary_bubbles_count", highlightSetting),
            )

            val otherSide = if (viewModel.islandSecondaryBubbleSide.value == SettingsRepository.ISLAND_CAMERA_POSITION_RIGHT) sideLeftLabel else sideRightLabel
            IconToggleItem(
                iconRes = R.drawable.rounded_swipe_right_alt_24,
                title = stringResource(R.string.island_move_live_activities_title, otherSide.lowercase()),
                isChecked = viewModel.isIslandSecondaryBubbleSplit.value || viewModel.isIslandExpandedBubbles.value,
                enabled = viewModel.isIslandSecondaryBubble.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandMoveLiveActivities(checked)
                },
                modifier = Modifier.highlight("island_move_live_activities", highlightSetting),
            )
            val recentLabel = stringResource(R.string.island_live_order_recent)
            val priorityLabel = stringResource(R.string.island_live_order_priority)
            AnimatedVisibility(
                visible = viewModel.isIslandSecondaryBubbleSplit.value || viewModel.isIslandExpandedBubbles.value,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                SegmentedPicker(
                    items = listOf(SettingsRepository.ISLAND_LIVE_ORDER_RECENT, SettingsRepository.ISLAND_LIVE_ORDER_PRIORITY),
                    selectedItem = viewModel.islandLiveOrder.value,
                    onItemSelected = { viewModel.setIslandLiveOrder(it) },
                    labelProvider = { if (it == SettingsRepository.ISLAND_LIVE_ORDER_PRIORITY) priorityLabel else recentLabel },
                    title = R.string.island_live_order_title,
                    modifier = Modifier.fillMaxWidth().highlight("island_live_order_picker", highlightSetting),
                )
            }
        }
    }
}
