/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Network Utilities
 * File: WeakWifiKeeper.kt
 * Description: Keeps the connected Wi-Fi preferred over mobile data on weak signal by overriding the Wi-Fi connected score.
 */

package com.sameerasw.essentials.utils.network

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.utils.ShellUtils
import java.util.concurrent.ConcurrentHashMap

object WeakWifiKeeper {
    private const val SCORE = 60
    private const val REAPPLY_INTERVAL_MS = 30_000L

    private var appContext: Context? = null
    private var repository: SettingsRepository? = null
    private var callback: ConnectivityManager.NetworkCallback? = null
    private val lastApplied = ConcurrentHashMap<Network, Long>()

    private val prefsListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == SettingsRepository.KEY_STAY_ON_WEAK_WIFI) sync(resetOnDisable = true)
        }

    fun init(context: Context) {
        if (appContext != null) return
        val app = context.applicationContext
        appContext = app
        repository = SettingsRepository(app).also { it.registerOnSharedPreferenceChangeListener(prefsListener) }
        sync(resetOnDisable = false)
    }

    @Synchronized
    private fun sync(resetOnDisable: Boolean) {
        val context = appContext ?: return
        val enabled = repository?.getBoolean(SettingsRepository.KEY_STAY_ON_WEAK_WIFI, false) == true
        if (enabled) start(context) else stop(context, resetOnDisable)
    }

    private fun start(context: Context) {
        if (callback != null) return
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val request =
            NetworkRequest
                .Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
        val networkCallback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(
                    network: Network,
                    capabilities: NetworkCapabilities,
                ) {
                    val now = System.currentTimeMillis()
                    val last = lastApplied[network]
                    if (last != null && now - last < REAPPLY_INTERVAL_MS) return
                    lastApplied[network] = now
                    exec(context, "cmd wifi set-connected-score $SCORE")
                }

                override fun onLost(network: Network) {
                    lastApplied.remove(network)
                }
            }
        try {
            manager.registerNetworkCallback(request, networkCallback)
            callback = networkCallback
        } catch (_: Exception) {
        }
    }

    private fun stop(
        context: Context,
        reset: Boolean,
    ) {
        val active = callback
        if (active != null) {
            try {
                (context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager)
                    ?.unregisterNetworkCallback(active)
            } catch (_: Exception) {
            }
            callback = null
        }
        lastApplied.clear()
        if (reset || active != null) exec(context, "cmd wifi reset-connected-score")
    }

    private fun exec(
        context: Context,
        command: String,
    ) {
        if (!ShellUtils.isAvailable(context) || !ShellUtils.hasPermission(context)) return
        ShellUtils.runCommand(context, command, notifyOnError = false)
    }
}
