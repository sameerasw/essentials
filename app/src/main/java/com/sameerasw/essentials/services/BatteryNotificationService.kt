/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Background Services & Receivers
 * File: BatteryNotificationService.kt
 * Description: Background service component for BatteryNotificationService.kt.
 */

package com.sameerasw.essentials.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.google.gson.Gson
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.ui.activities.BatteryDetailsActivity
import com.sameerasw.essentials.utils.BatteryRingDrawer
import com.sameerasw.essentials.utils.BluetoothBatteryUtils
import com.sameerasw.essentials.utils.BluetoothDeviceIcons
import com.sameerasw.essentials.utils.BluetoothDeviceOrder

class BatteryNotificationService : Service() {
    private lateinit var settingsRepository: SettingsRepository
    private val NOTIF_ID = 8822
    private val CHANNEL_ID = "battery_notification_channel"

    private val preferenceChangeListener =
        object : SharedPreferences.OnSharedPreferenceChangeListener {
            override fun onSharedPreferenceChanged(
                sharedPreferences: SharedPreferences?,
                key: String?,
            ) {
                if (key == SettingsRepository.KEY_AIRSYNC_MAC_CONNECTED ||
                    key == SettingsRepository.KEY_MAC_BATTERY_LEVEL ||
                    key == SettingsRepository.KEY_MAC_BATTERY_IS_CHARGING ||
                    key == SettingsRepository.KEY_BLUETOOTH_DEVICES_BATTERY ||
                    key == SettingsRepository.KEY_SHOW_BLUETOOTH_DEVICES
                ) {
                    updateNotification()
                }
            }
        }

    private var isForegroundFailed = false

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        createNotificationChannel()
        settingsRepository.registerOnSharedPreferenceChangeListener(preferenceChangeListener)

        if (!safeStartForeground(buildBaseNotification(getString(R.string.feat_batteries_title), ""))) return

        updateNotification()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (!safeStartForeground(buildBaseNotification(getString(R.string.feat_batteries_title), ""))) {
            return START_NOT_STICKY
        }
        updateNotification()
        return START_STICKY
    }

    override fun onDestroy() {
        try {
            settingsRepository.unregisterOnSharedPreferenceChangeListener(preferenceChangeListener)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = getString(R.string.battery_notification_channel_name)
            val descriptionText = getString(R.string.battery_notification_channel_desc)
            val importance = NotificationManager.IMPORTANCE_LOW
            val channel =
                NotificationChannel(CHANNEL_ID, name, importance).apply {
                    description = descriptionText
                    setShowBadge(false)
                }
            val notificationManager: NotificationManager =
                getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun getContentIntent(): PendingIntent {
        val intent = Intent(this, BatteryDetailsActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val flags =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
        return PendingIntent.getActivity(this, 0, intent, flags)
    }

    private fun safeStartForeground(notification: Notification): Boolean =
        try {
            startForeground(NOTIF_ID, notification)
            true
        } catch (e: Exception) {
            Log.e("BatteryNotificationSvc", "Failed to start foreground", e)
            isForegroundFailed = true
            stopSelf()
            false
        }

    private fun updateNotification() {
        if (isForegroundFailed) return
        val batteryItems = fetchBatteryData()

        val notification =
            if (batteryItems.isEmpty()) {
                buildBaseNotification(
                    getString(R.string.feat_batteries_title),
                    getString(R.string.battery_notification_no_devices),
                )
            } else {
                val bitmap = createCompositeBitmap(batteryItems)
                NotificationCompat
                    .Builder(this, CHANNEL_ID)
                    .setSmallIcon(R.drawable.rounded_battery_charging_60_24)
                    .setLargeIcon(bitmap)
                    .setContentIntent(getContentIntent())
                    .setStyle(
                        NotificationCompat
                            .BigPictureStyle()
                            .bigPicture(bitmap)
                            .bigLargeIcon(null as Bitmap?),
                    ).setContentTitle(getString(R.string.feat_batteries_title))
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .setOngoing(true)
                    .setSilent(true)
                    .build()
            }

        safeStartForeground(notification)
    }

    private fun buildBaseNotification(
        title: String,
        content: String,
    ): Notification =
        NotificationCompat
            .Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.rounded_battery_charging_60_24)
            .setContentTitle(title)
            .setContentText(content)
            .setContentIntent(getContentIntent())
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setSilent(true)
            .build()

    private fun fetchBatteryData(): List<BatteryItemData> {
        val items = mutableListOf<BatteryItemData>()
        val maxDevices = settingsRepository.getBatteryWidgetMaxDevices()

        // Mac
        val isAirSyncEnabled =
            settingsRepository.getBoolean(SettingsRepository.KEY_AIRSYNC_CONNECTION_ENABLED)
        val macLevel = settingsRepository.getInt(SettingsRepository.KEY_MAC_BATTERY_LEVEL, -1)
        val isMacConnected =
            settingsRepository.getBoolean(SettingsRepository.KEY_AIRSYNC_MAC_CONNECTED)
        val macIsCharging =
            settingsRepository.getBoolean(SettingsRepository.KEY_MAC_BATTERY_IS_CHARGING)

        if (isAirSyncEnabled && macLevel != -1 && isMacConnected) {
            val statusIcon =
                if (macIsCharging) {
                    R.drawable.rounded_bolt_filled_24
                } else if (macLevel <= 15) {
                    R.drawable.rounded_battery_android_frame_alert_24
                } else {
                    null
                }
            items.add(
                BatteryItemData(
                    macLevel,
                    R.drawable.rounded_laptop_mac_24,
                    "Mac",
                    statusIcon,
                    BluetoothDeviceOrder.MAC,
                ),
            )
        }

        // Bluetooth
        val isShowBluetoothEnabled =
            settingsRepository.getBoolean(SettingsRepository.KEY_SHOW_BLUETOOTH_DEVICES)
        val bluetoothJson =
            settingsRepository.getString(SettingsRepository.KEY_BLUETOOTH_DEVICES_BATTERY)

        if (isShowBluetoothEnabled && !bluetoothJson.isNullOrEmpty() && bluetoothJson != "[]") {
            try {
                val devices: List<BluetoothBatteryUtils.BluetoothDeviceBattery> =
                    Gson()
                        .fromJson(
                            bluetoothJson,
                            Array<BluetoothBatteryUtils.BluetoothDeviceBattery>::class.java,
                        ).toList()
                devices.forEach { device ->
                    if (device.hasParts) {
                        listOf(
                            Triple(device.left, BluetoothDeviceIcons.leftBud(device.name), " L"),
                            Triple(device.right, BluetoothDeviceIcons.rightBud(device.name), " R"),
                            Triple(device.case, BluetoothDeviceIcons.budCase(device.name), " Case"),
                        ).forEach { (level, icon, suffix) ->
                            if (level != null) {
                                val status = if (level <= 15) R.drawable.rounded_battery_android_frame_alert_24 else null
                                items.add(BatteryItemData(level, icon, device.name + suffix, status, device.address))
                            }
                        }
                    } else {
                        val iconRes = BluetoothDeviceIcons.resolve(this, device.address, device.name)
                        val statusIcon =
                            if (device.level <= 15) R.drawable.rounded_battery_android_frame_alert_24 else null
                        items.add(BatteryItemData(device.level, iconRes, device.name, statusIcon, device.address))
                    }
                }
            } catch (_: Exception) {
            }
        }

        return BluetoothDeviceOrder.apply(this, items) { it.key }.take(maxDevices)
    }

    private fun createCompositeBitmap(items: List<BatteryItemData>): Bitmap {
        val itemSize = 256
        val spacing = 48

        val perRow = items.size.coerceIn(1, 8)
        val rowCount = (items.size + perRow - 1) / perRow
        val actualContentWidth = perRow * itemSize + (perRow - 1).coerceAtLeast(0) * spacing

        val minWideItems = 3
        val minWideWidth = minWideItems * itemSize + (minWideItems - 1) * spacing
        val totalWidth = actualContentWidth.coerceAtLeast(minWideWidth)
        val totalHeight = rowCount * itemSize + (rowCount - 1) * spacing

        val composite = Bitmap.createBitmap(totalWidth, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(composite)

        val startX = (totalWidth - actualContentWidth) / 2f

        val accentColor =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getColor(android.R.color.system_accent1_100)
            } else {
                Color.parseColor("#6200EE")
            }

        val showPercentage = settingsRepository.isBatteryShowPercentageEnabled()
        val onSurface = Color.WHITE
        val trackColor = ColorUtils.setAlphaComponent(onSurface, 40)
        val surfaceColor = Color.parseColor("#99000000")

        items.forEachIndexed { index, item ->
            val ringColor =
                when {
                    item.level <= 15 -> Color.parseColor("#F44336") // Red
                    item.level <= 30 -> Color.parseColor("#FF9800") // Orange
                    else -> accentColor
                }
            val itemBitmap =
                BatteryRingDrawer.drawBatteryWidget(
                    this,
                    item.level,
                    ringColor,
                    trackColor,
                    onSurface,
                    surfaceColor,
                    ContextCompat.getDrawable(this, item.iconRes),
                    item.statusIconRes?.let { ContextCompat.getDrawable(this, it) },
                    itemSize,
                    itemSize,
                    percentText = if (showPercentage) "${item.level}" else null,
                    percentIcon =
                        if (showPercentage && (item.statusIconRes == R.drawable.rounded_bolt_filled_24 || item.statusIconRes == R.drawable.rounded_shield_filled_24)) {
                            ContextCompat.getDrawable(this, item.statusIconRes)
                        } else {
                            null
                        },
                )
            canvas.drawBitmap(
                itemBitmap,
                startX + ((index % perRow) * (itemSize + spacing)).toFloat(),
                ((index / perRow) * (itemSize + spacing)).toFloat(),
                null,
            )
        }

        return composite
    }

    data class BatteryItemData(
        val level: Int,
        val iconRes: Int,
        val name: String,
        val statusIconRes: Int? = null,
        val key: String = "",
    )
}
