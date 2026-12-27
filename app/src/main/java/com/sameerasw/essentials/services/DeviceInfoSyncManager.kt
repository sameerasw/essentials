/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Background Services & Receivers
 * File: DeviceInfoSyncManager.kt
 * Description: Background service component for DeviceInfoSyncManager.kt.
 */

package com.sameerasw.essentials.services

import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import androidx.core.graphics.toColorInt
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.utils.FlashlightUtil
import com.sameerasw.essentials.utils.PlayServices
import com.sameerasw.essentials.utils.WatchControls
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object DeviceInfoSyncManager {
    private const val TAG = "DeviceInfoSyncManager"
    private const val SYNC_PATH = "/device_info"
    private val handler = Handler(Looper.getMainLooper())
    private var isInitialized = false

    @Volatile
    var isTorchOn = false
        private set
    private var sentControlStates = ""
    private var sentMaterialYouColor: Int? = null
    private var torchLevel = 1
    private var maxTorchLevel = 1
    private var isIntensitySupported = false

    private val torchCallback =
        object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(
                cameraId: String,
                enabled: Boolean,
            ) {
                val context = currentContext ?: return
                val primaryId = FlashlightUtil.getCameraId(context)
                if (cameraId == primaryId) {
                    isTorchOn = enabled

                    var level = FlashlightUtil.getCurrentLevel(context, cameraId)
                    // Fallback to last known intensity if system returns default level 1
                    if (enabled && level <= 1) {
                        val prefs =
                            context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
                        level = prefs.getInt("flashlight_last_intensity", level)
                    }

                    torchLevel = level
                    maxTorchLevel = FlashlightUtil.getMaxLevel(context, cameraId)
                    isIntensitySupported = FlashlightUtil.isIntensitySupported(context, cameraId)
                    syncDeviceInfo(context)

                    val intent =
                        Intent("com.sameerasw.essentials.action.QS_TILES_WIDGET_UPDATE").apply {
                            setPackage(context.packageName)
                        }
                    context.sendBroadcast(intent)
                }
            }

            override fun onTorchStrengthLevelChanged(
                cameraId: String,
                newStrengthLevel: Int,
            ) {
                val context = currentContext ?: return
                val primaryId = FlashlightUtil.getCameraId(context)
                if (cameraId == primaryId) {
                    torchLevel = newStrengthLevel
                    syncDeviceInfo(context)
                }
            }
        }

    private val syncRunnable =
        object : Runnable {
            override fun run() {
                syncDeviceInfo(currentContext ?: return)
                handler.postDelayed(this, 5 * 60 * 1000) // Sync every 5 minutes
            }
        }

    private var currentContext: Context? = null
    private var prefChangeListener: android.content.SharedPreferences.OnSharedPreferenceChangeListener? =
        null
    private var aodContentObserver: android.database.ContentObserver? = null
    private var tapToWakeContentObserver: android.database.ContentObserver? = null

    fun init(context: Context) {
        if (isInitialized) return
        currentContext = context.applicationContext
        isInitialized = true

        // Initial sync
        syncDeviceInfo(context)
        WatchControls.sync(context)

        // Start periodic sync
        handler.postDelayed(syncRunnable, 5 * 60 * 1000)

        // Sync on battery change
        context.registerReceiver(
            object : android.content.BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) {
                    syncDeviceInfo(context)
                }
            },
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
        )

        // Sync on ringer mode change
        context.registerReceiver(
            object : android.content.BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) {
                    syncDeviceInfo(context)
                }
            },
            IntentFilter(android.media.AudioManager.RINGER_MODE_CHANGED_ACTION),
        )

        // Sync on flashlight change
        if (!com.sameerasw.essentials.utils.DeviceUtils.isTorchAccessRestricted()) {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            CoroutineScope(Dispatchers.Main).launch {
                FlashlightUtil.warmUp(context.applicationContext)
                cameraManager.registerTorchCallback(torchCallback, handler)
            }
        }

        // Sync on AOD change
        val aodUri =
            android.provider.Settings.Secure
                .getUriFor("doze_always_on")
        aodContentObserver =
            object : android.database.ContentObserver(handler) {
                override fun onChange(selfChange: Boolean) {
                    syncDeviceInfo(context)
                }
            }
        context.contentResolver.registerContentObserver(aodUri, true, aodContentObserver!!)

        // Sync on Tap to wake change
        val tapToWakeUri =
            android.provider.Settings.Secure
                .getUriFor("doze_tap_gesture")
        tapToWakeContentObserver =
            object : android.database.ContentObserver(handler) {
                override fun onChange(selfChange: Boolean) {
                    syncDeviceInfo(context)
                }
            }
        context.contentResolver.registerContentObserver(
            tapToWakeUri,
            true,
            tapToWakeContentObserver!!,
        )

        // Sync on preference change (flashlight pulse, glance, watch controls, watchface)
        val p = context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
        prefChangeListener =
            android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == WatchControls.PREF_KEY) {
                    WatchControls.sync(context)
                    refreshControlStates(context)
                }
                if (key == SettingsRepository.KEY_ISLAND_ENABLED ||
                    key == SettingsRepository.KEY_DUO_ENABLED ||
                    key == SettingsRepository.KEY_STATUS_GLANCE_ENABLED
                ) {
                    refreshControlStates(context)
                }
                if (key == "flashlight_pulse_enabled" ||
                    key == "notification_glance_enabled" ||
                    key == "watch_controls_layout" ||
                    key == "watch_sync_sound_mode_enabled" ||
                    key == "watch_sync_location_reached_enabled" ||
                    key?.startsWith("watchface_") == true
                ) {
                    syncDeviceInfo(context)
                }
            }
        p.registerOnSharedPreferenceChangeListener(prefChangeListener)
        observeControlStates(context.applicationContext)
    }

    private fun observeControlStates(context: Context) {
        ContextCompat.registerReceiver(
            context,
            object : android.content.BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) = refreshControlStates(context)
            },
            IntentFilter().apply {
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
                addAction("android.net.wifi.WIFI_AP_STATE_CHANGED")
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(LocationManager.MODE_CHANGED_ACTION)
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
                addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
                addAction(Intent.ACTION_CONFIGURATION_CHANGED)
            },
            ContextCompat.RECEIVER_EXPORTED,
        )

        val observer =
            object : android.database.ContentObserver(handler) {
                override fun onChange(selfChange: Boolean) = refreshControlStates(context)
            }
        val dataSubId = SubscriptionManager.getDefaultDataSubscriptionId()
        listOf(
            Settings.Global.getUriFor("mobile_data"),
            Settings.Global.getUriFor("mobile_data$dataSubId"),
            Settings.System.getUriFor("show_touches"),
            Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS_MODE),
            Settings.Secure.getUriFor(SettingsRepository.SECURE_BACK_GESTURE_INSET_SCALE_LEFT),
            Settings.Secure.getUriFor(SettingsRepository.SECURE_BACK_GESTURE_INSET_SCALE_RIGHT),
        ).forEach { context.contentResolver.registerContentObserver(it, false, observer) }
    }

    private val controlStatesCheck =
        Runnable {
            currentContext?.let {
                if (WatchControls.states(it) != sentControlStates || materialYouColor(it) != sentMaterialYouColor) performSync(it)
            }
        }

    private fun materialYouColor(context: Context): Int? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) context.getColor(android.R.color.system_accent1_200) else null

    fun refreshControlStates(context: Context) {
        if (currentContext == null) currentContext = context.applicationContext
        handler.removeCallbacks(controlStatesCheck)
        handler.postDelayed(controlStatesCheck, 300L)
    }

    private val syncDebouncer =
        Runnable {
            currentContext?.let { performSync(it) }
        }

    private fun syncDeviceInfo(context: Context) {
        handler.removeCallbacks(syncDebouncer)
        handler.postDelayed(syncDebouncer, 250L)
    }

    fun forceSync(context: Context) {
        handler.removeCallbacks(syncDebouncer)
        performSync(context)
    }

    private fun performSync(context: Context) {
        if (!PlayServices.isAvailable(context) || com.sameerasw.essentials.utils.WatchLink.isUnlinked(context)) return
        val batteryStatus: Intent? =
            IntentFilter(Intent.ACTION_BATTERY_CHANGED).let { ifilter ->
                context.registerReceiver(null, ifilter)
            }

        val level: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPct =
            if (level != -1 && scale != -1) (level / scale.toFloat() * 100).toInt() else -1

        val status: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
        val isCharging =
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL ||
                plugged == BatteryManager.BATTERY_PLUGGED_AC ||
                plugged == BatteryManager.BATTERY_PLUGGED_USB ||
                plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS

        val putDataMapReq = PutDataMapRequest.create(SYNC_PATH)
        val ringerMode =
            (context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager)?.ringerMode
                ?: 2
        val deviceName =
            android.provider.Settings.Global.getString(
                context.contentResolver,
                android.provider.Settings.Global.DEVICE_NAME,
            )
                ?: android.os.Build.MODEL

        val prefs = context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
        val syncLocationReachedEnabled =
            prefs.getBoolean("watch_sync_location_reached_enabled", false)

        val travelActive =
            if (syncLocationReachedEnabled) prefs.getBoolean("travel_active", false) else false
        val travelName =
            if (syncLocationReachedEnabled) (prefs.getString("travel_name", "") ?: "") else ""
        val travelProgress =
            if (syncLocationReachedEnabled) prefs.getFloat("travel_progress", 0f) else 0f
        val travelRemainingTime =
            if (syncLocationReachedEnabled) {
                (
                    prefs.getString("travel_remaining_time", "")
                        ?: ""
                )
            } else {
                ""
            }
        val travelRemainingDistance =
            if (syncLocationReachedEnabled) {
                (
                    prefs.getString("travel_remaining_distance", "")
                        ?: ""
                )
            } else {
                ""
            }
        val travelIconName =
            if (syncLocationReachedEnabled) (prefs.getString("travel_icon_name", "") ?: "") else ""
        val travelIsPaused =
            if (syncLocationReachedEnabled) prefs.getBoolean("travel_is_paused", false) else false
        val travelArrived =
            if (syncLocationReachedEnabled) prefs.getBoolean("travel_arrived", false) else false

        val flashlightPulseEnabled = prefs.getBoolean("flashlight_pulse_enabled", false)
        val aodState =
            when {
                prefs.getBoolean("notification_glance_enabled", false) -> 2
                android.provider.Settings.Secure.getInt(
                    context.contentResolver,
                    "doze_always_on",
                    0,
                ) == 1 -> 1

                else -> 0
            }

        val watchControlsLayout =
            prefs.getString("watch_controls_layout", "LOCK,SOUND,FLASHLIGHT,FLASHLIGHT_PULSE,AOD")
                ?: "LOCK,SOUND,FLASHLIGHT,FLASHLIGHT_PULSE,AOD"

        val tapToWakeEnabled =
            android.provider.Settings.Secure.getInt(
                context.contentResolver,
                "doze_tap_gesture",
                1,
            ) == 1
        val watchSyncSoundModeEnabled = prefs.getBoolean("watch_sync_sound_mode_enabled", false)

        val dataMap = putDataMapReq.dataMap
        dataMap.putInt("battery_level", batteryPct)
        dataMap.putBoolean("is_charging", isCharging)
        dataMap.putBoolean("flashlight_on", isTorchOn)
        dataMap.putInt("flashlight_level", torchLevel)
        dataMap.putInt("flashlight_max_level", maxTorchLevel)
        dataMap.putBoolean("flashlight_intensity_supported", isIntensitySupported)
        dataMap.putInt("ringer_mode", ringerMode)
        dataMap.putString("device_name", deviceName)
        dataMap.putBoolean("flashlight_pulse_enabled", flashlightPulseEnabled)
        dataMap.putInt("aod_state", aodState)
        dataMap.putBoolean("tap_to_wake_enabled", tapToWakeEnabled)
        dataMap.putString("watch_controls_layout", watchControlsLayout)
        sentControlStates = WatchControls.states(context)
        dataMap.putString("watch_control_states", sentControlStates)
        dataMap.putBoolean("watch_sync_sound_mode_enabled", watchSyncSoundModeEnabled)

        dataMap.putBoolean("travel_active", travelActive)
        dataMap.putString("travel_name", travelName)
        dataMap.putFloat("travel_progress", travelProgress)
        dataMap.putString("travel_remaining_time", travelRemainingTime)
        dataMap.putString("travel_remaining_distance", travelRemainingDistance)
        dataMap.putString("travel_icon_name", travelIconName)
        dataMap.putBoolean("travel_is_paused", travelIsPaused)
        dataMap.putBoolean("travel_arrived", travelArrived)

        dataMap.putBoolean("watchface_hide_battery", prefs.getBoolean("watchface_hide_battery", false))
        dataMap.putBoolean("watchface_hide_device_icons", prefs.getBoolean("watchface_hide_device_icons", false))
        dataMap.putBoolean("watchface_show_complications", prefs.getBoolean("watchface_show_complications", true))
        dataMap.putBoolean("watchface_complications_on_aod", prefs.getBoolean("watchface_complications_on_aod", true))
        dataMap.putBoolean("watchface_complication_outline", prefs.getBoolean("watchface_complication_outline", true))
        dataMap.putString("watchface_left_complication", prefs.getString("watchface_left_complication", "DYNAMIC") ?: "DYNAMIC")
        dataMap.putString("watchface_right_complication", prefs.getString("watchface_right_complication", "STEPS") ?: "STEPS")
        dataMap.putBoolean("watchface_show_upcoming_events", prefs.getBoolean("watchface_show_upcoming_events", true))
        dataMap.putBoolean("watchface_show_glance", prefs.getBoolean("watchface_show_glance", prefs.getBoolean("watchface_show_upcoming_events", true)))
        dataMap.putBoolean("watchface_glance_battery_alerts", prefs.getBoolean("watchface_glance_battery_alerts", true))
        dataMap.putBoolean("watchface_glance_flashlight", prefs.getBoolean("watchface_glance_flashlight", true))
        dataMap.putBoolean("watchface_glance_travel", prefs.getBoolean("watchface_glance_travel", true))
        dataMap.putBoolean("watchface_glance_events", prefs.getBoolean("watchface_glance_events", true))
        dataMap.putBoolean("watchface_events_now_only", prefs.getBoolean("watchface_events_now_only", false))
        dataMap.putBoolean("watchface_glance_alarm", prefs.getBoolean("watchface_glance_alarm", true))
        dataMap.putBoolean("watchface_show_glow", prefs.getBoolean("watchface_show_glow", true))
        val usesMaterialYou = prefs.getBoolean("watchface_material_you", false)
        val customColor =
            prefs.getString("watchface_custom_color", null)?.let { runCatching { it.toColorInt() }.getOrNull() }
        sentMaterialYouColor = materialYouColor(context)
        dataMap.putBoolean("watchface_material_you", usesMaterialYou || customColor != null)
        (if (usesMaterialYou) sentMaterialYouColor else customColor)?.let { dataMap.putInt("watchface_material_you_color", it) }
        dataMap.putBoolean("watchface_glow_dynamic_color", prefs.getBoolean("watchface_glow_dynamic_color", true))
        dataMap.putString("watchface_glow_style", prefs.getString("watchface_glow_style", "IMAGE") ?: "IMAGE")
        dataMap.putString("watchface_glow_shape", prefs.getString("watchface_glow_shape", "CIRCLE") ?: "CIRCLE")

        dataMap.putString("watchface_clock_font", prefs.getString("watchface_clock_font", "FLEX") ?: "FLEX")
        dataMap.putInt("watchface_clock_font_size", prefs.getInt("watchface_clock_font_size", 100))
        dataMap.putBoolean("watchface_clock_dual_tone", prefs.getBoolean("watchface_clock_dual_tone", false))
        dataMap.putBoolean("watchface_clock_24h", prefs.getBoolean("watchface_clock_24h", false))
        dataMap.putBoolean("watchface_clock_outline", prefs.getBoolean("watchface_clock_outline", false))
        dataMap.putInt("watchface_clock_outline_thickness", prefs.getInt("watchface_clock_outline_thickness", 2))

        dataMap.putLong("timestamp", System.currentTimeMillis())

        val putDataReq = putDataMapReq.asPutDataRequest()
        putDataReq.setUrgent()

        Wearable.getDataClient(context).putDataItem(putDataReq)
    }
}
