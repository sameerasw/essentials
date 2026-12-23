package com.sameerasw.essentials.island.service

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.window.BackEvent
import android.window.OnBackAnimationCallback
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.sameerasw.essentials.island.model.IslandShade
import kotlin.math.roundToInt

class IslandShadeWindow(
    private val context: Context,
    private val wm: WindowManager,
) {
    private var root: FrameLayout? = null
    private var owner: OverlayLifecycleOwner? = null
    private var params: WindowManager.LayoutParams? = null

    fun show(topPx: Int, content: @Composable () -> Unit) {
        if (root != null) {
            setInteractive(true)
            return
        }
        val lifecycle = OverlayLifecycleOwner().also { it.onCreate() }
        val frame = object : FrameLayout(context) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
                if (event.action == KeyEvent.ACTION_UP) IslandShade.close()
                return true
            }
        }.apply {
            setViewTreeLifecycleOwner(lifecycle)
            setViewTreeSavedStateRegistryOwner(lifecycle)
            setViewTreeViewModelStoreOwner(lifecycle)
            com.sameerasw.essentials.utils.ForceInvertUtils.optOut(this)
            addView(ComposeView(context).apply { setContent(content) })
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            (screenHeight() - topPx - bottomInset()).coerceAtLeast(1),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            BASE_FLAGS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            y = topPx
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        try {
            wm.addView(frame, lp)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to add island shade window", e)
            lifecycle.onDestroy()
            IslandShade.close()
            return
        }
        root = frame
        owner = lifecycle
        params = lp
        registerBack(frame)
    }

    fun setInteractive(interactive: Boolean) {
        val view = root ?: return
        val lp = params ?: return
        lp.flags = if (interactive) {
            BASE_FLAGS
        } else {
            BASE_FLAGS or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        runCatching { wm.updateViewLayout(view, lp) }
    }

    fun dismiss() {
        val view = root ?: return
        root = null
        IslandShade.pull = 0f
        params = null
        runCatching { wm.removeViewImmediate(view) }
        owner?.onDestroy()
        owner = null
    }

    fun dismissWhenClosed() {
        root?.post { if (!IslandShade.isOpen) dismiss() }
    }

    private fun registerBack(view: View) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        view.post {
            val dispatcher = view.findOnBackInvokedDispatcher() ?: return@post
            val callback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                predictiveBack()
            } else {
                OnBackInvokedCallback { IslandShade.close() }
            }
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun predictiveBack() = object : OnBackAnimationCallback {
        override fun onBackStarted(backEvent: BackEvent) {
            IslandShade.backGesture = backEvent.progress
        }

        override fun onBackProgressed(backEvent: BackEvent) {
            IslandShade.backGesture = backEvent.progress
        }

        override fun onBackCancelled() {
            IslandShade.backGesture = null
        }

        override fun onBackInvoked() {
            IslandShade.close()
            IslandShade.backGesture = null
        }
    }

    @Suppress("DEPRECATION")
    private fun screenHeight(): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) return wm.maximumWindowMetrics.bounds.height()
        val metrics = android.util.DisplayMetrics()
        wm.defaultDisplay.getRealMetrics(metrics)
        return metrics.heightPixels
    }

    private fun bottomInset(): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return (48 * context.resources.displayMetrics.density).roundToInt()
        val inset = wm.maximumWindowMetrics.windowInsets.getInsets(WindowInsets.Type.navigationBars()).bottom
        return if (inset > GESTURE_NAV_MAX_DP * context.resources.displayMetrics.density) inset else 0
    }

    private companion object {
        const val TAG = "IslandShadeWindow"
        const val GESTURE_NAV_MAX_DP = 32
        @Suppress("DEPRECATION")
        const val BASE_FLAGS = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
    }
}
