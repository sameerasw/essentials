package com.sameerasw.essentials.liveupdates.sources

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.compose.ui.graphics.toArgb
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.island.data.IslandSettings
import com.sameerasw.island.plugins.timebattery.BatteryStatus
import com.sameerasw.island.plugins.timebattery.batteryStateColor
import com.sameerasw.island.plugins.timebattery.readBatteryStatus
import com.sameerasw.essentials.liveupdates.LiveUpdate
import com.sameerasw.essentials.liveupdates.LiveUpdateProgress
import com.sameerasw.essentials.liveupdates.LiveUpdateSource
import com.sameerasw.essentials.liveupdates.LiveUpdatesNotifier
import com.sameerasw.essentials.liveupdates.LiveUpdatesPlugins
import java.util.Locale

class BatteryLiveSource : LiveUpdateSource(LiveUpdatesPlugins.BATTERY) {
    private var status: BatteryStatus? = null
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            status = readBatteryStatus(context, intent?.takeIf { it.action == Intent.ACTION_BATTERY_CHANGED })
            render()
        }
    }

    override fun onStart() {
        context.registerReceiver(
            receiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            },
        )
        registered = true
    }

    override fun onStop() {
        if (registered) {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
            registered = false
        }
        status = null
    }

    override fun refresh() {
        if (host == null) return
        status = readBatteryStatus(context)
        render()
    }

    private fun render() {
        val current = status
        if (host == null || current == null || current.level < 0) {
            publish(null)
            return
        }
        val plugged = current.charging || current.limited
        val low = !plugged && current.level <= settings.getLiveUpdatesBatteryLowLevel()
        val show = settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_BATTERY_ALWAYS, false) ||
            (plugged && settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_BATTERY_CHARGING, true)) ||
            (low && settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_BATTERY_LOW, true)) ||
            (current.powerSave && settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_BATTERY_POWER_SAVE, false))
        if (!show) {
            publish(null)
            return
        }
        val title = context.getString(
            when {
                current.limited -> R.string.island_battery_charge_limited
                current.charging -> R.string.island_battery_charging
                current.powerSave -> R.string.island_battery_state_saver
                low -> R.string.island_battery_state_low
                else -> R.string.island_show_battery_title
            },
        )
        val color = batteryStateColor(IslandSettings(context), current)?.toArgb()
        publish(
            LiveUpdate(
                sourceId = id,
                iconRes = iconFor(current, low),
                title = title,
                chipText = "${current.level}%",
                text = if (current.charging) chargeTimeText() else null,
                progress = LiveUpdateProgress(current.level, 100, color),
                color = color,
                contentIntent = LiveUpdatesNotifier.activityIntent(context, REQUEST_CODE, Intent(Intent.ACTION_POWER_USAGE_SUMMARY)),
            ),
        )
    }

    private fun chargeTimeText(): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        val remaining = context.getSystemService(BatteryManager::class.java)?.computeChargeTimeRemaining() ?: -1L
        if (remaining <= 0L) return null
        val totalMinutes = (remaining / 60_000L).coerceAtLeast(1L)
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        val measures = buildList {
            if (hours > 0) add(Measure(hours, MeasureUnit.HOUR))
            if (minutes > 0 || hours == 0L) add(Measure(minutes, MeasureUnit.MINUTE))
        }
        val duration = MeasureFormat.getInstance(Locale.getDefault(), MeasureFormat.FormatWidth.SHORT).formatMeasures(*measures.toTypedArray())
        return context.getString(R.string.live_updates_battery_until_full, duration)
    }

    private fun iconFor(status: BatteryStatus, low: Boolean): Int = when {
        status.limited -> R.drawable.rounded_battery_android_frame_shield_24
        status.charging -> R.drawable.battery_android_frame_bolt_24px
        status.powerSave -> R.drawable.rounded_battery_android_frame_plus_24
        low -> R.drawable.rounded_battery_android_frame_alert_24
        status.level >= 95 -> R.drawable.battery_android_frame_full_24px
        status.level >= 80 -> R.drawable.battery_android_frame_6_24px
        status.level >= 65 -> R.drawable.battery_android_frame_5_24px
        status.level >= 50 -> R.drawable.battery_android_frame_4_24px
        status.level >= 35 -> R.drawable.battery_android_frame_3_24px
        status.level >= 20 -> R.drawable.battery_android_frame_2_24px
        else -> R.drawable.battery_android_frame_1_24px
    }

    private companion object {
        const val REQUEST_CODE = 7102
    }
}
