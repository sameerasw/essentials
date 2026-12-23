/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Utilities - Overlays
 * File: DuoOverlayView.kt
 * Description: Ambient camera ring and dots overlay view with media playback seekbar support.
 */

package com.sameerasw.essentials.utils

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.graphics.ColorUtils
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.ui.SHADOW_BLUR_SCALE
import com.sameerasw.essentials.island.ui.SoftRoundRect
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import androidx.core.content.ContextCompat
import androidx.palette.graphics.Palette
import com.sameerasw.essentials.R
import com.sameerasw.essentials.services.dreams.AmbientDreamService
import com.sameerasw.essentials.utils.backdrop.ViewBackdropContrast
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class DuoOverlayView(context: Context) : View(context) {
    private val density = resources.displayMetrics.density

    var cameraCenterX: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    var cameraCenterY: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    var cameraRadiusPx: Float = 36f
        set(value) {
            field = value
            invalidate()
        }

    var ringRadiusScale: Float = 1.0f
        set(value) {
            field = value
            invalidate()
        }

    var useUniversalContrast: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var isOutlineEnabled: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var outlineThicknessPx: Float = 0f
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var outlineOpacity: Float = 1f
    var outlineColorMode: Int = 0
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var islandOutlineColor: Int? = null
        set(value) {
            if (field != value) {
                val previous = isDarkTheme
                field = value
                if (previous != isDarkTheme) applyTheme()
                invalidate()
            }
        }

    var islandOutlineThicknessPx: Float = 0f
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    // Amounts are shared with the island's shadow
    var isShadowEnabled: Boolean = false
    var shadowBlurPx: Float = 0f
    var shadowSpreadPx: Float = 0f
    var shadowOffsetYPx: Float = 0f
    var shadowOpacity: Float = 0f
    var shadowColor: Int = Color.BLACK
    var islandShadowWhen: String? = null

    private val shadowHole = Path()
    private val islandShadowPath = Path()

    private val islandDiscPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val islandStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val islandClipPath = Path()
    private val islandSurfacePath = Path()
    private val islandBorderPath = Path()
    private val islandInterior = RectF()
    private val windowOffset = IntArray(2)

    private val outlineBandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    private var outlineCutFraction = 0f
    private var outlineCutAnimator: ValueAnimator? = null

    var isIslandExpanded: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            outlineCutAnimator?.cancel()
            outlineCutAnimator = ValueAnimator.ofFloat(outlineCutFraction, if (value) 1f else 0f).apply {
                duration = 300
                interpolator = PathInterpolator(0.4f, 0.0f, 0.2f, 1.0f)
                addUpdateListener {
                    outlineCutFraction = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

    var arcThicknessPx: Float = 10f
        set(value) {
            field = value
            trackPaint.strokeWidth = value
            progressPaint.strokeWidth = value
            contrastTrackPaint.strokeWidth = value + 0.8f * density
            tracerPaint.strokeWidth = value + 0.4f * density
            contrastTracerPaint.strokeWidth = value + 1.2f * density
            invalidate()
        }

    var dotRadiusPx: Float = 5f
        set(value) {
            field = value
            invalidate()
        }

    var batteryLevel: Int = 100
        set(value) {
            val clamped = value.coerceIn(0, 100)
            if (field != clamped) {
                val oldColors = getTargetColors()
                field = clamped
                if (!isCustomProgressActive()) {
                    updateProgressAnimation(clamped.toFloat())
                }
                val newColors = getTargetColors()
                if (oldColors != newColors) {
                    animateThemeChange()
                }
                updateBatteryPercentageVisibility()
            }
        }

    var isDarkTheme: Boolean = true
        get() = if (hasOwnBackdrop()) field else backdropLight?.not() ?: field
        set(value) {
            val previous = isDarkTheme
            field = value
            if (previous != isDarkTheme) applyTheme()
        }

    private var backdropLight: Boolean? = null
        set(value) {
            val previous = isDarkTheme
            field = value
            if (previous != isDarkTheme) applyTheme()
        }

    private val backdropContrast by lazy {
        ViewBackdropContrast(this, ::getBackdropArea) { backdropLight = it }
    }

    var isAdaptiveContrast: Boolean
        get() = backdropContrast.isEnabled
        set(value) {
            backdropContrast.isEnabled = value
        }

    private fun hasOwnBackdrop(): Boolean =
        islandOutlineColor != null || (isOutlineEnabled && outlineThicknessPx > 0f && outlineOpacity > 0f)

    private fun applyTheme() {
        mediaAppIcon?.let {
            if (isMediaPlaying) {
                mediaPaletteColors = extractMediaColors(it)
            }
        }
        animateThemeChange()
    }

    var isScreenOff: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                updateVisibilityAnimation()
            }
        }

    var isFullscreen: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                updateVisibilityAnimation()
            }
        }

    var isShadeHidden: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                updateVisibilityAnimation()
            }
        }

    var isLockedHidden: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                updateVisibilityAnimation()
            }
        }

    // Combined mode: Island takes over while it has content
    var isYieldingToIsland: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                updateVisibilityAnimation()
            }
        }

    var hideWhenScreenOff: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                updateVisibilityAnimation()
            }
        }

    var hideWhenScreenOffOnlyIdle: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                updateVisibilityAnimation()
            }
        }

    var showBattery: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                updateActiveProgressMode()
                updateVisibilityAnimation()
            }
        }

    var showBatteryPercentage: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                updateBatteryPercentageVisibility()
            }
        }

    var isBatteryPercentageOnlyColored: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                updateBatteryPercentageVisibility()
            }
        }

    fun isBatteryColoredInstanceActive(): Boolean {
        if (isCharging && isBatteryChargingColorEnabled) return true
        if (isPowerSaveMode && isBatteryPowerSaveColorEnabled) return true
        if (batteryLevel <= batteryCriticalLevel && isBatteryCriticalColorEnabled) return true
        if (batteryLevel <= batteryLowLevel && isBatteryLowColorEnabled) return true
        return false
    }

    fun isBatteryPercentageActive(): Boolean {
        if (!showBatteryPercentage) return false
        if (isBatteryPercentageOnlyColored) {
            return isBatteryColoredInstanceActive()
        }
        return true
    }

    private fun updateBatteryPercentageVisibility(animate: Boolean = true) {
        val target = isBatteryPercentageActive()
        if (animate) {
            animateBatteryPercentageTransition(target)
        } else {
            batteryPercentageAnimator?.cancel()
            animatedBatteryPercentageFraction = if (target) 1.0f else 0.0f
            invalidate()
        }
    }

    private var animatedBatteryPercentageFraction: Float = 0f
    private var batteryPercentageAnimator: ValueAnimator? = null

    private fun animateBatteryPercentageTransition(visible: Boolean) {
        val target = if (visible) 1.0f else 0.0f
        if (batteryPercentageAnimator?.isRunning == true) {
            batteryPercentageAnimator?.cancel()
        }
        val start = animatedBatteryPercentageFraction
        if (kotlin.math.abs(start - target) < 0.001f) return
        batteryPercentageAnimator = ValueAnimator.ofFloat(start, target).apply {
            duration = 300L
            interpolator = PathInterpolator(0.4f, 0.0f, 0.2f, 1.0f)
            addUpdateListener { animation ->
                animatedBatteryPercentageFraction = animation.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    var showMedia: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                updateActiveProgressMode()
            }
        }

    var isRotateAlbumArt: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                updateMediaArtSpin()
            }
        }

    var showProgress: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                updateActiveProgressMode()
            }
        }

    var showFlashlight: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                updateActiveProgressMode()
            }
        }

    private fun shouldHideOverlay(): Boolean {
        val isScreenOffHiding = if (hideWhenScreenOff) {
            if (hideWhenScreenOffOnlyIdle) {
                !isCustomProgressActive()
            } else {
                true
            }
        } else {
            false
        }
        val isNoActivityHiding = !showBattery && !showNetworks && !showTime && !isCustomProgressActive()
        return isFullscreen || isYieldingToIsland || isShadeHidden || isLockedHidden || (isScreenOff && isScreenOffHiding) || isNoActivityHiding
    }

    private fun updateVisibilityAnimation() {
        val shouldHide = shouldHideOverlay()
        if (shouldHide) {
            animateScreenOffVisibility(false)
        } else {
            animateScreenOffVisibility(true)
            animateThemeChange()
        }
        updateMediaArtSpin()
    }

    var useMaterialYouColors: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                animateThemeChange()
            }
        }

    var matchIslandColors: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                animateThemeChange()
            }
        }

    var islandColor: Int? = null
        set(value) {
            if (field != value) {
                field = value
                if (matchIslandColors) animateThemeChange()
            }
        }

    var customColor: Int = Color.WHITE
        set(value) {
            if (field != value) {
                field = value
                animateThemeChange()
            }
        }

    var isBatteryChargingColorEnabled: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                animateThemeChange()
                updateBatteryPercentageVisibility()
            }
        }

    var batteryChargingColor: Int = Color.rgb(0, 230, 118)
        set(value) {
            if (field != value) {
                field = value
                animateThemeChange()
            }
        }

    var isChargingColorAuto: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                if (isCharging) {
                    animateThemeChange()
                }
            }
        }

    var isBatteryPowerSaveColorEnabled: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                animateThemeChange()
                updateBatteryPercentageVisibility()
            }
        }

    var batteryPowerSaveColor: Int = Color.rgb(255, 152, 0)
        set(value) {
            if (field != value) {
                field = value
                animateThemeChange()
            }
        }

    var batteryLowLevel: Int = DuoBatteryLevels.DEFAULT_LOW
        set(value) {
            if (field != value) {
                field = value
                animateThemeChange()
                updateBatteryPercentageVisibility()
            }
        }

    var batteryCriticalLevel: Int = DuoBatteryLevels.DEFAULT_CRITICAL
        set(value) {
            if (field != value) {
                field = value
                animateThemeChange()
                updateBatteryPercentageVisibility()
            }
        }

    var isBatteryLowColorEnabled: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                animateThemeChange()
                updateBatteryPercentageVisibility()
            }
        }

    var batteryLowColor: Int = Color.rgb(255, 235, 59)
        set(value) {
            if (field != value) {
                field = value
                animateThemeChange()
            }
        }

    var isBatteryCriticalColorEnabled: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                animateThemeChange()
                updateBatteryPercentageVisibility()
            }
        }

    var batteryCriticalColor: Int = Color.rgb(244, 67, 54)
        set(value) {
            if (field != value) {
                field = value
                animateThemeChange()
            }
        }

    var showNetworks: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                animateLayoutChange()
            }
        }

    var isWifi: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                animateLayoutChange()
            }
        }

    var isDifferentiateWifi: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                animateLayoutChange()
            }
        }

    var showTime: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                animateLayoutChange()
            }
        }

    var timeTextScale: Float = 1.0f
        set(value) {
            if (field != value) {
                field = value
                animateLayoutChange()
            }
        }

    var currentTimeText: String = ""
        set(value) {
            if (field != value) {
                val templateChanged = timeTemplate(field) != timeTemplate(value)
                field = value
                if (templateChanged && showTime) animateLayoutChange() else invalidate()
            }
        }

    var signalLevel: Int = 4
        set(value) {
            val clamped = value.coerceIn(0, 4)
            if (field != clamped) {
                field = clamped
                animateSignalLevelChange(clamped.toFloat())
            }
        }

    var isMediaPlaying: Boolean = false
        private set

    var mediaAppIcon: Bitmap? = null
        private set

    var mediaProgress: Float = 0f
        private set

    var isProgressNotificationActive: Boolean = false
        private set

    var progressNotificationIcon: Bitmap? = null
        private set

    var progressNotificationProgress: Float = 0f
        private set

    var isFlashlightOn: Boolean = false
        private set

    var flashlightIcon: Bitmap? = null
        private set

    var flashlightBrightnessProgress: Float = 100f
        private set

    var isCharging: Boolean = false
        private set

    var isFastCharging: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                if (isCharging && isChargingColorAuto) {
                    animateThemeChange()
                }
            }
        }

    var isPowerSaveMode: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                animateThemeChange()
                updateBatteryPercentageVisibility()
            }
        }

    companion object {
        private const val DEFAULT_BOTTOM_GAP = 116f
        private const val TRACER_LOOP_DELAY_MS = 2200L
        private const val MIN_TIME_GAP = 60f
        private const val MAX_BOTTOM_GAP = 220f
        const val INTERACTIVE_MODE_NONE = 0
        const val INTERACTIVE_MODE_VOLUME = 1
        const val INTERACTIVE_MODE_BRIGHTNESS = 2
        const val INTERACTIVE_MODE_TRACK = 3
        const val INTERACTIVE_MODE_SOUND_MODE = 4
        const val MEDIA_ART_SPIN_DURATION_MS = 32000L
    }

    private var interactiveMode: Int = INTERACTIVE_MODE_NONE
    private var interactiveProgress: Float = 0f
    private var interactiveIcon: Bitmap? = null
    private var interactiveTrackRotation: Float = 0f
    private var pullDownOffsetY: Float = 0f
    private var pullDownStretchY: Float = 1.0f
    private var tapBounceScale: Float = 1.0f

    private var tapAnimator: ValueAnimator? = null
    private var pullDownAnimator: ValueAnimator? = null
    private var trackRotationAnimator: ValueAnimator? = null
    private var mediaArtRotation: Float = 0f
    private var mediaArtSpinAnimator: ValueAnimator? = null

    private var brightnessBitmap: Bitmap? = null

    private val revertInteractiveRunnable = Runnable {
        resetInteractiveState(animate = true)
    }

    var isChargingAnnounce: Boolean = false
        private set
    private var isChargingThemeActive: Boolean = false
    private var chargingBoltBitmap: Bitmap? = null
    private var tracerFraction: Float = -1f
    private var tracerAnimator: ValueAnimator? = null
    private var tracerSpark = true
    private val tracerLoopRunnable = Runnable {
        if (!isChargingTracerLoopEnabled || !isCharging) return@Runnable
        if (isCustomProgressActive()) scheduleTracerLoop() else startTracer(spark = false)
    }

    var isChargingTracerLoopEnabled: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            scheduleTracerLoop()
        }

    private fun scheduleTracerLoop() {
        removeCallbacks(tracerLoopRunnable)
        if (isChargingTracerLoopEnabled && isCharging && tracerAnimator?.isRunning != true) {
            postDelayed(tracerLoopRunnable, TRACER_LOOP_DELAY_MS)
        }
    }

    private fun startTracer(spark: Boolean) {
        tracerAnimator?.cancel()
        tracerSpark = spark
        tracerAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 800
            interpolator = DecelerateInterpolator(1.3f)
            addUpdateListener { animation ->
                tracerFraction = animation.animatedFraction
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    tracerFraction = -1f
                    invalidate()
                    if (!cancelled) scheduleTracerLoop()
                }
                override fun onAnimationCancel(animation: android.animation.Animator) {
                    cancelled = true
                    tracerFraction = -1f
                }
            })
            start()
        }
    }

    private val revertChargingRunnable = Runnable {
        if (isChargingAnnounce) {
            isChargingAnnounce = false
            updateActiveProgressMode()
            updateBatteryPercentageVisibility()
        }
    }

    private fun getThemedBitmap(resId: Int): Bitmap? {
        return try {
            val drawable = ContextCompat.getDrawable(context, resId)?.mutate()
            drawable?.setTint(Color.WHITE)
            if (drawable != null) AppUtil.drawableToBitmap(drawable, 64) else null
        } catch (_: Exception) {
            null
        }
    }

    private fun getVolumeIcon(currentVol: Int): Bitmap? {
        val res = when {
            currentVol <= 0 -> R.drawable.rounded_volume_off_24
            currentVol <= 5 -> R.drawable.rounded_volume_down_24
            else -> R.drawable.rounded_volume_up_24
        }
        return getThemedBitmap(res)
    }

    private fun getBrightnessIcon(): Bitmap? {
        if (brightnessBitmap == null) {
            brightnessBitmap = getThemedBitmap(R.drawable.rounded_brightness_6_24)
        }
        return brightnessBitmap
    }

    private fun getSoundModeIcon(ringerMode: Int): Bitmap? {
        val res = when (ringerMode) {
            android.media.AudioManager.RINGER_MODE_NORMAL -> R.drawable.rounded_mobile_sound_24
            android.media.AudioManager.RINGER_MODE_VIBRATE -> R.drawable.rounded_mobile_vibrate_24
            else -> R.drawable.rounded_volume_off_24
        }
        return getThemedBitmap(res)
    }

    fun triggerTapAnimation() {
        tapAnimator?.cancel()
        tapAnimator = ValueAnimator.ofFloat(1.0f, 0.93f, 1.05f, 1.0f).apply {
            duration = 240
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                tapBounceScale = anim.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun setPullDownOffset(offset: Float, stretch: Float) {
        pullDownAnimator?.cancel()
        pullDownOffsetY = offset
        pullDownStretchY = stretch
        invalidate()
    }

    fun releasePullDown() {
        pullDownAnimator?.cancel()
        val startOffset = pullDownOffsetY
        val startStretch = pullDownStretchY
        if (startOffset == 0f && startStretch == 1.0f) return

        pullDownAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 320
            interpolator = OvershootInterpolator(1.3f)
            addUpdateListener { anim ->
                val fraction = anim.animatedFraction
                pullDownOffsetY = startOffset * (1f - fraction)
                pullDownStretchY = 1.0f + (startStretch - 1.0f) * (1f - fraction)
                invalidate()
            }
            start()
        }
    }

    fun setInteractiveVolume(currentVol: Int, maxVol: Int) {
        interactiveMode = INTERACTIVE_MODE_VOLUME
        val progress = if (maxVol > 0) (currentVol.toFloat() / maxVol.toFloat() * 100f).coerceIn(0f, 100f) else 0f
        interactiveProgress = progress
        interactiveIcon = getVolumeIcon(currentVol)

        removeCallbacks(revertInteractiveRunnable)
        postDelayed(revertInteractiveRunnable, 2000L)

        updateActiveProgressMode()
        updateProgressAnimation(progress)
    }

    fun setInteractiveBrightness(brightness: Int, maxBrightness: Int = 255) {
        interactiveMode = INTERACTIVE_MODE_BRIGHTNESS
        val progress = (brightness.toFloat() / maxBrightness.toFloat() * 100f).coerceIn(0f, 100f)
        interactiveProgress = progress
        interactiveIcon = getBrightnessIcon()

        removeCallbacks(revertInteractiveRunnable)
        postDelayed(revertInteractiveRunnable, 2000L)

        updateActiveProgressMode()
        updateProgressAnimation(progress)
    }

    fun setInteractiveSoundMode(ringerMode: Int) {
        interactiveMode = INTERACTIVE_MODE_SOUND_MODE
        interactiveProgress = when (ringerMode) {
            android.media.AudioManager.RINGER_MODE_NORMAL -> 100f
            android.media.AudioManager.RINGER_MODE_VIBRATE -> 50f
            else -> 0f
        }
        interactiveIcon = getSoundModeIcon(ringerMode)

        removeCallbacks(revertInteractiveRunnable)
        postDelayed(revertInteractiveRunnable, 2000L)

        updateActiveProgressMode()
        updateProgressAnimation(interactiveProgress)
    }

    fun setInteractiveTrackRotation(rotationDegrees: Float) {
        trackRotationAnimator?.cancel()
        interactiveTrackRotation = rotationDegrees
        invalidate()
    }

    fun releaseTrackRotation() {
        trackRotationAnimator?.cancel()
        val startRot = interactiveTrackRotation
        if (startRot == 0f) return

        trackRotationAnimator = ValueAnimator.ofFloat(startRot, 0f).apply {
            duration = 320
            interpolator = OvershootInterpolator(1.2f)
            addUpdateListener { anim ->
                interactiveTrackRotation = anim.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun resetInteractiveState(animate: Boolean = true) {
        removeCallbacks(revertInteractiveRunnable)
        if (interactiveMode == INTERACTIVE_MODE_NONE) return
        interactiveMode = INTERACTIVE_MODE_NONE
        interactiveIcon = null
        releaseTrackRotation()
        updateActiveProgressMode()
    }

    private fun getChargingBoltBitmap(): Bitmap? {
        if (chargingBoltBitmap == null) {
            try {
                val drawable = ContextCompat.getDrawable(context, R.drawable.rounded_bolt_24)?.mutate()
                drawable?.setTint(Color.WHITE)
                if (drawable != null) {
                    chargingBoltBitmap = AppUtil.drawableToBitmap(drawable, 64)
                }
            } catch (_: Exception) {}
        }
        return chargingBoltBitmap
    }

    fun triggerChargingAnimation(isFastCharging: Boolean) {
        this.isCharging = true
        this.isFastCharging = isFastCharging
        this.isChargingAnnounce = true
        this.isChargingThemeActive = false
        updateBatteryPercentageVisibility()

        removeCallbacks(revertChargingRunnable)
        postDelayed(revertChargingRunnable, 4000L)

        updateActiveProgressMode()

        removeCallbacks(tracerLoopRunnable)
        startTracer(spark = true)

        postDelayed({
            if (isCharging) {
                isChargingThemeActive = true
                animateThemeChange()
                scaleAnimator?.cancel()
                scaleAnimator = ValueAnimator.ofFloat(1.0f, 1.035f, 1.0f).apply {
                    duration = 500
                    interpolator = OvershootInterpolator(1.2f)
                    addUpdateListener { animation ->
                        animatedScaleBounce = animation.animatedValue as Float
                        invalidate()
                    }
                    start()
                }
            }
        }, 550)
    }

    fun setCharging(isCharging: Boolean, isFastCharging: Boolean = false) {
        if (isChargingAnnounce && isCharging) {
            this.isFastCharging = isFastCharging
            return
        }
        val wasCharging = this.isCharging
        this.isCharging = isCharging
        this.isFastCharging = isFastCharging

        if (!isCharging) {
            isChargingAnnounce = false
            isChargingThemeActive = false
            tracerAnimator?.cancel()
            tracerFraction = -1f
            removeCallbacks(tracerLoopRunnable)
            removeCallbacks(revertChargingRunnable)
            updateActiveProgressMode()
            animateThemeChange()
            updateBatteryPercentageVisibility()
        } else if (wasCharging != isCharging) {
            if (!isChargingAnnounce) {
                isChargingThemeActive = true
                animateThemeChange()
            }
            updateBatteryPercentageVisibility()
            scheduleTracerLoop()
        }
    }

    private var mediaPaletteColors: Pair<Int, Int>? = null

    private fun extractMediaColors(bitmap: Bitmap): Pair<Int, Int> {
        val palette = try {
            Palette.from(bitmap)
                .maximumColorCount(24)
                .generate()
        } catch (_: Exception) {
            null
        }

        val dominantSwatch = palette?.dominantSwatch
        val vibrantSwatch = palette?.vibrantSwatch
        val lightVibrantSwatch = palette?.lightVibrantSwatch
        val darkVibrantSwatch = palette?.darkVibrantSwatch
        val mutedSwatch = palette?.mutedSwatch
        val lightMutedSwatch = palette?.lightMutedSwatch
        val darkMutedSwatch = palette?.darkMutedSwatch

        val rawAccent = if (isDarkTheme) {
            vibrantSwatch?.rgb
                ?: lightVibrantSwatch?.rgb
                ?: dominantSwatch?.rgb
                ?: mutedSwatch?.rgb
                ?: lightMutedSwatch?.rgb
                ?: Color.WHITE
        } else {
            darkVibrantSwatch?.rgb
                ?: vibrantSwatch?.rgb
                ?: dominantSwatch?.rgb
                ?: darkMutedSwatch?.rgb
                ?: mutedSwatch?.rgb
                ?: Color.BLACK
        }

        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(rawAccent, hsv)
        if (isDarkTheme) {
            hsv[1] = hsv[1].coerceIn(0.4f, 0.95f)
            hsv[2] = hsv[2].coerceIn(0.7f, 1.0f)
        } else {
            hsv[1] = hsv[1].coerceIn(0.5f, 1.0f)
            hsv[2] = hsv[2].coerceIn(0.2f, 0.65f)
        }
        val accent = android.graphics.Color.HSVToColor(hsv)

        val trackAlpha = if (isDarkTheme) 90 else 110
        val track = Color.argb(trackAlpha, Color.red(accent), Color.green(accent), Color.blue(accent))
        return Pair(track, accent)
    }

    private fun getThemeAdjustedColor(color: Int): Int {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color, hsv)
        if (isDarkTheme) {
            hsv[1] = (hsv[1] * 0.75f).coerceIn(0.25f, 0.90f)
            hsv[2] = (hsv[2] * 1.25f).coerceIn(0.85f, 1.0f)
        } else {
            hsv[1] = (hsv[1] * 1.25f).coerceIn(0.65f, 1.0f)
            hsv[2] = (hsv[2] * 0.60f).coerceIn(0.20f, 0.55f)
        }
        return android.graphics.Color.HSVToColor(hsv)
    }

    private fun isCustomProgressActive(): Boolean {
        return interactiveMode != INTERACTIVE_MODE_NONE ||
            isChargingAnnounce ||
            (isFlashlightOn && showFlashlight) ||
            (isMediaPlaying && showMedia) ||
            (isProgressNotificationActive && showProgress)
    }

    private fun getCurrentCustomProgress(): Float {
        return when {
            interactiveMode != INTERACTIVE_MODE_NONE -> interactiveProgress
            isChargingAnnounce -> batteryLevel.toFloat()
            isFlashlightOn && showFlashlight -> flashlightBrightnessProgress
            isMediaPlaying && showMedia -> mediaProgress
            else -> progressNotificationProgress
        }
    }

    private fun getCurrentCustomIcon(): Bitmap? {
        return when {
            interactiveMode != INTERACTIVE_MODE_NONE -> interactiveIcon
            isChargingAnnounce -> getChargingBoltBitmap()
            isFlashlightOn && showFlashlight -> flashlightIcon
            isMediaPlaying && showMedia -> mediaAppIcon
            else -> progressNotificationIcon
        }
    }

    private fun isMediaArtDisplayed(): Boolean {
        return isMediaPlaying &&
            showMedia &&
            isRotateAlbumArt &&
            !isScreenOff &&
            visibility == VISIBLE &&
            windowVisibility == VISIBLE &&
            interactiveMode == INTERACTIVE_MODE_NONE &&
            !isChargingAnnounce &&
            !(isFlashlightOn && showFlashlight) &&
            mediaAppIcon != null
    }

    private fun updateMediaArtSpin() {
        if (isMediaArtDisplayed()) {
            if (mediaArtSpinAnimator?.isRunning == true) return
            mediaArtSpinAnimator?.cancel()
            val start = mediaArtRotation
            mediaArtSpinAnimator = ValueAnimator.ofFloat(start, start + 360f).apply {
                duration = MEDIA_ART_SPIN_DURATION_MS
                interpolator = LinearInterpolator()
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.RESTART
                addUpdateListener { anim ->
                    mediaArtRotation = (anim.animatedValue as Float) % 360f
                    invalidate()
                }
                start()
            }
        } else {
            mediaArtSpinAnimator?.cancel()
            mediaArtSpinAnimator = null
        }
    }

    private fun updateActiveProgressMode() {
        val wasActive = animatedCustomFraction > 0.5f
        val isNowActive = isCustomProgressActive()
        if (isMediaPlaying && showMedia && !isFlashlightOn && !isChargingAnnounce && mediaAppIcon != null) {
            mediaPaletteColors = extractMediaColors(mediaAppIcon!!)
        } else {
            mediaPaletteColors = null
        }
        animateThemeChange()
        if (wasActive != isNowActive) {
            animateLayoutChange()
            updateVisibilityAnimation()
        }
        updateProgressAnimation()
        updateMediaArtSpin()
    }

    fun setMediaState(isPlaying: Boolean, progress: Float, appIcon: Bitmap?) {
        val wasActive = isCustomProgressActive()
        val iconChanged = mediaAppIcon != appIcon
        isMediaPlaying = isPlaying
        if (appIcon != null || !isPlaying) {
            mediaAppIcon = appIcon
        }
        mediaProgress = progress.coerceIn(0f, 100f)

        if (isPlaying && showMedia && !isFlashlightOn && !isChargingAnnounce && appIcon != null && (iconChanged || mediaPaletteColors == null)) {
            mediaPaletteColors = extractMediaColors(appIcon)
            animateThemeChange()
        } else if ((!isPlaying || !showMedia || isFlashlightOn || isChargingAnnounce) && mediaPaletteColors != null) {
            mediaPaletteColors = null
            animateThemeChange()
        }

        val isNowActive = isCustomProgressActive()
        if (wasActive != isNowActive) {
            animateLayoutChange()
            updateVisibilityAnimation()
        }
        updateProgressAnimation()
        updateMediaArtSpin()
    }

    fun setProgressNotificationState(isActive: Boolean, progress: Float, icon: Bitmap?) {
        val wasActive = isCustomProgressActive()
        isProgressNotificationActive = isActive
        if (icon != null || !isActive) {
            progressNotificationIcon = icon
        }
        progressNotificationProgress = progress.coerceIn(0f, 100f)

        if (!isMediaPlaying || !showMedia || isFlashlightOn || isChargingAnnounce) {
            if (mediaPaletteColors != null) {
                mediaPaletteColors = null
                animateThemeChange()
            }
        }

        val isNowActive = isCustomProgressActive()
        if (wasActive != isNowActive) {
            animateLayoutChange()
            updateVisibilityAnimation()
        }
        updateProgressAnimation()
        updateMediaArtSpin()
    }

    fun setFlashlightState(isOn: Boolean, brightnessProgress: Float, icon: Bitmap?) {
        val wasActive = isCustomProgressActive()
        val stateChanged = isFlashlightOn != isOn
        isFlashlightOn = isOn
        if (icon != null || !isOn) {
            flashlightIcon = icon
        }
        val clampedProgress = brightnessProgress.coerceIn(0f, 100f)
        val progressChanged = kotlin.math.abs(flashlightBrightnessProgress - clampedProgress) > 0.1f
        flashlightBrightnessProgress = clampedProgress

        if (stateChanged) {
            if (isOn && showFlashlight) {
                if (mediaPaletteColors != null) {
                    mediaPaletteColors = null
                    animateThemeChange()
                }
            } else if (isMediaPlaying && showMedia && !isChargingAnnounce && mediaAppIcon != null) {
                mediaPaletteColors = extractMediaColors(mediaAppIcon!!)
                animateThemeChange()
            }
        }

        val isNowActive = isCustomProgressActive()
        if (wasActive != isNowActive) {
            animateLayoutChange()
            updateVisibilityAnimation()
        }
        if (progressChanged || stateChanged) {
            updateProgressAnimation()
        }
        updateMediaArtSpin()
    }

    private var targetProgress: Float = 100f
    private var animatedProgress: Float = 100f
    private var progressAnimator: ValueAnimator? = null

    private var animatedSignalLevel: Float = 4f
    private var signalAnimator: ValueAnimator? = null

    private var animatedStartAngle: Float = 140f
    private var animatedTotalSweep: Float = 260f
    private var animatedDotAlpha: Float = 1.0f
    private var animatedWifiAlpha: Float = 0.0f
    private var animatedTimeAlpha: Float = 0.0f
    private var animatedCustomFraction: Float = 0.0f
    private var animatedScaleBounce: Float = 1.0f
    private var layoutAnimator: ValueAnimator? = null
    private var scaleAnimator: ValueAnimator? = null

    private var animatedVisibilityAlpha: Float = 1.0f
    private var animatedVisibilityScale: Float = 1.0f
    private var animatedVisibilityRotation: Float = 0f
    private var visibilityAnimator: ValueAnimator? = null

    private var currentTrackColor: Int = Color.argb(60, 255, 255, 255)
    private var currentProgressColor: Int = Color.WHITE
    private var currentDotBaseColor: Int = Color.WHITE
    private var themeAnimator: ValueAnimator? = null

    fun playEnter() {
        visibilityAnimator?.cancel()
        animatedVisibilityAlpha = 0f
        animatedVisibilityScale = 0.35f
        animatedVisibilityRotation = -65f
        animateScreenOffVisibility(!shouldHideOverlay())
    }

    fun playExit(onEnd: () -> Unit) = animateScreenOffVisibility(false, onEnd)

    private fun animateScreenOffVisibility(visible: Boolean, onEnd: (() -> Unit)? = null) {
        visibilityAnimator?.cancel()
        val startAlpha = animatedVisibilityAlpha
        val targetAlpha = if (visible) 1.0f else 0.0f

        val startScale = animatedVisibilityScale
        val targetScale = if (visible) 1.0f else 0.35f

        val startRotation = animatedVisibilityRotation
        val targetRotation = if (visible) 0f else -65f

        visibilityAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 750
            interpolator = if (visible) {
                OvershootInterpolator(1.15f)
            } else {
                DecelerateInterpolator()
            }
            addUpdateListener { animation ->
                val fraction = animation.animatedFraction
                animatedVisibilityAlpha = (startAlpha + (targetAlpha - startAlpha) * fraction).coerceIn(0f, 1f)
                animatedVisibilityScale = (startScale + (targetScale - startScale) * fraction).coerceAtLeast(0.01f)
                animatedVisibilityRotation = startRotation + (targetRotation - startRotation) * fraction
                invalidate()
            }
            if (onEnd != null) {
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    private var cancelled = false

                    override fun onAnimationCancel(animation: android.animation.Animator) {
                        cancelled = true
                    }

                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        if (!cancelled) onEnd()
                    }
                })
            }
            start()
        }
    }

    private fun getTargetColors(): Triple<Int, Int, Int> {
        if (isScreenOff) {
            if (isMediaPlaying && showMedia && mediaPaletteColors != null) {
                val (_, accent) = mediaPaletteColors!!
                val dimProgress = Color.argb(160, Color.red(accent), Color.green(accent), Color.blue(accent))
                val dimTrack = Color.argb(50, Color.red(accent), Color.green(accent), Color.blue(accent))
                return Triple(dimTrack, dimProgress, dimProgress)
            }
            if (isCharging && isBatteryChargingColorEnabled) {
                val chargeAccent = if (isChargingColorAuto) {
                    if (isFastCharging) Color.rgb(0, 229, 255) else Color.rgb(0, 230, 118)
                } else {
                    getThemeAdjustedColor(batteryChargingColor)
                }
                val dimProgress = Color.argb(160, Color.red(chargeAccent), Color.green(chargeAccent), Color.blue(chargeAccent))
                val dimTrack = Color.argb(50, Color.red(chargeAccent), Color.green(chargeAccent), Color.blue(chargeAccent))
                return Triple(dimTrack, dimProgress, dimProgress)
            }
            if (isPowerSaveMode && isBatteryPowerSaveColorEnabled) {
                val saveAccent = getThemeAdjustedColor(batteryPowerSaveColor)
                val dimProgress = Color.argb(160, Color.red(saveAccent), Color.green(saveAccent), Color.blue(saveAccent))
                val dimTrack = Color.argb(50, Color.red(saveAccent), Color.green(saveAccent), Color.blue(saveAccent))
                return Triple(dimTrack, dimProgress, dimProgress)
            }
            if ((showBattery || showBatteryPercentage) && batteryLevel <= batteryCriticalLevel && isBatteryCriticalColorEnabled) {
                val critAccent = getThemeAdjustedColor(batteryCriticalColor)
                val dimProgress = Color.argb(160, Color.red(critAccent), Color.green(critAccent), Color.blue(critAccent))
                val dimTrack = Color.argb(50, Color.red(critAccent), Color.green(critAccent), Color.blue(critAccent))
                return Triple(dimTrack, dimProgress, dimProgress)
            }
            if ((showBattery || showBatteryPercentage) && batteryLevel <= batteryLowLevel && isBatteryLowColorEnabled) {
                val lowAccent = getThemeAdjustedColor(batteryLowColor)
                val dimProgress = Color.argb(160, Color.red(lowAccent), Color.green(lowAccent), Color.blue(lowAccent))
                val dimTrack = Color.argb(50, Color.red(lowAccent), Color.green(lowAccent), Color.blue(lowAccent))
                return Triple(dimTrack, dimProgress, dimProgress)
            }
            return Triple(
                Color.argb(40, 255, 255, 255),
                Color.argb(128, 255, 255, 255),
                Color.argb(128, 255, 255, 255)
            )
        }

        if (isMediaPlaying && showMedia && mediaPaletteColors != null) {
            val (track, progress) = mediaPaletteColors!!
            return Triple(track, progress, progress)
        }

        if (isCharging && isBatteryChargingColorEnabled) {
            val chargeAccent = if (isChargingColorAuto) {
                if (isFastCharging) {
                    if (isDarkTheme) Color.rgb(0, 229, 255) else Color.rgb(0, 151, 167)
                } else {
                    if (isDarkTheme) Color.rgb(0, 230, 118) else Color.rgb(10, 144, 66)
                }
            } else {
                getThemeAdjustedColor(batteryChargingColor)
            }
            val track = if (isDarkTheme) {
                val trackAlpha = 90
                Color.argb(trackAlpha, Color.red(chargeAccent), Color.green(chargeAccent), Color.blue(chargeAccent))
            } else {
                if (isChargingColorAuto && isFastCharging) {
                    Color.argb(42, 0, 70, 80)
                } else {
                    Color.argb(42, 0, 70, 30)
                }
            }
            return Triple(track, chargeAccent, chargeAccent)
        }

        if (isPowerSaveMode && isBatteryPowerSaveColorEnabled) {
            val saveAccent = getThemeAdjustedColor(batteryPowerSaveColor)
            val trackAlpha = if (isDarkTheme) 90 else 110
            val track = Color.argb(trackAlpha, Color.red(saveAccent), Color.green(saveAccent), Color.blue(saveAccent))
            return Triple(track, saveAccent, saveAccent)
        }

        if ((showBattery || showBatteryPercentage) && batteryLevel <= batteryCriticalLevel && isBatteryCriticalColorEnabled) {
            val critAccent = getThemeAdjustedColor(batteryCriticalColor)
            val trackAlpha = if (isDarkTheme) 90 else 110
            val track = Color.argb(trackAlpha, Color.red(critAccent), Color.green(critAccent), Color.blue(critAccent))
            return Triple(track, critAccent, critAccent)
        }

        if ((showBattery || showBatteryPercentage) && batteryLevel <= batteryLowLevel && isBatteryLowColorEnabled) {
            val lowAccent = getThemeAdjustedColor(batteryLowColor)
            val trackAlpha = if (isDarkTheme) 90 else 110
            val track = Color.argb(trackAlpha, Color.red(lowAccent), Color.green(lowAccent), Color.blue(lowAccent))
            return Triple(track, lowAccent, lowAccent)
        }

        val matched = islandColor
        if (matchIslandColors && matched != null) {
            val trackAlpha = if (isDarkTheme) 90 else 110
            val track = Color.argb(trackAlpha, Color.red(matched), Color.green(matched), Color.blue(matched))
            return Triple(track, matched, matched)
        }

        if (!useMaterialYouColors) {
            val isWhite = customColor == Color.WHITE || (Color.red(customColor) >= 250 && Color.green(customColor) >= 250 && Color.blue(customColor) >= 250)
            if (isWhite) {
                return if (isDarkTheme) {
                    Triple(
                        Color.argb(60, 255, 255, 255),
                        Color.WHITE,
                        Color.WHITE
                    )
                } else {
                    Triple(
                        Color.argb(60, 0, 0, 0),
                        Color.BLACK,
                        Color.BLACK
                    )
                }
            } else {
                val accent = getThemeAdjustedColor(customColor)
                val trackAlpha = if (isDarkTheme) 90 else 110
                val track = Color.argb(trackAlpha, Color.red(accent), Color.green(accent), Color.blue(accent))
                return Triple(track, accent, accent)
            }
        }

        if (useMaterialYouColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return if (isDarkTheme) {
                val accent = ContextCompat.getColor(context, android.R.color.system_accent1_200)
                val track = ContextCompat.getColor(context, android.R.color.system_neutral1_800)
                val trackWithAlpha = Color.argb(90, Color.red(track), Color.green(track), Color.blue(track))
                Triple(trackWithAlpha, accent, accent)
            } else {
                val accent = ContextCompat.getColor(context, android.R.color.system_accent1_600)
                val track = ContextCompat.getColor(context, android.R.color.system_neutral1_200)
                val trackWithAlpha = Color.argb(110, Color.red(track), Color.green(track), Color.blue(track))
                Triple(trackWithAlpha, accent, accent)
            }
        }

        return if (isDarkTheme) {
            Triple(
                Color.argb(60, 255, 255, 255),
                Color.WHITE,
                Color.WHITE
            )
        } else {
            Triple(
                Color.argb(60, 0, 0, 0),
                Color.BLACK,
                Color.BLACK
            )
        }
    }

    fun refreshColors() = animateThemeChange()

    private fun animateThemeChange() {
        themeAnimator?.cancel()
        val (targetTrack, targetProgress, targetDot) = getTargetColors()
        val startTrack = currentTrackColor
        val startProgress = currentProgressColor
        val startDot = currentDotBaseColor
        val evaluator = ArgbEvaluator()

        themeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 500
            interpolator = DecelerateInterpolator()
            addUpdateListener { animation ->
                val fraction = animation.animatedFraction
                currentTrackColor = evaluator.evaluate(fraction, startTrack, targetTrack) as Int
                currentProgressColor = evaluator.evaluate(fraction, startProgress, targetProgress) as Int
                currentDotBaseColor = evaluator.evaluate(fraction, startDot, targetDot) as Int
                trackPaint.color = currentTrackColor
                progressPaint.color = currentProgressColor
                invalidate()
            }
            start()
        }
    }

    private fun animateSignalLevelChange(targetLevel: Float) {
        signalAnimator?.cancel()
        signalAnimator = ValueAnimator.ofFloat(animatedSignalLevel, targetLevel).apply {
            duration = 600
            interpolator = OvershootInterpolator(1.1f)
            addUpdateListener { animation ->
                animatedSignalLevel = animation.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun getActiveTargetProgress(): Float {
        return if (isCustomProgressActive()) {
            getCurrentCustomProgress()
        } else {
            batteryLevel.toFloat()
        }
    }

    private fun updateProgressAnimation(target: Float = getActiveTargetProgress()) {
        targetProgress = target
        if (kotlin.math.abs(animatedProgress - targetProgress) < 0.05f) {
            animatedProgress = targetProgress
            invalidate()
            return
        }
        val startVal = animatedProgress
        progressAnimator?.cancel()
        progressAnimator = ValueAnimator.ofFloat(startVal, targetProgress).apply {
            duration = 350
            interpolator = DecelerateInterpolator()
            addUpdateListener { animation ->
                animatedProgress = animation.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun timeTemplate(text: String): String = text.map { if (it.isDigit()) '8' else it }.joinToString("")

    private fun timeTextSize(): Float = (dotRadiusPx * 2.2f).coerceIn(12f * density, 15f * density) * timeTextScale

    private val timeDigitBounds = android.graphics.Rect()

    private fun timeBaselineOffset(textSize: Float): Float {
        val previousSize = timePaint.textSize
        timePaint.textSize = textSize
        timePaint.getTextBounds("8", 0, 1, timeDigitBounds)
        timePaint.textSize = previousSize
        return timeDigitBounds.height() - arcThicknessPx / 2f
    }

    private fun timeGapDegrees(): Float {
        if (currentTimeText.isEmpty()) return DEFAULT_BOTTOM_GAP
        val textSize = timeTextSize()
        val ringRadius = (cameraRadiusPx + 14f * density) * ringRadiusScale
        val timeRadius = ringRadius + timeBaselineOffset(textSize)
        val previousSize = timePaint.textSize
        timePaint.textSize = textSize
        val textWidth = timePaint.measureText(timeTemplate(currentTimeText))
        timePaint.textSize = previousSize
        val textDegrees = Math.toDegrees((textWidth / timeRadius).toDouble()).toFloat()
        val paddingDegrees = Math.toDegrees(((arcThicknessPx + 4f * density) / ringRadius).toDouble()).toFloat()
        return (textDegrees + paddingDegrees).coerceIn(MIN_TIME_GAP, MAX_BOTTOM_GAP)
    }

    private fun bottomGapDegrees(): Float = if (showTime) timeGapDegrees() else DEFAULT_BOTTOM_GAP

    private fun animateLayoutChange() {
        layoutAnimator?.cancel()
        scaleAnimator?.cancel()

        val isCustom = isCustomProgressActive()
        val targetCustomFraction = if (isCustom) 1.0f else 0.0f
        val isWifiMode = isWifi && isDifferentiateWifi
        val gap = bottomGapDegrees()
        val targetStartAngle = if (isCustom) 120f else (if (showTime || (showNetworks && isWifiMode)) 90f + gap / 2f else if (showNetworks) 140f else -90f)
        val targetTotalSweep = if (isCustom) 300f else (if (showTime || (showNetworks && isWifiMode)) 360f - gap else if (showNetworks) 260f else 360f)
        val targetDotAlpha = if (isCustom) 0.0f else (if (showNetworks && !isWifiMode) 1.0f else 0.0f)
        val targetWifiAlpha = if (isCustom) 0.0f else (if (showNetworks && isWifiMode) 1.0f else 0.0f)
        val targetTimeAlpha = if (isCustom) 0.0f else (if (showTime) 1.0f else 0.0f)

        val startStartAngle = animatedStartAngle
        val startTotalSweep = animatedTotalSweep
        val startDotAlpha = animatedDotAlpha
        val startWifiAlpha = animatedWifiAlpha
        val startTimeAlpha = animatedTimeAlpha
        val startCustomFraction = animatedCustomFraction

        layoutAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 650
            interpolator = OvershootInterpolator(1.15f)
            addUpdateListener { animation ->
                val fraction = animation.animatedFraction
                animatedStartAngle = startStartAngle + (targetStartAngle - startStartAngle) * fraction
                animatedTotalSweep = startTotalSweep + (targetTotalSweep - startTotalSweep) * fraction
                animatedDotAlpha = (startDotAlpha + (targetDotAlpha - startDotAlpha) * fraction).coerceIn(0f, 1f)
                animatedWifiAlpha = (startWifiAlpha + (targetWifiAlpha - startWifiAlpha) * fraction).coerceIn(0f, 1f)
                animatedTimeAlpha = (startTimeAlpha + (targetTimeAlpha - startTimeAlpha) * fraction).coerceIn(0f, 1f)
                animatedCustomFraction = (startCustomFraction + (targetCustomFraction - startCustomFraction) * fraction).coerceIn(0f, 1f)
                invalidate()
            }
            start()
        }

        scaleAnimator = ValueAnimator.ofFloat(1.0f, 1.04f, 1.0f).apply {
            duration = 650
            interpolator = OvershootInterpolator(1.2f)
            addUpdateListener { animation ->
                animatedScaleBounce = animation.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val contrastTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val contrastDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val contrastIconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val tracerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val contrastTracerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val batteryTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        letterSpacing = -0.02f
    }
    private val contrastBatteryTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        letterSpacing = -0.02f
    }
    private val iconClipPath = Path()
    private val iconRect = RectF()
    private val arcBounds = RectF()
    private val timeArcBounds = RectF()
    private val timePath = Path()
    private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val contrastTimePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        style = Paint.Style.STROKE
    }

    private val notificationPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.BLACK
    }

    private val notificationPillBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
        color = Color.argb(45, 255, 255, 255)
    }

    private val notificationTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        letterSpacing = -0.01f
    }

    private val notificationBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        letterSpacing = -0.01f
    }

    init {
        val (track, progress, dot) = getTargetColors()
        currentTrackColor = track
        currentProgressColor = progress
        animatedBatteryPercentageFraction = if (isBatteryPercentageActive()) 1.0f else 0.0f
        val isWifiMode = isWifi && isDifferentiateWifi
        animatedDotAlpha = if (showNetworks && !isWifiMode) 1.0f else 0.0f
        animatedWifiAlpha = if (showNetworks && isWifiMode) 1.0f else 0.0f
        animatedTimeAlpha = if (showTime) 1.0f else 0.0f
        val gap = bottomGapDegrees()
        animatedStartAngle = if (showTime || (showNetworks && isWifiMode)) 90f + gap / 2f else if (showNetworks) 140f else -90f
        animatedTotalSweep = if (showTime || (showNetworks && isWifiMode)) 360f - gap else if (showNetworks) 260f else 360f
        currentDotBaseColor = dot
        trackPaint.color = currentTrackColor
        progressPaint.color = currentProgressColor
        contrastTrackPaint.strokeWidth = arcThicknessPx + 0.8f * density
        tracerPaint.strokeWidth = arcThicknessPx + 0.4f * density
        contrastTracerPaint.strokeWidth = arcThicknessPx + 1.2f * density

        val flexFont = AmbientDreamService.getFontFlex(context)
        if (flexFont != null) {
            timePaint.typeface = flexFont
            contrastTimePaint.typeface = flexFont
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                timePaint.fontVariationSettings = "'ROND' 100.0, 'wdth' 100.0, 'wght' 600.0"
                contrastTimePaint.fontVariationSettings = "'ROND' 100.0, 'wdth' 100.0, 'wght' 600.0"
            }
        } else {
            val roundedTypeface = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Typeface.create("sans-serif-rounded", Typeface.BOLD)
            } else {
                Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            timePaint.typeface = roundedTypeface
            contrastTimePaint.typeface = roundedTypeface
        }
        timePaint.letterSpacing = 0.18f
        contrastTimePaint.letterSpacing = 0.18f

        contrastTimePaint.apply {
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
    }

    private fun getBackdropArea(out: Rect): Boolean {
        if (hasOwnBackdrop() || isScreenOff || shouldHideOverlay() || (cameraCenterX <= 0 && cameraCenterY <= 0)) return false
        val radius = (cameraRadiusPx + 14f * density) * ringRadiusScale + arcThicknessPx / 2f
        val location = IntArray(2)
        getLocationOnScreen(location)
        val x = location[0] + cameraCenterX
        val y = location[1] + cameraCenterY + pullDownOffsetY
        out.set((x - radius).toInt(), (y - radius).toInt(), (x + radius).toInt(), (y + radius).toInt())
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (cameraCenterX <= 0 && cameraCenterY <= 0) return
        if (animatedVisibilityAlpha <= 0.005f) return

        drawShadow(canvas)

        val islandColor = islandOutlineColor
        val hasOutline = isOutlineEnabled && outlineThicknessPx > 0f && outlineOpacity > 0f
        if (islandColor != null || hasOutline) {
            val cut = minOf(outlineCutFraction, com.sameerasw.essentials.island.ui.IslandSurfaceBridge.expansion)
            if (cut <= 0f || !buildIslandPath(islandSurfacePath, if (islandColor != null) islandOutlineThicknessPx else 0f)) {
                drawDuoOutline(canvas, islandColor != null)
            } else {
                canvas.save()
                clipOut(canvas, islandSurfacePath)
                drawDuoOutline(canvas, islandColor != null)
                canvas.restore()
                if (cut < 1f) {
                    canvas.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), (255 * (1f - cut)).toInt())
                    canvas.clipPath(islandSurfacePath)
                    drawDuoOutline(canvas, islandColor != null)
                    canvas.restore()
                }
            }
        }
        drawIndicator(canvas)
    }

    private fun drawShadow(canvas: Canvas) {
        val alpha = (255 * shadowOpacity * animatedVisibilityAlpha).toInt().coerceIn(0, 255)
        if (!isShadowEnabled || alpha <= 0) return
        val ring = (cameraRadiusPx + 14f * density) * ringRadiusScale * animatedScaleBounce * tapBounceScale
        val stroke = if (hasElementStroke || islandOutlineColor != null) outlineThicknessPx else 0f
        val radius = (ring + arcThicknessPx / 2f + stroke) * animatedVisibilityScale
        val cx = cameraCenterX
        val cy = cameraCenterY + pullDownOffsetY

        canvas.save()
        shadowHole.rewind()
        shadowHole.addCircle(cx, cy, radius, Path.Direction.CW)
        clipOut(canvas, shadowHole)
        // Where the island casts its own shadow it covers its whole reach, so the two never stack
        val reach = if (islandCastsShadow()) shadowBlurPx + shadowSpreadPx + abs(shadowOffsetYPx) else 0f
        if (buildIslandPath(islandShadowPath, -reach)) clipOut(canvas, islandShadowPath)
        val cast = radius + shadowSpreadPx
        val castY = cy + shadowOffsetYPx
        SoftRoundRect.draw(
            canvas,
            cx - cast, castY - cast, cx + cast, castY + cast,
            corner = cast,
            blur = shadowBlurPx * SHADOW_BLUR_SCALE,
            color = ColorUtils.setAlphaComponent(shadowColor, alpha),
        )
        canvas.restore()
    }

    private fun islandCastsShadow(): Boolean {
        val shownWhen = islandShadowWhen ?: return false
        if (shownWhen == SettingsRepository.ISLAND_SHADOW_WHEN_ALWAYS) return true
        val expanded = com.sameerasw.essentials.island.ui.IslandSurfaceBridge.expansion > 0f
        return (shownWhen == SettingsRepository.ISLAND_SHADOW_WHEN_EXPANDED) == expanded
    }

    private fun drawDuoOutline(canvas: Canvas, matchIsland: Boolean) {
        if (matchIsland) drawIslandDisc(canvas) else drawRingOutline(canvas)
    }

    private fun drawIslandDisc(canvas: Canvas) {
        val ringRadius = (cameraRadiusPx + 14f * density) * ringRadiusScale * animatedScaleBounce * tapBounceScale
        val radius = ringRadius + arcThicknessPx / 2f + outlineThicknessPx
        islandDiscPaint.color = Color.BLACK
        val islandFade = com.sameerasw.essentials.island.ui.IslandSurfaceBridge.outlineFade
        val fullAlpha = 255 * animatedVisibilityAlpha * islandFade
        if (buildIslandPath(islandBorderPath, 0f)) {
            canvas.save()
            clipOut(canvas, islandBorderPath)
            drawDisc(canvas, radius, fullAlpha * outlineOpacity)
            canvas.restore()
            canvas.save()
            canvas.clipPath(islandBorderPath)
            drawDisc(canvas, radius, fullAlpha)
            canvas.restore()
        } else {
            drawDisc(canvas, radius, fullAlpha * outlineOpacity)
        }
        val liveColor = com.sameerasw.essentials.island.ui.IslandSurfaceBridge.outlineColor ?: return
        if (islandOutlineThicknessPx > 0f && Color.alpha(liveColor) > 0) {
            canvas.save()
            clipOutIslandInterior(canvas)
            canvas.translate(cameraCenterX, cameraCenterY + pullDownOffsetY)
            canvas.scale(animatedVisibilityScale, animatedVisibilityScale * pullDownStretchY)
            islandStrokePaint.color = liveColor
            islandStrokePaint.alpha = (Color.alpha(liveColor) * animatedVisibilityAlpha).toInt().coerceIn(0, 255)
            islandStrokePaint.strokeWidth = islandOutlineThicknessPx
            canvas.drawCircle(0f, 0f, radius - islandOutlineThicknessPx / 2f, islandStrokePaint)
            canvas.restore()
        }
    }

    private fun drawDisc(canvas: Canvas, radius: Float, alpha: Float) {
        islandDiscPaint.alpha = alpha.toInt().coerceIn(0, 255)
        canvas.save()
        canvas.translate(cameraCenterX, cameraCenterY + pullDownOffsetY)
        canvas.scale(animatedVisibilityScale, animatedVisibilityScale * pullDownStretchY)
        canvas.drawCircle(0f, 0f, radius, islandDiscPaint)
        canvas.restore()
    }

    private fun clipOutIslandInterior(canvas: Canvas) {
        if (buildIslandPath(islandClipPath, islandOutlineThicknessPx)) clipOut(canvas, islandClipPath)
    }

    private fun buildIslandPath(path: Path, inset: Float): Boolean {
        val island = com.sameerasw.essentials.island.ui.IslandSurfaceBridge.bounds ?: return false
        if (island.isEmpty) return false
        getLocationInWindow(windowOffset)
        islandInterior.set(
            island.left - windowOffset[0] + inset,
            island.top - windowOffset[1] + inset,
            island.right - windowOffset[0] - inset,
            island.bottom - windowOffset[1] - inset,
        )
        if (islandInterior.isEmpty) return false
        val r = (com.sameerasw.essentials.island.ui.IslandSurfaceBridge.corner - inset).coerceAtLeast(0f)
        path.rewind()
        path.addRoundRect(islandInterior, r, r, Path.Direction.CW)
        return true
    }

    private fun clipOut(canvas: Canvas, path: Path) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            canvas.clipOutPath(path)
        } else {
            @Suppress("DEPRECATION")
            canvas.clipPath(path, android.graphics.Region.Op.DIFFERENCE)
        }
    }

    private fun isLightColor(color: Int): Boolean =
        (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0 > 0.45

    private val hasElementStroke: Boolean
        get() = isOutlineEnabled && outlineThicknessPx > 0f && outlineOpacity > 0f

    private fun outlineTone(): Int =
        when (outlineColorMode) {
            1 -> Color.BLACK
            2 -> Color.WHITE
            else -> if (isLightColor(currentProgressColor)) Color.BLACK else Color.WHITE
        }

    private fun elementStrokeColor(fraction: Float): Int {
        val tone = outlineTone()
        val alpha = (255 * outlineOpacity * animatedVisibilityAlpha * fraction).toInt().coerceIn(0, 255)
        return Color.argb(alpha, Color.red(tone), Color.green(tone), Color.blue(tone))
    }

    private fun drawRingOutline(canvas: Canvas) {
        val ringRadius = (cameraRadiusPx + 14f * density) * ringRadiusScale * animatedScaleBounce * tapBounceScale
        outlineBandPaint.color = outlineTone()
        outlineBandPaint.alpha = (255 * outlineOpacity * animatedVisibilityAlpha).toInt().coerceIn(0, 255)
        outlineBandPaint.strokeWidth = arcThicknessPx + outlineThicknessPx * 2f
        canvas.save()
        canvas.translate(cameraCenterX, cameraCenterY + pullDownOffsetY)
        canvas.scale(animatedVisibilityScale, animatedVisibilityScale * pullDownStretchY)
        canvas.drawCircle(0f, 0f, ringRadius, outlineBandPaint)
        canvas.restore()
    }

    private fun drawIndicator(canvas: Canvas) {
        val baseRadius = (cameraRadiusPx + 14f * density) * ringRadiusScale * animatedScaleBounce * tapBounceScale
        arcBounds.set(
            cameraCenterX - baseRadius,
            cameraCenterY - baseRadius,
            cameraCenterX + baseRadius,
            cameraCenterY + baseRadius
        )

        val effectiveRingAlpha = animatedVisibilityAlpha

        if (effectiveRingAlpha > 0.005f) {
            canvas.save()
            canvas.translate(cameraCenterX, cameraCenterY + pullDownOffsetY)
            canvas.rotate(animatedVisibilityRotation + interactiveTrackRotation)
            canvas.scale(animatedVisibilityScale, animatedVisibilityScale * pullDownStretchY)
            canvas.translate(-cameraCenterX, -cameraCenterY)

            val isProgressLight = isLightColor(currentProgressColor)
            val contrastColor = if (isProgressLight) Color.BLACK else Color.WHITE
            val baseContrastAlpha = if (isProgressLight) 24 else 28
            val contrastAlpha = if (isOutlineEnabled) 0 else (baseContrastAlpha * effectiveRingAlpha).toInt()

        val bpFraction = animatedBatteryPercentageFraction
        val isSplitBatteryActive = (bpFraction > 0.001f || isBatteryPercentageActive()) && animatedCustomFraction < 0.5f && showBattery

        if (isSplitBatteryActive) {
            val batteryText = batteryLevel.toString()
            val dynamicTextSize = (baseRadius * 0.36f).coerceIn(9.5f * density, 15f * density)
            batteryTextPaint.textSize = dynamicTextSize
            contrastBatteryTextPaint.textSize = dynamicTextSize

            val textWidth = batteryTextPaint.measureText(batteryText)
            val gapArcLength = textWidth + 8f * density
            val fullGapAngleDeg = Math.toDegrees((gapArcLength / baseRadius).toDouble()).toFloat().coerceIn(44f, 66f)
            val fullHalfGap = fullGapAngleDeg / 2f
            val halfGap = fullHalfGap * bpFraction

            if (showNetworks || showTime) {
                val leftStart = animatedStartAngle
                val leftEnd = 270f - halfGap
                val leftSweep = (leftEnd - leftStart).coerceAtLeast(0f)
                val rightStart = 270f + halfGap
                val rightEnd = animatedStartAngle + animatedTotalSweep
                val rightSweep = (rightEnd - rightStart).coerceAtLeast(0f)

                if (useUniversalContrast && contrastAlpha > 0) {
                    contrastTrackPaint.color = Color.argb(
                        contrastAlpha,
                        Color.red(contrastColor),
                        Color.green(contrastColor),
                        Color.blue(contrastColor)
                    )
                    if (leftSweep > 0.5f) canvas.drawArc(arcBounds, leftStart, leftSweep, false, contrastTrackPaint)
                    if (rightSweep > 0.5f) canvas.drawArc(arcBounds, rightStart, rightSweep, false, contrastTrackPaint)
                }

                val trackAlpha = (Color.alpha(currentTrackColor) * animatedVisibilityAlpha).toInt()
                trackPaint.color = Color.argb(
                    trackAlpha,
                    Color.red(currentTrackColor),
                    Color.green(currentTrackColor),
                    Color.blue(currentTrackColor)
                )
                if (leftSweep > 0.5f) canvas.drawArc(arcBounds, leftStart, leftSweep, false, trackPaint)
                if (rightSweep > 0.5f) canvas.drawArc(arcBounds, rightStart, rightSweep, false, trackPaint)

                val clampedProg = animatedProgress.coerceIn(0f, 100f)
                val leftProgSweep = (clampedProg / 50f).coerceIn(0f, 1f) * leftSweep
                val progAlpha = (Color.alpha(currentProgressColor) * animatedVisibilityAlpha).toInt()
                progressPaint.color = Color.argb(
                    progAlpha,
                    Color.red(currentProgressColor),
                    Color.green(currentProgressColor),
                    Color.blue(currentProgressColor)
                )

                if (leftProgSweep > 0.5f) {
                    canvas.drawArc(arcBounds, leftStart, leftProgSweep, false, progressPaint)
                }
                if (clampedProg > 50f) {
                    val rightProgSweep = ((clampedProg - 50f) / 50f).coerceIn(0f, 1f) * rightSweep
                    if (rightProgSweep > 0.5f) {
                        canvas.drawArc(arcBounds, rightStart, rightProgSweep, false, progressPaint)
                    }
                }
            } else {
                val effectiveGap = fullGapAngleDeg * bpFraction
                val trackStart = -90f + effectiveGap / 2f
                val trackSweep = 360f - effectiveGap

                if (useUniversalContrast && contrastAlpha > 0) {
                    contrastTrackPaint.color = Color.argb(
                        contrastAlpha,
                        Color.red(contrastColor),
                        Color.green(contrastColor),
                        Color.blue(contrastColor)
                    )
                    canvas.drawArc(arcBounds, trackStart, trackSweep, false, contrastTrackPaint)
                }

                val trackAlpha = (Color.alpha(currentTrackColor) * animatedVisibilityAlpha).toInt()
                trackPaint.color = Color.argb(
                    trackAlpha,
                    Color.red(currentTrackColor),
                    Color.green(currentTrackColor),
                    Color.blue(currentTrackColor)
                )
                canvas.drawArc(arcBounds, trackStart, trackSweep, false, trackPaint)

                val clampedProg = animatedProgress.coerceIn(0f, 100f)
                val progSweep = (clampedProg / 100f) * trackSweep
                val progAlpha = (Color.alpha(currentProgressColor) * animatedVisibilityAlpha).toInt()
                progressPaint.color = Color.argb(
                    progAlpha,
                    Color.red(currentProgressColor),
                    Color.green(currentProgressColor),
                    Color.blue(currentProgressColor)
                )

                if (progSweep > 0.5f) {
                    canvas.drawArc(arcBounds, trackStart, progSweep, false, progressPaint)
                }
            }

            val digitBounds = android.graphics.Rect()
            batteryTextPaint.getTextBounds(batteryText, 0, batteryText.length, digitBounds)
            val nominalCenterY = cameraCenterY - baseRadius - 1.5f * density
            val minSafeCenterY = 1.5f * density + digitBounds.height() / 2f
            val actualCenterY = nominalCenterY.coerceAtLeast(minSafeCenterY)
            val baselineY = actualCenterY - digitBounds.exactCenterY()
            val textAlpha = (bpFraction * (1f - animatedCustomFraction) * animatedVisibilityAlpha).coerceIn(0f, 1f)

            if (textAlpha > 0.01f) {
                val textScale = 0.85f + 0.15f * bpFraction
                val saveText = canvas.save()
                canvas.scale(textScale, textScale, cameraCenterX, actualCenterY)

                if (hasElementStroke) {
                    contrastBatteryTextPaint.color = elementStrokeColor(textAlpha)
                    contrastBatteryTextPaint.style = Paint.Style.STROKE
                    contrastBatteryTextPaint.strokeJoin = Paint.Join.ROUND
                    contrastBatteryTextPaint.strokeWidth = outlineThicknessPx * 2f
                    canvas.drawText(batteryText, cameraCenterX, baselineY, contrastBatteryTextPaint)
                } else if (useUniversalContrast && contrastAlpha > 0) {
                    contrastBatteryTextPaint.color = Color.argb(
                        (contrastAlpha * textAlpha).toInt().coerceIn(0, 255),
                        Color.red(contrastColor),
                        Color.green(contrastColor),
                        Color.blue(contrastColor)
                    )
                    contrastBatteryTextPaint.style = Paint.Style.STROKE
                    contrastBatteryTextPaint.strokeWidth = 2.4f * density
                    canvas.drawText(batteryText, cameraCenterX, baselineY, contrastBatteryTextPaint)
                }

                val textColor = currentProgressColor
                batteryTextPaint.style = Paint.Style.FILL
                batteryTextPaint.color = Color.argb(
                    (Color.alpha(textColor) * textAlpha).toInt().coerceIn(0, 255),
                    Color.red(textColor),
                    Color.green(textColor),
                    Color.blue(textColor)
                )
                canvas.drawText(batteryText, cameraCenterX, baselineY, batteryTextPaint)
                canvas.restoreToCount(saveText)
            }
        } else {
            if (useUniversalContrast && contrastAlpha > 0) {
                contrastTrackPaint.color = Color.argb(
                    contrastAlpha,
                    Color.red(contrastColor),
                    Color.green(contrastColor),
                    Color.blue(contrastColor)
                )
                canvas.drawArc(arcBounds, animatedStartAngle, animatedTotalSweep, false, contrastTrackPaint)
            }

            val trackAlpha = (Color.alpha(currentTrackColor) * animatedVisibilityAlpha).toInt()
            trackPaint.color = Color.argb(
                trackAlpha,
                Color.red(currentTrackColor),
                Color.green(currentTrackColor),
                Color.blue(currentTrackColor)
            )
            canvas.drawArc(arcBounds, animatedStartAngle, animatedTotalSweep, false, trackPaint)

            val progressSweep = (animatedProgress.coerceIn(0f, 100f) / 100f) * animatedTotalSweep
            if (progressSweep > 0.5f) {
                val progAlpha = (Color.alpha(currentProgressColor) * animatedVisibilityAlpha).toInt()
                progressPaint.color = Color.argb(
                    progAlpha,
                    Color.red(currentProgressColor),
                    Color.green(currentProgressColor),
                    Color.blue(currentProgressColor)
                )
                canvas.drawArc(arcBounds, animatedStartAngle, progressSweep, false, progressPaint)
            }
        }

        if (tracerFraction in 0f..1f) {
            val t = tracerFraction
            val clipped = !tracerSpark
            val tailSpan = (20f + 48f * sin(t * Math.PI.toFloat())).coerceIn(16f, 68f)
            val headAngle = animatedStartAngle + t * (if (clipped) animatedTotalSweep + tailSpan else 360f)
            val tracerStartAngle = if (clipped) maxOf(headAngle - tailSpan, animatedStartAngle) else headAngle - tailSpan
            val tracerSweep = if (clipped) minOf(headAngle, animatedStartAngle + animatedTotalSweep) - tracerStartAngle else tailSpan
            val tracerAlpha = when {
                t < 0.12f -> t / 0.12f
                t > 0.82f -> (1f - t) / 0.18f
                else -> 1.0f
            }.coerceIn(0f, 1f) * animatedVisibilityAlpha

            if (tracerAlpha > 0.01f && tracerSweep > 0f) {
                if (useUniversalContrast && contrastAlpha > 0) {
                    val shadowAlpha = (contrastAlpha * tracerAlpha).toInt().coerceIn(0, 255)
                    contrastTracerPaint.color = Color.argb(
                        shadowAlpha,
                        Color.red(contrastColor),
                        Color.green(contrastColor),
                        Color.blue(contrastColor)
                    )
                    canvas.drawArc(arcBounds, tracerStartAngle, tracerSweep, false, contrastTracerPaint)
                }

                val adjustedChargeColor = if (isChargingColorAuto) {
                    if (isFastCharging) {
                        if (isDarkTheme) Color.rgb(0, 229, 255) else Color.rgb(0, 151, 167)
                    } else {
                        if (isDarkTheme) Color.rgb(0, 230, 118) else Color.rgb(10, 144, 66)
                    }
                } else {
                    getThemeAdjustedColor(batteryChargingColor)
                }
                val beamAlpha = (245 * tracerAlpha).toInt().coerceIn(0, 255)
                val beamColor = Color.argb(
                    beamAlpha,
                    Color.red(adjustedChargeColor),
                    Color.green(adjustedChargeColor),
                    Color.blue(adjustedChargeColor)
                )
                tracerPaint.color = beamColor
                canvas.drawArc(arcBounds, tracerStartAngle, tracerSweep, false, tracerPaint)

                val headRad = Math.toRadians(headAngle.toDouble())
                val sparkX = (cameraCenterX + baseRadius * cos(headRad)).toFloat()
                val sparkY = (cameraCenterY + baseRadius * sin(headRad)).toFloat()
                val sparkPaint = dotPaint.apply {
                    color = Color.argb((255 * tracerAlpha).toInt(), 255, 255, 255)
                }
                if (tracerSpark) canvas.drawCircle(sparkX, sparkY, (arcThicknessPx / 2f + 0.6f * density) * tracerAlpha, sparkPaint)
            }
        }

        val effectiveDotAlpha = animatedDotAlpha * (1f - animatedCustomFraction)
        if (effectiveDotAlpha > 0.01f) {
            val spreadFraction = animatedDotAlpha.coerceIn(0f, 1f)
            val dotAngleOffsets = floatArrayOf(30f, 10f, -10f, -30f)
            val baseAlpha = Color.alpha(currentDotBaseColor)
            val red = Color.red(currentDotBaseColor)
            val green = Color.green(currentDotBaseColor)
            val blue = Color.blue(currentDotBaseColor)

            for (i in dotAngleOffsets.indices) {
                val angleDeg = 90f + dotAngleOffsets[i] * spreadFraction
                val angleRad = Math.toRadians(angleDeg.toDouble())
                val dotX = (cameraCenterX + baseRadius * cos(angleRad)).toFloat()
                val dotY = (cameraCenterY + baseRadius * sin(angleRad)).toFloat()

                val dotActiveFraction = (animatedSignalLevel - i).coerceIn(0f, 1f)
                val dotOpacity = (0.22f + 0.78f * dotActiveFraction) * effectiveDotAlpha * animatedVisibilityAlpha
                dotPaint.color = Color.argb((baseAlpha * dotOpacity).toInt(), red, green, blue)

                if (hasElementStroke) {
                    contrastDotPaint.color = elementStrokeColor(effectiveDotAlpha)
                    canvas.drawCircle(dotX, dotY, (dotRadiusPx + outlineThicknessPx) * effectiveDotAlpha, contrastDotPaint)
                } else if (useUniversalContrast && contrastAlpha > 0) {
                    val shadowAlpha = (contrastAlpha * effectiveDotAlpha).toInt().coerceIn(0, 255)
                    contrastDotPaint.color = Color.argb(
                        shadowAlpha,
                        Color.red(contrastColor),
                        Color.green(contrastColor),
                        Color.blue(contrastColor)
                    )
                    canvas.drawCircle(dotX, dotY, (dotRadiusPx + 0.5f * density) * effectiveDotAlpha, contrastDotPaint)
                }

                canvas.drawCircle(dotX, dotY, dotRadiusPx * effectiveDotAlpha, dotPaint)
            }
        }

        val effectiveWifiAlpha = animatedWifiAlpha * (1f - animatedCustomFraction)
        if (effectiveWifiAlpha > 0.01f) {
            val wifiSpread = animatedWifiAlpha.coerceIn(0f, 1f)
            val wifiCenterOffsets = floatArrayOf(31f, 0f, -31f)
            val maxSegmentSweep = 15f
            val segmentSweep = maxSegmentSweep * wifiSpread

            val baseAlpha = Color.alpha(currentDotBaseColor)
            val red = Color.red(currentDotBaseColor)
            val green = Color.green(currentDotBaseColor)
            val blue = Color.blue(currentDotBaseColor)

            val wifiSignalLevel = (animatedSignalLevel / 4f) * 3f

            for (i in wifiCenterOffsets.indices) {
                val centerAngle = 90f + wifiCenterOffsets[i] * wifiSpread
                val segActiveFraction = (wifiSignalLevel - i).coerceIn(0f, 1f)
                val segOpacity = (0.22f + 0.78f * segActiveFraction) * effectiveWifiAlpha * animatedVisibilityAlpha

                if (segmentSweep > 0.5f) {
                    val startAngle = centerAngle - segmentSweep / 2f
                    if (useUniversalContrast && contrastAlpha > 0) {
                        val shadowAlpha = (contrastAlpha * effectiveWifiAlpha).toInt().coerceIn(0, 255)
                        contrastTrackPaint.color = Color.argb(
                            shadowAlpha,
                            Color.red(contrastColor),
                            Color.green(contrastColor),
                            Color.blue(contrastColor)
                        )
                        canvas.drawArc(arcBounds, startAngle, segmentSweep, false, contrastTrackPaint)
                    }

                    trackPaint.color = Color.argb((baseAlpha * segOpacity).toInt(), red, green, blue)
                    canvas.drawArc(arcBounds, startAngle, segmentSweep, false, trackPaint)
                } else {
                    val angleRad = Math.toRadians(centerAngle.toDouble())
                    val dotX = (cameraCenterX + baseRadius * cos(angleRad)).toFloat()
                    val dotY = (cameraCenterY + baseRadius * sin(angleRad)).toFloat()

                    if (useUniversalContrast && contrastAlpha > 0) {
                        val shadowAlpha = (contrastAlpha * effectiveWifiAlpha).toInt().coerceIn(0, 255)
                        contrastDotPaint.color = Color.argb(
                            shadowAlpha,
                            Color.red(contrastColor),
                            Color.green(contrastColor),
                            Color.blue(contrastColor)
                        )
                        canvas.drawCircle(dotX, dotY, (arcThicknessPx / 2f + 0.5f * density) * effectiveWifiAlpha, contrastDotPaint)
                    }

                    dotPaint.color = Color.argb((baseAlpha * segOpacity).toInt(), red, green, blue)
                    canvas.drawCircle(dotX, dotY, (arcThicknessPx / 2f) * effectiveWifiAlpha, dotPaint)
                }
            }
        }

        val effectiveTimeAlpha = animatedTimeAlpha * (1f - animatedCustomFraction)
        if (effectiveTimeAlpha > 0.01f && currentTimeText.isNotEmpty()) {
            val baseAlpha = Color.alpha(currentDotBaseColor)
            val red = Color.red(currentDotBaseColor)
            val green = Color.green(currentDotBaseColor)
            val blue = Color.blue(currentDotBaseColor)

            val textAlpha = (baseAlpha * effectiveTimeAlpha * animatedVisibilityAlpha).toInt().coerceIn(0, 255)
            timePaint.color = Color.argb(textAlpha, red, green, blue)
            val calculatedTextSize = timeTextSize()
            timePaint.textSize = calculatedTextSize
            contrastTimePaint.textSize = calculatedTextSize

            val timeRadius = baseRadius + timeBaselineOffset(calculatedTextSize)
            timeArcBounds.set(
                cameraCenterX - timeRadius,
                cameraCenterY - timeRadius,
                cameraCenterX + timeRadius,
                cameraCenterY + timeRadius
            )
            val timeGap = timeGapDegrees()
            timePath.reset()
            timePath.addArc(timeArcBounds, 90f + timeGap / 2f, -timeGap)

            if (hasElementStroke) {
                contrastTimePaint.color = elementStrokeColor(effectiveTimeAlpha)
                contrastTimePaint.strokeWidth = outlineThicknessPx * 2f
                canvas.drawTextOnPath(currentTimeText, timePath, 0f, 0f, contrastTimePaint)
            } else if (useUniversalContrast && contrastAlpha > 0) {
                val shadowAlpha = (contrastAlpha * effectiveTimeAlpha).toInt().coerceIn(0, 255)
                contrastTimePaint.color = Color.argb(
                    shadowAlpha,
                    Color.red(contrastColor),
                    Color.green(contrastColor),
                    Color.blue(contrastColor)
                )
                contrastTimePaint.strokeWidth = 2.4f * density
                canvas.drawTextOnPath(currentTimeText, timePath, 0f, 0f, contrastTimePaint)
            }

            canvas.drawTextOnPath(currentTimeText, timePath, 0f, 0f, timePaint)
        }

        if (animatedCustomFraction > 0.01f) {
            val icon = getCurrentCustomIcon()
            if (icon != null) {
                val gapCenterAngleDeg = (animatedStartAngle + animatedTotalSweep + (360f - animatedTotalSweep) / 2f) % 360f
                val angleRad = Math.toRadians(gapCenterAngleDeg.toDouble())
                val downwardOffset = 4f * density
                val iconRadius = (dotRadiusPx * 2.85f) * animatedCustomFraction
                val iconCenterX = (cameraCenterX + (baseRadius + downwardOffset) * cos(angleRad)).toFloat()
                val iconCenterY = (cameraCenterY + (baseRadius + downwardOffset) * sin(angleRad)).toFloat()

                if (iconRadius > 1f) {
                    if (hasElementStroke) {
                        contrastIconPaint.color = elementStrokeColor(animatedCustomFraction)
                        canvas.drawCircle(iconCenterX, iconCenterY, iconRadius + outlineThicknessPx, contrastIconPaint)
                    } else if (useUniversalContrast && contrastAlpha > 0) {
                        val iconShadowAlpha = (contrastAlpha * animatedCustomFraction).toInt().coerceIn(0, 255)
                        contrastIconPaint.color = Color.argb(
                            iconShadowAlpha,
                            Color.red(contrastColor),
                            Color.green(contrastColor),
                            Color.blue(contrastColor)
                        )
                        canvas.drawCircle(iconCenterX, iconCenterY, iconRadius + 0.5f * density, contrastIconPaint)
                    }

                    val saveIcon = canvas.save()
                    iconClipPath.reset()
                    iconClipPath.addCircle(iconCenterX, iconCenterY, iconRadius, Path.Direction.CW)
                    canvas.clipPath(iconClipPath)

                    iconPaint.alpha = (255 * animatedCustomFraction * animatedVisibilityAlpha).toInt()
                    val isTintable = (isFlashlightOn && showFlashlight) ||
                        isChargingAnnounce ||
                        interactiveMode == INTERACTIVE_MODE_VOLUME ||
                        interactiveMode == INTERACTIVE_MODE_BRIGHTNESS ||
                        interactiveMode == INTERACTIVE_MODE_SOUND_MODE
                    if (isTintable) {
                        iconPaint.colorFilter = PorterDuffColorFilter(currentProgressColor, PorterDuff.Mode.SRC_IN)
                    } else {
                        iconPaint.colorFilter = null
                    }
                    val isSpinningMediaArt = icon === mediaAppIcon && isMediaArtDisplayed()
                    if (isSpinningMediaArt) {
                        canvas.save()
                        canvas.rotate(mediaArtRotation, iconCenterX, iconCenterY)
                        val coverRadius = iconRadius * 1.42f
                        iconRect.set(
                            iconCenterX - coverRadius,
                            iconCenterY - coverRadius,
                            iconCenterX + coverRadius,
                            iconCenterY + coverRadius
                        )
                        canvas.drawBitmap(icon, null, iconRect, iconPaint)
                        canvas.restore()
                    } else {
                        iconRect.set(
                            iconCenterX - iconRadius,
                            iconCenterY - iconRadius,
                            iconCenterX + iconRadius,
                            iconCenterY + iconRadius
                        )
                        canvas.drawBitmap(icon, null, iconRect, iconPaint)
                    }
                    canvas.restoreToCount(saveIcon)
                }
            }
        }

            canvas.restore()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateMediaArtSpin()
        scheduleTracerLoop()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updateMediaArtSpin()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        updateMediaArtSpin()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        removeCallbacks(revertChargingRunnable)
        removeCallbacks(revertInteractiveRunnable)
        removeCallbacks(tracerLoopRunnable)
        mediaArtSpinAnimator?.cancel()
        mediaArtSpinAnimator = null
        tracerAnimator?.cancel()
        progressAnimator?.end()
        signalAnimator?.end()
        layoutAnimator?.end()
        scaleAnimator?.end()
        themeAnimator?.end()
        visibilityAnimator?.cancel()
        tapAnimator?.cancel()
        pullDownAnimator?.cancel()
        trackRotationAnimator?.cancel()
    }
}


