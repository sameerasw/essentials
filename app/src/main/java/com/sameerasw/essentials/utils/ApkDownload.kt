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

object ApkDownload {
    private const val POLL_MS = 300L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    val progress = MutableStateFlow<Int?>(null)

    fun start(
        context: Context,
        url: String,
        apkName: String,
    ) {
        if (job?.isActive == true) return
        val appContext = context.applicationContext
        progress.value = 0
        job =
            scope.launch {
                val manager = appContext.getSystemService(DownloadManager::class.java)
                var downloadId: Long? = null
                var isDownloaded = false
                try {
                    AutoBackupManager.backupBeforeUpdate(appContext)
                    File(appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "$apkName.apk").delete()
                    val id =
                        manager.enqueue(
                            DownloadManager
                                .Request(url.toUri())
                                .setDestinationInExternalFilesDir(appContext, Environment.DIRECTORY_DOWNLOADS, "$apkName.apk"),
                        )
                    downloadId = id
                    while (isActive) {
                        delay(POLL_MS)
                        val status =
                            manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                                if (!cursor.moveToFirst()) return@use DownloadManager.STATUS_FAILED
                                val downloaded =
                                    cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                                val total =
                                    cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                                if (total > 0) progress.value = (downloaded * 100 / total).toInt()
                                cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                            }
                        if (status == DownloadManager.STATUS_SUCCESSFUL) {
                            isDownloaded = true
                            AutoUpdaterManager(appContext).installApk(appContext, apkName)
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
