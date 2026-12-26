package com.sameerasw.essentials.ui.features.display

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sameerasw.essentials.FeatureSettingsActivity
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.OwnAlert
import com.sameerasw.essentials.ui.core.pickers.NetworkTypePicker
import com.sameerasw.essentials.ui.core.sheets.HideStatusBarInfoBottomSheet
import com.sameerasw.essentials.ui.core.sheets.PermissionsBottomSheet
import com.sameerasw.essentials.ui.theme.EssentialsTheme
import com.sameerasw.essentials.utils.PermissionUIHelper
import com.sameerasw.essentials.utils.PermissionUtils
import com.sameerasw.essentials.utils.ShellUtils
import com.sameerasw.essentials.viewmodels.MainViewModel
import com.sameerasw.island.SettingsSlot
import com.sameerasw.island.ui.core.cards.IconToggleItem
import com.sameerasw.island.ui.core.containers.RoundedCardContainer
import com.sameerasw.island.ui.features.display.sheets.IslandPrefToggle
import com.sameerasw.island.ui.links.link
import com.sameerasw.island.ui.screens.IslandSettingsPage
import com.sameerasw.island.utils.HapticUtil
import com.sameerasw.island.viewmodels.IslandViewModel

private val LocalMainViewModel = compositionLocalOf<MainViewModel?> { null }

@Composable
fun IslandFeaturePage(featureId: String, viewModel: MainViewModel, highlightSetting: String?) {
    val context = LocalContext.current
    CompositionLocalProvider(LocalMainViewModel provides viewModel) {
        IslandSettingsPage(
            place = IslandSettingLinks.place(featureId),
            link = remember(featureId, highlightSetting) { IslandSettingLinks.path(featureId, highlightSetting) },
            onOpenPage = { context.startActivity(Intent(context, FeatureSettingsActivity::class.java).putExtra("feature", it)) },
        )
    }
}

// The rows that need something only Essentials has
@Composable
fun IslandExtraSettings(slot: SettingsSlot) {
    val viewModel = LocalMainViewModel.current ?: return
    when (slot) {
        SettingsSlot.BRIEF -> WifiName(viewModel)
        SettingsSlot.SLIDE -> SoundModeShizuku(viewModel)
        SettingsSlot.STATUS_BAR -> HideStatusBar(viewModel)
        SettingsSlot.DEVICES -> ManageBatteries()
        SettingsSlot.SIGNAL -> NetworkTypes()
        SettingsSlot.OTP -> OtpAccess(viewModel)
        SettingsSlot.DUO_BEHAVIOR -> DuoScreenOff(viewModel)
        SettingsSlot.NOTIFICATIONS -> OwnAlerts()
    }
}

@Composable
private fun NeededPermissions(viewModel: MainViewModel, title: Int, keys: List<String>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    EssentialsTheme {
        PermissionsBottomSheet(
            onDismissRequest = {
                onDismiss()
                viewModel.check(context)
            },
            featureTitle = stringResource(title),
            permissions = PermissionUIHelper.getPermissionItems(keys, context, viewModel),
        )
    }
}

@Composable
private fun WifiName(viewModel: MainViewModel) {
    val context = LocalContext.current
    val view = LocalView.current
    val settings = remember { SettingsRepository(context) }
    var shown by remember { mutableStateOf(settings.getBoolean(SettingsRepository.KEY_ISLAND_BRIEF_WIFI_NAME, false)) }
    var asking by remember { mutableStateOf(false) }
    if (asking) NeededPermissions(viewModel, R.string.island_brief_title, listOf("LOCATION", "BACKGROUND_LOCATION")) { asking = false }
    IconToggleItem(
        iconRes = R.drawable.rounded_android_wifi_3_bar_24,
        title = stringResource(R.string.island_brief_wifi_name_title),
        modifier = Modifier.link("brief_wifi_name"),
        isChecked = shown,
        onCheckedChange = { checked ->
            HapticUtil.performVirtualKeyHaptic(view)
            if (checked && !(PermissionUtils.hasLocationPermission(context) && PermissionUtils.hasBackgroundLocationPermission(context))) {
                asking = true
            } else {
                shown = checked
                settings.putBoolean(SettingsRepository.KEY_ISLAND_BRIEF_WIFI_NAME, checked)
            }
        },
    )
}

@Composable
private fun SoundModeShizuku(viewModel: MainViewModel) {
    if (viewModel<IslandViewModel>().islandSlideMode.value != "sound_mode") return
    var asking by remember { mutableStateOf(false) }
    if (asking) NeededPermissions(viewModel, R.string.duo_action_horizontal_slide_sound_mode, listOf("SHIZUKU")) { asking = false }
    IslandPrefToggle(
        settingKey = "sound_mode_use_shizuku",
        iconRes = R.drawable.rounded_adb_24,
        title = stringResource(R.string.sound_mode_use_shizuku_title),
        defaultValue = true,
        onChanged = { if (it && !viewModel.isShizukuPermissionGranted.value) asking = true },
    )
}

@Composable
private fun HideStatusBar(viewModel: MainViewModel) {
    val context = LocalContext.current
    val view = LocalView.current
    val root = ShellUtils.isRootEnabled(context)
    val allowed = if (root) viewModel.isRootPermissionGranted.value else viewModel.isShizukuPermissionGranted.value
    var asking by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf(false) }
    if (asking) NeededPermissions(viewModel, R.string.island_hide_status_bar_title, listOf(if (root) "ROOT" else "SHIZUKU")) { asking = false }
    if (info) EssentialsTheme { HideStatusBarInfoBottomSheet(onDismissRequest = { info = false }) }
    IconToggleItem(
        iconRes = R.drawable.rounded_visibility_off_24,
        title = stringResource(R.string.island_hide_status_bar_title),
        modifier = Modifier.link("hide_status_bar_insets"),
        onInfoClick = { info = true },
        isChecked = viewModel.isIslandHideStatusBarInsets.value && allowed,
        onCheckedChange = { checked ->
            HapticUtil.performVirtualKeyHaptic(view)
            if (checked && !allowed) asking = true else viewModel.setIslandHideStatusBarInsets(checked, context)
        },
    )
}

@Composable
private fun OwnAlerts() {
    RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
        OwnAlert.entries.forEach { alert ->
            IslandPrefToggle(
                settingKey = alert.settingKey,
                iconRes = alert.icon,
                title = stringResource(alert.title),
                defaultValue = true,
            )
        }
    }
}

@Composable
private fun ManageBatteries() {
    val context = LocalContext.current
    val view = LocalView.current
    RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
        IconToggleItem(
            iconRes = R.drawable.rounded_battery_charging_60_24,
            title = stringResource(R.string.island_devices_manage_in_batteries),
            showToggle = false,
            onClick = {
                HapticUtil.performVirtualKeyHaptic(view)
                context.startActivity(Intent(context, FeatureSettingsActivity::class.java).putExtra("feature", "Batteries"))
            },
        )
    }
}

@Composable
private fun NetworkTypes() {
    val context = LocalContext.current
    val view = LocalView.current
    val settings = remember { SettingsRepository(context) }
    var types by remember { mutableStateOf(settings.getIslandSignalNetworkTypes()) }
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED)
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
        if (!granted) {
            IconToggleItem(
                iconRes = R.drawable.rounded_android_cell_dual_4_bar_24,
                title = stringResource(R.string.permission_read_phone_state_title),
                showToggle = false,
                onClick = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    request.launch(Manifest.permission.READ_PHONE_STATE)
                },
            )
        }
        NetworkTypePicker(
            selectedTypes = types,
            onTypesSelected = {
                types = it
                settings.setIslandSignalNetworkTypes(it)
            },
        )
        IslandPrefToggle(
            settingKey = SettingsRepository.KEY_ISLAND_SIGNAL_SHOW_MODE,
            iconRes = R.drawable.rounded_signal_cellular_alt_24,
            title = stringResource(R.string.island_signal_show_mode_title),
            defaultValue = remember { settings.isIslandSignalShowModeEnabled() },
        )
    }
}

@Composable
private fun OtpAccess(viewModel: MainViewModel) {
    if (viewModel.isSensitiveNotificationsGranted.value) return
    val view = LocalView.current
    var asking by remember { mutableStateOf(false) }
    if (asking) NeededPermissions(viewModel, R.string.island_otp_section, listOf("SENSITIVE_NOTIFICATIONS")) { asking = false }
    IconToggleItem(
        iconRes = R.drawable.rounded_shield_24,
        title = stringResource(R.string.permission_grant_action),
        showToggle = false,
        onClick = {
            HapticUtil.performVirtualKeyHaptic(view)
            asking = true
        },
    )
}

@Composable
private fun DuoScreenOff(viewModel: MainViewModel) {
    val allowed = viewModel.isEnableUnsupportedFeatures.value
    val context = LocalContext.current
    val settings = remember { SettingsRepository(context) }
    var hides by remember { mutableStateOf(settings.isDuoHideWhenScreenOffEnabled()) }
    IslandPrefToggle(
        settingKey = SettingsRepository.KEY_DUO_HIDE_WHEN_SCREEN_OFF,
        iconRes = R.drawable.rounded_mobile_off_24,
        title = stringResource(R.string.duo_hide_when_screen_off_title),
        defaultValue = true,
        enabled = allowed,
        forceChecked = !allowed,
        onChanged = { hides = it },
    )
    IslandPrefToggle(
        settingKey = SettingsRepository.KEY_DUO_HIDE_WHEN_SCREEN_OFF_ONLY_IDLE,
        iconRes = R.drawable.rounded_nightlight_24,
        title = stringResource(R.string.duo_hide_when_screen_off_only_idle_title),
        enabled = allowed && hides,
    )
}
