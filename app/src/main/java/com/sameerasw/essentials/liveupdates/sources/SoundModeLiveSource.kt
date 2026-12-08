package com.sameerasw.essentials.liveupdates.sources

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.provider.Settings
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.modes.ModesController
import com.sameerasw.essentials.domain.modes.ModesRepository
import com.sameerasw.essentials.liveupdates.LiveUpdate
import com.sameerasw.essentials.liveupdates.LiveUpdateProgress
import com.sameerasw.essentials.liveupdates.LiveUpdateSource
import com.sameerasw.essentials.liveupdates.LiveUpdatesNotifier
import com.sameerasw.essentials.liveupdates.LiveUpdatesPlugins
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class SoundModeLiveSource : LiveUpdateSource(LiveUpdatesPlugins.SOUND_MODE) {
    private val audioManager by lazy { context.getSystemService(AudioManager::class.java) }
    private val notificationManager by lazy { context.getSystemService(NotificationManager::class.java) }

    private var ringer = AudioManager.RINGER_MODE_NORMAL
    private var mode: ModesController.ActiveMode? = null
    private var zenOn = false
    private var showingRinger = false
    private var announcing = false
    private var initialized = false
    private var registered = false
    private var modesJob: Job? = null

    private val endAnnounce = Runnable {
        announcing = false
        render()
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            when (intent?.action) {
                NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> reloadModes()
                AudioManager.RINGER_MODE_CHANGED_ACTION -> {
                    val previous = ringer
                    ringer = audioManager.ringerMode
                    if (ringer != previous) announce(ringerChange = true) else render()
                }
                else -> render()
            }
        }
    }

    override fun onStart() {
        ringer = audioManager.ringerMode
        try {
            context.registerReceiver(
                receiver,
                IntentFilter().apply {
                    addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
                    addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
                    addAction(ACTION_VOLUME_CHANGED)
                },
            )
            registered = true
        } catch (_: Exception) {
        }
        ModesRepository.init(context)
        ModesController.startWatching(context)
        val h = host ?: return
        modesJob = h.scope.launch { ModesController.activeModes.collect { readZen(announceChange = initialized) } }
        reloadModes()
    }

    override fun onStop() {
        modesJob?.cancel()
        modesJob = null
        host?.handler?.removeCallbacks(endAnnounce)
        announcing = false
        initialized = false
        if (registered) {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
            registered = false
        }
    }

    override fun refresh() {
        if (host == null) return
        ringer = audioManager.ringerMode
        render()
    }

    private fun reloadModes() {
        val h = host ?: return
        h.scope.launch(Dispatchers.IO) {
            ModesController.refreshActive(context)
            h.handler.post {
                readZen(announceChange = initialized)
                initialized = true
            }
        }
    }

    private fun readZen(announceChange: Boolean) {
        if (host == null) return
        val wasOn = zenOn
        val previousName = mode?.name
        mode = ModesController.activeModes.value.firstOrNull()
        zenOn = mode != null || isZenFilterOn()
        val changed = zenOn != wasOn || mode?.name != previousName
        if (announceChange && changed) announce(ringerChange = false) else render()
    }

    private fun isZenFilterOn(): Boolean {
        val filter = notificationManager.currentInterruptionFilter
        return filter != NotificationManager.INTERRUPTION_FILTER_ALL && filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
    }

    private fun announce(ringerChange: Boolean) {
        val h = host ?: return
        announcing = true
        showingRinger = ringerChange
        h.handler.removeCallbacks(endAnnounce)
        h.handler.postDelayed(endAnnounce, settings.getLiveUpdatesTemporarySeconds() * 1000L)
        render()
    }

    private fun render() {
        if (host == null) return
        val keep = settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_SOUND_MODE_KEEP, false) &&
            (zenOn || ringer != AudioManager.RINGER_MODE_NORMAL)
        if (!announcing && !keep) {
            publish(null)
            return
        }
        val showZen = zenOn && !(announcing && showingRinger)
        val modeName = mode?.name ?: context.getString(R.string.island_sound_mode_mode_fallback)
        val ringerLabel = context.getString(labelFor(ringer))
        publish(
            LiveUpdate(
                sourceId = id,
                iconRes = if (showZen) zenIcon() else iconFor(ringer),
                title = if (showZen) modeName else context.getString(R.string.island_show_sound_mode_title),
                chipText = if (showZen) modeName else ringerLabel,
                text = if (showZen) context.getString(R.string.on) else ringerLabel,
                progress = ringVolume(),
                contentIntent = LiveUpdatesNotifier.activityIntent(context, REQUEST_CODE, Intent(Settings.ACTION_SOUND_SETTINGS)),
            ),
        )
    }

    private fun ringVolume(): LiveUpdateProgress? {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_RING)
        if (max <= 0) return null
        val level = if (ringer == AudioManager.RINGER_MODE_NORMAL) audioManager.getStreamVolume(AudioManager.STREAM_RING) else 0
        return LiveUpdateProgress(level, max)
    }

    private fun zenIcon(): Int = mode?.iconRes ?: when (mode?.type) {
        AutomaticZenRule.TYPE_BEDTIME -> R.drawable.rounded_bedtime_24
        AutomaticZenRule.TYPE_DRIVING -> R.drawable.rounded_directions_car_24
        AutomaticZenRule.TYPE_IMMERSIVE, AutomaticZenRule.TYPE_THEATER -> R.drawable.rounded_center_focus_strong_24
        AutomaticZenRule.TYPE_SCHEDULE_TIME, AutomaticZenRule.TYPE_SCHEDULE_CALENDAR -> R.drawable.rounded_schedule_24
        else -> R.drawable.rounded_do_not_disturb_on_24
    }

    private fun iconFor(mode: Int): Int = when (mode) {
        AudioManager.RINGER_MODE_VIBRATE -> R.drawable.rounded_mobile_vibrate_24
        AudioManager.RINGER_MODE_SILENT -> R.drawable.rounded_volume_off_24
        else -> R.drawable.rounded_volume_up_24
    }

    private fun labelFor(mode: Int): Int = when (mode) {
        AudioManager.RINGER_MODE_VIBRATE -> R.string.island_sound_mode_vibrate
        AudioManager.RINGER_MODE_SILENT -> R.string.island_sound_mode_silent
        else -> R.string.island_sound_mode_sound
    }

    private companion object {
        const val REQUEST_CODE = 7400
        const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
    }
}
