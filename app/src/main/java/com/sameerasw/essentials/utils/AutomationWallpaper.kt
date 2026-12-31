/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Utilities - General
 * File: AutomationWallpaper.kt
 * Description: Keeps a private copy of a picked image and applies it as wallpaper for automations.
 */

package com.sameerasw.essentials.utils

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Log
import com.sameerasw.essentials.domain.diy.Action
import java.io.File
import java.util.UUID

object AutomationWallpaper {
    private const val TAG = "AutomationWallpaper"
    private const val DIRECTORY = "automation_wallpapers"
    private const val MAX_SIDE = 4096

    fun import(
        context: Context,
        uri: Uri,
    ): String? {
        val directory = File(context.filesDir, DIRECTORY)
        val target = File(directory, "${UUID.randomUUID()}.png")
        return try {
            directory.mkdirs()
            val bitmap = decode(context, uri) ?: return null
            val written = target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (written) target.absolutePath else null.also { target.delete() }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to import image", e)
            target.delete()
            null
        }
    }

    fun apply(
        context: Context,
        path: String,
        target: Action.WallpaperTarget,
    ): Boolean =
        try {
            val file = File(path)
            val manager = WallpaperManager.getInstance(context)
            if (!file.isFile || !manager.isWallpaperSupported || !manager.isSetWallpaperAllowed) {
                Log.w(TAG, "Wallpaper skipped, missing image or not allowed")
                false
            } else {
                val flags =
                    when (target) {
                        Action.WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                        Action.WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                        Action.WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                    }
                file.inputStream().use { manager.setStream(it, null, true, flags) } != 0
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to set wallpaper", e)
            false
        }

    private fun decode(
        context: Context,
        uri: Uri,
    ): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > MAX_SIDE) {
                    val scale = MAX_SIDE.toFloat() / longest
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1),
                    )
                }
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }
}
