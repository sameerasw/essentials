/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Application Activities
 * File: SettingsActivity.kt
 * Description: Activity component for SettingsActivity.kt.
 */

package com.sameerasw.essentials

import com.sameerasw.essentials.domain.genai.GenAIEvaluator
import com.sameerasw.essentials.ui.core.cards.FlavorPicker
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.DIYTabs
import com.sameerasw.essentials.domain.registry.AppSettingsRegistry
import com.sameerasw.essentials.domain.registry.WhatsNewRegistry
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.modifiers.CopyLinkHost
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.ui.modifiers.linkKey
import com.sameerasw.essentials.ui.modifiers.whatsNewSetting
import com.sameerasw.essentials.ui.navigation.AppRoutes
import com.sameerasw.essentials.BuildConfig
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.sameerasw.essentials.ui.components.rememberPullTitleHeaderState
import com.sameerasw.essentials.ui.components.PullTitleHeader
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.ui.activities.WallpaperStagingActivity
import com.sameerasw.essentials.ui.core.cards.ConfigPickerItem
import com.sameerasw.essentials.ui.core.sheets.ToolbarConfigBottomSheet
import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.app.ActivityCompat
import com.sameerasw.essentials.domain.registry.FeatureRegistry
import com.sameerasw.essentials.domain.registry.PermissionRegistry
import com.sameerasw.essentials.translation.TranslationManager
import com.sameerasw.essentials.translation.ui.TranslationSessionSheet
import com.sameerasw.essentials.ui.components.EssentialsFloatingToolbar
import com.sameerasw.essentials.ui.components.MadebySameeraswCard
import com.sameerasw.essentials.ui.components.dialogs.AboutSection
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenuItem
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.FeatureCard
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.pickers.PrivilegedModePicker
import com.sameerasw.essentials.ui.core.cards.PermissionCard
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.pickers.AppColorPicker
import com.sameerasw.essentials.ui.core.pickers.AppIconPicker
import com.sameerasw.essentials.ui.core.pickers.CrashReportingPicker
import com.sameerasw.essentials.ui.core.pickers.LanguagePicker
import com.sameerasw.essentials.ui.core.sheets.GitHubAuthSheet
import com.sameerasw.essentials.ui.core.sheets.ImportConfigConfirmationSheet
import com.sameerasw.essentials.ui.core.sheets.InstructionsBottomSheet
import com.sameerasw.essentials.ui.core.sheets.NotificationReportBottomSheet
import com.sameerasw.essentials.ui.core.sheets.PreReleaseConfirmationSheet
import com.sameerasw.essentials.ui.core.sheets.ShakeForHelp
import com.sameerasw.essentials.ui.core.sheets.UnsupportedFeaturesConfirmationSheet
import com.sameerasw.essentials.ui.core.sheets.UpdateBottomSheet
import androidx.compose.ui.geometry.Offset
import com.sameerasw.essentials.ui.modifiers.BlurDirection
import com.sameerasw.essentials.ui.modifiers.liquidRipple
import com.sameerasw.essentials.ui.modifiers.progressiveBlur
import com.sameerasw.essentials.ui.modifiers.scrollMotionBlur
import com.sameerasw.essentials.ui.state.MarqueeSpeed
import com.sameerasw.essentials.ui.theme.EssentialsTheme
import com.sameerasw.essentials.ui.theme.Shapes
import com.sameerasw.essentials.utils.PlayServices
import com.sameerasw.essentials.utils.DeviceUtils
import com.sameerasw.essentials.utils.AppResetHelper
import com.sameerasw.essentials.ui.features.consciousgate.HoldToContinueButton
import com.sameerasw.essentials.ui.core.pickers.SegmentedPicker
import com.sameerasw.essentials.utils.AppHapticMode
import com.sameerasw.essentials.ui.theme.UiDesign
import com.sameerasw.essentials.ui.theme.UiDesignState
import com.sameerasw.essentials.ui.state.AppTour
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.PermissionGrantUtil
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.rememberCoroutineScope
import com.sameerasw.essentials.utils.PermissionUtils
import com.sameerasw.essentials.utils.PermissionUIHelper
import com.sameerasw.essentials.ui.core.sheets.BugReportBottomSheet
import com.sameerasw.essentials.viewmodels.GitHubAuthViewModel
import com.sameerasw.essentials.viewmodels.MainViewModel
import rikka.shizuku.Shizuku
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun Modifier.settingRow(
    key: String,
    current: String?,
): Modifier =
    linkKey(key, AppSettingsRegistry.FEATURE_KEY)
        .whatsNewSetting(key, WhatsNewRegistry.SETTINGS)
        .linkKey(key).highlight(current == key)

private fun permissionKey(
    context: android.content.Context,
    title: Any,
): String =
    AppSettingsRegistry.PERMISSION_PREFIX +
        when (title) {
            is Int -> context.resources.getResourceEntryName(title)
            else -> title.toString().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
        }

class SettingsActivity : android.app.Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppRoutes.redirectToMain(this)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(
    viewModel: MainViewModel,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    expandPermissionsInitial: Boolean = false,
    onAppIconSelectedWithPosition: ((com.sameerasw.essentials.domain.model.AppIcon, Offset) -> Unit)? = null,
    onAvatarLongClickWithPosition: ((Offset) -> Unit)? = null,
    onRippleToggleEnabledWithPosition: ((Offset) -> Unit)? = null,
    onAppColorSelectedWithPosition: ((Offset) -> Unit)? = null,
    tabNameInToolbar: Boolean = false,
    highlightSetting: String? = null,
) {
    val isAccessibilityEnabled by viewModel.isAccessibilityEnabled
    val isWriteSecureSettingsEnabled by viewModel.isWriteSecureSettingsEnabled
    val isPostNotificationsEnabled by viewModel.isPostNotificationsEnabled
    val isReadPhoneStateEnabled by viewModel.isReadPhoneStateEnabled
    val isShizukuPermissionGranted by viewModel.isShizukuPermissionGranted
    val isShizukuAvailable by viewModel.isShizukuAvailable
    val isOverlayPermissionGranted by viewModel.isOverlayPermissionGranted
    val isNotificationListenerEnabled by viewModel.isNotificationListenerEnabled
    val isDefaultBrowserSet by viewModel.isDefaultBrowserSet
    val isWriteSettingsEnabled by viewModel.isWriteSettingsEnabled
    val isNotificationPolicyAccessGranted by viewModel.isNotificationPolicyAccessGranted
    val isLocationPermissionGranted by viewModel.isLocationPermissionGranted
    val isBackgroundLocationPermissionGranted by viewModel.isBackgroundLocationPermissionGranted
    val isDeviceAdminEnabled by viewModel.isDeviceAdminEnabled
    val isCalendarPermissionGranted by viewModel.isCalendarPermissionGranted
    val isBubblePermissionGranted by viewModel.isBubblePermissionGranted
    val isUsageStatsPermissionGranted by viewModel.isUsageStatsPermissionGranted
    val isStoragePermissionGranted by viewModel.isStoragePermissionGranted
    val context = LocalContext.current
    val hapticMode by HapticUtil.hapticMode
    var isPermissionsExpanded by remember { mutableStateOf(expandPermissionsInitial) }
    LaunchedEffect(highlightSetting) {
        if (highlightSetting == AppSettingsRegistry.PERMISSIONS || highlightSetting?.startsWith(AppSettingsRegistry.PERMISSION_PREFIX) == true) isPermissionsExpanded = true
    }
    var showUpdateSheet by remember { mutableStateOf(false) }
    val updateInfo by viewModel.updateInfo
    val isUpdateAvailable by viewModel.isUpdateAvailable
    val isAutoUpdateEnabled by viewModel.isAutoUpdateEnabled
    val isGenAIAutomationEnabled by viewModel.isGenAIAutomationEnabled
    var isGenAISupported by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        isGenAISupported =
            com.sameerasw.essentials.domain.genai.GenAIAutomationService
                .isSupported()
    }

    val isUpdateNotificationEnabled by viewModel.isUpdateNotificationEnabled
    val isPreReleaseCheckEnabled by viewModel.isPreReleaseCheckEnabled
    val isRootEnabled by viewModel.isRootEnabled
    val isRootPermissionGranted by viewModel.isRootPermissionGranted
    val isDeveloperModeEnabled by viewModel.isDeveloperModeEnabled
    val grantScope = rememberCoroutineScope()
    var showInstructionsSheet by remember { mutableStateOf(highlightSetting?.startsWith("guide_") == true) }
    var showShizukuHelpBottomSheet by remember { mutableStateOf(false) }
    var showHiddenDebuggingHelpSheet by remember { mutableStateOf(false) }
    var showResetAllInfo by remember { mutableStateOf(false) }
    var showNotificationReport by remember { mutableStateOf(false) }
    if (showNotificationReport) {
        NotificationReportBottomSheet(onDismissRequest = { showNotificationReport = false })
    }
    var isDeviceAdminActive by remember { mutableStateOf(PermissionUtils.isDeviceAdminActive(context)) }
    LifecycleResumeEffect(Unit) {
        isDeviceAdminActive = PermissionUtils.isDeviceAdminActive(context)
        onPauseOrDispose {}
    }
    var showUnsupportedFeaturesSheet by remember { mutableStateOf(false) }
    var showToolbarConfigSheet by remember { mutableStateOf(false) }

    if (showToolbarConfigSheet) {
        ToolbarConfigBottomSheet(
            viewModel = viewModel,
            onDismissRequest = { showToolbarConfigSheet = false },
        )
    }
    var showPreReleaseConfirmSheet by remember { mutableStateOf(false) }
    var pendingPreReleaseState by remember { mutableStateOf(false) }
    var showImportConfirmSheet by remember { mutableStateOf(false) }
    var showImportBackupPicker by remember { mutableStateOf(false) }
    var selectedImportUri by remember { mutableStateOf<Uri?>(null) }

    var showTranslationSessionSheet by remember { mutableStateOf(false) }
    var showLanguagePickerSheet by remember { mutableStateOf(false) }
    var showGitHubAuthSheet by remember { mutableStateOf(false) }
    var showTranslationWarningDialog by remember { mutableStateOf(false) }
    val gitHubAuthViewModel: GitHubAuthViewModel =
        androidx.lifecycle.viewmodel.compose
            .viewModel()
    val settingsRepo =
        remember {
            com.sameerasw.essentials.data.repository
                .SettingsRepository(context)
        }
    var currentUser by remember { mutableStateOf(settingsRepo.getGitHubUser()) }

    val isTranslationModeActive by TranslationManager.isTranslationModeEnabled
    val sessionEditsCount = TranslationManager.session.edits.size

    var openTranslationPRs by remember {
        mutableStateOf<List<com.sameerasw.essentials.domain.model.github.GitHubPullRequest>>(
            emptyList(),
        )
    }
    val gitHubRepo =
        remember {
            com.sameerasw.essentials.data.repository
                .GitHubRepository()
        }

    androidx.compose.runtime.LaunchedEffect(isTranslationModeActive, currentUser) {
        val user = currentUser
        if (isTranslationModeActive && user != null) {
            val userToken = settingsRepo.getGitHubToken()
            val prs =
                gitHubRepo.getOpenTranslationPRs(
                    owner = "sameerasw",
                    repo = "essentials",
                    author = user.login,
                    token = userToken,
                )
            openTranslationPRs = prs
        } else {
            openTranslationPRs = emptyList()
        }
    }

    val onImportConfig: (Boolean) -> Unit = { keepPrefs ->
        selectedImportUri?.let { uri ->
            try {
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    if (viewModel.importConfigs(context, inputStream, keepPrefs)) {
                        val pendingTiles = viewModel.pendingQsTiles.value.size
                        val message =
                            if (pendingTiles > 0) {
                                context.resources.getQuantityString(R.plurals.settings_config_imported_tiles, pendingTiles, pendingTiles)
                            } else {
                                context.getString(R.string.settings_config_imported)
                            }
                        Toast.makeText(context, message, if (pendingTiles > 0) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
                    } else {
                        Toast
                            .makeText(context, context.getString(R.string.settings_config_import_failed), Toast.LENGTH_SHORT)
                            .show()
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(context, context.getString(R.string.settings_config_import_failed), Toast.LENGTH_SHORT).show()
                e.printStackTrace()
            } finally {
                selectedImportUri = null
                showImportConfirmSheet = false
            }
        }
    }

    val exportScope = rememberCoroutineScope()
    val exportLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/json"),
        ) { uri ->
            uri?.let {
                exportScope.launch {
                    try {
                        val exported =
                            withContext(Dispatchers.IO) {
                                context.contentResolver.openOutputStream(it)?.use { outputStream ->
                                    viewModel.exportConfigs(context, outputStream)
                                }
                            }
                        if (exported != null) {
                            Toast
                                .makeText(context, context.getString(R.string.settings_config_exported), Toast.LENGTH_SHORT)
                                .show()
                        }
                    } catch (e: Exception) {
                        Toast.makeText(context, context.getString(R.string.settings_config_export_failed), Toast.LENGTH_SHORT).show()
                        e.printStackTrace()
                    }
                }
            }
        }

    val importLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri ->
            uri?.let {
                selectedImportUri = it
                showImportConfirmSheet = true
            }
        }

    val isSwitchMissing = viewModel.isFlavorSwitchMissing
    LaunchedEffect(isSwitchMissing) {
        if (isSwitchMissing) showUpdateSheet = false
    }

    if (showUpdateSheet) {
        UpdateBottomSheet(
            updateInfo = updateInfo,
            isChecking = viewModel.isCheckingUpdate.value,
            onDismissRequest = { showUpdateSheet = false },
        )
    }

    if (showInstructionsSheet) {
        InstructionsBottomSheet(
            onDismissRequest = { showInstructionsSheet = false },
            highlightSetting = highlightSetting,
        )
    }

    if (showUnsupportedFeaturesSheet) {
        UnsupportedFeaturesConfirmationSheet(
            onDismissRequest = { showUnsupportedFeaturesSheet = false },
            onConfirm = {
                val activity = context as? androidx.fragment.app.FragmentActivity
                val canAuthenticate =
                    androidx.biometric.BiometricManager
                        .from(context)
                        .canAuthenticate(com.sameerasw.essentials.utils.BiometricHelper.allowedAuthenticators(context)) ==
                        androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS
                if (activity == null || !canAuthenticate) {
                    showUnsupportedFeaturesSheet = false
                    viewModel.setEnableUnsupportedFeatures(true, context)
                } else {
                    com.sameerasw.essentials.utils.BiometricHelper.showBiometricPrompt(
                        activity = activity,
                        title = context.getString(R.string.unsupported_auth_title),
                        subtitle = context.getString(R.string.unsupported_auth_subtitle),
                        onSuccess = {
                            showUnsupportedFeaturesSheet = false
                            viewModel.setEnableUnsupportedFeatures(true, context)
                        },
                    )
                }
            },
            featureTitleResIds = FeatureRegistry.getUnsupportedFeatures(context).map { it.title },
        )
    }

    if (showPreReleaseConfirmSheet) {
        PreReleaseConfirmationSheet(
            isEnabling = pendingPreReleaseState,
            onDismissRequest = { showPreReleaseConfirmSheet = false },
            onConfirmRestart = {
                showPreReleaseConfirmSheet = false
                viewModel.setPreReleaseCheckEnabled(pendingPreReleaseState, context)
                val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                if (intent != null) {
                    context.startActivity(intent)
                    Runtime.getRuntime().exit(0)
                }
            },
        )
    }

    if (showImportBackupPicker) {
        com.sameerasw.essentials.ui.features.system.ImportBackupPickerSheet(
            onDismissRequest = { showImportBackupPicker = false },
            onBackupSelected = {
                showImportBackupPicker = false
                selectedImportUri = it
                showImportConfirmSheet = true
            },
            onPickCustom = {
                showImportBackupPicker = false
                importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
            },
        )
    }

    if (showImportConfirmSheet) {
        ImportConfigConfirmationSheet(
            onDismissRequest = {
                showImportConfirmSheet = false
                selectedImportUri = null
            },
            onConfirmOverride = {
                onImportConfig(false)
            },
            onConfirmMerge = {
                onImportConfig(true)
            },
        )
    }

    ShakeForHelp(viewModel = viewModel)

    if (showResetAllInfo) {
        com.sameerasw.essentials.ui.core.sheets.ResetAllInfoBottomSheet(
            onDismissRequest = { showResetAllInfo = false },
        )
    }

    if (showHiddenDebuggingHelpSheet) {
        com.sameerasw.essentials.ui.core.sheets.HiddenDebuggingHelpBottomSheet(
            onDismissRequest = { showHiddenDebuggingHelpSheet = false },
            onAutoDetected = { viewModel.setHiddenDebuggingSupport(true) },
        )
    }

    if (showShizukuHelpBottomSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showShizukuHelpBottomSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TranslatableText(
                    stringResId = R.string.shizuku_auth_token_title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TranslatableText(
                    stringResId = R.string.shizuku_auth_token_help,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { showShizukuHelpBottomSheet = false },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TranslatableText(R.string.action_got_it)
                }
            }
        }
    }

    val sentryMode by viewModel.sentryReportMode
    val isMotionBlurEnabled by viewModel.isMotionBlurEnabled
    val scrollState = rememberScrollState()
    val appVersion = remember { "v${BuildConfig.VERSION_NAME}" }
    val headerState = rememberPullTitleHeaderState()
    var permissionsSectionY by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(expandPermissionsInitial, permissionsSectionY) {
        if (expandPermissionsInitial && permissionsSectionY != null) {
            scrollState.animateScrollTo(permissionsSectionY!!.toInt())
        }
    }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .nestedScroll(headerState.nestedScrollConnection)
                .scrollMotionBlur(scrollState, enabled = isMotionBlurEnabled)
                .verticalScroll(scrollState)
                .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        val view = LocalView.current

        PullTitleHeader(
            title = if (tabNameInToolbar) appVersion else stringResource(R.string.label_settings),
            caption = if (tabNameInToolbar) null else appVersion,
            state = headerState,
            tab = DIYTabs.SETTINGS,
        )

        // Help & Guides
        RoundedCardContainer {
            IconToggleItem(
                iconRes = R.drawable.rounded_help_24,
                title = stringResource(R.string.label_help_guide),
                modifier = Modifier.settingRow(AppSettingsRegistry.HELP_GUIDE, highlightSetting),
                showToggle = false,
                onClick = {
                    showInstructionsSheet = true
                },
            )
        }

        // Updates 
        TranslatableText(
            stringResId = R.string.label_updates,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        RoundedCardContainer {
            IconToggleItem(
                iconRes = R.drawable.rounded_mobile_check_24,
                title = stringResource(R.string.label_auto_check_updates),
                modifier = Modifier.settingRow(AppSettingsRegistry.AUTO_CHECK_UPDATES, highlightSetting),
                description = stringResource(R.string.desc_auto_check_updates),
                isChecked = isAutoUpdateEnabled,
                onCheckedChange = { viewModel.setAutoUpdateEnabled(it, context) },
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_experiment_24,
                title = context.getString(R.string.check_pre_releases_label),
                modifier = Modifier.settingRow(AppSettingsRegistry.PRE_RELEASES, highlightSetting),
                description = context.getString(R.string.check_pre_releases_desc),
                isChecked = isPreReleaseCheckEnabled,
                onCheckedChange = { targetState ->
                    pendingPreReleaseState = targetState
                    showPreReleaseConfirmSheet = true
                },
            )
            IconToggleItem(
                iconRes = R.drawable.rounded_notifications_unread_24,
                title = stringResource(R.string.label_notify_new_updates),
                modifier = Modifier.settingRow(AppSettingsRegistry.UPDATE_NOTIFICATIONS, highlightSetting),
                isChecked = isUpdateNotificationEnabled,
                onCheckedChange = { viewModel.setUpdateNotificationEnabled(it, context) },
            )

            FlavorPicker(
                viewModel = viewModel,
                onSwitch = { showUpdateSheet = true },
                modifier = Modifier.settingRow(AppSettingsRegistry.FLAVOR, highlightSetting),
            )

            CopyLinkHost(modifier = Modifier.settingRow(AppSettingsRegistry.CHECK_FOR_UPDATES, highlightSetting)) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.surfaceBright,
                                shape = MaterialTheme.shapes.extraSmall,
                            ).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val buttonText =
                        if (isUpdateAvailable && !updateInfo?.versionName.isNullOrEmpty()) {
                            stringResource(
                                R.string.action_update_to_version,
                                updateInfo?.versionName ?: "",
                            )
                        } else {
                            stringResource(R.string.action_check_for_updates)
                        }

                    val buttonIconRes = R.drawable.rounded_mobile_arrow_down_24

                    Button(
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.checkForUpdates(context, manual = true)
                            showUpdateSheet = true
                        },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .padding(horizontal = 4.dp),
                        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 16.dp),
                    ) {
                        Icon(
                            painter = painterResource(id = buttonIconRes),
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = buttonText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Customizations 
        TranslatableText(
            stringResId = R.string.settings_section_customizations,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        RoundedCardContainer {
            val selectedAppIcon by viewModel.selectedAppIcon
            AppIconPicker(
                selectedIcon = selectedAppIcon,
                onIconSelected = { viewModel.setAppIcon(it, context) },
                onIconSelectedWithPosition = onAppIconSelectedWithPosition,
                modifier = Modifier.settingRow(AppSettingsRegistry.APP_ICON, highlightSetting),
            )

            val appColorSeed by viewModel.appColorSeed
            val appColorStyle by viewModel.appColorStyle
            val appColorVariant by viewModel.appColorVariant
            AppColorPicker(
                selectedSeed = appColorSeed,
                selectedStyle = appColorStyle,
                selectedVariant = appColorVariant,
                onVariantSelected = { viewModel.setAppColorVariant(it) },
                onSelected = { seed, style -> viewModel.setAppColor(seed, style) },
                onSelectedWithPosition = onAppColorSelectedWithPosition,
                modifier = Modifier.settingRow(AppSettingsRegistry.APP_COLOR, highlightSetting),
            )

            val uiDesignLabels = mapOf(
                UiDesign.AUTO to stringResource(R.string.label_auto),
                UiDesign.EXPRESSIVE to stringResource(R.string.ui_design_expressive),
                UiDesign.ONE_UI to stringResource(R.string.ui_design_one_ui),
            )
            ConfigPickerItem(
                title = stringResource(R.string.label_ui_design),
                iconRes = R.drawable.rounded_styler_24,
                selectedValue = uiDesignLabels.getValue(UiDesignState.selected),
                infoText = stringResource(R.string.ui_design_experimental_info),
                modifier = Modifier.settingRow(AppSettingsRegistry.UI_DESIGN, highlightSetting),
            ) {
                UiDesign.entries.forEach { design ->
                    SegmentedDropdownMenuItem(
                        text = { Text(uiDesignLabels.getValue(design)) },
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            UiDesignState.save(context, design)
                        },
                    )
                }
            }

            IconToggleItem(
                iconRes = R.drawable.rounded_format_size_24,
                title = stringResource(R.string.setting_use_system_font_title),
                isChecked = viewModel.useSystemFont.value,
                onCheckedChange = { viewModel.setUseSystemFont(it) },
                modifier = Modifier.settingRow(AppSettingsRegistry.SYSTEM_FONT, highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_invert_colors_24,
                title = stringResource(R.string.setting_pitch_black_theme_title),
                modifier = Modifier.settingRow(AppSettingsRegistry.PITCH_BLACK_THEME, highlightSetting),
                isChecked = viewModel.isPitchBlackThemeEnabled.value,
                onCheckedChange = { viewModel.setPitchBlackThemeEnabled(it, context) },
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_bottom_navigation_24,
                title = stringResource(R.string.label_toolbar),
                showToggle = false,
                onClick = {
                    showToolbarConfigSheet = true
                },
                modifier = Modifier.settingRow(AppSettingsRegistry.TOOLBAR, highlightSetting),
            )

            val isBlurProblematic = remember { DeviceUtils.isBlurProblematicDevice() }

            IconToggleItem(
                iconRes = R.drawable.rounded_blur_on_24,
                title = stringResource(R.string.label_use_blur),
                modifier = Modifier.settingRow(AppSettingsRegistry.BLUR, highlightSetting),
                description =
                    if (isBlurProblematic) {
                        stringResource(R.string.msg_blur_compatibility_error)
                    } else {
                        null
                    },
                isChecked = viewModel.isBlurSettingEnabled.value,
                onCheckedChange = { viewModel.setBlurEnabled(it, context) },
                enabled = !isBlurProblematic,
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_blur_linear_24,
                title = stringResource(R.string.label_ripple_animation),
                modifier = Modifier.settingRow(AppSettingsRegistry.RIPPLE_ANIMATION, highlightSetting),
                isChecked = viewModel.isRippleSettingEnabled.value,
                onCheckedChange = { viewModel.setRippleEnabled(it, context) },
                onCheckedChangeWithPosition = { isChecked, pos ->
                    if (isChecked) {
                        onRippleToggleEnabledWithPosition?.invoke(pos)
                    }
                },
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_settings_motion_mode_24,
                title = stringResource(R.string.label_motion_blur),
                modifier = Modifier.settingRow(AppSettingsRegistry.MOTION_BLUR, highlightSetting),
                isChecked = viewModel.isMotionBlurSettingEnabled.value,
                onCheckedChange = { viewModel.setMotionBlurEnabled(it, context) },
            )

            if (viewModel.isMotionBlurSettingEnabled.value) {
                ConfigSliderItem(
                    iconRes = R.drawable.rounded_settings_motion_mode_24,
                    title = stringResource(R.string.label_motion_blur_amount),
                    modifier = Modifier.settingRow(AppSettingsRegistry.MOTION_BLUR_AMOUNT, highlightSetting),
                    value = viewModel.motionBlurScale.floatValue,
                    onValueChange = { viewModel.setMotionBlurScale(it, context) },
                    valueRange = 0.5f..2.5f,
                    increment = 0.1f,
                    showValue = false,
                )
            }

            ConfigSliderItem(
                iconRes = R.drawable.rounded_speed_24,
                title = stringResource(R.string.label_marquee_speed),
                modifier = Modifier.settingRow(AppSettingsRegistry.MARQUEE_SPEED, highlightSetting),
                value = MarqueeSpeed.multiplier,
                onValueChange = { viewModel.setMarqueeSpeed(it) },
                valueRange = MarqueeSpeed.RANGE,
                steps = 10,
                increment = 0.25f,
                valueFormatter = { "%.2fx".format(it) },
            )

            if (remember { com.sameerasw.essentials.ui.components.SeasonalEffects.current() != null }) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_snowflake_24,
                    modifier = Modifier.settingRow(AppSettingsRegistry.SEASONAL_EFFECTS, highlightSetting),
                    title = stringResource(R.string.label_seasonal_effects),
                    isChecked = viewModel.isSeasonalEffectsEnabled.value,
                    onCheckedChange = { viewModel.setSeasonalEffectsEnabled(it) },
                )
            }

            val hapticModeLabels = mapOf(
                AppHapticMode.DISABLED to stringResource(R.string.haptic_mode_disabled),
                AppHapticMode.ENABLED to stringResource(R.string.haptic_mode_enabled),
                AppHapticMode.STRONGER to stringResource(R.string.haptic_mode_stronger),
            )
            CopyLinkHost(modifier = Modifier.settingRow(AppSettingsRegistry.HAPTICS, highlightSetting).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall).padding(top = 12.dp)) {
                Column() {
                    TranslatableText(
                        stringResId = R.string.label_haptics_title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    SegmentedPicker(
                        items = AppHapticMode.entries,
                        selectedItem = hapticMode,
                        onItemSelected = { HapticUtil.saveHapticMode(context, it) },
                        labelProvider = { hapticModeLabels.getValue(it) },
                        modifier = Modifier.fillMaxWidth(),
                        title = stringResource(R.string.label_haptic_feedback),
                    )
                }
            }

            val appLanguage by viewModel.appLanguage
            LanguagePicker(
                selectedLanguageCode = appLanguage,
                onLanguageSelected = { viewModel.setAppLanguage(it) },
                modifier = Modifier.settingRow(AppSettingsRegistry.LANGUAGE, highlightSetting),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Permissions 
        TranslatableText(
            stringResId = R.string.settings_section_permissions,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        RoundedCardContainer {
            CopyLinkHost(modifier = Modifier.settingRow(AppSettingsRegistry.PERMISSIONS, highlightSetting).fillMaxWidth().height(72.dp).background(
                            color = MaterialTheme.colorScheme.surfaceBright,
                            shape = Shapes.extraSmall,
                        ).onGloballyPositioned { coordinates ->
                            permissionsSectionY = coordinates.positionInParent().y
                        }.clickable { isPermissionsExpanded = !isPermissionsExpanded }.padding(horizontal = 16.dp)) {
                Row(                verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.rounded_shield_24),
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        TranslatableText(
                            stringResId = R.string.settings_permissions_all,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Icon(
                        painter =
                            painterResource(
                                id = if (isPermissionsExpanded) R.drawable.rounded_keyboard_arrow_up_24 else R.drawable.rounded_keyboard_arrow_down_24,
                            ),
                        contentDescription = stringResource(if (isPermissionsExpanded) R.string.action_collapse else R.string.action_expand),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            AnimatedVisibility(
                visible = isPermissionsExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                val permissionItems =
                    remember(
                        isAccessibilityEnabled,
                        isWriteSecureSettingsEnabled,
                        isRootEnabled,
                        isRootPermissionGranted,
                        isShizukuPermissionGranted,
                        isShizukuAvailable,
                        isReadPhoneStateEnabled,
                        isPostNotificationsEnabled,
                        isOverlayPermissionGranted,
                        isNotificationListenerEnabled,
                        isWriteSettingsEnabled,
                        isNotificationPolicyAccessGranted,
                        isDefaultBrowserSet,
                        isUsageStatsPermissionGranted,
                        isLocationPermissionGranted,
                        isBackgroundLocationPermissionGranted,
                        isDeviceAdminEnabled,
                        isCalendarPermissionGranted,
                        isBubblePermissionGranted,
                        isStoragePermissionGranted,
                    ) {
                        PermissionUIHelper.getAllPermissionItems(context, viewModel, context as? ComponentActivity)
                    }

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    permissionItems.forEach { item ->
                        PermissionCard(
                            modifier = Modifier.settingRow(permissionKey(context, item.title), highlightSetting),
                            iconRes = item.iconRes,
                            title = item.title,
                            dependentFeatures = item.dependentFeatures,
                            actionLabel = item.actionLabel ?: R.string.perm_action_grant,
                            isGranted = item.isGranted,
                            onActionClick = { item.action?.invoke() },
                            secondaryActionLabel = item.secondaryActionLabel,
                            onSecondaryActionClick = item.secondaryAction,
                            shizukuActionLabel = item.shizukuActionLabel,
                            shizukuActionEnabled = item.shizukuActionEnabled,
                            onShizukuActionClick = item.shizukuAction,
                            instructions = item.instructions,
                            description = item.description,
                        )
                    }
                }
            }

            PrivilegedModePicker(
                modifier = Modifier.settingRow(AppSettingsRegistry.PRIVILEGED_MODE, highlightSetting),
                selectedMode = viewModel.privilegedMode.value,
                onModeSelected = { viewModel.setPrivilegedMode(it, context) },
            )

            if (viewModel.usesAuthToken.value) Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.surfaceBright,
                            shape = MaterialTheme.shapes.extraSmall,
                        ).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val view = LocalView.current
                var tokenText by remember { mutableStateOf(viewModel.shizukuAuthToken.value) }
                var isTokenVisible by remember { mutableStateOf(false) }

                OutlinedTextField(
                    value = tokenText,
                    onValueChange = { tokenText = it },
                    label = { TranslatableText(R.string.shizuku_auth_token_label) },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.large,
                    singleLine = true,
                    visualTransformation = if (isTokenVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { isTokenVisible = !isTokenVisible }) {
                            Icon(
                                painter =
                                    painterResource(
                                        id = if (isTokenVisible) R.drawable.rounded_visibility_24 else R.drawable.rounded_visibility_off_24,
                                    ),
                                contentDescription = stringResource(if (isTokenVisible) R.string.content_desc_hide_token else R.string.content_desc_show_token),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    },
                )

                Button(
                    onClick = {
                        viewModel.setShizukuAuthToken(tokenText)
                        HapticUtil.performUIHaptic(view)
                        Toast.makeText(context, context.getString(R.string.toast_saved), Toast.LENGTH_SHORT).show()
                    },
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.rounded_save_24),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }

                OutlinedButton(
                    onClick = {
                        HapticUtil.performUIHaptic(view)
                        showShizukuHelpBottomSheet = true
                    },
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.rounded_help_24),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.surfaceBright,
                            shape = MaterialTheme.shapes.extraSmall,
                        ).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val view = LocalView.current
                val externalSettings = remember { SettingsRepository(context) }
                var externalToken by remember { mutableStateOf(externalSettings.getExternalControlToken().orEmpty()) }
                var isExternalTokenVisible by remember { mutableStateOf(false) }

                OutlinedTextField(
                    value = externalToken,
                    onValueChange = { externalToken = it },
                    label = { TranslatableText(R.string.external_control_token_title) },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.large,
                    singleLine = true,
                    visualTransformation = if (isExternalTokenVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { isExternalTokenVisible = !isExternalTokenVisible }) {
                            Icon(
                                painter =
                                    painterResource(
                                        id = if (isExternalTokenVisible) R.drawable.rounded_visibility_24 else R.drawable.rounded_visibility_off_24,
                                    ),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    },
                )

                OutlinedButton(
                    onClick = {
                        HapticUtil.performUIHaptic(view)
                        externalToken = java.util.UUID.randomUUID().toString().replace("-", "")
                        isExternalTokenVisible = true
                    },
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.rounded_refresh_24),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Button(
                    onClick = {
                        externalSettings.setExternalControlToken(externalToken)
                        HapticUtil.performUIHaptic(view)
                        Toast.makeText(context, R.string.external_control_token_saved, Toast.LENGTH_SHORT).show()
                    },
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.rounded_save_24),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            IconToggleItem(
                iconRes = R.drawable.rounded_adb_24,
                title = stringResource(R.string.setting_hidden_debugging_title),
                modifier = Modifier.settingRow(AppSettingsRegistry.HIDDEN_DEBUGGING, highlightSetting),
                isChecked = viewModel.isHiddenDebuggingSupport.value,
                onCheckedChange = { checked ->
                    viewModel.setHiddenDebuggingSupport(checked)
                    if (checked && !com.sameerasw.essentials.utils.ShellUtils.hasPermission(context)) {
                        if (com.sameerasw.essentials.utils.ShizukuUtils.isShizukuAvailable()) {
                            com.sameerasw.essentials.utils.ShizukuUtils.requestPermission()
                        } else {
                            Toast.makeText(context, R.string.shizuku_not_running_desc, Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onInfoClick = { showHiddenDebuggingHelpSheet = true },
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_data_usage_24,
                title = stringResource(R.string.setting_use_usage_access_title),
                modifier = Modifier.settingRow(AppSettingsRegistry.USAGE_ACCESS, highlightSetting),
                description = stringResource(R.string.setting_use_usage_access_desc),
                isChecked = viewModel.isUseUsageAccess.value,
                onCheckedChange = { viewModel.setUseUsageAccess(it, context) },
            )

            if (isGenAISupported) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_auto_awesome_24,
                    title = stringResource(R.string.settings_genai_automation_title),
                    modifier = Modifier.settingRow(AppSettingsRegistry.GENAI_AUTOMATION, highlightSetting),
                    description = stringResource(R.string.settings_genai_automation_desc),
                    isChecked = isGenAIAutomationEnabled,
                    onCheckedChange = { viewModel.setGenAIAutomationEnabled(it, context) },
                )
                if (BuildConfig.DEBUG) {
                    TextButton(
                        onClick = {
                            grantScope.launch {
                                val (passed, total) = GenAIEvaluator.run(context.applicationContext)
                                Toast.makeText(context, "AI request set: $passed of $total passed", Toast.LENGTH_LONG).show()
                            }
                        },
                    ) {
                        Text("Run AI request set")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // More
        TranslatableText(
            stringResId = R.string.settings_section_more,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        RoundedCardContainer {
            IconToggleItem(
                iconRes = R.drawable.rounded_music_video_24,
                title = stringResource(R.string.label_online_help_media),
                modifier = Modifier.settingRow(AppSettingsRegistry.ONLINE_HELP_MEDIA, highlightSetting),
                isChecked = viewModel.isOnlineHelpMediaEnabled.value,
                onCheckedChange = { viewModel.setOnlineHelpMediaEnabled(it, context) },
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_mobile_vibrate_24,
                title = stringResource(R.string.label_shake_for_help),
                modifier = Modifier.settingRow(AppSettingsRegistry.SHAKE_FOR_HELP, highlightSetting),
                isChecked = viewModel.isShakeForHelpEnabled.value,
                onCheckedChange = { viewModel.setShakeForHelpEnabled(it, context) },
            )

            CrashReportingPicker(
                modifier = Modifier.settingRow(AppSettingsRegistry.CRASH_REPORTING, highlightSetting),
                selectedMode = sentryMode,
                onModeSelected = { viewModel.setSentryReportMode(it, context) },
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_release_alert_24,
                title = stringResource(R.string.setting_enable_unsupported_features_title),
                modifier = Modifier.settingRow(AppSettingsRegistry.UNSUPPORTED_FEATURES, highlightSetting),
                description = stringResource(R.string.setting_enable_unsupported_features_desc),
                isChecked = viewModel.isEnableUnsupportedFeatures.value,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        showUnsupportedFeaturesSheet = true
                    } else {
                        viewModel.setEnableUnsupportedFeatures(false, context)
                    }
                },
            )

            if (viewModel.isEnableUnsupportedFeatures.value && DeviceUtils.isTorchRestrictedDevice()) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_flashlight_on_24,
                    title = stringResource(R.string.setting_force_flashlight_controls_title),
                    modifier = Modifier.settingRow(AppSettingsRegistry.FORCE_FLASHLIGHT_CONTROLS, highlightSetting),
                    description = stringResource(R.string.setting_force_flashlight_controls_desc),
                    isChecked = viewModel.isForceFlashlightControls.value,
                    onCheckedChange = { enabled -> viewModel.setForceFlashlightControls(enabled) },
                )
            }

            IconToggleItem(
                iconRes = R.drawable.rounded_archive_24,
                title = stringResource(R.string.setting_show_legacy_features_title),
                modifier = Modifier.settingRow(AppSettingsRegistry.LEGACY_FEATURES, highlightSetting),
                description = stringResource(R.string.setting_show_legacy_features_desc),
                isChecked = viewModel.isShowLegacyFeatures.value,
                onCheckedChange = { enabled -> viewModel.setShowLegacyFeatures(enabled, context) },
            )

            val playServicesAvailable = remember { PlayServices.isAvailable(context) }
            if (!playServicesAvailable) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(
                                color = MaterialTheme.colorScheme.surfaceBright,
                                shape = Shapes.extraSmall,
                            ).padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.rounded_release_alert_24),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TranslatableText(
                            stringResId = R.string.settings_play_services_missing_title,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        TranslatableText(
                            stringResId = R.string.settings_play_services_missing_list,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            CopyLinkHost(modifier = Modifier.settingRow(AppSettingsRegistry.BACKUP, highlightSetting).fillMaxWidth().background(
                            color = MaterialTheme.colorScheme.surfaceBright,
                            shape = Shapes.extraSmall,
                        ).padding(16.dp)) {
                Row(                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            val timeStamp =
                                SimpleDateFormat(
                                    "yyyyMMdd_HHmmss",
                                    Locale.getDefault(),
                                ).format(Date())
                            exportLauncher.launch("essentials_config_$timeStamp.json")
                        },
                        modifier =
                            Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp),
                        shape = ButtonGroupDefaults.connectedLeadingButtonShapes().shape,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.rounded_vertical_align_top_24),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TranslatableText(R.string.btn_export_config)
                    }
                    Button(
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            if (com.sameerasw.essentials.utils.AutoBackupManager.canListBackups(context)) {
                                showImportBackupPicker = true
                            } else {
                                importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                            }
                        },
                        modifier =
                            Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp),
                        shape = ButtonGroupDefaults.connectedTrailingButtonShapes().shape,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.rounded_vertical_align_bottom_24),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TranslatableText(R.string.btn_import_config)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Translations Section
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TranslatableText(
                stringResId = R.string.settings_translations_section,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val currentAppLocale =
            LocalContext.current.resources.configuration.locales[0]
                .language
        val isEnglishApp = currentAppLocale == "en" || currentAppLocale.isBlank()

        RoundedCardContainer {
            // GitHub Account Card (Tap to Sign In when logged out, Long Press to Sign Out when logged in)
            FeatureCard(
                title = if (currentUser != null) "@${currentUser?.login}" else stringResource(R.string.action_sign_in_github),
                description =
                    if (currentUser !=
                        null
                    ) {
                        stringResource(R.string.translation_logged_in_as, currentUser?.name ?: currentUser?.login.orEmpty())
                    } else {
                        stringResource(R.string.translation_sign_in_required)
                    },
                isEnabled = true,
                onToggle = {},
                onClick = {
                    if (currentUser == null) {
                        HapticUtil.performUIHaptic(view)
                        showGitHubAuthSheet = true
                    }
                },
                showToggle = false,
                iconRes = R.drawable.brand_github,
                additionalMenuItems =
                    if (currentUser != null) {
                        @Composable { onDismiss ->
                            SegmentedDropdownMenuItem(
                                text = { TranslatableText(R.string.action_sign_out) },
                                onClick = {
                                    onDismiss()
                                    HapticUtil.performUIHaptic(view)
                                    gitHubAuthViewModel.signOut(context)
                                    currentUser = null
                                    TranslationManager.isTranslationModeEnabled.value = false
                                },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(id = R.drawable.rounded_logout_24),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                },
                            )
                        }
                    } else {
                        null
                    },
            )

            // Translation Mode Switch (IconToggleItem - clean toggle variant without sub-menu divider)
            IconToggleItem(
                iconRes = R.drawable.rounded_translate_24,
                title = stringResource(R.string.settings_translate_mode),
                modifier = Modifier.settingRow(AppSettingsRegistry.TRANSLATION_MODE, highlightSetting),
                description =
                    if (isEnglishApp) {
                        stringResource(R.string.translation_english_app_desc)
                    } else {
                        stringResource(
                            R.string.settings_translate_mode_desc,
                        )
                    },
                isChecked = isTranslationModeActive && !isEnglishApp,
                enabled = !isEnglishApp,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        if (currentUser == null) {
                            showGitHubAuthSheet = true
                        } else if (!settingsRepo.isTranslationModeWarningSuppressed()) {
                            showTranslationWarningDialog = true
                        } else {
                            TranslationManager.isTranslationModeEnabled.value = true
                        }
                    } else {
                        TranslationManager.isTranslationModeEnabled.value = false
                    }
                },
            )

            // Pending Edits Summary Card
            if (sessionEditsCount > 0) {
                FeatureCard(
                    title = R.string.settings_translated_texts,
                    description =
                        stringResource(
                            R.string.settings_translated_texts_desc,
                            sessionEditsCount,
                        ),
                    isEnabled = true,
                    onToggle = {},
                    onClick = {
                        HapticUtil.performUIHaptic(view)
                        showTranslationSessionSheet = true
                    },
                    showToggle = false,
                    iconRes = R.drawable.rounded_edit_24,
                )
            }

            // Existing Open Translation PRs
            if (isTranslationModeActive && openTranslationPRs.isNotEmpty()) {
                openTranslationPRs.forEach { pr ->
                    val dateFormatted =
                        try {
                            pr.updatedAt.take(10)
                        } catch (e: Exception) {
                            ""
                        }
                    val subtitleText =
                        if (dateFormatted.isNotBlank()) stringResource(R.string.bug_report_pr_number_updated, pr.number.toString(), dateFormatted) else stringResource(R.string.bug_report_pr_number, pr.number.toString())

                    FeatureCard(
                        title = stringResource(R.string.bug_report_view_existing_pr),
                        description = subtitleText,
                        isEnabled = true,
                        onToggle = {},
                        onClick = {
                            HapticUtil.performUIHaptic(view)
                            val intent =
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(pr.htmlUrl),
                                )

                            context.startActivity(intent)
                        },
                        showToggle = false,
                        iconRes = R.drawable.brand_github,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        RoundedCardContainer {
            FeatureCard(
                title = R.string.action_restart_systemui,
                modifier = Modifier.settingRow(AppSettingsRegistry.RESTART_SYSTEMUI, highlightSetting),
                description = R.string.desc_restart_systemui,
                isEnabled = true,
                onToggle = {},
                showToggle = false,
                onClick = { viewModel.restartSystemUI() },
                iconRes = R.drawable.rounded_refresh_24,
            )
            if (isDeviceAdminActive) {
                FeatureCard(
                    title = R.string.action_remove_device_admin,
                    isEnabled = true,
                    onToggle = {},
                    showToggle = false,
                    onClick = {
                        AppResetHelper.removeDeviceAdmin(context)
                        isDeviceAdminActive = PermissionUtils.isDeviceAdminActive(context)
                        if (!isDeviceAdminActive) {
                            Toast.makeText(context, context.getString(R.string.toast_device_admin_removed), Toast.LENGTH_SHORT).show()
                        }
                    },
                    iconRes = R.drawable.rounded_admin_panel_settings_24,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        val resetView = LocalView.current
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            HoldToContinueButton(
                waitTimeProgress = 1f,
                onContinue = { AppResetHelper.resetAll(context) },
                onHoldingChange = {},
                modifier = Modifier.weight(1f),
                holdDurationMillis = 3_000L,
                holdLabel = stringResource(R.string.settings_reset_all_hold),
                containerColor = MaterialTheme.colorScheme.errorContainer,
                progressColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 4.dp, bottomEnd = 4.dp),
            )
            FilledTonalIconButton(
                onClick = {
                    HapticUtil.performUIHaptic(resetView)
                    showResetAllInfo = true
                },
                modifier = Modifier.size(width = 58.dp, height = 58.dp),
                shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 24.dp, bottomEnd = 24.dp),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceBright,
                ),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.rounded_info_24),
                    contentDescription = stringResource(R.string.settings_reset_all_info_title),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        MadebySameeraswCard()

        Spacer(modifier = Modifier.height(4.dp))

        RoundedCardContainer {
            AboutSection(
                onAvatarLongClick = {
                    val newState = !isDeveloperModeEnabled
                    viewModel.setDeveloperModeEnabled(newState, context)
                    Toast
                        .makeText(
                            context,
                            context.getString(if (newState) R.string.developer_options_enabled_toast else R.string.developer_options_disabled_toast),
                            Toast.LENGTH_SHORT,
                        ).show()
                },
                onAvatarLongClickWithPosition = onAvatarLongClickWithPosition,
            )
        }

        if (isDeveloperModeEnabled) {
            Spacer(modifier = Modifier.height(16.dp))

            // Updates Section
            TranslatableText(
                stringResId = R.string.label_developer_options,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            RoundedCardContainer {
                com.sameerasw.essentials.ui.features.system.AutoBackupSetting()

                com.sameerasw.essentials.ui.components.WhatsNewToggleItem()

                com.sameerasw.essentials.ui.components.ForceMobileLayoutToggleItem(
                    modifier = Modifier.whatsNewSetting("force_mobile_layout", WhatsNewRegistry.SETTINGS),
                )

                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(
                                color = MaterialTheme.colorScheme.surfaceBright,
                                shape = Shapes.extraSmall,
                            ).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            Toast.makeText(context, context.getString(R.string.toast_granting_permissions), Toast.LENGTH_SHORT).show()
                            grantScope.launch {
                                val done = withContext(Dispatchers.IO) { PermissionGrantUtil.grantAll(context) }
                                viewModel.check(context)
                                Toast.makeText(
                                    context,
                                    context.getString(
                                        when {
                                            done -> R.string.toast_permissions_granted
                                            isRootEnabled -> R.string.root_not_available_toast
                                            else -> R.string.shizuku_not_running_desc
                                        },
                                    ),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        enabled = if (isRootEnabled) isRootPermissionGranted else isShizukuAvailable && isShizukuPermissionGranted,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.rounded_shield_24),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TranslatableText(R.string.btn_grant_all_permissions)
                    }

                    Button(
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.resetOnboarding(context)
                            Toast.makeText(context, context.getString(R.string.toast_onboarding_reset), Toast.LENGTH_SHORT).show()
                        },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.rounded_refresh_24),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TranslatableText(R.string.btn_reset_onboarding)
                    }

                    Button(
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.resetUpdateNote(context)
                            Toast.makeText(context, context.getString(R.string.toast_update_note_reset), Toast.LENGTH_SHORT).show()
                        },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.rounded_refresh_24),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TranslatableText(R.string.btn_reset_update_note)
                    }

                    Button(
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            viewModel.clearRecentSearches()
                            Toast.makeText(context, context.getString(R.string.toast_search_history_cleared), Toast.LENGTH_SHORT).show()
                        },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.rounded_delete_24),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TranslatableText(R.string.btn_clear_search_history)
                    }
                }

                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(
                                color = MaterialTheme.colorScheme.surfaceBright,
                                shape = Shapes.extraSmall,
                            ).padding(16.dp),
                ) {
                    Button(
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            AppTour.reset()
                            Toast.makeText(context, context.getString(R.string.tour_reset_toast), Toast.LENGTH_SHORT).show()
                        },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp),
                        shape = ButtonDefaults.shape,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.rounded_tour_24),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TranslatableText(
                            stringResId = R.string.action_reset_tour,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(
                                color = MaterialTheme.colorScheme.surfaceBright,
                                shape = Shapes.extraSmall,
                            ).padding(16.dp),
                ) {
                    Button(
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            throw RuntimeException("Simulated crash from Developer Options")
                        },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp),
                        shape = ButtonDefaults.shape,
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.rounded_bug_report_24),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TranslatableText(
                            stringResId = R.string.simulate_crash,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(
                                color = MaterialTheme.colorScheme.surfaceBright,
                                shape = Shapes.extraSmall,
                            ).padding(16.dp),
                ) {
                    Button(
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            showNotificationReport = true
                        },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp),
                        shape = ButtonDefaults.shape,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.rounded_bug_report_24),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TranslatableText(
                            stringResId = R.string.action_extract_notification_data,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                IconToggleItem(
                    iconRes = R.drawable.rounded_settings_accessibility_24,
                    title = stringResource(R.string.feat_auto_accessibility_title),
                    modifier = Modifier.settingRow(AppSettingsRegistry.AUTO_ACCESSIBILITY, highlightSetting),
                    description = stringResource(R.string.feat_auto_accessibility_desc),
                    isChecked = viewModel.isAutoAccessibilityEnabled.value,
                    onCheckedChange = { viewModel.setAutoAccessibilityEnabled(it, context) },
                )

                IconToggleItem(
                    iconRes = R.drawable.rounded_border_top_24,
                    title = stringResource(R.string.debug_ui_margin_overlay_title),
                    modifier = Modifier.settingRow(AppSettingsRegistry.UI_MARGIN_OVERLAY, highlightSetting),
                    isChecked = viewModel.isDebugUiMarginOverlay.value,
                    onCheckedChange = { viewModel.setDebugUiMarginOverlay(it) },
                )
            }

            val gitHubUser = viewModel.gitHubUser.value
            if (gitHubUser?.login == "sameerasw") {
                Spacer(modifier = Modifier.height(16.dp))

                TranslatableText(
                    stringResId = R.string.label_wallpaper_update,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                val workflowToken by remember { mutableStateOf(viewModel.gitHubWorkflowToken) }
                val hasWorkflowToken = !workflowToken.value.isNullOrEmpty()

                RoundedCardContainer {
                    if (!hasWorkflowToken) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .background(color = MaterialTheme.colorScheme.surfaceBright)
                                    .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TranslatableText(
                                stringResId = R.string.wallpaper_workflow_auth_required,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            val workflowAuthState by viewModel.workflowAuthState

                            when (workflowAuthState) {
                                is com.sameerasw.essentials.viewmodels.AuthState.Idle -> {
                                    Button(
                                        onClick = {
                                            viewModel.startWorkflowAuthFlow(context)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        TranslatableText(R.string.wallpaper_grant_workflow_access)
                                    }
                                }

                                is com.sameerasw.essentials.viewmodels.AuthState.Loading -> {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                    }
                                }

                                is com.sameerasw.essentials.viewmodels.AuthState.CodeReceived -> {
                                    val codeData =
                                        workflowAuthState as com.sameerasw.essentials.viewmodels.AuthState.CodeReceived
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        TranslatableText(
                                            stringResId = R.string.github_verification_code,
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Text(
                                            text = codeData.userCode,
                                            style =
                                                MaterialTheme.typography.headlineMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        TranslatableText(
                                            stringResId = R.string.github_go_to,
                                            formatArgs = listOf(codeData.verificationUri),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Button(
                                                onClick = {
                                                    val intent =
                                                        Intent(
                                                            Intent.ACTION_VIEW,
                                                            Uri.parse(codeData.verificationUri),
                                                        )
                                                    context.startActivity(intent)
                                                },
                                            ) {
                                                TranslatableText(R.string.action_open_page)
                                            }
                                            TextButton(
                                                onClick = {
                                                    viewModel.cancelWorkflowAuthFlow()
                                                },
                                            ) {
                                                TranslatableText(R.string.action_cancel)
                                            }
                                        }
                                    }
                                }

                                is com.sameerasw.essentials.viewmodels.AuthState.Error -> {
                                    val err =
                                        workflowAuthState as com.sameerasw.essentials.viewmodels.AuthState.Error
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        TranslatableText(
                                            stringResId = err.messageRes,
                                            formatArgs = listOf(err.formatArg.orEmpty()),
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        Button(
                                            onClick = {
                                                viewModel.startWorkflowAuthFlow(context)
                                            },
                                        ) {
                                            TranslatableText(R.string.action_retry)
                                        }
                                    }
                                }

                                is com.sameerasw.essentials.viewmodels.AuthState.Authenticated -> {
                                    // Handled by token recomposition
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .background(color = MaterialTheme.colorScheme.surfaceBright)
                                    .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            TranslatableText(
                                stringResId = R.string.wallpaper_trigger_update_desc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val triggerState by viewModel.wallpaperTriggerState
                                val isTriggering = triggerState != null

                                Button(
                                    onClick = {
                                        HapticUtil.performUIHaptic(view)
                                        viewModel.triggerWallpaperUpdate("desktop")
                                    },
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 44.dp),
                                    shape = ButtonGroupDefaults.connectedLeadingButtonShapes().shape,
                                    enabled = !isTriggering,
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.rounded_laptop_mac_24),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    TranslatableText(R.string.btn_wallpaper_desktop)
                                }
                                Button(
                                    onClick = {
                                        HapticUtil.performUIHaptic(view)
                                        viewModel.triggerWallpaperUpdate("both")
                                    },
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 44.dp),
                                    shape = ButtonGroupDefaults.connectedMiddleButtonShapes().shape,
                                    enabled = !isTriggering,
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.rounded_devices_24),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    TranslatableText(R.string.btn_wallpaper_both)
                                }
                                Button(
                                    onClick = {
                                        HapticUtil.performUIHaptic(view)
                                        viewModel.triggerWallpaperUpdate("mobile")
                                    },
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 44.dp),
                                    shape = ButtonGroupDefaults.connectedTrailingButtonShapes().shape,
                                    enabled = !isTriggering,
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.rounded_mobile_24),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    TranslatableText(R.string.btn_wallpaper_mobile)
                                }
                            }

                            val triggerState by viewModel.wallpaperTriggerState
                            if (triggerState != null) {
                                Text(
                                    text =
                                        when (triggerState) {
                                            "loading" -> stringResource(R.string.wallpaper_trigger_sending)
                                            "success" -> stringResource(R.string.wallpaper_trigger_success)
                                            "error" -> stringResource(R.string.wallpaper_trigger_failed)
                                            else -> ""
                                        },
                                    style = MaterialTheme.typography.bodySmall,
                                    color =
                                        when (triggerState) {
                                            "success" -> MaterialTheme.colorScheme.primary
                                            "error" -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    modifier = Modifier.align(Alignment.CenterHorizontally),
                                )
                            }

                            Button(
                                onClick = {
                                    HapticUtil.performUIHaptic(view)
                                    val intent = Intent(context, WallpaperStagingActivity::class.java)
                                    context.startActivity(intent)
                                },
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.rounded_wallpaper_24),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                TranslatableText(stringResId = R.string.feat_wallpaper_staging_title)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showTranslationSessionSheet) {
        TranslationSessionSheet(
            onDismissRequest = { showTranslationSessionSheet = false },
            onNeedLogin = {
                showTranslationSessionSheet = false
                showGitHubAuthSheet = true
            },
        )
    }

    if (showGitHubAuthSheet) {
        GitHubAuthSheet(
            viewModel = gitHubAuthViewModel,
            onDismissRequest = {
                showGitHubAuthSheet = false
                currentUser = settingsRepo.getGitHubUser()
            },
        )
    }

    if (showTranslationWarningDialog) {
        com.sameerasw.essentials.translation.ui.TranslationWarningBottomSheet(
            onDismissRequest = { showTranslationWarningDialog = false },
            onConfirm = { dontShow ->
                if (dontShow) {
                    settingsRepo.setTranslationModeWarningSuppressed(true)
                }
                TranslationManager.isTranslationModeEnabled.value = true
                showTranslationWarningDialog = false
            },
        )
    }
}
