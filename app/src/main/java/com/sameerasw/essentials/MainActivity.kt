/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Core Application Entrypoint
 * File: MainActivity.kt
 * Description: Main application entrypoint for MainActivity.kt.
 */

package com.sameerasw.essentials

import com.sameerasw.essentials.domain.registry.WhatsNewRegistry
import com.sameerasw.essentials.ui.state.WhatsNewState
import com.sameerasw.essentials.ui.theme.UiDesign
import com.sameerasw.essentials.ui.theme.UiDesignState
import com.sameerasw.essentials.ui.theme.fabContentColor
import com.sameerasw.essentials.ui.theme.fabContainerColor
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.modifiers.AppRipple
import com.sameerasw.essentials.ui.modifiers.liquidRipple
import com.sameerasw.essentials.ui.navigation.LocalOpenAutomationId
import androidx.compose.runtime.CompositionLocalProvider
import com.sameerasw.essentials.ui.navigation.openFeatureIds
import com.sameerasw.essentials.ui.navigation.LocalSelectedFeatureIds
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import com.sameerasw.essentials.ui.navigation.TwoPaneScene
import com.sameerasw.essentials.ui.navigation.PaneNavigation
import com.sameerasw.essentials.ui.navigation.LocalPaneNavigation
import com.sameerasw.essentials.ui.navigation.rememberPaneLayout
import com.sameerasw.essentials.ui.navigation.TwoPaneSceneStrategy
import com.sameerasw.essentials.ui.navigation.ROUTE_METADATA_KEY
import com.sameerasw.essentials.ui.navigation.UnderlayBlur
import com.sameerasw.essentials.ui.navigation.LocalBottomBarHost
import com.sameerasw.essentials.ui.navigation.BottomBarHost
import com.sameerasw.essentials.ui.navigation.AppRoutes
import com.sameerasw.essentials.ui.modifiers.LocalHighlightSetting
import com.sameerasw.essentials.ui.modifiers.LocalWhatsNewScope
import com.sameerasw.essentials.ui.navigation.Destinations
import com.sameerasw.essentials.domain.deeplink.DeepLinkTarget
import com.sameerasw.essentials.domain.deeplink.DeepLinks
import com.sameerasw.essentials.ui.navigation.AppRoute
import com.sameerasw.essentials.ui.navigation.BottomBarSpec
import com.sameerasw.essentials.ui.navigation.ProvideBottomBar
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.sameerasw.essentials.ui.navigation.AppNavigationViewModel
import com.sameerasw.essentials.ui.navigation.AppNavDisplay
import com.sameerasw.essentials.ui.navigation.AppNavTransitions
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import android.animation.ObjectAnimator
import android.content.Intent
import android.net.Uri
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.animation.PathInterpolator
import android.widget.Toast
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.text.input.clearText
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Badge
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.airbnb.lottie.compose.rememberLottieDynamicProperties
import com.airbnb.lottie.compose.rememberLottieDynamicProperty
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.DIYTabs
import com.sameerasw.essentials.domain.configshare.ParsedConfig
import com.sameerasw.essentials.ui.activities.ModeEditorScreen
import com.sameerasw.essentials.ui.activities.YourAndroidContent
import com.sameerasw.essentials.domain.registry.initPermissionRegistry
import com.sameerasw.essentials.ui.components.EssentialsFloatingToolbar
import com.sameerasw.essentials.ui.components.SplashLogoHandoff
import com.sameerasw.essentials.ui.components.ToolbarItem
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenu
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenuItem
import com.sameerasw.essentials.ui.composables.DIYScreen
import com.sameerasw.essentials.ui.composables.FreezeGridUI
import com.sameerasw.essentials.ui.composables.SetupFeatures
import com.sameerasw.essentials.ui.composables.WelcomeScreen
import com.sameerasw.essentials.ui.features.modes.ModesScreen
import com.sameerasw.essentials.ui.core.sheets.FeatureHelpSheet
import com.sameerasw.essentials.domain.registry.TabHelpFeatures
import com.sameerasw.essentials.ui.core.sheets.AddRepoBottomSheet
import com.sameerasw.essentials.ui.core.sheets.ConfigGalleryLoadSheet
import com.sameerasw.essentials.ui.core.sheets.GitHubAuthSheet
import com.sameerasw.essentials.ui.core.sheets.InstructionsBottomSheet
import com.sameerasw.essentials.ui.core.sheets.PrankBottomSheet
import com.sameerasw.essentials.ui.core.sheets.ShakeForHelp
import com.sameerasw.essentials.ui.core.sheets.ToolbarConfigBottomSheet
import com.sameerasw.essentials.ui.components.ToolbarIconEffect
import com.sameerasw.essentials.ui.core.sheets.UpdateBottomSheet
import com.sameerasw.essentials.ui.modifiers.BlurDirection
import com.sameerasw.essentials.ui.modifiers.progressiveBlur
import com.sameerasw.essentials.ui.modifiers.scrollMotionBlur
import com.sameerasw.essentials.ui.theme.EssentialsTheme
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.ui.components.TourAnchor
import com.sameerasw.essentials.ui.state.AppTour
import com.sameerasw.essentials.ui.state.TourStep
import com.sameerasw.essentials.viewmodels.AppUpdatesViewModel
import com.sameerasw.essentials.viewmodels.GitHubAuthViewModel
import com.sameerasw.essentials.viewmodels.LocationReachedViewModel
import com.sameerasw.essentials.viewmodels.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SPLASH_LOGO_MIN_MS = 1450L
private const val SPLASH_EXIT_MS = 700L

class MainActivity : AppCompatActivity() {
    val viewModel: MainViewModel by viewModels()
    val updatesViewModel: AppUpdatesViewModel by viewModels()
    val locationViewModel: LocationReachedViewModel by viewModels()
    val gitHubAuthViewModel: GitHubAuthViewModel by viewModels()
    private val navViewModel: AppNavigationViewModel by viewModels()
    private val bottomBarHost = BottomBarHost()
    private var isAppReady = false
    private var pendingDeepLink: DeepLinkTarget? = null
    private val splashLogoHandoff = SplashLogoHandoff()

    @OptIn(ExperimentalSharedTransitionApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        // Install and configure the splash screen
        val splashStart = SystemClock.uptimeMillis()
        val splashScreen = installSplashScreen()
        val splashMinMs = if (savedInstanceState == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) SPLASH_LOGO_MIN_MS else 0L

        WindowCompat.setDecorFitsSystemWindows(window, false)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.sameerasw.essentials.utils.ShortcutUtil
            .updateLauncherDynamicShortcuts(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        // Keep splash screen visible while app is loading
        splashScreen.setKeepOnScreenCondition {
            !isAppReady || SystemClock.uptimeMillis() - splashStart < splashMinMs
        }

        splashScreen.setOnExitAnimationListener { splashScreenViewProvider ->
            try {
                val splashScreenView = splashScreenViewProvider.view
                val splashIcon =
                    try {
                        splashScreenViewProvider.iconView
                    } catch (e: Exception) {
                        null
                    }

                val exitInterpolator = PathInterpolator(0.4f, 0f, 0.2f, 1f)
                val fadeOut =
                    ObjectAnimator.ofFloat(splashScreenView, "alpha", 1f, 0f).apply {
                        interpolator = exitInterpolator
                        duration = SPLASH_EXIT_MS
                    }
                fadeOut.doOnEnd {
                    splashScreenViewProvider.remove()
                    // Re-apply after removal, splash cleanup can reset it
                    enableEdgeToEdge()
                }

                val handedOff =
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        splashIcon != null &&
                        splashLogoHandoff.animate(splashScreenViewProvider, splashIcon, SPLASH_EXIT_MS) {
                            splashScreenViewProvider.remove()
                            enableEdgeToEdge()
                        }
                if (handedOff) return@setOnExitAnimationListener

                // Some OEMs (One UI 8, Xiaomi on Android 16) don't provide iconView
                try {
                    @Suppress("SENSELESS_COMPARISON")
                    if (splashIcon != null) {
                        splashIcon
                            .animate()
                            .scaleX(1.25f)
                            .scaleY(1.25f)
                            .setInterpolator(exitInterpolator)
                            .setDuration(SPLASH_EXIT_MS)
                            .start()
                    } else {
                        Log.w("SplashScreen", "iconView is null - OEM device detected")
                    }
                } catch (e: NullPointerException) {
                    Log.w("SplashScreen", "NullPointerException on iconView animation - likely OEM device", e)
                }

                fadeOut.start()
            } catch (e: Exception) {
                Log.e("SplashScreen", "Exception during splash screen animation", e)
                try {
                    splashScreenViewProvider.remove()
                } catch (e2: Exception) {
                    Log.e("SplashScreen", "Exception during splash screen removal", e2)
                }
            }
        }

        Log.d("MainActivity", "onCreate with action: ${intent?.action}")
        if (savedInstanceState == null) {
            AppRoutes.fromIntent(intent)?.let { navViewModel.navigate(it) }
            queueDeepLink(intent)
        }
        handleLocationIntent(intent)

        // Initialize HapticUtil with saved preferences
        HapticUtil.initialize(this)
        // initialize permission registry
        initPermissionRegistry()
        // Initialize viewModel state early for correct initial composition
        viewModel.check(this)
        AppTour.init(viewModel.settingsRepository)
        setContent {
            val isPitchBlackThemeEnabled by viewModel.isPitchBlackThemeEnabled
            val isBlurEnabled by viewModel.isBlurEnabled
            val isSwipeTabsEnabled by viewModel.isSwipeTabsEnabled
            EssentialsTheme(pitchBlackTheme = isPitchBlackThemeEnabled) {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.sameerasw.essentials.ui.state.LocalMenuStateManager provides
                        remember {
                            com.sameerasw.essentials.ui.state
                                .MenuStateManager()
                        },
                    LocalBottomBarHost provides bottomBarHost,
                    LocalPaneNavigation provides
                        remember {
                            PaneNavigation(
                                pop = { navViewModel.pop() },
                                lastNavWasPop = { navViewModel.lastNavWasPop },
                            )
                        },
                ) {
                    val backStack = navViewModel.backStack
                    val topRoute = backStack.lastOrNull() ?: AppRoute.Home
                    val isAtHome = backStack.size <= 1
                    val paneLayout = rememberPaneLayout()
                    val paneStrategy = remember(paneLayout) { TwoPaneSceneStrategy(paneLayout) }
                    navViewModel.isTwoPane = paneLayout != null
                    val barRoute = topRoute
                    val barAtHome = barRoute is AppRoute.Home
                    val context = LocalContext.current
                    val view = LocalView.current
                    try {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName
                    } catch (_: Exception) {
                        stringResource(R.string.label_unknown)
                    }

                    var showUpdateSheet by remember { mutableStateOf(false) }
                    var showInstructionsSheet by remember { mutableStateOf(false) }
                    val updateInfo by viewModel.updateInfo
                    val isUpdateAvailable by viewModel.isUpdateAvailable

                    var showGitHubAuthSheet by remember { mutableStateOf(false) }
                    var showNewAutomationSheet by remember { mutableStateOf(false) }
                    var showToolbarConfigSheet by remember { mutableStateOf(false) }
                    if (showToolbarConfigSheet) {
                        ToolbarConfigBottomSheet(
                            viewModel = viewModel,
                            onDismissRequest = { showToolbarConfigSheet = false },
                        )
                    }
                    var showNewModeSheet by remember { mutableStateOf(false) }
                    var helpTab by remember { mutableStateOf<DIYTabs?>(null) }
                    helpTab?.let { tab ->
                        FeatureHelpSheet(TabHelpFeatures.forTab(tab), viewModel) { helpTab = null }
                    }
                    var isSearchActive by remember { mutableStateOf(false) }
                    var freezeSearchQuery by remember { mutableStateOf("") }
                    var freezeSearchSubmitSignal by remember { androidx.compose.runtime.mutableIntStateOf(0) }
                    val gitHubToken by viewModel.gitHubToken
                    val gitHubUser by gitHubAuthViewModel.currentUser
                    val isOnboardingCompleted by viewModel.isOnboardingCompleted
                    val isWhatsNewVisible by viewModel.isWhatsNewVisible

                    LaunchedEffect(Unit) {
                        gitHubAuthViewModel.loadCachedUser(context)
                    }

                    LaunchedEffect(gitHubToken) {
                        if (gitHubToken != null && gitHubUser == null) {
                            gitHubAuthViewModel.loadUser(gitHubToken!!, context)
                        }
                    }

                    LaunchedEffect(Unit) {
                        // Request notification permission if not granted (Android 13+)
                        if (!viewModel.isPostNotificationsEnabled.value) {
                            viewModel.requestNotificationPermission(this@MainActivity)
                        }
                        if (!viewModel.isUpdateAvailable.value) {
                            viewModel.checkForUpdates(context, manual = true)
                        }
                        updatesViewModel.loadTrackedRepos(context)
                    }

                    val toolbarTabs by viewModel.toolbarTabs
                    val tabs = remember(toolbarTabs) { DIYTabs.toolbarTabs(toolbarTabs) }
                    val currentTabs by rememberUpdatedState(tabs)

                    val defaultTab by viewModel.defaultTab
                    val initialPage =
                        remember(tabs, defaultTab) {
                            val index = tabs.indexOf(defaultTab)
                            if (index != -1) index else 0
                        }
                    val pagerState =
                        rememberPagerState(
                            initialPage = initialPage,
                            pageCount = { currentTabs.size },
                        )
                    val shownTabs = remember { TabsHolder(tabs) }
                    if (shownTabs.tabs != tabs) {
                        val previousTab = shownTabs.tabs.getOrNull(pagerState.currentPage)
                        shownTabs.tabs = tabs
                        val newIndex = previousTab?.let { tabs.indexOf(it) } ?: -1
                        pagerState.requestScrollToPage(if (newIndex != -1) newIndex else 0)
                    }
                    val tabSwitchProgress = remember { Animatable(1f) }
                    var tabSwitchDirection by remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
                    val jumpToTab: suspend (Int) -> Unit = { target ->
                        val current = pagerState.currentPage
                        if (kotlin.math.abs(target - current) <= 1) {
                            pagerState.animateScrollToPage(target)
                        } else {
                            tabSwitchDirection = if (target > current) 1f else -1f
                            tabSwitchProgress.snapTo(0f)
                            pagerState.scrollToPage(target)
                            tabSwitchProgress.animateTo(
                                1f,
                                androidx.compose.animation.core.spring(
                                    dampingRatio = androidx.compose.animation.core.Spring.DampingRatioLowBouncy,
                                    stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
                                ),
                            )
                        }
                    }
                    LaunchedEffect(navViewModel.pendingTab) {
                        navViewModel.pendingTab?.let { tab ->
                            val index = tabs.indexOf(tab)
                            if (index != -1) jumpToTab(index) else navViewModel.navigate(AppRoute.TabPage(tab))
                            navViewModel.pendingTab = null
                        }
                    }

                    LaunchedEffect(intent) {
                        intent?.getStringExtra("target_tab")?.let { tabName ->
                            try {
                                val tab = DIYTabs.valueOf(tabName)
                                val index = tabs.indexOf(tab)
                                if (index != -1) {
                                    pagerState.scrollToPage(index)
                                } else {
                                    navViewModel.navigate(AppRoute.TabPage(tab))
                                }
                                intent.removeExtra("target_tab")
                            } catch (e: Exception) {
                                // Ignore
                            }
                        }
                    }

                    // Haptic feedback on tab page change
                    LaunchedEffect(pagerState) {
                        var isFirst = true
                        snapshotFlow { pagerState.currentPage }
                            .collect {
                                if (isFirst) {
                                    isFirst = false
                                } else if (isSwipeTabsEnabled) {
                                    HapticUtil.performHeavyHaptic(view)
                                }
                            }
                    }

                    // Bucketed rumble haptic while swiping between tabs
                    var lastSwipeHapticBucket by androidx.compose.runtime.mutableIntStateOf(0)
                    LaunchedEffect(pagerState) {
                        snapshotFlow { pagerState.currentPageOffsetFraction }
                            .collect { offset ->
                                if (!isSwipeTabsEnabled) return@collect
                                val fraction = kotlin.math.abs(offset)
                                val currentBucket = (fraction * 10).toInt()
                                if (currentBucket != lastSwipeHapticBucket) {
                                    if (fraction > 0f) {
                                        HapticUtil.performSliderHaptic(view)
                                    }
                                    lastSwipeHapticBucket = currentBucket
                                }
                            }
                    }
                    val backProgress = remember { Animatable(0f) }
                    val scope = rememberCoroutineScope()

                    // Handle predictive back button for tab navigation
                    PredictiveBackHandler(enabled = isAtHome && pagerState.currentPage != initialPage) { progress ->
                        try {
                            progress.collect { backEvent ->
                                backProgress.snapTo(backEvent.progress)
                            }
                            scope.launch {
                                jumpToTab(initialPage)
                            }
                            scope.launch {
                                backProgress.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(durationMillis = 400),
                                )
                            }
                        } catch (e: java.util.concurrent.CancellationException) {
                            scope.launch {
                                backProgress.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(durationMillis = 300),
                                )
                            }
                        }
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
                        )
                    }

                    ShakeForHelp(viewModel = viewModel)

                    navViewModel.galleryConfigId?.let { configId ->
                        ConfigGalleryLoadSheet(
                            configId = configId,
                            onDismissRequest = { navViewModel.galleryConfigId = null },
                            onLoaded = { openGalleryConfig(it) },
                        )
                    }

                    if (showGitHubAuthSheet) {
                        GitHubAuthSheet(
                            viewModel = gitHubAuthViewModel,
                            onDismissRequest = { showGitHubAuthSheet = false },
                        )
                    }

                    val isAprilFoolsSheetVisible by viewModel.isAprilFoolsSheetVisible
                    val prankSheetState =
                        androidx.compose.material3.rememberModalBottomSheetState(
                            skipPartiallyExpanded = true,
                        )

                    if (isAprilFoolsSheetVisible) {
                        PrankBottomSheet(
                            viewModel = viewModel,
                            sheetState = prankSheetState,
                            onDismissRequest = {
                                viewModel.isAprilFoolsSheetVisible.value = false
                                viewModel.settingsRepository.putBoolean(
                                    SettingsRepository.KEY_APRIL_FOOLS_SHOWN,
                                    true,
                                )
                            },
                        )
                    }

                    val updateProgress by updatesViewModel.updateProgress

                    var showAddRepoSheet by remember { mutableStateOf(false) }
                    var repoToShowReleaseNotesFullName by remember { mutableStateOf<String?>(null) }
                    val trackedRepos by updatesViewModel.trackedRepos

                    val yourAndroidViewModel: com.sameerasw.essentials.ui.activities.YourAndroidViewModel =
                        androidx.lifecycle.viewmodel.compose
                            .viewModel()
                    val deviceInfo = remember { com.sameerasw.essentials.utils.DeviceUtils.getDeviceInfo(context) }
                    var showFabProfileMenu by remember { mutableStateOf(false) }
                    var showBugReportSheet by remember { mutableStateOf(false) }

                    if (showBugReportSheet) {
                        com.sameerasw.essentials.ui.core.sheets.BugReportBottomSheet(
                            viewModel = viewModel,
                            onDismissRequest = { showBugReportSheet = false },
                        )
                    }

                    val backupAppListLauncher =
                        rememberLauncherForActivityResult(
                            contract = ActivityResultContracts.CreateDocument("application/json"),
                        ) { uri ->
                            uri?.let { yourAndroidViewModel.exportAppList(context, it) }
                        }

                    val exportLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.CreateDocument("application/json"),
                    ) { uri ->
                        uri?.let {
                            contentResolver.openOutputStream(it)?.use { outputStream ->
                                updatesViewModel.exportTrackedRepos(context, outputStream)
                                Toast
                                    .makeText(
                                        context,
                                        getString(R.string.msg_export_success),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                            }
                        }
                    }

                    val importLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.OpenDocument(),
                    ) { uri ->
                        uri?.let {
                            contentResolver.openInputStream(it)?.use { inputStream ->
                                if (updatesViewModel.importTrackedRepos(context, inputStream)) {
                                    updatesViewModel.loadTrackedRepos(context)
                                    Toast
                                        .makeText(
                                            context,
                                            getString(R.string.msg_import_success),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                } else {
                                    Toast
                                        .makeText(
                                            context,
                                            getString(R.string.msg_import_failed),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                }
                            }
                        }
                    }

                    if (showAddRepoSheet) {
                        AddRepoBottomSheet(
                            viewModel = updatesViewModel,
                            onDismissRequest = {
                                showAddRepoSheet = false
                                updatesViewModel.clearSearch()
                            },
                            onTrackClick = {
                                showAddRepoSheet = false
                                updatesViewModel.clearSearch()
                            },
                        )
                    }

                    if (repoToShowReleaseNotesFullName != null) {
                        val repo =
                            trackedRepos.find { it.fullName == repoToShowReleaseNotesFullName }
                        if (repo != null) {
                            val isNotesLoading = repo.latestReleaseBody.isNullOrBlank()
                            UpdateBottomSheet(
                                updateInfo =
                                    com.sameerasw.essentials.domain.model.UpdateInfo(
                                        versionName = repo.latestTagName,
                                        releaseNotes = repo.latestReleaseBody ?: "",
                                        downloadUrl = repo.downloadUrl ?: "",
                                        releaseUrl = repo.latestReleaseUrl ?: "",
                                        isUpdateAvailable = repo.isUpdateAvailable,
                                    ),
                                isChecking = isNotesLoading,
                                onDismissRequest = { repoToShowReleaseNotesFullName = null },
                                isEssentials = false,
                            )
                        } else {
                            repoToShowReleaseNotesFullName = null
                        }
                    }
                    val openTab: (DIYTabs) -> Unit = { target ->
                        val tabIndex = tabs.indexOf(target)
                        if (tabIndex != -1) {
                            scope.launch { jumpToTab(tabIndex) }
                        } else {
                            viewModel.onSearchQueryChanged("", context)
                            isSearchActive = false
                            navViewModel.navigate(AppRoute.TabPage(target))
                        }
                    }

                    val tabContent: @Composable (DIYTabs, PaddingValues) -> Unit = { tab, contentPadding ->
                        val tabNameInToolbar =
                            tab !in tabs ||
                                (viewModel.isToolbarShowLabels.value && tabs.size <= DIYTabs.MAX_LABELED_TOOLBAR_ITEMS)
                        when (tab) {
                            DIYTabs.ESSENTIALS -> {
                                SetupFeatures(
                                    viewModel = viewModel,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = contentPadding,
                                    isSearchActive = isSearchActive,
                                    onHelpClick = { showInstructionsSheet = true },
                                    onNavigateToTab = openTab,
                                    tabNameInToolbar = tabNameInToolbar,
                                )
                            }

                            DIYTabs.FREEZE -> {
                                FreezeGridUI(
                                    viewModel = viewModel,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = contentPadding,
                                    onGetStartedClick = {
                                        startActivity(
                                            Intent(
                                                context,
                                                FeatureSettingsActivity::class.java,
                                            ).apply {
                                                putExtra("feature", "Freeze")
                                            },
                                        )
                                    },
                                    onSettingsClick = {
                                        startActivity(
                                            Intent(
                                                context,
                                                FeatureSettingsActivity::class.java,
                                            ).apply {
                                                putExtra("feature", "Freeze")
                                            },
                                        )
                                    },
                                    searchQuery = freezeSearchQuery,
                                    searchSubmitSignal = freezeSearchSubmitSignal,
                                    onHelpClick = { helpTab = DIYTabs.FREEZE },
                                    tabNameInToolbar = tabNameInToolbar,
                                )
                            }

                            DIYTabs.DIY -> {
                                DIYScreen(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = contentPadding,
                                    showNewAutomationSheet = showNewAutomationSheet,
                                    onDismissNewAutomationSheet = {
                                        showNewAutomationSheet = false
                                    },
                                    onNewAutomationClick = {
                                        showNewAutomationSheet = true
                                    },
                                    onHelpClick = { helpTab = DIYTabs.DIY },
                                    tabNameInToolbar = tabNameInToolbar,
                                )
                            }

                            DIYTabs.MODES -> {
                                ModesScreen(
                                    viewModel = viewModel,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = contentPadding,
                                    showNewModeSheet = showNewModeSheet,
                                    onDismissNewModeSheet = { showNewModeSheet = false },
                                    onNewModeClick = { showNewModeSheet = true },
                                    onModeClick = { navViewModel.navigate(AppRoute.ModeEditor(it)) },
                                    onHelpClick = { helpTab = DIYTabs.MODES },
                                    tabNameInToolbar = tabNameInToolbar,
                                )
                            }

                            DIYTabs.YOUR_ANDROID -> {
                                val yourAndroidHighlight = navViewModel.settingsHighlight
                                LaunchedEffect(yourAndroidHighlight) {
                                    if (yourAndroidHighlight != null) {
                                        delay(4000)
                                        navViewModel.settingsHighlight = null
                                    }
                                }
                                CompositionLocalProvider(
                                    LocalWhatsNewScope provides "App updates",
                                    LocalHighlightSetting provides yourAndroidHighlight,
                                ) {
                                YourAndroidContent(
                                    deviceInfo = deviceInfo,
                                    updatesViewModel = updatesViewModel,
                                    hasRunStartupAnimation = yourAndroidViewModel.hasRunStartupAnimation,
                                    onAnimationRun = { yourAndroidViewModel.hasRunStartupAnimation = true },
                                    exportLauncher = exportLauncher,
                                    importLauncher = importLauncher,
                                    backupAppListLauncher = backupAppListLauncher,
                                    viewModel = yourAndroidViewModel,
                                    onAddRepoClick = { showAddRepoSheet = true },
                                    onShowReleaseNotes = { repoToShowReleaseNotesFullName = it },
                                    modifier = Modifier.fillMaxSize(),
                                    onHelpClick = { helpTab = DIYTabs.YOUR_ANDROID },
                                )
                                }
                            }

                            DIYTabs.SETTINGS -> {
                                val settingsHighlight = navViewModel.settingsHighlight
                                LaunchedEffect(settingsHighlight) {
                                    if (settingsHighlight != null) {
                                        delay(4000)
                                        navViewModel.settingsHighlight = null
                                    }
                                }
                                SettingsContent(
                                    viewModel = viewModel,
                                    contentPadding = contentPadding,
                                    expandPermissionsInitial = navViewModel.expandSettingsPermissions,
                                    highlightSetting = settingsHighlight,
                                    onAppIconSelectedWithPosition = { _, pos -> AppRipple.fire(pos) },
                                    onAvatarLongClickWithPosition = AppRipple::fire,
                                    onRippleToggleEnabledWithPosition = AppRipple::fire,
                                    onAppColorSelectedWithPosition = AppRipple::fire,
                                    modifier = Modifier.fillMaxSize(),
                                    tabNameInToolbar = tabNameInToolbar,
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        Scaffold(
                            contentWindowInsets =
                                WindowInsets(
                                    0,
                                    0,
                                    0,
                                    0,
                                ),
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            topBar = {},
                        ) { innerPadding ->
                            val statusBarHeightPx =
                                with(androidx.compose.ui.platform.LocalDensity.current) {
                                    WindowInsets.statusBars
                                        .asPaddingValues()
                                        .calculateTopPadding()
                                        .toPx()
                                }

                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .progressiveBlur(
                                            blurRadius = if (isBlurEnabled) 40f else 0f,
                                            height = statusBarHeightPx * 1.15f,
                                            direction = BlurDirection.TOP,
                                        ),
                            ) {
                                val currentTab =
                                    remember(tabs, pagerState.currentPage) {
                                        tabs.getOrNull(pagerState.currentPage) ?: tabs.firstOrNull()
                                            ?: DIYTabs.ESSENTIALS
                                    }

                                SideEffect {
                                    AppTour.enabled = isOnboardingCompleted && !isWhatsNewVisible && !isSearchActive
                                    AppTour.homeTab = if (barAtHome) currentTab else null
                                }

                                val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
                                val searchFocusRequester = remember { FocusRequester() }
                                val pageTab = (barRoute as? AppRoute.TabPage)?.tab
                                val isFreezeSearch = (if (barAtHome) currentTab else pageTab) == DIYTabs.FREEZE
                                val searchQuery = if (isFreezeSearch) freezeSearchQuery else viewModel.searchQuery.value
                                val onSearchQueryChange: (String) -> Unit = {
                                    if (isFreezeSearch) freezeSearchQuery = it else viewModel.onSearchQueryChanged(it, context)
                                }
                                val closeSearch = {
                                    focusManager.clearFocus()
                                    viewModel.onSearchQueryChanged("", context)
                                    freezeSearchQuery = ""
                                    isSearchActive = false
                                }

                                BackHandler(enabled = (isAtHome || pageTab == DIYTabs.FREEZE) && isSearchActive) { closeSearch() }

                                LaunchedEffect(pagerState.currentPage) {
                                    if (isSearchActive) closeSearch()
                                }

                                SharedTransitionLayout(
                                    modifier =
                                        Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .zIndex(1f),
                                ) {
                                    val bottomBarState = rememberSharedContentState(key = "bottom_bar")
                                    val isDetail = !barAtHome
                                    val isTranslationModeActive by com.sameerasw.essentials.translation.TranslationManager.isTranslationModeEnabled
                                    val detailSpec = if (isDetail) bottomBarHost.specFor(barRoute) else null
                                    val detailSearch = detailSpec?.search
                                    val routeTitle =
                                        when (val route = barRoute) {
                                            is AppRoute.FeatureSettings ->
                                                com.sameerasw.essentials.domain.registry.FeatureRegistry.ALL_FEATURES
                                                    .find { it.id == route.featureId }
                                                    ?.let { stringResource(it.title) }
                                                    ?: route.featureId
                                            is AppRoute.PixelSearchbarSettings -> stringResource(R.string.pixel_searchbar_settings_title)
                                            is AppRoute.TabPage -> stringResource(route.tab.displayTitle)
                                            is AppRoute.Wallpaper -> stringResource(R.string.feat_daily_wallpaper_title)
                                            else -> ""
                                        }
                                    val barMode = if (((barAtHome || pageTab == DIYTabs.FREEZE) && isSearchActive) || detailSearch != null) "search" else "bar"
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = detailSpec?.hidden != true,
                                        enter = fadeIn() + slideInVertically { it },
                                        exit = fadeOut() + slideOutVertically { it },
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth(),
                                            contentAlignment = Alignment.BottomCenter,
                                        ) {
                                            AnimatedContent(
                                                targetState = barMode,
                                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                                label = "bottom_bar",
                                            ) { mode ->
                                                val morphBounds =
                                                    if (transition.isRunning) {
                                                        Modifier.sharedBounds(bottomBarState, this@AnimatedContent)
                                                    } else {
                                                        Modifier
                                                    }
                                                if (mode == "search") {
                                                    LaunchedEffect(Unit) { searchFocusRequester.requestFocus() }
                                                    Surface(
                                                        modifier =
                                                            Modifier
                                                                .then(morphBounds)
                                                                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                                                                .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                                                                .fillMaxWidth(),
                                                        shape = SearchBarDefaults.inputFieldShape,
                                                        color = SearchBarDefaults.colors().containerColor,
                                                        shadowElevation = 6.dp,
                                                    ) {
                                                        if (detailSearch != null) {
                                                            SearchBarDefaults.InputField(
                                                                detailSearch.state,
                                                                onSearch = { focusManager.clearFocus() },
                                                                expanded = true,
                                                                onExpandedChange = {},
                                                                modifier = Modifier.focusRequester(searchFocusRequester),
                                                                placeholder = { Text(detailSearch.placeholder, maxLines = 1) },
                                                                leadingIcon = {
                                                                    IconButton(onClick = {
                                                                        HapticUtil.performVirtualKeyHaptic(view)
                                                                        focusManager.clearFocus()
                                                                        detailSearch.onClose()
                                                                    }) {
                                                                        Icon(
                                                                            painter = painterResource(id = R.drawable.rounded_arrow_back_24),
                                                                            contentDescription = stringResource(R.string.content_desc_back),
                                                                        )
                                                                    }
                                                                },
                                                                trailingIcon = {
                                                                    if (detailSearch.state.text.isNotEmpty()) {
                                                                        IconButton(onClick = { detailSearch.state.clearText() }) {
                                                                            Icon(
                                                                                painter = painterResource(id = R.drawable.rounded_close_24),
                                                                                contentDescription = stringResource(R.string.action_clear),
                                                                            )
                                                                        }
                                                                    }
                                                                },
                                                            )
                                                        } else {
                                                        SearchBarDefaults.InputField(
                                                            query = searchQuery,
                                                            onQueryChange = onSearchQueryChange,
                                                            onSearch = {
                                                                focusManager.clearFocus()
                                                                if (isFreezeSearch) freezeSearchSubmitSignal++
                                                            },
                                                            expanded = true,
                                                            onExpandedChange = {},
                                                            modifier = Modifier.focusRequester(searchFocusRequester),
                                                            placeholder = {
                                                                Text(
                                                                    stringResource(if (isFreezeSearch) R.string.search_frozen_apps_placeholder else R.string.search_placeholder),
                                                                    maxLines = 1,
                                                                )
                                                            },
                                                            leadingIcon = {
                                                                IconButton(onClick = {
                                                                    HapticUtil.performVirtualKeyHaptic(view)
                                                                    closeSearch()
                                                                }) {
                                                                    Icon(
                                                                        painter = painterResource(id = R.drawable.rounded_arrow_back_24),
                                                                        contentDescription = stringResource(R.string.content_desc_back),
                                                                    )
                                                                }
                                                            },
                                                            trailingIcon = {
                                                                if (!isFreezeSearch && viewModel.isSearching.value) {
                                                                    LoadingIndicator(modifier = Modifier.size(32.dp))
                                                                } else if (searchQuery.isNotEmpty()) {
                                                                    IconButton(onClick = { onSearchQueryChange("") }) {
                                                                        Icon(
                                                                            painter = painterResource(id = R.drawable.rounded_close_24),
                                                                            contentDescription = stringResource(R.string.action_clear),
                                                                        )
                                                                    }
                                                                }
                                                            },
                                                        )
                                                        }
                                                    }
                                                } else {
                                                    DisposableEffect(isDetail) {
                                                        if (isDetail) splashLogoHandoff.targetBounds = null
                                                        onDispose { splashLogoHandoff.targetBounds = null }
                                                    }
                                                    TourAnchor(TourStep.TOOLBAR to !isDetail, modifier = morphBounds) {
                                                        EssentialsFloatingToolbar(
                                                            selectedIndex = pagerState.currentPage,
                                                            itemSlots = DIYTabs.entries.size,
                                                            onLongClick = { showToolbarConfigSheet = true },
                                                            isCustomizing = showToolbarConfigSheet,
                                                            showLabels = viewModel.isToolbarShowLabels.value && tabs.size <= DIYTabs.MAX_LABELED_TOOLBAR_ITEMS,
                                                            title = if (isDetail) detailSpec?.title ?: routeTitle else null,
                                                            isBeta = isDetail && detailSpec?.isBeta == true,
                                                            onBackClick = if (isDetail) detailSpec?.onBack ?: { navViewModel.pop() } else null,
                                                            onCopyLink =
                                                                if (isDetail) {
                                                                    Destinations.linkTarget(barRoute)?.let { target ->
                                                                        { Destinations.copyLink(view.context, target) }
                                                                    }
                                                                } else {
                                                                    null
                                                                },
                                                        backCollapsed = isDetail && bottomBarHost.dismissProgress >= AppNavTransitions.thresholdProgress,
                                                            items =
                                                                tabs.mapIndexed { index, tab ->
                                                                    ToolbarItem(
                                                                        iconRes = tab.iconRes,
                                                                        labelRes = tab.title,
                                                                        onClick = {
                                                                            HapticUtil.performUIHaptic(view)
                                                                            scope.launch {
                                                                                jumpToTab(index)
                                                                            }
                                                                        },
                                                                        badge =
                                                                            if (tab == DIYTabs.SETTINGS && (isTranslationModeActive || isUpdateAvailable)) {
                                                                                { SettingsTabBadge(isTranslationModeActive) }
                                                                            } else if (WhatsNewState.isNewFeature(WhatsNewRegistry.tabId(tab))) {
                                                                                { Badge(modifier = Modifier.offset(x = (-4).dp, y = 4.dp), containerColor = LocalContentColor.current) }
                                                                            } else {
                                                                                null
                                                                            },
                                                                        iconScale = if (tab == DIYTabs.ESSENTIALS) 1.2f else 1f,
                                                                        onIconPlaced = if (tab == DIYTabs.ESSENTIALS) { bounds -> splashLogoHandoff.targetBounds = bounds } else null,
                                                                        iconAlpha = if (tab == DIYTabs.ESSENTIALS) { { splashLogoHandoff.toolbarLogoAlpha.floatValue } } else null,
                                                                        iconSlot = if (tab == DIYTabs.ESSENTIALS) { { splashLogoHandoff.toolbarLogoSlot.floatValue } } else null,
                                                                        tourSteps =
                                                                            if (tab == DIYTabs.SETTINGS) {
                                                                                listOf(TourStep.DESIGN_SWITCH to (!isDetail && UiDesignState.isSamsung && UiDesignState.resolved == UiDesign.ONE_UI))
                                                                            } else {
                                                                                emptyList()
                                                                            },
                                                                        effect =
                                                                            when (tab) {
                                                                                DIYTabs.ESSENTIALS -> ToolbarIconEffect.LOGO
                                                                                DIYTabs.FREEZE -> ToolbarIconEffect.REVEAL
                                                                                DIYTabs.YOUR_ANDROID -> ToolbarIconEffect.SHAKE
                                                                                DIYTabs.DIY -> ToolbarIconEffect.FILL
                                                                                DIYTabs.MODES -> ToolbarIconEffect.SHINE
                                                                                DIYTabs.SETTINGS -> ToolbarIconEffect.SPIN
                                                                            },
                                                                    )
                                                                },
                                                            floatingActionButton = {
                                                                var fabCenter by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
                                                                Box(
                                                                    Modifier.onGloballyPositioned { fabCenter = it.boundsInRoot().center },
                                                                ) {
                                                                    TourAnchor(
                                                                        TourStep.SEARCH_FAB to (!isDetail && currentTab == DIYTabs.ESSENTIALS),
                                                                        TourStep.BUG_REPORT_FAB to (!isDetail && currentTab == DIYTabs.SETTINGS),
                                                                        TourStep.HELP_FAB to (isDetail && detailSpec?.fabIconRes == null),
                                                                    ) {
                                                                        FloatingActionButton(
                                                                            onClick = {
                                                                                HapticUtil.performVirtualKeyHaptic(view)
                                                                                if (isDetail) {
                                                                                    (detailSpec?.fabAction ?: detailSpec?.onHelpClick)?.invoke()
                                                                                } else when (currentTab) {
                                                                                    DIYTabs.ESSENTIALS -> {
                                                                                        AppRipple.fire(fabCenter)
                                                                                        isSearchActive = true
                                                                                    }

                                                                                    DIYTabs.YOUR_ANDROID -> {
                                                                                        if (gitHubUser != null) {
                                                                                            showFabProfileMenu = true
                                                                                        } else {
                                                                                            showGitHubAuthSheet = true
                                                                                        }
                                                                                    }

                                                                                    DIYTabs.SETTINGS -> {
                                                                                        showBugReportSheet = true
                                                                                    }

                                                                                    DIYTabs.FREEZE -> {
                                                                                        AppRipple.fire(fabCenter)
                                                                                        isSearchActive = true
                                                                                    }

                                                                                    DIYTabs.DIY -> {
                                                                                        showNewAutomationSheet = true
                                                                                    }

                                                                                    DIYTabs.MODES -> {
                                                                                        showNewModeSheet = true
                                                                                    }
                                                                                }
                                                                            },
                                                                            containerColor = fabContainerColor(),
                                                                            contentColor = fabContentColor(),
                                                                            shape = MaterialTheme.shapes.large,
                                                                            elevation =
                                                                                androidx.compose.material3.FloatingActionButtonDefaults.elevation(
                                                                                    0.dp,
                                                                                    0.dp,
                                                                                    0.dp,
                                                                                    0.dp,
                                                                                ),
                                                                        ) {
                                                                            val fabKey: Any = if (isDetail) "detail:${detailSpec?.fabIconRes}" else currentTab
                                                                            AnimatedContent(
                                                                                targetState = fabKey,
                                                                                transitionSpec = {
                                                                                    (fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.6f)) togetherWith
                                                                                        (fadeOut() + androidx.compose.animation.scaleOut(targetScale = 0.6f))
                                                                                },
                                                                                label = "fab_icon",
                                                                            ) { key ->
                                                                                if (key !is DIYTabs) {
                                                                                    Icon(
                                                                                        painter = painterResource(id = detailSpec?.fabIconRes ?: R.drawable.rounded_help_24),
                                                                                        contentDescription = detailSpec?.fabContentDescription ?: stringResource(R.string.action_help_guide),
                                                                                    )
                                                                                } else {
                                                                                    when (key) {
                                                                                        DIYTabs.ESSENTIALS -> {
                                                                                            Icon(
                                                                                                painter = painterResource(id = R.drawable.rounded_search_24),
                                                                                                contentDescription = stringResource(R.string.label_search_content_description),
                                                                                            )
                                                                                        }

                                                                                        DIYTabs.YOUR_ANDROID -> {
                                                                                            if (gitHubUser != null) {
                                                                                                coil.compose.AsyncImage(
                                                                                                    model = gitHubUser!!.avatarUrl,
                                                                                                    contentDescription = stringResource(R.string.action_profile),
                                                                                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                                                                                    modifier =
                                                                                                        Modifier
                                                                                                            .size(24.dp)
                                                                                                            .clip(androidx.compose.foundation.shape.CircleShape),
                                                                                                    placeholder = painterResource(id = R.drawable.brand_github),
                                                                                                    error = painterResource(id = R.drawable.brand_github),
                                                                                                )
                                                                                            } else {
                                                                                                Icon(
                                                                                                    painter = painterResource(id = R.drawable.brand_github),
                                                                                                    contentDescription = stringResource(R.string.action_sign_in_github),
                                                                                                )
                                                                                            }
                                                                                        }

                                                                                        DIYTabs.SETTINGS -> {
                                                                                            Icon(
                                                                                                painter = painterResource(id = R.drawable.rounded_bug_report_24),
                                                                                                contentDescription = stringResource(R.string.action_report_bug),
                                                                                            )
                                                                                        }

                                                                                        DIYTabs.FREEZE -> {
                                                                                            Icon(
                                                                                                painter = painterResource(id = R.drawable.rounded_search_24),
                                                                                                contentDescription = stringResource(R.string.label_search_content_description),
                                                                                            )
                                                                                        }

                                                                                        DIYTabs.DIY -> {
                                                                                            Icon(
                                                                                                painter = painterResource(id = R.drawable.rounded_add_24),
                                                                                                contentDescription = stringResource(R.string.diy_editor_new_title),
                                                                                            )
                                                                                        }

                                                                                        DIYTabs.MODES -> {
                                                                                            Icon(
                                                                                                painter = painterResource(id = R.drawable.rounded_add_24),
                                                                                                contentDescription = stringResource(R.string.action_new_mode),
                                                                                            )
                                                                                        }
                                                                                    }
                                                                                }
                                                                            }
                                                                        }
                                                                    }

                                                                    if (((!isDetail && currentTab == DIYTabs.YOUR_ANDROID) || pageTab == DIYTabs.YOUR_ANDROID) && gitHubUser != null) {
                                                                        SegmentedDropdownMenu(
                                                                            expanded = showFabProfileMenu,
                                                                            onDismissRequest = { showFabProfileMenu = false },
                                                                        ) {
                                                                            SegmentedDropdownMenuItem(
                                                                                text = { Text(gitHubUser!!.name ?: gitHubUser!!.login) },
                                                                                onClick = { showFabProfileMenu = false },
                                                                                leadingIcon = {
                                                                                    Icon(
                                                                                        painter = painterResource(id = R.drawable.brand_github),
                                                                                        contentDescription = null,
                                                                                    )
                                                                                },
                                                                            )
                                                                            SegmentedDropdownMenuItem(
                                                                                text = { TranslatableText(R.string.action_sign_out) },
                                                                                onClick = {
                                                                                    gitHubAuthViewModel.signOut(context)
                                                                                    showFabProfileMenu = false
                                                                                },
                                                                                leadingIcon = {
                                                                                    Icon(
                                                                                        painter = painterResource(id = R.drawable.rounded_logout_24),
                                                                                        contentDescription = null,
                                                                                    )
                                                                                },
                                                                            )
                                                                        }
                                                                    }

                                                                }
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                val isMotionBlurEnabled by viewModel.isMotionBlurEnabled

                                val bottomBlurHeight by androidx.compose.animation.core.animateDpAsState(
                                    targetValue =
                                        when {
                                            isAtHome -> 130.dp
                                            topRoute is AppRoute.Wallpaper -> 0.dp
                                            else -> bottomBarHost.specFor(topRoute)?.bottomBlurHeight ?: 150.dp
                                        },
                                    label = "bottom_blur_height",
                                )
                                val bottomBlurHeightPx = with(androidx.compose.ui.platform.LocalDensity.current) { bottomBlurHeight.toPx() }

                                CompositionLocalProvider(
                                    LocalSelectedFeatureIds provides if (paneLayout != null) backStack.openFeatureIds() else emptySet(),
                                    LocalOpenAutomationId provides
                                        if (paneLayout != null) (topRoute as? AppRoute.AutomationEditor)?.automationId else null,
                                ) {
                                    AppNavTransitions.TrackPredictiveBackRelease()
                                    AppNavDisplay(
                                        backStack = backStack,
                                        modifier =
                                            Modifier
                                                .fillMaxSize()
                                                .liquidRipple(
                                                    trigger = AppRipple.trigger,
                                                    origin = AppRipple.origin,
                                                    enabled = viewModel.isRippleEnabled.value,
                                                    durationMillis = 2800,
                                                    amplitudeDp = 34f,
                                                    frequency = 12f,
                                                    decay = 4.5f,
                                                    speedDp = 1400f,
                                                )
                                                .progressiveBlur(
                                                    blurRadius = if (isBlurEnabled) 40f else 0f,
                                                    height = bottomBlurHeightPx,
                                                    direction = BlurDirection.BOTTOM,
                                                ),
                                        onBack = { navViewModel.pop() },
                                        sceneStrategies = listOf(paneStrategy),
                                        entryDecorators =
                                            listOf(
                                                rememberSaveableStateHolderNavEntryDecorator(),
                                                rememberViewModelStoreNavEntryDecorator(),
                                                remember { AppNavTransitions.predictiveBackDecorator<AppRoute>() },
                                            ),
                                        transitionSpec = {
                                            if (initialState is TwoPaneScene || targetState is TwoPaneScene) AppNavTransitions.paneFade() else AppNavTransitions.push()
                                        },
                                        popTransitionSpec = {
                                            if (initialState is TwoPaneScene || targetState is TwoPaneScene) AppNavTransitions.paneFade() else AppNavTransitions.pop()
                                        },
                                        predictivePopTransitionSpec = { swipeEdge ->
                                            if (initialState is TwoPaneScene || targetState is TwoPaneScene) AppNavTransitions.paneFade() else AppNavTransitions.predictivePop(swipeEdge)
                                        },
                                        entryProvider =
                                            entryProvider<AppRoute> {
                                                entry<AppRoute.Home>(metadata = mapOf(ROUTE_METADATA_KEY to AppRoute.Home)) {
                                                    UnderlayBlur(route = AppRoute.Home, backStack = backStack, lastNavWasPop = navViewModel.lastNavWasPop) {
                                                        androidx.compose.runtime.CompositionLocalProvider(
                                                            androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner provides this@MainActivity,
                                                        ) {
                                                            HorizontalPager(
                                                                state = pagerState,
                                                                modifier =
                                                                    Modifier
                                                                        .fillMaxSize()
                                                                        .scale(1f - (backProgress.value * 0.05f))
                                                                        .alpha(1f - (backProgress.value * 0.3f))
                                                                        .graphicsLayer {
                                                                            val p = tabSwitchProgress.value
                                                                            alpha = p.coerceIn(0f, 1f)
                                                                            translationX = (1f - p) * tabSwitchDirection * 48.dp.toPx()
                                                                            val sc = 0.96f + 0.04f * p
                                                                            scaleX = sc
                                                                            scaleY = sc
                                                                        }
                                                                        .scrollMotionBlur(pagerState, enabled = isMotionBlurEnabled),
                                                                userScrollEnabled = isSwipeTabsEnabled && !isSearchActive && isAtHome,
                                                                key = { currentTabs.getOrNull(it)?.name ?: "page_$it" },
                                                            ) { targetPage ->
                                                                val statusBarHeight =
                                                                    WindowInsets.statusBars
                                                                        .asPaddingValues()
                                                                        .calculateTopPadding()
                                                                val topContentPadding = statusBarHeight
                                                                val bottomToolbarPadding = 150.dp
                                                                val contentPadding =
                                                                    PaddingValues(
                                                                        top = topContentPadding,
                                                                        bottom = bottomToolbarPadding,
                                                                        start = 16.dp,
                                                                        end = 16.dp,
                                                                    )

                                                                currentTabs.getOrNull(targetPage)?.let { tabContent(it, contentPadding) }
                                                            }
                                                        }
                                                    }
                                                }
                                                entry<AppRoute.TabPage>(metadata = { mapOf(ROUTE_METADATA_KEY to it) }) { route ->
                                                    UnderlayBlur(route = route, backStack = backStack, lastNavWasPop = navViewModel.lastNavWasPop) {
                                                        Box(
                                                            modifier =
                                                                Modifier
                                                                    .fillMaxSize()
                                                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                                                        ) {
                                                            CompositionLocalProvider(
                                                                LocalViewModelStoreOwner provides this@MainActivity,
                                                            ) {
                                                                tabContent(
                                                                    route.tab,
                                                                    PaddingValues(
                                                                        top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
                                                                        bottom = 150.dp,
                                                                        start = 16.dp,
                                                                        end = 16.dp,
                                                                    ),
                                                                )
                                                            }
                                                            ProvideBottomBar(
                                                                route = route,
                                                                spec =
                                                                    BottomBarSpec(
                                                                        title = stringResource(route.tab.displayTitle),
                                                                        onBack = { navViewModel.pop() },
                                                                        onHelpClick = { helpTab = route.tab },
                                                                        fabIconRes =
                                                                            when (route.tab) {
                                                                                DIYTabs.FREEZE -> R.drawable.rounded_search_24
                                                                                DIYTabs.DIY -> R.drawable.rounded_add_24
                                                                                DIYTabs.MODES -> R.drawable.rounded_add_24
                                                                                DIYTabs.YOUR_ANDROID -> R.drawable.brand_github
                                                                                else -> null
                                                                            },
                                                                        fabContentDescription =
                                                                            when (route.tab) {
                                                                                DIYTabs.FREEZE -> stringResource(R.string.label_search_content_description)
                                                                                DIYTabs.DIY -> stringResource(R.string.diy_editor_new_title)
                                                                                DIYTabs.MODES -> stringResource(R.string.action_new_mode)
                                                                                DIYTabs.YOUR_ANDROID ->
                                                                                    stringResource(if (gitHubUser != null) R.string.action_profile else R.string.action_sign_in_github)
                                                                                else -> null
                                                                            },
                                                                        fabAction =
                                                                            when (route.tab) {
                                                                                DIYTabs.FREEZE -> { { isSearchActive = true } }
                                                                                DIYTabs.DIY -> { { showNewAutomationSheet = true } }
                                                                                DIYTabs.MODES -> { { showNewModeSheet = true } }
                                                                                DIYTabs.YOUR_ANDROID -> {
                                                                                    {
                                                                                        if (gitHubUser != null) {
                                                                                            showFabProfileMenu = true
                                                                                        } else {
                                                                                            showGitHubAuthSheet = true
                                                                                        }
                                                                                    }
                                                                                }
                                                                                else -> null
                                                                            },
                                                                    ),
                                                            )
                                                        }
                                                    }
                                                }
                                                entry<AppRoute.PixelSearchbarSettings>(metadata = { mapOf(ROUTE_METADATA_KEY to it) }) { route ->
                                                    UnderlayBlur(route = route, backStack = backStack, lastNavWasPop = navViewModel.lastNavWasPop) {
                                                        Box(
                                                            modifier =
                                                                Modifier
                                                                    .fillMaxSize()
                                                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                                                        ) {
                                                            com.sameerasw.essentials.ui.activities.PixelSearchbarSettingsScreen(
                                                                highlightSetting = route.highlightSetting,
                                                                onBack = { navViewModel.pop() },
                                                            )
                                                        }
                                                    }
                                                }
                                                entry<AppRoute.Wallpaper>(metadata = { mapOf(ROUTE_METADATA_KEY to it) }) { route ->
                                                    UnderlayBlur(route = route, backStack = backStack, lastNavWasPop = navViewModel.lastNavWasPop) {
                                                        Box(
                                                            modifier =
                                                                Modifier
                                                                    .fillMaxSize()
                                                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                                                        ) {
                                                            com.sameerasw.essentials.ui.activities.WallpaperRouteScreen(
                                                                route = route,
                                                                onBack = { navViewModel.pop() },
                                                            )
                                                        }
                                                    }
                                                }
                                                entry<AppRoute.AutomationEditor>(metadata = { mapOf(ROUTE_METADATA_KEY to it) }) { route ->
                                                    UnderlayBlur(route = route, backStack = backStack, lastNavWasPop = navViewModel.lastNavWasPop) {
                                                        Box(
                                                            modifier =
                                                                Modifier
                                                                    .fillMaxSize()
                                                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                                                        ) {
                                                            com.sameerasw.essentials.ui.activities.AutomationEditorScreen(
                                                                route = route,
                                                                onBack = { navViewModel.pop() },
                                                            )
                                                        }
                                                    }
                                                }
                                                entry<AppRoute.ModeEditor>(metadata = { mapOf(ROUTE_METADATA_KEY to it) }) { route ->
                                                    UnderlayBlur(route = route, backStack = backStack, lastNavWasPop = navViewModel.lastNavWasPop) {
                                                        ModeEditorScreen(
                                                            route = route,
                                                            onBack = { navViewModel.pop() },
                                                        )
                                                    }
                                                }
                                                entry<AppRoute.FeatureSettings>(metadata = { mapOf(ROUTE_METADATA_KEY to it) }) { route ->
                                                    UnderlayBlur(route = route, backStack = backStack, lastNavWasPop = navViewModel.lastNavWasPop) {
                                                        Box(
                                                            modifier =
                                                                Modifier
                                                                    .fillMaxSize()
                                                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                                                        ) {
                                                            FeatureSettingsScreen(
                                                                route = route,
                                                                onBack = { navViewModel.pop() },
                                                                importConfig =
                                                                    navViewModel.pendingConfig?.takeIf {
                                                                        it.featureId == route.featureId && backStack.lastOrNull() == route
                                                                    },
                                                                onImportClosed = { navViewModel.pendingConfig = null },
                                                            )
                                                        }
                                                    }
                                                }
                                            },
                                    )
                                }
                            }
                        }

                        com.sameerasw.essentials.ui.components.SeasonalEffectsOverlay(Modifier.fillMaxSize())

                        androidx.compose.animation.AnimatedVisibility(
                            visible = !isOnboardingCompleted || isWhatsNewVisible,
                            enter = fadeIn() + slideInVertically { it },
                            exit = fadeOut() + slideOutVertically { it },
                        ) {
                            DisposableEffect(Unit) {
                                onDispose { splashLogoHandoff.welcomeBounds = null }
                            }
                            WelcomeScreen(
                                viewModel = viewModel,
                                isWhatsNewFlow = isWhatsNewVisible,
                                onLogoPlaced = { splashLogoHandoff.welcomeBounds = it },
                                logoAlpha = { splashLogoHandoff.welcomeLogoAlpha.floatValue },
                                onBeginClick = {
                                    if (isWhatsNewVisible) {
                                        viewModel.completeWhatsNew()
                                    } else {
                                        viewModel.setOnboardingCompleted(true, context)
                                    }
                                },
                            )
                        }
                    }
                    // Mark app as ready after a short delay to ensure first frame is painted
                    LaunchedEffect(Unit) {
                        kotlinx.coroutines.delay(100)
                        isAppReady = true
                    }
                }
            }
        }
    }

    private var skipNextResumeCheck = true

    override fun onResume() {
        super.onResume()
        if (skipNextResumeCheck) skipNextResumeCheck = false else viewModel.check(this)
        pendingDeepLink?.let { target ->
            pendingDeepLink = null
            if (target is DeepLinkTarget.Config) {
                navViewModel.galleryConfigId = target.configId
            } else {
                Destinations.openDeepLink(this, target) { navViewModel.navigate(it) }
            }
        }
    }

    private fun openGalleryConfig(config: ParsedConfig) {
        navViewModel.galleryConfigId = null
        Destinations.openDeepLink(this, DeepLinkTarget.Feature(config.featureId)) {
            navViewModel.navigate(it)
            navViewModel.pendingConfig = config
        }
    }

    private fun queueDeepLink(intent: Intent?) {
        val raw = intent?.getStringExtra(DeepLinks.EXTRA_URI) ?: return
        intent.removeExtra(DeepLinks.EXTRA_URI)
        val target = DeepLinks.parse(Uri.parse(raw))
        if (target == null) {
            Toast.makeText(this, R.string.deep_link_unsupported, Toast.LENGTH_LONG).show()
        } else {
            pendingDeepLink = target
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        Log.d("MainActivity", "onNewIntent with action: ${intent.action}")
        AppRoutes.fromIntent(intent)?.let { navViewModel.navigate(it) }
        queueDeepLink(intent)
        handleLocationIntent(intent)
    }

    override fun startActivity(
        intent: Intent,
        options: Bundle?,
    ) {
        val route = AppRoutes.fromIntent(intent)
        if (route != null && intent.component?.className != MainActivity::class.java.name) {
            navViewModel.navigate(route)
            return
        }
        super.startActivity(intent, options)
    }

    private fun handleLocationIntent(intent: Intent?) {
        intent?.let {
            if (locationViewModel.handleIntent(it)) {
                val settingsIntent =
                    Intent(this, FeatureSettingsActivity::class.java).apply {
                        putExtra("feature", "Location reached")
                    }
                startActivity(settingsIntent)
            }
        }
    }
}

private class TabsHolder(
    var tabs: List<DIYTabs>,
)

@Composable
private fun SettingsTabBadge(isTranslationMode: Boolean) {
    if (isTranslationMode) {
        Badge(
            modifier = Modifier.size(18.dp),
            containerColor = MaterialTheme.colorScheme.tertiary,
            contentColor = MaterialTheme.colorScheme.onTertiary,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.rounded_translate_24),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().padding(2.dp),
            )
        }
    } else {
        Badge(
            modifier = Modifier.size(18.dp),
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
        ) {
            val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.update_motion))
            val progress by animateLottieCompositionAsState(
                composition = composition,
                iterations = LottieConstants.IterateForever,
            )
            val onErrorColor = MaterialTheme.colorScheme.onError
            val dynamicProperties =
                rememberLottieDynamicProperties(
                    rememberLottieDynamicProperty(
                        property = LottieProperty.COLOR_FILTER,
                        value = PorterDuffColorFilter(onErrorColor.toArgb(), PorterDuff.Mode.SRC_ATOP),
                        keyPath = arrayOf("**"),
                    ),
                )
            LottieAnimation(
                composition = composition,
                progress = { progress },
                dynamicProperties = dynamicProperties,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
