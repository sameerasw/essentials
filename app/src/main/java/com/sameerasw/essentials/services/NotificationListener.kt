/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Background Services & Receivers
 * File: NotificationListener.kt
 * Description: Background service component for NotificationListener.kt.
 */

package com.sameerasw.essentials.services

import com.sameerasw.essentials.liveupdates.LiveUpdatesEngine
import com.sameerasw.essentials.mediachip.MediaChipController
import com.sameerasw.essentials.R
import com.sameerasw.essentials.utils.AppIconUtil
import android.graphics.drawable.Icon
import android.content.pm.LauncherApps
import com.sameerasw.essentials.domain.controller.HilightController
import com.sameerasw.essentials.domain.controller.HilightProgressTracker
import com.sameerasw.essentials.utils.PriorityModeUtil
import com.sameerasw.essentials.utils.DeviceUtils
import com.sameerasw.essentials.utils.notification.NotificationRepostFilter
import com.sameerasw.essentials.utils.chronometer.ChronometerRepository
import com.sameerasw.essentials.utils.call.CallNotificationParser
import com.sameerasw.essentials.utils.call.CallStateRepository
import android.app.Notification
import android.app.NotificationManager
import android.app.Person
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.annotation.RequiresApi
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.HapticFeedbackType
import com.sameerasw.essentials.domain.MapsState
import com.sameerasw.essentials.data.repository.NotificationCategoryStore
import com.sameerasw.essentials.domain.model.ActiveNotificationAlert
import com.sameerasw.essentials.domain.model.DashConfig
import com.sameerasw.essentials.domain.model.NotificationActionItem
import com.sameerasw.essentials.domain.model.NotificationCategory
import com.sameerasw.essentials.domain.model.NotificationLightingColorMode
import com.sameerasw.essentials.domain.model.NotificationLightingSide
import com.sameerasw.essentials.domain.model.NavigationNotificationData
import com.sameerasw.essentials.domain.model.NavigationParser
import com.sameerasw.essentials.domain.model.ProgressNotificationData
import com.sameerasw.essentials.domain.model.RippleConfig
import com.sameerasw.essentials.island.plugins.notifications.OtpExtractor
import com.sameerasw.essentials.services.receivers.FlashlightActionReceiver
import com.sameerasw.essentials.services.tiles.ScreenOffAccessibilityService
import com.sameerasw.essentials.services.widgets.PixelSearchbarWidget
import com.sameerasw.essentials.utils.AppColorUtil
import com.sameerasw.essentials.utils.AppUtil
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.PermissionUtils
import com.sameerasw.essentials.utils.overlay.fromPrefs
import com.sameerasw.essentials.utils.overlay.writeTo
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.io.File
import java.io.FileOutputStream

class NotificationListener : NotificationListenerService() {
    interface ProgressNotificationListener {
        fun onProgressNotificationUpdated(data: ProgressNotificationData?)

        fun onProgressNotificationsUpdated(all: List<ProgressNotificationData>) {}
    }

    interface NavigationNotificationListener {
        fun onNavigationNotificationUpdated(data: NavigationNotificationData?)
    }

    interface NotificationAlertListener {
        fun onNotificationAlertPosted(alert: ActiveNotificationAlert)
        fun onNotificationAlertRemoved(key: String)
        fun onNotificationAlertsInvalidated() {}
    }

    companion object {
        private const val MAX_CONTENT_IMAGE_PX = 1080
        private const val PROGRESS_REFRESH_DEBOUNCE_MS = 250L
        private const val DND_RERANK_DELAY_MS = 1000L
        const val FAKE_LIVE_UPDATE_TAG = "fake_live_update"
        private const val EXTRA_SHORT_CRITICAL_TEXT = "android.shortCriticalText"
        private val OTP_SKIPPED_CATEGORIES = setOf(
            Notification.CATEGORY_CALL,
            Notification.CATEGORY_TRANSPORT,
            Notification.CATEGORY_PROGRESS,
            Notification.CATEGORY_NAVIGATION,
            Notification.CATEGORY_ALARM,
            Notification.CATEGORY_STOPWATCH,
            Notification.CATEGORY_SERVICE,
            Notification.CATEGORY_SYSTEM,
            Notification.CATEGORY_STATUS,
            Notification.CATEGORY_WORKOUT,
        )

        const val ACTION_LIKE_CURRENT_SONG = "com.sameerasw.essentials.ACTION_LIKE_CURRENT_SONG"
        const val EXTRA_LIKE_TARGET_PACKAGE = "like_target_package"
        const val ACTION_REQUEST_AMBIENT_GLANCE =
            "com.sameerasw.essentials.ACTION_REQUEST_AMBIENT_GLANCE"

        @Volatile
        private var latestProgress: List<ProgressNotificationData> = emptyList()

        @Volatile
        private var latestNavigation: NavigationNotificationData? = null

        private var latestArtBitmap: Bitmap? = null
        private var latestArtHash: Long = -1L

        var instance: NotificationListener? = null

        private val progressListeners = mutableListOf<ProgressNotificationListener>()
        private val alertListeners = mutableListOf<NotificationAlertListener>()
        private val navigationListeners = mutableListOf<NavigationNotificationListener>()

        fun addNavigationNotificationListener(listener: NavigationNotificationListener) {
            synchronized(navigationListeners) {
                if (!navigationListeners.contains(listener)) navigationListeners.add(listener)
            }
        }

        fun removeNavigationNotificationListener(listener: NavigationNotificationListener) {
            synchronized(navigationListeners) { navigationListeners.remove(listener) }
        }

        fun notifyNavigationListeners(data: NavigationNotificationData?) {
            latestNavigation = data
            val listenersCopy = synchronized(navigationListeners) { navigationListeners.toList() }
            listenersCopy.forEach { it.onNavigationNotificationUpdated(data) }
        }

        fun getLatestNavigationNotification(): NavigationNotificationData? = latestNavigation

        fun addNotificationAlertListener(listener: NotificationAlertListener) {
            synchronized(alertListeners) {
                if (!alertListeners.contains(listener)) {
                    alertListeners.add(listener)
                }
            }
        }

        fun removeNotificationAlertListener(listener: NotificationAlertListener) {
            synchronized(alertListeners) {
                alertListeners.remove(listener)
            }
        }

        fun notifyAlertPosted(alert: ActiveNotificationAlert) {
            val listenersCopy = synchronized(alertListeners) { alertListeners.toList() }
            listenersCopy.forEach { it.onNotificationAlertPosted(alert) }
        }

        fun notifyAlertRemoved(key: String) {
            val listenersCopy = synchronized(alertListeners) { alertListeners.toList() }
            listenersCopy.forEach { it.onNotificationAlertRemoved(key) }
        }

        fun notifyAlertsInvalidated() {
            val listenersCopy = synchronized(alertListeners) { alertListeners.toList() }
            listenersCopy.forEach { it.onNotificationAlertsInvalidated() }
        }

        fun dismissSilentNotifications() {
            val listener = instance ?: return
            runCatching {
                listener.activeNotifications?.forEach { sbn ->
                    if (sbn.isClearable && !sbn.isOngoing && listener.isSilentNotification(sbn)) listener.cancelNotification(sbn.key)
                }
            }
        }

        fun dismissNotification(key: String) {
            try {
                instance?.cancelNotification(key)
            } catch (_: Exception) {}
        }

        fun addProgressNotificationListener(listener: ProgressNotificationListener) {
            synchronized(progressListeners) {
                if (!progressListeners.contains(listener)) {
                    progressListeners.add(listener)
                }
            }
        }

        fun removeProgressNotificationListener(listener: ProgressNotificationListener) {
            synchronized(progressListeners) {
                progressListeners.remove(listener)
            }
        }

        fun notifyProgressListeners(all: List<ProgressNotificationData>) {
            latestProgress = all
            val listenersCopy = synchronized(progressListeners) { progressListeners.toList() }
            val latest = all.firstOrNull()
            listenersCopy.forEach {
                it.onProgressNotificationUpdated(latest)
                it.onProgressNotificationsUpdated(all)
            }
        }

        fun getLatestProgressNotification(): ProgressNotificationData? = latestProgress.firstOrNull()

        fun getProgressNotifications(): List<ProgressNotificationData> = latestProgress

        fun getCachedBitmap(hash: Long): Bitmap? = if (latestArtHash == hash) latestArtBitmap else null

        fun getLatestArtBitmap(): Bitmap? = latestArtBitmap

        fun getUnreadPackages(): List<String> =
            instance
                ?.unreadNotifications
                ?.values
                ?.distinct()
                ?.toList() ?: emptyList()

        fun clearUnreadNotifications() {
            instance?.unreadNotifications?.clear()
        }

        fun isScreenCaptureActive(): Boolean {
            val activeNotifs = instance?.safeActiveNotifications() ?: return false
            for (sbn in activeNotifs) {
                if (isOngoingScreenCaptureNotification(sbn)) {
                    return true
                }
            }
            return false
        }

        fun isOngoingScreenCaptureNotification(sbn: StatusBarNotification): Boolean {
            val notif = sbn.notification
            val isOngoing = sbn.isOngoing || (notif.flags and Notification.FLAG_ONGOING_EVENT) != 0
            if (!isOngoing) return false

            val pkg = sbn.packageName.lowercase()
            val channelId = notif.channelId?.lowercase() ?: ""
            val tag = (sbn.tag ?: "").lowercase()

            val isCapturePkg =
                pkg == "com.android.systemui" ||
                    pkg == "android" ||
                    pkg.contains("screenrecord") ||
                    pkg.contains("screencast")

            val isCaptureChannelOrTag =
                channelId.contains("screen_record") ||
                    channelId.contains("screenrecord") ||
                    channelId.contains("screen_cast") ||
                    channelId.contains("cast") ||
                    tag.contains("screenrecord") ||
                    tag.contains("cast")

            if (isCapturePkg && isCaptureChannelOrTag) return true

            val title =
                notif.extras
                    ?.getCharSequence(Notification.EXTRA_TITLE)
                    ?.toString()
                    ?.lowercase() ?: ""
            val text =
                notif.extras
                    ?.getCharSequence(Notification.EXTRA_TEXT)
                    ?.toString()
                    ?.lowercase() ?: ""

            return title.contains("screen record") ||
                title.contains("recording screen") ||
                title.contains("screen cast") ||
                title.contains("casting screen") ||
                title.contains("screen share") ||
                title.contains("sharing screen") ||
                text.contains("screen record") ||
                text.contains("recording screen") ||
                text.contains("casting screen")
        }
    }

    private val activeGlanceNotifications = mutableSetOf<String>()
    private val unreadNotifications = mutableMapOf<String, String>() // key -> package name
    private var isScreenLocked = false

    private val likeActionReceiver =
        object : android.content.BroadcastReceiver() {
            override fun onReceive(
                context: Context?,
                intent: Intent?,
            ) {
                if (intent?.action == ACTION_LIKE_CURRENT_SONG) {
                    handleLikeSongAction(intent.getStringExtra(EXTRA_LIKE_TARGET_PACKAGE))
                } else if (intent?.action == ACTION_REQUEST_AMBIENT_GLANCE) {
                    populateActiveUnreadNotifications()
                    handleRequestAmbientGlance()
                } else if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                    isScreenLocked = true
                    populateActiveUnreadNotifications()
                } else if (intent?.action == Intent.ACTION_USER_PRESENT) {
                    isScreenLocked = false
                    unreadNotifications.clear()
                }
            }
        }

    private fun isMediaNotification(sbn: StatusBarNotification): Boolean {
        val category = sbn.notification.category
        if (category == Notification.CATEGORY_TRANSPORT) return true

        val template = sbn.notification.extras.getString(Notification.EXTRA_TEMPLATE)
        return template != null && (template.contains("MediaStyle") || template.contains("DecoratedMediaCustomViewStyle"))
    }

    fun isSilentNotification(
        sbn: StatusBarNotification,
        rankingMap: RankingMap? = null,
    ): Boolean {
        try {
            val map = rankingMap ?: currentRanking
            if (map != null) {
                val ranking = Ranking()
                if (map.getRanking(sbn.key, ranking)) {
                    return ranking.importance < android.app.NotificationManager.IMPORTANCE_DEFAULT
                }
            }
            // Fallback: check notification priority if ranking map is unavailable
            @Suppress("DEPRECATION")
            return sbn.notification.priority < Notification.PRIORITY_DEFAULT
        } catch (_: Exception) {
        }
        return false
    }

    // Do Not Disturb holds this notification back or suppresses its peek; apps and conversations allowed through still pass.
    fun isBlockedByDnd(
        sbn: StatusBarNotification,
        rankingMap: RankingMap? = null,
    ): Boolean {
        val map = rankingMap ?: currentRanking ?: return false
        val ranking = Ranking()
        if (!map.getRanking(sbn.key, ranking)) return false
        val suppressedEffects =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                NotificationManager.Policy.SUPPRESSED_EFFECT_PEEK or
                    NotificationManager.Policy.SUPPRESSED_EFFECT_NOTIFICATION_LIST
            } else {
                0
            }
        val visualSuppressed = suppressedEffects != 0 && ranking.suppressedVisualEffects and suppressedEffects != 0
        return !ranking.matchesInterruptionFilter() || visualSuppressed
    }

    private fun otpCodeOf(sbn: StatusBarNotification): String? {
        if (sbn.notification.category in OTP_SKIPPED_CATEGORIES) return null
        return OtpExtractor.extract(otpSourceText(sbn))
    }

    private fun otpSourceText(sbn: StatusBarNotification): String {
        val extras = sbn.notification.extras ?: return ""
        return listOf(
            Notification.EXTRA_TITLE,
            Notification.EXTRA_TITLE_BIG,
            Notification.EXTRA_TEXT,
            Notification.EXTRA_BIG_TEXT,
        ).mapNotNull { extras.getCharSequence(it)?.toString() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("\n")
    }

    private fun populateActiveUnreadNotifications(active: Array<StatusBarNotification>? = safeActiveNotifications()) {
        unreadNotifications.clear()
        try {
            active?.forEach { sbn ->
                if (!sbn.isOngoing &&
                    sbn.packageName != packageName &&
                    !isMediaNotification(sbn) &&
                    !isSilentNotification(
                        sbn,
                    )
                ) {
                    unreadNotifications[sbn.key] = sbn.packageName
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        scheduleProgressRefresh()
        LiveUpdatesEngine.attach(this)
        MediaChipController.attach(this)
        val initialNotifications = safeActiveNotifications()
        populateActiveUnreadNotifications(initialNotifications)
        try {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            isScreenLocked = !pm.isInteractive

            val filter =
                android.content.IntentFilter().apply {
                    addAction(ACTION_LIKE_CURRENT_SONG)
                    addAction(ACTION_REQUEST_AMBIENT_GLANCE)
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_USER_PRESENT)
                }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(likeActionReceiver, filter, RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(likeActionReceiver, filter)
            }

            // Calls already in progress when the listener (re)connects.
            CallStateRepository.clearNotificationCalls()
            initialNotifications?.filter { CallNotificationParser.isCall(it) && it.packageName != packageName }
                ?.forEach { CallStateRepository.onCallNotificationPosted(applicationContext, it) }
            ChronometerRepository.clear()
            initialNotifications?.filter { it.packageName != packageName && ChronometerRepository.isCandidate(it) }
                ?.forEach { ChronometerRepository.onPosted(applicationContext, it) }
            initialNotifications?.filter { it.packageName != packageName && !isMediaNotification(it) }
                ?.forEach { categoryOf(it, null) }

            // Initial discovery from active notifications
            initialNotifications?.forEach { sbn ->
                val pkg = sbn.packageName
                val isSystem = pkg == "android" || pkg == "com.android.systemui"
                val isMaps = pkg == "com.google.android.apps.maps"

                if (isSystem) {
                    discoverSystemChannel(pkg, sbn.notification.channelId, sbn.user)
                } else if (isMaps) {
                    discoverMapsChannel(sbn.notification.channelId, sbn.user)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun discoverMapsChannel(
        channelId: String?,
        userHandle: android.os.UserHandle,
    ) {
        if (channelId.isNullOrBlank()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val prefs =
                    applicationContext.getSharedPreferences(
                        "essentials_prefs",
                        MODE_PRIVATE,
                    )
                val discoveredJson = prefs.getString("maps_discovered_channels", null)
                val gson = com.google.gson.Gson()
                val discoveredChannels: MutableList<com.sameerasw.essentials.domain.model.MapsChannel> =
                    if (discoveredJson != null) {
                        try {
                            gson
                                .fromJson(
                                    discoveredJson,
                                    Array<com.sameerasw.essentials.domain.model.MapsChannel>::class.java,
                                ).toMutableList()
                        } catch (_: Exception) {
                            mutableListOf()
                        }
                    } else {
                        mutableListOf()
                    }

                if (discoveredChannels.none { it.id == channelId }) {
                    var foundName: String? = null
                    try {
                        val channels =
                            getNotificationChannels("com.google.android.apps.maps", userHandle)
                        val channel = channels.find { it.id == channelId }
                        foundName = channel?.name?.toString()
                    } catch (_: Exception) {
                    }

                    val name =
                        if (!foundName.isNullOrBlank()) {
                            foundName
                        } else {
                            channelId.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }
                        }

                    discoveredChannels.add(
                        com.sameerasw.essentials.domain.model.MapsChannel(
                            channelId,
                            name,
                        ),
                    )
                    prefs
                        .edit()
                        .putString("maps_discovered_channels", gson.toJson(discoveredChannels))
                        .apply()
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun discoverSystemChannel(
        packageName: String,
        channelId: String?,
        userHandle: android.os.UserHandle,
    ) {
        if (channelId.isNullOrBlank()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val prefs =
                    applicationContext.getSharedPreferences(
                        "essentials_prefs",
                        MODE_PRIVATE,
                    )
                val discoveredJson = prefs.getString("snooze_discovered_channels", null)
                val gson = com.google.gson.Gson()
                val discoveredChannels: MutableList<com.sameerasw.essentials.domain.model.SnoozeChannel> =
                    if (discoveredJson != null) {
                        try {
                            gson
                                .fromJson(
                                    discoveredJson,
                                    Array<com.sameerasw.essentials.domain.model.SnoozeChannel>::class.java,
                                ).toMutableList()
                        } catch (_: Exception) {
                            mutableListOf()
                        }
                    } else {
                        mutableListOf()
                    }

                if (discoveredChannels.none { it.id == channelId }) {
                    var foundName: String? = null
                    try {
                        val channels = getNotificationChannels(packageName, userHandle)
                        val channel = channels.find { it.id == channelId }
                        foundName = channel?.name?.toString()
                    } catch (_: Exception) {
                    }

                    val name =
                        if (!foundName.isNullOrBlank()) {
                            foundName
                        } else {
                            channelId.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }
                        }

                    val finalName = if (packageName == "android") name else "[$packageName] $name"

                    discoveredChannels.add(
                        com.sameerasw.essentials.domain.model.SnoozeChannel(
                            channelId,
                            finalName,
                        ),
                    )
                    prefs
                        .edit()
                        .putString("snooze_discovered_channels", gson.toJson(discoveredChannels))
                        .apply()
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun extractBitmap(
        metadata: android.media.MediaMetadata?,
        sbn: StatusBarNotification?,
    ): Bitmap? {
        // 1. Try Metadata bitmaps
        var bitmap = metadata?.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART)
        if (bitmap == null) {
            bitmap = metadata?.getBitmap(android.media.MediaMetadata.METADATA_KEY_ART)
        }

        // 2. Try Notification Large Icon
        if (bitmap == null && sbn != null) {
            val largeIcon = sbn.notification.getLargeIcon()
            if (largeIcon != null) {
                try {
                    val drawable = largeIcon.loadDrawable(this)
                    if (drawable is BitmapDrawable) {
                        bitmap = drawable.bitmap
                    } else if (drawable != null) {
                        bitmap =
                            Bitmap.createBitmap(
                                drawable.intrinsicWidth.coerceAtLeast(1),
                                drawable.intrinsicHeight.coerceAtLeast(1),
                                Bitmap.Config.ARGB_8888,
                            )
                        val canvas = Canvas(bitmap)
                        drawable.setBounds(0, 0, canvas.width, canvas.height)
                        drawable.draw(canvas)
                    }
                } catch (_: Exception) {
                }
            }
        }

        // 3. Try Notification Extra Picture (BigPictureStyle)
        if (bitmap == null && sbn != null) {
            @Suppress("DEPRECATION")
            bitmap = sbn.notification.extras.getParcelable(Notification.EXTRA_PICTURE) as? Bitmap
        }

        // 4. Try Notification Extra Large Icon (Old style)
        if (bitmap == null && sbn != null) {
            @Suppress("DEPRECATION")
            bitmap = sbn.notification.extras.getParcelable(Notification.EXTRA_LARGE_ICON) as? Bitmap
        }

        return bitmap
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        latestProgress = emptyList()
        latestNavigation = null
        LiveUpdatesEngine.detach()
        MediaChipController.detach()
        progressDestroyed = true
        progressHandler.removeCallbacks(progressRefreshRunnable)
        progressExecutor.shutdownNow()
        alertExecutor.shutdownNow()
        alertHandler.removeCallbacksAndMessages(null)
        try {
            unregisterReceiver(likeActionReceiver)
        } catch (_: Exception) {
        }
    }

    private fun handleRequestAmbientGlance() {
        try {
            val mediaSessionManager =
                getSystemService(MEDIA_SESSION_SERVICE) as android.media.session.MediaSessionManager
            val sessions = getMediaSessions(mediaSessionManager)

            val activeSession =
                sessions.firstOrNull {
                    it.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING
                } ?: return

            triggerAmbientGlance(activeSession, "play_pause", bypassInteractiveCheck = true)
        } catch (_: Exception) {
        }
    }

    private fun handleLikeSongAction(targetPackage: String?) {
        try {
            val mediaSessionManager =
                getSystemService(MEDIA_SESSION_SERVICE) as android.media.session.MediaSessionManager
            val sessions = getMediaSessions(mediaSessionManager)

            // Check if toast is enabled
            val prefs =
                getSharedPreferences(
                    SettingsRepository.PREFS_NAME,
                    MODE_PRIVATE,
                )
            val showToast =
                prefs.getBoolean(
                    SettingsRepository.KEY_LIKE_SONG_TOAST_ENABLED,
                    true,
                )

            // STRICT: Only target playing sessions unless a player was picked
            val activeSession =
                sessions.firstOrNull {
                    if (targetPackage != null) {
                        it.packageName == targetPackage
                    } else {
                        it.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING
                    }
                } ?: return

            if (isLikedState(activeSession)) {
                if (showToast) {
                    android.widget.Toast
                        .makeText(
                            applicationContext,
                            applicationContext.getString(R.string.like_song_already_liked),
                            android.widget.Toast.LENGTH_SHORT,
                        ).show()
                }
                triggerAmbientGlance(activeSession, "like", true)
                return
            }

            val playbackState = activeSession.playbackState
            if (playbackState != null) {
                for (action in playbackState.customActions) {
                    val name = action.name.toString()
                    if (name.contains("Dislike", ignoreCase = true) || name.contains("Playlist", ignoreCase = true)) continue
                    val isLike =
                        com.sameerasw.essentials.island.plugins.media.MediaSessionSource.isLikeAction(action) ||
                            name.contains("Like", ignoreCase = true) ||
                            name.contains("Heart", ignoreCase = true) ||
                            name.contains("Favorite", ignoreCase = true) ||
                            name.contains("Love", ignoreCase = true) ||
                            name.contains("ThumbsUp", ignoreCase = true) ||
                            name.contains("Thumbs Up", ignoreCase = true) ||
                            name.contains("Add to collection", ignoreCase = true) ||
                            name.contains("Add to library", ignoreCase = true) ||
                            name.contains("Add to favorites", ignoreCase = true) ||
                            name.contains("Save to", ignoreCase = true)

                    if (isLike) {
                        activeSession.transportControls.sendCustomAction(action, action.extras)
                        if (showToast) {
                            android.widget.Toast
                                .makeText(
                                    applicationContext,
                                    applicationContext.getString(R.string.like_song_liked),
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                        }

                        triggerAmbientGlance(activeSession, "like", true)
                        return
                    }
                }
            }

            val sbn = safeActiveNotifications()?.find { it.packageName == activeSession.packageName }
            if (sbn != null) {
                val actions = sbn.notification.actions
                if (actions != null) {
                    for (action in actions) {
                        val title = action.title?.toString() ?: ""
                        val isLike =
                            title.contains("Like", ignoreCase = true) ||
                                title.contains("Heart", ignoreCase = true) ||
                                title.contains("Favorite", ignoreCase = true) ||
                                title.contains("Love", ignoreCase = true) ||
                                title.contains("ThumbsUp", ignoreCase = true) ||
                                title.contains("Add to", ignoreCase = true) ||
                                title.contains("Save", ignoreCase = true)

                        if (isLike) {
                            action.actionIntent.send()
                            if (showToast) {
                                android.widget.Toast
                                    .makeText(
                                        applicationContext,
                                        applicationContext.getString(R.string.like_song_liked),
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                            }

                            triggerAmbientGlance(activeSession, "like", true)
                            return
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun isLikedState(activeSession: android.media.session.MediaController): Boolean {
        try {
            if (com.sameerasw.essentials.island.plugins.media.MediaSessionSource.hasFilledLikeIcon(this, activeSession)) return true

            // 1. Check Metadata
            val metadata = activeSession.metadata
            if (metadata != null) {
                val rating =
                    metadata.getRating(android.media.MediaMetadata.METADATA_KEY_USER_RATING)
                if (rating != null && rating.isRated) {
                    val isLiked =
                        rating.hasHeart() ||
                            rating.isThumbUp ||
                            (rating.ratingStyle == android.media.Rating.RATING_3_STARS && rating.starRating > 0) ||
                            (rating.ratingStyle == android.media.Rating.RATING_4_STARS && rating.starRating > 0) ||
                            (rating.ratingStyle == android.media.Rating.RATING_5_STARS && rating.starRating > 0) ||
                            (rating.ratingStyle == android.media.Rating.RATING_PERCENTAGE && rating.percentRating >= 50)
                    if (isLiked) return true
                }
            }

            // 2. Check Custom Actions
            val playbackState = activeSession.playbackState
            if (playbackState != null) {
                for (action in playbackState.customActions) {
                    val name = action.name.toString()
                    if (name.contains("Playlist", ignoreCase = true) ||
                        name.contains("Queue", ignoreCase = true) ||
                        name.contains("Dislike", ignoreCase = true) ||
                        name.contains("ThumbsDown", ignoreCase = true)
                    ) {
                        continue
                    }

                    val isAlreadyLikedState =
                        name.contains("Unlike", ignoreCase = true) ||
                            name.contains("Undo like", ignoreCase = true) ||
                            name.contains("Remove like", ignoreCase = true) ||
                            name.contains("Unfavorite", ignoreCase = true) ||
                            name.contains("Unheart", ignoreCase = true) ||
                            name.contains("Remove from collection", ignoreCase = true) ||
                            name.contains("Remove from library", ignoreCase = true) ||
                            name.contains("Remove from favorites", ignoreCase = true) ||
                            name.contains("Saved", ignoreCase = true) ||
                            name.contains("In your library", ignoreCase = true) ||
                            name.contains("In your favorites", ignoreCase = true) ||
                            name.equals("Added", ignoreCase = true)
                    if (isAlreadyLikedState) return true
                }
            }

            // 3. Check Notification Actions
            val notifications = safeActiveNotifications()
            val sbn = notifications?.find { it.packageName == activeSession.packageName }
            if (sbn != null) {
                val actions = sbn.notification.actions
                if (actions != null) {
                    for (action in actions) {
                        val title = action.title?.toString() ?: ""
                        if (title.contains("Playlist", ignoreCase = true) ||
                            title.contains("Queue", ignoreCase = true) ||
                            title.contains("Dislike", ignoreCase = true) ||
                            title.contains("ThumbsDown", ignoreCase = true) ||
                            title.contains("Thumbs Down", ignoreCase = true)
                        ) {
                            continue
                        }

                        val isAlreadyLiked =
                            title.contains("Unlike", ignoreCase = true) ||
                                title.contains("Unheart", ignoreCase = true) ||
                                title.contains("Remove from", ignoreCase = true) ||
                                title.contains("Saved", ignoreCase = true) ||
                                title.contains("In your", ignoreCase = true)
                        if (isAlreadyLiked) return true
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return false
    }

    private data class MediaState(
        val title: String?,
        val artist: String?,
        val isPlaying: Boolean,
        val isLiked: Boolean,
    )

    private val lastMediaStates = mutableMapOf<String, MediaState>()

    private fun triggerAmbientGlance(
        activeSession: android.media.session.MediaController,
        eventType: String,
        isAlreadyLikedOverride: Boolean? = null,
        bypassInteractiveCheck: Boolean = false,
        sbn: StatusBarNotification? = null,
    ) {
        val prefs =
            getSharedPreferences(
                SettingsRepository.PREFS_NAME,
                MODE_PRIVATE,
            )
        val isEnabled =
            prefs.getBoolean(
                SettingsRepository.KEY_AMBIENT_MUSIC_GLANCE_ENABLED,
                false,
            )

        if (isEnabled) {
            // Skip if Android Auto is running
            if (AppUtil.isAndroidAutoRunning(this)) {
                return
            }

            val playbackState = activeSession.playbackState
            val isPlaying =
                playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING

            val metadata = activeSession.metadata
            val title = metadata?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE)
            val artist = metadata?.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST)
            val isAlreadyLiked = isAlreadyLikedOverride ?: isLikedState(activeSession)
            val isDockedMode =
                prefs.getBoolean(
                    SettingsRepository.KEY_AMBIENT_MUSIC_GLANCE_DOCKED_MODE,
                    false,
                )

            // 1. Robust Album Art Extraction
            if (title != null) {
                val artHash = kotlin.math.abs("${title}_$artist".hashCode())
                val artFile = java.io.File(cacheDir, "art_$artHash.png")

                // Extract bitmap from all possible sources
                val bitmap =
                    extractBitmap(
                        metadata,
                        sbn
                            ?: safeActiveNotifications()?.find { it.packageName == activeSession.packageName },
                    )

                if (bitmap != null) {
                    latestArtBitmap = bitmap
                    latestArtHash = artHash.toLong()
                    // Save asynchronously to avoid blocking main thread
                    Thread {
                        try {
                            val tempWriteFile = java.io.File(cacheDir, "art_$artHash.tmp")
                            val out = java.io.FileOutputStream(tempWriteFile)
                            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                            out.flush()
                            out.close()
                            tempWriteFile.renameTo(artFile)

                            val tempArtFile = java.io.File(cacheDir, "temp_album_art.png")
                            val tempArtTmp = java.io.File(cacheDir, "temp_album_art.tmp")
                            val tempOut = java.io.FileOutputStream(tempArtTmp)
                            bitmap.compress(Bitmap.CompressFormat.PNG, 100, tempOut)
                            tempOut.flush()
                            tempOut.close()
                            tempArtTmp.renameTo(tempArtFile)

                            // Cleanup old art files (Keep last 3)
                            val files =
                                cacheDir.listFiles { _, name ->
                                    name.startsWith("art_") && !name.endsWith(".tmp")
                                }
                            if (files != null && files.size > 3) {
                                files.sortByDescending { it.lastModified() }
                                for (i in 3 until files.size) {
                                    files[i].delete()
                                }
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }.start()
                } else {
                    // If art extraction failed for THIS specific song, clear memory cache
                    // to prevent showing old song's art from memory
                    if (latestArtHash != artHash.toLong()) {
                        latestArtBitmap = null
                        latestArtHash = -1L
                    }
                }

                // 2. Trigger Glance only if screen is OFF or Screensaver is Active
                val powerManager = getSystemService(POWER_SERVICE) as PowerManager
                val isDreaming =
                    com.sameerasw.essentials.services.dreams.AmbientDreamService.isDreaming

                if (!powerManager.isInteractive || bypassInteractiveCheck || isDreaming) {
                    val intent =
                        Intent("SHOW_AMBIENT_GLANCE").apply {
                            putExtra("event_type", eventType)
                            putExtra("is_playing", isPlaying)
                            putExtra("track_title", title)
                            putExtra("artist_name", artist)
                            putExtra("art_hash", artHash.toLong()) // PASS HASH
                            putExtra("is_already_liked", isAlreadyLiked)
                            putExtra("is_docked_mode", isDockedMode)
                            putExtra("package_name", activeSession.packageName)
                            putStringArrayListExtra("unread_packages", ArrayList(getUnreadPackages()))
                            setPackage(packageName)
                        }
                    sendBroadcast(intent)
                }
            }
        }
    }

    private fun handleMediaUpdate(sbn: StatusBarNotification) {
        try {
            val extras = sbn.notification.extras
            val token =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    extras.getParcelable(
                        Notification.EXTRA_MEDIA_SESSION,
                        android.media.session.MediaSession.Token::class.java,
                    )
                } else {
                    @Suppress("DEPRECATION")
                    extras.getParcelable(Notification.EXTRA_MEDIA_SESSION)
                }

            if (token != null) {
                val controller = android.media.session.MediaController(this, token)
                val metadata = controller.metadata
                val playbackState = controller.playbackState

                val title =
                    metadata?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE) ?: ""
                val artist =
                    metadata?.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST) ?: ""
                val isPlaying =
                    playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING

                val lastState = lastMediaStates[sbn.packageName]
                val mediaContentChanged = lastState == null ||
                    title != lastState.title ||
                    artist != lastState.artist

                // Extract and save album art
                if (mediaContentChanged) {
                    val artwork =
                        metadata?.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART)
                            ?: metadata?.getBitmap(android.media.MediaMetadata.METADATA_KEY_ART)
                            ?: metadata?.getBitmap(android.media.MediaMetadata.METADATA_KEY_DISPLAY_ICON)

                    val filesDirFile = File(filesDir, "music_artwork.png")

                    // Update settings and trigger the Glance widget only for new media content.
                    val settingsRepo = SettingsRepository(this)
                    settingsRepo.setPixelSearchbarMusicTitle(title)
                    settingsRepo.setPixelSearchbarMusicArtist(artist)
                    settingsRepo.setPixelSearchbarMusicPackage(sbn.packageName)
                    settingsRepo.incrementPixelSearchbarWidgetRevision()

                    kotlinx.coroutines.MainScope().launch {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            if (artwork != null) {
                                try {
                                    val tmpFile = File.createTempFile("music_artwork", ".tmp", filesDir)
                                    FileOutputStream(tmpFile).use { out ->
                                        artwork.compress(Bitmap.CompressFormat.PNG, 100, out)
                                    }
                                    if (!tmpFile.renameTo(filesDirFile)) tmpFile.delete()
                                } catch (_: Exception) {
                                }
                            } else if (filesDirFile.exists()) {
                                filesDirFile.delete()
                            }
                        }
                        try {
                            val managerGlance =
                                androidx.glance.appwidget.GlanceAppWidgetManager(this@NotificationListener)
                            val widgetGlance = PixelSearchbarWidget()
                            val glanceIds = managerGlance.getGlanceIds(PixelSearchbarWidget::class.java)
                            for (glanceId in glanceIds) {
                                widgetGlance.update(this@NotificationListener, glanceId)
                            }
                        } catch (_: Exception) {
                        }
                    }
                }

                var eventType: String? = null

                val isLiked = isLikedState(controller)

                if (lastState == null) {
                    eventType = "play_pause"
                } else {
                    val titleChanged = title != lastState.title
                    val stateChanged = isPlaying != lastState.isPlaying
                    val likedChanged = isLiked != lastState.isLiked

                    if (titleChanged) {
                        eventType = "track_change"
                    } else if (stateChanged) {
                        eventType = "play_pause"
                    } else if (likedChanged) {
                        eventType = "like"
                    }
                }

                lastMediaStates[sbn.packageName] = MediaState(title, artist, isPlaying, isLiked)

                val prefs =
                    applicationContext.getSharedPreferences(
                        "essentials_prefs",
                        MODE_PRIVATE,
                    )
                prefs
                    .edit()
                    .putString("current_media_title", title)
                    .putString("current_media_artist", artist)
                    .putBoolean("current_media_is_liked", isLiked)
                    .apply()

                if (eventType != null) {
                    triggerAmbientGlance(controller, eventType, isLiked, sbn = sbn)
                    WatchNotificationSyncManager.onNotificationPosted(applicationContext, sbn, isSilent = false)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        onNotificationPostedInternal(sbn, null)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onNotificationPosted(
        sbn: StatusBarNotification,
        rankingMap: RankingMap,
    ) {
        onNotificationPostedInternal(sbn, rankingMap)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun onNotificationPostedInternal(
        sbn: StatusBarNotification,
        rankingMap: RankingMap?,
    ) {
        // Skip our own app's notifications early to avoid flooding logs and redundant processing
        if (sbn.packageName == packageName) {
            if (hasReadableExtras(sbn)) LiveUpdateSnoozer.onPosted(this, sbn)
            if (isFakeLiveUpdate(sbn)) scheduleProgressRefresh()
            return
        }
        if (!hasReadableExtras(sbn)) return

        LiveUpdateSnoozer.onPosted(this, sbn)
        val isRepost = NotificationRepostFilter.isUnchangedRepost(sbn)
        if (!isRepost && !isMediaNotification(sbn)) categoryOf(sbn, rankingMap)
        if (CallNotificationParser.isCall(sbn)) CallStateRepository.onCallNotificationPosted(applicationContext, sbn)
        if (ChronometerRepository.isCandidate(sbn)) ChronometerRepository.onPosted(applicationContext, sbn)
        if (isOngoingScreenCaptureNotification(sbn)) {
            ScreenOffAccessibilityService.updateSmartPixelsState()
        }
        handleRespectNotifications(sbn)
        if (!isRepost) WatchNotificationSyncManager.onNotificationPosted(applicationContext, sbn, isSilentNotification(sbn, rankingMap))

        val extras = sbn.notification.extras
        if (extras != null && (extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0 || extras.containsKey(Notification.EXTRA_PROGRESS_INDETERMINATE))) {
            scheduleProgressRefresh()
        } else if (sbn.isOngoing && isNavigationNotification(sbn)) {
            scheduleProgressRefresh()
        } else if (HilightProgressTracker.isTracking(sbn.key)) {
            // Its progress bar was replaced, e.g. by "Download complete"
            scheduleProgressRefresh()
        }

        if (isHandledAsProgress(sbn) || isSuppressedByBubble(sbn)) {
            // Checked before the repost filter: opening a bubble only flips a flag, so the update looks like an unchanged repost
            notifyAlertRemoved(sbn.key)
        } else if (!isRepost && !isBubbleAlert(sbn) && isHeadsUpNotification(sbn, rankingMap, allowSilent = true)) {
            runOffMain {
                val alert = extractNotificationAlert(sbn)?.copy(
                    isSilent = isSilentNotification(sbn, rankingMap),
                    blockedByDnd = isBlockedByDnd(sbn, rankingMap),
                    otpCode = otpCodeOf(sbn),
                    isConversation = isConversationNotification(sbn, rankingMap),
                    categoryId = categoryOf(sbn, rankingMap)?.id,
                )
                val callHidden = CallNotificationParser.isCall(sbn) && !SettingsRepository(applicationContext).isIslandShowCallsEnabled()
                if (alert != null && !callHidden && isStillActive(sbn.key)) {
                    alertHandler.post { notifyAlertPosted(alert) }
                }
            }
        } else if (!isRepost && isHubEnabled()) {
            runOffMain { hubAlertOf(sbn, rankingMap)?.takeIf { isStillActive(sbn.key) }?.let { alert -> alertHandler.post { notifyAlertPosted(alert) } } }
        }

        val pm = getSystemService(POWER_SERVICE) as PowerManager
        val isReallyLocked =
            isScreenLocked || !pm.isInteractive || com.sameerasw.essentials.services.dreams.AmbientDreamService.isDreaming

        if (isReallyLocked &&
            !sbn.isOngoing &&
            sbn.packageName != packageName &&
            !isMediaNotification(
                sbn,
            ) &&
            !isSilentNotification(sbn, rankingMap)
        ) {
            unreadNotifications[sbn.key] = sbn.packageName
            // Trigger refresh if something is playing
            try {
                val mediaSessionManager =
                    getSystemService(MEDIA_SESSION_SERVICE) as android.media.session.MediaSessionManager
                val sessions = getMediaSessions(mediaSessionManager)
                val activeSession =
                    sessions.firstOrNull {
                        it.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING
                    }
                if (activeSession != null && !isRepost) {
                    triggerAmbientGlance(activeSession, "notification_update")
                }
            } catch (_: Exception) {
            }
        }

        val prefs =
            applicationContext.getSharedPreferences("essentials_prefs", MODE_PRIVATE)

        // Maps navigation state update
        if (sbn.packageName == "com.google.android.apps.maps") {
            val channelId = sbn.notification.channelId
            discoverMapsChannel(channelId, sbn.user)
            MapsState.hasNavigationNotification = isNavigationNotification(sbn)
        }

        // Handle Snooze System Notifications
        try {
            val pkg = sbn.packageName
            val isSystem =
                pkg == "android" || pkg.startsWith("com.android.") || pkg == "com.google.android.gms"

            if (isSystem) {
                val channelId = sbn.notification.channelId

                // 1. Discovery
                discoverSystemChannel(pkg, channelId, sbn.user)

                // 2. Snoozing
                if (channelId != null) {
                    val blockedChannelsJson = prefs.getString("snooze_blocked_channels", null)
                    val blockedChannels: Set<String> =
                        if (blockedChannelsJson != null) {
                            try {
                                com.google.gson
                                    .Gson()
                                    .fromJson(blockedChannelsJson, Array<String>::class.java)
                                    .toSet()
                            } catch (_: Exception) {
                                emptySet()
                            }
                        } else {
                            emptySet()
                        }

                    if (blockedChannels.contains(channelId)) {
                        snoozeNotification(sbn.key, 24 * 60 * 60 * 1000L) // Snooze for 24 hours
                    }
                }
            }
        } catch (_: Exception) {
            // Safe to ignore
        }

        if (isRepost) return

        // trigger notification lighting for any newly posted notification if feature enabled
        try {
            handleCallVibrations(sbn)

            sbn.packageName
            val notification = sbn.notification
            val extras = notification.extras

            // Skip media sessions
            val isMedia =
                extras.containsKey(Notification.EXTRA_MEDIA_SESSION) ||
                    extras.getString(Notification.EXTRA_TEMPLATE) == "android.app.Notification\$MediaStyle"

            if (isMedia) {
                handleMediaUpdate(sbn)
                handleCallVibrations(sbn)
                return
            }

            handleHilight(sbn)

            val prefs =
                applicationContext.getSharedPreferences("essentials_prefs", MODE_PRIVATE)

            // Skip silent notifications if enabled
            val skipSilent = prefs.getBoolean("edge_lighting_skip_silent", true)
            if (skipSilent) {
                val ranking = Ranking()
                if (currentRanking.getRanking(sbn.key, ranking)) {
                    val importance = ranking.importance
                    val isSilent = importance <= android.app.NotificationManager.IMPORTANCE_LOW
                    if (isSilent) {
                        return
                    }
                }
            }

            // Skip persistent notifications if enabled
            val skipPersistent = prefs.getBoolean("edge_lighting_skip_persistent", false)
            if (skipPersistent && isPersistentNotification(notification)) {
                return
            }

            val enabled = prefs.getBoolean("edge_lighting_enabled", false)
            if (enabled) {
                // Check all required permissions before triggering notification lighting
                val hasPermissions = hasAllRequiredPermissions()
                if (hasPermissions) {
                    // Check if the app is selected for notification lighting
                    val appSelected = isAppSelectedForNotificationLighting(sbn.packageName)
                    if (appSelected) {
                        val cornerRadius =
                            try {
                                prefs.getFloat("edge_lighting_corner_radius", 20f)
                            } catch (e: ClassCastException) {
                                prefs.getInt("edge_lighting_corner_radius", 20).toFloat()
                            }
                        val strokeThickness =
                            try {
                                prefs.getFloat("edge_lighting_stroke_thickness", 8f)
                            } catch (e: ClassCastException) {
                                prefs.getInt("edge_lighting_stroke_thickness", 8).toFloat()
                            }
                        val colorModeName =
                            prefs.getString(
                                "edge_lighting_color_mode",
                                NotificationLightingColorMode.SYSTEM.name,
                            )
                        val colorMode =
                            NotificationLightingColorMode.valueOf(
                                colorModeName ?: NotificationLightingColorMode.SYSTEM.name,
                            )
                        val pulseCount =
                            try {
                                prefs.getInt("edge_lighting_pulse_count", 1)
                            } catch (e: ClassCastException) {
                                prefs.getFloat("edge_lighting_pulse_count", 1f).toInt()
                            }
                        val pulseDuration =
                            try {
                                prefs.getFloat("edge_lighting_pulse_duration", 3000f).toLong()
                            } catch (e: ClassCastException) {
                                prefs.getInt("edge_lighting_pulse_duration", 3000).toLong()
                            }
                        val styleName =
                            prefs.getString(
                                "edge_lighting_style",
                                com.sameerasw.essentials.domain.model.NotificationLightingStyle.STROKE.name,
                            )

                        val gson = com.google.gson.Gson()
                        val glowSidesJson = prefs.getString("edge_lighting_glow_sides", null)
                        val glowSides: Set<NotificationLightingSide> =
                            if (glowSidesJson != null) {
                                try {
                                    gson
                                        .fromJson(
                                            glowSidesJson,
                                            Array<NotificationLightingSide>::class.java,
                                        ).toSet()
                                } catch (_: Exception) {
                                    setOf(NotificationLightingSide.LEFT, NotificationLightingSide.RIGHT)
                                }
                            } else {
                                setOf(NotificationLightingSide.LEFT, NotificationLightingSide.RIGHT)
                            }

                        val indicatorX =
                            try {
                                prefs.getFloat("edge_lighting_indicator_x", 50f)
                            } catch (e: ClassCastException) {
                                prefs.getInt("edge_lighting_indicator_x", 50).toFloat()
                            }
                        val indicatorY =
                            try {
                                prefs.getFloat("edge_lighting_indicator_y", 2f)
                            } catch (e: ClassCastException) {
                                prefs.getInt("edge_lighting_indicator_y", 2).toFloat()
                            }
                        val indicatorScale =
                            try {
                                prefs.getFloat("edge_lighting_indicator_scale", 1.0f)
                            } catch (e: ClassCastException) {
                                prefs.getInt("edge_lighting_indicator_scale", 1).toFloat()
                            }

                        val sweepThickness =
                            try {
                                prefs.getFloat("edge_lighting_sweep_thickness", 8f)
                            } catch (e: ClassCastException) {
                                prefs.getInt("edge_lighting_sweep_thickness", 8).toFloat()
                            }
                        val sweepPosition =
                            prefs.getString("edge_lighting_sweep_position", "CENTER") ?: "CENTER"
                        val randomShapes =
                            prefs.getBoolean("edge_lighting_sweep_random_shapes", true)
                        val systemLightingMode = prefs.getInt("edge_lighting_system_mode", 0)
                        val rippleConfig = RippleConfig.fromPrefs(prefs)
                        val dashConfig = DashConfig.fromPrefs(prefs)

                        fun startNotificationLighting(resolvedColor: Int? = null) {
                            val intent =
                                Intent(
                                    applicationContext,
                                    NotificationLightingService::class.java,
                                ).apply {
                                    putExtra("corner_radius_dp", cornerRadius)
                                    putExtra("stroke_thickness_dp", strokeThickness)
                                    putExtra("color_mode", colorMode.name)
                                    putExtra("pulse_count", pulseCount)
                                    putExtra("pulse_duration", pulseDuration)
                                    putExtra("style", styleName)
                                    putExtra("glow_sides", glowSides.map { it.name }.toTypedArray())
                                    putExtra("indicator_x", indicatorX)
                                    putExtra("indicator_y", indicatorY)
                                    putExtra("indicator_scale", indicatorScale)
                                    if (resolvedColor != null) {
                                        putExtra("resolved_color", resolvedColor)
                                    } else if (colorMode == NotificationLightingColorMode.CUSTOM) {
                                        putExtra(
                                            "custom_color",
                                            prefs.getInt(
                                                "edge_lighting_custom_color",
                                                0xFF6200EE.toInt(),
                                            ),
                                        )
                                    }
                                    putExtra(
                                        "is_ambient_display",
                                        prefs.getBoolean("edge_lighting_ambient_display", false),
                                    )
                                    putExtra(
                                        "is_ambient_show_lock_screen",
                                        prefs.getBoolean(
                                            "edge_lighting_ambient_show_lock_screen",
                                            false,
                                        ),
                                    )
                                    putExtra("sweep_position", sweepPosition)
                                    putExtra("sweep_thickness", sweepThickness)
                                    putExtra("random_shapes", randomShapes)
                                    putExtra("system_lighting_mode", systemLightingMode)
                                    rippleConfig.writeTo(this)
                                    dashConfig.writeTo(this)
                                    putExtra("package_name", sbn.packageName)
                                }
                            if (PermissionUtils.isAccessibilityServiceEnabled(applicationContext)) {
                                applicationContext.startService(intent)
                            } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                                intent.putExtra("is_foreground_start", true)
                                applicationContext.startForegroundService(intent)
                            }
                        }

                        if (colorMode == NotificationLightingColorMode.APP_SPECIFIC) {
                            AppColorUtil.resolveColor(
                                applicationContext,
                                sbn.packageName,
                            ) { appColor ->
                                startNotificationLighting(appColor)
                            }
                        } else {
                            startNotificationLighting()
                        }
                    }
                }
            }

            // Also trigger flashlight pulse if enabled
            if (prefs.getBoolean(SettingsRepository.KEY_FLASHLIGHT_PULSE_ENABLED, false)) {
                if (isAppSelectedForFlashlightPulse(sbn.packageName)) {
                    val pulseIntent =
                        Intent(applicationContext, FlashlightActionReceiver::class.java).apply {
                            action = FlashlightActionReceiver.ACTION_PULSE_NOTIFICATION
                        }
                    applicationContext.sendBroadcast(pulseIntent)
                }
            }

            handleNotificationGlance(sbn, true)
        } catch (_: Exception) {
            // ignore failures
        }
    }

    private val lastCallVibrateTime = mutableMapOf<String, Long>()

    private fun handleHilight(sbn: StatusBarNotification) {
        if (!DeviceUtils.isHilightDevice()) return
        val settings = SettingsRepository(applicationContext)
        if (!settings.isHilightNotificationsEnabled()) return
        val flags = sbn.notification.flags
        val skipFlags = Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE or Notification.FLAG_GROUP_SUMMARY
        if (flags and skipFlags != 0) return
        val ranking = Ranking()
        if (currentRanking.getRanking(sbn.key, ranking) && ranking.importance <= NotificationManager.IMPORTANCE_LOW) return
        if (settings.isHilightOnlyWhenScreenOff() && getSystemService(PowerManager::class.java)?.isInteractive == true) return
        if (settings.isHilightSkipDnd() && PriorityModeUtil.isActive(applicationContext)) return
        val effect = settings.getHilightEffectForApp(sbn.packageName) ?: return
        val now = SystemClock.elapsedRealtime()
        val last = lastHilightTime[sbn.packageName]
        if (last != null && now - last < settings.getHilightCooldownSeconds() * 1000L) return
        HilightController.playForApp(this, sbn.packageName, effect) { lastHilightTime[sbn.packageName] = SystemClock.elapsedRealtime() }
    }

    private val lastHilightTime = ConcurrentHashMap<String, Long>()

    private fun handleCallVibrations(sbn: StatusBarNotification) {
        try {
            val prefs =
                applicationContext.getSharedPreferences("essentials_prefs", MODE_PRIVATE)
            if (!prefs.getBoolean(SettingsRepository.KEY_CALL_VIBRATIONS_ENABLED, false)) return

            val notification = sbn.notification
            val extras = notification.extras ?: return

            val pkg = sbn.packageName
            val isDialer =
                pkg.contains("dialer") ||
                    pkg.contains("telecom") ||
                    pkg.contains("phone") ||
                    pkg.contains(
                        "miui.voiceassist",
                    )
            if (!isDialer) return

            val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
            if (!isOngoing) return

            val hasChronometer = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)

            if (hasChronometer) {
                val lastVibrate = lastCallVibrateTime[sbn.key] ?: 0L
                val now = System.currentTimeMillis()

                if (now - lastVibrate > 5000) {
                    HapticUtil.performHapticForService(
                        applicationContext,
                        HapticFeedbackType.DOUBLE,
                    )
                    lastCallVibrateTime[sbn.key] = now
                    Log.d(
                        "NotificationListener",
                        "Outgoing/Incoming call answer detected for ${sbn.packageName}",
                    )
                }
            }
        } catch (e: Exception) {
            Log.e("NotificationListener", "Error in handleCallVibrations", e)
        }
    }

    override fun onNotificationRemoved(
        sbn: StatusBarNotification,
        rankingMap: RankingMap,
        reason: Int,
    ) {
        LiveUpdateSnoozer.onRemoved(sbn.key, reason)
        super.onNotificationRemoved(sbn, rankingMap, reason)
    }

    fun feedSnoozedPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        if (CallNotificationParser.isCall(sbn)) CallStateRepository.onCallNotificationPosted(applicationContext, sbn)
        if (ChronometerRepository.isCandidate(sbn)) ChronometerRepository.onPosted(applicationContext, sbn)
        scheduleProgressRefresh()
    }

    fun feedSnoozedRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        CallStateRepository.onCallNotificationRemoved(sbn.key)
        ChronometerRepository.onRemoved(sbn.key)
        scheduleProgressRefresh()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (LiveUpdateSnoozer.isSnoozedByUs(sbn.key)) return
        if (isFakeLiveUpdate(sbn)) scheduleProgressRefresh()
        NotificationRepostFilter.forget(sbn.key)
        HilightProgressTracker.onRemoved(sbn.key)
        CallStateRepository.onCallNotificationRemoved(sbn.key)
        ChronometerRepository.onRemoved(sbn.key)
        unreadNotifications.remove(sbn.key)
        WatchNotificationSyncManager.onNotificationRemoved(applicationContext, sbn.key)
        lastCallVibrateTime.remove(sbn.key)
        notifyAlertRemoved(sbn.key)
        if (!hasReadableExtras(sbn)) {
            scheduleProgressRefresh()
            return
        }

        if (isOngoingScreenCaptureNotification(sbn) ||
            sbn.packageName.contains("screenrecord") ||
            sbn.packageName == "com.android.systemui"
        ) {
            ScreenOffAccessibilityService.updateSmartPixelsState()
        }

        scheduleProgressRefresh()

        // Trigger refresh if something is playing
        try {
            val mediaSessionManager =
                getSystemService(MEDIA_SESSION_SERVICE) as android.media.session.MediaSessionManager
            val sessions = getMediaSessions(mediaSessionManager)
            val activeSession =
                sessions.firstOrNull {
                    it.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING
                }
            if (activeSession != null) {
                triggerAmbientGlance(activeSession, "notification_update")
            }
        } catch (_: Exception) {
        }

        if (sbn.packageName == "com.google.android.apps.maps") {
            MapsState.hasNavigationNotification = false
        }
        handleNotificationGlance(sbn, false)
    }

    private fun handleNotificationGlance(
        sbn: StatusBarNotification,
        isPosted: Boolean,
    ) {
        try {
            val prefs = getSharedPreferences("essentials_prefs", MODE_PRIVATE)
            val enabled =
                prefs.getBoolean(SettingsRepository.KEY_NOTIFICATION_GLANCE_ENABLED, false)
            if (!enabled) {
                if (activeGlanceNotifications.isNotEmpty()) {
                    activeGlanceNotifications.clear()
                    updateAodState(false)
                }
                return
            }

            val pkg = sbn.packageName
            if (pkg == packageName) return

            if (isPosted) {
                if (isAppSelectedForNotificationGlance(pkg)) {
                    activeGlanceNotifications.add(sbn.key)
                }
            } else {
                activeGlanceNotifications.remove(sbn.key)
            }

            updateAodState(activeGlanceNotifications.isNotEmpty())
        } catch (e: Exception) {
            Log.e("NotificationListener", "Error in handleNotificationGlance", e)
        }
    }

    private fun updateAodState(enable: Boolean) {
        try {
            val currentValue = Settings.Secure.getInt(contentResolver, "doze_always_on", 0)
            val newValue = if (enable) 1 else 0
            if (currentValue != newValue) {
                Settings.Secure.putInt(contentResolver, "doze_always_on", newValue)

                // If turning OFF and force turn off workaround is enabled, trigger it
                if (!enable) {
                    val powerManager = getSystemService(POWER_SERVICE) as PowerManager
                    if (!powerManager.isInteractive) {
                        val prefs = getSharedPreferences("essentials_prefs", MODE_PRIVATE)
                        val forceTurnOffEnabled =
                            prefs.getBoolean(
                                SettingsRepository.KEY_AOD_FORCE_TURN_OFF_ENABLED,
                                false,
                            )
                        if (forceTurnOffEnabled) {
                            sendBroadcast(Intent("FORCE_TURN_OFF_AOD").setPackage(packageName))
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("NotificationListener", "Failed to update AOD state", e)
        }
    }

    private fun isAppSelectedForNotificationGlance(packageName: String): Boolean {
        try {
            val prefs = getSharedPreferences("essentials_prefs", MODE_PRIVATE)
            val sameAsLighting =
                prefs.getBoolean(SettingsRepository.KEY_NOTIFICATION_GLANCE_SAME_AS_LIGHTING, true)
            if (sameAsLighting) {
                return isAppSelectedForNotificationLighting(packageName)
            }

            val json =
                prefs.getString(SettingsRepository.KEY_NOTIFICATION_GLANCE_SELECTED_APPS, null)
            if (json == null) return true

            val selectedApps: List<com.sameerasw.essentials.domain.model.AppSelection> =
                com.google.gson
                    .Gson()
                    .fromJson(
                        json,
                        Array<com.sameerasw.essentials.domain.model.AppSelection>::class.java,
                    ).toList()

            val app = selectedApps.find { it.packageName == packageName }
            return app?.isEnabled ?: true
        } catch (_: Exception) {
            return true
        }
    }

    private fun hasAllRequiredPermissions(): Boolean {
        // Check overlay permission
        if (!canDrawOverlays()) {
            return false
        }

        // Check accessibility service is enabled - only required for Android 12+ AOD support
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (!isAccessibilityServiceEnabled()) {
                return false
            }
        }

        return true
    }

    private fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(applicationContext)

    private fun isAccessibilityServiceEnabled(): Boolean =
        try {
            val enabledServices =
                Settings.Secure.getString(
                    applicationContext.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                )
            val serviceName =
                "${applicationContext.packageName}/${ScreenOffAccessibilityService::class.java.name}"
            enabledServices?.contains(serviceName) == true
        } catch (_: Exception) {
            false
        }

    private fun isNavigationNotification(sbn: StatusBarNotification): Boolean {
        val notification = sbn.notification
        val channelId = notification.channelId

        val prefs =
            applicationContext.getSharedPreferences("essentials_prefs", MODE_PRIVATE)
        val detectionChannelsJson = prefs.getString("maps_detection_channels", null)
        val detectionChannels: Set<String> =
            if (detectionChannelsJson != null) {
                try {
                    com.google.gson
                        .Gson()
                        .fromJson(detectionChannelsJson, Array<String>::class.java)
                        .toSet()
                } catch (_: Exception) {
                    emptySet()
                }
            } else {
                // Default known navigation channels
                setOf(
                    "navigation_notification_channel",
                    "primary_navigation_channel_v1",
                    "primary_navigation_channel_v2",
                )
            }

        if (channelId != null &&
            (
                detectionChannels.contains(channelId) ||
                    channelId.contains(
                        "navigation",
                        ignoreCase = true,
                    )
            )
        ) {
            return true
        }

        // 2. Fallback to category & persistence check
        if (!isPersistentNotification(notification)) return false
        return hasNavigationCategory(notification)
    }

    private fun isPersistentNotification(notification: Notification): Boolean =
        (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0

    private fun hasNavigationCategory(notification: Notification): Boolean {
        val category = notification.category ?: return false
        val navigationRegex = Regex("(?i).*navigation.*")
        return navigationRegex.containsMatchIn(category)
    }

    private fun isAppSelectedForNotificationLighting(packageName: String): Boolean {
        try {
            val prefs =
                applicationContext.getSharedPreferences("essentials_prefs", MODE_PRIVATE)

            // Check if only show when screen off is enabled
            val onlyShowWhenScreenOff = prefs.getBoolean("edge_lighting_only_screen_off", true)
            if (onlyShowWhenScreenOff) {
                val powerManager =
                    getSystemService(POWER_SERVICE) as PowerManager
                val isScreenOn = powerManager.isInteractive
                if (isScreenOn) {
                    return false
                }
            }

            val json = prefs.getString("edge_lighting_selected_apps", null)
            if (json == null) {
                return true
            }

            // If no saved preferences, allow all apps by default

            val gson = com.google.gson.Gson()
            val selectedApps: List<com.sameerasw.essentials.domain.model.AppSelection> =
                gson
                    .fromJson(
                        json,
                        Array<com.sameerasw.essentials.domain.model.AppSelection>::class.java,
                    ).toList()

            // Find the app in the saved list
            val app = selectedApps.find { it.packageName == packageName }
            val result = app?.isEnabled ?: true
            return result
        } catch (_: Exception) {
            // If there's an error, default to allowing all apps (backward compatibility)
            return true
        }
    }

    private fun isAppSelectedForFlashlightPulse(packageName: String): Boolean {
        try {
            val prefs =
                applicationContext.getSharedPreferences("essentials_prefs", MODE_PRIVATE)

            // If "same as lighting" toggle is ON, use notification lighting's app selection
            val sameAsLighting =
                prefs.getBoolean(SettingsRepository.KEY_FLASHLIGHT_PULSE_SAME_AS_LIGHTING, true)
            if (sameAsLighting) {
                return isAppSelectedForNotificationLighting(packageName)
            }

            val json = prefs.getString(SettingsRepository.KEY_FLASHLIGHT_PULSE_SELECTED_APPS, null)
            if (json == null) {
                return true
            }

            val gson = com.google.gson.Gson()
            val selectedApps: List<com.sameerasw.essentials.domain.model.AppSelection> =
                gson
                    .fromJson(
                        json,
                        Array<com.sameerasw.essentials.domain.model.AppSelection>::class.java,
                    ).toList()

            // Find the app in the saved list
            val app = selectedApps.find { it.packageName == packageName }
            val result = app?.isEnabled ?: true
            return result
        } catch (_: Exception) {
            // If there's an error, default to allowing all apps
            return true
        }
    }

    private fun getMediaSessions(manager: android.media.session.MediaSessionManager): List<android.media.session.MediaController> {
        val componentName = android.content.ComponentName(this, NotificationListener::class.java)
        return try {
            manager.getActiveSessions(componentName)
        } catch (e: SecurityException) {
            // Fallback for Android 16+ or restricted environments
            try {
                val sessions = mutableListOf<android.media.session.MediaController>()
                val notifications = getActiveNotifications() ?: emptyArray()
                for (sbn in notifications) {
                    val token =
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            sbn.notification.extras.getParcelable(
                                Notification.EXTRA_MEDIA_SESSION,
                                android.media.session.MediaSession.Token::class.java,
                            )
                        } else {
                            @Suppress("DEPRECATION")
                            sbn.notification.extras.getParcelable(Notification.EXTRA_MEDIA_SESSION)
                        }
                    if (token != null) {
                        sessions.add(android.media.session.MediaController(this, token))
                    }
                }
                sessions
            } catch (_: Exception) {
                emptyList()
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun handleRespectNotifications(sbn: StatusBarNotification) {
        try {
            val notification = sbn.notification
            val extras = notification.extras
            val isMedia =
                extras.containsKey(Notification.EXTRA_MEDIA_SESSION) ||
                    extras.getString(Notification.EXTRA_TEMPLATE) == "android.app.Notification\$MediaStyle"

            // Do not hide for media or calls as they are handled/displayed by EOD already
            if (isMedia || sbn.packageName.contains("telecom") || sbn.packageName.contains("dialer")) return

            val prefs = getSharedPreferences(SettingsRepository.PREFS_NAME, MODE_PRIVATE)
            val respectEnabled =
                prefs.getBoolean(
                    SettingsRepository.KEY_AMBIENT_MUSIC_GLANCE_RESPECT_NOTIFICATIONS,
                    false,
                )
            if (!respectEnabled) return

            val isDocked =
                prefs.getBoolean(SettingsRepository.KEY_AMBIENT_MUSIC_GLANCE_DOCKED_MODE, false)
            if (!isDocked) return

            // Criteria: Non-silent or Lighting logic
            val isLightingOn = prefs.getBoolean(SettingsRepository.KEY_EDGE_LIGHTING_ENABLED, false)
            val shouldHide =
                if (isLightingOn) {
                    isAppSelectedForNotificationLighting(sbn.packageName)
                } else {
                    !sbn.isOngoing && sbn.notification.priority >= Notification.PRIORITY_DEFAULT
                }

            if (shouldHide) {
                sendBroadcast(Intent("HIDE_AMBIENT_GLANCE_TEMPORARILY").setPackage(packageName))
            }
        } catch (e: Exception) {
            Log.e("NotificationListener", "Error in handleRespectNotifications", e)
        }
    }

    fun extractProgressNotification(sbn: StatusBarNotification): ProgressNotificationData? {
        val notif = sbn.notification ?: return null
        val extras = notif.extras ?: return null
        val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val current = extras.getInt(Notification.EXTRA_PROGRESS, 0)
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)

        val hasProgress = max > 0 || (indeterminate && extras.containsKey(Notification.EXTRA_PROGRESS_INDETERMINATE))
        if (!hasProgress) return null

        val progressPct = if (max > 0) {
            (current.toFloat() / max.toFloat() * 100f).coerceIn(0f, 100f)
        } else {
            50f
        }

        var bitmap: Bitmap? = null
        var iconIsGlyph = false
        // Live updates carry their own status bar glyph; prefer it over the large or app icon, like the system chip does.
        if (LiveUpdateSnoozer.isLiveUpdate(sbn) || isFakeLiveUpdate(sbn)) {
            try {
                notif.smallIcon?.loadDrawable(this)?.let {
                    bitmap = AppUtil.drawableToBitmap(it)
                    iconIsGlyph = true
                }
            } catch (_: Exception) {}
        }

        if (bitmap == null) {
            try {
                val largeIcon = notif.getLargeIcon()
                if (largeIcon != null) {
                    val drawable = largeIcon.loadDrawable(this)
                    if (drawable != null) {
                        bitmap = AppUtil.drawableToBitmap(drawable)
                    }
                }
            } catch (_: Exception) {}
        }

        if (bitmap == null) {
            try {
                bitmap = AppIconUtil.islandAppIconBitmap(this, sbn.packageName)
            } catch (_: Exception) {}
        }

        val postTime = if (sbn.postTime > 0) sbn.postTime else notif.`when`

        return ProgressNotificationData(
            key = sbn.key,
            packageName = sbn.packageName,
            progress = progressPct,
            isIndeterminate = indeterminate,
            icon = bitmap,
            postTime = postTime,
            title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            iconIsGlyph = iconIsGlyph,
            isSilent = !LiveUpdateSnoozer.isLiveUpdate(sbn) && !isFakeLiveUpdate(sbn) && isSilentNotification(sbn),
            shortText = extras.getCharSequence("android.shortCriticalText")?.toString()?.trim()?.takeIf { it.isNotEmpty() },
            appName = try {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
            } catch (_: Exception) {
                null
            },
            contentIntent = notif.contentIntent,
            actions = notif.actions.orEmpty().mapNotNull { action ->
                val title = action.title?.toString()
                val intent = action.actionIntent
                if (title.isNullOrBlank() || intent == null || !action.remoteInputs.isNullOrEmpty()) {
                    null
                } else {
                    NotificationActionItem(title = title, pendingIntent = intent, actionKey = "${sbn.key}_$title")
                }
            },
        )
    }

    @Volatile
    private var progressDestroyed = false
    private val alertHandler = Handler(Looper.getMainLooper())
    private val dndRerankRunnable = Runnable { notifyAlertsInvalidated() }

    // Rankings are recomputed shortly after the filter changes
    override fun onInterruptionFilterChanged(interruptionFilter: Int) {
        super.onInterruptionFilterChanged(interruptionFilter)
        alertHandler.removeCallbacks(dndRerankRunnable)
        alertHandler.postDelayed(dndRerankRunnable, DND_RERANK_DELAY_MS)
    }
    private val alertExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val progressHandler = Handler(Looper.getMainLooper())
    private val progressExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val progressRefreshRunnable =
        Runnable {
            if (progressDestroyed || progressExecutor.isShutdown) return@Runnable
            try {
                progressExecutor.execute {
                    val navigation =
                        try {
                            extractLatestNavigationNotification()
                        } catch (e: Exception) {
                            Log.e("NotificationListener", "Failed to extract navigation notification", e)
                            null
                        }
                    progressHandler.post { notifyNavigationListeners(navigation) }
                    val all =
                        try {
                            extractProgressNotifications()
                        } catch (e: Exception) {
                            Log.e("NotificationListener", "Failed to extract progress notification", e)
                            return@execute
                        }
                    HilightProgressTracker.onProgress(applicationContext, all.firstOrNull())
                    progressHandler.post { notifyProgressListeners(all) }
                }
            } catch (_: java.util.concurrent.RejectedExecutionException) {
            }
        }

    private fun scheduleProgressRefresh() {
        if (progressDestroyed) return
        progressHandler.removeCallbacks(progressRefreshRunnable)
        progressHandler.postDelayed(progressRefreshRunnable, PROGRESS_REFRESH_DEBOUNCE_MS)
    }

    private fun hasReadableExtras(sbn: StatusBarNotification): Boolean =
        try {
            sbn.notification.extras?.size()
            true
        } catch (e: RuntimeException) {
            Log.w("NotificationListener", "Unreadable extras for ${sbn.key}", e)
            false
        }

    private fun safeActiveNotifications(): Array<StatusBarNotification>? =
        try {
            activeNotifications
        } catch (_: SecurityException) {
            null
        }

    fun refreshProgressNow() = scheduleProgressRefresh()

    private fun isFakeLiveUpdate(sbn: StatusBarNotification): Boolean =
        com.sameerasw.essentials.BuildConfig.DEV_BUILD && sbn.packageName == packageName && sbn.tag == FAKE_LIVE_UPDATE_TAG

    fun extractProgressNotifications(): List<ProgressNotificationData> {
        val active = (safeActiveNotifications() ?: return emptyList()).toList() + LiveUpdateSnoozer.snoozedNotifications()
        return active.mapNotNull { sbn ->
            if ((sbn.packageName == packageName && !isFakeLiveUpdate(sbn)) || isMediaNotification(sbn)) return@mapNotNull null
            if (islandShowsNavigation && sbn.isOngoing && isNavigationNotification(sbn)) return@mapNotNull null
            extractProgressNotification(sbn)
        }.distinctBy { it.key }.sortedByDescending { it.postTime }
    }

    private val islandShowsNavigation: Boolean
        get() = getSharedPreferences(SettingsRepository.PREFS_NAME, MODE_PRIVATE).let {
            it.getBoolean(SettingsRepository.KEY_ISLAND_ENABLED, false) &&
                it.getBoolean(SettingsRepository.KEY_ISLAND_SHOW_NAVIGATION, true)
        }

    @Volatile
    private var navigationManeuverCache: Triple<String, Long, Bitmap?>? = null

    fun extractLatestNavigationNotification(): NavigationNotificationData? {
        val active = (safeActiveNotifications() ?: return null).toList() + LiveUpdateSnoozer.snoozedNotifications()
        return active
            .filter { it.packageName != packageName && it.isOngoing && isNavigationNotification(it) }
            .mapNotNull { extractNavigationNotification(it) }
            .maxByOrNull { it.postTime }
    }

    private fun extractNavigationNotification(sbn: StatusBarNotification): NavigationNotificationData? {
        val notif = sbn.notification ?: return null
        val extras = notif.extras ?: return null
        val parsed = NavigationParser.parse(
            title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString(),
            chip = extras.getCharSequence(EXTRA_SHORT_CRITICAL_TEXT)?.toString(),
        )
        val postTime = if (sbn.postTime > 0) sbn.postTime else notif.`when`
        val cached = navigationManeuverCache
        val maneuver = if (cached != null && cached.first == sbn.key && cached.second == postTime) {
            cached.third
        } else {
            try {
                notif.getLargeIcon()?.loadDrawable(this)?.let { AppUtil.drawableToBitmap(it) }
            } catch (_: Exception) {
                null
            }.also { navigationManeuverCache = Triple(sbn.key, postTime, it) }
        }
        val actions = notif.actions.orEmpty()
        val exit = NavigationParser.exitActionIndex(actions.map { it.title?.toString() })
        return NavigationNotificationData(
            key = sbn.key,
            packageName = sbn.packageName,
            instruction = parsed.instruction,
            distance = parsed.distance,
            eta = parsed.eta,
            maneuver = maneuver,
            contentIntent = notif.contentIntent,
            exitIntent = actions.getOrNull(exit)?.actionIntent,
            postTime = postTime,
        )
    }

    fun isHeadsUpNotification(
        sbn: StatusBarNotification,
        rankingMap: RankingMap? = null,
        allowSilent: Boolean = false,
    ): Boolean {
        if (sbn.isOngoing) return false
        if (sbn.packageName == packageName) return false
        if (isMediaNotification(sbn)) return false

        val notif = sbn.notification
        val isGroupSummary = (notif.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        if (isGroupSummary && !isStandaloneSummary(sbn)) return false
        if (allowSilent) return true

        try {
            val map = rankingMap ?: currentRanking
            if (map != null) {
                val ranking = Ranking()
                if (map.getRanking(sbn.key, ranking)) {
                    return ranking.importance >= android.app.NotificationManager.IMPORTANCE_DEFAULT
                }
            }
            @Suppress("DEPRECATION")
            return sbn.notification.priority >= Notification.PRIORITY_DEFAULT
        } catch (e: Exception) {
            android.util.Log.e("NotificationListener", "Error in isHeadsUpNotification", e)
            return false
        }
    }

    private fun isHubEnabled(): Boolean = SettingsRepository(applicationContext).let {
        it.isIslandNotifHubEnabled() && it.isIslandShowNotificationsEnabled()
    }

    private fun isConversationNotification(sbn: StatusBarNotification, rankingMap: RankingMap?): Boolean {
        val notif = sbn.notification
        if (notif.category == Notification.CATEGORY_MESSAGE) return true
        if (notif.extras?.getString(Notification.EXTRA_TEMPLATE)?.endsWith("MessagingStyle") == true) return true
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return try {
            val ranking = Ranking()
            (rankingMap ?: currentRanking)?.getRanking(sbn.key, ranking) == true && ranking.isConversation
        } catch (_: Throwable) {
            false
        }
    }

    private fun categoryOf(sbn: StatusBarNotification, rankingMap: RankingMap?): NotificationCategory? {
        val channel = try {
            val ranking = Ranking()
            if ((rankingMap ?: currentRanking)?.getRanking(sbn.key, ranking) == true) ranking.channel else null
        } catch (_: Exception) {
            null
        }
        val parentId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) channel?.parentChannelId else null
        val id = parentId ?: channel?.id ?: sbn.notification.channelId ?: return null
        val name = channel?.name?.toString()?.takeIf { it.isNotBlank() }
        val category = NotificationCategory(id, name ?: id)
        // A conversation can be named after the chat, so it never renames its category
        NotificationCategoryStore.remember(this, sbn.packageName, category, rename = name != null && parentId == null)
        return category
    }

    // Only listeners tied to a companion device get the full list, others see what has been posted so far
    fun categoriesOf(packageNames: List<String>): Map<String, List<NotificationCategory>> {
        val result = HashMap<String, List<NotificationCategory>>()
        for (name in packageNames) {
            val channels = try {
                getNotificationChannels(name, Process.myUserHandle())
            } catch (_: SecurityException) {
                return emptyMap()
            } catch (_: Exception) {
                continue
            }
            result[name] = channels.orEmpty()
                .filter { Build.VERSION.SDK_INT < Build.VERSION_CODES.R || it.parentChannelId == null }
                .map { NotificationCategory(it.id, it.name?.toString()?.takeIf(String::isNotBlank) ?: it.id) }
        }
        return result
    }

    private fun isStandaloneSummary(sbn: StatusBarNotification): Boolean {
        val group = sbn.notification.group ?: return true
        if (group.startsWith("Aggregate_") || sbn.key.contains("Aggregate_")) return false
        val hasChildren = safeActiveNotifications().orEmpty().any {
            it.key != sbn.key &&
                it.packageName == sbn.packageName &&
                it.notification.group == group &&
                (it.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0
        }
        return !hasChildren
    }

    private fun hubAlertOf(sbn: StatusBarNotification, rankingMap: RankingMap?): ActiveNotificationAlert? {
        if (sbn.packageName == packageName || !hasReadableExtras(sbn) || isMediaNotification(sbn)) return null
        if (isHandledAsProgress(sbn) || isShownByDedicatedFeature(sbn) || isSuppressedByBubble(sbn)) return null
        if ((sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0 && !isStandaloneSummary(sbn)) return null
        val silent = isSilentNotification(sbn, rankingMap)
        return extractNotificationAlert(sbn)?.copy(
            isSilent = silent,
            blockedByDnd = isBlockedByDnd(sbn, rankingMap),
            ongoing = sbn.isOngoing && (!silent || LiveUpdateSnoozer.isLiveUpdate(sbn)),
            isConversation = isConversationNotification(sbn, rankingMap),
            categoryId = categoryOf(sbn, rankingMap)?.id,
            hubOnly = true,
            timestamp = if (sbn.postTime > 0) sbn.postTime else System.currentTimeMillis(),
        )
    }

    // While unlocked, SystemUI announces a bubbled notification through the bubble itself (flyout and badge) instead of a heads-up, so the island would duplicate it.
    // Reads the live keyguard state: isScreenLocked is cleared by ACTION_USER_PRESENT, which SystemUI sends and a RECEIVER_NOT_EXPORTED receiver never gets
    private fun isBubbleAlert(sbn: StatusBarNotification): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            (sbn.notification.flags and Notification.FLAG_BUBBLE) != 0 &&
            isUnlockedAndInteractive()

    private fun isUnlockedAndInteractive(): Boolean {
        val pm = getSystemService(POWER_SERVICE) as? PowerManager ?: return false
        val keyguard = getSystemService(KEYGUARD_SERVICE) as? android.app.KeyguardManager ?: return false
        return pm.isInteractive && !keyguard.isKeyguardLocked
    }

    // Set by SystemUI once the user opens the bubble: the conversation is on screen and the notification is hidden from the shade
    private fun isSuppressedByBubble(sbn: StatusBarNotification): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            (sbn.notification.flags and Notification.FLAG_BUBBLE) != 0 &&
            sbn.notification.bubbleMetadata?.isNotificationSuppressed == true

    private fun isShownByDedicatedFeature(sbn: StatusBarNotification): Boolean {
        val settings = SettingsRepository(applicationContext)
        if (CallNotificationParser.isCall(sbn) && settings.isIslandShowCallsEnabled()) return true
        return sbn.isOngoing && settings.isIslandShowNavigationEnabled() && isNavigationNotification(sbn)
    }

    private fun isHandledAsProgress(sbn: StatusBarNotification): Boolean {
        if (!SettingsRepository(applicationContext).isIslandNotifKeepProgressEnabled() || !hasProgress(sbn)) return false
        return isLiveUpdateAllowed(sbn)
    }

    private fun hasProgress(sbn: StatusBarNotification): Boolean {
        val extras = sbn.notification?.extras ?: return false
        return extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0 ||
            extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
    }

    private fun isLiveUpdateAllowed(sbn: StatusBarNotification): Boolean =
        SettingsRepository(applicationContext).getIslandLiveUpdatesAllowedApps()?.contains(sbn.packageName) != false

    // Left out of the island by the app filter, and not shown by the timer, call or navigation items either
    fun isFilteredLiveUpdate(sbn: StatusBarNotification): Boolean =
        sbn.packageName != packageName && hasProgress(sbn) && !isLiveUpdateAllowed(sbn) &&
            !isShownByDedicatedFeature(sbn) && !ChronometerRepository.isCandidate(sbn)

    fun hubAlertsAsync(onResult: (List<ActiveNotificationAlert>) -> Unit) {
        runOffMain {
            val alerts = safeActiveNotifications().orEmpty().mapNotNull { hubAlertOf(it, null) }.sortedByDescending { it.timestamp }
            alertHandler.post { onResult(alerts) }
        }
    }

    private fun isStillActive(key: String): Boolean = safeActiveNotifications()?.any { it.key == key } != false

    private fun runOffMain(task: () -> Unit) {
        if (progressDestroyed || alertExecutor.isShutdown) return
        try {
            alertExecutor.execute {
                try {
                    task()
                } catch (e: Exception) {
                    Log.e("NotificationListener", "Alert extraction failed", e)
                }
            }
        } catch (_: java.util.concurrent.RejectedExecutionException) {
        }
    }

    fun extractNotificationAlert(sbn: StatusBarNotification): ActiveNotificationAlert? {
        val notif = sbn.notification ?: return null
        val extras = notif.extras ?: return null

        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
        val rawTitleBig = extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()?.trim()
        val title = when {
            !rawTitle.isNullOrBlank() -> rawTitle
            !rawTitleBig.isNullOrBlank() -> rawTitleBig
            else -> return null
        }

        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim()
        val summaryText = extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString()?.trim()

        var body: String? = null

        val standardText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
        if (!standardText.isNullOrBlank()) {
            body = standardText
        }


        if (body.isNullOrBlank()) {
            @Suppress("DEPRECATION")
            val rawMessages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            if (!rawMessages.isNullOrEmpty()) {
                val lastMsg = rawMessages.lastOrNull() as? Bundle
                if (lastMsg != null) {
                    val msgText = lastMsg.getCharSequence("text")?.toString()?.trim()
                    val msgSender = lastMsg.getCharSequence("sender")?.toString()?.trim()
                    if (!msgText.isNullOrBlank()) {
                        body = if (!msgSender.isNullOrBlank() && !msgSender.equals("You", ignoreCase = true) && !msgSender.equals(title, ignoreCase = true)) {
                            "$msgSender: $msgText"
                        } else {
                            msgText
                        }
                    }
                }
            }
        }

        if (body.isNullOrBlank()) {
            body = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        }

        if (body.isNullOrBlank()) {
            val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            if (!textLines.isNullOrEmpty()) {
                body = textLines.filterNotNull().map { it.toString().trim() }.lastOrNull { it.isNotBlank() }
            }
        }

        val textParts = mutableListOf<String>()

        if (!rawTitleBig.isNullOrBlank() && !rawTitleBig.equals(title, ignoreCase = true)) {
            textParts.add(rawTitleBig)
        }

        // if (!subText.isNullOrBlank() && !subText.equals(title, ignoreCase = true) && !subText.equals(rawTitleBig, ignoreCase = true)) {
        //     textParts.add(subText)
        // }

        if (!body.isNullOrBlank()) {
            if (!body.equals(title, ignoreCase = true) && !body.equals(rawTitleBig, ignoreCase = true)) {
                textParts.add(body)
            }
        }

        if (textParts.isEmpty() && !summaryText.isNullOrBlank() && !summaryText.equals(title, ignoreCase = true)) {
            textParts.add(summaryText)
        }

        var text = textParts.joinToString("\n")

        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        val inboxText = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotBlank) }
            ?.joinToString("\n")
        val fullBody = listOfNotNull(bigText, inboxText).filter { it.isNotBlank() }.maxByOrNull { it.length }
        val expandedText = fullBody
            ?.takeIf { full -> full.length > (body?.length ?: 0) && !full.equals(title, ignoreCase = true) }
            ?.let { full ->
                val head = rawTitleBig?.takeIf { it.isNotBlank() && !it.equals(title, ignoreCase = true) && !full.startsWith(it) }
                listOfNotNull(head, full).joinToString("\n")
            }

        val appName = try {
            val appInfo = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            null
        }

        var senderName: String? = null
        var personAvatar: Bitmap? = null

        // In MessagingStyle notifications, EXTRA_MESSAGING_PERSON is the local user ("You").
        // The actual incoming sender is in EXTRA_MESSAGES or EXTRA_CONVERSATION_TITLE / title.
        @Suppress("DEPRECATION")
        val messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        if (!messages.isNullOrEmpty()) {
            val lastMsg = messages.lastOrNull() as? Bundle
            if (lastMsg != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val senderPerson = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        lastMsg.getParcelable("sender_person", Person::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        lastMsg.getParcelable<Person>("sender_person")
                    }
                    if (senderPerson != null) {
                        if (!senderPerson.name.isNullOrBlank()) {
                            val name = senderPerson.name.toString()
                            if (!name.equals("You", ignoreCase = true)) {
                                senderName = name
                            }
                        }
                        val pIcon = senderPerson.icon
                        if (pIcon != null) {
                            try {
                                val d = pIcon.loadDrawable(this)
                                if (d != null) {
                                    personAvatar = AppUtil.drawableToBitmap(d)
                                }
                            } catch (_: Exception) {}
                        }
                    }
                }
                if (senderName.isNullOrBlank()) {
                    val senderCharSeq = lastMsg.getCharSequence("sender")?.toString()
                    if (!senderCharSeq.isNullOrBlank() && !senderCharSeq.equals("You", ignoreCase = true)) {
                        senderName = senderCharSeq
                    }
                }
            }
        }

        val messageSender = senderName

        if (senderName.isNullOrBlank()) {
            val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
            if (!convTitle.isNullOrBlank() && !convTitle.equals("You", ignoreCase = true)) {
                senderName = convTitle
            }
        }

        if (senderName.isNullOrBlank() && title.isNotBlank() && !title.equals("You", ignoreCase = true)) {
            senderName = title
        }

        var appIcon: Bitmap? = null
        try {
            appIcon = AppIconUtil.islandAppIconBitmap(this, sbn.packageName)
        } catch (_: Exception) {}

        val EXTRA_CONVERSATION_ICON_KEY = "android.conversationIcon"
        var conversationIcon: Bitmap? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val icon = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notif.extras.getParcelable(EXTRA_CONVERSATION_ICON_KEY, Icon::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    notif.extras.getParcelable<Icon>(EXTRA_CONVERSATION_ICON_KEY)
                }
                icon?.loadDrawable(this)?.let { conversationIcon = AppUtil.drawableToBitmap(it) }
            } catch (_: Exception) {}
        }
        var largeIconBitmap: Bitmap? = null
        try {
            notif.getLargeIcon()?.loadDrawable(this)?.let { largeIconBitmap = AppUtil.drawableToBitmap(it) }
        } catch (_: Exception) {}
        val conversationTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
        val isGroupConversation =
            notif.extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION) ||
                (!conversationTitle.isNullOrBlank() && !messageSender.isNullOrBlank() && !conversationTitle.equals(messageSender, ignoreCase = true))
        val groupName =
            if (isGroupConversation) groupNameFrom(conversationTitle, title, messageSender) else null

        val skipChatPicture =
            SettingsRepository(this).loadIslandNotifSkipChatPictureApps().any { it.isEnabled && it.packageName == sbn.packageName }
        val chatIcon =
            if (skipChatPicture) {
                null
            } else if (groupName != null) {
                conversationIcon ?: conversationShortcutIcon(sbn) ?: largeIconBitmap?.takeIf { large -> personAvatar?.let { !large.sameAs(it) } ?: true }
            } else {
                val shortcutIcon = if (conversationIcon == null && personAvatar == null && largeIconBitmap == null) conversationShortcutIcon(sbn) else null
                personAvatar ?: largeIconBitmap ?: conversationIcon ?: shortcutIcon
            }

        if (groupName != null) {
            senderName = groupName
            if (!messageSender.isNullOrBlank() && text.isNotBlank() && '\n' !in text && !text.startsWith("$messageSender:", ignoreCase = true)) {
                text = "$messageSender: $text"
            }
        }

        var bitmap: Bitmap? = if (skipChatPicture) null else if (groupName != null) chatIcon else personAvatar
        if (bitmap == null && !skipChatPicture) {
            bitmap = largeIconBitmap
        }

        var smallIconBitmap: Bitmap? = null
        try {
            notif.smallIcon?.loadDrawable(this)?.let { smallIconBitmap = AppUtil.drawableToBitmap(it) }
        } catch (_: Exception) {}

        if (bitmap == null) {
            bitmap = smallIconBitmap ?: appIcon
        }

        val themedBubble = SettingsRepository(this).isIslandNotifThemedBubbleActive()
        val paletteSource = if (themedBubble) {
            runCatching { AppUtil.drawableToBitmap(packageManager.getApplicationIcon(sbn.packageName)) }.getOrNull() ?: bitmap
        } else {
            bitmap
        }
        var appColor: Int? = null
        if (notif.color != 0 && notif.color != android.graphics.Color.TRANSPARENT) {
            appColor = notif.color
        } else if (paletteSource != null) {
            try {
                val palette = androidx.palette.graphics.Palette.from(paletteSource).generate()
                val vibrant = palette.getVibrantColor(0)
                val dominant = palette.getDominantColor(0)
                if (vibrant != 0) {
                    appColor = vibrant
                } else if (dominant != 0) {
                    appColor = dominant
                }
            } catch (_: Exception) {}
        }

        val actionList = mutableListOf<NotificationActionItem>()
        val actions = notif.actions
        if (actions != null) {
            for (action in actions) {
                val actionTitle = action.title?.toString()
                if (!actionTitle.isNullOrBlank() && action.actionIntent != null) {
                    val remoteInputs = action.remoteInputs
                    val hasReply = !remoteInputs.isNullOrEmpty()
                    actionList.add(
                        NotificationActionItem(
                            title = actionTitle,
                            isQuickReply = hasReply,
                            pendingIntent = action.actionIntent,
                            remoteInputs = remoteInputs,
                            actionKey = "${sbn.key}_${actionTitle}"
                        )
                    )
                }
            }
        }

        return ActiveNotificationAlert(
            key = sbn.key,
            packageName = sbn.packageName,
            title = title,
            text = text,
            icon = bitmap,
            contentIntent = notif.contentIntent,
            autoCancel = (notif.flags and Notification.FLAG_AUTO_CANCEL) != 0,
            appColor = appColor,
            senderName = senderName,
            appName = appName,
            appIcon = appIcon,
            actions = actionList,
            chatIcon = chatIcon,
            themedIcon = if (themedBubble) AppIconUtil.monochromeAppIcon(this, sbn.packageName) else null,
            smallIcon = smallIconBitmap,
            image = contentImage(notif),
            expandedText = expandedText,
        )
    }

    private fun contentImage(notif: Notification): Bitmap? {
        val extras = notif.extras ?: return null
        val picture = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_PICTURE, Bitmap::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelable<Bitmap>(Notification.EXTRA_PICTURE)
            }
        }.getOrNull()
        if (picture != null) return scaledImage(picture)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val icon = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    extras.getParcelable(Notification.EXTRA_PICTURE_ICON, Icon::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    extras.getParcelable<Icon>(Notification.EXTRA_PICTURE_ICON)
                }
            }.getOrNull()
            icon?.let { runCatching { it.loadDrawable(this) }.getOrNull() }?.let { return scaledImage(AppUtil.drawableToBitmap(it)) }
        }
        @Suppress("DEPRECATION")
        val messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES) ?: return null
        for (message in messages.reversed()) {
            val bundle = message as? Bundle ?: continue
            val type = bundle.getString("type") ?: continue
            if (!type.startsWith("image/")) continue
            val uri = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    bundle.getParcelable("uri", android.net.Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    bundle.getParcelable<android.net.Uri>("uri")
                }
            }.getOrNull() ?: continue
            decodeUriImage(uri)?.let { return it }
        }
        return null
    }

    private fun decodeUriImage(uri: android.net.Uri): Bitmap? = runCatching {
        val source = android.graphics.ImageDecoder.createSource(contentResolver, uri)
        android.graphics.ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > MAX_CONTENT_IMAGE_PX) {
                val ratio = MAX_CONTENT_IMAGE_PX.toFloat() / longest
                decoder.setTargetSize((info.size.width * ratio).toInt().coerceAtLeast(1), (info.size.height * ratio).toInt().coerceAtLeast(1))
            }
        }
    }.getOrNull()

    private fun scaledImage(source: Bitmap): Bitmap {
        val longest = maxOf(source.width, source.height)
        if (longest <= MAX_CONTENT_IMAGE_PX) return source
        val ratio = MAX_CONTENT_IMAGE_PX.toFloat() / longest
        return Bitmap.createScaledBitmap(source, (source.width * ratio).toInt().coerceAtLeast(1), (source.height * ratio).toInt().coerceAtLeast(1), true)
    }

    private fun groupNameFrom(
        conversationTitle: String?,
        title: String,
        messageSender: String?,
    ): String? {
        val countSuffix = Regex("\\s*\\(\\d+[^)]*\\)\\s*$")
        val fromConversation = conversationTitle?.replace(countSuffix, "")?.trim()
        if (!fromConversation.isNullOrBlank()) return fromConversation
        var fromTitle = title.replace(countSuffix, "").trim()
        if (!messageSender.isNullOrBlank()) {
            listOf(": ", " @ ", " • ").forEach { sep ->
                if (fromTitle.endsWith("$sep$messageSender", ignoreCase = true)) {
                    fromTitle = fromTitle.dropLast(sep.length + messageSender.length).trim()
                }
            }
            if (fromTitle.equals(messageSender, ignoreCase = true)) return null
        }
        return fromTitle.ifBlank { null }
    }

    // Ranking.getConversationShortcutInfo is missing from Android 11 framework builds
    private fun conversationShortcutIcon(sbn: StatusBarNotification): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return try {
            val ranking = Ranking()
            if (!currentRanking.getRanking(sbn.key, ranking)) return null
            val shortcut = ranking.conversationShortcutInfo ?: return null
            val launcherApps = getSystemService(LauncherApps::class.java) ?: return null
            launcherApps.getShortcutIconDrawable(shortcut, resources.displayMetrics.densityDpi)
                ?.let { AppUtil.drawableToBitmap(it) }
        } catch (_: Throwable) {
            null
        }
    }

    private fun backgroundStartOptions(): Bundle? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            android.app.ActivityOptions.makeBasic().apply {
                pendingIntentBackgroundActivityStartMode = android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            }.toBundle()
        } else {
            null
        }

    fun performNotificationAction(
        actionItem: NotificationActionItem,
        replyText: String? = null
    ): Boolean {
        return try {
            val pendingIntent = actionItem.pendingIntent ?: return false
            if (actionItem.isQuickReply && !replyText.isNullOrBlank()) {
                val remoteInputs = actionItem.remoteInputs
                if (!remoteInputs.isNullOrEmpty()) {
                    val intent = Intent()
                    val results = Bundle()
                    remoteInputs.forEach { ri ->
                        results.putCharSequence(ri.resultKey, replyText)
                    }
                    android.app.RemoteInput.addResultsToIntent(remoteInputs, intent, results)
                    pendingIntent.send(this, 0, intent, null, null, null, backgroundStartOptions())
                    return true
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                pendingIntent.send(this, 0, null, null, null, null, backgroundStartOptions())
            } else {
                pendingIntent.send()
            }
            true
        } catch (e: Exception) {
            Log.e("NotificationListener", "Error performing notification action: ${e.message}")
            false
        }
    }
}
