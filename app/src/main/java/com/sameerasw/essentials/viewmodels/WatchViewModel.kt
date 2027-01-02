/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: WearOS Smartwatch Sync
 * File: WatchViewModel.kt
 * Description: ViewModel managing Wearable Data API node detection, companion app version checks,
 * and smartwatch remote lock preferences.
 */

package com.sameerasw.essentials.viewmodels

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.wearable.Wearable
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.utils.PlayServices
import com.sameerasw.essentials.utils.WatchLink
import com.sameerasw.essentials.utils.WearUpdateManager
import kotlinx.coroutines.launch

class WatchViewModel : ViewModel() {
    val isWatchDetected = mutableStateOf(false)
    val connectedWatchName = mutableStateOf<String?>(null)
    val remoteLockMode = mutableStateOf(0) // 0: Screen off, 1: Lock

    val watchVersionCode = mutableStateOf(0)
    val isWearUpdateRequired = mutableStateOf(false)
    val isUnlinked = mutableStateOf(false)
    val hasPairedWatch = mutableStateOf(false)

    fun setUnlinked(
        context: Context,
        unlinked: Boolean,
    ) {
        if (unlinked) WatchLink.unlink(context) else WatchLink.link(context)
        isUnlinked.value = unlinked
        if (unlinked) isWearUpdateRequired.value = false
    }

    fun load(repository: SettingsRepository) {
        remoteLockMode.value = repository.getInt(SettingsRepository.KEY_REMOTE_LOCK_MODE, 0)
    }

    fun setRemoteLockMode(
        mode: Int,
        repository: SettingsRepository,
    ) {
        remoteLockMode.value = mode
        repository.putInt(SettingsRepository.KEY_REMOTE_LOCK_MODE, mode)
    }

    fun check(context: Context) {
        val prefs = context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
        val storedVersion = prefs.getInt("watch_version_code", 0)
        watchVersionCode.value = storedVersion
        isUnlinked.value = WatchLink.isUnlinked(context)
        hasPairedWatch.value = WearUpdateManager.loadWatchApp(context).versionName != null
        val appContext = context.applicationContext
        viewModelScope.launch { WearUpdateManager.refresh(appContext) }
        if (!PlayServices.isAvailable(context)) return

        val nodeClient = Wearable.getNodeClient(context)
        nodeClient.connectedNodes
            .addOnSuccessListener { nodes ->
                val detected = nodes.isNotEmpty()
                isWatchDetected.value = detected
                connectedWatchName.value = nodes.firstOrNull()?.displayName
                prefs.edit().putString("watch_node_name", connectedWatchName.value.orEmpty()).apply()

                // Wear app version is lower than required (or not yet reported)
                isWearUpdateRequired.value =
                    detected &&
                    !isUnlinked.value &&
                    storedVersion < com.sameerasw.essentials.BuildConfig.REQUIRED_WEAR_VERSION_CODE

                if (detected && !isUnlinked.value) {
                    val messageClient = Wearable.getMessageClient(context)
                    for (node in nodes) {
                        messageClient.sendMessage(node.id, "/request_watch_status", byteArrayOf())
                    }
                }
            }.addOnFailureListener {
                isWatchDetected.value = false
                connectedWatchName.value = null
                isWearUpdateRequired.value = false
            }
    }

    fun openPlayStoreOnWatch(context: Context) {
        val intent =
            android.content
                .Intent(android.content.Intent.ACTION_VIEW)
                .setData(android.net.Uri.parse("market://details?id=com.sameerasw.essentials"))
                .addCategory(android.content.Intent.CATEGORY_BROWSABLE)

        val remoteActivityHelper =
            androidx.wear.remote.interactions
                .RemoteActivityHelper(context)
        remoteActivityHelper.startRemoteActivity(intent)
    }

    fun openWatchfacePlayStoreOnWatch(context: Context) {
        val intent =
            android.content
                .Intent(android.content.Intent.ACTION_VIEW)
                .setData(android.net.Uri.parse("market://details?id=com.sameerasw.essentials.watchface"))
                .addCategory(android.content.Intent.CATEGORY_BROWSABLE)

        val remoteActivityHelper =
            androidx.wear.remote.interactions
                .RemoteActivityHelper(context)
        remoteActivityHelper.startRemoteActivity(intent)
    }
}
