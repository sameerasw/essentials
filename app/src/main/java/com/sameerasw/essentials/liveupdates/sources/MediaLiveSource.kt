package com.sameerasw.essentials.liveupdates.sources

import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.SystemClock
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
import com.sameerasw.essentials.services.NotificationListener
import com.sameerasw.essentials.utils.AppUtil
import kotlin.math.max
import kotlin.math.roundToInt

class MediaLiveSource : LiveUpdateSource(LiveUpdatesPlugins.MEDIA) {
    private var sessions: MediaSessionSource? = null
    private var current: MediaController? = null
    private var artKey: String? = null
    private var art: Bitmap? = null
    private var artColor: Int? = null
    private var lastPlaying: MediaSession.Token? = null
    private var stoppedAt = 0L

    private val tick = Runnable { refresh() }
    private val settle = Runnable { refresh() }
    private val linger = Runnable { refresh() }

    override fun onStart() {
        val h = host ?: return
        sessions = MediaSessionSource(context, h.handler) { refresh() }.also { it.start() }
    }

    override fun onStop() {
        host?.handler?.removeCallbacks(tick)
        host?.handler?.removeCallbacks(settle)
        host?.handler?.removeCallbacks(linger)
        sessions?.stop()
        sessions = null
        current = null
        artKey = null
        art = null
        artColor = null
        lastPlaying = null
        stoppedAt = 0L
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
                ACTION_LIKE -> context.sendBroadcast(Intent(NotificationListener.ACTION_LIKE_CURRENT_SONG).setPackage(context.packageName))
            }
        } catch (_: Exception) {
        }
        // Players report the new state a beat later, and session callbacks are debounced
        host?.handler?.let { h ->
            h.removeCallbacks(settle)
            h.postDelayed(settle, SETTLE_MS)
        }
    }

    private fun pick(): MediaController? {
        val all = sessions?.all.orEmpty().filter { !it.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank() }
        all.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }?.let {
            lastPlaying = it.sessionToken
            stoppedAt = 0L
            host?.handler?.removeCallbacks(linger)
            return it
        }
        return lingering(all)
    }

    // Keeps the last playing session around for a bit after it stops, so pausing or skipping doesn't dismiss it instantly
    private fun lingering(all: List<MediaController>): MediaController? {
        val token = lastPlaying ?: return null
        val last = all.firstOrNull { it.sessionToken == token }
        val now = SystemClock.elapsedRealtime()
        if (stoppedAt == 0L) stoppedAt = now
        val remaining = stoppedAt + PAUSE_LINGER_MS - now
        if (last == null || remaining <= 0L) {
            lastPlaying = null
            stoppedAt = 0L
            host?.handler?.removeCallbacks(linger)
            return null
        }
        host?.handler?.let {
            it.removeCallbacks(linger)
            it.postDelayed(linger, remaining)
        }
        return last
    }

    private fun build(controller: MediaController, playing: Boolean): LiveUpdate {
        val metadata = controller.metadata
        val packageName = controller.packageName
        val appLabel = AppUtil.getAppLabel(context, packageName)
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() } ?: appLabel
        val artist = (metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST))
            ?.takeIf { it.isNotBlank() }
        loadArt(metadata, title, artist)
        val shortTitle = withoutBrackets(title)
        val shortArtist = artist?.let(::withoutBrackets)
        val mode = settings.getLiveUpdatesMediaChip()
        val likeState = mode == SettingsRepository.LIVE_UPDATES_MEDIA_CHIP_LIKED && controller.ratingType != 0
        val chip = when {
            !playing || mode == SettingsRepository.LIVE_UPDATES_MEDIA_CHIP_LIKED || mode == SettingsRepository.LIVE_UPDATES_MEDIA_CHIP_NONE -> null
            mode == SettingsRepository.LIVE_UPDATES_MEDIA_CHIP_ARTIST -> shortArtist ?: shortTitle
            else -> shortTitle
        }
        val icon = when {
            likeState -> if (MediaSessionSource.isLiked(context, controller)) R.drawable.round_favorite_24 else R.drawable.rounded_favorite_24
            playing -> R.drawable.rounded_music_note_24
            else -> R.drawable.rounded_pause_24
        }
        return LiveUpdate(
            sourceId = id,
            iconRes = icon,
            title = shortTitle,
            chipText = chip,
            text = shortArtist,
            subText = appLabel,
            largeIcon = art,
            progress = progress(controller),
            actions = actions(controller, playing),
            contentIntent = controller.sessionActivity ?: launchIntent(packageName),
            color = artColor,
        )
    }

    // Drops "(feat. …)", "[Remastered]" and whatever follows, unless the text starts with the bracket
    private fun withoutBrackets(text: String): String {
        val start = text.indexOfAny(OPENING_BRACKETS)
        if (start <= 0) return text
        return text.substring(0, start).trim().ifEmpty { text }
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
            if (settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_MEDIA_LIKE, false) && controller.ratingType != 0) {
                val liked = MediaSessionSource.isLiked(context, controller)
                add(action(if (liked) R.drawable.round_favorite_24 else R.drawable.rounded_favorite_24, if (liked) SYMBOL_LIKED else SYMBOL_LIKE, ACTION_LIKE, if (liked) 5 else 6))
            } else if (available and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L) {
                add(action(R.drawable.rounded_skip_previous_24, SYMBOL_PREVIOUS, ACTION_PREVIOUS, 1))
            }
            if (playing) {
                add(action(R.drawable.rounded_pause_24, SYMBOL_PAUSE, ACTION_PAUSE, 2))
            } else {
                add(action(R.drawable.rounded_play_arrow_24, SYMBOL_PLAY, ACTION_PLAY, 3))
            }
            if (available and PlaybackState.ACTION_SKIP_TO_NEXT != 0L) {
                add(action(R.drawable.rounded_skip_next_24, SYMBOL_NEXT, ACTION_NEXT, 4))
            }
        }
    }

    private fun action(iconRes: Int, symbol: String, action: String, index: Int) = LiveUpdateAction(
        iconRes = iconRes,
        title = symbol,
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
        val OPENING_BRACKETS = charArrayOf('(', '[', '{', '（', '［', '【')
        // U+FE0E forces the text glyph so these never render as colour emoji
        const val SYMBOL_PREVIOUS = "\u23EE\uFE0E"
        const val SYMBOL_PLAY = "\u25B6\uFE0E"
        const val SYMBOL_PAUSE = "\u275A\u275A"
        const val SYMBOL_NEXT = "\u23ED\uFE0E"
        const val SYMBOL_LIKE = "\u2661"
        const val SYMBOL_LIKED = "\u2665\uFE0E"
        const val SETTLE_MS = 600L
        const val PAUSE_LINGER_MS = 10_000L
        const val ACTION_LIKE = "like"
        const val ACTION_PREVIOUS = "previous"
        const val ACTION_PLAY = "play"
        const val ACTION_PAUSE = "pause"
        const val ACTION_NEXT = "next"
    }
}
