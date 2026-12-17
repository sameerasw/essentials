/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Media Chip
 * File: MediaChipController.kt
 * Description: Watches media sessions and shows the media chip on new tracks and resume.
 */

package com.sameerasw.essentials.mediachip

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.HapticFeedbackType
import com.sameerasw.essentials.services.NotificationListener
import com.sameerasw.essentials.utils.HapticUtil

object MediaChipController {
    private const val SETTLE_MS = 500L
    private const val COOLDOWN_MS = 1500L

    private val handler = Handler(Looper.getMainLooper())
    private var context: Context? = null
    private var settings: SettingsRepository? = null
    private var sessionManager: MediaSessionManager? = null
    private val callbacks = mutableMapOf<MediaSession.Token, Pair<MediaController, MediaController.Callback>>()
    private var running = false
    private var baselined = false
    private var wasPlaying = false
    private var lastKey: String? = null
    private var lastShownAt = 0L

    private val evaluateRunnable = Runnable { evaluate() }

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers -> updateControllers(controllers) }

    private val prefListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == SettingsRepository.KEY_MEDIA_CHIP_ENABLED) handler.post { sync() }
        }

    fun attach(service: Context) {
        if (context != null) return
        context = service
        settings = SettingsRepository(service).also { it.registerOnSharedPreferenceChangeListener(prefListener) }
        sessionManager = service.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        sync()
    }

    fun detach() {
        stop()
        settings?.unregisterOnSharedPreferenceChangeListener(prefListener)
        settings = null
        sessionManager = null
        context = null
    }

    private fun sync() {
        if (settings?.isMediaChipEnabled() == true) start() else stop()
    }

    private fun start() {
        val ctx = context ?: return
        val manager = sessionManager ?: return
        if (running) return
        val component = ComponentName(ctx, NotificationListener::class.java)
        try {
            manager.addOnActiveSessionsChangedListener(sessionsListener, component, handler)
            running = true
            baselined = false
            wasPlaying = false
            lastKey = null
            updateControllers(manager.getActiveSessions(component))
        } catch (_: SecurityException) {
            running = false
        }
    }

    private fun stop() {
        if (!running) return
        handler.removeCallbacks(evaluateRunnable)
        try {
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (_: Exception) {
        }
        callbacks.values.forEach { (controller, callback) ->
            try {
                controller.unregisterCallback(callback)
            } catch (_: Exception) {
            }
        }
        callbacks.clear()
        running = false
    }

    private fun updateControllers(controllers: List<MediaController>?) {
        val current = controllers.orEmpty()
        val tokens = current.map { it.sessionToken }.toSet()
        callbacks.keys.filter { it !in tokens }.forEach { token ->
            callbacks.remove(token)?.let { (controller, callback) ->
                try {
                    controller.unregisterCallback(callback)
                } catch (_: Exception) {
                }
            }
        }
        current.filter { it.sessionToken !in callbacks }.forEach { controller ->
            val callback =
                object : MediaController.Callback() {
                    override fun onPlaybackStateChanged(state: PlaybackState?) = scheduleEvaluate()

                    override fun onMetadataChanged(metadata: MediaMetadata?) = scheduleEvaluate()

                    override fun onSessionDestroyed() {
                        callbacks.remove(controller.sessionToken)
                        scheduleEvaluate()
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

    // Metadata often lands just after the playback state, so wait for it to settle
    private fun scheduleEvaluate() {
        handler.removeCallbacks(evaluateRunnable)
        handler.postDelayed(evaluateRunnable, SETTLE_MS)
    }

    private fun evaluate() {
        val ctx = context ?: return
        val repo = settings ?: return
        val excluded = repo.loadIslandMediaExcludedApps().filter { it.isEnabled }.map { it.packageName }.toSet()
        val playing =
            callbacks.values
                .map { it.first }
                .firstOrNull { it.packageName !in excluded && it.playbackState?.state == PlaybackState.STATE_PLAYING }
        val first = !baselined
        baselined = true

        if (playing == null) {
            wasPlaying = false
            return
        }
        val metadata = playing.metadata
        val title =
            metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)?.takeIf { it.isNotBlank() }
        if (title == null) return
        val key = "${playing.packageName}|$title|${metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)}"
        val isNewTrack = key != lastKey
        val resumed = !wasPlaying && !isNewTrack
        wasPlaying = true
        lastKey = key
        if (first) return

        val wanted =
            (isNewTrack && repo.getBoolean(SettingsRepository.KEY_MEDIA_CHIP_NEW_TRACK, true)) ||
                (resumed && repo.getBoolean(SettingsRepository.KEY_MEDIA_CHIP_RESUME, true))
        if (!wanted) return
        val interactive = ctx.getSystemService(PowerManager::class.java)?.isInteractive ?: false
        val now = SystemClock.elapsedRealtime()
        if (!interactive || now - lastShownAt < COOLDOWN_MS) return
        lastShownAt = now
        if (repo.getBoolean(SettingsRepository.KEY_MEDIA_CHIP_HAPTICS, true)) {
            HapticUtil.performHapticForService(ctx, HapticFeedbackType.CLICK)
        }
        val seconds = repo.getInt(SettingsRepository.KEY_MEDIA_CHIP_DURATION, SettingsRepository.MEDIA_CHIP_DEFAULT_DURATION)
        MediaChip.show(ctx, playing.packageName, title, seconds * 1000L)
    }
}
