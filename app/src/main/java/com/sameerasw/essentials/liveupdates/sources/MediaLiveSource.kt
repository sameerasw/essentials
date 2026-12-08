package com.sameerasw.essentials.liveupdates.sources

import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import androidx.core.graphics.scale
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.plugins.accentFrom
import com.sameerasw.essentials.island.plugins.media.MediaSessionSource
import com.sameerasw.essentials.liveupdates.LiveUpdate
import com.sameerasw.essentials.liveupdates.LiveUpdateAction
import com.sameerasw.essentials.liveupdates.LiveUpdateProgress
import com.sameerasw.essentials.liveupdates.LiveUpdateSource
import com.sameerasw.essentials.liveupdates.LiveUpdatesActionReceiver
import com.sameerasw.essentials.liveupdates.LiveUpdatesNotifier
import com.sameerasw.essentials.liveupdates.LiveUpdatesPlugins
import com.sameerasw.essentials.utils.AppUtil
import kotlin.math.max
import kotlin.math.roundToInt

class MediaLiveSource : LiveUpdateSource(LiveUpdatesPlugins.MEDIA) {
    private var sessions: MediaSessionSource? = null
    private var current: MediaController? = null
    private var artKey: String? = null
    private var art: Bitmap? = null
    private var artColor: Int? = null

    private val tick = Runnable { refresh() }

    override fun onStart() {
        val h = host ?: return
        sessions = MediaSessionSource(context, h.handler) { refresh() }.also { it.start() }
    }

    override fun onStop() {
        host?.handler?.removeCallbacks(tick)
        sessions?.stop()
        sessions = null
        current = null
        artKey = null
        art = null
        artColor = null
    }

    override fun refresh() {
        val h = host ?: return
        h.handler.removeCallbacks(tick)
        val controller = pick()
        current = controller
        if (controller == null) {
            publish(null)
            return
        }
        val playing = controller.playbackState?.state == PlaybackState.STATE_PLAYING
        publish(build(controller, playing))
        if (playing && h.isVisible()) h.handler.postDelayed(tick, TICK_MS)
    }

    override fun onAction(action: String) {
        val controls = current?.transportControls ?: return
        try {
            when (action) {
                ACTION_PREVIOUS -> controls.skipToPrevious()
                ACTION_PLAY -> controls.play()
                ACTION_PAUSE -> controls.pause()
                ACTION_NEXT -> controls.skipToNext()
            }
        } catch (_: Exception) {
        }
    }

    private fun pick(): MediaController? {
        val all = sessions?.all.orEmpty().filter { !it.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank() }
        all.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }?.let { return it }
        if (!settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_MEDIA_SHOW_PAUSED, false)) return null
        return all.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PAUSED }
    }

    private fun build(controller: MediaController, playing: Boolean): LiveUpdate {
        val metadata = controller.metadata
        val packageName = controller.packageName
        val appLabel = AppUtil.getAppLabel(context, packageName)
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() } ?: appLabel
        val artist = (metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST))
            ?.takeIf { it.isNotBlank() }
        loadArt(metadata, title, artist)
        val chip = when (settings.getLiveUpdatesMediaChip()) {
            SettingsRepository.LIVE_UPDATES_MEDIA_CHIP_ARTIST -> artist ?: title
            SettingsRepository.LIVE_UPDATES_MEDIA_CHIP_NONE -> null
            else -> title
        }
        return LiveUpdate(
            sourceId = id,
            iconRes = if (playing) R.drawable.rounded_music_note_24 else R.drawable.rounded_pause_24,
            title = title,
            chipText = chip,
            text = artist,
            subText = appLabel,
            largeIcon = art,
            progress = progress(controller),
            actions = actions(controller, playing),
            contentIntent = controller.sessionActivity ?: launchIntent(packageName),
            color = artColor,
        )
    }

    private fun progress(controller: MediaController): LiveUpdateProgress? {
        val duration = controller.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        if (duration <= 0L) return null
        val seconds = max(1, (duration / 1000L).toInt())
        val position = (MediaSessionSource.position(controller) * seconds).roundToInt()
        return LiveUpdateProgress(position, seconds, artColor)
    }

    private fun actions(controller: MediaController, playing: Boolean): List<LiveUpdateAction> {
        val available = controller.playbackState?.actions ?: 0L
        return buildList {
            if (available and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L) {
                add(action(R.drawable.rounded_skip_previous_24, R.string.live_updates_action_previous, ACTION_PREVIOUS, 1))
            }
            if (playing) {
                add(action(R.drawable.rounded_pause_24, R.string.live_updates_action_pause, ACTION_PAUSE, 2))
            } else {
                add(action(R.drawable.rounded_play_arrow_24, R.string.live_updates_action_play, ACTION_PLAY, 3))
            }
            if (available and PlaybackState.ACTION_SKIP_TO_NEXT != 0L) {
                add(action(R.drawable.rounded_skip_next_24, R.string.action_next, ACTION_NEXT, 4))
            }
        }
    }

    private fun action(iconRes: Int, titleRes: Int, action: String, index: Int) = LiveUpdateAction(
        iconRes = iconRes,
        title = context.getString(titleRes),
        intent = LiveUpdatesActionReceiver.intent(context, id, action, REQUEST_CODE + index),
    )

    // Cached per track so the notification only changes when the song does
    private fun loadArt(metadata: MediaMetadata?, title: String, artist: String?) {
        val key = "$title|$artist"
        if (key == artKey && art != null) return
        val bitmap = MediaSessionSource.artwork(context, metadata)?.let(::downscale)
        artKey = key
        art = bitmap
        artColor = accentFrom(bitmap)
    }

    private fun downscale(bitmap: Bitmap): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= ART_SIZE) return bitmap
        val ratio = ART_SIZE.toFloat() / largest
        return bitmap.scale((bitmap.width * ratio).roundToInt().coerceAtLeast(1), (bitmap.height * ratio).roundToInt().coerceAtLeast(1))
    }

    private fun launchIntent(packageName: String) =
        context.packageManager.getLaunchIntentForPackage(packageName)?.let {
            LiveUpdatesNotifier.activityIntent(context, REQUEST_CODE, Intent(it))
        }

    private companion object {
        const val REQUEST_CODE = 7200
        const val TICK_MS = 5_000L
        const val ART_SIZE = 256
        const val ACTION_PREVIOUS = "previous"
        const val ACTION_PLAY = "play"
        const val ACTION_PAUSE = "pause"
        const val ACTION_NEXT = "next"
    }
}
