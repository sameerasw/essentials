package com.sameerasw.essentials.liveupdates

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.IBinder
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.island.data.IslandSettings
import com.sameerasw.island.remote.PayloadValidator
import com.sameerasw.island.remote.ProviderDiscovery
import com.sameerasw.island.remote.ProviderFeed
import com.sameerasw.island.remote.ProviderTrustStore
import com.sameerasw.essentials.utils.DeviceUtils
import com.sameerasw.island.sdk.HostInfo
import com.sameerasw.island.sdk.IIslandHost
import com.sameerasw.island.sdk.IIslandProvider
import com.sameerasw.island.sdk.IslandCodec
import com.sameerasw.island.sdk.IslandSchema
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Listens to an Island provider only while the Island itself isn't attached to it
class ProviderTap(
    private val context: Context,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
    private val packageName: String,
) {
    private var job: Job? = null
    private var connection: ServiceConnection? = null
    private var attached: IIslandProvider? = null

    private val held: Boolean get() = packageName in ProviderFeed.heldByIsland.value

    private val host = object : IIslandHost.Stub() {
        override fun publish(schema: Int, json: String, assets: Bundle?) {
            val decoded = IslandCodec.decode(schema, json, assets) ?: return
            if (connection != null) ProviderFeed.publish(packageName, PayloadValidator.sanitize(decoded))
        }

        override fun snapshot(itemKey: String, bitmap: Bitmap) {}

        override fun request(itemKey: String, type: String, args: Bundle) {}
    }

    fun start() {
        if (job != null) return
        job = scope.launch {
            ProviderFeed.heldByIsland.map { packageName in it }.distinctUntilChanged().collectLatest { taken ->
                // The Island replaces our stub when it attaches, so unbinding without detach is enough
                unbind()
                if (!taken) {
                    delay(TAKEOVER_DELAY_MS)
                    bind()
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        if (!held) {
            try {
                attached?.detach()
            } catch (_: Exception) {
            }
        }
        unbind()
        ProviderFeed.drop(packageName)
    }

    private fun bind() {
        val info = ProviderDiscovery.find(context, packageName) ?: return
        val callback = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, service: IBinder) {
                val self = this
                val stub = IIslandProvider.Stub.asInterface(service)
                scope.launch {
                    val authorized = withContext(Dispatchers.IO) {
                        try {
                            stub.schemaVersion <= IslandSchema.VERSION &&
                                (stub.isHostAuthorized || (stub.grantHost() && stub.isHostAuthorized))
                        } catch (_: Exception) {
                            false
                        }
                    }
                    if (!authorized || connection !== self || held) return@launch
                    try {
                        stub.attach(host, hostInfo().toBundle())
                        attached = stub
                    } catch (_: Exception) {
                    }
                }
            }

            override fun onServiceDisconnected(name: ComponentName) {
                attached = null
            }

            override fun onBindingDied(name: ComponentName) {
                unbind()
                scope.launch {
                    delay(REBIND_DELAY_MS)
                    if (job != null && connection == null && !held) bind()
                }
            }
        }
        if (!ProviderTrustStore(IslandSettings(context)).isVerified(context, packageName)) return
        val intent = Intent(IslandSchema.SERVICE_ACTION).setComponent(info.component)
        val bound = try {
            context.bindService(intent, callback, Context.BIND_AUTO_CREATE)
        } catch (_: SecurityException) {
            false
        }
        if (bound) connection = callback else release(callback)
    }

    private fun unbind() {
        attached = null
        val current = connection ?: return
        connection = null
        release(current)
    }

    private fun release(target: ServiceConnection) {
        try {
            context.unbindService(target)
        } catch (_: IllegalArgumentException) {
        }
    }

    private fun hostInfo(): HostInfo {
        val metrics = context.resources.displayMetrics
        return HostInfo(
            hostPackage = context.packageName,
            accent = Color.WHITE,
            density = metrics.density,
            fontScale = context.resources.configuration.fontScale,
            expandedWidthPx = 0,
            expandedPaddingPx = 0,
            cameraClearancePx = 0,
            outsetPx = 0,
            compactHeightPx = 0,
            cameraSlotWidthPx = 0,
            cornerPx = 0,
            powerSave = DeviceUtils.isPowerSaveMode(context),
            supportsAttachments = false,
        )
    }

    private companion object {
        const val TAKEOVER_DELAY_MS = 300L
        const val REBIND_DELAY_MS = 5_000L
    }
}
