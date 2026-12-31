/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Background Services & Receivers
 * File: LiveWallpaperService.kt
 * Description: Background service component for LiveWallpaperService.kt.
 */

package com.sameerasw.essentials.services

import com.sameerasw.island.plugins.media.MediaSessionSource
import android.R as AndroidR
import android.animation.ValueAnimator
import android.app.KeyguardManager
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.BlendMode
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.util.DisplayMetrics
import android.view.Choreographer
import android.view.SurfaceHolder
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.PathInterpolator
import androidx.annotation.OptIn
import androidx.core.content.res.ResourcesCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.palette.graphics.Palette
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.data.repository.WallpaperRepository
import com.sameerasw.essentials.services.handlers.WallpaperDockBridge
import com.sameerasw.essentials.utils.AnimatedWallpaper
import com.sameerasw.essentials.utils.AnimatedWallpaperPlayer
import com.sameerasw.essentials.utils.WallpaperClockPlacement
import com.sameerasw.essentials.utils.WallpaperSubjectUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class LiveWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = VideoEngine()

    inner class VideoEngine : Engine() {
        private var exoPlayer: ExoPlayer? = null
        private var animatedPlayer: AnimatedWallpaperPlayer? = null
        private lateinit var repository: SettingsRepository
        private val executor = Handler(Looper.getMainLooper())
        private val keyguardManager by lazy { getSystemService(KEYGUARD_SERVICE) as KeyguardManager }
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

        private var surfaceReady = false
        private var imageMode = false
        private var imageLoadJob: Job? = null
        private var dailyBitmap: Bitmap? = null
        private var subjectBitmap: Bitmap? = null
        private var subjectJob: Job? = null
        private var subjectCoverageKey: String? = null
        private var placementKey: String? = null
        private var placedStyle: LiveWallpaperClock.Style? = null
        private var subjectCoversClock = false
        private val subjectPaint =
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
        private val clockBoundsPath = Path()
        private var dailyColors: WallpaperColors? = null
        private var colorsJob: Job? = null
        private var blurCacheKey: String? = null
        private var blurNode: RenderNode? = null
        private var blurFallback: Bitmap? = null
        private var revealProgress = 0f
        private var revealAnimator: ValueAnimator? = null
        private var zoomProgress = 0f
        private var dockRect: RectF? = null
        private var dockAlpha = 0f
        private var dockAnimator: ValueAnimator? = null
        private var zoomAnimator: ValueAnimator? = null
        private var mediaTracker: LiveWallpaperMediaTracker? = null
        private val artHandler = Handler(Looper.getMainLooper())
        private var currentArt: Bitmap? = null
        private var currentArtKey: String? = null
        private var outgoingArt: Bitmap? = null
        private var currentArtShade = Color.BLACK
        private var outgoingArtShade = Color.BLACK
        private val artFadePaint = Paint()
        private val edgeNodes = arrayOfNulls<RenderNode>(EDGE_BLUR_STEPS * 2)
        private var isMusicPlaying = false
        private var artProgress = 0f
        private var artSwap = 1f
        private var artAnimator: ValueAnimator? = null
        private var artSwapAnimator: ValueAnimator? = null
        private val artPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        private var hideArtPending = false
        private val hideArtRunnable =
            Runnable {
                hideArtPending = false
                isMusicPlaying = false
                animateArtTo(0f)
            }
        private var drawScheduled = false
        private val frameCallback =
            Choreographer.FrameCallback {
                drawScheduled = false
                drawImage()
            }

        private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        private val maskPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
        private val scrimPaint = Paint()
        private val dockClipPath = Path()
        private var dockBlurNode: RenderNode? = null
        private val dockTintPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val clockPaint by lazy {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = ResourcesCompat.getFont(applicationContext, R.font.google_sans_flex)
                textAlign = Paint.Align.LEFT
            }
        }
        private val clockPath = Path()
        private var clockPathKey: String? = null
        private val clockCharPath = Path()
        private var clockShownText: String? = null
        private var clockPreviousText: String? = null
        private var clockChangeStart = 0L
        private var clockEnterProgress = 1f
        private var clockEnterPending = false
        private var clockEnterAnimator: ValueAnimator? = null
        private val clockEasing = PathInterpolator(0.2f, 0f, 0f, 1f)

        private fun applyLoop() {
            val loop = repository.isLiveWallpaperLoopEnabled()
            exoPlayer?.repeatMode = if (loop) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
            animatedPlayer?.loop = loop
        }

        private fun play() {
            exoPlayer?.play()
            animatedPlayer?.play()
        }

        private fun pause() {
            exoPlayer?.pause()
            animatedPlayer?.pause()
        }

        private fun rewind() {
            exoPlayer?.pause()
            exoPlayer?.seekTo(0)
            animatedPlayer?.rewind()
        }

        private val livePrefsListener =
            SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                when (key) {
                    SettingsRepository.KEY_LIVE_WALLPAPER_SELECTED_VIDEO -> applyMode()
                    SettingsRepository.KEY_LIVE_WALLPAPER_LOOP -> applyLoop()
                    SettingsRepository.KEY_LIVE_WALLPAPER_IMAGE_SOURCE,
                    SettingsRepository.KEY_LIVE_WALLPAPER_CUSTOM_IMAGE_VERSION,
                    -> {
                        if (imageMode) {
                            onDailyLiveActivated()
                            if (surfaceReady) loadDailyImage()
                        }
                    }
                    SettingsRepository.KEY_LIVE_WALLPAPER_CLOCK_BEHIND_SUBJECT -> loadSubject()
                    SettingsRepository.KEY_LIVE_WALLPAPER_ALBUM_ART -> {
                        updateMediaTracking()
                        animateArtTo(artTarget())
                    }
                    SettingsRepository.KEY_LIVE_WALLPAPER_PLAYBACK_TRIGGER -> {
                        if (isVisible && !keyguardManager.isKeyguardLocked) {
                            play()
                        } else if (isVisible &&
                            repository.getLiveWallpaperPlaybackTrigger() == SettingsRepository.LIVE_WALLPAPER_TRIGGER_SCREEN_ON
                        ) {
                            play()
                        }
                    }
                    SettingsRepository.KEY_LIVE_WALLPAPER_PROGRESSIVE_BLUR,
                    SettingsRepository.KEY_LIVE_WALLPAPER_PROGRESSIVE_BLUR_HEIGHT,
                    SettingsRepository.KEY_LIVE_WALLPAPER_DOCK,
                    SettingsRepository.KEY_LIVE_WALLPAPER_DOCK_PADDING,
                    SettingsRepository.KEY_LIVE_WALLPAPER_DOCK_PADDING_X,
                    SettingsRepository.KEY_LIVE_WALLPAPER_DOCK_PADDING_Y,
                    SettingsRepository.KEY_LIVE_WALLPAPER_DOCK_OPACITY,
                    SettingsRepository.KEY_LIVE_WALLPAPER_DOCK_CORNER_RADIUS,
                    SettingsRepository.KEY_LIVE_WALLPAPER_GLASS_BLUR,
                    SettingsRepository.KEY_LIVE_WALLPAPER_GLASS_STRONG_TINT,
                    SettingsRepository.KEY_LIVE_WALLPAPER_CLOCK,
                    SettingsRepository.KEY_LIVE_WALLPAPER_CLOCK_AUTO_POSITION,
                    SettingsRepository.KEY_LIVE_WALLPAPER_CLOCK_SIZE,
                    SettingsRepository.KEY_LIVE_WALLPAPER_CLOCK_WEIGHT,
                    SettingsRepository.KEY_LIVE_WALLPAPER_CLOCK_WIDTH,
                    SettingsRepository.KEY_LIVE_WALLPAPER_CLOCK_ROUND,
                    SettingsRepository.KEY_LIVE_WALLPAPER_CLOCK_24H,
                    SettingsRepository.KEY_LIVE_WALLPAPER_CLOCK_POSITION,
                    SettingsRepository.KEY_LIVE_WALLPAPER_CLOCK_GRADE,
                    SettingsRepository.KEY_LIVE_WALLPAPER_CLOCK_SLANT,
                    SettingsRepository.KEY_LIVE_WALLPAPER_CLOCK_STRETCH,
                    SettingsRepository.KEY_LIVE_WALLPAPER_CLOCK_LETTER_SPACING,
                    SettingsRepository.KEY_LIVE_WALLPAPER_CLOCK_HORIZONTAL_POSITION,
                    -> {
                        revealProgress = revealTarget()
                        requestDraw()
                    }
                }
            }

        private val prefsListener =
            SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == SettingsRepository.KEY_DAILY_WALLPAPER_LAST_URL_MOBILE && imageMode && !isUsingCustomImage(this@LiveWallpaperService, repository)) {
                    loadDailyImage()
                }
                if (key == SettingsRepository.KEY_WALLPAPER_MEDIA_EXCLUDED_APPS) mediaTracker?.refresh()
            }

        private val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context?,
                    intent: Intent?,
                ) {
                    when (intent?.action) {
                        Intent.ACTION_USER_PRESENT -> {
                            play()
                            // keyguard can still report locked while USER_PRESENT is delivered
                            playClockEntrance()
                            animateRevealTo(if (revealAllowed()) 1f else 0f)
                            animateZoomTo(0f, ZOOM_OUT_DURATION)
                            animateArtTo(artTarget(locked = false))
                        }

                        Intent.ACTION_SCREEN_OFF -> {
                            holdClockEntrance()
                            setRevealImmediately(0f)
                            setZoomImmediately(0f)
                            setArtImmediately(artTarget(locked = true))
                            discardBlurNode()
                            executor.removeCallbacksAndMessages(null)
                            executor.postDelayed({
                                rewind()
                            }, 500)
                        }

                        Intent.ACTION_CONFIGURATION_CHANGED -> requestDraw()

                        Intent.ACTION_TIME_TICK,
                        Intent.ACTION_TIME_CHANGED,
                        Intent.ACTION_TIMEZONE_CHANGED,
                        -> if (repository.isLiveWallpaperClockEnabled()) requestDraw()

                        Intent.ACTION_SCREEN_ON -> {
                            setArtImmediately(artTarget())
                            if (keyguardManager.isKeyguardLocked) {
                                holdClockEntrance()
                                setRevealImmediately(0f)
                                if (zoomAllowed()) animateZoomTo(1f, ZOOM_IN_DURATION)
                            } else {
                                playClockEntrance()
                                animateRevealTo(revealTarget())
                            }

                            val shouldPlay =
                                isPreview ||
                                    !keyguardManager.isKeyguardLocked ||
                                    repository.getLiveWallpaperPlaybackTrigger() == SettingsRepository.LIVE_WALLPAPER_TRIGGER_SCREEN_ON

                            if (shouldPlay) {
                                executor.removeCallbacksAndMessages(null)
                                play()
                            } else {
                                executor.removeCallbacksAndMessages(null)
                                executor.postDelayed({
                                    rewind()
                                }, 500)
                            }
                        }
                    }
                }
            }

        override fun onCreate(surfaceHolder: SurfaceHolder?) {
            super.onCreate(surfaceHolder)
            repository = SettingsRepository(applicationContext)
            imageMode = repository.isLiveWallpaperDailyImageSelected()

            val filter =
                IntentFilter().apply {
                    addAction(Intent.ACTION_USER_PRESENT)
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_CONFIGURATION_CHANGED)
                    addAction(Intent.ACTION_TIME_TICK)
                    addAction(Intent.ACTION_TIME_CHANGED)
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                }
            registerReceiver(receiver, filter)

            repository.registerOnSharedPreferenceChangeListener(prefsListener)
            repository.registerLiveWallpaperPrefsListener(livePrefsListener)
            if (imageMode) onDailyLiveActivated()
            updateMediaTracking()
            scope.launch { WallpaperDockBridge.bounds.collect { onDockBoundsChanged(it) } }
        }

        private fun updateMediaTracking() {
            val active = imageMode && !isPreview && repository.getLiveWallpaperAlbumArtMode() != SettingsRepository.LIVE_WALLPAPER_ALBUM_ART_NONE
            if (active) {
                val tracker =
                    mediaTracker ?: LiveWallpaperMediaTracker(applicationContext, repository, ::onMediaChanged).also { mediaTracker = it }
                tracker.start()
            } else {
                mediaTracker?.stop()
                artHandler.removeCallbacks(hideArtRunnable)
                hideArtPending = false
                isMusicPlaying = false
                animateArtTo(0f)
            }
        }

        private fun onMediaChanged(
            art: Bitmap?,
            key: String?,
            playing: Boolean,
        ) {
            if (!playing || art == null) {
                // short grace period so track skips and brief pauses don't flash the wallpaper
                if (isMusicPlaying && !hideArtPending) {
                    hideArtPending = true
                    artHandler.postDelayed(hideArtRunnable, ART_HIDE_DELAY)
                }
                return
            }
            artHandler.removeCallbacks(hideArtRunnable)
            hideArtPending = false
            isMusicPlaying = true
            if (key != currentArtKey) {
                val previous = currentArt
                val previousShade = currentArtShade
                currentArtKey = key
                currentArt = art
                currentArtShade = darkAccentShade(art)
                if (previous != null && artProgress > 0f) crossfadeArt(previous, previousShade)
            } else {
                if (!MediaSessionSource.sameArtwork(art, currentArt)) currentArtShade = darkAccentShade(art)
                currentArt = art
            }
            animateArtTo(artTarget())
            requestDraw()
        }

        private fun artTarget(locked: Boolean = keyguardManager.isKeyguardLocked): Float {
            if (!imageMode || currentArt == null || !isMusicPlaying) return 0f
            return when (repository.getLiveWallpaperAlbumArtMode()) {
                SettingsRepository.LIVE_WALLPAPER_ALBUM_ART_LOCK -> if (locked) 1f else 0f
                SettingsRepository.LIVE_WALLPAPER_ALBUM_ART_HOME -> if (locked) 0f else 1f
                SettingsRepository.LIVE_WALLPAPER_ALBUM_ART_BOTH -> 1f
                else -> 0f
            }
        }

        private fun setArtImmediately(value: Float) {
            if (!imageMode) return
            artAnimator?.cancel()
            artProgress = value
            if (value == 0f) clearArtIfHidden()
            requestDraw()
        }

        private fun animateArtTo(target: Float) {
            artAnimator?.cancel()
            if (artProgress == target) {
                if (target == 0f) clearArtIfHidden()
                return
            }
            artAnimator =
                ValueAnimator.ofFloat(artProgress, target).apply {
                    duration = ART_FADE_DURATION
                    interpolator = DecelerateInterpolator(1.4f)
                    addUpdateListener {
                        artProgress = it.animatedValue as Float
                        if (artProgress == 0f) clearArtIfHidden()
                        requestDraw()
                    }
                    start()
                }
        }

        private fun crossfadeArt(
            previous: Bitmap,
            previousShade: Int,
        ) {
            artSwapAnimator?.cancel()
            outgoingArt = previous
            outgoingArtShade = previousShade
            artSwap = 0f
            artSwapAnimator =
                ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = ART_FADE_DURATION
                    interpolator = DecelerateInterpolator(1.4f)
                    addUpdateListener {
                        artSwap = it.animatedValue as Float
                        if (artSwap >= 1f) outgoingArt = null
                        requestDraw()
                    }
                    start()
                }
        }

        private fun clearArtIfHidden() {
            if (isMusicPlaying) return
            currentArt = null
            currentArtKey = null
            outgoingArt = null
        }

        private fun onDockBoundsChanged(bounds: Rect?) {
            val target = bounds?.let { RectF(it) }
            val from = dockRect
            val fromAlpha = dockAlpha
            val targetAlpha = if (target != null) 1f else 0f
            dockAnimator?.cancel()
            if (target != null && from == null) dockRect = RectF(target)
            dockAnimator =
                ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = DOCK_ANIM_DURATION
                    interpolator = DecelerateInterpolator(1.5f)
                    addUpdateListener {
                        val t = it.animatedValue as Float
                        dockAlpha = fromAlpha + (targetAlpha - fromAlpha) * t
                        if (target != null && from != null) {
                            dockRect =
                                RectF(
                                    from.left + (target.left - from.left) * t,
                                    from.top + (target.top - from.top) * t,
                                    from.right + (target.right - from.right) * t,
                                    from.bottom + (target.bottom - from.bottom) * t,
                                )
                        }
                        if (t >= 1f && target == null) dockRect = null
                        requestDraw()
                    }
                    start()
                }
        }

        // the live wallpaper takes over daily updates, so the static auto-apply is switched off
        private fun onDailyLiveActivated() {
            if (isPreview) return
            if (repository.getBoolean(SettingsRepository.KEY_DAILY_WALLPAPER_AUTO_UPDATE, false)) {
                repository.putBoolean(SettingsRepository.KEY_DAILY_WALLPAPER_AUTO_UPDATE, false)
                repository.remove(SettingsRepository.KEY_DAILY_WALLPAPER_AUTO_UPDATE_TIME)
                repository.remove(SettingsRepository.KEY_DAILY_WALLPAPER_RETRY_COUNT)
            }
            if (!isUsingCustomImage(applicationContext, repository)) DailyWallpaperWorker.ensurePeriodic(applicationContext)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            if (imageMode) {
                if (visible) {
                    revealAnimator?.cancel()
                    revealProgress = revealTarget()
                    if (!keyguardManager.isKeyguardLocked) {
                        zoomAnimator?.cancel()
                        zoomProgress = 0f
                        playClockEntrance()
                    } else {
                        holdClockEntrance()
                    }
                    artAnimator?.cancel()
                    artProgress = artTarget()
                    drawImage()
                }
                return
            }
            if (visible) {
                val shouldPlay =
                    isPreview ||
                        !keyguardManager.isKeyguardLocked ||
                        repository.getLiveWallpaperPlaybackTrigger() == SettingsRepository.LIVE_WALLPAPER_TRIGGER_SCREEN_ON
                if (shouldPlay) play() else animatedPlayer?.draw()
            } else {
                pause()
            }
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            surfaceReady = true
            if (imageMode) {
                revealProgress = revealTarget()
                loadDailyImage()
            } else {
                createPlayer(holder)
            }
        }

        private fun selectedIsImage() =
            AnimatedWallpaper.isImage(applicationContext, repository.getLiveWallpaperSelectedVideo())

        private fun shouldPlayNow() =
            isPreview ||
                !keyguardManager.isKeyguardLocked ||
                repository.getLiveWallpaperPlaybackTrigger() == SettingsRepository.LIVE_WALLPAPER_TRIGGER_SCREEN_ON

        private fun createAnimatedPlayer(holder: SurfaceHolder) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
            releasePlayer()
            val uri = Uri.parse(repository.getLiveWallpaperSelectedVideo())
            val player = AnimatedWallpaperPlayer(applicationContext, scope, uri, holder) { isVisible }
            animatedPlayer = player
            player.loop = repository.isLiveWallpaperLoopEnabled()
            player.load()
            if (shouldPlayNow()) player.play()
        }

        @OptIn(UnstableApi::class)
        private fun createPlayer(holder: SurfaceHolder) {
            if (selectedIsImage()) {
                createAnimatedPlayer(holder)
                return
            }
            val renderersFactory = DefaultRenderersFactory(applicationContext)
            val player = ExoPlayer.Builder(applicationContext, renderersFactory).build()
            exoPlayer = player

            player.apply {
                setVideoSurfaceHolder(holder)
                repeatMode = if (repository.isLiveWallpaperLoopEnabled()) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
                volume = 0f
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
                loadSelectedVideo()
                playWhenReady = shouldPlayNow()
            }
        }

        private fun releasePlayer() {
            exoPlayer?.release()
            exoPlayer = null
            animatedPlayer?.release()
            animatedPlayer = null
        }

        private fun applyMode() {
            val daily = repository.isLiveWallpaperDailyImageSelected()
            if (daily) {
                releasePlayer()
                imageMode = true
                onDailyLiveActivated()
                revealProgress = revealTarget()
                updateMediaTracking()
                if (surfaceReady) loadDailyImage()
            } else {
                imageMode = false
                imageLoadJob?.cancel()
                clockEnterAnimator?.cancel()
                clockEnterPending = false
                clockEnterProgress = 1f
                revealAnimator?.cancel()
                zoomAnimator?.cancel()
                zoomProgress = 0f
                updateMediaTracking()
                artAnimator?.cancel()
                artProgress = 0f
                clearImageState()
                val player = exoPlayer
                if (player != null && !selectedIsImage()) {
                    loadSelectedVideo()
                } else if (surfaceReady) {
                    createPlayer(surfaceHolder)
                }
            }
        }

        @OptIn(UnstableApi::class)
        private fun loadSelectedVideo() {
            val videoName = repository.getLiveWallpaperSelectedVideo()
            val resId = resources.getIdentifier(videoName, "raw", packageName)
            val mediaItem =
                if (resId != 0) {
                    MediaItem.fromUri("android.resource://$packageName/$resId")
                } else {
                    try {
                        MediaItem.fromUri(Uri.parse(videoName))
                    } catch (e: Exception) {
                        null
                    }
                }

            mediaItem?.let {
                exoPlayer?.setMediaItem(it)
                exoPlayer?.prepare()
            }
        }

        private fun isLockScreenOnlyEngine(): Boolean =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                wallpaperFlags == WallpaperManager.FLAG_LOCK

        // drives everything that only shows once unlocked: edge blur and the dock container
        private fun revealAllowed(): Boolean =
            (
                repository.isLiveWallpaperProgressiveBlurEnabled() ||
                    repository.isLiveWallpaperDockEnabled() ||
                    repository.isLiveWallpaperClockEnabled()
            ) &&
                !isLockScreenOnlyEngine()

        private fun revealTarget(): Float =
            when {
                !revealAllowed() -> 0f
                isPreview -> 1f
                keyguardManager.isKeyguardLocked -> 0f
                else -> 1f
            }

        private fun setRevealImmediately(value: Float) {
            if (!imageMode) return
            revealAnimator?.cancel()
            revealProgress = value
            drawImage()
        }

        private fun holdClockEntrance() {
            if (isPreview) return
            clockEnterAnimator?.cancel()
            clockEnterProgress = 0f
            clockEnterPending = true
        }

        private fun playClockEntrance() {
            if (!imageMode || !clockEnterPending || !isVisible) return
            clockEnterPending = false
            clockEnterAnimator =
                ValueAnimator.ofFloat(0f, 1f).apply {
                    startDelay = CLOCK_ENTER_DELAY
                    duration = CLOCK_ENTER_DURATION
                    interpolator = clockEasing
                    addUpdateListener {
                        clockEnterProgress = it.animatedValue as Float
                        requestDraw()
                    }
                    start()
                }
        }

        private fun zoomAllowed(): Boolean = !isPreview && repository.isLiveWallpaperZoomEffectEnabled()

        private fun setZoomImmediately(value: Float) {
            if (!imageMode) return
            zoomAnimator?.cancel()
            zoomProgress = value
            requestDraw()
        }

        private fun animateZoomTo(
            target: Float,
            durationMs: Long,
        ) {
            if (!imageMode) return
            zoomAnimator?.cancel()
            if (zoomProgress == target) return
            zoomAnimator =
                ValueAnimator.ofFloat(zoomProgress, target).apply {
                    duration = durationMs
                    interpolator = DecelerateInterpolator(1.4f)
                    addUpdateListener {
                        zoomProgress = it.animatedValue as Float
                        requestDraw()
                    }
                    start()
                }
        }

        private fun requestDraw() {
            if (drawScheduled) return
            drawScheduled = true
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }

        private fun animateRevealTo(target: Float) {
            if (!imageMode) return
            revealAnimator?.cancel()
            if (revealProgress == target) return
            revealAnimator =
                ValueAnimator.ofFloat(revealProgress, target).apply {
                    duration = 700
                    interpolator = DecelerateInterpolator(1.6f)
                    addUpdateListener {
                        revealProgress = it.animatedValue as Float
                        requestDraw()
                    }
                    start()
                }
        }

        private fun loadDailyImage() {
            imageLoadJob?.cancel()
            imageLoadJob =
                scope.launch {
                    val bitmap = withContext(Dispatchers.IO) { resolveCustomBitmap() ?: resolveDailyBitmap() } ?: return@launch
                    if (!imageMode) return@launch
                    val previous = dailyBitmap
                    dailyBitmap = bitmap
                    blurCacheKey = null
                    if (previous == null || !previous.sameAs(bitmap)) subjectBitmap = null
                    drawImage()
                    loadSubject()
                    if (previous == null || !previous.sameAs(bitmap)) updateWallpaperColors(bitmap)
                }
        }

        private fun loadSubject() {
            subjectJob?.cancel()
            subjectCoverageKey = null
            placementKey = null
            val bitmap = dailyBitmap
            if (bitmap == null || !repository.isLiveWallpaperClockBehindSubject()) {
                subjectBitmap = null
                requestDraw()
                return
            }
            subjectJob =
                scope.launch {
                    val subject = WallpaperSubjectUtil.foreground(applicationContext, bitmap)
                    if (dailyBitmap !== bitmap) return@launch
                    subjectBitmap = subject
                    subjectCoverageKey = null
                    placementKey = null
                    requestDraw()
                }
        }

        private fun updateWallpaperColors(bitmap: Bitmap) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return
            colorsJob?.cancel()
            colorsJob =
                scope.launch {
                    val colors =
                        withContext(Dispatchers.Default) {
                            try {
                                WallpaperColors.fromBitmap(bitmap)
                            } catch (_: Exception) {
                                null
                            }
                        } ?: return@launch
                    if (dailyBitmap !== bitmap) return@launch
                    dailyColors = colors
                    notifyColorsChanged()
                }
        }

        override fun onComputeColors(): WallpaperColors? = if (imageMode) dailyColors else null

        private fun resolveCustomBitmap(): Bitmap? {
            if (!repository.isLiveWallpaperCustomImageSource()) return null
            return customImageFile(this@LiveWallpaperService)?.let { decodeForScreen(it) }
        }

        private suspend fun resolveDailyBitmap(): Bitmap? {
            val wallpaperRepository = WallpaperRepository()
            var id = repository.getString(SettingsRepository.KEY_DAILY_WALLPAPER_LAST_ID).orEmpty()
            var url = repository.getString(SettingsRepository.KEY_DAILY_WALLPAPER_LAST_URL_MOBILE).orEmpty()
            if (url.isBlank()) {
                val info = wallpaperRepository.fetchTodayWallpaper() ?: return loadAnyCachedImage()
                id = info.id
                url = info.urlMobile
            }

            val imageDir = File(filesDir, CACHE_DIR).apply { mkdirs() }
            val key = id.ifBlank { url.hashCode().toString() }.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val cacheFile = File(imageDir, "$key.jpg")
            if (cacheFile.exists()) {
                decodeForScreen(cacheFile)?.let { return it }
            }

            val rawFile = File(imageDir, "$key.download")
            if (!wallpaperRepository.downloadToFile(url, rawFile)) return loadAnyCachedImage()
            val bitmap = decodeForScreen(rawFile, writeTo = cacheFile)
            rawFile.delete()
            if (bitmap == null) return loadAnyCachedImage()
            imageDir.listFiles()?.filter { it != cacheFile }?.forEach { it.delete() }
            return bitmap
        }

        private fun loadAnyCachedImage(): Bitmap? =
            File(filesDir, CACHE_DIR)
                .listFiles()
                ?.filter { it.extension == "jpg" }
                ?.maxByOrNull { it.lastModified() }
                ?.let { decodeForScreen(it) }

        private fun screenTargetSize(): Pair<Int, Int> {
            val windowManager = getSystemService(WindowManager::class.java)
            val (w, h) =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    windowManager.maximumWindowMetrics.bounds.let { it.width() to it.height() }
                } else {
                    DisplayMetrics().also {
                        @Suppress("DEPRECATION")
                        windowManager.defaultDisplay.getRealMetrics(it)
                    }.let { it.widthPixels to it.heightPixels }
                }
            return (minOf(w, h) * IMAGE_HEADROOM).toInt() to (maxOf(w, h) * IMAGE_HEADROOM).toInt()
        }

        private fun decodeForScreen(
            file: File,
            writeTo: File = file,
        ): Bitmap? {
            val (reqWidth, reqHeight) = screenTargetSize()
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, options)
            val srcWidth = options.outWidth
            val srcHeight = options.outHeight
            if (srcWidth <= 0 || srcHeight <= 0) return null

            val scale = maxOf(reqWidth.toFloat() / srcWidth, reqHeight.toFloat() / srcHeight)
            if (scale >= 0.95f) {
                val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return null
                if (writeTo != file) saveJpeg(bitmap, writeTo)
                return bitmap
            }

            val targetWidth = (srcWidth * scale).toInt().coerceAtLeast(1)
            val targetHeight = (srcHeight * scale).toInt().coerceAtLeast(1)
            var sample = 1
            while (srcWidth / (sample * 2) >= targetWidth && srcHeight / (sample * 2) >= targetHeight) {
                sample *= 2
            }
            options.inJustDecodeBounds = false
            options.inSampleSize = sample
            val sampled = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null

            val bitmap =
                if (sampled.width > targetWidth || sampled.height > targetHeight) {
                    Bitmap.createScaledBitmap(sampled, targetWidth, targetHeight, true).also {
                        if (it !== sampled) sampled.recycle()
                    }
                } else {
                    sampled
                }
            saveJpeg(bitmap, writeTo)
            return bitmap
        }

        private fun saveJpeg(
            bitmap: Bitmap,
            target: File,
        ) {
            val temp = File(target.parentFile, "${target.name}.tmp")
            try {
                FileOutputStream(temp).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                temp.renameTo(target)
            } catch (_: Exception) {
                temp.delete()
            }
        }

        private fun centerCropMatrix(
            bitmap: Bitmap,
            width: Int,
            height: Int,
        ): Matrix {
            val scale = maxOf(width.toFloat() / bitmap.width, height.toFloat() / bitmap.height)
            val dx = (width - bitmap.width * scale) / 2f
            val dy = (height - bitmap.height * scale) / 2f
            return Matrix().apply {
                setScale(scale, scale)
                postTranslate(dx, dy)
            }
        }

        private fun sceneMatrix(
            bitmap: Bitmap,
            width: Int,
            height: Int,
        ): Matrix {
            val zoom = 1f + ZOOM_AMOUNT * zoomProgress
            return centerCropMatrix(bitmap, width, height).apply { postScale(zoom, zoom, width / 2f, height / 2f) }
        }

        // daily image with the album art layered over it; shared by the frame and both blur layers
        private fun drawScene(
            canvas: Canvas,
            width: Int,
            height: Int,
        ) {
            val base = dailyBitmap ?: return
            canvas.drawBitmap(base, sceneMatrix(base, width, height), bitmapPaint)
            if (artProgress <= 0f) return
            val outgoing = outgoingArt
            if (outgoing != null) drawArt(canvas, outgoing, outgoingArtShade, artProgress, width, height)
            currentArt?.let {
                drawArt(canvas, it, currentArtShade, artProgress * if (outgoing != null) artSwap else 1f, width, height)
            }
        }

        // same look as the AOD album art: cropped art with accent tinted fades from the top and bottom
        private fun drawArt(
            canvas: Canvas,
            art: Bitmap,
            shade: Int,
            alpha: Float,
            width: Int,
            height: Int,
        ) {
            if (art.isRecycled || alpha <= 0f) return
            val alphaInt = (alpha * 255).toInt().coerceIn(0, 255)
            artPaint.alpha = alphaInt
            canvas.drawBitmap(art, sceneMatrix(art, width, height), artPaint)

            val fade = height * ART_FADE_FRACTION
            val tinted = withAlpha(shade, alphaInt.toFloat())
            artFadePaint.shader = LinearGradient(0f, 0f, 0f, fade, tinted, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, width.toFloat(), fade, artFadePaint)
            artFadePaint.shader =
                LinearGradient(0f, height - fade, 0f, height.toFloat(), Color.TRANSPARENT, tinted, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, height - fade, width.toFloat(), height.toFloat(), artFadePaint)
        }

        private fun darkAccentShade(bitmap: Bitmap): Int {
            val palette =
                try {
                    Palette.from(bitmap).maximumColorCount(24).generate()
                } catch (_: Exception) {
                    null
                }
            val accent =
                palette?.vibrantSwatch?.rgb
                    ?: palette?.lightVibrantSwatch?.rgb
                    ?: palette?.dominantSwatch?.rgb
                    ?: palette?.mutedSwatch?.rgb
                    ?: Color.BLACK
            val hsv = FloatArray(3)
            Color.colorToHSV(accent, hsv)
            hsv[1] = hsv[1].coerceIn(0.6f, 1f)
            hsv[2] = (hsv[2] * 0.65f).coerceIn(0.4f, 0.65f)
            return Color.HSVToColor(hsv)
        }

        // stacked blur steps whose radius grows toward the screen edge; each step masks itself inside its node
        private fun drawProgressiveEdge(
            canvas: Canvas,
            width: Int,
            height: Int,
            edge: Float,
            top: Boolean,
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
            val edgePx = edge.toInt().coerceIn(1, height)
            val offsetY = if (top) 0f else (height - edgePx).toFloat()
            val maxRadius = resources.displayMetrics.density * BLUR_RADIUS_DP * revealProgress
            if (maxRadius >= 0.5f) {
                for (step in 0 until EDGE_BLUR_STEPS) {
                    val radius = maxRadius * (step + 1) / EDGE_BLUR_STEPS
                    if (radius < 0.5f) continue
                    val index = step + if (top) 0 else EDGE_BLUR_STEPS
                    val node = edgeNodes[index] ?: RenderNode("edgeBlur$index").also { edgeNodes[index] = it }

                    // distance from the screen edge where this step is fully on, and where it has faded out
                    val fullUntil = edgePx * (1f - (step + 1f) / EDGE_BLUR_STEPS)
                    val goneAt = edgePx * (1f - step.toFloat() / EDGE_BLUR_STEPS)
                    val mask =
                        if (top) {
                            LinearGradient(0f, fullUntil, 0f, goneAt, Color.BLACK, Color.TRANSPARENT, Shader.TileMode.CLAMP)
                        } else {
                            LinearGradient(0f, edgePx - fullUntil, 0f, edgePx - goneAt, Color.BLACK, Color.TRANSPARENT, Shader.TileMode.CLAMP)
                        }
                    node.setPosition(0, 0, width, edgePx)
                    node.setRenderEffect(
                        RenderEffect.createBlendModeEffect(
                            RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP),
                            RenderEffect.createShaderEffect(mask),
                            BlendMode.DST_IN,
                        ),
                    )
                    val recording = node.beginRecording(width, edgePx)
                    recording.translate(0f, -offsetY)
                    drawScene(recording, width, height)
                    node.endRecording()

                    val save = canvas.save()
                    canvas.translate(0f, offsetY)
                    canvas.drawRenderNode(node)
                    canvas.restoreToCount(save)
                }
            }

            val start = if (top) 0f else height.toFloat()
            val end = if (top) edge else height - edge
            scrimPaint.shader =
                LinearGradient(
                    0f,
                    start,
                    0f,
                    end,
                    Color.argb((revealProgress * SCRIM_ALPHA * 255).toInt(), 0, 0, 0),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            canvas.drawRect(0f, if (top) 0f else height - edge, width.toFloat(), if (top) edge else height.toFloat(), scrimPaint)
        }

        private fun ensureBlurLayer(
            bitmap: Bitmap,
            matrix: Matrix,
            width: Int,
            height: Int,
        ) {
            val radius = resources.displayMetrics.density * BLUR_RADIUS_DP
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // re-recorded every frame: the GPU side of the node gets dropped across screen off/lock
                val node = blurNode ?: RenderNode("progressiveBlur").also { blurNode = it }
                node.setPosition(0, 0, width, height)
                node.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
                val recording = node.beginRecording(width, height)
                drawScene(recording, width, height)
                node.endRecording()
                return
            }

            val key = "${System.identityHashCode(bitmap)}:$width:$height"
            if (key == blurCacheKey && blurFallback != null) return
            blurCacheKey = key
            blurFallback?.recycle()
            blurFallback = null
            val factor = 1f / (radius / 2f).coerceAtLeast(4f)
            val small =
                Bitmap.createBitmap(
                    (width * factor).toInt().coerceAtLeast(1),
                    (height * factor).toInt().coerceAtLeast(1),
                    Bitmap.Config.ARGB_8888,
                )
            Canvas(small).drawBitmap(
                bitmap,
                Matrix(matrix).apply { postScale(factor, factor) },
                bitmapPaint,
            )
            blurFallback = small
        }

        private fun discardBlurNode() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                blurNode?.discardDisplayList()
                dockBlurNode?.discardDisplayList()
                edgeNodes.forEach { it?.discardDisplayList() }
            }
            blurNode = null
            dockBlurNode = null
            edgeNodes.fill(null)
        }

        private fun clearImageState() {
            dailyBitmap = null
            subjectJob?.cancel()
            subjectBitmap = null
            colorsJob?.cancel()
            if (dailyColors != null) {
                dailyColors = null
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) notifyColorsChanged()
            }
            blurCacheKey = null
            discardBlurNode()
            blurFallback?.recycle()
            blurFallback = null
        }

        private fun drawImage() {
            if (!imageMode || !surfaceReady) return
            val bitmap = dailyBitmap ?: return
            val holder = surfaceHolder
            val canvas =
                try {
                    holder.lockHardwareCanvas()
                } catch (_: Exception) {
                    null
                } ?: return
            try {
                val width = canvas.width
                val height = canvas.height
                val matrix = sceneMatrix(bitmap, width, height)
                canvas.drawColor(Color.BLACK)
                drawScene(canvas, width, height)
                val showEdges = revealProgress > 0f && repository.isLiveWallpaperProgressiveBlurEnabled()
                val dock = dockRect
                val showDock =
                    revealProgress > 0f && dockAlpha > 0f && dock != null && !isPreview &&
                        repository.isLiveWallpaperDockEnabled()
                val showClock = revealProgress > 0f && clockEnterProgress > 0f && repository.isLiveWallpaperClockEnabled()
                val legacyBlur = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                if (legacyBlur && (showEdges || showDock || showClock)) ensureBlurLayer(bitmap, matrix, width, height)
                if (showEdges) {
                    val edge = height * repository.getLiveWallpaperProgressiveBlurHeight().coerceIn(0.02f, 0.5f)
                    if (legacyBlur) {
                        drawBlurredEdge(canvas, width, height, edge, top = true)
                        drawBlurredEdge(canvas, width, height, edge, top = false)
                    } else {
                        drawProgressiveEdge(canvas, width, height, edge, top = true)
                        drawProgressiveEdge(canvas, width, height, edge, top = false)
                    }
                }
                if (showDock || showClock) {
                    val glass = recordGlassNode(width, height)
                    if (showDock && dock != null) drawDock(canvas, dock, glass, width, height)
                    if (showClock) drawLayeredClock(canvas, glass, width, height)
                }
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }

        private fun recordGlassNode(
            width: Int,
            height: Int,
        ): RenderNode? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
            val radius = repository.getLiveWallpaperGlassBlur() * resources.displayMetrics.density * revealProgress
            if (radius < 0.5f) return null
            val node = dockBlurNode ?: RenderNode("glassBlur").also { dockBlurNode = it }
            node.setPosition(0, 0, width, height)
            node.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
            val recording = node.beginRecording(width, height)
            drawScene(recording, width, height)
            node.endRecording()
            return node
        }

        private fun drawDock(
            canvas: Canvas,
            icons: RectF,
            glass: RenderNode?,
            width: Int,
            height: Int,
        ) {
            val density = resources.displayMetrics.density
            val padX = repository.getLiveWallpaperDockPaddingX() * density
            val padY = repository.getLiveWallpaperDockPaddingY() * density
            val container = RectF(icons.left - padX, icons.top - padY, icons.right + padX, icons.bottom + padY)
            if (container.width() <= 0f || container.height() <= 0f) return
            val corner = minOf(container.height() / 2f, repository.getLiveWallpaperDockCornerRadius() * density)
            dockClipPath.reset()
            dockClipPath.addRoundRect(container, corner, corner, Path.Direction.CW)
            drawGlass(canvas, dockClipPath, glass, (revealProgress * dockAlpha).coerceIn(0f, 1f), width, height)
        }

        private fun drawLayeredClock(
            canvas: Canvas,
            glass: RenderNode?,
            width: Int,
            height: Int,
        ) {
            val subject = subjectBitmap
            val alpha = ((1f - artProgress) * 255).toInt().coerceIn(0, 255)
            if (subject == null || alpha == 0 || (autoStyle(width, height) == null && coversClock(subject, width, height))) {
                drawClock(canvas, glass, width, height)
                return
            }
            val save = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
            drawClock(canvas, glass, width, height)
            subjectPaint.alpha = alpha
            canvas.drawBitmap(subject, sceneMatrix(subject, width, height), subjectPaint)
            canvas.restoreToCount(save)
        }

        private fun autoStyle(
            width: Int,
            height: Int,
        ): LiveWallpaperClock.Style? {
            val subject = subjectBitmap ?: return null
            if (!repository.isLiveWallpaperClockAutoPosition()) return null
            val style = LiveWallpaperClock.style(repository, resources.displayMetrics.density)
            val key = "${System.identityHashCode(subject)}|$style|$width|$height"
            if (key != placementKey) {
                placementKey = key
                placedStyle =
                    WallpaperClockPlacement.place(clockPaint, subject, style, width, height, centerCropMatrix(subject, width, height))
            }
            return placedStyle
        }

        private fun coversClock(
            subject: Bitmap,
            width: Int,
            height: Int,
        ): Boolean {
            val text = LiveWallpaperClock.format(repository.isLiveWallpaperClock24h())
            val style = LiveWallpaperClock.style(repository, resources.displayMetrics.density)
            val key = "$text|$style|$width|$height"
            if (key != subjectCoverageKey) {
                subjectCoverageKey = key
                LiveWallpaperClock.buildPath(clockPaint, text, style, width, height, clockBoundsPath)
                val bounds = RectF().also { clockBoundsPath.computeBounds(it, true) }
                val coverage = WallpaperSubjectUtil.coverage(subject, bounds, centerCropMatrix(subject, width, height))
                subjectCoversClock = coverage > WallpaperSubjectUtil.MAX_CLOCK_COVERAGE
            }
            return subjectCoversClock
        }

        private fun drawClock(
            canvas: Canvas,
            glass: RenderNode?,
            width: Int,
            height: Int,
        ) {
            val text = LiveWallpaperClock.format(repository.isLiveWallpaperClock24h())
            val style = autoStyle(width, height) ?: LiveWallpaperClock.style(repository, resources.displayMetrics.density)
            val reveal = (revealProgress * clockEnterProgress).coerceIn(0f, 1f)
            val enterOffset = (1f - clockEnterProgress) * CLOCK_ENTER_RISE_DP * resources.displayMetrics.density
            val shown = clockShownText
            if (shown != null && shown != text) {
                clockPreviousText = shown
                clockChangeStart = SystemClock.uptimeMillis()
            }
            clockShownText = text

            val previous = clockPreviousText
            val raw =
                if (previous == null) 1f else ((SystemClock.uptimeMillis() - clockChangeStart) / CLOCK_CHANGE_DURATION.toFloat()).coerceIn(0f, 1f)
            if (previous == null || raw >= 1f) {
                clockPreviousText = null
                val key = "$text|$style|$width|$height"
                if (key != clockPathKey) {
                    clockPathKey = key
                    LiveWallpaperClock.buildPath(clockPaint, text, style, width, height, clockPath)
                }
                clockPath.offset(0f, enterOffset, clockCharPath)
                drawGlass(canvas, clockCharPath, glass, reveal, width, height)
                return
            }

            val t = clockEasing.getInterpolation(raw)
            val rise = style.sizePx * CLOCK_CHANGE_RISE
            for (index in text.indices) {
                val unchanged = previous.length == text.length && previous[index] == text[index]
                if (unchanged) {
                    LiveWallpaperClock.buildCharPath(clockPaint, text, index, style, width, height, enterOffset, clockCharPath)
                    drawGlass(canvas, clockCharPath, glass, reveal, width, height)
                    continue
                }
                if (index < previous.length) {
                    LiveWallpaperClock.buildCharPath(clockPaint, previous, index, style, width, height, enterOffset - rise * t, clockCharPath)
                    drawGlass(canvas, clockCharPath, glass, reveal * (1f - t), width, height)
                }
                LiveWallpaperClock.buildCharPath(clockPaint, text, index, style, width, height, enterOffset + rise * (1f - t), clockCharPath)
                drawGlass(canvas, clockCharPath, glass, reveal * t, width, height)
            }
            clockPathKey = null
            requestDraw()
        }

        private fun drawGlass(
            canvas: Canvas,
            shape: Path,
            glass: RenderNode?,
            progress: Float,
            width: Int,
            height: Int,
        ) {
            val alpha = (progress * 255).toInt()
            if (glass != null) {
                val save = canvas.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), alpha)
                canvas.clipPath(shape)
                canvas.drawRenderNode(glass)
                canvas.restoreToCount(save)
            } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && repository.getLiveWallpaperGlassBlur() >= 0.5f) {
                blurFallback?.let {
                    val save = canvas.save()
                    canvas.clipPath(shape)
                    bitmapPaint.alpha = alpha
                    canvas.drawBitmap(it, null, zoomedRect(width, height), bitmapPaint)
                    bitmapPaint.alpha = 255
                    canvas.restoreToCount(save)
                }
            }

            val night = isNightMode()
            val opacity = repository.getLiveWallpaperDockOpacity().coerceIn(0f, 1f)
            dockTintPaint.color = withAlpha(dockTintColor(night), alpha * opacity)
            canvas.drawPath(shape, dockTintPaint)
        }

        private fun isNightMode(): Boolean =
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

        // material you accent tones where available, plain black/white before Android 12
        private fun dockTintColor(night: Boolean): Int =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val strong = repository.isLiveWallpaperGlassStrongTint()
                getColor(
                    when {
                        night -> if (strong) AndroidR.color.system_accent1_700 else AndroidR.color.system_accent1_900
                        else -> if (strong) AndroidR.color.system_accent1_200 else AndroidR.color.system_accent1_50
                    },
                )
            } else if (night) {
                Color.BLACK
            } else {
                Color.WHITE
            }

        private fun withAlpha(
            color: Int,
            alpha: Float,
        ): Int = Color.argb(alpha.toInt().coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

        private fun zoomedRect(
            width: Int,
            height: Int,
        ): RectF {
            val zoom = 1f + ZOOM_AMOUNT * zoomProgress
            val dx = width * (zoom - 1f) / 2f
            val dy = height * (zoom - 1f) / 2f
            return RectF(-dx, -dy, width + dx, height + dy)
        }

        private fun drawBlurredEdge(
            canvas: Canvas,
            width: Int,
            height: Int,
            edge: Float,
            top: Boolean,
        ) {
            val start = if (top) 0f else height.toFloat()
            val end = if (top) edge else height - edge
            val alpha = (revealProgress * 255).toInt().coerceIn(0, 255)
            val stops = floatArrayOf(0f, 0.45f, 1f)

            val save =
                if (top) {
                    canvas.saveLayer(0f, 0f, width.toFloat(), edge, null)
                } else {
                    canvas.saveLayer(0f, height - edge, width.toFloat(), height.toFloat(), null)
                }
            val node = blurNode
            val fallback = blurFallback
            if (node != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                canvas.drawRenderNode(node)
            } else if (fallback != null) {
                canvas.drawBitmap(fallback, null, zoomedRect(width, height), bitmapPaint)
            }
            maskPaint.shader =
                LinearGradient(
                    0f,
                    start,
                    0f,
                    end,
                    intArrayOf(Color.argb(alpha, 0, 0, 0), Color.argb((alpha * 0.75f).toInt(), 0, 0, 0), Color.TRANSPARENT),
                    stops,
                    Shader.TileMode.CLAMP,
                )
            if (top) {
                canvas.drawRect(0f, 0f, width.toFloat(), edge, maskPaint)
            } else {
                canvas.drawRect(0f, height - edge, width.toFloat(), height.toFloat(), maskPaint)
            }
            canvas.restoreToCount(save)

            val scrimAlpha = (revealProgress * SCRIM_ALPHA * 255).toInt()
            scrimPaint.shader =
                LinearGradient(
                    0f,
                    start,
                    0f,
                    end,
                    Color.argb(scrimAlpha, 0, 0, 0),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            if (top) {
                canvas.drawRect(0f, 0f, width.toFloat(), edge, scrimPaint)
            } else {
                canvas.drawRect(0f, height - edge, width.toFloat(), height.toFloat(), scrimPaint)
            }
        }

        override fun onSurfaceChanged(
            holder: SurfaceHolder,
            f: Int,
            w: Int,
            h: Int,
        ) {
            super.onSurfaceChanged(holder, f, w, h)
            exoPlayer?.videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
            drawImage()
        }

        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) {
            super.onSurfaceRedrawNeeded(holder)
            drawImage()
            animatedPlayer?.draw()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            surfaceReady = false
            clockEnterAnimator?.cancel()
            if (!clockEnterPending) clockEnterProgress = 1f
            revealAnimator?.cancel()
            zoomAnimator?.cancel()
            dockAnimator?.cancel()
            artAnimator?.cancel()
            artSwapAnimator?.cancel()
            Choreographer.getInstance().removeFrameCallback(frameCallback)
            drawScheduled = false
            discardBlurNode()
            animatedPlayer?.release()
            animatedPlayer = null
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            super.onDestroy()
            executor.removeCallbacksAndMessages(null)
            try {
                unregisterReceiver(receiver)
            } catch (e: Exception) {
            }
            repository.unregisterOnSharedPreferenceChangeListener(prefsListener)
            repository.unregisterLiveWallpaperPrefsListener(livePrefsListener)
            mediaTracker?.stop()
            artHandler.removeCallbacksAndMessages(null)
            artAnimator?.cancel()
            artSwapAnimator?.cancel()
            revealAnimator?.cancel()
            zoomAnimator?.cancel()
            dockAnimator?.cancel()
            clockEnterAnimator?.cancel()
            Choreographer.getInstance().removeFrameCallback(frameCallback)
            scope.cancel()
            clearImageState()
            releasePlayer()
        }
    }

    companion object {
        private const val CACHE_DIR = "live_daily_wallpaper"

        private const val CUSTOM_DIR = "live_custom_wallpaper"

        fun latestDailyImageFile(context: Context): File? {
            if (SettingsRepository(context).isLiveWallpaperCustomImageSource()) customImageFile(context)?.let { return it }
            return File(context.filesDir, CACHE_DIR).listFiles()?.maxByOrNull { it.lastModified() }
        }

        fun isUsingCustomImage(
            context: Context,
            repository: SettingsRepository,
        ): Boolean = repository.isLiveWallpaperCustomImageSource() && customImageFile(context) != null

        fun customImageFile(context: Context): File? =
            File(context.filesDir, CUSTOM_DIR)
                .listFiles()
                ?.filter { it.extension == "jpg" }
                ?.maxByOrNull { it.lastModified() }

        fun saveCustomImage(
            context: Context,
            uri: Uri,
        ): File? {
            val windowManager = context.getSystemService(WindowManager::class.java)
            val (w, h) =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    windowManager.maximumWindowMetrics.bounds.let { it.width() to it.height() }
                } else {
                    DisplayMetrics().also {
                        @Suppress("DEPRECATION")
                        windowManager.defaultDisplay.getRealMetrics(it)
                    }.let { it.widthPixels to it.heightPixels }
                }
            val reqWidth = (minOf(w, h) * IMAGE_HEADROOM).toInt()
            val reqHeight = (maxOf(w, h) * IMAGE_HEADROOM).toInt()
            return try {
                val bitmap =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        val source = android.graphics.ImageDecoder.createSource(context.contentResolver, uri)
                        android.graphics.ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                            val scale = maxOf(reqWidth.toFloat() / info.size.width, reqHeight.toFloat() / info.size.height)
                            if (scale < 1f) {
                                decoder.setTargetSize(
                                    (info.size.width * scale).toInt().coerceAtLeast(1),
                                    (info.size.height * scale).toInt().coerceAtLeast(1),
                                )
                            }
                            decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                        }
                    } else {
                        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    } ?: return null
                val dir = File(context.filesDir, CUSTOM_DIR).apply { mkdirs() }
                val target = File(dir, "custom_${System.currentTimeMillis()}.jpg")
                FileOutputStream(target).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                dir.listFiles()?.filter { it != target }?.forEach { it.delete() }
                target
            } catch (_: Exception) {
                null
            }
        }

        private const val BLUR_RADIUS_DP = 28f
        private const val CLOCK_CHANGE_DURATION = 650L
        private const val CLOCK_CHANGE_RISE = 0.45f
        private const val CLOCK_ENTER_DELAY = 120L
        private const val CLOCK_ENTER_DURATION = 900L
        private const val CLOCK_ENTER_RISE_DP = 48f
        private const val ZOOM_AMOUNT = 0.06f
        private const val IMAGE_HEADROOM = 1.1f
        private const val DOCK_ANIM_DURATION = 320L
        private const val ZOOM_IN_DURATION = 1600L
        private const val ZOOM_OUT_DURATION = 650L
        private const val SCRIM_ALPHA = 0.18f
        private const val ART_FADE_DURATION = 650L
        private const val ART_FADE_FRACTION = 0.4f
        private const val EDGE_BLUR_STEPS = 4
        private const val ART_HIDE_DELAY = 2500L
    }
}
