/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Utilities
 * File: AnimatedWallpaper.kt
 * Description: GIF and animated WebP support for the video live wallpaper.
 */

package com.sameerasw.essentials.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Animatable2
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.SurfaceHolder
import androidx.annotation.RequiresApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

object AnimatedWallpaper {
    private val IMAGE_TYPES = setOf("image/gif", "image/webp")
    private const val THUMBNAIL_SIZE = 480

    private fun typeOf(context: Context, uri: Uri): String? = runCatching { context.contentResolver.getType(uri) }.getOrNull()

    fun isImage(context: Context, value: String): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            value.startsWith("content://") &&
            typeOf(context, Uri.parse(value)) in IMAGE_TYPES

    // Anything picked that doesn't move is used by the still image wallpaper instead
    fun isStill(context: Context, uri: Uri): Boolean {
        val type = typeOf(context, uri) ?: return false
        if (!type.startsWith("image/")) return false
        if (type !in IMAGE_TYPES || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return true
        return runCatching {
            ImageDecoder.decodeDrawable(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val largest = max(info.size.width, info.size.height)
                if (largest > THUMBNAIL_SIZE) decoder.setTargetSampleSize(largest / THUMBNAIL_SIZE + 1)
            } !is AnimatedImageDrawable
        }.getOrDefault(true)
    }

    fun thumbnail(context: Context, value: String): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return runCatching {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, Uri.parse(value))) { decoder, info, _ ->
                val largest = max(info.size.width, info.size.height)
                if (largest > THUMBNAIL_SIZE) {
                    val scale = THUMBNAIL_SIZE.toFloat() / largest
                    decoder.setTargetSize(
                        (info.size.width * scale).roundToInt().coerceAtLeast(1),
                        (info.size.height * scale).roundToInt().coerceAtLeast(1),
                    )
                }
            }
        }.getOrNull()
    }
}

// Mirrors the video player: plays once, pauses, and rewinds. All calls are on the main thread.
@RequiresApi(Build.VERSION_CODES.P)
class AnimatedWallpaperPlayer(
    private val context: Context,
    private val scope: CoroutineScope,
    private val uri: Uri,
    private val holder: SurfaceHolder,
    private val isVisible: () -> Boolean,
) : Drawable.Callback {
    private val handler = Handler(Looper.getMainLooper())
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private var drawable: Drawable? = null
    private var frame: Bitmap? = null
    private var frameCanvas: Canvas? = null
    private var loadJob: Job? = null
    private var playing = false
    private var finished = false

    var loop = false
        set(value) {
            field = value
            (drawable as? AnimatedImageDrawable)?.repeatCount = if (value) AnimatedImageDrawable.REPEAT_INFINITE else 0
        }

    fun play() {
        playing = true
        if (!finished) (drawable as? AnimatedImageDrawable)?.start()
        draw()
    }

    fun pause() {
        playing = false
        (drawable as? AnimatedImageDrawable)?.stop()
    }

    // AnimatedImageDrawable can't seek, so going back to the first frame means decoding again
    fun rewind() {
        pause()
        load()
    }

    fun load() {
        loadJob?.cancel()
        loadJob =
            scope.launch {
                val frameBounds = holder.surfaceFrame
                val width = frameBounds.width()
                val height = frameBounds.height()
                val next = withContext(Dispatchers.IO) { decode(width, height) } ?: return@launch
                show(next)
            }
    }

    private fun decode(width: Int, height: Int): Drawable? =
        runCatching {
            ImageDecoder.decodeDrawable(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                if (width <= 0 || height <= 0) return@decodeDrawable
                val scale = max(width.toFloat() / info.size.width, height.toFloat() / info.size.height)
                if (scale < 1f) {
                    decoder.setTargetSize(
                        (info.size.width * scale).roundToInt().coerceAtLeast(1),
                        (info.size.height * scale).roundToInt().coerceAtLeast(1),
                    )
                }
            }
        }.getOrNull()

    private fun show(next: Drawable) {
        clear()
        val bitmap = Bitmap.createBitmap(next.intrinsicWidth.coerceAtLeast(1), next.intrinsicHeight.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        frame = bitmap
        frameCanvas = Canvas(bitmap)
        drawable = next
        finished = false
        next.setBounds(0, 0, bitmap.width, bitmap.height)
        next.callback = this
        if (next is AnimatedImageDrawable) {
            next.repeatCount = if (loop) AnimatedImageDrawable.REPEAT_INFINITE else 0
            next.registerAnimationCallback(
                object : Animatable2.AnimationCallback() {
                    override fun onAnimationEnd(ended: Drawable?) {
                        if (ended === drawable && playing) finished = true
                    }
                },
            )
            if (playing) next.start()
        }
        draw()
    }

    fun draw() {
        val source = drawable ?: return
        val bitmap = frame ?: return
        val offscreen = frameCanvas ?: return
        if (!isVisible()) return
        bitmap.eraseColor(Color.BLACK)
        source.draw(offscreen)
        val canvas = runCatching { holder.lockHardwareCanvas() }.getOrNull() ?: return
        try {
            val scale = max(canvas.width.toFloat() / bitmap.width, canvas.height.toFloat() / bitmap.height)
            val drawnWidth = bitmap.width * scale
            val drawnHeight = bitmap.height * scale
            val left = (canvas.width - drawnWidth) / 2f
            val top = (canvas.height - drawnHeight) / 2f
            canvas.drawBitmap(bitmap, null, RectF(left, top, left + drawnWidth, top + drawnHeight), paint)
        } finally {
            holder.unlockCanvasAndPost(canvas)
        }
    }

    private fun clear() {
        (drawable as? AnimatedImageDrawable)?.stop()
        drawable?.callback = null
        drawable = null
        handler.removeCallbacksAndMessages(null)
        frame = null
        frameCanvas = null
    }

    fun release() {
        loadJob?.cancel()
        playing = false
        clear()
    }

    override fun invalidateDrawable(who: Drawable) = draw()

    override fun scheduleDrawable(who: Drawable, what: Runnable, `when`: Long) {
        handler.postAtTime(what, `when`)
    }

    override fun unscheduleDrawable(who: Drawable, what: Runnable) {
        handler.removeCallbacks(what)
    }
}
