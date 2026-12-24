/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Utilities
 * File: NotificationReportUtil.kt
 * Description: Dumps active notifications and media sessions to JSON for user bug reports.
 */

package com.sameerasw.essentials.utils

import com.sameerasw.island.service.IslandNotificationListener
import android.app.Notification
import android.app.NotificationChannel
import android.app.PendingIntent
import android.app.Person
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.Chronometer
import android.widget.CompoundButton
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.RemoteViews
import android.widget.TextView
import com.sameerasw.essentials.BuildConfig
import com.sameerasw.island.plugins.media.MediaSessionSource
import com.sameerasw.island.service.LiveUpdateSnoozer
import com.sameerasw.essentials.services.NotificationListener
import org.json.JSONArray
import org.json.JSONObject

object NotificationReportUtil {
    private const val MAX_STRING_LENGTH = 2000

    data class Entry(
        val id: String,
        val packageName: String,
        val appName: String,
        val summary: String,
        val isMedia: Boolean,
        val albumArt: Bitmap? = null,
        val json: JSONObject,
    )

    fun collect(context: Context): List<Entry>? {
        val listener = NotificationListener.instance ?: return null
        val active = runCatching { listener.activeNotifications?.toList() }.getOrNull() ?: return null
        val snoozed =
            LiveUpdateSnoozer.snoozedNotifications() +
                runCatching { listener.snoozedNotifications?.toList() }.getOrNull().orEmpty()
        val islandKeys = IslandNotificationListener.getProgressNotifications().map { it.key }.toSet()
        val ranking = runCatching { listener.currentRanking }.getOrNull()

        val notifications =
            (active + snoozed).distinctBy { it.key }.sortedByDescending { it.postTime }.map { sbn ->
                val json =
                    runCatching { notificationJson(context, sbn, ranking) }
                        .getOrElse { JSONObject().put("key", sbn.key).put("error", it.toString()) }
                        .put("snoozed", snoozed.any { it.key == sbn.key })
                        .put("detectedAsProgressByIsland", sbn.key in islandKeys)
                val extras = sbn.notification.extras
                Entry(
                    id = sbn.key,
                    packageName = sbn.packageName,
                    appName = appName(context, sbn.packageName),
                    summary =
                        listOfNotNull(
                            extras.getCharSequence(Notification.EXTRA_TITLE),
                            extras.getCharSequence(Notification.EXTRA_TEXT),
                        ).joinToString(" · "),
                    isMedia = false,
                    json = json,
                )
            }

        val media =
            mediaControllers(context, active + snoozed).mapIndexed { index, controller ->
                val metadata = controller.metadata
                Entry(
                    id = "media:$index:${controller.packageName}",
                    packageName = controller.packageName,
                    appName = appName(context, controller.packageName),
                    summary =
                        listOfNotNull(
                            metadata?.getText(MediaMetadata.METADATA_KEY_TITLE),
                            metadata?.getText(MediaMetadata.METADATA_KEY_ARTIST),
                        ).joinToString(" · "),
                    isMedia = true,
                    albumArt = MediaSessionSource.artwork(context, metadata),
                    json =
                        runCatching { mediaJson(context, controller) }
                            .getOrElse { JSONObject().put("package", controller.packageName).put("error", it.toString()) },
                )
            }

        return media + notifications
    }

    // Tokens from notifications cover sessions that are inactive or not returned by the session manager
    private fun mediaControllers(
        context: Context,
        notifications: List<StatusBarNotification>,
    ): List<MediaController> {
        val sessions =
            runCatching {
                context
                    .getSystemService(MediaSessionManager::class.java)
                    .getActiveSessions(ComponentName(context, NotificationListener::class.java))
            }.getOrDefault(emptyList())
        val fromNotifications =
            notifications.mapNotNull { sbn ->
                runCatching {
                    @Suppress("DEPRECATION")
                    sbn.notification.extras
                        .getParcelable<MediaSession.Token>(Notification.EXTRA_MEDIA_SESSION)
                        ?.let { MediaController(context, it) }
                }.getOrNull()
            }
        return (sessions + fromNotifications).distinctBy { it.sessionToken }
    }

    fun buildReport(entries: List<Entry>): String =
        JSONObject()
            .put("appVersion", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            .put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
            .put("sdk", Build.VERSION.SDK_INT)
            .put("build", Build.DISPLAY)
            .put("generatedAt", System.currentTimeMillis())
            .put("mediaSessions", JSONArray(entries.filter { it.isMedia }.map { it.json }))
            .put("notifications", JSONArray(entries.filterNot { it.isMedia }.map { it.json }))
            .toString(2)

    private fun appName(
        context: Context,
        packageName: String,
    ): String =
        runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        }.getOrDefault(packageName)

    private fun notificationJson(
        context: Context,
        sbn: StatusBarNotification,
        ranking: NotificationListenerService.RankingMap?,
    ): JSONObject {
        val n = sbn.notification
        val json =
            JSONObject()
                .put("package", sbn.packageName)
                .put("appName", appName(context, sbn.packageName))
                .put("appVersion", runCatching { context.packageManager.getPackageInfo(sbn.packageName, 0).versionName }.getOrNull())
                .put("opPackage", if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) sbn.opPkg else null)
                .put("key", sbn.key)
                .put("id", sbn.id)
                .put("tag", sbn.tag)
                .put("uid", sbn.uid)
                .put("user", sbn.user.toString())
                .put("groupKey", sbn.groupKey)
                .put("postTime", sbn.postTime)
                .put("when", n.`when`)
                .put("flags", n.flags)
                .put("isOngoing", sbn.isOngoing)
                .put("isClearable", sbn.isClearable)
                .put("isGroupSummary", n.flags and Notification.FLAG_GROUP_SUMMARY != 0)
                .put("isForegroundService", n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0)
                .put("liveUpdateRequested", n.extras.getBoolean("android.requestPromotedOngoing", false))
                .put("shortCriticalText", toJson(n.extras.getCharSequence("android.shortCriticalText")))
                .put("category", n.category)
                .put("group", n.group)
                .put("sortKey", n.sortKey)
                .put("visibility", n.visibility)
                .put("color", n.color)
                .put("number", n.number)
                .put("tickerText", toJson(n.tickerText))
                .put("hasContentIntent", n.contentIntent != null)
                .put("hasDeleteIntent", n.deleteIntent != null)
                .put("hasFullScreenIntent", n.fullScreenIntent != null)
                .put("smallIcon", iconJson(context, n.smallIcon))
                .put("largeIcon", iconJson(context, n.getLargeIcon()))
                .put("contentIntent", pendingIntentJson(n.contentIntent))
                .put("deleteIntent", pendingIntentJson(n.deleteIntent))
                .put("fullScreenIntent", pendingIntentJson(n.fullScreenIntent))
                .put("sound", toJson(n.sound?.toString()))
                .put("vibrate", toJson(n.vibrate))
                .put("defaults", n.defaults)
                .put("extras", toJson(n.extras))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            json
                .put("channelId", n.channelId)
                .put("shortcutId", n.shortcutId)
                .put("timeoutAfter", n.timeoutAfter)
                .put("badgeIconType", n.badgeIconType)
                .put("groupAlertBehavior", n.groupAlertBehavior)
                .put("settingsText", toJson(n.settingsText))
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            json.put("locusId", n.locusId?.id)
            n.bubbleMetadata?.let { bubble ->
                json.put(
                    "bubble",
                    JSONObject()
                        .put("shortcutId", if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) bubble.shortcutId else null)
                        .put("intent", pendingIntentJson(bubble.intent))
                        .put("icon", iconJson(context, bubble.icon))
                        .put("desiredHeight", bubble.desiredHeight)
                        .put("autoExpand", bubble.autoExpandBubble)
                        .put("suppressNotification", bubble.isNotificationSuppressed),
                )
            }
        }

        if (Build.VERSION.SDK_INT >= 36) {
            json
                .put("isPromotedOngoing", n.flags and Notification.FLAG_PROMOTED_ONGOING != 0)
                .put("hasPromotableCharacteristics", n.hasPromotableCharacteristics())
        }

        json.put("actions", JSONArray(n.actions.orEmpty().map { actionJson(context, it) }))

        val rank = NotificationListenerService.Ranking()
        if (ranking?.getRanking(sbn.key, rank) == true) {
            val rankJson =
                JSONObject()
                    .put("rank", rank.rank)
                    .put("isAmbient", rank.isAmbient)
                    .put("matchesInterruptionFilter", rank.matchesInterruptionFilter())
                    .put("suppressedVisualEffects", rank.suppressedVisualEffects)
                    .put("overrideGroupKey", rank.overrideGroupKey)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                rankJson
                    .put("importance", rank.importance)
                    .put("importanceExplanation", toJson(rank.importanceExplanation))
                    .put("canShowBadge", rank.canShowBadge())
                    .put("channel", channelJson(rank.channel))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                rankJson.put("userSentiment", rank.userSentiment).put("isSuspended", rank.isSuspended)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                rankJson
                    .put("canBubble", rank.canBubble())
                    .put("smartReplies", toJson(rank.smartReplies))
                    .put("smartActions", JSONArray(rank.smartActions.map { actionJson(context, it) }))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                rankJson
                    .put("isConversation", rank.isConversation)
                    .put("conversationShortcutId", rank.conversationShortcutInfo?.id)
            }
            json.put("ranking", rankJson)
        }

        @Suppress("DEPRECATION")
        listOf(
            "contentView" to n.contentView,
            "bigContentView" to n.bigContentView,
            "headsUpContentView" to n.headsUpContentView,
            "tickerView" to n.tickerView,
            "publicContentView" to n.publicVersion?.contentView,
            "publicBigContentView" to n.publicVersion?.bigContentView,
        ).forEach { (name, views) ->
            if (views != null) json.put(name, remoteViewsJson(context, views))
        }

        n.publicVersion?.let { json.put("publicVersionExtras", toJson(it.extras)) }
        return json
    }

    private fun actionJson(
        context: Context,
        action: Notification.Action,
    ): JSONObject {
        val json =
            JSONObject()
                .put("title", toJson(action.title))
                .put("icon", iconJson(context, action.getIcon()))
                .put("intent", pendingIntentJson(action.actionIntent))
                .put(
                    "remoteInputs",
                    JSONArray(
                        action.remoteInputs.orEmpty().map {
                            JSONObject()
                                .put("resultKey", it.resultKey)
                                .put("label", toJson(it.label))
                                .put("choices", toJson(it.choices))
                                .put("allowFreeFormInput", it.allowFreeFormInput)
                        },
                    ),
                ).put("extras", toJson(action.extras))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) json.put("allowGeneratedReplies", action.allowGeneratedReplies)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) json.put("semanticAction", action.semanticAction)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) json.put("isContextual", action.isContextual)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) json.put("isAuthenticationRequired", action.isAuthenticationRequired)
        return json
    }

    private fun pendingIntentJson(intent: PendingIntent?): JSONObject? {
        if (intent == null) return null
        val json = JSONObject().put("creatorPackage", intent.creatorPackage)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            json
                .put(
                    "target",
                    when {
                        intent.isActivity -> "activity"
                        intent.isBroadcast -> "broadcast"
                        intent.isForegroundService -> "foregroundService"
                        intent.isService -> "service"
                        else -> "unknown"
                    },
                ).put("immutable", intent.isImmutable)
        }
        return json
    }

    private fun iconJson(
        context: Context,
        icon: Icon?,
    ): JSONObject? {
        if (icon == null) return null
        val json = JSONObject()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                json.put("type", icon.type)
                if (icon.type == Icon.TYPE_RESOURCE) {
                    val resources = context.packageManager.getResourcesForApplication(icon.resPackage)
                    json
                        .put("resPackage", icon.resPackage)
                        .put("resId", icon.resId)
                        .put("resName", runCatching { resources.getResourceName(icon.resId) }.getOrNull())
                }
                if (icon.type == Icon.TYPE_URI || icon.type == Icon.TYPE_URI_ADAPTIVE_BITMAP) {
                    json.put("uri", icon.uri.toString())
                }
            }
            json.put("drawable", drawableJson(icon.loadDrawable(context)))
        }.onFailure { json.put("error", it.toString()) }
        return json
    }

    private fun drawableJson(drawable: Drawable?): String? =
        drawable?.let { "${it.javaClass.simpleName} ${it.intrinsicWidth}x${it.intrinsicHeight}" }

    private fun channelJson(channel: NotificationChannel?): JSONObject? {
        if (channel == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val json =
            JSONObject()
                .put("id", channel.id)
                .put("name", channel.name?.toString())
                .put("description", channel.description)
                .put("importance", channel.importance)
                .put("group", channel.group)
                .put("lockscreenVisibility", channel.lockscreenVisibility)
                .put("sound", channel.sound?.toString())
                .put("vibration", channel.shouldVibrate())
                .put("lights", channel.shouldShowLights())
                .put("showBadge", channel.canShowBadge())
                .put("bypassDnd", channel.canBypassDnd())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) json.put("canBubble", channel.canBubble())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            json.put("parentChannelId", channel.parentChannelId).put("conversationId", channel.conversationId)
        }
        return json
    }

    // Custom layouts keep their text, buttons and chronometers out of extras, so they have to be inflated.
    // An AppCompat activity context swaps in AppCompat widgets, which RemoteViews rejects.
    private fun remoteViewsJson(
        context: Context,
        views: RemoteViews,
    ): JSONObject {
        val json = JSONObject().put("package", views.`package`).put("layoutId", views.layoutId)
        runCatching {
            val resources = context.packageManager.getResourcesForApplication(views.`package`)
            json.put("layoutName", resources.getResourceName(views.layoutId))
        }
        runCatching {
            val appContext = context.applicationContext
            val root = views.apply(appContext, FrameLayout(appContext))
            runCatching {
                root.measure(
                    View.MeasureSpec.makeMeasureSpec(appContext.resources.displayMetrics.widthPixels, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                )
                root.layout(0, 0, root.measuredWidth, root.measuredHeight)
            }
            val clickable = JSONArray()
            json.put("tree", viewJson(root, clickable)).put("clickableViews", clickable)
        }.onFailure { json.put("error", Log.getStackTraceString(it).take(MAX_STRING_LENGTH)) }
        return json
    }

    private fun viewJson(
        view: View,
        clickable: JSONArray,
    ): JSONObject {
        val json = JSONObject().put("type", view.javaClass.name)

        fun add(
            name: String,
            value: () -> Any?,
        ) {
            runCatching { json.put(name, toJson(value())) }
        }

        add("viewId") { view.takeIf { it.id != View.NO_ID }?.resources?.getResourceName(view.id) }
        add("visible") { view.visibility == View.VISIBLE }
        add("bounds") { "${view.left},${view.top} ${view.width}x${view.height}" }
        add("contentDescription") { view.contentDescription }
        add("clickable") { view.hasOnClickListeners() }
        add("longClickable") { view.isLongClickable }
        add("enabled") { view.isEnabled }
        add("selected") { view.isSelected }
        add("alpha") { view.alpha }
        add("background") { drawableJson(view.background) }
        if (view is ImageView) add("image") { drawableJson(view.drawable) }
        if (view is TextView) {
            add("text") { view.text }
            add("hint") { view.hint }
            add("textSize") { view.textSize }
            add("textColor") { "#%08X".format(view.currentTextColor) }
            add("compoundDrawables") {
                view.compoundDrawablesRelative.map { drawableJson(it) }.takeIf { list -> list.any { it != null } }
            }
        }
        if (view is Chronometer) {
            add("base") { view.base }
            add("countDown") { view.isCountDown }
            add("format") { view.format }
        }
        if (view is CompoundButton) add("checked") { view.isChecked }
        if (view is ProgressBar) {
            add("progress") { view.progress }
            add("max") { view.max }
            add("indeterminate") { view.isIndeterminate }
        }
        if (view.hasOnClickListeners()) clickable.put(JSONObject(json.toString()))
        if (view is ViewGroup) {
            json.put("children", JSONArray((0 until view.childCount).map { viewJson(view.getChildAt(it), clickable) }))
        }
        return json
    }

    private fun mediaJson(
        context: Context,
        controller: MediaController,
    ): JSONObject {
        val json =
            JSONObject()
                .put("package", controller.packageName)
                .put("appName", appName(context, controller.packageName))
                .put("flags", controller.flags)
                .put("queueTitle", toJson(controller.queueTitle))
                .put("queueSize", controller.queue?.size)
                .put("ratingType", controller.ratingType)
                .put("sessionExtras", toJson(controller.extras))

        controller.playbackState?.let { state ->
            json.put(
                "playbackState",
                JSONObject()
                    .put("state", state.state)
                    .put("position", state.position)
                    .put("speed", state.playbackSpeed.toDouble())
                    .put("lastPositionUpdateTime", state.lastPositionUpdateTime)
                    .put("actions", state.actions)
                    .put(
                        "customActions",
                        JSONArray(
                            state.customActions.map {
                                JSONObject()
                                    .put("action", it.action)
                                    .put("name", it.name?.toString())
                                    .put("extras", toJson(it.extras))
                            },
                        ),
                    ).put("extras", toJson(state.extras)),
            )
        }

        controller.metadata?.let { metadata ->
            val values = JSONObject()
            metadata.keySet().forEach { key ->
                val value =
                    metadata.getText(key)
                        ?: runCatching { metadata.getBitmap(key) }.getOrNull()
                        ?: runCatching { metadata.getRating(key) }.getOrNull()
                        ?: metadata.getLong(key)
                values.put(key, toJson(value))
            }
            json.put("metadata", values)
        }

        controller.playbackInfo?.let {
            json.put(
                "playbackInfo",
                JSONObject()
                    .put("playbackType", it.playbackType)
                    .put("volume", it.currentVolume)
                    .put("maxVolume", it.maxVolume),
            )
        }
        return json
    }

    // Images are reduced to their dimensions to keep the report small enough for the clipboard
    @Suppress("DEPRECATION")
    private fun toJson(value: Any?): Any? =
        when (value) {
            null -> null
            is Boolean, is Int, is Long -> value
            is Float -> if (value.isFinite()) value.toDouble() else value.toString()
            is Double -> if (value.isFinite()) value else value.toString()
            is CharSequence -> value.toString().take(MAX_STRING_LENGTH)
            is Bundle ->
                JSONObject().also { json ->
                    value.keySet().forEach { key ->
                        json.put(key, runCatching { toJson(value.get(key)) }.getOrElse { "unreadable: $it" } ?: JSONObject.NULL)
                    }
                }
            is Bitmap -> "Bitmap ${value.width}x${value.height}"
            is Icon -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) "Icon type=${value.type}" else "Icon"
            is Person -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) "Person ${value.name}" else "Person"
            is MediaSession.Token -> "MediaSession.Token"
            is Array<*> -> JSONArray(value.take(50).map { toJson(it) })
            is Iterable<*> -> JSONArray(value.take(50).map { toJson(it) })
            is IntArray -> JSONArray(value.take(50))
            is LongArray -> JSONArray(value.take(50))
            is BooleanArray -> JSONArray(value.take(50))
            is ShortArray -> JSONArray(value.take(50).map { it.toInt() })
            is FloatArray -> JSONArray(value.take(50).map { toJson(it) })
            is DoubleArray -> JSONArray(value.take(50).map { toJson(it) })
            is CharArray -> String(value).take(MAX_STRING_LENGTH)
            is PendingIntent -> pendingIntentJson(value)
            is ByteArray -> "ByteArray ${value.size}"
            else -> "${value.javaClass.name}: ${value.toString().take(MAX_STRING_LENGTH)}"
        }
}
