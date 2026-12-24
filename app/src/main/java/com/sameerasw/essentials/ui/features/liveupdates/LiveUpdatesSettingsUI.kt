package com.sameerasw.essentials.ui.features.liveupdates

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.runtime.mutableIntStateOf
import com.sameerasw.essentials.ui.core.pickers.SegmentedPicker
import com.sameerasw.essentials.ui.features.display.sheets.StatusGlanceCalendarOptionsBottomSheet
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
import com.sameerasw.island.remote.OvercastLink
import com.sameerasw.island.remote.ProviderDiscovery
import com.sameerasw.island.remote.ProviderInfo
import com.sameerasw.island.remote.ProviderTrustStore
import com.sameerasw.island.ui.features.display.ProviderPairingFlow
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.island.data.IslandSettings
import com.sameerasw.essentials.liveupdates.LiveUpdatesNotifier
import com.sameerasw.essentials.liveupdates.LiveUpdatesPlugins
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.PermissionsBottomSheet
import com.sameerasw.island.ui.features.display.IslandPriorityActions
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
    var optionsFor by remember {
        mutableStateOf(
            when {
                highlightSetting?.startsWith("live_updates_media_options_") == true -> LiveUpdatesPlugins.MEDIA
                highlightSetting?.startsWith("live_updates_battery_options_") == true -> LiveUpdatesPlugins.BATTERY
                highlightSetting?.startsWith("live_updates_sound_mode_options_") == true -> LiveUpdatesPlugins.SOUND_MODE
                highlightSetting?.startsWith("live_updates_devices_options_") == true -> LiveUpdatesPlugins.DEVICES
                highlightSetting?.startsWith("live_updates_starlink_options_") == true -> LiveUpdatesPlugins.STARLINK
                highlightSetting?.startsWith("live_updates_calendar_options_") == true -> LiveUpdatesPlugins.CALENDAR
                else -> null
            },
        )
    }
    var pairing by remember { mutableStateOf<ProviderInfo?>(null) }
    var providerVersion by remember { mutableIntStateOf(0) }
    val weatherPaired = remember(providerVersion) { ProviderTrustStore(IslandSettings(context)).isVerified(context, OvercastLink.PACKAGE) }
    var marquee by remember { mutableStateOf(settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_MARQUEE, false)) }
    var temporarySeconds by remember { mutableIntStateOf(settings.getLiveUpdatesTemporarySeconds()) }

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
        providerVersion++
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

    pairing?.let { provider ->
        ProviderPairingFlow(
            provider = provider,
            onChanged = { providerVersion++ },
            onDismissRequest = { pairing = null },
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
                    modifier = Modifier.highlight("live_updates_promotion_blocked_title", highlightSetting),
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
                            isChecked = enabled[id] == true && missingPermissions(id, viewModel).isEmpty() &&
                                (id != LiveUpdatesPlugins.WEATHER || weatherPaired),
                            onCheckedChange = { checked ->
                                HapticUtil.performVirtualKeyHaptic(view)
                                val missing = missingPermissions(id, viewModel)
                                if (checked && missing.isNotEmpty()) {
                                    requestingPermissions = missing
                                }
                                if (checked && id == LiveUpdatesPlugins.WEATHER && !weatherPaired) {
                                    val provider = ProviderDiscovery.find(context, OvercastLink.PACKAGE)
                                    when {
                                        provider != null -> pairing = provider
                                        OvercastLink.isInstalled(context) -> OvercastLink.openApp(context)
                                        else -> OvercastLink.openInstallPage(context)
                                    }
                                }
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

        RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
            IconToggleItem(
                iconRes = R.drawable.rounded_compare_arrows_24,
                title = stringResource(R.string.live_updates_marquee_title),
                isChecked = marquee,
                onCheckedChange = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    marquee = it
                    settings.putBoolean(SettingsRepository.KEY_LIVE_UPDATES_MARQUEE, it)
                },
                modifier = Modifier.highlight(SettingsRepository.KEY_LIVE_UPDATES_MARQUEE, highlightSetting),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall)
                    .padding(top = 12.dp)
                    .highlight(SettingsRepository.KEY_LIVE_UPDATES_TEMPORARY_SECONDS, highlightSetting),
            ) {
                TranslatableText(
                    stringResId = R.string.live_updates_temporary_duration_title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                SegmentedPicker(
                    items = TEMPORARY_SECONDS,
                    selectedItem = temporarySeconds,
                    onItemSelected = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        temporarySeconds = it
                        settings.setLiveUpdatesTemporarySeconds(it)
                    },
                    labelProvider = { context.getString(R.string.live_updates_seconds, it) },
                    title = R.string.live_updates_temporary_duration_title,
                    modifier = Modifier.fillMaxWidth().highlight("live_updates_temporary_duration_title_picker", highlightSetting),
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }

    when (optionsFor) {
        LiveUpdatesPlugins.MEDIA -> LiveUpdatesMediaOptionsBottomSheet(onDismissRequest = { optionsFor = null })
        LiveUpdatesPlugins.BATTERY -> LiveUpdatesBatteryOptionsBottomSheet(onDismissRequest = { optionsFor = null })
        LiveUpdatesPlugins.SOUND_MODE -> LiveUpdatesSoundModeOptionsBottomSheet(onDismissRequest = { optionsFor = null })
        LiveUpdatesPlugins.DEVICES -> LiveUpdatesDevicesOptionsBottomSheet(onDismissRequest = { optionsFor = null })
        LiveUpdatesPlugins.STARLINK -> LiveUpdatesStarlinkOptionsBottomSheet(onDismissRequest = { optionsFor = null })
        LiveUpdatesPlugins.CALENDAR -> LiveUpdatesCalendarOptionsBottomSheet(
            onDismissRequest = { optionsFor = null },
            onOpenCalendars = { optionsFor = CALENDAR_SOURCES },
        )
        CALENDAR_SOURCES -> StatusGlanceCalendarOptionsBottomSheet(viewModel = viewModel, onDismissRequest = { optionsFor = null })
    }
}

private const val CALENDAR_SOURCES = "calendar_sources"

private val TEMPORARY_SECONDS = listOf(3, 5, 10, 15)

private val PLUGINS_WITH_OPTIONS = setOf(
    LiveUpdatesPlugins.SOUND_MODE,
    LiveUpdatesPlugins.MEDIA,
    LiveUpdatesPlugins.CALENDAR,
    LiveUpdatesPlugins.BATTERY,
    LiveUpdatesPlugins.DEVICES,
    LiveUpdatesPlugins.STARLINK,
)

private fun hasOptions(id: String): Boolean = id in PLUGINS_WITH_OPTIONS

private fun missingPermissions(id: String, viewModel: MainViewModel): List<String> = when (id) {
    LiveUpdatesPlugins.CALENDAR -> listOfNotNull("READ_CALENDAR".takeIf { !viewModel.isCalendarPermissionGranted.value })
    LiveUpdatesPlugins.DEVICES -> if (viewModel.isBluetoothPermissionGranted.value) emptyList() else listOf("BLUETOOTH_CONNECT", "BLUETOOTH_SCAN")
    else -> emptyList()
}
