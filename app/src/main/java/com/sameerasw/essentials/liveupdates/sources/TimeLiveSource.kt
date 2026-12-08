package com.sameerasw.essentials.liveupdates.sources

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.AlarmClock
import android.text.format.DateFormat
import com.sameerasw.essentials.R
import com.sameerasw.essentials.liveupdates.LiveUpdate
import com.sameerasw.essentials.liveupdates.LiveUpdateSource
import com.sameerasw.essentials.liveupdates.LiveUpdatesNotifier
import com.sameerasw.essentials.liveupdates.LiveUpdatesPlugins
import java.util.Date
import java.util.Locale

class TimeLiveSource : LiveUpdateSource(LiveUpdatesPlugins.TIME) {
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) = refresh()
    }

    override fun onStart() {
        context.registerReceiver(
            receiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            },
        )
        registered = true
    }

    override fun onStop() {
        if (!registered) return
        try {
            context.unregisterReceiver(receiver)
        } catch (_: Exception) {
        }
        registered = false
    }

    override fun refresh() {
        if (host == null) return
        val now = Date()
        val locale = Locale.getDefault()
        val clock = DateFormat.format(if (DateFormat.is24HourFormat(context)) "H:mm" else "h:mm", now).toString()
        val date = DateFormat.format(DateFormat.getBestDateTimePattern(locale, "EEEEMMMMd"), now).toString()
        publish(
            LiveUpdate(
                sourceId = id,
                iconRes = R.drawable.rounded_schedule_24,
                title = date,
                chipText = clock,
                contentIntent = LiveUpdatesNotifier.activityIntent(context, REQUEST_CODE, Intent(AlarmClock.ACTION_SHOW_ALARMS)),
            ),
        )
    }

    private companion object {
        const val REQUEST_CODE = 7101
    }
}
