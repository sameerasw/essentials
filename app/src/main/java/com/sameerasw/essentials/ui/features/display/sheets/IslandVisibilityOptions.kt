package com.sameerasw.essentials.ui.features.display.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.sameerasw.essentials.island.model.IslandChips
import com.sameerasw.essentials.island.model.IslandPriorityEntries
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenu
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenuItem
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.ui.modifiers.whatsNewSetting
import com.sameerasw.essentials.utils.HapticUtil

@Composable
fun IslandVisibilityOptions(
    entryId: String,
    modifier: Modifier = Modifier,
    showChip: Boolean = true,
    showBriefOnly: Boolean = true,
    lockTitleRes: Int = R.string.island_lock_mode_title,
    onLockModeChanged: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val settings = remember { SettingsRepository(context) }
    var lockMode by remember(entryId) { mutableStateOf(settings.getIslandLockMode(entryId)) }
    var launcherMode by remember(entryId) { mutableStateOf(settings.getIslandLauncherMode(entryId)) }
    var rotationMode by remember(entryId) { mutableStateOf(settings.getIslandRotationMode(entryId)) }
    var chip by remember(entryId) {
        mutableStateOf(settings.getIslandChipOverride(entryId) ?: (entryChipGroup(entryId) in IslandChips.items))
    }

    RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp, modifier = modifier) {
        IslandModeDropdownItem(
            iconRes = R.drawable.rounded_lock_24,
            title = stringResource(lockTitleRes),
            modifier = Modifier.highlight("island_visibility_${entryId}_lock").whatsNewSetting("island_lock_mode", "Island"),
            selected = lockMode,
            options =
                listOf(
                    SettingsRepository.ISLAND_LOCK_ALWAYS to stringResource(R.string.island_lock_mode_always),
                    SettingsRepository.ISLAND_LOCK_UNLOCKED to stringResource(R.string.island_device_state_unlocked),
                    SettingsRepository.ISLAND_LOCK_UNLOCKED_KEYGUARD to stringResource(R.string.island_lock_mode_unlocked_keyguard),
                    SettingsRepository.ISLAND_LOCK_LOCKED to stringResource(R.string.island_device_state_locked),
                ),
            onSelected = {
                lockMode = it
                settings.setIslandLockMode(entryId, it)
                onLockModeChanged?.invoke(it)
            },
        )
        IslandModeDropdownItem(
            iconRes = R.drawable.rounded_home_24,
            title = stringResource(R.string.island_launcher_mode_title),
            modifier = Modifier.highlight("island_visibility_${entryId}_launcher"),
            selected = launcherMode,
            options =
                listOf(
                    SettingsRepository.ISLAND_LAUNCHER_DEFAULT to stringResource(R.string.island_mode_default),
                    SettingsRepository.ISLAND_LAUNCHER_HIDE to stringResource(R.string.island_launcher_mode_hide),
                    SettingsRepository.ISLAND_LAUNCHER_ONLY to stringResource(R.string.island_launcher_mode_only),
                ),
            onSelected = {
                launcherMode = it
                settings.setIslandLauncherMode(entryId, it)
            },
        )
        IslandModeDropdownItem(
            iconRes = R.drawable.rounded_mobile_rotate_24,
            title = stringResource(R.string.island_rotation_mode_title),
            modifier = Modifier.highlight("island_visibility_${entryId}_rotation"),
            selected = rotationMode,
            options =
                listOf(
                    SettingsRepository.ISLAND_ROTATION_DEFAULT to stringResource(R.string.island_mode_default),
                    SettingsRepository.ISLAND_ROTATION_PORTRAIT to stringResource(R.string.island_rotation_mode_portrait),
                    SettingsRepository.ISLAND_ROTATION_LANDSCAPE to stringResource(R.string.island_rotation_mode_landscape),
                ),
            onSelected = {
                rotationMode = it
                settings.setIslandRotationMode(entryId, it)
            },
        )
        if (showBriefOnly) {
            var briefOnly by remember(entryId) { mutableStateOf(settings.isIslandBriefOnly(entryId)) }
            IconToggleItem(
                iconRes = R.drawable.rounded_calendar_today_24,
                title = stringResource(R.string.island_brief_only_title),
                isChecked = briefOnly,
                enabled = settings.isIslandBriefEnabled(),
                onCheckedChange = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    briefOnly = it
                    settings.setIslandBriefOnly(entryId, it)
                },
                modifier = Modifier.highlight("island_visibility_${entryId}_island_brief_only_title").whatsNewSetting("island_brief_only", "Island"),
            )
        }
        val bubbleSource = entryChipGroup(entryId)
        if (bubbleSource in IslandChips.bubbleable) {
            var bubbled by remember(entryId) { mutableStateOf(settings.isIslandShowInBubble(bubbleSource)) }
            IconToggleItem(
                iconRes = R.drawable.rounded_bubble_24,
                title = stringResource(R.string.island_show_in_bubble_title),
                isChecked = bubbled,
                enabled = settings.isIslandSecondaryBubbleEnabled(),
                onCheckedChange = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    bubbled = it
                    settings.setIslandShowInBubble(bubbleSource, it)
                },
                modifier = Modifier.highlight("island_visibility_${entryId}_island_show_in_bubble_title").whatsNewSetting("island_show_in_bubble", "Island"),
            )
        }
        if (showChip) {
            IconToggleItem(
                iconRes = R.drawable.rounded_palette_24,
                title = stringResource(R.string.island_time_chip_title),
                isChecked = chip,
                onCheckedChange = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    chip = it
                    settings.setIslandChip(entryId, it)
                },
                modifier = Modifier.highlight("island_visibility_${entryId}_island_time_chip_title"),
            )
        }
    }
}

@Composable
fun IslandEntryOptionsBottomSheet(
    entryId: String,
    onDismissRequest: () -> Unit,
    moreSettingsTitle: String? = null,
    onMoreSettings: (() -> Unit)? = null,
) {
    val view = LocalView.current
    EssentialsBottomSheet(onDismissRequest = onDismissRequest, scrollState = rememberScrollState()) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (entryId == "device_state") {
                RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                    IslandPrefToggle(
                        settingKey = SettingsRepository.KEY_ISLAND_DEVICE_STATE_KEEP_UNTIL_DISMISS,
                        iconRes = R.drawable.rounded_mobile_lock_portrait_24,
                        title = stringResource(R.string.island_device_state_keep_until_dismiss_title),
                        defaultValue = true,
                    )
                }
            }
            IslandVisibilityOptions(entryId = entryId)
            if (moreSettingsTitle != null && onMoreSettings != null) {
                RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                    IconToggleItem(
                        iconRes = R.drawable.rounded_settings_24,
                        title = moreSettingsTitle,
                        showToggle = false,
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            onMoreSettings()
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun IslandModeDropdownItem(
    iconRes: Int,
    title: String,
    selected: String,
    options: List<Pair<String, String>>,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    var expanded by remember { mutableStateOf(false) }
    IconToggleItem(
        iconRes = iconRes,
        title = title,
        modifier = modifier,
        showToggle = false,
        onClick = {
            HapticUtil.performVirtualKeyHaptic(view)
            expanded = true
        },
        trailingContent = {
            Box {
                Surface(
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        expanded = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Text(
                        text = options.firstOrNull { it.first == selected }?.second ?: options.first().second,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
                SegmentedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    options.forEach { (value, label) ->
                        SegmentedDropdownMenuItem(
                            text = { Text(text = label) },
                            onClick = {
                                expanded = false
                                HapticUtil.performVirtualKeyHaptic(view)
                                onSelected(value)
                            },
                        )
                    }
                }
            }
        },
    )
}

private fun entryChipGroup(entryId: String): String =
    when {
        entryId == "calls" -> "call"
        IslandPriorityEntries.isProvider(entryId) -> entryId
        else -> IslandPriorityEntries.all.firstOrNull { it.id == entryId }?.pluginIds?.firstOrNull() ?: entryId
    }
