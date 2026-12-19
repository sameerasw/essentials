/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - Wallpaper
 * File: WallpaperScreen.kt
 * Description: UI component and settings composable for Wallpaper feature domain.
 */

package com.sameerasw.essentials.ui.composables.wallpaper

import android.R as AndroidR
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect as AndroidRect
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.rememberAsyncImagePainter
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Scale
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.registry.PermissionRegistry
import com.sameerasw.essentials.services.LiveWallpaperClock
import com.sameerasw.essentials.services.LiveWallpaperService
import com.sameerasw.essentials.services.handlers.WallpaperDockBridge
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.activities.WallpaperStagingActivity
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenu
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenuItem
import com.sameerasw.essentials.ui.core.cards.ConfigPickerItem
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.controls.Switch
import com.sameerasw.essentials.ui.core.pickers.SegmentedPicker
import com.sameerasw.essentials.ui.core.sheets.AppSelectionSheet
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.ui.core.sheets.PermissionItem
import com.sameerasw.essentials.ui.core.sheets.PermissionsBottomSheet
import com.sameerasw.essentials.ui.modifiers.BlurDirection
import com.sameerasw.essentials.ui.modifiers.CopyLinkHost
import com.sameerasw.essentials.ui.modifiers.CopyLinkMenuItem
import com.sameerasw.essentials.ui.modifiers.LocalHighlightSetting
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.ui.modifiers.rememberCopyLinkAction
import com.sameerasw.essentials.ui.modifiers.progressiveBlur
import com.sameerasw.essentials.ui.modifiers.scrollMotionBlur
import com.sameerasw.essentials.ui.modifiers.whatsNewFeature
import com.sameerasw.essentials.ui.modifiers.whatsNewSetting
import com.sameerasw.essentials.ui.navigation.AppRoute
import com.sameerasw.essentials.ui.navigation.BottomBarSpec
import com.sameerasw.essentials.ui.navigation.ProvideBottomBar
import com.sameerasw.essentials.utils.AnimatedWallpaper
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.PermissionUtils
import com.sameerasw.essentials.utils.WallpaperClockPlacement
import com.sameerasw.essentials.utils.WallpaperSubjectUtil
import com.sameerasw.essentials.viewmodels.MainViewModel
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WallpaperScreen(
    route: AppRoute,
    onBack: () -> Unit,
    viewModel: MainViewModel,
    initialTab: String = "daily",
) {
    val context = LocalContext.current
    val view = LocalView.current
    val repository = remember { SettingsRepository(context) }
    val coroutineScope = rememberCoroutineScope()

    val wallpaperInfo by viewModel.dailyWallpaperInfo
    val isLoading by viewModel.isWallpaperLoading
    val isBlurEnabled by viewModel.isBlurEnabled
    val isAutoUpdateEnabled by viewModel.isDailyWallpaperAutoUpdateEnabled
    val dailyWallpaperAutoUpdateTime by viewModel.dailyWallpaperAutoUpdateTime
    val isDailyWallpaperShowLastTime by viewModel.isDailyWallpaperShowLastTime


    // Live Wallpaper Settings State
    var availableVideos by remember { mutableStateOf(repository.getLiveWallpaperAvailableVideos()) }
    var selectedVideo by remember { mutableStateOf(repository.getLiveWallpaperSelectedVideo()) }
    var playbackTrigger by remember { mutableStateOf(repository.getLiveWallpaperPlaybackTrigger()) }
    var loopEnabled by remember { mutableStateOf(repository.isLiveWallpaperLoopEnabled()) }
    var progressiveBlurEnabled by remember { mutableStateOf(repository.isLiveWallpaperProgressiveBlurEnabled()) }
    var liveImageSource by remember { mutableStateOf(repository.getLiveWallpaperImageSource()) }
    var liveCustomImage by remember { mutableStateOf(LiveWallpaperService.customImageFile(context)) }
    var zoomEffectEnabled by remember { mutableStateOf(repository.isLiveWallpaperZoomEffectEnabled()) }
    var dockEnabled by remember { mutableStateOf(repository.isLiveWallpaperDockEnabled()) }
    var dockPaddingX by remember { mutableFloatStateOf(repository.getLiveWallpaperDockPaddingX()) }
    var dockPaddingY by remember { mutableFloatStateOf(repository.getLiveWallpaperDockPaddingY()) }
    var dockOpacity by remember { mutableFloatStateOf(repository.getLiveWallpaperDockOpacity()) }
    var dockCornerRadius by remember { mutableFloatStateOf(repository.getLiveWallpaperDockCornerRadius()) }
    var glassBlur by remember { mutableFloatStateOf(repository.getLiveWallpaperGlassBlur()) }
    var glassStrongTint by remember { mutableStateOf(repository.isLiveWallpaperGlassStrongTint()) }
    var clockEnabled by remember { mutableStateOf(repository.isLiveWallpaperClockEnabled()) }
    var clockSize by remember { mutableFloatStateOf(repository.getLiveWallpaperClockSize()) }
    var clockWeight by remember { mutableFloatStateOf(repository.getLiveWallpaperClockWeight()) }
    var clockWidth by remember { mutableFloatStateOf(repository.getLiveWallpaperClockWidth()) }
    var clockRound by remember { mutableFloatStateOf(repository.getLiveWallpaperClockRound()) }
    var clock24h by remember { mutableStateOf(repository.isLiveWallpaperClock24h()) }
    var clockPosition by remember { mutableFloatStateOf(repository.getLiveWallpaperClockPosition()) }
    var clockHorizontalPosition by remember { mutableFloatStateOf(repository.getLiveWallpaperClockHorizontalPosition()) }
    var clockStretch by remember { mutableFloatStateOf(repository.getLiveWallpaperClockStretch()) }
    var clockLetterSpacing by remember { mutableFloatStateOf(repository.getLiveWallpaperClockLetterSpacing()) }
    var clockSlant by remember { mutableFloatStateOf(repository.getLiveWallpaperClockSlant()) }
    var clockGrade by remember { mutableFloatStateOf(repository.getLiveWallpaperClockGrade()) }
    var clockBehindSubject by remember { mutableStateOf(repository.isLiveWallpaperClockBehindSubject()) }
    var clockAutoPosition by remember { mutableStateOf(repository.isLiveWallpaperClockAutoPosition()) }
    var isSubjectModelInstalling by remember { mutableStateOf(false) }
    val isSubjectSupported = remember { WallpaperSubjectUtil.isSupported(context) }
    var sheetTopPx by remember { mutableFloatStateOf(Float.NaN) }
    val clockNow by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            value = System.currentTimeMillis()
        }
    }
    val clockText = LiveWallpaperClock.format(clock24h, Date(clockNow))
    val liveDockBounds by WallpaperDockBridge.bounds.collectAsState()
    var isAccessibilityGranted by remember { mutableStateOf(PermissionUtils.isAccessibilityServiceEnabled(context)) }
    var showDockPermissionSheet by remember { mutableStateOf(false) }
    var progressiveBlurHeight by remember { mutableFloatStateOf(repository.getLiveWallpaperProgressiveBlurHeight()) }
    var applyHome by remember { mutableStateOf(repository.getDailyWallpaperApplyHome()) }
    var applyLock by remember { mutableStateOf(repository.getDailyWallpaperApplyLock()) }

    var showHelpSheet by remember { mutableStateOf(false) }
    val linkedSetting = LocalHighlightSetting.current
    var showSettingsSheet by remember { mutableStateOf(linkedSetting?.startsWith("live_wallpaper_") == true) }
    var expandedLiveSection by rememberSaveable {
        mutableStateOf<String?>(
            when {
                linkedSetting == null -> null
                linkedSetting.startsWith("live_wallpaper_dock") -> LIVE_SECTION_DOCK
                linkedSetting.startsWith("live_wallpaper_clock") -> LIVE_SECTION_CLOCK
                linkedSetting in setOf("live_wallpaper_progressive_blur", "live_wallpaper_blur_height", "live_wallpaper_zoom_effect") -> LIVE_SECTION_BLUR
                else -> null
            },
        )
    }
    val settingsSheetScroll = rememberScrollState()
    var isDailyLivePreviewExpanded by remember { mutableStateOf(false) }

    val pagerState =
        rememberPagerState(
            initialPage =
                when (initialTab) {
                    "live" -> 1
                    "music" -> 2
                    else -> 0
                },
            pageCount = { 3 },
        )
    val showLivePreview =
        isDailyLivePreviewExpanded &&
            pagerState.currentPage == 1 &&
            selectedVideo == SettingsRepository.LIVE_WALLPAPER_DAILY_IMAGE &&
            (wallpaperInfo != null || liveImageSource == SettingsRepository.LIVE_WALLPAPER_SOURCE_CUSTOM)
    val liveImageModel: Any? =
        if (liveImageSource == SettingsRepository.LIVE_WALLPAPER_SOURCE_CUSTOM && liveCustomImage != null) {
            liveCustomImage
        } else {
            wallpaperInfo?.urlMobile
        }

    val customImagePicker =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
            onResult = { uri ->
                if (uri == null) return@rememberLauncherForActivityResult
                coroutineScope.launch {
                    val saved = withContext(Dispatchers.IO) { LiveWallpaperService.saveCustomImage(context, uri) }
                    if (saved == null) {
                        Toast.makeText(context, R.string.live_wallpaper_custom_image_failed, Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    liveCustomImage = saved
                    liveImageSource = SettingsRepository.LIVE_WALLPAPER_SOURCE_CUSTOM
                    repository.setLiveWallpaperImageSource(SettingsRepository.LIVE_WALLPAPER_SOURCE_CUSTOM)
                    repository.bumpLiveWallpaperCustomImageVersion()
                }
            },
        )

    val pickerLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
            onResult = { uri ->
                if (uri == null) return@rememberLauncherForActivityResult
                coroutineScope.launch {
                    if (withContext(Dispatchers.IO) { AnimatedWallpaper.isStill(context, uri) }) {
                        val saved = withContext(Dispatchers.IO) { LiveWallpaperService.saveCustomImage(context, uri) }
                        if (saved == null) {
                            Toast.makeText(context, R.string.live_wallpaper_custom_image_failed, Toast.LENGTH_SHORT).show()
                            return@launch
                        }
                        liveCustomImage = saved
                        liveImageSource = SettingsRepository.LIVE_WALLPAPER_SOURCE_CUSTOM
                        repository.setLiveWallpaperImageSource(SettingsRepository.LIVE_WALLPAPER_SOURCE_CUSTOM)
                        repository.bumpLiveWallpaperCustomImageVersion()
                        selectedVideo = SettingsRepository.LIVE_WALLPAPER_DAILY_IMAGE
                        repository.saveLiveWallpaperSelectedVideo(SettingsRepository.LIVE_WALLPAPER_DAILY_IMAGE)
                        return@launch
                    }
                    try {
                        context.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                    repository.addLiveWallpaperCustomVideo(uri.toString())
                    availableVideos = repository.getLiveWallpaperAvailableVideos()
                    selectedVideo = uri.toString()
                    repository.saveLiveWallpaperSelectedVideo(uri.toString())
                }
            },
        )

    LaunchedEffect(availableVideos) {
        if (selectedVideo == SettingsRepository.LIVE_WALLPAPER_DEFAULT_VIDEO && availableVideos.isNotEmpty()) {
            val first =
                availableVideos.firstOrNull { it != SettingsRepository.LIVE_WALLPAPER_DEFAULT_VIDEO }
                    ?: availableVideos.firstOrNull()
            if (first != null) {
                selectedVideo = first
                repository.saveLiveWallpaperSelectedVideo(first)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadCachedWallpaper()
        viewModel.fetchTodayWallpaper(context)
    }

    LifecycleResumeEffect(Unit) {
        viewModel.reloadDailyWallpaperAutoUpdateState()
        isAccessibilityGranted = PermissionUtils.isAccessibilityServiceEnabled(context)
        if (isAccessibilityGranted && showDockPermissionSheet) {
            dockEnabled = true
            repository.setLiveWallpaperDockEnabled(true)
        }
        onPauseOrDispose { }
    }

    val density = LocalDensity.current
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topBlurHeightPx = with(density) { (statusBarHeight * 1.15f).toPx() }

    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomBlurHeightPx = with(density) { 150.dp.toPx() }

    val pullRefreshState = rememberPullToRefreshState()

    var lastSwipeHapticBucket by remember { mutableIntStateOf(0) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPageOffsetFraction }
            .collect { offset ->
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

    LaunchedEffect(pagerState) {
        var isFirst = true
        snapshotFlow { pagerState.currentPage }
            .collect {
                if (isFirst) {
                    isFirst = false
                } else {
                    HapticUtil.performHeavyHaptic(view)
                }
            }
    }

    var dailyWallpaperNextAutoUpdateTime by remember { mutableLongStateOf(0L) }
    var dailyWallpaperLastCheckedFormatted by remember { mutableStateOf("") }
    LaunchedEffect(dailyWallpaperAutoUpdateTime) {
        while (true) {
            if (!dailyWallpaperAutoUpdateTime.isNullOrEmpty()) {
                val prevTime =
                    runCatching { LocalDateTime.parse(dailyWallpaperAutoUpdateTime) }.getOrNull()
                if (prevTime != null) {
                    val passedMinutes = Duration.between(prevTime, LocalDateTime.now()).toMinutes()
                    val retryCount =
                        repository.getInt(SettingsRepository.KEY_DAILY_WALLPAPER_RETRY_COUNT, 0)
                    if (passedMinutes >= 0) {
                        if (retryCount in 1..2) {
                            val remainingMinutes = (30L - passedMinutes).coerceAtLeast(0L)
                            dailyWallpaperNextAutoUpdateTime = remainingMinutes / 60L
                        } else {
                            val cycleMinutes = passedMinutes % 1440L
                            val remainingMinutes =
                                if (cycleMinutes == 0L && passedMinutes > 0L) 0L else 1440L - cycleMinutes
                            dailyWallpaperNextAutoUpdateTime = remainingMinutes / 60L
                        }
                    } else {
                        dailyWallpaperNextAutoUpdateTime = 24L
                    }

                    dailyWallpaperLastCheckedFormatted =
                        runCatching {
                            prevTime.format(DateTimeFormatter.ofPattern("hh:mm a"))
                        }.getOrDefault("")
                }
            }
            kotlinx.coroutines.delay(60_000L)
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .progressiveBlur(
                    blurRadius = if (isBlurEnabled && !isDailyLivePreviewExpanded) 40f else 0f,
                    height = topBlurHeightPx,
                    direction = BlurDirection.TOP,
                    showGradientOverlay = !isDailyLivePreviewExpanded,
                ),
    ) {
        Row(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = statusBarHeight + 16.dp)
                    .background(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = CircleShape,
                    ).padding(6.dp)
                    .zIndex(3f),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val tabs = listOf(0, 1, 2)
            tabs.forEachIndexed { index, page ->
                ToggleButton(
                    checked = pagerState.currentPage == page,
                    onCheckedChange = {
                        HapticUtil.performUIHaptic(view)
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(page)
                        }
                    },
                    shapes =
                        when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            tabs.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                    modifier =
                        Modifier
                            .size(width = 72.dp, height = 48.dp)
                            .then(if (page == 1) Modifier.whatsNewFeature("LiveWallpaper") else Modifier),
                ) {
                    Icon(
                        painter =
                            painterResource(
                                id =
                                    when (page) {
                                        0 -> R.drawable.rounded_wallpaper_24
                                        1 -> R.drawable.rounded_slow_motion_video_24
                                        else -> R.drawable.rounded_music_note_24
                                    },
                            ),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        val isMotionBlurEnabled by viewModel.isMotionBlurEnabled

        HorizontalPager(
            state = pagerState,
            modifier =
                Modifier
                    .fillMaxSize()
                    .progressiveBlur(
                        blurRadius = if (isBlurEnabled && !isDailyLivePreviewExpanded) 40f else 0f,
                        height = bottomBlurHeightPx,
                        direction = BlurDirection.BOTTOM,
                        showGradientOverlay = !isDailyLivePreviewExpanded,
                    )
                    .scrollMotionBlur(pagerState, enabled = isMotionBlurEnabled),
        ) { page ->
            if (page == 2) {
                WallpaperMusicPage(
                    viewModel = viewModel,
                    isDailyLiveSelected = selectedVideo == SettingsRepository.LIVE_WALLPAPER_DAILY_IMAGE,
                    topPadding = statusBarHeight + 96.dp,
                    bottomPadding = bottomPadding + 120.dp,
                )
            } else if (page == 0) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (wallpaperInfo != null) {
                        SubcomposeAsyncImage(
                            model = wallpaperInfo!!.urlMobile,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            loading = {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.surfaceContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    LoadingIndicator()
                                }
                            },
                            error = {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.surfaceContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.rounded_draw_24),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                        )
                    } else {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isLoading) {
                                LoadingIndicator()
                            }
                        }
                    }

                    PullToRefreshBox(
                        isRefreshing = isLoading,
                        onRefresh = {
                            HapticUtil.performUIHaptic(view)
                            viewModel.fetchTodayWallpaper(context)
                        },
                        state = pullRefreshState,
                        indicator = {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(top = statusBarHeight + 64.dp),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                val scale =
                                    if (isLoading) {
                                        1f
                                    } else {
                                        pullRefreshState.distanceFraction.coerceIn(
                                            0f,
                                            1f,
                                        )
                                    }
                                if (scale > 0f) {
                                    Card(
                                        shape = CircleShape,
                                        colors =
                                            CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            ),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                                        modifier =
                                            Modifier
                                                .size(48.dp)
                                                .graphicsLayer {
                                                    scaleX = scale
                                                    scaleY = scale
                                                    alpha = scale
                                                },
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            LoadingIndicator(
                                                modifier = Modifier.size(36.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                        )
                    }
                }
            } else {
                val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(3),
                        contentPadding =
                            PaddingValues(
                                top = statusBarHeight + 96.dp,
                                bottom = bottomPadding + 180.dp,
                                start = 24.dp,
                                end = 24.dp,
                            ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .scrollMotionBlur(gridState, enabled = isMotionBlurEnabled),
                    ) {
                        item {
                            DailyWallpaperLiveItem(
                                imageUrl = liveImageModel,
                                isSelected = selectedVideo == SettingsRepository.LIVE_WALLPAPER_DAILY_IMAGE,
                                onClick = {
                                    HapticUtil.performCustomHaptic(view, 0.5f)
                                    if (selectedVideo == SettingsRepository.LIVE_WALLPAPER_DAILY_IMAGE) {
                                        isDailyLivePreviewExpanded = true
                                    }
                                    selectedVideo = SettingsRepository.LIVE_WALLPAPER_DAILY_IMAGE
                                    repository.saveLiveWallpaperSelectedVideo(SettingsRepository.LIVE_WALLPAPER_DAILY_IMAGE)
                                },
                            )
                        }

                        item {
                            AddVideoItem(onClick = {
                                HapticUtil.performCustomHaptic(view, 0.5f)
                                pickerLauncher.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageAndVideo,
                                    ),
                                )
                            })
                        }

                        items(availableVideos) { video ->
                            ThumbnailItem(
                                videoName = video,
                                isSelected = video == selectedVideo,
                                onClick = {
                                    HapticUtil.performCustomHaptic(view, 0.5f)
                                    selectedVideo = video
                                    repository.saveLiveWallpaperSelectedVideo(video)
                                },
                                onRemove =
                                    if (context.resources.getIdentifier(
                                            video,
                                            "raw",
                                            context.packageName,
                                        ) == 0
                                    ) {
                                        {
                                            repository.removeLiveWallpaperCustomVideo(video)
                                            availableVideos =
                                                repository.getLiveWallpaperAvailableVideos()
                                            selectedVideo =
                                                repository.getLiveWallpaperSelectedVideo()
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

        if (showDockPermissionSheet) {
            PermissionsBottomSheet(
                onDismissRequest = { showDockPermissionSheet = false },
                featureTitle = R.string.live_wallpaper_dock,
                permissions =
                    listOf(
                        PermissionItem(
                            iconRes = R.drawable.rounded_settings_accessibility_24,
                            title = R.string.perm_accessibility_title,
                            description = R.string.perm_accessibility_desc_common,
                            dependentFeatures = PermissionRegistry.getFeatures("ACCESSIBILITY"),
                            actionLabel = R.string.perm_action_enable,
                            action = { PermissionUtils.openAccessibilitySettings(context) },
                            isGranted = isAccessibilityGranted,
                        ),
                    ),
            )
        }

        BackHandler(enabled = isDailyLivePreviewExpanded) {
            isDailyLivePreviewExpanded = false
        }

        LaunchedEffect(pagerState.currentPage, selectedVideo) {
            if (pagerState.currentPage != 1 || selectedVideo != SettingsRepository.LIVE_WALLPAPER_DAILY_IMAGE) {
                isDailyLivePreviewExpanded = false
            }
        }

        AnimatedVisibility(
            visible = showLivePreview,
            enter = fadeIn(animationSpec = tween(350)) + scaleIn(animationSpec = tween(350), initialScale = 0.92f),
            exit = fadeOut(animationSpec = tween(300)) + scaleOut(animationSpec = tween(300), targetScale = 0.92f),
            modifier = Modifier.zIndex(4f),
        ) {
            LiveWallpaperHomePreview(
                imageUrl = liveImageModel,
                progressiveBlurEnabled = progressiveBlurEnabled,
                progressiveBlurHeight = progressiveBlurHeight,
                showDock = dockEnabled && isAccessibilityGranted && (!showSettingsSheet || expandedLiveSection == LIVE_SECTION_DOCK),
                dockBounds = liveDockBounds,
                dockAnchorCenterYPx = {
                    if (showSettingsSheet && !sheetTopPx.isNaN()) sheetTopPx / 2f else null
                },
                dockPaddingX = dockPaddingX,
                dockPaddingY = dockPaddingY,
                dockCornerRadius = dockCornerRadius,
                showClock = clockEnabled && (!showSettingsSheet || expandedLiveSection == LIVE_SECTION_CLOCK),
                clockText = clockText,
                clockStyle =
                    LiveWallpaperClock.Style(
                        sizePx = with(density) { clockSize.dp.toPx() },
                        weight = clockWeight,
                        width = clockWidth,
                        round = clockRound,
                        grade = clockGrade,
                        slant = clockSlant,
                        stretch = clockStretch,
                        letterSpacing = clockLetterSpacing,
                        xFraction = clockHorizontalPosition,
                        yFraction = clockPosition,
                    ),
                glassOpacity = dockOpacity,
                glassBlur = glassBlur,
                glassStrongTint = glassStrongTint,
                clockBehindSubject = clockBehindSubject && isSubjectSupported,
                clockAutoPosition = clockAutoPosition,
                onTap = {
                    HapticUtil.performUIHaptic(view)
                    isDailyLivePreviewExpanded = false
                },
            )
        }

        AnimatedVisibility(
            visible = (pagerState.currentPage == 0 && wallpaperInfo != null) || pagerState.currentPage == 1,
            enter =
                fadeIn(animationSpec = tween(400)) +
                    slideInVertically(
                        animationSpec =
                            tween(
                                400,
                            ),
                    ) { it / 2 },
            exit =
                fadeOut(animationSpec = tween(400)) +
                    slideOutVertically(
                        animationSpec =
                            tween(
                                400,
                            ),
                    ) { it / 2 },
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 96.dp + bottomPadding)
                    .zIndex(2f),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                SplitButtonLayout(
                    leadingButton = {
                        SplitButtonDefaults.LeadingButton(
                            onClick = {
                                if (pagerState.currentPage == 0) {
                                    HapticUtil.performHeavyHaptic(view)
                                    wallpaperInfo?.urlMobile?.let { url ->
                                        viewModel.applyWallpaper(context, url) { success ->
                                            if (!success) {
                                                Toast
                                                    .makeText(
                                                        context,
                                                        R.string.label_wallpaper_apply_failed,
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                            }
                                        }
                                    }
                                } else {
                                    HapticUtil.performCustomHaptic(view, 0.8f)
                                    com.sameerasw.essentials.utils.LiveWallpaperUtil.openLiveWallpaperPicker(context)
                                }
                            },
                            modifier = Modifier.height(56.dp),
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.rounded_open_in_new_24),
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            TranslatableText(
                                stringResId = R.string.label_wallpaper_apply,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    },
                    trailingButton = {
                        SplitButtonDefaults.TrailingButton(
                            onClick = {
                                HapticUtil.performUIHaptic(view)
                                if (pagerState.currentPage == 1 &&
                                    selectedVideo == SettingsRepository.LIVE_WALLPAPER_DAILY_IMAGE &&
                                    wallpaperInfo != null
                                ) {
                                    isDailyLivePreviewExpanded = true
                                }
                                showSettingsSheet = true
                            },
                            modifier = Modifier.height(56.dp),
                        ) {
                            Icon(
                                painter =
                                    painterResource(
                                        id = R.drawable.rounded_settings_24,
                                    ),
                                contentDescription = stringResource(R.string.label_options),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    },
                )
            }
        }

        ProvideBottomBar(
            route = route,
            spec =
                BottomBarSpec(
                    title = stringResource(R.string.feat_daily_wallpaper_title),
                    onBack = onBack,
                    onHelpClick = { showHelpSheet = true },
                    hidden = showLivePreview,
                ),
        )

        if (showSettingsSheet) {
            EssentialsBottomSheet(
                onDismissRequest = {
                    showSettingsSheet = false
                    sheetTopPx = Float.NaN
                },
                scrimColor = Color.Transparent,
                dragHandle = {
                    Box(modifier = Modifier.onGloballyPositioned { sheetTopPx = it.positionInWindow().y }) {
                        BottomSheetDefaults.DragHandle()
                    }
                },
                scrollState = settingsSheetScroll,
                maxContentHeight = LocalConfiguration.current.screenHeightDp.dp * 0.5f,
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val hasCustomVideos = repository.getLiveWallpaperCustomVideos().isNotEmpty()
                    val isDailyLive = selectedVideo == SettingsRepository.LIVE_WALLPAPER_DAILY_IMAGE
                    val lastLiveIndex = (if (isDailyLive) 4 else 0) + if (hasCustomVideos) 1 else 0
                    if (pagerState.currentPage == 0) {
                        WallpaperSettingsSection(shape = wallpaperSectionShape(0, 1)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    TranslatableText(
                                        stringResId = R.string.label_wallpaper_auto_update,
                                        style =
                                            MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (isAutoUpdateEnabled && !dailyWallpaperAutoUpdateTime.isNullOrEmpty()) {
                                        val timeText =
                                            if (isDailyWallpaperShowLastTime) {
                                                stringResource(
                                                    R.string.label_wallpaper_last_checked,
                                                    dailyWallpaperLastCheckedFormatted,
                                                )
                                            } else {
                                                val showTime =
                                                    if (dailyWallpaperNextAutoUpdateTime > 0L) {
                                                        stringResource(
                                                            R.string.label_wallpaper_hours,
                                                            dailyWallpaperNextAutoUpdateTime.toInt(),
                                                        )
                                                    } else {
                                                        stringResource(R.string.label_wallpaper_a_few_minutes)
                                                    }
                                                stringResource(
                                                    R.string.label_wallpaper_next_check,
                                                    showTime,
                                                )
                                            }
                                        Text(
                                            text = timeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier =
                                                Modifier.clickable(
                                                    enabled = true,
                                                    onClick = {
                                                        HapticUtil.performUIHaptic(view)
                                                        viewModel.setDailyWallpaperShowLastTime()
                                                    },
                                                ),
                                        )
                                    }
                                }
                                Switch(
                                    checked = isAutoUpdateEnabled,
                                    onCheckedChange = { checked ->
                                        HapticUtil.performUIHaptic(view)
                                        viewModel.setDailyWallpaperAutoUpdate(
                                            checked,
                                            context,
                                        )
                                    },
                                )
                            }
                        }
                        WallpaperSettingsSection(shape = wallpaperSectionShape(1, 1)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement =
                                    Arrangement.spacedBy(
                                        ButtonGroupDefaults.ConnectedSpaceBetween,
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ToggleButton(
                                    checked = applyHome,
                                    onCheckedChange = {
                                        if (!applyHome || applyLock) {
                                            HapticUtil.performUIHaptic(view)
                                            applyHome = !applyHome
                                            repository.setDailyWallpaperApplyHome(applyHome)
                                        }
                                    },
                                    shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    TranslatableText(R.string.wallpaper_home_screen)
                                }
                                ToggleButton(
                                    checked = applyLock,
                                    onCheckedChange = {
                                        if (!applyLock || applyHome) {
                                            HapticUtil.performUIHaptic(view)
                                            applyLock = !applyLock
                                            repository.setDailyWallpaperApplyLock(applyLock)
                                        }
                                    },
                                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    TranslatableText(R.string.wallpaper_lock_screen)
                                }
                            }
                        }
                    } else if (isDailyLive) {
                        WallpaperSettingsSection(shape = wallpaperSectionShape(0, lastLiveIndex)) {
                            TranslatableText(
                                stringResId = R.string.live_wallpaper_source_title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ToggleButton(
                                    checked = liveImageSource == SettingsRepository.LIVE_WALLPAPER_SOURCE_DAILY,
                                    onCheckedChange = {
                                        HapticUtil.performUIHaptic(view)
                                        liveImageSource = SettingsRepository.LIVE_WALLPAPER_SOURCE_DAILY
                                        repository.setLiveWallpaperImageSource(SettingsRepository.LIVE_WALLPAPER_SOURCE_DAILY)
                                    },
                                    shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    TranslatableText(R.string.live_wallpaper_source_daily)
                                }
                                ToggleButton(
                                    checked = liveImageSource == SettingsRepository.LIVE_WALLPAPER_SOURCE_CUSTOM,
                                    onCheckedChange = {
                                        HapticUtil.performUIHaptic(view)
                                        customImagePicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    TranslatableText(R.string.live_wallpaper_source_custom)
                                }
                            }
                        }
                        LiveSettingExpandableSection(
                            titleRes = R.string.live_wallpaper_progressive_blur,
                            checked = progressiveBlurEnabled,
                            onCheckedChange = { checked ->
                                HapticUtil.performUIHaptic(view)
                                progressiveBlurEnabled = checked
                                repository.setLiveWallpaperProgressiveBlurEnabled(checked)
                                expandedLiveSection = if (checked) LIVE_SECTION_BLUR else expandedLiveSection.takeUnless { it == LIVE_SECTION_BLUR }
                            },
                            expanded = expandedLiveSection == LIVE_SECTION_BLUR,
                            onExpandedChange = { expandedLiveSection = if (it) LIVE_SECTION_BLUR else null },
                            shape = wallpaperSectionShape(1, lastLiveIndex),
                            modifier = Modifier.highlight("live_wallpaper_progressive_blur"),
                        ) {
                            WallpaperSliderRow(
                                titleRes = R.string.live_wallpaper_blur_height,
                                value = progressiveBlurHeight,
                                valueRange = 0.05f..0.4f,
                                defaultValue = SettingsRepository.LIVE_WALLPAPER_PROGRESSIVE_BLUR_HEIGHT_DEFAULT,
                                onValueChange = {
                                    progressiveBlurHeight = it
                                    HapticUtil.performSliderHaptic(view)
                                },
                                onValueChangeFinished = {
                                    repository.setLiveWallpaperProgressiveBlurHeight(progressiveBlurHeight)
                                },
                                modifier = Modifier.highlight("live_wallpaper_blur_height"),
                            )
                        }
                        WallpaperSettingsSection(shape = wallpaperSectionShape(2, lastLiveIndex)) {
                            WallpaperSwitchRow(
                                titleRes = R.string.live_wallpaper_zoom_effect,
                                checked = zoomEffectEnabled,
                                onCheckedChange = { checked ->
                                    HapticUtil.performUIHaptic(view)
                                    zoomEffectEnabled = checked
                                    repository.setLiveWallpaperZoomEffectEnabled(checked)
                                },
                                modifier = Modifier.highlight("live_wallpaper_zoom_effect"),
                            )
                        }
                        LiveSettingExpandableSection(
                            titleRes = R.string.live_wallpaper_dock,
                            headerModifier = Modifier.whatsNewSetting("live_wallpaper_dock", "LiveWallpaper"),
                            checked = dockEnabled && isAccessibilityGranted,
                            onCheckedChange = { checked ->
                                HapticUtil.performUIHaptic(view)
                                if (checked && !isAccessibilityGranted) {
                                    showDockPermissionSheet = true
                                } else {
                                    dockEnabled = checked
                                    repository.setLiveWallpaperDockEnabled(checked)
                                    expandedLiveSection = if (checked) LIVE_SECTION_DOCK else expandedLiveSection.takeUnless { it == LIVE_SECTION_DOCK }
                                }
                            },
                            expanded = expandedLiveSection == LIVE_SECTION_DOCK,
                            onExpandedChange = { expandedLiveSection = if (it) LIVE_SECTION_DOCK else null },
                            shape = wallpaperSectionShape(3, lastLiveIndex),
                            modifier = Modifier.highlight("live_wallpaper_dock"),
                        ) {
                            WallpaperSliderRow(
                                titleRes = R.string.live_wallpaper_dock_padding_x,
                                value = dockPaddingX,
                                valueRange = -32f..48f,
                                defaultValue = SettingsRepository.LIVE_WALLPAPER_DOCK_PADDING_DEFAULT,
                                onValueChange = {
                                    dockPaddingX = it
                                    HapticUtil.performSliderHaptic(view)
                                },
                                onValueChangeFinished = {
                                    repository.setLiveWallpaperDockPaddingX(dockPaddingX)
                                },
                                modifier = Modifier.highlight("live_wallpaper_dock_padding_x"),
                            )
                            WallpaperSliderRow(
                                titleRes = R.string.live_wallpaper_dock_padding_y,
                                value = dockPaddingY,
                                valueRange = -32f..80f,
                                defaultValue = SettingsRepository.LIVE_WALLPAPER_DOCK_PADDING_DEFAULT,
                                onValueChange = {
                                    dockPaddingY = it
                                    HapticUtil.performSliderHaptic(view)
                                },
                                onValueChangeFinished = {
                                    repository.setLiveWallpaperDockPaddingY(dockPaddingY)
                                },
                                modifier = Modifier.highlight("live_wallpaper_dock_padding_y"),
                            )
                            WallpaperSliderRow(
                                titleRes = R.string.live_wallpaper_dock_corner_radius,
                                value = dockCornerRadius,
                                valueRange = 0f..48f,
                                defaultValue = SettingsRepository.LIVE_WALLPAPER_DOCK_CORNER_RADIUS_DEFAULT,
                                onValueChange = {
                                    dockCornerRadius = it
                                    HapticUtil.performSliderHaptic(view)
                                },
                                onValueChangeFinished = {
                                    repository.setLiveWallpaperDockCornerRadius(dockCornerRadius)
                                },
                                modifier = Modifier.highlight("live_wallpaper_dock_corner_radius"),
                            )
                            WallpaperSliderRow(
                                titleRes = R.string.live_wallpaper_glass_opacity,
                                value = dockOpacity,
                                valueRange = 0f..1f,
                                defaultValue = SettingsRepository.LIVE_WALLPAPER_DOCK_OPACITY_DEFAULT,
                                onValueChange = {
                                    dockOpacity = it
                                    HapticUtil.performSliderHaptic(view)
                                },
                                onValueChangeFinished = {
                                    repository.setLiveWallpaperDockOpacity(dockOpacity)
                                },
                                modifier = Modifier.highlight("live_wallpaper_dock_glass_opacity"),
                            )
                            WallpaperSliderRow(
                                titleRes = R.string.live_wallpaper_glass_blur,
                                value = glassBlur,
                                valueRange = 0f..64f,
                                defaultValue = SettingsRepository.LIVE_WALLPAPER_GLASS_BLUR_DEFAULT,
                                onValueChange = {
                                    glassBlur = it
                                    HapticUtil.performSliderHaptic(view)
                                },
                                onValueChangeFinished = {
                                    repository.setLiveWallpaperGlassBlur(glassBlur)
                                },
                                modifier = Modifier.highlight("live_wallpaper_dock_glass_blur"),
                            )
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                WallpaperSwitchRow(
                                    titleRes = R.string.live_wallpaper_strong_tint,
                                    checked = glassStrongTint,
                                    onCheckedChange = { checked ->
                                        HapticUtil.performUIHaptic(view)
                                        glassStrongTint = checked
                                        repository.setLiveWallpaperGlassStrongTint(checked)
                                    },
                                    modifier = Modifier.highlight("live_wallpaper_dock_strong_tint"),
                                )
                            }
                        }
                        LiveSettingExpandableSection(
                            titleRes = R.string.live_wallpaper_clock,
                            headerModifier = Modifier.whatsNewSetting("live_wallpaper_clock", "LiveWallpaper"),
                            checked = clockEnabled,
                            onCheckedChange = { checked ->
                                HapticUtil.performUIHaptic(view)
                                clockEnabled = checked
                                repository.setLiveWallpaperClockEnabled(checked)
                                expandedLiveSection = if (checked) LIVE_SECTION_CLOCK else expandedLiveSection.takeUnless { it == LIVE_SECTION_CLOCK }
                            },
                            expanded = expandedLiveSection == LIVE_SECTION_CLOCK,
                            onExpandedChange = { expandedLiveSection = if (it) LIVE_SECTION_CLOCK else null },
                            shape = wallpaperSectionShape(4, lastLiveIndex),
                            modifier = Modifier.highlight("live_wallpaper_clock"),
                        ) {
                            val formats =
                                listOf(
                                    false to stringResource(R.string.live_wallpaper_clock_12h),
                                    true to stringResource(R.string.live_wallpaper_clock_24h),
                                )
                            SegmentedPicker(
                                items = formats,
                                selectedItem = formats.first { it.first == clock24h },
                                onItemSelected = { option ->
                                    HapticUtil.performUIHaptic(view)
                                    clock24h = option.first
                                    repository.setLiveWallpaperClock24h(option.first)
                                },
                                labelProvider = { it.second },
                                containerColor = Color.Transparent,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.fillMaxWidth().highlight("live_wallpaper_clock_24h_picker"),
                            )
                            if (isSubjectSupported) {
                                WallpaperSwitchRow(
                                    titleRes = R.string.live_wallpaper_clock_behind_subject,
                                    checked = clockBehindSubject,
                                    loading = isSubjectModelInstalling,
                                    onCheckedChange = { checked ->
                                        HapticUtil.performUIHaptic(view)
                                        if (!checked) {
                                            clockBehindSubject = false
                                            repository.setLiveWallpaperClockBehindSubject(false)
                                        } else {
                                            isSubjectModelInstalling = true
                                            coroutineScope.launch {
                                                val installed = WallpaperSubjectUtil.installModel(context)
                                                isSubjectModelInstalling = false
                                                if (installed) {
                                                    clockBehindSubject = true
                                                    repository.setLiveWallpaperClockBehindSubject(true)
                                                } else {
                                                    Toast.makeText(context, R.string.live_wallpaper_subject_failed, Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.highlight("live_wallpaper_clock_behind_subject"),
                                )
                            }
                            val isAutoPositionAvailable = isSubjectSupported && clockEnabled && clockBehindSubject
                            if (isAutoPositionAvailable) {
                                WallpaperSwitchRow(
                                    titleRes = R.string.live_wallpaper_clock_auto_position,
                                    checked = clockAutoPosition,
                                    onCheckedChange = { checked ->
                                        HapticUtil.performUIHaptic(view)
                                        clockAutoPosition = checked
                                        repository.setLiveWallpaperClockAutoPosition(checked)
                                    },
                                    modifier = Modifier.highlight("live_wallpaper_clock_auto_position"),
                                )
                            }
                            WallpaperSliderRow(
                                titleRes = R.string.live_wallpaper_clock_size,
                                value = clockSize,
                                valueRange = 24f..400f,
                                defaultValue = SettingsRepository.LIVE_WALLPAPER_CLOCK_SIZE_DEFAULT,
                                onValueChange = {
                                    clockSize = it
                                    HapticUtil.performSliderHaptic(view)
                                },
                                onValueChangeFinished = {
                                    repository.setLiveWallpaperClockSize(clockSize)
                                },
                                modifier = Modifier.highlight("live_wallpaper_clock_size"),
                            )
                            if (!isAutoPositionAvailable || !clockAutoPosition) {
                                WallpaperSliderRow(
                                    titleRes = R.string.live_wallpaper_clock_position,
                                    value = clockPosition,
                                    valueRange = 0.05f..0.95f,
                                    defaultValue = SettingsRepository.LIVE_WALLPAPER_CLOCK_POSITION_DEFAULT,
                                    onValueChange = {
                                        clockPosition = it
                                        HapticUtil.performSliderHaptic(view)
                                    },
                                    onValueChangeFinished = {
                                        repository.setLiveWallpaperClockPosition(clockPosition)
                                    },
                                    modifier = Modifier.highlight("live_wallpaper_clock_position"),
                                )
                            }
                            WallpaperSliderRow(
                                titleRes = R.string.live_wallpaper_clock_horizontal_position,
                                value = clockHorizontalPosition,
                                valueRange = 0.05f..0.95f,
                                defaultValue = SettingsRepository.LIVE_WALLPAPER_CLOCK_HORIZONTAL_POSITION_DEFAULT,
                                onValueChange = {
                                    clockHorizontalPosition = it
                                    HapticUtil.performSliderHaptic(view)
                                },
                                onValueChangeFinished = {
                                    repository.setLiveWallpaperClockHorizontalPosition(clockHorizontalPosition)
                                },
                                modifier = Modifier.highlight("live_wallpaper_clock_horizontal_position"),
                            )
                            WallpaperSliderRow(
                                titleRes = R.string.live_wallpaper_clock_weight,
                                value = clockWeight,
                                valueRange = 1f..1000f,
                                defaultValue = SettingsRepository.LIVE_WALLPAPER_CLOCK_WEIGHT_DEFAULT,
                                onValueChange = {
                                    clockWeight = it
                                    HapticUtil.performSliderHaptic(view)
                                },
                                onValueChangeFinished = {
                                    repository.setLiveWallpaperClockWeight(clockWeight)
                                },
                                modifier = Modifier.highlight("live_wallpaper_clock_weight"),
                            )
                            WallpaperSliderRow(
                                titleRes = R.string.live_wallpaper_clock_width,
                                value = clockWidth,
                                valueRange = 25f..151f,
                                defaultValue = SettingsRepository.LIVE_WALLPAPER_CLOCK_WIDTH_DEFAULT,
                                onValueChange = {
                                    clockWidth = it
                                    HapticUtil.performSliderHaptic(view)
                                },
                                onValueChangeFinished = {
                                    repository.setLiveWallpaperClockWidth(clockWidth)
                                },
                                modifier = Modifier.highlight("live_wallpaper_clock_width"),
                            )
                            WallpaperSliderRow(
                                titleRes = R.string.live_wallpaper_clock_stretch,
                                value = clockStretch,
                                valueRange = 0.5f..2f,
                                defaultValue = SettingsRepository.LIVE_WALLPAPER_CLOCK_STRETCH_DEFAULT,
                                onValueChange = {
                                    clockStretch = it
                                    HapticUtil.performSliderHaptic(view)
                                },
                                onValueChangeFinished = {
                                    repository.setLiveWallpaperClockStretch(clockStretch)
                                },
                                modifier = Modifier.highlight("live_wallpaper_clock_stretch"),
                            )
                            WallpaperSliderRow(
                                titleRes = R.string.live_wallpaper_clock_letter_spacing,
                                value = clockLetterSpacing,
                                valueRange = -0.2f..0.5f,
                                defaultValue = SettingsRepository.LIVE_WALLPAPER_CLOCK_LETTER_SPACING_DEFAULT,
                                onValueChange = {
                                    clockLetterSpacing = it
                                    HapticUtil.performSliderHaptic(view)
                                },
                                onValueChangeFinished = {
                                    repository.setLiveWallpaperClockLetterSpacing(clockLetterSpacing)
                                },
                                modifier = Modifier.highlight("live_wallpaper_clock_letter_spacing"),
                            )
                            WallpaperSliderRow(
                                titleRes = R.string.live_wallpaper_clock_round,
                                value = clockRound,
                                valueRange = 0f..100f,
                                defaultValue = SettingsRepository.LIVE_WALLPAPER_CLOCK_ROUND_DEFAULT,
                                onValueChange = {
                                    clockRound = it
                                    HapticUtil.performSliderHaptic(view)
                                },
                                onValueChangeFinished = {
                                    repository.setLiveWallpaperClockRound(clockRound)
                                },
                                modifier = Modifier.highlight("live_wallpaper_clock_round"),
                            )
                            WallpaperSliderRow(
                                titleRes = R.string.live_wallpaper_clock_slant,
                                value = clockSlant,
                                valueRange = -10f..0f,
                                defaultValue = SettingsRepository.LIVE_WALLPAPER_CLOCK_SLANT_DEFAULT,
                                onValueChange = {
                                    clockSlant = it
                                    HapticUtil.performSliderHaptic(view)
                                },
                                onValueChangeFinished = {
                                    repository.setLiveWallpaperClockSlant(clockSlant)
                                },
                                modifier = Modifier.highlight("live_wallpaper_clock_slant"),
                            )
                            WallpaperSliderRow(
                                titleRes = R.string.live_wallpaper_clock_grade,
                                value = clockGrade,
                                valueRange = 0f..100f,
                                defaultValue = SettingsRepository.LIVE_WALLPAPER_CLOCK_GRADE_DEFAULT,
                                onValueChange = {
                                    clockGrade = it
                                    HapticUtil.performSliderHaptic(view)
                                },
                                onValueChangeFinished = {
                                    repository.setLiveWallpaperClockGrade(clockGrade)
                                },
                                modifier = Modifier.highlight("live_wallpaper_clock_grade"),
                            )
                            WallpaperSliderRow(
                                titleRes = R.string.live_wallpaper_glass_opacity,
                                value = dockOpacity,
                                valueRange = 0f..1f,
                                defaultValue = SettingsRepository.LIVE_WALLPAPER_DOCK_OPACITY_DEFAULT,
                                onValueChange = {
                                    dockOpacity = it
                                    HapticUtil.performSliderHaptic(view)
                                },
                                onValueChangeFinished = {
                                    repository.setLiveWallpaperDockOpacity(dockOpacity)
                                },
                                modifier = Modifier.highlight("live_wallpaper_clock_glass_opacity"),
                            )
                            WallpaperSliderRow(
                                titleRes = R.string.live_wallpaper_glass_blur,
                                value = glassBlur,
                                valueRange = 0f..64f,
                                defaultValue = SettingsRepository.LIVE_WALLPAPER_GLASS_BLUR_DEFAULT,
                                onValueChange = {
                                    glassBlur = it
                                    HapticUtil.performSliderHaptic(view)
                                },
                                onValueChangeFinished = {
                                    repository.setLiveWallpaperGlassBlur(glassBlur)
                                },
                                modifier = Modifier.highlight("live_wallpaper_clock_glass_blur"),
                            )
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                WallpaperSwitchRow(
                                    titleRes = R.string.live_wallpaper_strong_tint,
                                    checked = glassStrongTint,
                                    onCheckedChange = { checked ->
                                        HapticUtil.performUIHaptic(view)
                                        glassStrongTint = checked
                                        repository.setLiveWallpaperGlassStrongTint(checked)
                                    },
                                    modifier = Modifier.highlight("live_wallpaper_clock_strong_tint"),
                                )
                            }
                        }
                    } else {
                        WallpaperSettingsSection(shape = wallpaperSectionShape(0, lastLiveIndex)) {
                            TranslatableText(
                                stringResId = R.string.live_wallpaper_playback_trigger_title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )

                            val options =
                                listOf(
                                    SettingsRepository.LIVE_WALLPAPER_TRIGGER_UNLOCK to
                                        stringResource(
                                            R.string.live_wallpaper_trigger_unlock,
                                        ),
                                    SettingsRepository.LIVE_WALLPAPER_TRIGGER_SCREEN_ON to
                                        stringResource(
                                            R.string.live_wallpaper_trigger_screen_on,
                                        ),
                                )

                            SegmentedPicker(
                                items = options,
                                selectedItem =
                                    options.find { it.first == playbackTrigger }
                                        ?: options.first(),
                                onItemSelected = { option ->
                                    HapticUtil.performUIHaptic(view)
                                    playbackTrigger = option.first
                                    repository.saveLiveWallpaperPlaybackTrigger(option.first)
                                },
                                labelProvider = { it.second },
                                containerColor = Color.Transparent,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.fillMaxWidth().highlight("live_wallpaper_trigger_screen_on_picker_2"),
                            )

                            WallpaperSwitchRow(
                                titleRes = R.string.live_wallpaper_loop,
                                checked = loopEnabled,
                                onCheckedChange = { checked ->
                                    HapticUtil.performUIHaptic(view)
                                    loopEnabled = checked
                                    repository.setLiveWallpaperLoopEnabled(checked)
                                },
                                modifier = Modifier.whatsNewSetting("live_wallpaper_loop", "LiveWallpaper").highlight("live_wallpaper_loop"),
                            )
                        }
                    }

                    if (pagerState.currentPage != 0 && hasCustomVideos) {
                        Button(
                            onClick = {
                                HapticUtil.performHeavyHaptic(view)
                                repository.saveLiveWallpaperCustomVideos(emptyList())
                                availableVideos =
                                    repository.getLiveWallpaperAvailableVideos()
                                selectedVideo =
                                    repository.getLiveWallpaperSelectedVideo()
                            },
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                ),
                            shape = wallpaperSectionShape(lastLiveIndex, lastLiveIndex),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(56.dp),
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.rounded_delete_24),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            TranslatableText(stringResId = R.string.label_clear_custom_videos)
                        }
                    }
                }
            }
        }

        if (showHelpSheet) {
            WallpaperHelpBottomSheet(
                selectedTab = pagerState.currentPage,
                onDismissRequest = { showHelpSheet = false },
                wallpaperInfo = wallpaperInfo,
                onViewImage = {
                    try {
                        val intent =
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(wallpaperInfo?.photoLink ?: ""),
                            )
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                },
                onViewAuthor = {
                    try {
                        val intent =
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(wallpaperInfo?.authorLink ?: ""),
                            )
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                },
                onViewCollection = {
                    try {
                        val intent =
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://unsplash.com/collections/LqO9knU9z2A/Likes"),
                            )
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpaperHelpBottomSheet(
    selectedTab: Int,
    onDismissRequest: () -> Unit,
    wallpaperInfo: com.sameerasw.essentials.domain.model.WallpaperInfo?,
    onViewImage: () -> Unit,
    onViewAuthor: () -> Unit,
    onViewCollection: () -> Unit,
) {
    val context = LocalContext.current
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier =
                Modifier
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (selectedTab == 0) {
                TranslatableText(
                    stringResId = R.string.feat_daily_wallpaper_title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )

                TranslatableText(
                    stringResId = R.string.feat_daily_wallpaper_desc,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (wallpaperInfo != null) {
                    RoundedCardContainer {
                        Column(
                            modifier =
                                Modifier
                                    .background(
                                        MaterialTheme.colorScheme.surfaceBright,
                                        shape = MaterialTheme.shapes.extraSmall,
                                    ).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            TranslatableText(
                                stringResId = R.string.wallpaper_current_photo_credits,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = onViewImage,
                                    modifier = Modifier.weight(1f),
                                    colors =
                                        ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                ) {
                                    TranslatableText(stringResId = R.string.wallpaper_view_photo)
                                }

                                Button(
                                    onClick = onViewAuthor,
                                    modifier = Modifier.weight(1f),
                                    colors =
                                        ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                ) {
                                    Text(
                                        text = wallpaperInfo.authorName,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                RoundedCardContainer {
                    Column(
                        modifier =
                            Modifier
                                .background(
                                    MaterialTheme.colorScheme.surfaceBright,
                                    shape = MaterialTheme.shapes.extraSmall,
                                ).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = onViewCollection,
                            modifier = Modifier.fillMaxWidth(),
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                        ) {
                            TranslatableText(stringResId = R.string.wallpaper_view_collection)
                        }

                        Button(
                            onClick = {
                                onDismissRequest()
                                val intent = Intent(context, WallpaperStagingActivity::class.java)
                                context.startActivity(intent)
                            },
                            modifier = Modifier.fillMaxWidth(),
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
            } else {
                TranslatableText(
                    stringResId = R.string.feat_live_wallpaper_title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )

                TranslatableText(
                    stringResId = R.string.feat_live_wallpaper_desc,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                RoundedCardContainer {
                    Column(
                        modifier =
                            Modifier
                                .background(
                                    MaterialTheme.colorScheme.surfaceBright,
                                    shape = MaterialTheme.shapes.extraSmall,
                                ).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TranslatableText(
                            stringResId = R.string.label_how_to_use,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "1. Choose one of our high quality default loops or add a custom video from your gallery.\n2. Adjust when the video should play (on Unlock or when Screen On) using the options arrow.\n3. Click Apply to set it via the system picker.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ThumbnailItem(
    videoName: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var thumbnail by remember { mutableStateOf<Bitmap?>(null) }
    var showMenu by remember { mutableStateOf(false) }

    LaunchedEffect(videoName) {
        thumbnail =
            withContext(Dispatchers.IO) {
                val resId = context.resources.getIdentifier(videoName, "raw", context.packageName)
                if (AnimatedWallpaper.isImage(context, videoName)) {
                    AnimatedWallpaper.thumbnail(context, videoName)
                } else if (resId != 0) {
                    MediaMetadataRetriever().use { retriever ->
                        try {
                            val uri = Uri.parse("android.resource://${context.packageName}/$resId")
                            retriever.setDataSource(context, uri)
                            retriever.getFrameAtTime(0)
                        } catch (e: Exception) {
                            null
                        }
                    }
                } else {
                    try {
                        val uri = Uri.parse(videoName)
                        MediaMetadataRetriever().use { retriever ->
                            retriever.setDataSource(context, uri)
                            retriever.getFrameAtTime(0)
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            onRemove?.invoke()
                        }
                        null
                    }
                }
            }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            Modifier.combinedClickable(
                onClick = { onClick() },
                onLongClick = {
                    if (onRemove != null) {
                        HapticUtil.performHeavyHaptic(view)
                        showMenu = true
                    }
                },
            ),
    ) {
        Box(
            modifier =
                Modifier
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .then(
                        if (isSelected) {
                            Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                        } else {
                            Modifier
                        },
                    ),
            contentAlignment = Alignment.Center,
        ) {
            thumbnail?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } ?: Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black),
            )

            if (isSelected) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                )
                Icon(
                    painter = painterResource(id = R.drawable.rounded_check_circle_24),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }

            SegmentedDropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
            ) {
                SegmentedDropdownMenuItem(
                    text = { TranslatableText(R.string.action_remove) },
                    onClick = {
                        showMenu = false
                        onRemove?.invoke()
                    },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.rounded_delete_24),
                            contentDescription = null,
                        )
                    },
                )
            }
        }
    }
}

@Composable
fun AddVideoItem(onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() },
    ) {
        Box(
            modifier =
                Modifier
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.rounded_add_24),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DailyWallpaperLiveItem(
    imageUrl: Any?,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() },
    ) {
        Box(
            modifier =
                Modifier
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (imageUrl == null || (imageUrl is String && imageUrl.isBlank())) {
                Icon(
                    painter = painterResource(id = R.drawable.rounded_wallpaper_24),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(32.dp),
                )
            } else {
                SubcomposeAsyncImage(
                    model = imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { LoadingIndicator(modifier = Modifier.size(32.dp)) },
                )
            }

            if (isSelected) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                )
                Icon(
                    painter = painterResource(id = R.drawable.rounded_check_circle_24),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(24.dp),
                )
            } else {
                Icon(
                    painter = painterResource(id = R.drawable.rounded_wallpaper_24),
                    contentDescription = null,
                    tint = Color.White,
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .background(Color.Black.copy(alpha = 0.35f), CircleShape)
                            .padding(4.dp)
                            .size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun PreviewDock(
    painter: Painter,
    dockBounds: AndroidRect?,
    anchorCenterYPx: () -> Float?,
    paddingXDp: Float,
    paddingYDp: Float,
    opacity: Float,
    cornerRadiusDp: Float,
    blurDp: Float,
    bottomInsetPx: Float,
    containerWidthPx: Int,
    containerHeightPx: Int,
    strongTint: Boolean,
) {
    val density = LocalDensity.current
    var originInWindow by remember { mutableStateOf(Offset.Zero) }

    val padXPx = with(density) { paddingXDp.dp.toPx() }
    val padYPx = with(density) { paddingYDp.dp.toPx() }
    val realIconsRect =
        dockBounds?.let {
            Rect(
                it.left - originInWindow.x,
                it.top - originInWindow.y,
                it.right - originInWindow.x,
                it.bottom - originInWindow.y,
            )
        } ?: with(density) {
            val iconSize = 56.dp.toPx()
            val width = iconSize * 4 + 28.dp.toPx() * 3
            val bottom = containerHeightPx - bottomInsetPx - 24.dp.toPx()
            Rect(
                (containerWidthPx - width) / 2f,
                bottom - iconSize,
                (containerWidthPx + width) / 2f,
                bottom,
            )
        }
    val iconsRect = realIconsRect
    val shiftY: () -> Int = { anchorCenterYPx()?.let { (it - iconsRect.center.y).roundToInt() } ?: 0 }
    val iconCount = (iconsRect.width / (iconsRect.height * 1.25f)).roundToInt().coerceIn(1, 7)
    val container =
        Rect(
            iconsRect.left - padXPx,
            iconsRect.top - padYPx,
            iconsRect.right + padXPx,
            iconsRect.bottom + padYPx,
        )
    if (container.width <= 0f || container.height <= 0f) return
    val shape = RoundedCornerShape(with(density) { minOf(container.height / 2f, cornerRadiusDp.dp.toPx()).toDp() })
    val isNight = isSystemInDarkTheme()
    val tintColor =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            colorResource(glassTintRes(isNight, strongTint))
        } else if (isNight) {
            Color.Black
        } else {
            Color.White
        }
    val iconColors =
        listOf(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.surfaceBright,
        )

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { originInWindow = it.positionInWindow() },
    ) {
        Box(
            modifier =
                Modifier
                    .align(AbsoluteAlignment.TopLeft)
                    .absoluteOffset { IntOffset(container.left.roundToInt(), container.top.roundToInt() + shiftY()) }
                    .size(with(density) { container.width.toDp() }, with(density) { container.height.toDp() })
                    .clip(shape),
        ) {
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(Constraints.fixed(containerWidthPx, containerHeightPx))
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.place(-container.left.roundToInt(), -container.top.roundToInt() - shiftY())
                            }
                        }.blur(blurDp.dp),
            )
            Box(
                modifier =
                    Modifier
                        .matchParentSize()
                        .background(tintColor.copy(alpha = opacity)),
            )
            Row(
                modifier =
                    Modifier
                        .matchParentSize()
                        .padding(
                            horizontal = paddingXDp.coerceAtLeast(0f).dp,
                            vertical = paddingYDp.coerceAtLeast(0f).dp,
                        ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val previewIconPx = minOf(iconsRect.height * 0.8f, container.height * 0.8f).coerceAtLeast(8f)
                repeat(iconCount) { index ->
                    Box(
                        modifier =
                            Modifier
                                .size(with(density) { previewIconPx.toDp() })
                                .background(iconColors[index % iconColors.size], CircleShape),
                    )
                }
            }
        }
    }
}

private fun wallpaperSectionShape(
    index: Int,
    lastIndex: Int,
): RoundedCornerShape {
    val outer = 24.dp
    val inner = 4.dp
    return RoundedCornerShape(
        topStart = if (index == 0) outer else inner,
        topEnd = if (index == 0) outer else inner,
        bottomStart = if (index == lastIndex) outer else inner,
        bottomEnd = if (index == lastIndex) outer else inner,
    )
}

@Composable
private fun WallpaperSettingsSection(
    shape: RoundedCornerShape,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceBright)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun WallpaperSwitchRow(
    titleRes: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
) {
    CopyLinkHost(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TranslatableText(
                stringResId = titleRes,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (loading) {
                LoadingIndicator(modifier = Modifier.size(32.dp))
            } else {
                Switch(checked = checked, onCheckedChange = onCheckedChange)
            }
        }
    }
}

@Composable
private fun WallpaperSliderRow(
    titleRes: Int,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    defaultValue: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val copyLinkAction = rememberCopyLinkAction(modifier)
    var showMenu by remember { mutableStateOf(false) }
    val resetToDefault = {
        onValueChange(defaultValue)
        onValueChangeFinished()
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box {
            TranslatableText(
                stringResId = titleRes,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                modifier =
                    Modifier
                        .width(112.dp)
                        .pointerInput(defaultValue, copyLinkAction) {
                            detectTapGestures(
                                onLongPress = {
                                    HapticUtil.performHeavyHaptic(view)
                                    if (copyLinkAction != null) showMenu = true else resetToDefault()
                                },
                            )
                        },
            )
            if (copyLinkAction != null) {
                SegmentedDropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) {
                    SegmentedDropdownMenuItem(
                        text = { TranslatableText(R.string.dns_preset_reset_action) },
                        onClick = {
                            showMenu = false
                            resetToDefault()
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(id = R.drawable.rounded_refresh_24),
                                contentDescription = null,
                            )
                        },
                    )
                    CopyLinkMenuItem {
                        showMenu = false
                        copyLinkAction()
                    }
                }
            }
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            modifier = Modifier.weight(1f),
        )
    }
}

private enum class CurrentWallpaperKind { STILL, ESSENTIALS_LIVE, OTHER_LIVE }

private fun currentWallpaperKind(context: Context): CurrentWallpaperKind {
    val info =
        try {
            WallpaperManager.getInstance(context).wallpaperInfo
        } catch (_: Exception) {
            null
        } ?: return CurrentWallpaperKind.STILL
    return if (info.component == ComponentName(context, LiveWallpaperService::class.java)) {
        CurrentWallpaperKind.ESSENTIALS_LIVE
    } else {
        CurrentWallpaperKind.OTHER_LIVE
    }
}

@Composable
private fun WallpaperMusicPage(
    viewModel: MainViewModel,
    isDailyLiveSelected: Boolean,
    topPadding: Dp,
    bottomPadding: Dp,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val repository = remember { SettingsRepository(context) }
    var wallpaperKind by remember { mutableStateOf(currentWallpaperKind(context)) }
    var albumArtMode by remember { mutableStateOf(repository.getLiveWallpaperAlbumArtMode()) }
    var pendingAlbumArtMode by remember { mutableStateOf<String?>(null) }
    var pendingLockAlbumArt by remember { mutableStateOf(false) }
    var showMediaAppsSheet by remember { mutableStateOf(false) }
    val isNotificationListenerGranted = viewModel.isNotificationListenerEnabled.value

    LifecycleResumeEffect(Unit) {
        wallpaperKind = currentWallpaperKind(context)
        viewModel.isNotificationListenerEnabled.value = PermissionUtils.hasNotificationListenerPermission(context)
        pendingAlbumArtMode?.let {
            if (viewModel.isNotificationListenerEnabled.value) {
                albumArtMode = it
                repository.setLiveWallpaperAlbumArtMode(it)
                pendingAlbumArtMode = null
            }
            if (pendingLockAlbumArt && viewModel.isNotificationListenerEnabled.value) {
                viewModel.setWallpaperAlbumArtLock(true)
                pendingLockAlbumArt = false
            }
        }
        onPauseOrDispose { }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .verticalScroll(rememberScrollState())
                .padding(top = topPadding, bottom = bottomPadding, start = 24.dp, end = 24.dp),
    ) {
        RoundedCardContainer(modifier = Modifier.fillMaxWidth()) {
            if (wallpaperKind == CurrentWallpaperKind.ESSENTIALS_LIVE) {
                val options =
                    listOf(
                        SettingsRepository.LIVE_WALLPAPER_ALBUM_ART_NONE to stringResource(R.string.label_none),
                        SettingsRepository.LIVE_WALLPAPER_ALBUM_ART_LOCK to stringResource(R.string.wallpaper_lock_screen),
                        SettingsRepository.LIVE_WALLPAPER_ALBUM_ART_HOME to stringResource(R.string.wallpaper_home_screen),
                        SettingsRepository.LIVE_WALLPAPER_ALBUM_ART_BOTH to stringResource(R.string.btn_wallpaper_both),
                    )
                ConfigPickerItem(
                    title = stringResource(R.string.essentials_on_display_album_art_title),
                    selectedValue = options.firstOrNull { it.first == albumArtMode }?.second ?: options.first().second,
                    iconRes = R.drawable.rounded_music_note_24,
                    isEnabled = isDailyLiveSelected,
                    modifier = Modifier.highlight("wallpaper_music_album_art"),
                ) {
                    options.forEach { (mode, label) ->
                        SegmentedDropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                HapticUtil.performVirtualKeyHaptic(view)
                                if (mode != SettingsRepository.LIVE_WALLPAPER_ALBUM_ART_NONE && !isNotificationListenerGranted) {
                                    pendingAlbumArtMode = mode
                                } else {
                                    albumArtMode = mode
                                    repository.setLiveWallpaperAlbumArtMode(mode)
                                }
                            },
                        )
                    }
                }
            } else {
                val canShareLock = wallpaperKind == CurrentWallpaperKind.STILL
                IconToggleItem(
                    iconRes = R.drawable.rounded_image_24,
                    title = stringResource(R.string.feat_aod_wallpaper_share_lock),
                    isChecked = canShareLock && isNotificationListenerGranted && viewModel.isWallpaperAlbumArtLock.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        if (checked && !isNotificationListenerGranted) {
                            pendingLockAlbumArt = true
                        } else {
                            viewModel.setWallpaperAlbumArtLock(checked)
                        }
                    },
                    enabled = canShareLock,
                    modifier = Modifier.highlight("wallpaper_music_share_lock"),
                )
            }

            IconToggleItem(
                iconRes = R.drawable.rounded_apps_24,
                title = stringResource(R.string.feat_aod_wallpaper_media_apps),
                showToggle = false,
                onClick = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    showMediaAppsSheet = true
                },
                modifier = Modifier.highlight("wallpaper_music_media_apps"),
            )
        }
    }

    if ((pendingAlbumArtMode != null || pendingLockAlbumArt) && !isNotificationListenerGranted) {
        PermissionsBottomSheet(
            onDismissRequest = {
                pendingAlbumArtMode = null
                pendingLockAlbumArt = false
            },
            featureTitle = R.string.essentials_on_display_album_art_title,
            permissions =
                listOf(
                    PermissionItem(
                        iconRes = R.drawable.rounded_notifications_unread_24,
                        title = R.string.perm_notif_listener_title,
                        description = R.string.perm_notif_listener_desc_album_art,
                        dependentFeatures = PermissionRegistry.getFeatures("NOTIFICATION_LISTENER"),
                        actionLabel = R.string.perm_action_grant,
                        action = { viewModel.requestNotificationListenerPermission(context) },
                        isGranted = isNotificationListenerGranted,
                    ),
                ),
        )
    }

    if (showMediaAppsSheet) {
        AppSelectionSheet(
            onDismissRequest = { showMediaAppsSheet = false },
            onLoadApps = { viewModel.loadWallpaperMediaApps(it) },
            onSaveApps = { ctx, apps -> viewModel.saveWallpaperMediaApps(ctx, apps) },
            onAppToggle = { ctx, pkg, enabled -> viewModel.updateWallpaperMediaAppEnabled(ctx, pkg, enabled) },
            context = context,
        )
    }
}

private const val LIVE_SECTION_BLUR = "blur"
private const val LIVE_SECTION_DOCK = "dock"
private const val LIVE_SECTION_CLOCK = "clock"

@Composable
private fun LiveSettingExpandableSection(
    titleRes: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    shape: RoundedCornerShape,
    headerModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val view = LocalView.current
    val open = expanded
    val copyLinkAction = rememberCopyLinkAction(modifier)
    var showLinkMenu by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(if (open) 180f else 0f, label = "section_chevron")
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceBright),
    ) {
        Row(
            modifier =
                headerModifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceBright)
                    .combinedClickable(
                        onClick = {
                            HapticUtil.performUIHaptic(view)
                            onExpandedChange(!expanded)
                        },
                        onLongClick =
                            copyLinkAction?.let {
                                {
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    showLinkMenu = true
                                }
                            },
                    ).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TranslatableText(
                stringResId = titleRes,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painter = painterResource(id = R.drawable.rounded_keyboard_arrow_down_24),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(chevronRotation),
            )
            Switch(checked = checked, onCheckedChange = onCheckedChange)
            if (copyLinkAction != null) {
                SegmentedDropdownMenu(
                    expanded = showLinkMenu,
                    onDismissRequest = { showLinkMenu = false },
                ) {
                    CopyLinkMenuItem {
                        showLinkMenu = false
                        copyLinkAction()
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(animationSpec = tween(300)) + fadeIn(animationSpec = tween(300)),
            exit = shrinkVertically(animationSpec = tween(300)) + fadeOut(animationSpec = tween(300)),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                content = content,
            )
        }
    }
}

@Composable
internal fun SavedLiveWallpaperPreview(
    imageUrl: Any?,
    repository: SettingsRepository,
    onTap: () -> Unit,
    allowDock: Boolean = true,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val dockBounds by WallpaperDockBridge.bounds.collectAsState()
    val showDock =
        remember { repository.isLiveWallpaperDockEnabled() && PermissionUtils.isAccessibilityServiceEnabled(context) }
    val showClock = remember { repository.isLiveWallpaperClockEnabled() }
    val behindSubject =
        remember { repository.isLiveWallpaperClockBehindSubject() && WallpaperSubjectUtil.isSupported(context) }
    val clockStyle = remember(density) { LiveWallpaperClock.style(repository, density.density) }
    val clockNow by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            value = System.currentTimeMillis()
        }
    }
    LiveWallpaperHomePreview(
        imageUrl = imageUrl,
        progressiveBlurEnabled = remember { repository.isLiveWallpaperProgressiveBlurEnabled() },
        progressiveBlurHeight = remember { repository.getLiveWallpaperProgressiveBlurHeight() },
        showDock = showDock && allowDock,
        dockBounds = dockBounds,
        dockAnchorCenterYPx = { null },
        dockPaddingX = remember { repository.getLiveWallpaperDockPaddingX() },
        dockPaddingY = remember { repository.getLiveWallpaperDockPaddingY() },
        dockCornerRadius = remember { repository.getLiveWallpaperDockCornerRadius() },
        showClock = showClock,
        clockText = LiveWallpaperClock.format(repository.isLiveWallpaperClock24h(), Date(clockNow)),
        clockStyle = clockStyle,
        glassOpacity = remember { repository.getLiveWallpaperDockOpacity() },
        glassBlur = remember { repository.getLiveWallpaperGlassBlur() },
        glassStrongTint = remember { repository.isLiveWallpaperGlassStrongTint() },
        clockBehindSubject = behindSubject,
        clockAutoPosition = remember { repository.isLiveWallpaperClockAutoPosition() },
        onTap = onTap,
    )
}

@Composable
private fun LiveWallpaperHomePreview(
    imageUrl: Any?,
    progressiveBlurEnabled: Boolean,
    progressiveBlurHeight: Float,
    showDock: Boolean,
    dockBounds: AndroidRect?,
    dockAnchorCenterYPx: () -> Float?,
    dockPaddingX: Float,
    dockPaddingY: Float,
    dockCornerRadius: Float,
    showClock: Boolean,
    clockText: String,
    clockStyle: LiveWallpaperClock.Style,
    glassOpacity: Float,
    glassBlur: Float,
    glassStrongTint: Boolean,
    clockBehindSubject: Boolean,
    clockAutoPosition: Boolean,
    onTap: () -> Unit,
) {
    val density = LocalDensity.current
    val painter = rememberAsyncImagePainter(imageUrl)
    val bottomInsetPx = with(density) { WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().toPx() }
    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTap,
                ),
    ) {
        val widthPx = constraints.maxWidth
        val heightPx = constraints.maxHeight
        Image(
            painter = painter,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (progressiveBlurEnabled) {
            val edgePx = heightPx * progressiveBlurHeight.coerceIn(0.02f, 0.5f)
            PreviewProgressiveEdge(painter, widthPx, heightPx, edgePx, top = true)
            PreviewProgressiveEdge(painter, widthPx, heightPx, edgePx, top = false)
        }
        if (showDock) {
            PreviewDock(
                painter = painter,
                dockBounds = dockBounds,
                anchorCenterYPx = dockAnchorCenterYPx,
                paddingXDp = dockPaddingX,
                paddingYDp = dockPaddingY,
                opacity = glassOpacity,
                cornerRadiusDp = dockCornerRadius,
                blurDp = glassBlur,
                bottomInsetPx = bottomInsetPx,
                containerWidthPx = widthPx,
                containerHeightPx = heightPx,
                strongTint = glassStrongTint,
            )
        }
        if (showClock) {
            PreviewSubjectCutout(
                imageUrl = imageUrl.takeIf { clockBehindSubject },
                text = clockText,
                style = clockStyle,
                widthPx = widthPx,
                heightPx = heightPx,
                autoPosition = clockAutoPosition,
            ) { placedStyle ->
                PreviewGlassClock(
                    painter = painter,
                    text = clockText,
                    style = placedStyle,
                    opacity = glassOpacity,
                    blurDp = glassBlur,
                    widthPx = widthPx,
                    heightPx = heightPx,
                    strongTint = glassStrongTint,
                )
            }
        }
        if (painter.state is AsyncImagePainter.State.Loading) {
            LoadingIndicator(modifier = Modifier.align(Alignment.Center))
        }
    }
}

@Composable
private fun BoxScope.PreviewProgressiveEdge(
    painter: Painter,
    widthPx: Int,
    heightPx: Int,
    edgePx: Float,
    top: Boolean,
) {
    val density = LocalDensity.current
    val edge = edgePx.toInt().coerceIn(1, heightPx)
    val offsetY = if (top) 0 else heightPx - edge
    val edgeDp = with(density) { edge.toDp() }
    val alignment = if (top) Alignment.TopStart else Alignment.BottomStart
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val maxRadius = density.density * PREVIEW_EDGE_BLUR_DP
        for (step in 0 until PREVIEW_EDGE_BLUR_STEPS) {
            val effect =
                remember(step, edge, top, maxRadius) {
                    val radius = maxRadius * (step + 1) / PREVIEW_EDGE_BLUR_STEPS
                    val fullUntil = edge * (1f - (step + 1f) / PREVIEW_EDGE_BLUR_STEPS)
                    val goneAt = edge * (1f - step.toFloat() / PREVIEW_EDGE_BLUR_STEPS)
                    val mask =
                        if (top) {
                            android.graphics.LinearGradient(
                                0f, fullUntil, 0f, goneAt,
                                android.graphics.Color.BLACK, android.graphics.Color.TRANSPARENT,
                                android.graphics.Shader.TileMode.CLAMP,
                            )
                        } else {
                            android.graphics.LinearGradient(
                                0f, edge - fullUntil, 0f, edge - goneAt,
                                android.graphics.Color.BLACK, android.graphics.Color.TRANSPARENT,
                                android.graphics.Shader.TileMode.CLAMP,
                            )
                        }
                    android.graphics.RenderEffect
                        .createBlendModeEffect(
                            android.graphics.RenderEffect.createBlurEffect(radius, radius, android.graphics.Shader.TileMode.CLAMP),
                            android.graphics.RenderEffect.createShaderEffect(mask),
                            android.graphics.BlendMode.DST_IN,
                        ).asComposeRenderEffect()
                }
            Box(
                modifier =
                    Modifier
                        .align(alignment)
                        .fillMaxWidth()
                        .height(edgeDp)
                        .graphicsLayer {
                            renderEffect = effect
                            clip = true
                        },
            ) {
                Image(
                    painter = painter,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(Constraints.fixed(widthPx, heightPx))
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.place(0, -offsetY)
                            }
                        },
                )
            }
        }
    }
    val scrim = Color.Black.copy(alpha = PREVIEW_SCRIM_ALPHA)
    Box(
        modifier =
            Modifier
                .align(alignment)
                .fillMaxWidth()
                .height(edgeDp)
                .background(Brush.verticalGradient(if (top) listOf(scrim, Color.Transparent) else listOf(Color.Transparent, scrim))),
    )
}

private fun glassTintRes(night: Boolean, strong: Boolean): Int =
    when {
        night -> if (strong) AndroidR.color.system_accent1_700 else AndroidR.color.system_accent1_900
        else -> if (strong) AndroidR.color.system_accent1_200 else AndroidR.color.system_accent1_50
    }

@Composable
private fun PreviewSubjectCutout(
    imageUrl: Any?,
    text: String,
    style: LiveWallpaperClock.Style,
    widthPx: Int,
    heightPx: Int,
    autoPosition: Boolean,
    content: @Composable (LiveWallpaperClock.Style) -> Unit,
) {
    val context = LocalContext.current
    val subject by produceState<Bitmap?>(null, imageUrl, widthPx, heightPx) {
        value = null
        if (imageUrl == null) return@produceState
        val request =
            ImageRequest
                .Builder(context)
                .data(imageUrl)
                .size(widthPx, heightPx)
                .scale(Scale.FILL)
                .allowHardware(false)
                .build()
        val source = context.imageLoader.execute(request).drawable?.toBitmap() ?: return@produceState
        value = WallpaperSubjectUtil.foreground(context, source)
    }
    val matrix =
        remember(subject, widthPx, heightPx) {
            subject?.let {
                val scale = maxOf(widthPx.toFloat() / it.width, heightPx.toFloat() / it.height)
                Matrix().apply {
                    setScale(scale, scale)
                    postTranslate((widthPx - it.width * scale) / 2f, (heightPx - it.height * scale) / 2f)
                }
            }
        }
    val placed by produceState<LiveWallpaperClock.Style?>(null, subject, style, widthPx, heightPx, autoPosition) {
        val bitmap = subject
        val imageToScreen = matrix
        value =
            if (!autoPosition || bitmap == null || imageToScreen == null) {
                null
            } else {
                withContext(Dispatchers.Default) {
                    val paint = Paint().apply { typeface = ResourcesCompat.getFont(context, R.font.google_sans_flex) }
                    WallpaperClockPlacement.place(paint, bitmap, style, widthPx, heightPx, imageToScreen)
                }
            }
    }
    val coversClock =
        remember(subject, text, style, widthPx, heightPx) {
            val bitmap = subject ?: return@remember false
            val imageToScreen = matrix ?: return@remember false
            val paint = Paint().apply { typeface = ResourcesCompat.getFont(context, R.font.google_sans_flex) }
            val path = AndroidPath()
            LiveWallpaperClock.buildPath(paint, text, style, widthPx, heightPx, path)
            val bounds = RectF().also { path.computeBounds(it, true) }
            WallpaperSubjectUtil.coverage(bitmap, bounds, imageToScreen) > WallpaperSubjectUtil.MAX_CLOCK_COVERAGE
        }
    val erasePaint =
        remember {
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
        }
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val bitmap = subject
                    if (bitmap != null && matrix != null && (placed != null || !coversClock)) {
                        drawIntoCanvas { it.nativeCanvas.drawBitmap(bitmap, matrix, erasePaint) }
                    }
                },
    ) {
        content(placed ?: style)
    }
}

@Composable
private fun PreviewGlassClock(
    painter: Painter,
    text: String,
    style: LiveWallpaperClock.Style,
    opacity: Float,
    blurDp: Float,
    widthPx: Int,
    heightPx: Int,
    strongTint: Boolean,
) {
    val context = LocalContext.current
    val isNight = isSystemInDarkTheme()
    val tintColor =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            colorResource(glassTintRes(isNight, strongTint))
        } else if (isNight) {
            Color.Black
        } else {
            Color.White
        }
    val textPaint =
        remember {
            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                typeface = ResourcesCompat.getFont(context, R.font.google_sans_flex)
            }
        }
    val glyphs =
        remember(text, style, widthPx, heightPx) {
            android.graphics.Path().also {
                LiveWallpaperClock.buildPath(textPaint, text, style, widthPx, heightPx, it)
            }
        }
    val clip = remember(glyphs) { glyphs.asComposePath() }
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    clipPath(clip) { this@drawWithContent.drawContent() }
                },
    ) {
        Image(
            painter = painter,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .fillMaxSize()
                    .blur(blurDp.dp),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(tintColor.copy(alpha = opacity)),
        )
    }
}

private const val PREVIEW_EDGE_BLUR_DP = 28f
private const val PREVIEW_EDGE_BLUR_STEPS = 4
private const val PREVIEW_SCRIM_ALPHA = 0.18f
