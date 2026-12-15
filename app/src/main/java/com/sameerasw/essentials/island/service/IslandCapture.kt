package com.sameerasw.essentials.island.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.Display
import androidx.core.net.toUri
import com.sameerasw.essentials.services.tiles.ScreenOffAccessibilityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

object IslandCapture {
    private const val SETTLE_MS = 400L
    private const val CROP_HEIGHT_DP = 150
    private const val CROP_WIDTH_DP = 420

    fun isSupported(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && ScreenOffAccessibilityService.instance != null

    suspend fun capture(
        context: Context,
        centerFraction: Float = 0.5f,
    ): Uri? {
        val service = ScreenOffAccessibilityService.instance ?: return null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        delay(SETTLE_MS)
        val full = screenshot(service) ?: return null
        return withContext(Dispatchers.IO) {
            val density = context.resources.displayMetrics.density
            val width = minOf(full.width, (CROP_WIDTH_DP * density).toInt())
            val height = minOf(full.height, (CROP_HEIGHT_DP * density).toInt())
            val left = ((full.width * centerFraction).toInt() - width / 2).coerceIn(0, full.width - width)
            val cropped = Bitmap.createBitmap(full, left, 0, width, height)
            val file = File(context.cacheDir, "island_capture.png")
            file.outputStream().use { cropped.compress(Bitmap.CompressFormat.PNG, 100, it) }
            file.toUri()
        }
    }

    private suspend fun screenshot(service: ScreenOffAccessibilityService): Bitmap? =
        suspendCancellableCoroutine { continuation ->
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                continuation.resume(null)
                return@suspendCancellableCoroutine
            }
            service.takeScreenshot(
                Display.DEFAULT_DISPLAY,
                service.mainExecutor,
                object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                        val bitmap =
                            Bitmap
                                .wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)
                                ?.copy(Bitmap.Config.ARGB_8888, false)
                        result.hardwareBuffer.close()
                        continuation.resume(bitmap)
                    }

                    override fun onFailure(errorCode: Int) {
                        continuation.resume(null)
                    }
                },
            )
        }
}
