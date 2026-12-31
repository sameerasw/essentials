package com.sameerasw.essentials.services.handlers

import com.sameerasw.island.plugins.media.MediaSessionSource
import com.sameerasw.island.service.IslandNotificationListener
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.WindowManager
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.services.LiveWallpaperService
import com.sameerasw.essentials.services.NotificationListener
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LockWallpaperAlbumArtHandler(
    private val context: Context,
) {
    var onLockWallpaperRestored: (() -> Unit)? = null

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private val repository by lazy { SettingsRepository(context) }
    private val runtimeState by lazy { context.getSharedPreferences(RUNTIME_STATE_PREFS, Context.MODE_PRIVATE) }

    private var mediaSessionManager: MediaSessionManager? = null
    private val callbacks = mutableMapOf<MediaSession.Token, Pair<MediaController, MediaController.Callback>>()
    private var isMediaListenerRegistered = false
    private var isReceiverRegistered = false
    private var lastSharedArtKey: String? = null
    private var lastSharedArt: Bitmap? = null
    private var lastSelfWallpaperSetAt = 0L
    private var shareJob: Job? = null

    private val evaluateRunnable = Runnable { evaluate() }

    private val activeSessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers -> trackControllers(controllers) }

    private val wallpaperChangeReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context?,
                intent: Intent?,
            ) {
                onSystemWallpaperChanged()
            }
        }

    private val wallpaperColorsListener =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            WallpaperManager.OnColorsChangedListener { _, _ -> onSystemWallpaperChanged() }
        } else {
            null
        }

    fun init() {
        updateState()
    }

    fun updateState() {
        if (isActive()) {
            registerWallpaperChangeListeners()
            registerMediaSessionListener()
            scheduleEvaluate()
        } else {
            unregisterMediaSessionListener()
            unregisterWallpaperChangeListeners()
            restoreLockWallpaper()
        }
    }

    fun destroy() {
        handler.removeCallbacks(evaluateRunnable)
        unregisterMediaSessionListener()
        unregisterWallpaperChangeListeners()
        shareJob?.cancel()
    }

    private fun isActive(): Boolean =
        repository.getBoolean(SettingsRepository.KEY_WALLPAPER_ALBUM_ART_LOCK, false) &&
            !isEssentialsLiveWallpaperActive()

    // the live wallpaper shows album art itself, so a still lock wallpaper must never be pushed over it
    private fun isEssentialsLiveWallpaperActive(): Boolean =
        try {
            WallpaperManager.getInstance(context).wallpaperInfo?.component ==
                ComponentName(context, LiveWallpaperService::class.java)
        } catch (_: Exception) {
            false
        }

    private fun excludedPackages(): Set<String> =
        repository
            .loadWallpaperMediaExcludedApps()
            .filter { it.isEnabled }
            .map { it.packageName }
            .toSet()

    private fun scheduleEvaluate() {
        handler.removeCallbacks(evaluateRunnable)
        handler.postDelayed(evaluateRunnable, EVALUATE_DEBOUNCE_MS)
    }

    private fun evaluate() {
        if (!isActive()) {
            restoreLockWallpaper()
            return
        }
        val excluded = excludedPackages()
        val playing =
            callbacks.values
                .map { it.first }
                .firstOrNull { it.packageName !in excluded && it.playbackState?.state == PlaybackState.STATE_PLAYING }
        if (playing == null) {
            restoreLockWallpaper()
            return
        }
        val metadata = playing.metadata
        scope.launch(Dispatchers.IO) {
            val art = extractMediaArtwork(metadata)
            withContext(Dispatchers.Main) {
                if (art != null) shareArtWithLockScreen(art, metadata)
            }
        }
    }

    private fun trackControllers(controllers: List<MediaController>?) {
        handler.post {
            val current = controllers.orEmpty()
            val tokens = current.map { it.sessionToken }.toSet()
            val iterator = callbacks.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (entry.key !in tokens) {
                    try {
                        entry.value.first.unregisterCallback(entry.value.second)
                    } catch (_: Exception) {
                    }
                    iterator.remove()
                }
            }
            for (controller in current) {
                if (callbacks.containsKey(controller.sessionToken)) continue
                val callback =
                    object : MediaController.Callback() {
                        override fun onPlaybackStateChanged(state: PlaybackState?) = scheduleEvaluate()

                        override fun onMetadataChanged(metadata: MediaMetadata?) = scheduleEvaluate()

                        override fun onSessionDestroyed() {
                            handler.post {
                                try {
                                    controller.unregisterCallback(this)
                                } catch (_: Exception) {
                                }
                                callbacks.remove(controller.sessionToken)
                                scheduleEvaluate()
                            }
                        }
                    }
                try {
                    controller.registerCallback(callback, handler)
                    callbacks[controller.sessionToken] = controller to callback
                } catch (_: Exception) {
                }
            }
            scheduleEvaluate()
        }
    }

    private fun registerMediaSessionListener() {
        if (isMediaListenerRegistered) return
        try {
            val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
            mediaSessionManager = msm
            val component = ComponentName(context, NotificationListener::class.java)
            msm.addOnActiveSessionsChangedListener(activeSessionsListener, component)
            isMediaListenerRegistered = true
            trackControllers(msm.getActiveSessions(component))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register media session listener", e)
        }
    }

    private fun unregisterMediaSessionListener() {
        handler.removeCallbacks(evaluateRunnable)
        if (!isMediaListenerRegistered) return
        try {
            mediaSessionManager?.removeOnActiveSessionsChangedListener(activeSessionsListener)
        } catch (_: Exception) {
        }
        callbacks.values.forEach { (controller, callback) ->
            try {
                controller.unregisterCallback(callback)
            } catch (_: Exception) {
            }
        }
        callbacks.clear()
        isMediaListenerRegistered = false
    }

    private fun registerWallpaperChangeListeners() {
        if (isReceiverRegistered) return
        try {
            val filter = IntentFilter(Intent.ACTION_WALLPAPER_CHANGED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(wallpaperChangeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(wallpaperChangeReceiver, filter)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                wallpaperColorsListener?.let { WallpaperManager.getInstance(context).addOnColorsChangedListener(it, handler) }
            }
            isReceiverRegistered = true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register wallpaper change listeners", e)
        }
    }

    private fun unregisterWallpaperChangeListeners() {
        if (!isReceiverRegistered) return
        try {
            context.unregisterReceiver(wallpaperChangeReceiver)
        } catch (_: Exception) {
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            wallpaperColorsListener?.let {
                try {
                    WallpaperManager.getInstance(context).removeOnColorsChangedListener(it)
                } catch (_: Exception) {
                }
            }
        }
        isReceiverRegistered = false
    }

    private fun onSystemWallpaperChanged() {
        if (System.currentTimeMillis() - lastSelfWallpaperSetAt < SELF_WALLPAPER_CHANGE_WINDOW_MS) return
        if (runtimeState.getInt(KEY_LOCK_BACKUP_STATE, LOCK_BACKUP_NONE) != LOCK_BACKUP_NONE) {
            clearLockBackup()
            lastSharedArtKey = null
        }
        if (isEssentialsLiveWallpaperActive()) updateState()
    }

    private fun extractMediaArtwork(metadata: MediaMetadata?): Bitmap? {
        metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)?.let { return it }
        metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)?.let { return it }
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
        if (!title.isNullOrBlank()) {
            val hash = kotlin.math.abs("${title}_$artist".hashCode().toLong())
            IslandNotificationListener.getCachedBitmap(hash)?.let { return it }
            val artFile = File(context.cacheDir, "art_$hash.png")
            if (artFile.exists()) {
                try {
                    BitmapFactory.decodeFile(artFile.absolutePath)?.let { return it }
                } catch (_: Exception) {
                }
            }
        }
        return MediaSessionSource.embeddedArtwork(metadata)
    }

    private fun shareArtWithLockScreen(
        art: Bitmap,
        metadata: MediaMetadata?,
    ) {
        if (!isActive()) return
        val key =
            "${metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)}|" +
                "${metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)}|" +
                "${metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM)}"
        if (key == lastSharedArtKey && MediaSessionSource.sameArtwork(art, lastSharedArt)) return
        lastSharedArtKey = key
        lastSharedArt = art
        shareJob?.cancel()
        shareJob =
            scope.launch(Dispatchers.IO) {
                try {
                    val wallpaperManager = WallpaperManager.getInstance(context)
                    backupLockWallpaper(wallpaperManager)
                    val rendered = loadHighResArt(metadata)?.takeIf { it.width * it.height > art.width * art.height } ?: art
                    val aligned = centerCropToScreen(rendered)
                    lastSelfWallpaperSetAt = System.currentTimeMillis()
                    wallpaperManager.setBitmap(aligned, null, true, WallpaperManager.FLAG_LOCK)
                    lastSelfWallpaperSetAt = System.currentTimeMillis()
                } catch (e: Throwable) {
                    Log.e(TAG, "Failed to share art with lock screen", e)
                    lastSharedArtKey = null
                }
            }
    }

    private fun backupLockWallpaper(wallpaperManager: WallpaperManager) {
        if (runtimeState.getInt(KEY_LOCK_BACKUP_STATE, LOCK_BACKUP_NONE) != LOCK_BACKUP_NONE) return
        val lockId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) wallpaperManager.getWallpaperId(WallpaperManager.FLAG_LOCK) else -1
        if (lockId <= 0) {
            runtimeState.edit().putInt(KEY_LOCK_BACKUP_STATE, LOCK_BACKUP_SYSTEM).apply()
            return
        }
        val original = drawableToBitmap(wallpaperManager.getDrawable(WallpaperManager.FLAG_LOCK)) ?: return
        File(context.filesDir, LOCK_BACKUP_FILE_NAME).outputStream().use {
            original.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        runtimeState.edit().putInt(KEY_LOCK_BACKUP_STATE, LOCK_BACKUP_FILE).apply()
    }

    private fun restoreLockWallpaper() {
        val state = runtimeState.getInt(KEY_LOCK_BACKUP_STATE, LOCK_BACKUP_NONE)
        if (state == LOCK_BACKUP_NONE) return
        shareJob?.cancel()
        lastSharedArtKey = null
        if (isEssentialsLiveWallpaperActive()) {
            clearLockBackup()
            return
        }
        scope.launch(Dispatchers.IO) {
            try {
                val wallpaperManager = WallpaperManager.getInstance(context)
                val file = File(context.filesDir, LOCK_BACKUP_FILE_NAME)
                lastSelfWallpaperSetAt = System.currentTimeMillis()
                if (state == LOCK_BACKUP_FILE && file.exists()) {
                    val bitmap = BitmapFactory.decodeFile(file.absolutePath)
                    if (bitmap != null) wallpaperManager.setBitmap(bitmap, null, true, WallpaperManager.FLAG_LOCK)
                } else if (state == LOCK_BACKUP_SYSTEM) {
                    wallpaperManager.clear(WallpaperManager.FLAG_LOCK)
                }
                lastSelfWallpaperSetAt = System.currentTimeMillis()
                clearLockBackup()
                withContext(Dispatchers.Main) { onLockWallpaperRestored?.invoke() }
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to restore lock wallpaper", e)
            }
        }
    }

    private fun clearLockBackup() {
        File(context.filesDir, LOCK_BACKUP_FILE_NAME).delete()
        runtimeState.edit().putInt(KEY_LOCK_BACKUP_STATE, LOCK_BACKUP_NONE).apply()
    }

    private fun loadHighResArt(metadata: MediaMetadata?): Bitmap? {
        val uriKeys =
            listOf(
                MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
                MediaMetadata.METADATA_KEY_ART_URI,
                MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI,
            )
        for (key in uriKeys) {
            val uri = metadata?.getString(key)?.takeIf { it.isNotBlank() } ?: continue
            val parsed = android.net.Uri.parse(uri)
            if (parsed.scheme != "content" && parsed.scheme != "file") continue
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(parsed)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) continue
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= 1440 && bounds.outHeight / (sample * 2) >= 1440) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(parsed)?.use { BitmapFactory.decodeStream(it, null, opts) }
                    ?.let { return it }
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun centerCropToScreen(src: Bitmap): Bitmap {
        val bounds = (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).currentWindowMetrics.bounds
        val w = bounds.width()
        val h = bounds.height()
        val scale = maxOf(w.toFloat() / src.width, h.toFloat() / src.height)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG or android.graphics.Paint.DITHER_FLAG)
        val matrix =
            android.graphics.Matrix().apply {
                setScale(scale, scale)
                postTranslate((w - src.width * scale) / 2f, (h - src.height * scale) / 2f)
            }
        val canvas = Canvas(out)
        canvas.drawBitmap(src, matrix, paint)

        val shade = darkAccentShade(src)
        val fadeHeight = h * 0.4f
        val fadePaint = android.graphics.Paint()
        fadePaint.shader = android.graphics.LinearGradient(0f, 0f, 0f, fadeHeight, shade, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w.toFloat(), fadeHeight, fadePaint)
        fadePaint.shader =
            android.graphics.LinearGradient(0f, h - fadeHeight, 0f, h.toFloat(), Color.TRANSPARENT, shade, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, h - fadeHeight, w.toFloat(), h.toFloat(), fadePaint)
        return out
    }

    private fun darkAccentShade(bitmap: Bitmap): Int {
        val palette =
            try {
                androidx.palette.graphics.Palette.from(bitmap).maximumColorCount(24).generate()
            } catch (_: Exception) {
                null
            }
        val accent =
            palette?.vibrantSwatch?.rgb
                ?: palette?.lightVibrantSwatch?.rgb
                ?: palette?.dominantSwatch?.rgb
                ?: palette?.mutedSwatch?.rgb
                ?: Color.BLACK
        val hsv = FloatArray(3)
        Color.colorToHSV(accent, hsv)
        hsv[1] = hsv[1].coerceIn(0.6f, 1f)
        hsv[2] = (hsv[2] * 0.65f).coerceIn(0.4f, 0.65f)
        return Color.HSVToColor(hsv)
    }

    private fun drawableToBitmap(drawable: Drawable?): Bitmap? {
        if (drawable == null) return null
        if (drawable is BitmapDrawable && drawable.bitmap != null) return drawable.bitmap
        val width = if (drawable.intrinsicWidth in 1..2560) drawable.intrinsicWidth else 1080
        val height = if (drawable.intrinsicHeight in 1..3200) drawable.intrinsicHeight else 2400
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    companion object {
        private const val TAG = "LockWallpaperAlbumArt"
        const val RUNTIME_STATE_PREFS = "aod_wallpaper_runtime_state"
        const val KEY_LOCK_BACKUP_STATE = "lock_wallpaper_backup_state"
        const val LOCK_BACKUP_NONE = 0
        const val LOCK_BACKUP_FILE = 1
        const val LOCK_BACKUP_SYSTEM = 2
        const val LOCK_BACKUP_FILE_NAME = "lock_wallpaper_backup.png"
        private const val SELF_WALLPAPER_CHANGE_WINDOW_MS = 5000L
        private const val EVALUATE_DEBOUNCE_MS = 1000L
    }
}
