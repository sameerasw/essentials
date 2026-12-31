package com.sameerasw.essentials.utils

import AutoUpdaterManager
import android.app.DownloadManager
import android.content.Context
import android.os.Environment
import android.util.Log
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.net.URI
import java.util.Locale

object ApkDownload {
    private const val POLL_MS = 300L
    private const val DEFAULT_APK_NAME = "essentials-update"
    private val UNSAFE_NAME_CHARS = Regex("[^A-Za-z0-9._-]")
    private val TRUSTED_HOSTS =
        setOf(
            "github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
            "sameerasw.com",
        )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    val progress = MutableStateFlow<Int?>(null)

    internal fun isSafeDownloadUrl(rawUrl: String): Boolean {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() } ?: return false
        return host in TRUSTED_HOSTS || host.endsWith(".sameerasw.com")
    }

    internal fun sanitizeApkName(rawName: String): String =
        rawName
            .trim()
            .replace(UNSAFE_NAME_CHARS, "_")
            .trimStart('.')
            .ifBlank { DEFAULT_APK_NAME }

    fun start(
        context: Context,
        url: String,
        apkName: String,
    ) {
        if (!isSafeDownloadUrl(url)) {
            Log.w("ApkDownload", "Blocked untrusted download URL")
            return
        }
        if (job?.isActive == true) return
        val appContext = context.applicationContext
        val safeName = sanitizeApkName(apkName)
        progress.value = 0
        job =
            scope.launch {
                val manager = appContext.getSystemService(DownloadManager::class.java)
                var downloadId: Long? = null
                var isDownloaded = false
                try {
                    AutoBackupManager.backupBeforeUpdate(appContext)
                    File(appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "$safeName.apk").delete()
                    val id =
                        manager.enqueue(
                            DownloadManager
                                .Request(url.trim().toUri())
                                .setDestinationInExternalFilesDir(appContext, Environment.DIRECTORY_DOWNLOADS, "$safeName.apk"),
                        )
                    downloadId = id
                    while (isActive) {
                        delay(POLL_MS)
                        val status =
                            manager.query(DownloadManager.Query().setFilterById(id))?.use { cursor ->
                                if (!cursor.moveToFirst()) return@use DownloadManager.STATUS_FAILED
                                val downloaded =
                                    cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                                val total =
                                    cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                                if (total > 0) progress.value = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                            } ?: DownloadManager.STATUS_FAILED
                        if (status == DownloadManager.STATUS_SUCCESSFUL) {
                            isDownloaded = true
                            AutoUpdaterManager(appContext).installApk(appContext, safeName)
                            break
                        }
                        if (status == DownloadManager.STATUS_FAILED) break
                    }
                } catch (e: Exception) {
                    Log.e("ApkDownload", "Download failed", e)
                } finally {
                    if (!isDownloaded) downloadId?.let { manager.remove(it) }
                    if (isActive) progress.value = null
                }
            }
    }

    fun cancel() {
        job?.cancel()
        progress.value = null
    }
}
