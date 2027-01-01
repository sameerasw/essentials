/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Background Services & Receivers
 * File: DailyWallpaperPending.kt
 * Description: Background service component for DailyWallpaperPending.kt.
 */

package com.sameerasw.essentials.services

import android.app.WallpaperManager
import android.content.Context
import android.os.PowerManager
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.gson.Gson
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.data.repository.WallpaperRepository
import com.sameerasw.essentials.domain.model.WallpaperInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

object DailyWallpaperPending {
    private const val TAG = "DailyWallpaperPending"
    private const val WORK_NAME = "daily_wallpaper_pending_work"
    private const val FILE_PREFIX = "daily_wallpaper_pending_"
    private val mutex = Mutex()

    fun get(settingsRepository: SettingsRepository): WallpaperInfo? {
        val json = settingsRepository.getString(SettingsRepository.KEY_DAILY_WALLPAPER_PENDING)
        if (json.isNullOrEmpty()) return null
        return runCatching { Gson().fromJson(json, WallpaperInfo::class.java) }.getOrNull()
    }

    suspend fun stage(
        context: Context,
        info: WallpaperInfo,
    ) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val settingsRepository = SettingsRepository(context)
            settingsRepository.putString(
                SettingsRepository.KEY_DAILY_WALLPAPER_PENDING,
                Gson().toJson(info),
            )
            scheduleFallback(context)
            if (!DailyWallpaperWorker.isDailyLiveSourceActive(context, settingsRepository)) {
                download(context, info)
            }
            applyLocked(context, settingsRepository, allowDownload = true)
        }
    }

    suspend fun applyIfScreenOff(
        context: Context,
        allowDownload: Boolean,
    ) = withContext(Dispatchers.IO) {
        mutex.withLock {
            applyLocked(context, SettingsRepository(context), allowDownload)
        }
    }

    fun commit(
        context: Context,
        settingsRepository: SettingsRepository,
        info: WallpaperInfo,
    ) {
        settingsRepository.putString(SettingsRepository.KEY_DAILY_WALLPAPER_LAST_ID, info.id)
        settingsRepository.putString(SettingsRepository.KEY_DAILY_WALLPAPER_LAST_URL, info.url)
        settingsRepository.putString(SettingsRepository.KEY_DAILY_WALLPAPER_LAST_URL_MOBILE, info.urlMobile)
        settingsRepository.putString(SettingsRepository.KEY_DAILY_WALLPAPER_AUTHOR_NAME, info.authorName)
        settingsRepository.putString(SettingsRepository.KEY_DAILY_WALLPAPER_AUTHOR_LINK, info.authorLink)
        settingsRepository.putString(SettingsRepository.KEY_DAILY_WALLPAPER_PHOTO_LINK, info.photoLink)
        settingsRepository.putString(SettingsRepository.KEY_DAILY_WALLPAPER_UPDATED_AT, info.updatedAt)
        clear(context, settingsRepository)
    }

    fun clear(
        context: Context,
        settingsRepository: SettingsRepository = SettingsRepository(context),
    ) {
        if (get(settingsRepository) == null) return
        settingsRepository.remove(SettingsRepository.KEY_DAILY_WALLPAPER_PENDING)
        context.filesDir
            .listFiles { file -> file.name.startsWith(FILE_PREFIX) }
            ?.forEach { it.delete() }
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    private suspend fun applyLocked(
        context: Context,
        settingsRepository: SettingsRepository,
        allowDownload: Boolean,
    ) {
        val info = get(settingsRepository) ?: return
        if (isDisplayOn(context)) return

        if (DailyWallpaperWorker.isDailyLiveSourceActive(context, settingsRepository)) {
            commit(context, settingsRepository, info)
            return
        }

        var flags = 0
        if (settingsRepository.getDailyWallpaperApplyHome()) flags = flags or WallpaperManager.FLAG_SYSTEM
        if (settingsRepository.getDailyWallpaperApplyLock()) flags = flags or WallpaperManager.FLAG_LOCK
        val isEnabled =
            settingsRepository.getBoolean(SettingsRepository.KEY_DAILY_WALLPAPER_AUTO_UPDATE, false)
        if (!isEnabled || flags == 0) {
            clear(context, settingsRepository)
            return
        }

        val file = fileFor(context, info)
        if (!file.exists() && !(allowDownload && download(context, info))) return

        val applied =
            WallpaperRepository().applyWallpaperFile(context, file, flags) { !isDisplayOn(context) }
        if (applied) {
            Log.d(TAG, "Applied pending wallpaper: ${info.id}")
            commit(context, settingsRepository, info)
        }
    }

    private suspend fun download(
        context: Context,
        info: WallpaperInfo,
    ): Boolean {
        val target = fileFor(context, info)
        if (target.exists()) return true
        context.filesDir
            .listFiles { file -> file.name.startsWith(FILE_PREFIX) }
            ?.forEach { it.delete() }
        val partial = File(context.filesDir, "${target.name}.part")
        return WallpaperRepository().downloadToFile(info.urlMobile, partial) && partial.renameTo(target)
    }

    private fun fileFor(
        context: Context,
        info: WallpaperInfo,
    ): File = File(context.filesDir, "$FILE_PREFIX${info.id.replace(Regex("[^A-Za-z0-9_-]"), "_")}.jpg")

    private fun isDisplayOn(context: Context): Boolean = context.getSystemService(PowerManager::class.java).isInteractive

    fun scheduleFallback(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<DailyWallpaperPendingWorker>(15, TimeUnit.MINUTES)
                .setInitialDelay(15, TimeUnit.MINUTES)
                .build(),
        )
    }
}

class DailyWallpaperPendingWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        DailyWallpaperPending.applyIfScreenOff(applicationContext, allowDownload = true)
        return Result.success()
    }
}
