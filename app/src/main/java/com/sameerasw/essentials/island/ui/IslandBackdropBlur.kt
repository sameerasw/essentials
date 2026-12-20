package com.sameerasw.essentials.island.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.roundToInt

internal object IslandBackdropBlurSupport {
    enum class Status { Available, UnsupportedOs, WindowBlurDisabled, ApiUnavailable }

    val available: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    @Volatile
    var layerWorked: Boolean? = null

    val apiPresent: Boolean by lazy {
        try {
            Class.forName("android.view.ViewRootImpl").getMethod("createBackgroundBlurDrawable")
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun windowBlurEnabled(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            runCatching { context.getSystemService(WindowManager::class.java).isCrossWindowBlurEnabled }.getOrDefault(true)

    fun status(context: Context, windowBlurEnabled: Boolean = windowBlurEnabled(context)): Status = when {
        !available -> Status.UnsupportedOs
        !apiPresent -> Status.ApiUnavailable
        !windowBlurEnabled -> Status.WindowBlurDisabled
        else -> Status.Available
    }
}

private class BackdropBlurView(context: Context) : View(context) {
    private var blur: Drawable? = null
    private var failed = false
    private val setRadius by lazy { blur?.javaClass?.getMethod("setBlurRadius", Int::class.javaPrimitiveType) }
    private val setCorner by lazy { blur?.javaClass?.getMethod("setCornerRadius", Float::class.javaPrimitiveType) }
    private val setCorners by lazy {
        val f = Float::class.javaPrimitiveType
        runCatching { blur?.javaClass?.getMethod("setCornerRadius", f, f, f, f) }.getOrNull()
    }

    init {
        setWillNotDraw(false)
    }

    private fun ensureBlur(): Drawable? {
        if (blur != null || failed) return blur
        blur = try {
            val root = View::class.java.getMethod("getViewRootImpl").invoke(this) ?: return null
            root.javaClass.getMethod("createBackgroundBlurDrawable").invoke(root) as? Drawable
        } catch (_: Throwable) {
            failed = true
            null
        }
        IslandBackdropBlurSupport.layerWorked = blur != null
        return blur
    }

    fun update(frame: IslandVisualFrame, maxRadius: Float) {
        val d = ensureBlur() ?: return
        val b = frame.bounds
        val visible = frame.alpha > 0f && b.width > 0f && b.height > 0f
        try {
            setRadius?.invoke(d, if (visible) maxRadius.roundToInt() else 0)
            val corners = setCorners
            if (corners != null && frame.bottomCornerRadius != frame.cornerRadius) {
                corners.invoke(d, frame.cornerRadius, frame.cornerRadius, frame.bottomCornerRadius, frame.bottomCornerRadius)
            } else {
                setCorner?.invoke(d, frame.cornerRadius)
            }
        } catch (_: Throwable) {
            IslandBackdropBlurSupport.layerWorked = false
            blur = null
            return
        }
        d.alpha = if (visible) 255 else 0
        d.setBounds(b.left.roundToInt(), b.top.roundToInt(), b.right.roundToInt(), b.bottom.roundToInt())
        invalidate()
    }

    override fun onDetachedFromWindow() {
        blur?.let {
            try {
                setRadius?.invoke(it, 0)
            } catch (_: Throwable) {
            }
        }
        blur = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        blur?.draw(canvas)
    }
}

@Composable
internal fun IslandBackdropBlur(
    frame: () -> IslandVisualFrame,
    radiusPx: Float,
    modifier: Modifier = Modifier,
    radiusScale: () -> Float = { 1f },
) {
    if (!IslandBackdropBlurSupport.available) return
    val holder = remember { arrayOfNulls<BackdropBlurView>(1) }
    Box(modifier.drawBehind { holder[0]?.update(frame(), radiusPx * radiusScale()) }) {
        AndroidView(
            factory = { BackdropBlurView(it).also { v -> holder[0] = v } },
            modifier = Modifier.fillMaxSize(),
        )
    }
}
