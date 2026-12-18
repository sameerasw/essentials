/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - Wallpaper Staging
 * File: WallpaperStagingScreen.kt
 * Description: UI Screen for previewing, skipping, and staging tomorrow's mobile wallpaper.
 */

package com.sameerasw.essentials.ui.features.wallpaper

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.SubcomposeAsyncImage
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.data.repository.WallpaperStagingRepository
import com.sameerasw.essentials.domain.model.WallpaperInfo
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.components.EssentialsFloatingToolbar
import com.sameerasw.essentials.ui.composables.wallpaper.SavedLiveWallpaperPreview
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.ui.modifiers.BlurDirection
import com.sameerasw.essentials.ui.modifiers.progressiveBlur
import com.sameerasw.essentials.utils.HapticUtil
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WallpaperStagingScreen(
    onBack: () -> Unit,
    settingsRepository: SettingsRepository,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val stagingRepository = remember { WallpaperStagingRepository(settingsRepository) }

    val isOwner = remember { settingsRepository.getGitHubUser()?.login?.equals(OWNER_LOGIN, ignoreCase = true) == true }
    var accessKey by remember { mutableStateOf(settingsRepository.getUnsplashAccessKey() ?: "") }
    var showMenuSheet by remember { mutableStateOf(isOwner && accessKey.isBlank()) }
    var tempApiKey by remember { mutableStateOf(accessKey) }

    var isLoading by remember { mutableStateOf(true) }
    var isCommitting by remember { mutableStateOf(false) }
    var candidatePhotos by remember { mutableStateOf<List<WallpaperInfo>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var stagedQueue by remember { mutableStateOf<List<WallpaperInfo>>(emptyList()) }
    var historyIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val currentPhoto: WallpaperInfo? =
        candidatePhotos.getOrNull(currentIndex) ?: stagedQueue.firstOrNull()

    var picks by rememberSaveable(stateSaver = PicksSaver) { mutableStateOf<List<WallpaperInfo>>(emptyList()) }
    var showSubmitDialog by remember { mutableStateOf(false) }

    val queuePosition =
        currentPhoto?.let { photo -> stagedQueue.indexOfFirst { it.id == photo.id } } ?: -1
    val isCurrentStaged = queuePosition >= 0
    val pickPosition =
        currentPhoto?.let { photo -> picks.indexOfFirst { it.id == photo.id } } ?: -1
    val isCurrentPicked = pickPosition >= 0

    fun submitPicks(onSuccess: () -> Unit = {}) {
        if (picks.isEmpty() || isCommitting) return
        isCommitting = true
        val submitted = picks
        coroutineScope.launch {
            val success = stagingRepository.stageWallpapers(submitted)
            isCommitting = false
            if (success) {
                stagedQueue = stagedQueue + submitted.filter { pick -> stagedQueue.none { it.id == pick.id } }
                picks = picks - submitted.toSet()
                Toast.makeText(context, R.string.wallpaper_staging_staged_success, Toast.LENGTH_SHORT).show()
                onSuccess()
            } else {
                Toast.makeText(context, context.getString(R.string.wallpaper_commit_failed), Toast.LENGTH_LONG).show()
            }
        }
    }

    fun requestBack() {
        if (picks.isEmpty()) onBack() else showSubmitDialog = true
    }

    val isBlurEnabled =
        remember {
            settingsRepository.getBoolean(SettingsRepository.KEY_USE_BLUR, true)
        }

    var isLivePreview by remember {
        mutableStateOf(settingsRepository.getBoolean(SettingsRepository.KEY_WALLPAPER_STAGING_LIVE_PREVIEW, false))
    }
    var areControlsHidden by remember { mutableStateOf(false) }
    val showControls = !(isLivePreview && areControlsHidden)

    BackHandler(enabled = picks.isNotEmpty()) { showSubmitDialog = true }
    BackHandler(enabled = !showControls) { areControlsHidden = false }

    val density = LocalDensity.current
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topBlurHeightPx = with(density) { (statusBarHeight * 1.2f).toPx() }
    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomBlurHeightPx = with(density) { 150.dp.toPx() }

    var shuffledPages by remember { mutableStateOf<List<Int>>(emptyList()) }
    var nextPageIndex by remember { mutableIntStateOf(0) }
    var isFetchingMore by remember { mutableStateOf(false) }
    var pendingAdvance by remember { mutableStateOf(false) }
    var randomAvailable by remember { mutableStateOf(true) }
    var recentlySeen by remember { mutableStateOf(settingsRepository.getWallpaperStagingSeen().toSet()) }

    suspend fun gather(target: Int, exclude: Set<String>): List<WallpaperInfo> {
        val found = LinkedHashMap<String, WallpaperInfo>()
        fun accept(photos: List<WallpaperInfo>) =
            photos.forEach { if (it.id !in historyIds && it.id !in exclude && it.id !in recentlySeen) found.putIfAbsent(it.id, it) }

        var attempts = 0
        while (randomAvailable && found.size < target && attempts < RANDOM_ATTEMPTS) {
            attempts++
            val batch = stagingRepository.fetchRandomCollectionPhotos(accessKey)
            if (batch.isEmpty()) randomAvailable = false else accept(batch)
        }
        if (found.size < target && shuffledPages.isEmpty()) {
            val totalPages = stagingRepository.fetchCollectionTotalPages(accessKey)
            shuffledPages = (1..(if (totalPages > 0) totalPages else FALLBACK_PAGES)).shuffled()
            nextPageIndex = 0
        }
        while (found.size < target && nextPageIndex < shuffledPages.size) {
            val page = shuffledPages[nextPageIndex]
            nextPageIndex++
            accept(stagingRepository.fetchCollectionPhotos(accessKey, page))
        }
        return found.values.shuffled()
    }

    fun markSeen(photo: WallpaperInfo?) {
        val id = photo?.id ?: return
        if (id in recentlySeen) return
        recentlySeen = recentlySeen + id
        settingsRepository.markWallpaperStagingSeen(id)
    }

    fun fetchNextBatch() {
        if (accessKey.isBlank() || isFetchingMore) return

        isFetchingMore = true
        coroutineScope.launch {
            var fresh = gather(10, candidatePhotos.map { it.id }.toSet())
            if (fresh.isEmpty() && recentlySeen.isNotEmpty()) {
                settingsRepository.clearWallpaperStagingSeen()
                recentlySeen = emptySet()
                randomAvailable = true
                shuffledPages = emptyList()
                fresh = gather(10, candidatePhotos.map { it.id }.toSet())
            }
            if (fresh.isNotEmpty()) candidatePhotos = candidatePhotos + fresh
            if (pendingAdvance) {
                pendingAdvance = false
                currentIndex = if (currentIndex + 1 < candidatePhotos.size) currentIndex + 1 else 0
            }
            isFetchingMore = false
        }
    }

    fun showNext() {
        if (candidatePhotos.isEmpty()) return
        markSeen(candidatePhotos.getOrNull(currentIndex))
        if (currentIndex + 1 < candidatePhotos.size) {
            currentIndex++
            if (candidatePhotos.size - currentIndex <= 5) fetchNextBatch()
        } else {
            pendingAdvance = true
            fetchNextBatch()
        }
    }

    fun showPrevious() {
        if (currentIndex <= 0) return
        markSeen(candidatePhotos.getOrNull(currentIndex))
        currentIndex--
    }

    fun loadData() {
        if (!isOwner) {
            isLoading = true
            coroutineScope.launch {
                stagedQueue = stagingRepository.fetchStagedQueue()
                candidatePhotos = emptyList()
                isLoading = false
            }
            return
        }
        if (accessKey.isBlank()) {
            isLoading = false
            return
        }
        isLoading = true
        coroutineScope.launch {
            stagedQueue = stagingRepository.fetchStagedQueue()
            historyIds = stagingRepository.fetchMobileHistory()
            randomAvailable = true
            shuffledPages = emptyList()
            nextPageIndex = 0
            pendingAdvance = false

            var initial = gather(15, emptySet())
            if (initial.isEmpty() && recentlySeen.isNotEmpty()) {
                settingsRepository.clearWallpaperStagingSeen()
                recentlySeen = emptySet()
                randomAvailable = true
                shuffledPages = emptyList()
                initial = gather(15, emptySet())
            }

            val randomized = initial.toMutableList()
            // Queued wallpapers lead the list, in queue order
            val queued = stagedQueue
            randomized.removeAll { photo -> queued.any { it.id == photo.id } }
            randomized.addAll(0, queued)

            candidatePhotos = randomized
            currentIndex = 0
            isLoading = false
        }
    }

    LaunchedEffect(accessKey) {
        if (!isOwner || accessKey.isNotBlank()) {
            loadData()
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .progressiveBlur(
                    blurRadius = if (isBlurEnabled && !isLivePreview) 40f else 0f,
                    height = topBlurHeightPx,
                    direction = BlurDirection.TOP,
                    showGradientOverlay = !isLivePreview,
                ),
    ) {
        // Main Image Preview
        if (isLoading) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    LoadingIndicator(modifier = Modifier.size(44.dp))
                }
            }
        } else if (currentPhoto != null) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (isLivePreview) {
                    SavedLiveWallpaperPreview(
                        imageUrl = currentPhoto.urlMobile,
                        repository = settingsRepository,
                        allowDock = !showControls,
                        onTap = {
                            HapticUtil.performUIHaptic(view)
                            areControlsHidden = !areControlsHidden
                        },
                    )
                } else {
                    SubcomposeAsyncImage(
                        model = currentPhoto.urlMobile,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .progressiveBlur(
                                    blurRadius = if (isBlurEnabled) 40f else 0f,
                                    height = bottomBlurHeightPx,
                                    direction = BlurDirection.BOTTOM,
                                ),
                        loading = {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.surfaceContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                LoadingIndicator(modifier = Modifier.size(36.dp))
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
                                    painter = painterResource(id = R.drawable.rounded_wallpaper_24),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(48.dp),
                                )
                            }
                        },
                    )
                }

            }
        } else {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(32.dp),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.rounded_wallpaper_24),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(56.dp),
                    )
                    TranslatableText(
                        stringResId = if (isOwner) R.string.wallpaper_staging_error else R.string.wallpaper_staging_not_set,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (isOwner) {
                        Button(
                            onClick = {
                                HapticUtil.performUIHaptic(view)
                                showMenuSheet = true
                            },
                        ) {
                            TranslatableText(R.string.wallpaper_staging_set_api_key)
                        }
                    }
                }
            }
        }

        
        AnimatedVisibility(
            visible = isOwner && currentPhoto != null && !isLoading && showControls,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 96.dp + bottomPadding)
                    .zIndex(2f),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (candidatePhotos.isNotEmpty()) {
                    val carouselState = rememberCarouselState(initialItem = currentIndex) { candidatePhotos.size }

                    LaunchedEffect(currentIndex) { carouselState.animateScrollToItem(currentIndex) }
                    LaunchedEffect(carouselState) {
                        snapshotFlow { carouselState.currentItem }
                            .drop(1)
                            .collect { HapticUtil.performSliderHaptic(view) }
                    }
                    LaunchedEffect(carouselState.currentItem, candidatePhotos.size) {
                        if (candidatePhotos.size - carouselState.currentItem <= CAROUSEL_PREFETCH) fetchNextBatch()
                    }

                    HorizontalMultiBrowseCarousel(
                        state = carouselState,
                        preferredItemWidth = 80.dp,
                        itemSpacing = 8.dp,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(128.dp),
                    ) { index ->
                        val photo = candidatePhotos[index]
                        val isSelected = index == currentIndex
                        val isMarked = picks.any { it.id == photo.id } || stagedQueue.any { it.id == photo.id }
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .maskClip(MaterialTheme.shapes.large)
                                    .clickable {
                                        HapticUtil.performUIHaptic(view)
                                        markSeen(currentPhoto)
                                        currentIndex = index
                                    },
                        ) {
                            SubcomposeAsyncImage(
                                model = photo.urlMobile.replace("w=1080", "w=320"),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (isSelected) {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                )
                            }
                            if (isMarked) {
                                Icon(
                                    painter = painterResource(id = R.drawable.rounded_check_24),
                                    contentDescription = stringResource(R.string.wallpaper_staging_picked),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                                            .padding(4.dp)
                                            .size(20.dp),
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = {
                            HapticUtil.performMediumHaptic(view)
                            showPrevious()
                        },
                        enabled = currentIndex > 0,
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(72.dp),
                        shape = ButtonGroupDefaults.connectedLeadingButtonShapes().shape,
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.rounded_arrow_back_24),
                            contentDescription = stringResource(R.string.action_back),
                            modifier = Modifier.size(28.dp),
                        )
                    }

                    Button(
                        onClick = {
                            if (currentPhoto == null || isCommitting || isCurrentStaged) return@Button
                            HapticUtil.performThumpHaptic(context)
                            picks =
                                if (isCurrentPicked) {
                                    picks.filterNot { it.id == currentPhoto.id }
                                } else {
                                    picks + currentPhoto
                                }
                        },
                        enabled = !isCommitting && !isCurrentStaged,
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(72.dp),
                        shape = MaterialTheme.shapes.extraSmall,
                        contentPadding = PaddingValues(0.dp),
                        colors =
                            if (isCurrentStaged) {
                                ButtonDefaults.buttonColors(
                                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                )
                            } else {
                                ButtonDefaults.buttonColors()
                            },
                    ) {
                        Icon(
                            painter =
                                painterResource(
                                    id = if (isCurrentStaged || isCurrentPicked) R.drawable.rounded_check_24 else R.drawable.rounded_bookmark_24,
                                ),
                            contentDescription =
                                stringResource(
                                    if (isCurrentStaged || isCurrentPicked) {
                                        R.string.wallpaper_staging_picked
                                    } else {
                                        R.string.wallpaper_staging_stage
                                    },
                                ),
                            modifier = Modifier.size(28.dp),
                        )
                    }

                    FilledTonalButton(
                        onClick = {
                            HapticUtil.performMediumHaptic(view)
                            showNext()
                        },
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(72.dp),
                        shape = ButtonGroupDefaults.connectedTrailingButtonShapes().shape,
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.rounded_arrow_forward_24),
                            contentDescription = stringResource(R.string.wallpaper_staging_next),
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }
        }

        if (showControls) {
            EssentialsFloatingToolbar(
                title = stringResource(R.string.feat_wallpaper_staging_title),
                onBackClick = {
                    HapticUtil.performUIHaptic(view)
                    requestBack()
                },
                fabAction = {
                    HapticUtil.performUIHaptic(view)
                    tempApiKey = accessKey
                    showMenuSheet = true
                },
                fabIconRes = R.drawable.rounded_more_vert_24,
                fabContentDescription = stringResource(R.string.content_desc_more_options),
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .zIndex(1f),
            )
        }

        if (showSubmitDialog) {
            AlertDialog(
                onDismissRequest = { showSubmitDialog = false },
                title = { TranslatableText(R.string.feat_wallpaper_staging_title) },
                text = {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(picks, key = { it.id }) { pick ->
                            SubcomposeAsyncImage(
                                model = pick.urlMobile,
                                contentDescription = stringResource(R.string.wallpaper_staging_clear),
                                contentScale = ContentScale.Crop,
                                modifier =
                                    Modifier
                                        .size(width = 72.dp, height = 128.dp)
                                        .clip(MaterialTheme.shapes.medium)
                                        .clickable {
                                            HapticUtil.performUIHaptic(view)
                                            picks = picks - pick
                                            if (picks.isEmpty()) showSubmitDialog = false
                                        },
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            HapticUtil.performHeavyHaptic(view)
                            showSubmitDialog = false
                            submitPicks(onSuccess = onBack)
                        },
                        enabled = !isCommitting,
                    ) {
                        TranslatableText(R.string.translation_submit)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            HapticUtil.performUIHaptic(view)
                            showSubmitDialog = false
                            picks = emptyList()
                            onBack()
                        },
                    ) {
                        TranslatableText(R.string.translation_discard)
                    }
                },
            )
        }

        if (showMenuSheet) {
            EssentialsBottomSheet(
                onDismissRequest = { showMenuSheet = false },
                scrollState = rememberScrollState(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    currentPhoto?.let { photo ->
                        RoundedCardContainer {
                            IconToggleItem(
                                iconRes = R.drawable.rounded_open_in_new_24,
                                title = stringResource(R.string.wallpaper_photo_by, photo.authorName),
                                subtitle =
                                    when {
                                        isCurrentStaged ->
                                            "${stringResource(R.string.wallpaper_staging_staged_badge)} #${queuePosition + 1}"
                                        isCurrentPicked ->
                                            "${stringResource(R.string.wallpaper_staging_picked)} #${stagedQueue.size + pickPosition + 1}"
                                        else -> null
                                    },
                                showToggle = false,
                                onClick = {
                                    HapticUtil.performUIHaptic(view)
                                    val url = photo.photoLink.ifBlank { photo.authorLink }
                                    if (url.isNotBlank()) {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                },
                            )
                        }
                    }

                    RoundedCardContainer {
                        IconToggleItem(
                            iconRes = R.drawable.rounded_slow_motion_video_24,
                            title = stringResource(R.string.wallpaper_staging_live_preview),
                            isChecked = isLivePreview,
                            onCheckedChange = { checked ->
                                HapticUtil.performUIHaptic(view)
                                isLivePreview = checked
                                areControlsHidden = false
                                settingsRepository.putBoolean(SettingsRepository.KEY_WALLPAPER_STAGING_LIVE_PREVIEW, checked)
                            },
                        )
                        if (isOwner && stagedQueue.isNotEmpty()) {
                            IconToggleItem(
                                iconRes = R.drawable.rounded_delete_24,
                                title = stringResource(R.string.wallpaper_staging_clear),
                                showToggle = false,
                                enabled = !isCommitting,
                                onClick = {
                                    HapticUtil.performHeavyHaptic(view)
                                    isCommitting = true
                                    coroutineScope.launch {
                                        val success = stagingRepository.clearStagedQueue()
                                        isCommitting = false
                                        if (success) stagedQueue = emptyList()
                                        Toast.makeText(
                                            context,
                                            if (success) R.string.wallpaper_staging_cleared_success else R.string.wallpaper_commit_failed,
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                },
                            )
                        }
                    }

                    if (isOwner) {
                        RoundedCardContainer {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surfaceBright)
                                        .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = tempApiKey,
                                    onValueChange = { tempApiKey = it },
                                    label = { TranslatableText(R.string.wallpaper_staging_set_api_key) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                FilledIconButton(
                                    onClick = {
                                        HapticUtil.performUIHaptic(view)
                                        accessKey = tempApiKey.trim()
                                        settingsRepository.setUnsplashAccessKey(accessKey)
                                        showMenuSheet = false
                                        loadData()
                                    },
                                    enabled = tempApiKey.trim() != accessKey,
                                    modifier =
                                        Modifier
                                            .padding(top = 8.dp)
                                            .size(52.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.rounded_save_24),
                                        contentDescription = stringResource(R.string.action_save),
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                HapticUtil.performThumpHaptic(context)
                                submitPicks(onSuccess = { showMenuSheet = false })
                            },
                            enabled = picks.isNotEmpty() && !isCommitting,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(56.dp),
                        ) {
                            if (isCommitting) {
                                LoadingIndicator(modifier = Modifier.size(24.dp))
                            } else {
                                Icon(
                                    painter = painterResource(id = R.drawable.rounded_send_24),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                val submitLabel = stringResource(R.string.translation_submit)
                                Text(if (picks.isEmpty()) submitLabel else "$submitLabel (${picks.size})")
                            }
                        }
                    }
                }
            }
        }
    }
}

private val PicksSaver =
    listSaver<List<WallpaperInfo>, String>(
        save = { picks ->
            picks.flatMap {
                listOf(it.id, it.url, it.urlMobile, it.urlFull, it.authorName, it.authorUsername, it.authorLink, it.photoLink, it.updatedAt)
            }
        },
        restore = { values ->
            values.chunked(9).map { WallpaperInfo(it[0], it[1], it[2], it[3], it[4], it[5], it[6], it[7], it[8]) }
        },
    )

private const val OWNER_LOGIN = "sameerasw"
private const val RANDOM_ATTEMPTS = 3
private const val FALLBACK_PAGES = 10
private const val CAROUSEL_PREFETCH = 6
