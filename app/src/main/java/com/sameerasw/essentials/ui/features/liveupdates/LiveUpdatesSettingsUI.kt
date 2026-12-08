package com.sameerasw.essentials.ui.features.liveupdates

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.liveupdates.LiveUpdatesNotifier
import com.sameerasw.essentials.liveupdates.LiveUpdatesPlugins
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.PermissionsBottomSheet
import com.sameerasw.essentials.ui.features.display.IslandPriorityActions
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.PermissionUIHelper
import com.sameerasw.essentials.viewmodels.MainViewModel
import sh.calvin.reorderable.ReorderableColumn

@Composable
fun LiveUpdatesSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val settings = remember { SettingsRepository(context) }
    var requestingPermissions by remember { mutableStateOf<List<String>?>(null) }
    var promotionAllowed by remember { mutableStateOf(LiveUpdatesNotifier.canPostPromoted(context)) }
    var optionsFor by remember { mutableStateOf<String?>(null) }

    var reorderMode by remember { mutableStateOf(false) }
    var savedOrder by remember { mutableStateOf(LiveUpdatesPlugins.order(settings)) }
    var workingOrder by remember { mutableStateOf(savedOrder) }
    val enabled = remember {
        mutableStateMapOf<String, Boolean>().apply {
            LiveUpdatesPlugins.all.forEach { put(it.id, LiveUpdatesPlugins.isEnabled(settings, it.id)) }
        }
    }

    LifecycleResumeEffect(Unit) {
        promotionAllowed = LiveUpdatesNotifier.canPostPromoted(context)
        onPauseOrDispose {}
    }

    requestingPermissions?.let { keys ->
        PermissionsBottomSheet(
            onDismissRequest = {
                requestingPermissions = null
                viewModel.check(context)
            },
            featureTitle = R.string.island_live_updates_title,
            permissions = PermissionUIHelper.getPermissionItems(keys, context, viewModel),
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
            IconToggleItem(
                iconRes = R.drawable.rounded_downloading_24,
                title = stringResource(R.string.live_updates_enable_title),
                isChecked = viewModel.isLiveUpdatesEnabled.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    val missing = listOfNotNull(
                        "NOTIFICATION_LISTENER".takeIf { !viewModel.isNotificationListenerEnabled.value },
                        "POST_NOTIFICATIONS".takeIf { !viewModel.isPostNotificationsEnabled.value },
                    )
                    if (checked && missing.isNotEmpty()) {
                        requestingPermissions = missing
                    } else {
                        viewModel.setLiveUpdatesEnabled(checked)
                    }
                },
                modifier = Modifier.highlight(SettingsRepository.KEY_LIVE_UPDATES_ENABLED, highlightSetting),
            )
        }

        AnimatedVisibility(
            visible = viewModel.isLiveUpdatesEnabled.value && !promotionAllowed,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_open_in_new_24,
                    title = stringResource(R.string.live_updates_promotion_blocked_title),
                    showToggle = false,
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        try {
                            context.startActivity(LiveUpdatesNotifier.promotionSettingsIntent(context))
                        } catch (_: Exception) {
                        }
                    },
                )
            }
        }

        TranslatableText(
            stringResId = R.string.duo_section_what_to_show,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )

        RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
            ReorderableColumn(
                list = if (reorderMode) workingOrder else savedOrder,
                onSettle = { from, to -> workingOrder = workingOrder.toMutableList().apply { add(to, removeAt(from)) } },
                verticalArrangement = Arrangement.spacedBy(2.dp),
                onMove = { HapticUtil.performVirtualKeyHaptic(view) },
            ) { _, id, _ ->
                key(id) {
                    ReorderableItem {
                        val entry = LiveUpdatesPlugins.entry(id) ?: return@ReorderableItem
                        IconToggleItem(
                            dragHandle = if (reorderMode) {
                                {
                                    IconButton(
                                        modifier = Modifier.draggableHandle(),
                                        onClick = {},
                                    ) {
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
                            iconRes = entry.iconRes,
                            title = stringResource(entry.titleRes),
                            isChecked = enabled[id] == true,
                            onCheckedChange = { checked ->
                                HapticUtil.performVirtualKeyHaptic(view)
                                enabled[id] = checked
                                settings.setLiveUpdatesPluginEnabled(id, checked)
                            },
                            onSettingsClick = if (hasOptions(id)) {
                                { optionsFor = id }
                            } else {
                                null
                            },
                            modifier = Modifier.highlight(SettingsRepository.KEY_LIVE_UPDATES_PLUGIN_PREFIX + id, highlightSetting),
                        )
                    }
                }
            }
        }

        IslandPriorityActions(
            editing = reorderMode,
            onStart = {
                workingOrder = savedOrder
                reorderMode = true
            },
            onSave = {
                settings.setLiveUpdatesPriorityOrder(workingOrder.takeIf { it != LiveUpdatesPlugins.defaultOrder })
                savedOrder = workingOrder
                reorderMode = false
            },
            onReset = { workingOrder = LiveUpdatesPlugins.defaultOrder },
        )

        Spacer(modifier = Modifier.height(32.dp))
    }

    when (optionsFor) {
        LiveUpdatesPlugins.MEDIA -> LiveUpdatesMediaOptionsBottomSheet(onDismissRequest = { optionsFor = null })
        LiveUpdatesPlugins.BATTERY -> LiveUpdatesBatteryOptionsBottomSheet(onDismissRequest = { optionsFor = null })
    }
}

private fun hasOptions(id: String): Boolean = id == LiveUpdatesPlugins.MEDIA || id == LiveUpdatesPlugins.BATTERY
