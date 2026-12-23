package com.sameerasw.essentials.ui.features.display

import com.sameerasw.essentials.ui.features.display.sheets.IslandMediaButtonsBottomSheet
import com.sameerasw.essentials.island.plugins.media.MediaButtonKind
import android.content.Intent
import android.os.Build
import android.view.WindowManager
import androidx.core.content.ContextCompat
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.ui.modifiers.CopyLinkHost
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.ui.modifiers.linkKey
import com.sameerasw.essentials.ui.modifiers.whatsNewSetting
import kotlin.math.roundToInt
import com.sameerasw.essentials.island.ui.IslandBackdropBlurSupport
import com.sameerasw.essentials.FeatureSettingsActivity
import com.sameerasw.essentials.R
import com.sameerasw.essentials.translation.TranslatableText
import kotlin.math.ceil
import androidx.compose.ui.platform.LocalConfiguration
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.pickers.ColorSwatchPicker
import com.sameerasw.essentials.ui.core.pickers.ISLAND_ICON_PASTEL_COLORS
import com.sameerasw.essentials.ui.core.pickers.SegmentedPicker
import com.sameerasw.essentials.ui.core.sheets.AppCategoryPicker
import com.sameerasw.essentials.ui.core.sheets.AppSelectionSheet
import com.sameerasw.essentials.ui.core.sheets.PermissionsBottomSheet
import com.sameerasw.essentials.ui.features.consciousgate.CONSCIOUS_GATE_FEATURE_ID
import com.sameerasw.essentials.ui.features.display.actions.GestureActionPickerSheet
import com.sameerasw.essentials.ui.features.display.actions.HorizontalSlideModeSheet
import com.sameerasw.essentials.ui.features.display.actions.horizontalSlideDescription
import com.sameerasw.essentials.ui.features.display.sheets.IslandAlarmOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandBorderOutlineOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandGlowOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandNotificationHubOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandCallOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandDevicesBatteryBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandPrefToggle
import com.sameerasw.essentials.ui.features.display.sheets.IslandPulseShadowOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandShadowOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandTimeOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.IslandTimerOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.StatusGlanceCalendarOptionsBottomSheet
import com.sameerasw.essentials.ui.features.display.sheets.rememberIslandShowsWhileLocked
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.PermissionUIHelper
import com.sameerasw.essentials.utils.PermissionUtils
import com.sameerasw.essentials.ui.core.sheets.HideStatusBarInfoBottomSheet
import com.sameerasw.essentials.ui.core.sheets.InlinePeekInfoBottomSheet
import com.sameerasw.essentials.ui.core.sheets.StatusBarAwareWidthInfoBottomSheet
import com.sameerasw.essentials.ui.core.sheets.PersistentOrderInfoBottomSheet
import com.sameerasw.essentials.ui.core.sheets.IslandAttachmentsInfoBottomSheet
import com.sameerasw.essentials.ui.core.sheets.PreferStillIslandInfoBottomSheet
import com.sameerasw.essentials.ui.core.sheets.BackdropBlurUnavailableBottomSheet
import com.sameerasw.essentials.utils.ShellUtils
import com.sameerasw.essentials.viewmodels.MainViewModel

const val ISLAND_PLACEMENT_FEATURE_ID = "Island placement"
const val ISLAND_VISUALS_FEATURE_ID = "Island visuals"
const val ISLAND_DURATION_FEATURE_ID = "Island duration"
const val ISLAND_BEHAVIOR_FEATURE_ID = "Island behavior"
const val ISLAND_INTERACTIONS_FEATURE_ID = "Island interactions"
const val ISLAND_NOTIFICATIONS_FEATURE_ID = "Island notifications"
const val ISLAND_MEDIA_FEATURE_ID = "Island media"
const val ISLAND_BRIEF_FEATURE_ID = "Island brief"

val ISLAND_SUB_PAGE_IDS = setOf(
    ISLAND_PLACEMENT_FEATURE_ID,
    ISLAND_VISUALS_FEATURE_ID,
    ISLAND_DURATION_FEATURE_ID,
    ISLAND_BEHAVIOR_FEATURE_ID,
    ISLAND_INTERACTIONS_FEATURE_ID,
    ISLAND_NOTIFICATIONS_FEATURE_ID,
    ISLAND_MEDIA_FEATURE_ID,
    ISLAND_BRIEF_FEATURE_ID,
)

internal val ISLAND_SUB_PAGES = listOf(
    Triple(ISLAND_PLACEMENT_FEATURE_ID, R.string.island_section_placement, R.drawable.rounded_center_focus_strong_24),
    Triple(ISLAND_VISUALS_FEATURE_ID, R.string.island_section_visuals, R.drawable.rounded_palette_24),
    Triple(ISLAND_DURATION_FEATURE_ID, R.string.island_section_duration, R.drawable.rounded_timer_24),
    Triple(ISLAND_BEHAVIOR_FEATURE_ID, R.string.island_section_behavior, R.drawable.rounded_settings_motion_mode_24),
    Triple(ISLAND_INTERACTIONS_FEATURE_ID, R.string.island_section_interactions, R.drawable.rounded_touch_app_24),
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IslandPlacementSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val displayConfiguration = androidx.compose.ui.platform.LocalConfiguration.current
    LaunchedEffect(displayConfiguration.screenWidthDp, displayConfiguration.screenHeightDp,
        displayConfiguration.orientation) {
        viewModel.refreshIslandCameraPlacement()
    }
    var showStatusBarAwareInfo by remember { mutableStateOf(false) }

    if (showStatusBarAwareInfo) {
        StatusBarAwareWidthInfoBottomSheet(onDismissRequest = { showStatusBarAwareInfo = false })
    }

    var showAttachmentsInfo by remember { mutableStateOf(false) }

    if (showAttachmentsInfo) {
        IslandAttachmentsInfoBottomSheet(onDismissRequest = { showAttachmentsInfo = false })
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        IslandPreviewControls()

        val configuration = LocalConfiguration.current
        val maxIslandWidth =
            remember(configuration.screenWidthDp, configuration.screenHeightDp) {
                (ceil(maxOf(configuration.screenWidthDp, configuration.screenHeightDp) / 10f) * 10f)
                    .coerceAtLeast(500f)
            }

        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            if (viewModel.isFoldableCameraDevice.value) {
                TranslatableText(
                    stringResId = R.string.foldable_camera_profile_hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_center_focus_strong_24,
                    title = stringResource(R.string.foldable_orientation_profiles_title),
                    isChecked = viewModel.isIslandOrientationProfiles.value,
                    onCheckedChange = { viewModel.setIslandOrientationProfiles(it) },
                    modifier = Modifier.highlight("foldable_orientation_profiles_title_2", highlightSetting),
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_visibility_off_24,
                    title = stringResource(R.string.foldable_hide_current_orientation_title),
                    isChecked = viewModel.isIslandHiddenInCurrentOrientation.value,
                    onCheckedChange = { viewModel.setIslandHiddenInCurrentOrientation(it) },
                    modifier = Modifier.highlight("foldable_hide_current_orientation_title_2", highlightSetting),
                )
            }

            CopyLinkHost(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall).padding(top = 12.dp).highlight("island_camera_position", highlightSetting)) {
                Column() {
                    TranslatableText(
                        stringResId = R.string.island_camera_position_title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    val positions = listOf(
                        SettingsRepository.ISLAND_CAMERA_POSITION_LEFT,
                        SettingsRepository.ISLAND_CAMERA_POSITION_CENTER,
                        SettingsRepository.ISLAND_CAMERA_POSITION_RIGHT,
                    )
                    val positionLabels = mapOf(
                        SettingsRepository.ISLAND_CAMERA_POSITION_LEFT to stringResource(R.string.island_camera_position_left),
                        SettingsRepository.ISLAND_CAMERA_POSITION_CENTER to stringResource(R.string.island_camera_position_center),
                        SettingsRepository.ISLAND_CAMERA_POSITION_RIGHT to stringResource(R.string.island_camera_position_right),
                    )
                    SegmentedPicker(
                        items = positions,
                        selectedItem = viewModel.islandCameraPosition.value,
                        onItemSelected = { viewModel.setIslandCameraPosition(it) },
                        labelProvider = { positionLabels[it].orEmpty() },
                        title = R.string.island_camera_position_title,
                        modifier = Modifier.fillMaxWidth().highlight("island_camera_position_right_picker", highlightSetting),
                    )
                }
            }

            LaunchedEffect(Unit) {
                if (viewModel.isIslandAutoDetect.value) viewModel.autoAlignIslandWithCamera(context)
            }

            CopyLinkHost(modifier = Modifier.fillMaxWidth().height(56.dp).highlight("island_use_auto_detect", highlightSetting)) {
                Button(
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.autoAlignIslandWithCamera(context)
                        Toast.makeText(context, R.string.island_auto_align_toast, Toast.LENGTH_SHORT).show()
                    },            ) {
                    Icon(
                        painter = painterResource(R.drawable.rounded_center_focus_strong_24),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    TranslatableText(stringResId = R.string.island_auto_align_camera)
                }
            }
        }

        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ConfigSliderItem(
                    title = stringResource(R.string.island_camera_offset_x_title),
                    value = viewModel.islandCameraOffsetX.floatValue,
                    onValueChange = {
                        HapticUtil.performUIHaptic(view)
                        viewModel.setIslandCameraOffsetX(it)
                    },
                    valueRange = 0f..100f,
                    increment = 1f,
                    iconRes = R.drawable.rounded_border_left_24,
                    valueFormatter = { "%.1f%%".format(it) },
                    allowDecimals = true,
                    modifier = Modifier.highlight("island_camera_offset_x_title", highlightSetting),
                )
                ConfigSliderItem(
                    title = stringResource(R.string.island_camera_offset_y_title),
                    value = viewModel.islandCameraOffsetY.floatValue,
                    onValueChange = {
                        HapticUtil.performUIHaptic(view)
                        viewModel.setIslandCameraOffsetY(it)
                    },
                    valueRange = 0f..20f,
                    increment = 0.5f,
                    iconRes = R.drawable.rounded_border_top_24,
                    valueFormatter = { "%.1f%%".format(it) },
                    allowDecimals = true,
                    modifier = Modifier.highlight("island_camera_offset_y_title", highlightSetting),
                )
            }

            ConfigSliderItem(
                title = stringResource(R.string.island_max_width_title),
                value = viewModel.islandMaxWidth.floatValue,
                onValueChange = {
                    HapticUtil.performUIHaptic(view)
                    viewModel.setIslandMaxWidth(it)
                },
                valueRange = 150f..maxIslandWidth,
                increment = 10f,
                iconRes = R.drawable.rounded_arrows_outward_24,
                valueFormatter = { "%.1f dp".format(it) },
                allowDecimals = true,
                modifier = Modifier.highlight("island_max_width", highlightSetting),
            )

            AnimatedVisibility(
                visible = viewModel.isIslandLineStageEnabled.value,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                val widthLimit = viewModel.islandMaxWidth.floatValue.coerceAtLeast(150f)
                val peekWidth = viewModel.islandPeekWidth.floatValue
                val autoLabel = stringResource(R.string.label_auto)
                ConfigSliderItem(
                    title = stringResource(R.string.island_peek_width_title),
                    value = if (peekWidth > 0f) peekWidth.coerceIn(150f, widthLimit) else widthLimit,
                    onValueChange = {
                        HapticUtil.performUIHaptic(view)
                        viewModel.setIslandPeekWidth(if (it >= widthLimit) 0f else it)
                    },
                    valueRange = 150f..widthLimit,
                    increment = 10f,
                    iconRes = R.drawable.rounded_arrows_outward_24,
                    valueFormatter = {
                        if (peekWidth <= 0f || it >= widthLimit) autoLabel else "%.1f dp".format(it)
                    },
                    allowDecimals = true,
                    modifier = Modifier.highlight("island_peek_width", highlightSetting),
                )
            }
        }

        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            ConfigSliderItem(
                title = stringResource(R.string.island_camera_size_title),
                value = viewModel.islandCameraSize.floatValue,
                onValueChange = {
                    HapticUtil.performUIHaptic(view)
                    viewModel.setIslandCameraSize(it)
                },
                valueRange = 0.05f..2.0f,
                increment = 0.05f,
                iconRes = R.drawable.rounded_arrows_outward_24,
                valueFormatter = { "%.2fx".format(it) },
                allowDecimals = true,
                modifier = Modifier.highlight("island_camera_size", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_arrows_outward_24,
                title = stringResource(R.string.island_camera_gap_toggle_title),
                isChecked = viewModel.isIslandCameraGapEnabled.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandCameraGapEnabled(checked)
                },
                modifier = Modifier.highlight("island_camera_gap_enabled", highlightSetting),
            )

            AnimatedVisibility(
                visible = viewModel.isIslandCameraGapEnabled.value,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                ConfigSliderItem(
                    title = stringResource(R.string.island_cutout_gap_title),
                    value = viewModel.islandCutoutGap.floatValue,
                    onValueChange = {
                        HapticUtil.performUIHaptic(view)
                        viewModel.setIslandCutoutGap(it)
                    },
                    valueRange = 0f..16f,
                    increment = 1f,
                    iconRes = R.drawable.rounded_arrows_outward_24,
                    valueFormatter = { "%.1f dp".format(it) },
                    allowDecimals = true,
                    modifier = Modifier.highlight("island_cutout_gap", highlightSetting),
                )
            }
        }

        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            ConfigSliderItem(
                title = stringResource(R.string.island_padding_around_title),
                value = viewModel.islandPaddingAround.floatValue,
                onValueChange = {
                    HapticUtil.performUIHaptic(view)
                    viewModel.setIslandPaddingAround(it)
                },
                valueRange = 0f..16f,
                increment = 1f,
                iconRes = R.drawable.rounded_arrows_outward_24,
                valueFormatter = { "%.1f dp".format(it) },
                allowDecimals = true,
                modifier = Modifier.highlight("island_padding_around", highlightSetting),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TranslatableText(
                stringResId = R.string.island_section_expanded,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
            RoundedCardContainer(
                spacing = 2.dp,
                cornerRadius = 24.dp,
            ) {
                ConfigSliderItem(
                    title = stringResource(R.string.island_expanded_scale_title),
                    description = stringResource(R.string.island_expanded_scale_desc),
                    value = viewModel.islandExpandedScale.floatValue,
                    onValueChange = {
                        HapticUtil.performUIHaptic(view)
                        viewModel.setIslandExpandedScale(it)
                    },
                    valueRange = 1f..1.3f,
                    increment = 0.02f,
                    iconRes = R.drawable.rounded_magnify_fullscreen_24,
                    valueFormatter = { "${(it * 100).toInt()}%" },
                    modifier = Modifier.highlight("island_expanded_scale", highlightSetting),
                )

                ConfigSliderItem(
                    title = stringResource(R.string.island_carousel_scale_title),
                    value = viewModel.islandCarouselScale.floatValue,
                    onValueChange = {
                        HapticUtil.performUIHaptic(view)
                        viewModel.setIslandCarouselScale(it)
                    },
                    valueRange = 0.6f..1.6f,
                    increment = 0.05f,
                    iconRes = R.drawable.rounded_magnify_fullscreen_24,
                    valueFormatter = { "${(it * 100).roundToInt()}%" },
                    modifier = Modifier.highlight("island_carousel_scale", highlightSetting),
                )

                ConfigSliderItem(
                    title = stringResource(R.string.island_expanded_width_title),
                    value = viewModel.islandExpandedWidth.floatValue,
                    onValueChange = {
                        HapticUtil.performUIHaptic(view)
                        viewModel.setIslandExpandedWidth(it)
                    },
                    valueRange = 200f..maxIslandWidth,
                    increment = 10f,
                    iconRes = R.drawable.rounded_arrows_outward_24,
                    valueFormatter = { "%.1f dp".format(it) },
                    allowDecimals = true,
                    modifier = Modifier.highlight("island_expanded_width", highlightSetting),
                )

                ConfigSliderItem(
                    title = stringResource(R.string.island_expanded_offset_y_title),
                    value = viewModel.islandExpandedOffsetY.floatValue,
                    onValueChange = {
                        HapticUtil.performUIHaptic(view)
                        viewModel.setIslandExpandedOffsetY(it)
                    },
                    valueRange = 0f..120f,
                    increment = 2f,
                    iconRes = R.drawable.rounded_south_24,
                    valueFormatter = { "${it.toInt()} dp" },
                    modifier = Modifier.highlight("island_expanded_offset_y", highlightSetting),
                )
            }
        }

        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            ConfigSliderItem(
                title = stringResource(R.string.island_expanded_roundness_title),
                value = viewModel.islandExpandedRoundness.floatValue,
                onValueChange = {
                    HapticUtil.performUIHaptic(view)
                    viewModel.setIslandExpandedRoundness(it)
                },
                valueRange = 0f..80f,
                increment = 2f,
                iconRes = R.drawable.rounded_rounded_corner_24,
                valueFormatter = { "${it.toInt()} dp" },
                modifier = Modifier.highlight("island_expanded_roundness", highlightSetting),
            )

            ConfigSliderItem(
                title = stringResource(R.string.island_expanded_padding_title),
                value = viewModel.islandExpandedPadding.floatValue,
                onValueChange = {
                    HapticUtil.performUIHaptic(view)
                    viewModel.setIslandExpandedPadding(it)
                },
                valueRange = 8f..48f,
                increment = 2f,
                iconRes = R.drawable.rounded_screenshot_region_24,
                valueFormatter = { "${it.toInt()} dp" },
                modifier = Modifier.highlight("island_expanded_padding", highlightSetting),
            )

            ConfigSliderItem(
                title = stringResource(R.string.island_expanded_top_padding_title),
                value = viewModel.islandExpandedTopPadding.floatValue,
                onValueChange = {
                    HapticUtil.performUIHaptic(view)
                    viewModel.setIslandExpandedTopPadding(it)
                },
                valueRange = 0f..40f,
                increment = 2f,
                iconRes = R.drawable.rounded_vertical_align_top_24,
                valueFormatter = { "${it.toInt()} dp" },
                modifier = Modifier.highlight("island_expanded_top_padding", highlightSetting),
            )

            ConfigSliderItem(
                title = stringResource(R.string.island_expanded_bottom_padding_title),
                value = viewModel.islandExpandedBottomPadding.floatValue,
                onValueChange = {
                    HapticUtil.performUIHaptic(view)
                    viewModel.setIslandExpandedBottomPadding(it)
                },
                valueRange = 0f..40f,
                increment = 2f,
                iconRes = R.drawable.rounded_vertical_align_bottom_24,
                valueFormatter = { "${it.toInt()} dp" },
                modifier = Modifier.highlight("island_expanded_bottom_padding", highlightSetting),
            )
        }

        IslandSettingsSection(R.string.island_secondary_bubble_title) {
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

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TranslatableText(
                stringResId = R.string.island_section_attachments,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
            RoundedCardContainer(
                spacing = 2.dp,
                cornerRadius = 24.dp,
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_link_24,
                    title = stringResource(R.string.island_attachments_title),
                    isChecked = viewModel.isIslandAttachments.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandAttachments(checked)
                    },
                    onInfoClick = { showAttachmentsInfo = true },
                    modifier = Modifier.highlight("island_attachments", highlightSetting),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TranslatableText(
                stringResId = R.string.island_section_landscape,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
            RoundedCardContainer(
                spacing = 2.dp,
                cornerRadius = 24.dp,
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_mobile_rotate_24,
                    title = stringResource(R.string.island_keep_on_landscape_title),
                    isChecked = viewModel.isIslandKeepOnLandscape.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandKeepOnLandscape(checked)
                    },
                    modifier = Modifier.highlight("island_keep_on_landscape", highlightSetting),
                )

                AnimatedVisibility(
                    visible = viewModel.isIslandKeepOnLandscape.value,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    ConfigSliderItem(
                        title = stringResource(R.string.island_landscape_top_spacing_title),
                        value = viewModel.islandLandscapeTopSpacing.floatValue,
                        onValueChange = {
                            HapticUtil.performUIHaptic(view)
                            viewModel.setIslandLandscapeTopSpacing(it)
                        },
                        valueRange = 0f..60f,
                        increment = 0.5f,
                        iconRes = R.drawable.rounded_vertical_align_top_24,
                        valueFormatter = { "%.1f dp".format(it) },
                        modifier = Modifier.highlight("island_landscape_top_spacing", highlightSetting),
                    )
                }
            }

            RoundedCardContainer(
                spacing = 2.dp,
                cornerRadius = 24.dp,
            ) {
                AnimatedVisibility(
                    visible = viewModel.isIslandKeepOnLandscape.value,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    IconToggleItem(
                        iconRes = R.drawable.rounded_vertical_align_top_24,
                        title = stringResource(R.string.island_bond_edge_title),
                        isChecked = viewModel.isIslandBondEdge.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandBondEdge(checked)
                        },
                        modifier = Modifier.highlight("island_bond_edge", highlightSetting),
                    )
                }

                ConfigSliderItem(
                    title = stringResource(R.string.island_bond_scale_title),
                    value = viewModel.islandBondScale.floatValue,
                    onValueChange = {
                        HapticUtil.performUIHaptic(view)
                        viewModel.setIslandBondScale(it)
                    },
                    valueRange = 0.1f..3f,
                    increment = 0.05f,
                    iconRes = R.drawable.rounded_arrows_outward_24,
                    valueFormatter = { "%.2fx".format(it) },
                    allowDecimals = true,
                    modifier = Modifier.highlight("island_bond_scale", highlightSetting),
                )

                IconToggleItem(
                    iconRes = R.drawable.rounded_vertical_align_top_24,
                    title = stringResource(R.string.island_always_bond_title),
                    isChecked = viewModel.isIslandAlwaysBond.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandAlwaysBond(checked)
                    },
                    modifier = Modifier.highlight("island_always_bond", highlightSetting),
                )

                AnimatedVisibility(
                    visible = viewModel.isIslandAlwaysBond.value,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    IconToggleItem(
                        iconRes = R.drawable.rounded_arrows_outward_24,
                        title = stringResource(R.string.island_bond_keep_gap_title),
                        isChecked = viewModel.isIslandBondKeepGap.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandBondKeepGap(checked)
                        },
                        modifier = Modifier.highlight("island_bond_keep_gap", highlightSetting),
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TranslatableText(
                stringResId = R.string.island_section_experimental,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
            RoundedCardContainer(
                spacing = 2.dp,
                cornerRadius = 24.dp,
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_arrows_outward_24,
                    title = stringResource(R.string.island_statusbar_aware_width_title),
                    isChecked = viewModel.isIslandStatusBarAwareWidth.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandStatusBarAwareWidth(checked)
                    },
                    onInfoClick = { showStatusBarAwareInfo = true },
                    modifier = Modifier.highlight("island_statusbar_aware_width", highlightSetting),
                )

                AnimatedVisibility(
                    visible = viewModel.isIslandStatusBarAwareWidth.value,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    IconToggleItem(
                        iconRes = R.drawable.rounded_notifications_unread_24,
                        title = stringResource(R.string.island_statusbar_ignore_notifications_title),
                        isChecked = viewModel.isIslandStatusBarIgnoreNotifications.value,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.setIslandStatusBarIgnoreNotifications(checked)
                        },
                        modifier = Modifier.highlight("island_statusbar_ignore_notifications", highlightSetting),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IslandVisualsSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var showBorderOutlineSheet by remember { mutableStateOf(highlightSetting?.startsWith("island_border_outline_options_") == true) }
    var showGlowSheet by remember { mutableStateOf(highlightSetting?.startsWith("island_glow_options_") == true) }
    var showShadowSheet by remember { mutableStateOf(highlightSetting?.startsWith("island_shadow_options_") == true) }
    var showPulseShadowSheet by remember { mutableStateOf(highlightSetting?.startsWith("island_pulse_shadow_options_") == true) }
    var showBackdropBlurInfo by remember { mutableStateOf(false) }
    var windowBlurEnabled by remember { mutableStateOf(IslandBackdropBlurSupport.windowBlurEnabled(context)) }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        DisposableEffect(context) {
            val wm = context.getSystemService(WindowManager::class.java)
            val listener = java.util.function.Consumer<Boolean> { windowBlurEnabled = it }
            wm.addCrossWindowBlurEnabledListener(ContextCompat.getMainExecutor(context), listener)
            onDispose { wm.removeCrossWindowBlurEnabledListener(listener) }
        }
    }
    val backdropBlurStatus = IslandBackdropBlurSupport.status(context, windowBlurEnabled)
    val backdropBlurAvailable = backdropBlurStatus == IslandBackdropBlurSupport.Status.Available

    if (showBackdropBlurInfo) {
        BackdropBlurUnavailableBottomSheet(status = backdropBlurStatus, onDismissRequest = { showBackdropBlurInfo = false })
    }

    var showPersistentOrderInfo by remember { mutableStateOf(false) }

    if (showPersistentOrderInfo) {
        PersistentOrderInfoBottomSheet(onDismissRequest = { showPersistentOrderInfo = false })
    }

    var showPreferStillInfo by remember { mutableStateOf(false) }

    if (showPreferStillInfo) {
        PreferStillIslandInfoBottomSheet(onDismissRequest = { showPreferStillInfo = false })
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ExpandedDarkThemeNotice()

        IslandPreviewControls()

        IslandSettingsSection(R.string.island_section_compact_layout) {
            val balanceForced = viewModel.isIslandSecondaryBubble.value && viewModel.isIslandSecondaryBubbleSplit.value
            val balance = balanceForced || viewModel.isIslandBalanceCompact.value
            val balanceForcedMessage = stringResource(R.string.island_balance_split_unavailable)
            val context = LocalContext.current

            IslandCompactLayoutPreviewCard(
                balance = balance,
                persistentOrder = viewModel.isIslandPersistentOrder.value,
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_format_align_center_24,
                title = stringResource(R.string.island_balance_compact_title),
                isChecked = balance,
                enabled = !balanceForced,
                onDisabledClick = { Toast.makeText(context, balanceForcedMessage, Toast.LENGTH_SHORT).show() },
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandBalanceCompact(checked)
                },
                modifier = Modifier.highlight("island_balance_compact", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_hdr_strong_24,
                title = stringResource(R.string.island_persistent_order_title),
                isChecked = viewModel.isIslandPersistentOrder.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandPersistentOrder(checked)
                },
                onInfoClick = { showPersistentOrderInfo = true },
                modifier = Modifier.highlight("island_persistent_order", highlightSetting),
            )
        }

        IslandSettingsSection(R.string.status_glance_section_appearance) {
            ConfigSliderItem(
                title = stringResource(R.string.island_font_scale_title),
                value = viewModel.islandFontScale.floatValue,
                onValueChange = {
                    HapticUtil.performUIHaptic(view)
                    viewModel.setIslandFontScale(it)
                },
                valueRange = 0.8f..1.3f,
                increment = 0.05f,
                iconRes = R.drawable.rounded_format_size_24,
                valueFormatter = { "${(it * 100).toInt()}%" },
                modifier = Modifier.highlight("island_font_scale", highlightSetting),
            )
        }

        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {

            IconToggleItem(
                iconRes = R.drawable.rounded_blur_on_24,
                title = stringResource(R.string.island_show_glow_title),
                isChecked = viewModel.isIslandShowGlow.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandShowGlow(checked)
                },
                onSettingsClick = { showGlowSheet = true },
                modifier = Modifier.highlight("island_show_glow", highlightSetting),
            )
        }

        Column {
            RoundedCardContainer(
                spacing = 2.dp,
                cornerRadius = 24.dp,
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_opacity_24,
                    title = stringResource(R.string.island_transparency_title),
                    isChecked = viewModel.isIslandTransparency.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandTransparency(checked)
                    },
                    modifier = Modifier.highlight("island_transparency", highlightSetting),
                )

                AnimatedVisibility(
                    visible = viewModel.isIslandTransparency.value,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    ConfigSliderItem(
                        title = stringResource(R.string.island_transparency_intensity_title),
                        value = viewModel.islandTransparencyIntensity.floatValue,
                        onValueChange = {
                            HapticUtil.performUIHaptic(view)
                            viewModel.setIslandTransparencyIntensity(it)
                        },
                        valueRange = 0.25f..5f,
                        increment = 0.05f,
                        iconRes = R.drawable.rounded_opacity_24,
                        valueFormatter = { "%d%%".format((it * 100).roundToInt()) },
                        allowDecimals = true,
                        modifier = Modifier.highlight("island_transparency_intensity", highlightSetting),
                    )
                }
            }
            AnimatedVisibility(
                visible = viewModel.isIslandTransparency.value,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Box(Modifier.padding(top = 16.dp)) {
                    RoundedCardContainer(
                        spacing = 2.dp,
                        cornerRadius = 24.dp,
                    ) {
                        IconToggleItem(
                            iconRes = R.drawable.rounded_blur_on_24,
                            title = stringResource(R.string.island_backdrop_blur_title),
                            isChecked = viewModel.isIslandBackdropBlur.value,
                            onCheckedChange = { checked ->
                                HapticUtil.performVirtualKeyHaptic(view)
                                viewModel.setIslandBackdropBlur(checked)
                            },
                            onInfoClick = { showBackdropBlurInfo = true },
                            infoWarning = !backdropBlurAvailable,
                            modifier = Modifier.highlight("island_backdrop_blur", highlightSetting),
                        )

                        AnimatedVisibility(
                            visible = viewModel.isIslandBackdropBlur.value,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            ConfigSliderItem(
                                title = stringResource(R.string.island_backdrop_blur_radius_title),
                                value = viewModel.islandBackdropBlurRadius.floatValue,
                                onValueChange = {
                                    HapticUtil.performUIHaptic(view)
                                    viewModel.setIslandBackdropBlurRadius(it)
                                },
                                valueRange = 5f..120f,
                                increment = 5f,
                                iconRes = R.drawable.rounded_blur_on_24,
                                valueFormatter = { "%d dp".format(it.roundToInt()) },
                                modifier = Modifier.highlight("island_backdrop_blur_radius", highlightSetting),
                            )
                        }
                    }
                }
            }
        }

        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            IconToggleItem(
                iconRes = R.drawable.rounded_square_24,
                title = stringResource(R.string.island_border_outline_title),
                isChecked = viewModel.isIslandBorderOutline.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandBorderOutline(checked)
                },
                onSettingsClick = { showBorderOutlineSheet = true },
                modifier = Modifier.highlight("island_border_outline_enabled", highlightSetting),
            )
        }

        IslandSettingsSection(R.string.settings_section_animations) {
            ConfigSliderItem(
                title = stringResource(R.string.island_animation_speed_title),
                value = viewModel.islandAnimationSpeed.floatValue,
                onValueChange = {
                    HapticUtil.performUIHaptic(view)
                    viewModel.setIslandAnimationSpeed(it)
                },
                valueRange = 0.5f..1.5f,
                increment = 0.1f,
                iconRes = R.drawable.rounded_format_size_24,
                valueFormatter = { "${(it * 100).toInt()}%" },
                modifier = Modifier.highlight("island_animation_speed", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_tonality_24,
                title = stringResource(R.string.island_shadow_title),
                isChecked = viewModel.isIslandShadow.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandShadow(checked)
                },
                onSettingsClick = { showShadowSheet = true },
                modifier = Modifier.highlight("island_shadow", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_filter_tilt_shift_24,
                title = stringResource(R.string.island_pulse_shadow_title),
                isChecked = viewModel.isIslandPulseShadow.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandPulseShadow(checked)
                },
                onSettingsClick = { showPulseShadowSheet = true },
                modifier = Modifier.highlight("island_pulse_shadow_on_notification", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_blur_linear_24,
                title = stringResource(R.string.island_progressive_blur_title),
                isChecked = viewModel.isIslandProgressiveBlur.value,
                enabled = viewModel.isIslandTransparency.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandProgressiveBlur(checked)
                },
                modifier = Modifier.highlight("island_progressive_blur", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_deblur_24,
                title = stringResource(R.string.island_neural_expressive_title),
                isChecked = viewModel.isIslandNeuralExpressive.value,
                enabled = viewModel.isIslandTransparency.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandNeuralExpressive(checked)
                },
                modifier = Modifier.highlight("island_neural_expressive", highlightSetting),
            )

            AnimatedVisibility(
                visible = viewModel.isIslandTransparency.value && viewModel.isIslandNeuralExpressive.value,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_grain_24,
                    title = stringResource(R.string.island_neural_expressive_always_title),
                    isChecked = viewModel.isIslandNeuralExpressiveAlways.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandNeuralExpressiveAlways(checked)
                    },
                    modifier = Modifier.highlight("island_neural_expressive_always", highlightSetting),
                )
            }
        
        }

        IslandSettingsSection(R.string.island_section_icon_color) {
            val iconSettings = remember { SettingsRepository(context) }
            var colorMode by remember {
                mutableStateOf(iconSettings.getString(SettingsRepository.KEY_ISLAND_ICON_COLOR_MODE, null) ?: SettingsRepository.ISLAND_ICON_COLOR_DYNAMIC)
            }
            var materialYou by remember { mutableStateOf(iconSettings.getBoolean(SettingsRepository.KEY_ISLAND_ICON_MATERIAL_YOU, true)) }
            var customColor by remember {
                mutableStateOf(iconSettings.getString(SettingsRepository.KEY_ISLAND_ICON_COLOR_CUSTOM, null) ?: "#FFFFFF")
            }
            val modeLabels = mapOf(
                SettingsRepository.ISLAND_ICON_COLOR_DYNAMIC to stringResource(R.string.island_icon_color_dynamic),
                SettingsRepository.ISLAND_ICON_COLOR_CUSTOM to stringResource(R.string.island_icon_color_custom),
            )
            SegmentedPicker(
                items = modeLabels.keys.toList(),
                selectedItem = colorMode,
                onItemSelected = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    colorMode = it
                    iconSettings.putString(SettingsRepository.KEY_ISLAND_ICON_COLOR_MODE, it)
                },
                labelProvider = { modeLabels[it].orEmpty() },
                title = R.string.island_section_icon_color,
                modifier = Modifier.fillMaxWidth().highlight("island_icon_color_mode", highlightSetting),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_palette_24,
                title = stringResource(R.string.island_icon_material_you_title),
                isChecked = materialYou,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    materialYou = checked
                    iconSettings.putBoolean(SettingsRepository.KEY_ISLAND_ICON_MATERIAL_YOU, checked)
                },
                modifier = Modifier.highlight("island_icon_material_you_title", highlightSetting),
            )
            AnimatedVisibility(
                visible = colorMode == SettingsRepository.ISLAND_ICON_COLOR_CUSTOM && !materialYou,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                ColorSwatchPicker(
                    selectedColorHex = customColor,
                    onColorSelected = {
                        customColor = it
                        iconSettings.putString(SettingsRepository.KEY_ISLAND_ICON_COLOR_CUSTOM, it)
                    },
                    colors = ISLAND_ICON_PASTEL_COLORS,
                )
            }

            var themedText by remember { mutableStateOf(iconSettings.getBoolean(SettingsRepository.KEY_ISLAND_THEMED_TEXT, false)) }
            IconToggleItem(
                iconRes = R.drawable.rounded_palette_24,
                title = stringResource(R.string.island_themed_text_title),
                isChecked = themedText,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    themedText = checked
                    iconSettings.putBoolean(SettingsRepository.KEY_ISLAND_THEMED_TEXT, checked)
                },
                modifier = Modifier.highlight("island_themed_text_title", highlightSetting),
            )

            var themedAppIcons by remember { mutableStateOf(iconSettings.getBoolean(SettingsRepository.KEY_ISLAND_THEMED_APP_ICONS, false)) }
            IconToggleItem(
                iconRes = R.drawable.rounded_apps_24,
                title = stringResource(R.string.island_themed_app_icons_title),
                isChecked = themedAppIcons,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    themedAppIcons = checked
                    iconSettings.putBoolean(SettingsRepository.KEY_ISLAND_THEMED_APP_ICONS, checked)
                },
                modifier = Modifier.highlight("island_themed_app_icons_title", highlightSetting),
            )

        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TranslatableText(
                stringResId = R.string.island_section_experimental,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
            RoundedCardContainer(
                spacing = 2.dp,
                cornerRadius = 24.dp,
            ) {
                val stillSettings = remember { SettingsRepository(context) }
                var preferStill by remember { mutableStateOf(stillSettings.isIslandPreferStillEnabled()) }
                IconToggleItem(
                    iconRes = R.drawable.rounded_motion_photos_paused_24,
                    title = stringResource(R.string.island_prefer_still_title),
                    isChecked = preferStill,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        preferStill = checked
                        stillSettings.setIslandPreferStillEnabled(checked)
                    },
                    onInfoClick = { showPreferStillInfo = true },
                    modifier = Modifier.highlight("island_prefer_still", highlightSetting),
                )
                if (preferStill) {
                    var hideMediaIcon by remember { mutableStateOf(stillSettings.isIslandStillHideMediaIconEnabled()) }
                    IconToggleItem(
                        iconRes = R.drawable.rounded_music_note_24,
                        modifier = Modifier.whatsNewSetting("island_still_hide_media_icon").highlight("island_still_hide_media_icon_title", highlightSetting),
                        title = stringResource(R.string.island_still_hide_media_icon_title),
                        isChecked = hideMediaIcon,
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            hideMediaIcon = checked
                            stillSettings.setIslandStillHideMediaIconEnabled(checked)
                        },
                    )
                }
            }
        }
    }

    if (showShadowSheet) {
        IslandShadowOptionsBottomSheet(
            viewModel = viewModel,
            onDismissRequest = { showShadowSheet = false },
        )
    }

    if (showPulseShadowSheet) {
        IslandPulseShadowOptionsBottomSheet(
            viewModel = viewModel,
            onDismissRequest = { showPulseShadowSheet = false },
        )
    }

    if (showGlowSheet) {
        IslandGlowOptionsBottomSheet(
            viewModel = viewModel,
            onDismissRequest = { showGlowSheet = false },
        )
    }

    if (showBorderOutlineSheet) {
        IslandBorderOutlineOptionsBottomSheet(
            viewModel = viewModel,
            onDismissRequest = { showBorderOutlineSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IslandDurationSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            ConfigSliderItem(
                title = stringResource(R.string.island_timeout_title),
                value = (viewModel.islandTimeoutMs.longValue / 1000f),
                onValueChange = {
                    HapticUtil.performUIHaptic(view)
                    viewModel.setIslandTimeoutMs((it * 1000).toLong())
                },
                valueRange = 2f..60f,
                increment = 0.5f,
                iconRes = R.drawable.rounded_timer_24,
                valueFormatter = { "%.1fs".format(it) },
                modifier = Modifier.highlight("island_timeout_title", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_timer_24,
                title = stringResource(R.string.island_timeout_after_marquee_title),
                isChecked = viewModel.isIslandTimeoutAfterMarquee.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandTimeoutAfterMarquee(checked)
                },
                modifier = Modifier.highlight("island_timeout_after_marquee", highlightSetting),
            )

            val infinityText = stringResource(R.string.island_timeout_infinity)
            ConfigSliderItem(
                title = stringResource(R.string.island_expanded_timeout_title),
                description = stringResource(R.string.island_expanded_timeout_desc),
                value = (viewModel.islandExpandedTimeoutMs.longValue / 1000f),
                onValueChange = {
                    HapticUtil.performUIHaptic(view)
                    viewModel.setIslandExpandedTimeoutMs((it * 1000).toLong())
                },
                valueRange = 0f..30f,
                increment = 1f,
                iconRes = R.drawable.rounded_schedule_24,
                valueFormatter = { if (it <= 0f) infinityText else "${it.toInt()}s" },
                modifier = Modifier.highlight("island_expanded_timeout_ms", highlightSetting),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IslandBehaviorSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val previewSettings = remember { SettingsRepository(context) }
    var showWhen by remember { mutableStateOf(previewSettings.getIslandShowWhen()) }
    var requestingPermissionsFor by remember { mutableStateOf<Pair<Int, List<String>>?>(null) }
    var showHideStatusBarInfo by remember { mutableStateOf(false) }
    var showInlinePeekInfo by remember { mutableStateOf(false) }
    val hasShellPermission =
        if (ShellUtils.isRootEnabled(context)) {
            viewModel.isRootPermissionGranted.value
        } else {
            viewModel.isShizukuPermissionGranted.value
        }

    if (showHideStatusBarInfo) {
        HideStatusBarInfoBottomSheet(onDismissRequest = { showHideStatusBarInfo = false })
    }

    if (showInlinePeekInfo) {
        InlinePeekInfoBottomSheet(onDismissRequest = { showInlinePeekInfo = false })
    }

    requestingPermissionsFor?.let { (titleRes, permKeys) ->
        PermissionsBottomSheet(
            onDismissRequest = {
                requestingPermissionsFor = null
                viewModel.check(context)
            },
            featureTitle = stringResource(titleRes),
            permissions = PermissionUIHelper.getPermissionItems(permKeys, context, viewModel),
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            val peekStyle = viewModel.islandNotifPeekStyle.value
            val fullLabel = stringResource(R.string.island_notif_peek_style_full)
            val compactLabel = stringResource(R.string.island_notif_peek_style_compact)
            val expandedLabel = stringResource(R.string.island_notif_peek_style_expanded)
            CopyLinkHost(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall).padding(top = 12.dp).highlight("island_notif_peek_style", highlightSetting)) {
                Column() {
                    TranslatableText(
                        stringResId = R.string.island_notif_condensed_info_title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    SegmentedPicker(
                        items = listOf(
                            SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_FULL,
                            SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_COMPACT,
                            SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_EXPANDED,
                        ),
                        selectedItem = peekStyle,
                        onItemSelected = { viewModel.setIslandNotifPeekStyle(it) },
                        labelProvider = {
                            when (it) {
                                SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_COMPACT -> compactLabel
                                SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_EXPANDED -> expandedLabel
                                else -> fullLabel
                            }
                        },
                        title = R.string.island_notif_condensed_info_title,
                        modifier = Modifier.fillMaxWidth().highlight("island_notif_condensed_info_title_picker", highlightSetting),
                    )
                }
            }

            AnimatedVisibility(
                visible = peekStyle != SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_EXPANDED,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_arrows_outward_24,
                    title = stringResource(R.string.island_inline_peek_title),
                    onInfoClick = { showInlinePeekInfo = true },
                    isChecked = viewModel.isIslandInlinePeek.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandInlinePeek(checked)
                    },
                    modifier = Modifier.highlight("island_inline_peek", highlightSetting),
                )
            }
        }

        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            CopyLinkHost(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall).padding(top = 12.dp).linkKey("island_show_when").highlight(highlightSetting == "island_show_when" || highlightSetting == "island_hide_when_screen_off")) {
                Column() {
                    TranslatableText(
                        stringResId = R.string.island_show_when_title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    val showWhenOptions = listOf(
                        SettingsRepository.ISLAND_SHOW_WHEN_UNLOCKED,
                        SettingsRepository.ISLAND_SHOW_WHEN_SCREEN_ON,
                        SettingsRepository.ISLAND_SHOW_WHEN_ALWAYS,
                    )
                    val showWhenLabels = mapOf(
                        SettingsRepository.ISLAND_SHOW_WHEN_UNLOCKED to stringResource(R.string.island_show_when_unlocked),
                        SettingsRepository.ISLAND_SHOW_WHEN_SCREEN_ON to stringResource(R.string.island_show_when_screen_on),
                        SettingsRepository.ISLAND_SHOW_WHEN_ALWAYS to stringResource(R.string.island_show_when_always),
                    )
                    SegmentedPicker(
                        items = showWhenOptions,
                        selectedItem = showWhen,
                        onItemSelected = {
                            showWhen = it
                            previewSettings.setIslandShowWhen(it)
                        },
                        labelProvider = { showWhenLabels[it].orEmpty() },
                        title = R.string.island_show_when_title,
                        modifier = Modifier.fillMaxWidth().highlight("island_show_when_always_picker", highlightSetting),
                    )
                }
            }
        }

        IslandSettingsSection(R.string.island_section_hiding) {
            IconToggleItem(
                iconRes = R.drawable.rounded_visibility_off_24,
                title = stringResource(R.string.island_hide_in_owner_app_title),
                isChecked = viewModel.isIslandHideInOwnerApp.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandHideInOwnerApp(checked)
                },
                modifier = Modifier.highlight("island_hide_in_owner_app", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_music_note_24,
                title = stringResource(R.string.island_hide_media_in_owner_app_title),
                isChecked = viewModel.isIslandHideInOwnerApp.value || viewModel.isIslandHideMediaInOwnerApp.value,
                enabled = !viewModel.isIslandHideInOwnerApp.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandHideMediaInOwnerApp(checked)
                },
                modifier = Modifier.highlight("island_hide_media_in_owner_app", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_pinch_24,
                title = stringResource(R.string.island_hide_on_shade_title),
                isChecked = viewModel.isIslandHideOnShade.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandHideOnShade(checked)
                },
                modifier = Modifier.highlight("island_hide_on_shade", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_fullscreen_portrait_24,
                title = stringResource(R.string.island_hide_in_fullscreen_title),
                isChecked = !viewModel.isIslandKeepInFullscreen.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandKeepInFullscreen(!checked)
                },
                modifier = Modifier.highlight("island_keep_in_fullscreen", highlightSetting),
            )
        }

        IslandSettingsSection(R.string.island_section_statusbar) {
            IconToggleItem(
                iconRes = R.drawable.rounded_visibility_off_24,
                title = stringResource(R.string.island_hide_status_bar_title),
                onInfoClick = { showHideStatusBarInfo = true },
                isChecked = viewModel.isIslandHideStatusBarInsets.value && hasShellPermission,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    if (checked && !hasShellPermission) {
                        requestingPermissionsFor =
                            Pair(
                                R.string.island_hide_status_bar_title,
                                listOf(if (ShellUtils.isRootEnabled(context)) "ROOT" else "SHIZUKU"),
                            )
                    } else {
                        viewModel.setIslandHideStatusBarInsets(checked, context)
                    }
                },
                modifier = Modifier.highlight("island_hide_status_bar_insets", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_notifications_off_24,
                title = stringResource(R.string.island_suppress_system_heads_up_title),
                isChecked = viewModel.isIslandSuppressSystemHeadsUp.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    if (checked && !PermissionUtils.canWriteSecureSettings(context) && !ShellUtils.isAvailable(context)) {
                        requestingPermissionsFor = Pair(R.string.island_suppress_system_heads_up_title, listOf("WRITE_SECURE_SETTINGS"))
                    } else {
                        viewModel.setIslandSuppressSystemHeadsUp(checked)
                    }
                },
                modifier = Modifier.highlight("island_suppress_system_heads_up", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_notifications_off_24,
                title = stringResource(R.string.island_hide_live_updates_title),
                enabled = !viewModel.isIslandHideStatusBarInsets.value,
                isChecked = viewModel.isIslandHideLiveUpdates.value && !viewModel.isIslandHideStatusBarInsets.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    if (checked && !hasShellPermission) {
                        requestingPermissionsFor =
                            Pair(
                                R.string.island_hide_live_updates_title,
                                listOf(if (ShellUtils.isRootEnabled(context)) "ROOT" else "SHIZUKU"),
                            )
                    } else {
                        viewModel.setIslandHideLiveUpdates(checked)
                    }
                },
                modifier = Modifier.highlight("island_hide_live_updates", highlightSetting),
            )

            IslandHideIconsToggle(
                viewModel = viewModel,
                hasShellPermission = hasShellPermission,
                onNeedPermission = {
                    requestingPermissionsFor =
                        Pair(
                            R.string.island_hide_icons_title,
                            listOf(if (ShellUtils.isRootEnabled(context)) "ROOT" else "SHIZUKU"),
                        )
                },
                highlighted = highlightSetting == "island_hide_icons",
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_visibility_off_24,
                title = stringResource(R.string.island_dynamic_hide_status_bar_title),
                isChecked = viewModel.isIslandDynamicHideStatusBar.value && hasShellPermission,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    if (checked && !hasShellPermission) {
                        requestingPermissionsFor =
                            Pair(
                                R.string.island_dynamic_hide_status_bar_title,
                                listOf(if (ShellUtils.isRootEnabled(context)) "ROOT" else "SHIZUKU"),
                            )
                    } else {
                        viewModel.setIslandDynamicHideStatusBar(checked, context)
                    }
                },
                modifier = Modifier.highlight("island_dynamic_hide_status_bar", highlightSetting),
            )
        }
    }
}

@Composable
fun IslandPreviewControls(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = LocalView.current
    val previewSettings = remember { SettingsRepository(context) }
    var previewRing by remember { mutableStateOf(false) }
    var previewStage by remember { mutableStateOf(SettingsRepository.ISLAND_PREVIEW_STAGE_AUTO) }
    DisposableEffect(Unit) {
        onDispose {
            previewSettings.setIslandPreviewRingEnabled(false)
            previewSettings.setIslandPreviewStage(SettingsRepository.ISLAND_PREVIEW_STAGE_AUTO)
        }
    }

    RoundedCardContainer(
        modifier = modifier,
        spacing = 2.dp,
        cornerRadius = 24.dp,
    ) {
        IconToggleItem(
            iconRes = R.drawable.rounded_circle_24,
            title = stringResource(R.string.island_preview_ring_title),
            isChecked = previewRing,
            onCheckedChange = { checked ->
                HapticUtil.performVirtualKeyHaptic(view)
                previewRing = checked
                previewSettings.setIslandPreviewRingEnabled(checked)
            },
            modifier = Modifier.highlight("island_preview_ring_title"),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall)
                .padding(top = 12.dp),
        ) {
            TranslatableText(
                stringResId = R.string.island_preview_stage_title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            val stages = listOf(
                SettingsRepository.ISLAND_PREVIEW_STAGE_AUTO,
                SettingsRepository.ISLAND_PREVIEW_STAGE_PEEK,
                SettingsRepository.ISLAND_PREVIEW_STAGE_EXPANDED,
            )
            val stageLabels = mapOf(
                SettingsRepository.ISLAND_PREVIEW_STAGE_AUTO to stringResource(R.string.island_preview_stage_auto),
                SettingsRepository.ISLAND_PREVIEW_STAGE_PEEK to stringResource(R.string.island_preview_stage_peek),
                SettingsRepository.ISLAND_PREVIEW_STAGE_EXPANDED to stringResource(R.string.island_preview_stage_expanded),
            )
            SegmentedPicker(
                items = stages,
                selectedItem = previewStage,
                onItemSelected = {
                    previewStage = it
                    previewSettings.setIslandPreviewStage(it)
                },
                labelProvider = { stageLabels[it].orEmpty() },
                title = R.string.island_preview_stage_title,
                modifier = Modifier.fillMaxWidth().highlight("island_preview_stage_expanded_picker"),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IslandNotificationSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var showFilterAppsSheet by remember { mutableStateOf(false) }
    var showExpandAppsSheet by remember { mutableStateOf(false) }
    var showSkipChatPicturesSheet by remember { mutableStateOf(false) }
    var showHubSheet by remember { mutableStateOf(highlightSetting?.startsWith("island_notification_hub_options_") == true) }
    var showOtpPermissions by remember { mutableStateOf(false) }
    var lockedDisabled by remember {
        mutableStateOf(
            SettingsRepository(context).getIslandLockMode("notifications") == SettingsRepository.ISLAND_LOCK_UNLOCKED
        )
    }
    var concealed by remember {
        mutableStateOf(
            SettingsRepository(context).getBoolean(SettingsRepository.KEY_ISLAND_NOTIF_CONCEAL_LOCKED, false)
        )
    }
    // A notification can only peek as a line while Behavior's island-wide Line peek is on.
    val linePeekOn = viewModel.isIslandLineStageEnabled.value

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            IconToggleItem(
                iconRes = R.drawable.rounded_notifications_unread_24,
                title = stringResource(R.string.island_notif_show_title),
                isChecked = viewModel.isIslandShowNotifications.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandShowNotifications(checked)
                },
                modifier = Modifier.highlight("island_show_notifications", highlightSetting),
            )
        }

        com.sameerasw.essentials.ui.features.display.sheets.IslandVisibilityOptions(
            "notifications",
            onLockModeChanged = { lockedDisabled = it == SettingsRepository.ISLAND_LOCK_UNLOCKED },
        )

        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            IconToggleItem(
                iconRes = R.drawable.outline_circle_notifications_24,
                title = stringResource(R.string.island_notif_hub_title),
                description = stringResource(R.string.island_notif_hub_desc),
                isChecked = viewModel.isIslandNotifHub.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandNotifHub(checked)
                },
                onSettingsClick = { showHubSheet = true },
                modifier = Modifier.highlight("island_notif_hub", highlightSetting),
            )
        }

        IslandSettingsSection(R.string.island_notif_section_sources) {
            IconToggleItem(
                iconRes = R.drawable.rounded_filter_alt_24,
                title = stringResource(R.string.island_notif_filter_apps_title),
                isChecked = viewModel.isIslandNotifFilterApps.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandNotifFilterApps(checked)
                },
                modifier = Modifier.highlight("island_notif_filter_apps", highlightSetting),
            )

            AnimatedVisibility(
                visible = viewModel.isIslandNotifFilterApps.value,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                val includeLabel = stringResource(R.string.island_notif_filter_mode_include)
                val skipLabel = stringResource(R.string.island_notif_filter_mode_skip)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SegmentedPicker(
                        items = listOf(SettingsRepository.ISLAND_NOTIF_FILTER_MODE_INCLUDE, SettingsRepository.ISLAND_NOTIF_FILTER_MODE_SKIP),
                        selectedItem = viewModel.islandNotifFilterMode.value,
                        onItemSelected = { viewModel.setIslandNotifFilterMode(it) },
                        labelProvider = { if (it == SettingsRepository.ISLAND_NOTIF_FILTER_MODE_SKIP) skipLabel else includeLabel },
                        title = R.string.island_notif_filter_apps_title,
                        modifier = Modifier.fillMaxWidth().highlight("island_notif_filter_mode", highlightSetting),
                    )
                    IconToggleItem(
                        iconRes = R.drawable.rounded_apps_24,
                        title = stringResource(R.string.action_select_apps),
                        modifier = Modifier.highlight("action_select_apps", highlightSetting),
                        showToggle = false,
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            showFilterAppsSheet = true
                        },
                    )
                }
            }

            IconToggleItem(
                iconRes = R.drawable.rounded_notifications_off_24,
                title = stringResource(R.string.island_notif_skip_silent_title),
                description = stringResource(R.string.island_notif_skip_silent_desc),
                isChecked = viewModel.isIslandNotifSkipSilent.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandNotifSkipSilent(checked)
                },
                modifier = Modifier.highlight("island_notif_skip_silent", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_schedule_24,
                title = stringResource(R.string.island_notif_show_time_title),
                isChecked = viewModel.isIslandNotifShowTime.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandNotifShowTime(checked)
                },
                modifier = Modifier.highlight("island_notif_show_time", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_do_not_disturb_on_24,
                title = stringResource(R.string.island_notif_follow_dnd_title),
                description = stringResource(R.string.island_notif_follow_dnd_desc),
                isChecked = viewModel.isIslandNotifFollowDnd.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandNotifFollowDnd(checked)
                },
                modifier = Modifier.highlight("island_notif_follow_dnd", highlightSetting),
            )
        }

        AnimatedVisibility(
            visible = linePeekOn,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            IslandSettingsSection(R.string.island_notif_section_heads_up) {
                val peekStyle = viewModel.islandNotifPeekStyle.value
                AnimatedVisibility(
                    visible = peekStyle == SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_EXPANDED,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    IslandPrefToggle(
                        settingKey = SettingsRepository.KEY_ISLAND_NOTIF_PEEK_ON_LANDSCAPE,
                        iconRes = R.drawable.rounded_mobile_rotate_24,
                        title = stringResource(R.string.island_notif_peek_on_landscape_title),
                        modifier = Modifier.highlight("island_notif_peek_on_landscape", highlightSetting),
                    )
                }

                AnimatedVisibility(
                    visible = peekStyle != SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_EXPANDED,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    IconToggleItem(
                        iconRes = R.drawable.rounded_apps_24,
                        title = stringResource(R.string.island_notif_expand_apps_title),
                        showToggle = false,
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            showExpandAppsSheet = true
                        },
                        modifier = Modifier.highlight("island_notif_expand_apps", highlightSetting),
                    )
                }

                IconToggleItem(
                    iconRes = R.drawable.rounded_person_24,
                    title = stringResource(R.string.island_notif_skip_chat_pictures_title),
                    showToggle = false,
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        showSkipChatPicturesSheet = true
                    },
                    modifier = Modifier.whatsNewSetting("island_notif_skip_chat_pictures"),
                )
            }
        }

        IslandSettingsSection(R.string.island_notif_section_in_island) {
            IconToggleItem(
                iconRes = R.drawable.outline_circle_notifications_24,
                title = stringResource(R.string.island_notif_queue_title),
                description = stringResource(R.string.island_notif_queue_desc),
                isChecked = viewModel.isIslandNotifQueue.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandNotifQueue(checked)
                },
                enabled = !viewModel.isIslandNotifHub.value,
                modifier = Modifier.highlight("island_notif_queue", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_notifications_unread_24,
                title = stringResource(R.string.island_catch_up_title),
                description = stringResource(R.string.island_catch_up_desc),
                isChecked = viewModel.isIslandCatchUpEnabled.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandCatchUpEnabled(checked)
                },
                enabled = !viewModel.isIslandNotifHub.value,
                modifier = Modifier.highlight("island_catch_up", highlightSetting),
            )

            AnimatedVisibility(
                visible = viewModel.isIslandCatchUpEnabled.value,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                val infinityText = stringResource(R.string.island_timeout_infinity)
                ConfigSliderItem(
                    title = stringResource(R.string.island_catch_up_timeout_title),
                    value = catchUpStepIndex(viewModel.islandCatchUpTimeoutMs.longValue).toFloat(),
                    onValueChange = {
                        HapticUtil.performUIHaptic(view)
                        viewModel.setIslandCatchUpTimeoutMs(
                            CATCH_UP_STEPS_MS[it.toInt().coerceIn(CATCH_UP_STEPS_MS.indices)]
                        )
                    },
                    valueRange = 0f..CATCH_UP_STEPS_MS.lastIndex.toFloat(),
                    increment = 1f,
                    iconRes = R.drawable.rounded_timer_24,
                    valueFormatter = {
                        formatCatchUp(
                            CATCH_UP_STEPS_MS[it.toInt().coerceIn(CATCH_UP_STEPS_MS.indices)],
                            infinityText,
                        )
                    },
                    modifier = Modifier.highlight("island_catch_up_timeout", highlightSetting),
                )
            }
        }

        if (showOtpPermissions) {
            PermissionsBottomSheet(
                onDismissRequest = {
                    showOtpPermissions = false
                    viewModel.check(context)
                },
                featureTitle = stringResource(R.string.island_otp_section),
                permissions = PermissionUIHelper.getPermissionItems(listOf("SENSITIVE_NOTIFICATIONS"), context, viewModel),
            )
        }

        IslandSettingsSection(R.string.island_otp_section) {
            val otpEnabled = viewModel.isIslandOtpEnabled.value
            IconToggleItem(
                iconRes = R.drawable.rounded_vpn_key_24,
                title = stringResource(R.string.island_otp_enabled_title),
                isChecked = otpEnabled,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    if (checked && !viewModel.isSensitiveNotificationsGranted.value) {
                        showOtpPermissions = true
                    } else {
                        viewModel.setIslandOtpEnabled(checked)
                    }
                },
                modifier = Modifier.highlight("island_otp_enabled", highlightSetting),
            )
            AnimatedVisibility(
                visible = otpEnabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                IslandPrefToggle(
                    settingKey = SettingsRepository.KEY_ISLAND_OTP_TAP_TO_COPY,
                    iconRes = R.drawable.rounded_content_copy_24,
                    title = stringResource(R.string.island_otp_tap_to_copy_title),
                    defaultValue = true,
                    modifier = Modifier.highlight("island_otp_tap_to_copy", highlightSetting),
                )
            }
            AnimatedVisibility(
                visible = otpEnabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                IslandPrefToggle(
                    settingKey = SettingsRepository.KEY_ISLAND_OTP_DISMISS_AFTER_COPY,
                    iconRes = R.drawable.rounded_check_circle_24,
                    title = stringResource(R.string.island_otp_dismiss_after_copy_title),
                )
            }
            AnimatedVisibility(
                visible = otpEnabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                ConfigSliderItem(
                    title = stringResource(R.string.island_otp_timeout_title),
                    value = OTP_TIMEOUT_STEPS_MS.indexOfClosest(viewModel.islandOtpTimeoutMs.longValue).toFloat(),
                    onValueChange = {
                        HapticUtil.performUIHaptic(view)
                        viewModel.setIslandOtpTimeoutMs(OTP_TIMEOUT_STEPS_MS[it.toInt().coerceIn(OTP_TIMEOUT_STEPS_MS.indices)])
                    },
                    valueRange = 0f..OTP_TIMEOUT_STEPS_MS.lastIndex.toFloat(),
                    increment = 1f,
                    iconRes = R.drawable.rounded_timer_24,
                    valueFormatter = { formatCatchUp(OTP_TIMEOUT_STEPS_MS[it.toInt().coerceIn(OTP_TIMEOUT_STEPS_MS.indices)], "") },
                    modifier = Modifier.highlight("island_otp_timeout_title", highlightSetting),
                )
            }
            AnimatedVisibility(
                visible = otpEnabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                IslandPrefToggle(
                    settingKey = SettingsRepository.KEY_ISLAND_OTP_BYPASS_FILTER,
                    iconRes = R.drawable.rounded_filter_alt_24,
                    title = stringResource(R.string.island_otp_bypass_filter_title),
                    defaultValue = true,
                    modifier = Modifier.highlight("island_otp_bypass_filter", highlightSetting),
                )
            }
        }

        val showsWhileLocked = rememberIslandShowsWhileLocked()
        AnimatedVisibility(
            visible = showsWhileLocked && !lockedDisabled,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
        IslandSettingsSection(R.string.island_notif_section_lock_screen) {
            run {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    IslandPrefToggle(
                        settingKey = SettingsRepository.KEY_ISLAND_NOTIF_CONCEAL_LOCKED,
                        iconRes = R.drawable.rounded_visibility_off_24,
                        title = stringResource(R.string.island_notif_conceal_locked_title),
                        onChanged = { concealed = it },
                    )
                    AnimatedVisibility(
                        visible = concealed,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        IslandPrefToggle(
                            settingKey = SettingsRepository.KEY_ISLAND_NOTIF_CONCEAL_CHAT_PICTURES,
                            iconRes = R.drawable.rounded_person_24,
                            title = stringResource(R.string.island_notif_conceal_chat_pictures_title),
                        )
                    }
                }
            }
        }
        }
    }

    if (showHubSheet) {
        IslandNotificationHubOptionsBottomSheet(
            viewModel = viewModel,
            onDismissRequest = { showHubSheet = false },
        )
    }

    if (showExpandAppsSheet) {
        AppSelectionSheet(
            title = stringResource(R.string.island_notif_expand_apps_title),
            onDismissRequest = { showExpandAppsSheet = false },
            onLoadApps = { viewModel.loadIslandNotifExpandApps() },
            onSaveApps = { _, apps -> viewModel.saveIslandNotifExpandApps(apps) },
            onAppToggle = { _, pkg, enabled -> viewModel.updateIslandNotifExpandApp(pkg, enabled) },
            context = context,
        )
    }

    if (showSkipChatPicturesSheet) {
        AppSelectionSheet(
            title = stringResource(R.string.island_notif_skip_chat_pictures_title),
            onDismissRequest = { showSkipChatPicturesSheet = false },
            onLoadApps = { viewModel.loadIslandNotifSkipChatPictureApps() },
            onSaveApps = { _, apps -> viewModel.saveIslandNotifSkipChatPictureApps(apps) },
            onAppToggle = { _, pkg, enabled -> viewModel.updateIslandNotifSkipChatPictureApp(pkg, enabled) },
            context = context,
        )
    }

    if (showFilterAppsSheet) {
        AppSelectionSheet(
            title = stringResource(R.string.island_notif_filter_apps_title),
            onDismissRequest = { showFilterAppsSheet = false },
            onLoadApps = { viewModel.loadIslandNotifFilterApps() },
            onSaveApps = { _, apps -> viewModel.saveIslandNotifFilterApps(apps) },
            onAppToggle = { _, pkg, enabled -> viewModel.updateIslandNotifFilterApp(pkg, enabled) },
            categoryPicker = remember {
                AppCategoryPicker(
                    loadCategories = { viewModel.loadNotificationCategories(context, it) },
                    loadSelection = { viewModel.loadIslandNotifFilterCategories() },
                    onSelectionChange = { viewModel.saveIslandNotifFilterCategories(it) },
                )
            },
            context = context,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IslandMediaSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var showSkipAppsSheet by remember { mutableStateOf(false) }
    var showButtonsSheet by remember {
        mutableStateOf(
            highlightSetting == SettingsRepository.KEY_ISLAND_MEDIA_SHOW_PREVIOUS ||
                highlightSetting == SettingsRepository.KEY_ISLAND_MEDIA_SHOW_LIKE ||
                MediaButtonKind.entries.any { it.key == highlightSetting }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        com.sameerasw.essentials.ui.features.display.sheets.IslandVisibilityOptions("media")
        CopyLinkHost(modifier = Modifier.highlight("island_media_player_style", highlightSetting)) {
            Column(            verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TranslatableText(
                    stringResId = R.string.island_media_player_style_title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp),
                )
                com.sameerasw.essentials.ui.features.display.sheets.MediaPlayerStylePicker(
                    selected = viewModel.islandMediaPlayerStyle.value,
                    onSelect = viewModel::setIslandMediaPlayerStyle,
                )
            }
        }
        RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
            AnimatedVisibility(
                visible = viewModel.isIslandLineStageEnabled.value,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_music_note_24,
                    title = stringResource(R.string.island_media_peek_song_change_title),
                    isChecked = viewModel.isIslandMediaPeekSongChange.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandMediaPeekSongChange(checked)
                    },
                    modifier = Modifier.highlight("island_media_peek_song_change", highlightSetting),
                )
            }
            IconToggleItem(
                iconRes = R.drawable.rounded_pause_24,
                title = stringResource(R.string.island_media_keep_when_paused_title),
                isChecked = viewModel.isIslandMediaKeepWhenPaused.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandMediaKeepWhenPaused(checked)
                },
                modifier = Modifier.highlight("island_media_keep_when_paused", highlightSetting),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_palette_24,
                title = stringResource(R.string.island_media_use_art_color_title),
                isChecked = viewModel.isIslandMediaUseArtColor.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandMediaUseArtColor(checked)
                },
                modifier = Modifier.highlight("island_media_use_art_color", highlightSetting),
            )
        }
        if (viewModel.isIslandSecondaryBubble.value) {
            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_bubble_24,
                    title = stringResource(R.string.island_media_bubble_title),
                    isChecked = viewModel.isIslandMediaBubble.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandMediaBubble(checked)
                    },
                    modifier = Modifier.highlight("island_media_bubble", highlightSetting),
                )
                AnimatedVisibility(
                    visible = viewModel.isIslandMediaBubble.value,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        AnimatedVisibility(
                            visible = viewModel.isIslandExpandedBubbles.value,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            IconToggleItem(
                                iconRes = R.drawable.rounded_image_24,
                                title = stringResource(R.string.island_media_bubble_fill_art_title),
                                isChecked = viewModel.isIslandMediaBubbleFillArt.value,
                                onCheckedChange = { checked ->
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    viewModel.setIslandMediaBubbleFillArt(checked)
                                },
                                modifier = Modifier.highlight("island_media_bubble_fill_art", highlightSetting),
                            )
                        }
                    }
                }
            }
        }
        RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
            IconToggleItem(
                iconRes = R.drawable.rounded_push_pin_24,
                title = stringResource(R.string.island_media_keep_expanded_title),
                isChecked = viewModel.isIslandMediaKeepExpanded.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandMediaKeepExpanded(checked)
                },
                modifier = Modifier.highlight("island_media_keep_expanded", highlightSetting),
            )
        }
        RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
            IconToggleItem(
                iconRes = R.drawable.rounded_widgets_24,
                title = stringResource(R.string.island_media_buttons_title),
                showToggle = false,
                onClick = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    showButtonsSheet = true
                },
                modifier = Modifier.highlight("island_media_buttons_title", highlightSetting),
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_apps_24,
                title = stringResource(R.string.duo_media_skip_apps_title),
                showToggle = false,
                onClick = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    showSkipAppsSheet = true
                },
                modifier = Modifier.highlight("duo_media_skip_apps_title", highlightSetting),
            )
        }
    }

    if (showButtonsSheet) {
        IslandMediaButtonsBottomSheet(onDismissRequest = { showButtonsSheet = false })
    }

    if (showSkipAppsSheet) {
        AppSelectionSheet(
            title = stringResource(R.string.duo_media_skip_apps_title),
            onDismissRequest = { showSkipAppsSheet = false },
            onLoadApps = { viewModel.loadIslandMediaApps(it) },
            onSaveApps = { ctx, apps -> viewModel.saveIslandMediaApps(ctx, apps) },
            onAppToggle = { ctx, pkg, enabled -> viewModel.updateIslandMediaAppEnabled(ctx, pkg, enabled) },
            context = context,
        )
    }
}

@Composable
internal fun IslandSettingsSection(titleRes: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TranslatableText(
            stringResId = titleRes,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
        RoundedCardContainer(
            spacing = 2.dp,
            cornerRadius = 24.dp,
            content = content,
        )
    }
}

private val CATCH_UP_STEPS_MS =
    longArrayOf(5_000, 10_000, 15_000, 20_000, 30_000, 45_000, 60_000, 120_000, 180_000, 300_000, 600_000, 900_000, 0)

private val OTP_TIMEOUT_STEPS_MS = longArrayOf(15_000, 30_000, 60_000, 120_000, 180_000, 300_000)

private fun LongArray.indexOfClosest(ms: Long): Int = indices.minBy { kotlin.math.abs(this[it] - ms) }

private fun catchUpStepIndex(ms: Long): Int =
    if (ms <= 0L) CATCH_UP_STEPS_MS.lastIndex
    else CATCH_UP_STEPS_MS.indices.filter { CATCH_UP_STEPS_MS[it] > 0 }.minBy { kotlin.math.abs(CATCH_UP_STEPS_MS[it] - ms) }

private fun formatCatchUp(ms: Long, infinityText: String): String =
    when {
        ms <= 0L -> infinityText
        ms < 60_000 -> "${ms / 1000}s"
        else -> "${ms / 60_000}m"
    }
