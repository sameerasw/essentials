package com.sameerasw.essentials.liveupdates.sources

import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.plugins.starlink.StarlinkClient
import com.sameerasw.essentials.island.plugins.starlink.StarlinkSpeedFormat
import com.sameerasw.essentials.island.plugins.starlink.StarlinkState
import com.sameerasw.essentials.island.plugins.starlink.StarlinkStatus
import com.sameerasw.essentials.liveupdates.LiveUpdate
import com.sameerasw.essentials.liveupdates.LiveUpdateSource
import com.sameerasw.essentials.liveupdates.LiveUpdatesNotifier
import com.sameerasw.essentials.liveupdates.LiveUpdatesPlugins
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

class StarlinkLiveSource : LiveUpdateSource(LiveUpdatesPlugins.STARLINK) {
    private var status: StarlinkStatus? = null
    private var misses = 0
    private var failures = 0
    private var pollJob: Job? = null
    private val wake = Channel<Unit>(Channel.CONFLATED)

    @Volatile
    private var wifi: Network? = null
    private var wifiCallback: ConnectivityManager.NetworkCallback? = null

    override fun onStart() {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                wifi = network
                failures = 0
                wake.trySend(Unit)
            }

            override fun onLost(network: Network) {
                if (wifi == network) wifi = null
                wake.trySend(Unit)
            }
        }
        try {
            context.getSystemService(ConnectivityManager::class.java)
                ?.registerNetworkCallback(NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), callback)
            wifiCallback = callback
        } catch (_: Exception) {
        }
        pollJob = host?.scope?.launch { poll() }
    }

    override fun onStop() {
        pollJob?.cancel()
        pollJob = null
        wifiCallback?.let {
            try {
                context.getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(it)
            } catch (_: Exception) {
            }
        }
        wifiCallback = null
        wifi = null
        status = null
        misses = 0
        failures = 0
    }

    override fun refresh() {
        render()
        wake.trySend(Unit)
    }

    override fun onVisibilityChanged(visible: Boolean) {
        if (visible) failures = 0
        wake.trySend(Unit)
    }

    private suspend fun poll() {
        while (true) {
            val h = host ?: return
            val network = wifi
            if (network == null || !h.isVisible()) {
                if (network == null && status != null) {
                    status = null
                    render()
                }
                wake.receive()
                continue
            }
            val fetched = withContext(Dispatchers.IO) { StarlinkClient.fetchStatus(connect = { network.openConnection(it) }) }
            if (host == null) return
            when {
                fetched != null -> {
                    status = fetched
                    misses = 0
                    failures = 0
                }
                status != null -> if (++misses >= MISSES_BEFORE_HIDE) {
                    status = null
                    misses = 0
                }
                else -> failures++
            }
            render()
            val interval = if (status != null) LIVE_POLL_MS else ABSENT_POLL_MS[failures.coerceIn(0, ABSENT_POLL_MS.lastIndex)]
            withTimeoutOrNull(interval) { wake.receive() }
        }
    }

    private fun render() {
        val current = status
        if (host == null || current == null) {
            publish(null)
            return
        }
        val connected = current.state != StarlinkState.Searching && current.state != StarlinkState.Booting
        // Same condition that turns the Island's Starlink icon red
        if (connected && !current.degraded && settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_STARLINK_ONLY_OFFLINE, false)) {
            publish(null)
            return
        }
        val stateLabel = context.getString(
            when {
                current.state == StarlinkState.Searching -> R.string.island_starlink_searching
                current.state == StarlinkState.Booting -> R.string.island_starlink_booting
                current.currentlyObstructed -> R.string.island_starlink_obstructed
                else -> R.string.island_devices_connected
            },
        )
        val down = current.downlinkBps?.let { StarlinkSpeedFormat.compact(it) }
        val up = current.uplinkBps?.let { StarlinkSpeedFormat.compact(it) }
        val chip = when {
            !connected -> stateLabel
            settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_STARLINK_SPEED, true) -> speedChip(current)
            else -> null
        }
        val details = listOfNotNull(
            stateLabel,
            current.pingMs?.let { "${it.roundToInt()} ms" },
            down?.let { "↓ ${it.text} ${it.unit.label}" },
            up?.let { "↑ ${it.text} ${it.unit.label}" },
        )
        publish(
            LiveUpdate(
                sourceId = id,
                iconRes = R.drawable.ic_starlink_24,
                title = context.getString(R.string.island_show_starlink_title),
                chipText = chip,
                text = details.joinToString(" · "),
                contentIntent = context.packageManager.getLaunchIntentForPackage(STARLINK_APP)?.let {
                    LiveUpdatesNotifier.activityIntent(context, REQUEST_CODE, Intent(it))
                },
            ),
        )
    }

    private fun speedChip(status: StarlinkStatus): String? {
        val down = status.downlinkBps
        val up = status.uplinkBps
        // Both directions only fit without units, so they are always in mbps
        if (settings.getLiveUpdatesStarlinkSpeedMode() == SettingsRepository.LIVE_UPDATES_STARLINK_SPEED_BOTH) {
            return StarlinkSpeedFormat.forMode(StarlinkSpeedFormat.MODE_COMBINED, down, up, fixedMbps = true)?.text
        }
        if (down == null && up == null) return null
        val hideUnit = settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_STARLINK_HIDE_UNIT, false)
        val total = StarlinkSpeedFormat.compact((down ?: 0f) + (up ?: 0f), fixedMbps = hideUnit)
        return if (hideUnit) total.text else "${total.text}${total.unit.label}"
    }

    private companion object {
        const val REQUEST_CODE = 7600
        const val STARLINK_APP = "com.starlink.mobile"
        const val LIVE_POLL_MS = 10_000L
        const val MISSES_BEFORE_HIDE = 3
        val ABSENT_POLL_MS = longArrayOf(15_000L, 30_000L, 60_000L, 120_000L, 300_000L)
    }
}
