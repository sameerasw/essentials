package com.sameerasw.essentials.island.service

import com.sameerasw.essentials.island.state.CameraAnchor
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.sameerasw.essentials.utils.HapticUtil
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.IntRect
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.sameerasw.essentials.island.model.IslandShade
import com.sameerasw.essentials.island.model.IslandStage
import com.sameerasw.essentials.island.state.CameraGeometry
import com.sameerasw.essentials.island.ui.IslandMotion
import kotlin.math.roundToInt

class IslandWindowHost(
    private val context: Context,
    private val wm: WindowManager,
) {
    private var composeView: ComposeView? = null
    private var drawRect: Rect? = null
    private var touchView: View? = null
    private var touchParams: WindowManager.LayoutParams? = null
    private var touchAdded = false
    private var geometry: CameraGeometry? = null
    private var targetBounds: IntRect? = null
    private var stage = IslandStage.Hidden
    private var textInput = false
    private var interactionsDisabled = false
    var maxWidthPx: Int = 0

    var hiddenTouch: ((MotionEvent) -> Boolean)? = null
    private var alwaysGestures = false
    private var gestureView: View? = null
    private var gestureParams: WindowManager.LayoutParams? = null
    private var gestureAdded = false
    private var gestureTouching = false

    // Fired for touches anywhere outside the island, via FLAG_WATCH_OUTSIDE_TOUCH.
    var onOutsideTouch: (() -> Unit)? = null

    private val density get() = context.resources.displayMetrics.density
    private val settleTouchWindow = Runnable { layoutTouchWindow() }
    private val shrinkWindow = Runnable { shrinkToRest() }
    private var windowRestRect: Rect? = null
    private var touching = false
    private val touchPad get() = (8 * density).roundToInt()

    fun attach(geometry: CameraGeometry, content: @Composable () -> Unit): Boolean {
        this.geometry = geometry
        if (composeView != null) {
            layoutDrawWindow()
            return true
        }
        val compose = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            com.sameerasw.essentials.utils.ForceInvertUtils.optOut(this)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                requestedFrameRate = View.REQUESTED_FRAME_RATE_CATEGORY_HIGH
            }
            setContent {
                val gated = HapticUtil.gate(LocalContext.current, LocalHapticFeedback.current)
                CompositionLocalProvider(LocalHapticFeedback provides gated) { content() }
            }
        }
        val rect = currentRect() ?: return false
        if (!SharedOverlayWindow.attach(context, wm, SharedOverlayWindow.Layer.Island, compose, rect)) {
            Log.e(TAG, "Failed to add island to the shared overlay")
            return false
        }
        composeView = compose
        drawRect = rect
        scheduleShrink()
        return true
    }

    fun updateGeometry(geometry: CameraGeometry) {
        val resized = this.geometry?.let { it.screenWidth != geometry.screenWidth || it.screenHeight != geometry.screenHeight } ?: true
        this.geometry = geometry
        layoutDrawWindow()
        layoutTouchWindow()
        if (resized) growWindow()
    }

    fun setTextInput(active: Boolean) {
        if (textInput == active) return
        textInput = active
        if (composeView == null) return
        windowRestRect = null
        composeView?.removeCallbacks(shrinkWindow)
        val rect = currentRect() ?: return
        drawRect = rect
        SharedOverlayWindow.setRect(SharedOverlayWindow.Layer.Island, rect)
        if (active) {
            SharedOverlayWindow.setWindowRect(
                rect,
                focusable = true,
                softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING or WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED,
            )
        } else {
            SharedOverlayWindow.setWindowRect(null, focusable = false)
            scheduleShrink()
        }
        layoutTouchWindow()
    }

    // The pill only needs the top of the screen, and a full screen window holds several full screen buffers
    private fun growWindow() {
        if (composeView == null || textInput) return
        if (windowRestRect != null) {
            windowRestRect = null
            SharedOverlayWindow.setWindowRect(null, focusable = false)
        }
        scheduleShrink()
    }

    private fun scheduleShrink() {
        val host = composeView ?: return
        host.removeCallbacks(shrinkWindow)
        if (canRest()) host.postDelayed(shrinkWindow, IslandMotion.wall(WINDOW_REST_MS).coerceAtLeast(WINDOW_REST_MS))
    }

    // Duo shares the window and draws outside the top of the screen
    private fun canRest() = !SharedOverlayWindow.isAttached(SharedOverlayWindow.Layer.Duo) && !textInput && !touching && !IslandShade.isOpen && stage != IslandStage.Expanded

    private fun restHeight(): Int {
        val content = (targetBounds?.bottom ?: 0) + REST_MARGIN_DP * density
        return maxOf(REST_MIN_DP * density, content).roundToInt()
    }

    private fun shrinkToRest() {
        val geo = geometry ?: return
        if (composeView == null || !canRest()) return
        val height = restHeight()
        if (height >= geo.screenHeight) return
        val rect = Rect(0, 0, geo.screenWidth, height)
        if (rect == windowRestRect) return
        windowRestRect = rect
        SharedOverlayWindow.setWindowRect(rect, focusable = false)
    }

    fun onShadeOpenChanged() = growWindow()

    fun setInteractionsDisabled(disabled: Boolean) {
        if (interactionsDisabled == disabled) return
        interactionsDisabled = disabled
        layoutTouchWindow()
    }

    fun setAlwaysGestures(enabled: Boolean) {
        if (alwaysGestures == enabled) return
        alwaysGestures = enabled
        layoutTouchWindow()
    }

    fun onStageChanged(stage: IslandStage) {
        this.stage = stage
        if (stage == IslandStage.Expanded) growWindow() else scheduleShrink()
        layoutTouchWindow()
    }

    fun onTargetBoundsChanged(bounds: IntRect) {
        if (targetBounds == bounds) return
        targetBounds = bounds
        val rest = windowRestRect
        if (rest != null && bounds.bottom + REST_MARGIN_DP * density > rest.height()) growWindow() else scheduleShrink()
        val host = composeView
        host?.removeCallbacks(settleTouchWindow)
        if (host == null || !touchAdded) layoutTouchWindow() else host.postDelayed(settleTouchWindow, TOUCH_SETTLE_MS)
    }

    fun detach() {
        composeView?.removeCallbacks(settleTouchWindow)
        composeView?.removeCallbacks(shrinkWindow)
        if (textInput || windowRestRect != null) SharedOverlayWindow.setWindowRect(null, focusable = false)
        textInput = false
        windowRestRect = null
        touching = false
        removeTouchWindow()
        removeGestureWindow()
        alwaysGestures = false
        SharedOverlayWindow.detach(SharedOverlayWindow.Layer.Island, composeView)
        composeView = null
        drawRect = null
        targetBounds = null
    }

    @Suppress("DEPRECATION")
    private fun baseParams(touchable: Boolean) = WindowManager.LayoutParams(
        1,
        1,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            (if (touchable) WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun currentRect(): Rect? {
        val geo = geometry ?: return null
        if (textInput) {
            val reach = maxWidthPx + 32 * density
            val width = if (geo.anchor == CameraAnchor.Center) reach.roundToInt().coerceAtMost(geo.screenWidth) else (reach * 2).roundToInt()
            val height = if (geo.screenWidth > geo.screenHeight) geo.screenHeight else (geo.screenHeight * 0.6f).roundToInt()
            val left = (geo.centerX - width / 2f).roundToInt()
            return Rect(left, 0, left + width, height)
        }
        val viewport = islandDrawViewport(geo)
        return Rect(viewport.left, viewport.top, viewport.right, viewport.bottom)
    }

    private fun layoutDrawWindow() {
        if (composeView == null) return
        val rect = currentRect() ?: return
        if (rect == drawRect) return
        drawRect = rect
        SharedOverlayWindow.setRect(SharedOverlayWindow.Layer.Island, rect)
        if (textInput) SharedOverlayWindow.setWindowRect(rect, focusable = true, softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING or WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun layoutGestureWindow() {
        val geo = geometry
        if (geo == null || drawRect == null || !alwaysGestures || (stage != IslandStage.Hidden && !gestureTouching) || textInput || interactionsDisabled) {
            removeGestureWindow()
            return
        }
        val lp = gestureParams ?: baseParams(touchable = true).also { gestureParams = it }
        val width = maxOf(geo.cameraSlotWidth + 48 * density, 96 * density).roundToInt()
        val moved = lp.moveTo(
            x = (geo.centerX - width / 2f).roundToInt(),
            y = geo.surfaceTop.roundToInt(),
            width = width,
            height = (geo.compactHeight + 8 * density).roundToInt(),
        )
        if (!moved && gestureAdded && gestureView?.isAttachedToWindow == true) return
        val view = gestureView ?: View(context).also { v ->
            v.setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> gestureTouching = true
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        gestureTouching = false
                        v.post { layoutGestureWindow() }
                    }
                }
                trackTouch(event)
                hiddenTouch?.invoke(event) ?: false
            }
            gestureView = v
        }
        gestureAdded = placeWindow(view, lp, gestureAdded, "gesture")
    }

    private fun removeGestureWindow() {
        if (!gestureAdded) return
        try {
            gestureView?.let { wm.removeViewImmediate(it) }
        } catch (_: Exception) {
        }
        gestureAdded = false
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun layoutTouchWindow() {
        layoutGestureWindow()
        val draw = drawRect
        val bounds = targetBounds
        if (draw == null || bounds == null || stage == IslandStage.Hidden || textInput || interactionsDisabled) {
            removeTouchWindow()
            return
        }
        val lp = touchParams ?: baseParams(touchable = true).also { touchParams = it }
        val moved = lp.moveTo(
            x = draw.left + bounds.left - touchPad,
            y = draw.top + bounds.top - touchPad,
            width = bounds.width + touchPad * 2,
            height = bounds.height + touchPad * 2,
        )
        if (!moved && touchAdded && touchView?.isAttachedToWindow == true) return
        val view = touchView ?: View(context).also { v ->
            v.setOnTouchListener { _, event -> forward(event) }
            touchView = v
        }
        touchAdded = placeWindow(view, lp, touchAdded, "touch")
    }

    private fun forward(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_OUTSIDE) {
            onOutsideTouch?.invoke()
            return false
        }
        val target = composeView ?: return false
        val draw = drawRect ?: return false
        val touch = touchParams ?: return false
        trackTouch(event)
        val copy = MotionEvent.obtain(event)
        copy.offsetLocation((touch.x - draw.left).toFloat(), (touch.y - draw.top).toFloat())
        target.dispatchTouchEvent(copy)
        copy.recycle()
        return true
    }

    private fun trackTouch(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touching = true
                growWindow()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                touching = false
                scheduleShrink()
            }
        }
    }

    private fun WindowManager.LayoutParams.moveTo(x: Int, y: Int, width: Int, height: Int): Boolean {
        if (this.x == x && this.y == y && this.width == width && this.height == height) return false
        this.x = x
        this.y = y
        this.width = width
        this.height = height
        return true
    }

    private fun placeWindow(
        view: View,
        lp: WindowManager.LayoutParams,
        added: Boolean,
        name: String,
    ): Boolean {
        try {
            if (added) wm.updateViewLayout(view, lp) else wm.addView(view, lp)
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to place island $name window, re-adding", e)
        }
        try {
            wm.removeViewImmediate(view)
        } catch (_: Exception) {
        }
        return try {
            wm.addView(view, lp)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to re-add island $name window", e)
            false
        }
    }

    private fun removeTouchWindow() {
        if (!touchAdded) return
        try {
            touchView?.let { wm.removeViewImmediate(it) }
        } catch (_: Exception) {
        }
        touchAdded = false
        touching = false
        scheduleShrink()
    }

    private companion object {
        const val TAG = "IslandWindowHost"
        const val TOUCH_SETTLE_MS = 80L

        // Longer than a collapse, which the smaller window would clip
        const val WINDOW_REST_MS = 2_500L
        const val REST_MIN_DP = 200
        const val REST_MARGIN_DP = 96
    }
}
