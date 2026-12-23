package com.sameerasw.essentials.island.plugins.media

import com.sameerasw.essentials.utils.AppIconUtil
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.Rating
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.SystemClock
import android.util.LruCache
import com.sameerasw.essentials.services.NotificationListener
import com.sameerasw.essentials.utils.AppUtil
import java.io.File
import kotlin.math.abs

class MediaSessionSource(
    private val context: Context,
    private val handler: Handler,
    private val onChanged: () -> Unit,
) {
    private val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
    private val controllers = mutableListOf<MediaController>()
    private val callbacks = mutableMapOf<MediaSession.Token, MediaController.Callback>()
    private var sessionsListener: MediaSessionManager.OnActiveSessionsChangedListener? = null
    private var lastChange = 0L
    private val debounced = Runnable { onChanged() }

    val all: List<MediaController> get() = controllers

    fun start() {
        val mgr = manager ?: return
        if (sessionsListener != null) return
        try {
            val component = ComponentName(context, NotificationListener::class.java)
            val listener = MediaSessionManager.OnActiveSessionsChangedListener { update(it) }
            sessionsListener = listener
            mgr.addOnActiveSessionsChangedListener(listener, component, handler)
            update(mgr.getActiveSessions(component))
            onChanged()
        } catch (_: Exception) {
        }
    }

    fun stop() {
        handler.removeCallbacks(debounced)
        try {
            sessionsListener?.let { manager?.removeOnActiveSessionsChangedListener(it) }
        } catch (_: Exception) {
        }
        sessionsListener = null
        callbacks.forEach { (token, cb) ->
            controllers.find { it.sessionToken == token }?.let {
                try {
                    it.unregisterCallback(cb)
                } catch (_: Exception) {
                }
            }
        }
        callbacks.clear()
        controllers.clear()
    }

    private fun update(list: List<MediaController>?) {
        val valid = list.orEmpty()
        val tokens = valid.map { it.sessionToken }.toSet()
        callbacks.entries.removeAll { (token, cb) ->
            if (token in tokens) return@removeAll false
            controllers.find { it.sessionToken == token }?.let {
                try {
                    it.unregisterCallback(cb)
                } catch (_: Exception) {
                }
            }
            true
        }
        controllers.removeAll { it.sessionToken !in tokens }
        valid.forEach { controller ->
            if (callbacks.containsKey(controller.sessionToken)) return@forEach
            val cb = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) = schedule()
                override fun onMetadataChanged(metadata: MediaMetadata?) = schedule()
                override fun onSessionDestroyed() = schedule()
            }
            try {
                controller.registerCallback(cb, handler)
                callbacks[controller.sessionToken] = cb
                controllers.add(controller)
            } catch (_: Exception) {
            }
        }
        schedule()
    }

    private fun schedule() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastChange < DEBOUNCE_MS) return
        lastChange = now
        handler.removeCallbacks(debounced)
        handler.postDelayed(debounced, DEBOUNCE_MS)
    }

    companion object {
        private const val DEBOUNCE_MS = 400L
        private val DISLIKE_WORDS = listOf("dislike", "thumbsdown", "thumbs down", "thumb_down", "thumbs_down")
        private val LIKE_WORDS = listOf(
            "like", "heart", "favorite", "favourite", "love", "thumbsup", "thumbs up", "thumb_up", "thumbs_up",
            "add to collection", "add to library", "save to", "saved", "in your library",
            "remove from collection", "remove from library", "remove from favorites", "unfavorite", "收藏",
        )
        private val NOT_LIKE_WORDS = listOf("playlist", "queue")
        private val LIKED_WORDS = listOf("unheart", "unlike", "unfavorite", "undo like", "remove like", "remove from", "取消收藏")
        private const val MEDIA3_ICON_EXTRA = "androidx.media3.session.EXTRAS_KEY_COMMAND_BUTTON_ICON_COMPAT"
        private val MEDIA3_FILLED_LIKE_ICONS = setOf(0xfe87d, 0xfe8dc, 0xfe838)
        private val actionIcons = LruCache<String, Bitmap>(32)
        private val iconNames = LruCache<String, String>(32)

        fun position(controller: MediaController): Float {
            val state = controller.playbackState ?: return 0f
            val duration = controller.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
            if (duration <= 0L) return 0f
            val elapsed = if (state.state == PlaybackState.STATE_PLAYING) {
                (SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) * state.playbackSpeed
            } else {
                0f
            }
            return ((state.position + elapsed) / duration.toFloat()).coerceIn(0f, 1f)
        }

        fun positionMs(controller: MediaController): Long {
            val state = controller.playbackState ?: return 0L
            val elapsed = if (state.state == PlaybackState.STATE_PLAYING) {
                (SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) * state.playbackSpeed
            } else {
                0f
            }
            return (state.position + elapsed).toLong().coerceAtLeast(0L)
        }

        fun canSeek(controller: MediaController): Boolean {
            val actions = controller.playbackState?.actions ?: return false
            val duration = controller.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
            return duration > 0L && actions and PlaybackState.ACTION_SEEK_TO != 0L
        }

        fun seekTo(controller: MediaController, fraction: Float) {
            val duration = controller.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: return
            if (duration <= 0L) return
            controller.transportControls.seekTo((duration * fraction.coerceIn(0f, 1f)).toLong())
        }

        fun isLiked(context: Context, controller: MediaController): Boolean {
            try {
                if (hasFilledLikeIcon(context, controller)) return true
                val rating = controller.metadata?.getRating(MediaMetadata.METADATA_KEY_USER_RATING)
                if (rating != null && rating.isRated) {
                    val liked = rating.hasHeart() || rating.isThumbUp ||
                        (rating.ratingStyle == Rating.RATING_PERCENTAGE && rating.percentRating >= 50)
                    if (liked) return true
                }
                controller.playbackState?.customActions?.forEach { action ->
                    val name = action.name?.toString().orEmpty()
                    if (NOT_LIKE_WORDS.none { name.contains(it, true) } && LIKED_WORDS.any { name.contains(it, true) }) {
                        return true
                    }
                }
            } catch (_: Exception) {
            }
            return false
        }

        // Some apps keep one action name and only swap the icon
        fun hasFilledLikeIcon(context: Context, controller: MediaController): Boolean =
            controller.playbackState?.customActions.orEmpty().any { action ->
                if (!isLikeAction(action)) return@any false
                if (action.extras?.getInt(MEDIA3_ICON_EXTRA) in MEDIA3_FILLED_LIKE_ICONS) return@any true
                val name = iconName(context, controller.packageName, action.icon)
                name.contains("filled", true) && !name.contains("unfilled", true)
            }

        private fun iconName(context: Context, packageName: String, resId: Int): String {
            val key = "$packageName:$resId"
            iconNames.get(key)?.let { return it }
            return try {
                context.packageManager.getResourcesForApplication(packageName).getResourceEntryName(resId)
                    .also { iconNames.put(key, it) }
            } catch (_: Exception) {
                ""
            }
        }

        fun isLikeAction(action: PlaybackState.CustomAction): Boolean {
            val text = "${action.name} ${action.action}"
            if (DISLIKE_WORDS.any { text.contains(it, true) } || NOT_LIKE_WORDS.any { action.name.contains(it, true) }) return false
            return LIKE_WORDS.any { text.contains(it, true) }
        }

        fun actionIcon(context: Context, packageName: String, resId: Int): Bitmap? {
            val key = "$packageName:$resId"
            actionIcons.get(key)?.let { return it }
            return try {
                Icon.createWithResource(packageName, resId).loadDrawable(context)
                    ?.let { AppUtil.drawableToBitmap(it) }
                    ?.also { actionIcons.put(key, it) }
            } catch (_: Exception) {
                null
            }
        }

        fun appIcon(context: Context, packageName: String): Bitmap? = try {
            AppUtil.drawableToBitmap(AppIconUtil.islandAppIcon(context, packageName))
        } catch (_: Exception) {
            null
        }

        fun artwork(context: Context, metadata: MediaMetadata?): Bitmap? {
            metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)?.let { return it }
            metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)?.let { return it }
            metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)?.let { return it }
            val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            if (!title.isNullOrBlank()) {
                val hash = abs("${title}_$artist".hashCode().toLong())
                NotificationListener.getCachedBitmap(hash)?.let { return it }
                decode(File(context.cacheDir, "art_$hash.png"))?.let { return it }
            }
            NotificationListener.getLatestArtBitmap()?.let { return it }
            return decode(File(context.cacheDir, "temp_album_art.png"))
        }

        private fun decode(file: File): Bitmap? = if (file.exists()) {
            try {
                BitmapFactory.decodeFile(file.absolutePath)
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
    }
}
