package com.sameerasw.essentials.utils.backdrop

import android.graphics.Rect
import android.view.SurfaceControl
import android.view.View
import android.view.ViewTreeObserver

private const val SETTLE_MS = 300L

/** Samples behind [area] of a view, ignoring the view's own window. */
class ViewBackdropContrast(
    private val view: View,
    private val area: (Rect) -> Boolean,
    private val onChanged: (Boolean?) -> Unit,
) : View.OnAttachStateChangeListener, ViewTreeObserver.OnPreDrawListener {
    private val bounds = Rect()
    private var session: BackdropLumaSampler.Session? = null
    private var isPending = false
    private val refresh = Runnable { refresh() }

    var isEnabled: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            if (value) start() else stop()
        }

    init {
        view.addOnAttachStateChangeListener(this)
    }

    override fun onViewAttachedToWindow(v: View) {
        if (isEnabled) start()
    }

    override fun onViewDetachedFromWindow(v: View) = stop()

    override fun onPreDraw(): Boolean {
        schedule()
        return true
    }

    private fun start() {
        if (session != null || !view.isAttachedToWindow || !BackdropLumaSampler.isSupported(view.context)) return
        session = BackdropLumaSampler.open(view.context, ::schedule, onChanged)
        view.viewTreeObserver.addOnPreDrawListener(this)
        schedule()
        view.invalidate()
    }

    private fun stop() {
        val current = session ?: return
        session = null
        view.viewTreeObserver.removeOnPreDrawListener(this)
        view.removeCallbacks(refresh)
        isPending = false
        current.close()
        onChanged(null)
    }

    private fun schedule() {
        if (isPending || session == null) return
        isPending = view.postDelayed(refresh, SETTLE_MS)
    }

    private fun refresh() {
        isPending = false
        val current = session ?: return
        bounds.setEmpty()
        val display = view.display
        if (display == null || !view.isShown || !area(bounds) || bounds.isEmpty) {
            current.pause()
            return
        }
        val layer = windowSurface() ?: return
        current.sample(display.displayId, bounds) { layer }
    }

    private fun windowSurface(): SurfaceControl? =
        runCatching {
            val root = View::class.java.getMethod("getViewRootImpl").invoke(view) ?: return null
            (root.javaClass.getMethod("getSurfaceControl").invoke(root) as? SurfaceControl)?.takeIf { it.isValid }
        }.getOrNull()
}
