/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: WearOS Companion
 * File: WatchLink.kt
 * Description: Blocks or restores all communication with the watch.
 */

package com.sameerasw.essentials.utils

import android.content.Context
import android.net.Uri
import com.google.android.gms.wearable.PutDataRequest
import com.google.android.gms.wearable.Wearable
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.services.CalendarSyncManager
import com.sameerasw.essentials.services.DeviceInfoSyncManager
import com.sameerasw.essentials.services.WatchNotificationSyncManager

object WatchLink {
    private val syncedPaths = listOf("/device_info", "/calendar_events", WatchControls.DATA_PATH)

    fun isUnlinked(context: Context): Boolean =
        SettingsRepository(context).getBoolean(SettingsRepository.KEY_WATCH_UNLINKED, false)

    fun unlink(context: Context) {
        SettingsRepository(context).putBoolean(SettingsRepository.KEY_WATCH_UNLINKED, true)
        UpdateNotificationHelper.cancelWearUpdateNotification(context)
        WearUpdateManager.available.value = null
        if (!PlayServices.isAvailable(context)) return
        val dataClient = Wearable.getDataClient(context)
        syncedPaths.forEach { path ->
            dataClient.deleteDataItems(Uri.Builder().scheme(PutDataRequest.WEAR_URI_SCHEME).path(path).build())
        }
        val messageClient = Wearable.getMessageClient(context)
        Wearable.getNodeClient(context).connectedNodes.addOnSuccessListener { nodes ->
            nodes.forEach {
                messageClient.sendMessage(it.id, WatchNotificationSyncManager.PATH_WATCH_ACTIVE_NOTIFICATIONS_SYNC, "[]".toByteArray())
            }
        }
    }

    fun link(context: Context) {
        SettingsRepository(context).putBoolean(SettingsRepository.KEY_WATCH_UNLINKED, false)
        syncAll(context)
    }

    fun syncAll(context: Context) {
        DeviceInfoSyncManager.forceSync(context)
        CalendarSyncManager.syncStyles(context)
        CalendarSyncManager.forceSync(context)
        WatchControls.sync(context)
    }
}
