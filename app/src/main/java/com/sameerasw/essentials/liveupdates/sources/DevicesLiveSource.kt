package com.sameerasw.essentials.liveupdates.sources

import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.liveupdates.LiveUpdate
import com.sameerasw.essentials.liveupdates.LiveUpdateProgress
import com.sameerasw.essentials.liveupdates.LiveUpdateSource
import com.sameerasw.essentials.liveupdates.LiveUpdatesNotifier
import com.sameerasw.essentials.liveupdates.LiveUpdatesPlugins
import com.sameerasw.essentials.utils.AppIconUtil
import com.sameerasw.essentials.utils.BluetoothDeviceIcons
import com.sameerasw.essentials.utils.BluetoothDeviceOrder
import com.sameerasw.essentials.utils.PermissionUtils

class DevicesLiveSource : LiveUpdateSource(LiveUpdatesPlugins.DEVICES) {
    private class Device(val address: String, val name: String, val iconRes: Int, val level: Int)

    private class DeviceEvent(val device: Device, val connected: Boolean)

    private var event: DeviceEvent? = null
    private var battery: Device? = null
    private var registered = false
    private val pendingConnects = mutableMapOf<String, Runnable>()
    private val pendingDisconnects = mutableMapOf<String, Runnable>()
    private val announced = mutableSetOf<String>()

    private val clearEvent = Runnable {
        event = null
        render()
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            val device = intent?.deviceExtra() ?: return
            val h = host ?: return
            h.handler.postDelayed({ refreshBattery() }, BATTERY_SETTLE_MS)
            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    val flapped = pendingDisconnects.remove(device.address)
                    if (flapped != null) {
                        h.handler.removeCallbacks(flapped)
                        return
                    }
                    pendingConnects.remove(device.address)?.let { h.handler.removeCallbacks(it) }
                    val confirm = Runnable {
                        pendingConnects.remove(device.address)
                        if (isConnected(device)) {
                            announced += device.address
                            announce(device, connected = true)
                        }
                    }
                    pendingConnects[device.address] = confirm
                    h.handler.postDelayed(confirm, CONNECT_SETTLE_MS)
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val unconfirmed = pendingConnects.remove(device.address)
                    if (unconfirmed != null) {
                        h.handler.removeCallbacks(unconfirmed)
                        return
                    }
                    pendingDisconnects.remove(device.address)?.let { h.handler.removeCallbacks(it) }
                    val confirm = Runnable {
                        pendingDisconnects.remove(device.address)
                        if (announced.remove(device.address)) announce(device, connected = false)
                    }
                    pendingDisconnects[device.address] = confirm
                    h.handler.postDelayed(confirm, DISCONNECT_SETTLE_MS)
                }
                ACTION_BATTERY_LEVEL_CHANGED -> {
                    val current = event ?: return
                    val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                    if (current.device.address != device.address || !current.connected || level < 0) return
                    event = DeviceEvent(Device(current.device.address, current.device.name, current.device.iconRes, level), true)
                    render()
                }
            }
        }
    }

    override fun onStart() {
        try {
            context.registerReceiver(
                receiver,
                IntentFilter().apply {
                    addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                    addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                    addAction(ACTION_BATTERY_LEVEL_CHANGED)
                },
            )
            registered = true
        } catch (_: Exception) {
        }
        bonded().filter { isConnected(it) }.forEach { announced += it.address }
    }

    override fun onStop() {
        val handler = host?.handler
        handler?.removeCallbacks(clearEvent)
        (pendingConnects.values + pendingDisconnects.values).forEach { handler?.removeCallbacks(it) }
        pendingConnects.clear()
        pendingDisconnects.clear()
        announced.clear()
        event = null
        battery = null
        if (registered) {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
            registered = false
        }
    }

    override fun refresh() = refreshBattery()

    private fun refreshBattery() {
        if (host == null) return
        battery = if (settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_DEVICES_BATTERY, false)) {
            val devices = bonded().associateBy { it.address }
            val onlyLow = settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_DEVICES_ONLY_LOW, false)
            val keepFastPair = settings.isBatteryKeepFastPairEnabled()
            BluetoothDeviceOrder.visibleAddresses(context, devices.keys.toList()).firstNotNullOfOrNull { address ->
                val device = devices[address] ?: return@firstNotNullOfOrNull null
                if (!keepFastPair && !isConnected(device)) return@firstNotNullOfOrNull null
                val level = batteryOf(device).takeIf { it >= 0 } ?: return@firstNotNullOfOrNull null
                if (onlyLow && level > settings.getLiveUpdatesBatteryLowLevel()) return@firstNotNullOfOrNull null
                deviceOf(device, level)
            }
        } else {
            null
        }
        render()
    }

    private fun announce(device: BluetoothDevice, connected: Boolean) {
        val h = host ?: return
        if (isComputer(device)) return
        val visible = BluetoothDeviceOrder.visibleAddresses(context, bonded().map { it.address })
        if (device.address !in visible) return
        event = DeviceEvent(deviceOf(device, if (connected) batteryOf(device) else -1), connected)
        h.handler.removeCallbacks(clearEvent)
        h.handler.postDelayed(clearEvent, settings.getLiveUpdatesTemporarySeconds() * 1000L)
        render()
    }

    private fun render() {
        if (host == null) return
        val current = event
        val kept = battery
        val update = when {
            current != null -> build(
                current.device,
                context.getString(if (current.connected) R.string.island_devices_connected else R.string.island_devices_disconnected),
            )
            kept != null -> build(kept, context.getString(R.string.island_devices_battery_title))
            else -> null
        }
        publish(update)
    }

    private fun build(device: Device, text: String): LiveUpdate {
        val level = device.level.takeIf { it >= 0 }
        return LiveUpdate(
            sourceId = id,
            iconRes = device.iconRes,
            title = device.name,
            chipText = level?.let { "$it%" },
            text = text,
            progress = level?.let { LiveUpdateProgress(it, 100) },
            contentIntent = LiveUpdatesNotifier.activityIntent(
                context,
                REQUEST_CODE,
                AppIconUtil.mainIntent(context).putExtra("feature", "Batteries"),
            ),
        )
    }

    @SuppressLint("MissingPermission")
    private fun bonded(): List<BluetoothDevice> {
        if (!PermissionUtils.hasBluetoothPermission(context)) return emptyList()
        return try {
            context.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices?.toList()
        } catch (_: SecurityException) {
            null
        }.orEmpty()
    }

    @SuppressLint("MissingPermission")
    private fun deviceOf(device: BluetoothDevice, level: Int): Device {
        val name = try {
            device.alias ?: device.name
        } catch (_: SecurityException) {
            null
        } ?: context.getString(R.string.island_devices_unknown)
        return Device(device.address, name, BluetoothDeviceIcons.resolve(context, device.address, name), level)
    }

    private fun isConnected(device: BluetoothDevice): Boolean = try {
        device.javaClass.getMethod("isConnected").invoke(device) as Boolean
    } catch (_: Exception) {
        true
    }

    private fun batteryOf(device: BluetoothDevice): Int = try {
        device.javaClass.getMethod("getBatteryLevel").invoke(device) as Int
    } catch (_: Exception) {
        -1
    }

    @SuppressLint("MissingPermission")
    private fun isComputer(device: BluetoothDevice): Boolean = try {
        device.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.COMPUTER
    } catch (_: SecurityException) {
        false
    }

    @Suppress("DEPRECATION")
    private fun Intent.deviceExtra(): BluetoothDevice? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }

    private companion object {
        const val REQUEST_CODE = 7500
        const val BATTERY_SETTLE_MS = 1500L
        const val CONNECT_SETTLE_MS = 3000L
        const val DISCONNECT_SETTLE_MS = 2000L
        const val ACTION_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
    }
}
