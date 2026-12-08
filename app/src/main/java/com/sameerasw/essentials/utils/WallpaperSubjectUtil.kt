package com.sameerasw.essentials.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.RectF
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenter
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

object WallpaperSubjectUtil {
    const val MAX_CLOCK_COVERAGE = 0.6f

    private const val CACHE_DIR = "live_wallpaper_subject"
    private const val CACHE_LIMIT = 12
    private const val KEY_SAMPLE_SIZE = 32
    private const val COVERAGE_COLUMNS = 32
    private const val COVERAGE_ROWS = 12

    fun isSupported(context: Context): Boolean =
        try {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
        } catch (_: Exception) {
            false
        }

    suspend fun installModel(context: Context): Boolean {
        if (!isSupported(context)) return false
        return try {
            val segmenter = createSegmenter()
            try {
                install(context, segmenter)
            } finally {
                segmenter.close()
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun foreground(
        context: Context,
        source: Bitmap,
    ): Bitmap? =
        withContext(Dispatchers.IO) {
            if (!isSupported(context)) return@withContext null
            val dir = File(context.filesDir, CACHE_DIR).apply { mkdirs() }
            val cacheFile = File(dir, "${cacheKey(source)}.png")
            if (cacheFile.exists()) {
                cacheFile.setLastModified(System.currentTimeMillis())
                return@withContext if (cacheFile.length() == 0L) null else BitmapFactory.decodeFile(cacheFile.absolutePath)
            }
            if (!installModel(context)) return@withContext null

            val segmented = segment(source) ?: return@withContext null
            val subject = segmented.bitmap
            try {
                if (subject == null) {
                    cacheFile.createNewFile()
                } else {
                    val temp = File(dir, "${cacheFile.name}.tmp")
                    FileOutputStream(temp).use { subject.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    temp.renameTo(cacheFile)
                }
                dir.listFiles()
                    ?.sortedByDescending { it.lastModified() }
                    ?.drop(CACHE_LIMIT)
                    ?.forEach { it.delete() }
            } catch (_: Exception) {
            }
            subject
        }

    fun coverage(
        subject: Bitmap,
        bounds: RectF,
        imageToScreen: Matrix,
    ): Float {
        val screenToImage = Matrix()
        if (bounds.isEmpty || !imageToScreen.invert(screenToImage)) return 0f
        val area = RectF(bounds).also { screenToImage.mapRect(it) }
        var covered = 0
        for (column in 0 until COVERAGE_COLUMNS) {
            for (row in 0 until COVERAGE_ROWS) {
                val x = (area.left + area.width() * (column + 0.5f) / COVERAGE_COLUMNS).toInt()
                val y = (area.top + area.height() * (row + 0.5f) / COVERAGE_ROWS).toInt()
                if (x in 0 until subject.width && y in 0 until subject.height && Color.alpha(subject.getPixel(x, y)) > 127) {
                    covered++
                }
            }
        }
        return covered.toFloat() / (COVERAGE_COLUMNS * COVERAGE_ROWS)
    }

    private fun createSegmenter(): SubjectSegmenter =
        SubjectSegmentation.getClient(SubjectSegmenterOptions.Builder().enableForegroundBitmap().build())

    private suspend fun install(
        context: Context,
        segmenter: SubjectSegmenter,
    ): Boolean =
        suspendCancellableCoroutine { continuation ->
            val client = ModuleInstall.getClient(context)

            fun finish(result: Boolean) {
                if (continuation.isActive) continuation.resume(result)
            }

            val listener =
                object : InstallStatusListener {
                    override fun onInstallStatusUpdated(update: ModuleInstallStatusUpdate) {
                        when (update.installState) {
                            ModuleInstallStatusUpdate.InstallState.STATE_COMPLETED -> finish(true)
                            ModuleInstallStatusUpdate.InstallState.STATE_FAILED,
                            ModuleInstallStatusUpdate.InstallState.STATE_CANCELED,
                            -> finish(false)
                            else -> return
                        }
                        client.unregisterListener(this)
                    }
                }
            continuation.invokeOnCancellation { client.unregisterListener(listener) }
            client
                .installModules(ModuleInstallRequest.newBuilder().addApi(segmenter).setListener(listener).build())
                .addOnSuccessListener { if (it.areModulesAlreadyInstalled()) finish(true) }
                .addOnFailureListener { finish(false) }
        }

    private class Segmented(
        val bitmap: Bitmap?,
    )

    private suspend fun segment(source: Bitmap): Segmented? =
        try {
            val segmenter = createSegmenter()
            suspendCancellableCoroutine { continuation ->
                segmenter
                    .process(InputImage.fromBitmap(source, 0))
                    .addOnSuccessListener { if (continuation.isActive) continuation.resume(Segmented(it.foregroundBitmap)) }
                    .addOnFailureListener { if (continuation.isActive) continuation.resume(null) }
                    .addOnCompleteListener { segmenter.close() }
            }
        } catch (_: Exception) {
            null
        }

    private fun cacheKey(source: Bitmap): String {
        val sample = Bitmap.createScaledBitmap(source, KEY_SAMPLE_SIZE, KEY_SAMPLE_SIZE, true)
        val pixels = IntArray(KEY_SAMPLE_SIZE * KEY_SAMPLE_SIZE)
        sample.getPixels(pixels, 0, KEY_SAMPLE_SIZE, 0, 0, KEY_SAMPLE_SIZE, KEY_SAMPLE_SIZE)
        if (sample !== source) sample.recycle()
        return "${source.width}x${source.height}_${pixels.contentHashCode()}"
    }
}
