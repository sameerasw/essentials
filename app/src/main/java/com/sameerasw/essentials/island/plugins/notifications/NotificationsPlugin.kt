package com.sameerasw.essentials.island.plugins.notifications

import com.sameerasw.essentials.island.model.QueueOverflow

import com.sameerasw.essentials.island.model.QueueInfo
import com.sameerasw.essentials.island.model.StackIcon
import com.sameerasw.essentials.island.model.IslandShade
import com.sameerasw.essentials.island.model.IslandShadeHost
import com.sameerasw.essentials.island.model.ShadeEntry
import com.sameerasw.essentials.island.model.ShadeGroup
import com.sameerasw.essentials.island.model.ShadeSection
import android.content.res.Configuration
import android.widget.Toast
import kotlin.math.ceil
import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import android.graphics.Bitmap
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.model.ActiveNotificationAlert
import com.sameerasw.essentials.domain.model.NotificationActionItem
import com.sameerasw.essentials.island.model.SideBubble
import com.sameerasw.essentials.island.model.SideBubblePriority
import com.sameerasw.essentials.island.model.CompactCell
import com.sameerasw.essentials.island.model.CompactPlacement
import com.sameerasw.essentials.island.model.ExpandedContent
import com.sameerasw.essentials.island.model.InteractionOverrides
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.IslandPriority
import com.sameerasw.essentials.island.model.IslandStage
import com.sameerasw.essentials.island.state.MarqueeProgress
import com.sameerasw.essentials.island.model.LineContent
import com.sameerasw.essentials.island.model.PluginRequest
import com.sameerasw.essentials.island.plugins.BaseIslandPlugin
import com.sameerasw.essentials.island.plugins.launchPackage
import com.sameerasw.essentials.island.plugins.sendPendingIntent
import com.sameerasw.essentials.island.plugins.soften
import com.sameerasw.essentials.island.ui.IslandMotion
import com.sameerasw.essentials.island.ui.IslandStackOverlap
import com.sameerasw.essentials.island.ui.components.IslandBitmap
import com.sameerasw.essentials.island.ui.components.NotificationGlyph
import com.sameerasw.essentials.island.ui.components.IslandIcon
import com.sameerasw.essentials.services.NotificationListener
import com.sameerasw.essentials.utils.HapticUtil

class NotificationsPlugin : BaseIslandPlugin() {
    override val id = "notifications"

    override val settingKeys = setOf(
        SettingsRepository.KEY_ISLAND_CATCH_UP_ENABLED,
        SettingsRepository.KEY_ISLAND_NOTIF_PEEK_STYLE,
        SettingsRepository.KEY_ISLAND_NOTIF_PEEK_ON_LANDSCAPE,
        SettingsRepository.KEY_ISLAND_SECONDARY_BUBBLE,
        SettingsRepository.KEY_ISLAND_LINE_STAGE_ENABLED,
        SettingsRepository.KEY_ISLAND_SHOW_GLOW,
        SettingsRepository.KEY_ISLAND_NOTIF_THEMED_BUBBLE,
        SettingsRepository.KEY_ISLAND_THEMED_APP_ICONS,
        SettingsRepository.KEY_ISLAND_NOTIF_QUEUE,
        SettingsRepository.KEY_ISLAND_NOTIF_SKIP_SILENT,
        SettingsRepository.KEY_ISLAND_NOTIF_SHOW_TIME,
        SettingsRepository.KEY_ISLAND_NOTIF_FOLLOW_DND,
        SettingsRepository.KEY_ISLAND_NOTIF_FILTER_APPS,
        SettingsRepository.KEY_ISLAND_NOTIF_FILTER_APPS_LIST,
        SettingsRepository.KEY_ISLAND_NOTIF_FILTER_MODE,
        SettingsRepository.KEY_ISLAND_NOTIF_FILTER_CATEGORIES,
        SettingsRepository.KEY_ISLAND_LIVE_UPDATES_FILTER_APPS,
        SettingsRepository.KEY_ISLAND_LIVE_UPDATES_SELECTED_APPS,
        SettingsRepository.KEY_ISLAND_SHOW_NOTIFICATIONS,
        SettingsRepository.KEY_ISLAND_NOTIF_HUB,
        SettingsRepository.KEY_ISLAND_NOTIF_HUB_ICONS,
        SettingsRepository.KEY_ISLAND_NOTIF_HUB_ORDER,
        SettingsRepository.KEY_ISLAND_NOTIF_HUB_CHAT_PICTURES,
        SettingsRepository.KEY_ISLAND_NOTIF_HUB_OVERFLOW,
        SettingsRepository.KEY_ISLAND_NOTIF_HUB_SILENT,
        SettingsRepository.KEY_ISLAND_NOTIF_HUB_GROUP,
        SettingsRepository.KEY_ISLAND_NOTIF_DISABLE_LOCKED,
        SettingsRepository.KEY_ISLAND_NOTIF_CONCEAL_LOCKED,
        SettingsRepository.KEY_ISLAND_NOTIF_CONCEAL_CHAT_PICTURES,
        SettingsRepository.KEY_ISLAND_OTP_ENABLED,
        SettingsRepository.KEY_ISLAND_OTP_TAP_TO_COPY,
        SettingsRepository.KEY_ISLAND_OTP_DISMISS_AFTER_COPY,
        SettingsRepository.KEY_ISLAND_OTP_BYPASS_FILTER,
        SettingsRepository.KEY_ISLAND_OTP_TIMEOUT_MS,
    )

    private val alerts = ArrayDeque<ActiveNotificationAlert>()
    private val seen = HashSet<String>()
    private var currentIndex = 0
    
    private var manualPick = false
    
    private var pendingPopUp = false
    private var catchingUp = false
    private var pinnedKey: String? = null

    private fun busyElsewhere(): Boolean {
        val c = ctx ?: return false
        val stage = c.currentStage()
        return c.focusedKey() != ITEM_KEY && (stage == IslandStage.Line || stage == IslandStage.Expanded)
    }

    private var wasHere = false

    override fun onFocusChanged(stage: IslandStage, focusedKey: String?) {
        val here = focusedKey == ITEM_KEY && (stage == IslandStage.Line || stage == IslandStage.Expanded)
        val left = wasHere && !here
        wasHere = here
        if (left && !pendingPopUp && alerts.isNotEmpty() && currentAlert()?.hubOnly == false && settings.isIslandCatchUpEnabled()) {
            val c = ctx
            if (c != null) {
                c.mainHandler.removeCallbacks(timeoutRunnable)
                c.mainHandler.removeCallbacks(catchUpRunnable)
                if (!settings.isIslandCatchUpInfinite()) c.mainHandler.postDelayed(catchUpRunnable, settings.getIslandCatchUpTimeoutMs())
            }
            pinLatest()
            catchingUp = true
        }
        if (catchingUp) render()
        if (!pendingPopUp || alerts.isEmpty()) return
        if (stage == IslandStage.Line || stage == IslandStage.Expanded) return
        pendingPopUp = false
        scheduleTimeout()
        popUp()
    }

    private fun currentAlert(): ActiveNotificationAlert? = alerts.getOrNull(currentIndex.coerceIn(0, (alerts.size - 1).coerceAtLeast(0)))

    private fun waitingInOrder(current: ActiveNotificationAlert): List<ActiveNotificationAlert> {
        val index = alerts.indexOf(current)
        if (index < 0) return alerts.filter { it !== current }
        return alerts.drop(index + 1) + alerts.take(index).asReversed()
    }

    private fun markSeen() {
        currentAlert()?.let { seen.add(it.key) }
    }

    private fun cycles(from: ActiveNotificationAlert, to: ActiveNotificationAlert) = from.hubOnly || !to.hubOnly

    private fun advanceCurrent() {
        if (alerts.size < 2) return
        val start = currentIndex.coerceIn(0, alerts.size - 1)
        val from = alerts[start]
        for (offset in 1 until alerts.size) {
            val index = (start + offset) % alerts.size
            if (cycles(from, alerts[index])) {
                currentIndex = index
                markSeen()
                return
            }
        }
    }

    private fun advanceToUnseen(): Boolean {
        if (alerts.size < 2) return false
        val start = currentIndex.coerceIn(0, alerts.size - 1)
        for (offset in 1 until alerts.size) {
            val index = (start + offset) % alerts.size
            if (alerts[index].key !in seen) {
                currentIndex = index
                markSeen()
                return true
            }
        }
        return false
    }

    private fun select(key: String) {
        val c = ctx ?: return
        val index = alerts.indexOfFirst { it.key == key }
        if (index < 0) return
        catchingUp = false
        val here = showingHere()
        if (here && index == currentIndex) return
        currentIndex = index
        markSeen()
        manualPick = true
        pendingPopUp = false
        scheduleTimeout()
        render()
        if (!here) {
            autoExpanded = false
            c.request(PluginRequest.Expand(ITEM_KEY))
        }
    }
    private var registered = false
    private var autoExpanded = false

    private val timeoutRunnable = Runnable { if (!IslandShade.isOpen) onTimeout() }
    private val catchUpRunnable = Runnable {
        if (IslandShade.isOpen) return@Runnable
        if (ctx?.isContentSuppressed?.invoke() == true) catchUpPaused = true else endSession()
    }

    private val replied = HashMap<String, Long>()
    private var catchUpPaused = false
    private var copiedKey: String? = null
    private var postedWhileCopied = false
    private val copiedRunnable = Runnable { finishCopy() }

    private val listener = object : NotificationListener.NotificationAlertListener {
        override fun onNotificationAlertPosted(alert: ActiveNotificationAlert) {
            ctx?.mainHandler?.post { onPosted(alert) }
        }

        override fun onNotificationAlertRemoved(key: String) {
            ctx?.mainHandler?.post { onRemoved(key) }
        }

        override fun onNotificationAlertsInvalidated() {
            ctx?.mainHandler?.post { if (hub()) syncHub() }
        }
    }

    // Dismissals made in the shade, held back until it closes so they can be undone
    private class Held(val timestamps: Map<String, Long>, val snooze: Boolean = false, val clearedAll: Boolean = false)

    private val held = ArrayList<Held>()

    private fun isHeld(alert: ActiveNotificationAlert) = held.any { (it.timestamps[alert.key] ?: Long.MIN_VALUE) >= alert.timestamp }

    private fun hold(entry: Held) {
        held.add(entry)
        if (settings.isIslandNotifDismissalUndoEnabled()) syncShade() else commitHeld()
        syncShade()
    }

    private fun commitHeld() {
        val pending = held.toList()
        held.clear()
        IslandShade.undoCount = 0
        pending.forEach { entry ->
            entry.timestamps.forEach { (key, timestamp) ->
                // A notification that updated after it was swiped away is new content, so it stays
                if (alerts.any { it.key == key && it.timestamp > timestamp }) return@forEach
                if (entry.snooze) {
                    runCatching { NotificationListener.instance?.snoozeNotification(key, SHADE_SNOOZE_MS) }
                } else {
                    NotificationListener.dismissNotification(key)
                }
                onRemoved(key)
            }
            if (entry.clearedAll) NotificationListener.dismissSilentNotifications()
        }
    }

    // While the shade is open the island only shows what arrived after it was opened
    private var openedWith = emptyMap<String, Long>()
    private var hideListed = false
    private val hideListedRunnable = Runnable {
        hideListed = true
        render()
    }

    private fun renderUnlisted() {
        val fresh = alerts.filter { it.timestamp > (openedWith[it.key] ?: Long.MIN_VALUE) }.sortedByDescending { it.timestamp }
        val newest = fresh.firstOrNull()
        if (newest == null) {
            publish(null)
            return
        }
        val stack = fresh.map { stackIconFor(it, current = it === newest) }
        publish(itemFor(newest).let { it.withStack(queue = null, stack = stack) })
    }

    private val shadeHost = object : IslandShadeHost {
        override fun onShadeOpened() {
            cancelTimers()
            IslandShade.elasticity = settings.getIslandNotifDismissElasticity()
            IslandShade.previewLines = settings.getIslandNotifPreviewLines()
            IslandShade.tapToExpand = settings.isIslandNotifTapToExpandEnabled()
            IslandShade.groups = shadeGroups()
            openedWith = alerts.associate { it.key to it.timestamp }
            // Lets an open card finish collapsing before its item leaves the island
            ctx?.mainHandler?.postDelayed(hideListedRunnable, IslandMotion.COLLAPSE_MS.toLong())
        }

        override fun onShadeClosed() {
            ctx?.mainHandler?.removeCallbacks(hideListedRunnable)
            hideListed = false
            commitHeld()
            render()
            if (alerts.isNotEmpty()) scheduleTimeout()
        }

        override fun open(key: String) {
            val alert = alerts.firstOrNull { it.key == key } ?: return
            IslandShade.close()
            if (!sendPendingIntent(context, alert.contentIntent)) launchPackage(context, alert.packageName)
            if (!alert.ongoing && (alert.autoCancel || settings.isIslandNotifForceDismissOnOpen())) {
                NotificationListener.dismissNotification(key)
                onRemoved(key)
            }
        }

        override fun dismiss(key: String) {
            val alert = alerts.firstOrNull { it.key == key } ?: return
            hold(Held(mapOf(key to alert.timestamp)))
        }

        override fun dismissGroup(keys: List<String>) {
            val timestamps = keys.mapNotNull { key ->
                alerts.firstOrNull { it.key == key && !it.ongoing }?.let { key to it.timestamp }
            }.toMap()
            if (timestamps.isEmpty()) return
            hold(Held(timestamps))
        }

        override fun snooze(key: String) {
            val alert = alerts.firstOrNull { it.key == key } ?: return
            hold(Held(mapOf(key to alert.timestamp), snooze = true))
        }

        override fun undo() {
            held.clear()
            syncShade()
        }

        override fun reply(key: String, action: NotificationActionItem, text: String) {
            if (alerts.none { it.key == key }) return
            val sent = !action.remoteInputs.isNullOrEmpty() && NotificationListener.instance?.performNotificationAction(action, text) == true
            if (sent) Toast.makeText(context, R.string.island_reply_sent, Toast.LENGTH_SHORT).show() else open(key)
        }

        override fun runAction(key: String, action: NotificationActionItem) {
            val alert = alerts.firstOrNull { it.key == key } ?: return
            HapticUtil.performStrongTickHaptic(context)
            if (action.pendingIntent != null) NotificationListener.instance?.performNotificationAction(action)
        }

        override fun clearAll() {
            val dismissible = alerts.filter { !it.ongoing && !isHeld(it) }
            if (dismissible.isEmpty()) return
            hold(Held(dismissible.associate { it.key to it.timestamp }, clearedAll = true))
        }
    }

    private fun shadeGroups(): List<ShadeGroup> {
        val (priority, others) = alerts.filterNot(::isHeld).partition { it.ongoing || it.isConversation }
        val (silent, normal) = others.partition { it.isSilent }
        val top = priority
            .sortedWith(compareByDescending<ActiveNotificationAlert> { it.isConversation }.thenByDescending { it.timestamp })
            .map { ShadeGroup(it.key, listOf(shadeEntry(it)), collapsible = false, section = ShadeSection.Priority) }
        val bottom = if (silent.isEmpty()) {
            emptyList()
        } else {
            listOf(
                ShadeGroup(
                    key = "${ShadeSection.Silent}",
                    entries = silent.sortedByDescending { it.timestamp }.map(::shadeEntry),
                    collapsible = true,
                    section = ShadeSection.Silent,
                ),
            )
        }
        return top + appGroups(normal, ShadeSection.Normal) + bottom
    }

    private fun appGroups(members: List<ActiveNotificationAlert>, section: ShadeSection): List<ShadeGroup> =
        members.sortedByDescending { it.timestamp }
            .groupBy { it.packageName }
            .flatMap { (pkg, apps) ->
                if (apps.size >= SHADE_COLLAPSE_COUNT) {
                    listOf(ShadeGroup("$section:$pkg", apps.map(::shadeEntry), collapsible = true, section = section))
                } else {
                    apps.map { ShadeGroup(it.key, listOf(shadeEntry(it)), collapsible = false, section = section) }
                }
            }

    private fun shadeEntry(alert: ActiveNotificationAlert): ShadeEntry {
        val hidden = concealed()
        val appName = appNameFor(context, alert)
        val (sender, message) = if (hidden) appName to "" else senderAndMessage(context, alert)
        val appIcon = alert.appIcon ?: alert.icon
        val chatIcon = alert.chatIcon.takeUnless { hidden && hidesChatPictures() }
        val conversation = alert.isConversation
        val face = if (conversation) chatIcon ?: appIcon else appIcon
        return ShadeEntry(
            key = alert.key,
            appName = appName,
            title = sender,
            message = message,
            fullMessage = if (hidden) "" else alert.expandedText ?: message,
            timestamp = alert.timestamp,
            accent = alert.appColor?.let { Color(soften(it)) },
            image = alert.image.takeUnless { hidden },
            actions = if (hidden) emptyList() else alert.actions,
            dismissible = !alert.ongoing,
            snoozable = !alert.ongoing && snoozeAvailable(),
            conversation = conversation,
            thumbnail = if (hidden) null else alert.image ?: chatIcon.takeUnless { conversation },
            badge = if (conversation && chatIcon != null) ({ size -> AlertIcon(alert, appIcon, size, circle = true) }) else null,
            shelfIcon = { size -> IslandBitmap(alert.smallIcon ?: appIcon, size, tint = LocalContentColor.current.takeIf { alert.smallIcon != null }, fallbackRes = R.drawable.rounded_notifications_unread_24) },
            icon = { size -> AlertIcon(alert, face, size, circle = true) },
        )
    }

    private fun syncShade() {
        if (!IslandShade.isOpen) return
        IslandShade.previewLines = settings.getIslandNotifPreviewLines()
        IslandShade.undoCount = alerts.count(::isHeld)
        if (alerts.isEmpty() || lockedOut()) {
            IslandShade.close()
        } else {
            IslandShade.groups = shadeGroups()
        }
    }

    override fun onStart() {
        IslandShade.host = shadeHost
        if (!registered) {
            NotificationListener.addNotificationAlertListener(listener)
            registered = true
        }
        if (hub()) syncHub()
    }

    override fun onStop() {
        IslandShade.close()
        held.clear()
        ShadeSummaries.clear()
        IslandShade.host = null
        if (registered) {
            NotificationListener.removeNotificationAlertListener(listener)
            registered = false
        }
        cancelTimers()
        ctx?.mainHandler?.removeCallbacks(unpinRunnable)
        pinnedKey = null
        alerts.clear()
        seen.clear()
    }

    override fun refresh() {
        if (ctx == null) return
        if (!settings.isIslandShowNotificationsEnabled()) {
            clearAll()
            return
        }
        if (hub()) {
            syncHub()
        } else {
            if (alerts.removeAll { it.hubOnly || it.ongoing }) currentIndex = currentIndex.coerceIn(0, (alerts.size - 1).coerceAtLeast(0))
            if (alerts.isEmpty()) clearAll() else render()
        }
    }

    private fun hub() = settings.isIslandNotifHubEnabled() && settings.isIslandShowNotificationsEnabled()

    private fun maxQueue() = if (hub()) HUB_MAX_QUEUE else MAX_QUEUE

    private var hubSyncGeneration = 0

    private fun syncHub() {
        val generation = ++hubSyncGeneration
        val listener = NotificationListener.instance
        if (listener == null) {
            applyHub(emptyList())
            return
        }
        listener.hubAlertsAsync { live ->
            if (generation == hubSyncGeneration && ctx != null) applyHub(live)
        }
    }

    private fun applyHub(allLive: List<ActiveNotificationAlert>) {
        val live = allLive.filter { passesFilters(it, forHub = true, includeSilent = true) }
        val liveKeys = live.mapTo(HashSet()) { it.key }
        val stale = alerts.filter { it.key !in liveKeys && !it.key.startsWith("simulated_") }
        stale.forEach { removeQuietly(it.key) }
        live.forEach { alert ->
            val index = alerts.indexOfFirst { it.key == alert.key }
            if (index >= 0) {
                alerts[index] = alert.copy(hubOnly = alerts[index].hubOnly)
            } else {
                insertSilently(alert)
            }
        }
        if (alerts.isEmpty()) clearAll() else render()
    }

    private fun removeQuietly(key: String) {
        val index = alerts.indexOfFirst { it.key == key }
        if (index < 0) return
        alerts.removeAt(index)
        seen.remove(key)
        if (index < currentIndex) currentIndex--
        currentIndex = currentIndex.coerceIn(0, (alerts.size - 1).coerceAtLeast(0))
    }

    private fun insertSilently(alert: ActiveNotificationAlert) {
        val at = alerts.indexOfFirst { it.timestamp < alert.timestamp }.let { if (it < 0) alerts.size else it }
        alerts.add(at, alert)
        if (at <= currentIndex && alerts.size > 1) currentIndex++
        seen.add(alert.key)
        while (alerts.size > maxQueue()) alerts.removeLast()
    }

    private fun addSilently(alert: ActiveNotificationAlert) {
        if (!passesFilters(alert, forHub = true, includeSilent = true)) {
            removeQuietly(alert.key)
            render()
            return
        }
        val index = alerts.indexOfFirst { it.key == alert.key }
        if (index >= 0) alerts[index] = alert.copy(hubOnly = alerts[index].hubOnly) else insertSilently(alert)
        render()
    }

    override fun onSuppressionChanged(suppressed: Boolean) {
        val c = ctx ?: return
        if (suppressed) {
            IslandShade.close()
            if (catchingUp) {
                c.mainHandler.removeCallbacks(catchUpRunnable)
                catchUpPaused = true
            }
        } else if (catchUpPaused) {
            catchUpPaused = false
            if (alerts.isNotEmpty() && catchingUp && !settings.isIslandCatchUpInfinite()) {
                c.mainHandler.postDelayed(catchUpRunnable, settings.getIslandCatchUpTimeoutMs())
            }
        }
    }

    override fun onUserInteraction(focusedKey: String?) {
        if (alerts.isEmpty() || pendingPopUp) return
        if (focusedKey == ITEM_KEY) autoExpanded = false
        ctx?.mainHandler?.removeCallbacks(catchUpRunnable)
        scheduleTimeout()
    }

    override fun onScreenStateChanged() {
        if (hub()) {
            syncHub()
            return
        }
        if (ctx?.isContentSuppressed?.invoke() == true) clearAll() else render()
    }

    private fun passesFilters(alert: ActiveNotificationAlert, forHub: Boolean = false, includeSilent: Boolean = false): Boolean {
        if (!includeSilent && alert.isSilent && settings.isIslandNotifSkipSilentEnabled() && (!forHub || (!alert.ongoing && !settings.isIslandNotifHubIncludeSilent()))) return false
        if (alert.blockedByDnd && settings.isIslandNotifFollowDndEnabled()) return false
        if (isOtp(alert) && settings.isIslandOtpBypassFilterEnabled()) return true
        return settings.getIslandNotifFilter()?.allows(alert.packageName, alert.categoryId) != false
    }

    private fun otpCodeOf(alert: ActiveNotificationAlert) = alert.otpCode?.takeIf { settings.isIslandOtpEnabled() }

    private fun isOtp(alert: ActiveNotificationAlert) = otpCodeOf(alert) != null

    private fun timeoutMs(): Long {
        val base = settings.getIslandTimeoutMs()
        return if (currentAlert()?.let(::otpCodeOf) != null) settings.getIslandOtpTimeoutMs() else base
    }

    private fun maskOtp(code: String) = formatOtp(code).map { if (it == ' ') ' ' else '•' }.joinToString("")

    private fun lockedOut(): Boolean {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val asleep = (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isInteractive == false
        return when (settings.getIslandLockMode(ITEM_KEY)) {
            SettingsRepository.ISLAND_LOCK_UNLOCKED -> keyguard?.isKeyguardLocked == true || asleep
            SettingsRepository.ISLAND_LOCK_UNLOCKED_KEYGUARD -> keyguard?.isDeviceLocked == true || asleep
            else -> false
        }
    }

    private fun concealed(): Boolean =
        settings.getBoolean(SettingsRepository.KEY_ISLAND_NOTIF_CONCEAL_LOCKED, false) &&
            (context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isKeyguardLocked == true

    private fun onPosted(alert: ActiveNotificationAlert) {
        val c = ctx ?: return
        if (alert.hubOnly) {
            if (hub()) addSilently(alert)
            return
        }
        if (c.isContentSuppressed() || lockedOut() || !settings.isIslandShowNotificationsEnabled() || !passesFilters(alert)) {
            if (hub()) addSilently(alert.copy(hubOnly = true))
            return
        }
        val existing = alerts.indexOfFirst { it.key == alert.key }
        if (existing >= 0 && !alerts[existing].hubOnly) {
            alerts[existing] = alert
            render()
            return
        }
        val now = System.currentTimeMillis()
        replied.values.removeAll { now - it > REPLY_REPOST_WINDOW_MS }
        if (replied.containsKey(alert.key)) {
            if (existing >= 0) addSilently(alert.copy(hubOnly = true))
            return
        }
        // A quiet hub entry that alerts again pops up like a new one
        if (existing >= 0) removeQuietly(alert.key)
        if (copiedKey != null) {
            alerts.addLast(alert)
            while (alerts.size > MAX_QUEUE) alerts.removeFirst()
            postedWhileCopied = true
            return
        }
        c.mainHandler.removeCallbacks(catchUpRunnable)
        catchingUp = false
        if (IslandShade.isOpen || (queueEnabled() && showingHere())) {
            alerts.addLast(alert)
            while (alerts.size > maxQueue()) {
                alerts.removeAt(if (currentIndex == 0) 1 else 0)
                if (currentIndex > 0) currentIndex--
            }
            render()
            return
        }
        val waiting = pendingPopUp && queueEnabled()
        if (waiting) alerts.addLast(alert) else alerts.addFirst(alert)
        if (!waiting) currentIndex = 0
        manualPick = false
        val cap = if (queueEnabled()) maxQueue() else 1
        while (alerts.size > cap) alerts.removeLast()
        if (minimal()) {
            pendingPopUp = false
            holdMinimal()
            render()
            return
        }
        if (busyElsewhere()) {
            pendingPopUp = true
            cancelTimers()
            render()
            return
        }
        scheduleTimeout()
        render()
        popUp()
    }

    private fun alwaysExpands(alert: ActiveNotificationAlert) =
        settings.loadIslandNotifExpandApps().any { it.isEnabled && it.packageName == alert.packageName }

    private fun showingHere(): Boolean {
        val c = ctx ?: return false
        val stage = c.currentStage()
        return c.focusedKey() == ITEM_KEY && (stage == IslandStage.Line || stage == IslandStage.Expanded)
    }

    private fun popUp() {
        val c = ctx ?: return
        if (minimal()) return
        val otpNeedsExpand = currentAlert()?.let(::isOtp) == true && !settings.isIslandOtpTapToCopyEnabled()
        val lineAvailable = settings.isIslandLineStageEnabled() && !otpNeedsExpand &&
            (peekStyle() != SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_EXPANDED || peeksForLandscape()) &&
            currentAlert()?.let(::alwaysExpands) != true
        markSeen()
        c.request(
            if (lineAvailable) PluginRequest.Peek(ITEM_KEY, timeoutMs(), sticky = true)
            else PluginRequest.Expand(ITEM_KEY).also { autoExpanded = true },
        )
    }

    private fun onRemoved(key: String) {
        val index = alerts.indexOfFirst { it.key == key }
        if (index < 0) return
        val removed = alerts.removeAt(index).also { seen.remove(it.key) }
        val wasCurrent = index == currentIndex && !removed.hubOnly
        if (index < currentIndex) currentIndex--
        currentIndex = currentIndex.coerceIn(0, (alerts.size - 1).coerceAtLeast(0))
        if (wasCurrent && alerts.getOrNull(currentIndex)?.hubOnly == true) {
            val fresh = (currentIndex until alerts.size).firstOrNull { !alerts[it].hubOnly }
                ?: (currentIndex - 1 downTo 0).firstOrNull { !alerts[it].hubOnly }
            if (fresh != null) {
                currentIndex = fresh
                markSeen()
            }
        }
        if (alerts.isEmpty()) clearAll() else render()
    }

    private fun onTimeout() {
        val c = ctx ?: return
        if (pendingPopUp) return
        if (settings.isIslandTimeoutAfterMarqueeEnabled() && c.currentStage() == IslandStage.Line) {
            val remaining = MarqueeProgress.remainingMs()
            if (remaining > 0L) {
                c.mainHandler.removeCallbacks(timeoutRunnable)
                c.mainHandler.postDelayed(timeoutRunnable, remaining + MARQUEE_SETTLE_MS)
                return
            }
        }
        if (showingHere() && alerts.size > 1 && !manualPick && advanceToUnseen()) {
            scheduleTimeout()
            render()
            if (c.currentStage() == IslandStage.Line) popUp()
            return
        }
        if (manualPick) {
            if (c.focusedKey() == ITEM_KEY && c.currentStage() == IslandStage.Expanded && !autoExpanded) {
                scheduleTimeout()
                return
            }
            if (c.focusedKey() == ITEM_KEY) c.request(PluginRequest.Collapse(ITEM_KEY))
            endSession()
            return
        }
        if (c.focusedKey() == ITEM_KEY && c.currentStage() == IslandStage.Line) {
            c.request(PluginRequest.Collapse(ITEM_KEY))
        } else if (c.focusedKey() == ITEM_KEY && c.currentStage() == IslandStage.Expanded) {
            if (autoExpanded) {
                autoExpanded = false
                c.request(PluginRequest.Collapse(ITEM_KEY))
            }
            scheduleTimeout()
            return
        }
        if (settings.isIslandCatchUpEnabled() && alerts.isNotEmpty() && currentAlert()?.hubOnly == false) {
            if (!settings.isIslandCatchUpInfinite()) c.mainHandler.postDelayed(catchUpRunnable, settings.getIslandCatchUpTimeoutMs())
            pinLatest()
            catchingUp = true
            render()
            return
        }
        endSession()
    }

    private fun holdMinimal() {
        val c = ctx ?: return
        if (!settings.isIslandCatchUpEnabled()) {
            scheduleTimeout()
            return
        }
        cancelTimers()
        pinLatest()
        catchingUp = true
        if (!settings.isIslandCatchUpInfinite()) c.mainHandler.postDelayed(catchUpRunnable, settings.getIslandCatchUpTimeoutMs())
    }

    private val unpinRunnable = Runnable {
        pinnedKey = null
        render()
    }

    // The newest notification that just dropped into the catch-up bubble leads and gets a ring for the catch-up timeout
    private fun pinLatest() {
        val c = ctx ?: return
        if (!hub() || settings.getIslandNotifHubOrder() != SettingsRepository.ISLAND_NOTIF_HUB_ORDER_DYNAMIC) return
        c.mainHandler.removeCallbacks(unpinRunnable)
        pinnedKey = currentAlert()?.takeIf { !it.hubOnly }?.key
        if (pinnedKey == null) return
        val stay = settings.getIslandCatchUpStoredMs()
        if (stay > 0L) c.mainHandler.postDelayed(unpinRunnable, stay)
    }

    private fun bubbleCells(): Int {
        if (!hub()) return 1
        val cap = settings.getIslandNotifHubIcons().let { if (it == 0) AUTO_CELL_ICONS else it }
        val count = hubEntries().size
        val shown = count.coerceIn(1, cap)
        val overflow = if (count > cap && settings.getIslandNotifHubOverflow() != QueueOverflow.None) 0.3f else 0f
        return ceil(1f + 0.55f * (shown - 1) + overflow).toInt()
    }

    private fun priorityRank(alert: ActiveNotificationAlert) = when {
        alert.ongoing -> 0
        alert.isConversation -> 1
        alert.isSilent -> 3
        else -> 2
    }

    private class HubEntry(val key: String, val alerts: List<ActiveNotificationAlert>, val grouped: Boolean) {
        val lead = alerts.first()
        val timestamp = alerts.maxOf { it.timestamp }
    }

    private fun entryRank(entry: HubEntry) = if (entry.grouped) {
        if (entry.alerts.all { it.isSilent }) 3 else 2
    } else {
        priorityRank(entry.lead)
    }

    // Live updates and conversations always stand alone, everything else can fold into one entry per app
    private fun hubEntries(): List<HubEntry> {
        val shown = alerts
            .filter { !it.isSilent || it.ongoing || !settings.isIslandNotifSkipSilentEnabled() || settings.isIslandNotifHubIncludeSilent() }
            .sortedByDescending { it.timestamp }
        val entries = if (settings.isIslandNotifHubGroupByApps()) {
            val chats = settings.isIslandNotifHubPreferChatPictures()
            val standalone = shown.filter { it.ongoing || (chats && it.isConversation) }.map { HubEntry(it.key, listOf(it), grouped = false) }
            val groups = shown.filterNot { it.ongoing || (chats && it.isConversation) }
                .groupBy { it.packageName }
                .map { (pkg, members) -> if (members.size == 1) HubEntry(members.first().key, members, grouped = false) else HubEntry("group:$pkg", members, grouped = true) }
            standalone + groups
        } else {
            shown.map { HubEntry(it.key, listOf(it), grouped = false) }
        }
        val mode = settings.getIslandNotifHubOrder()
        val recent = entries.sortedByDescending { it.timestamp }
        if (mode == SettingsRepository.ISLAND_NOTIF_HUB_ORDER_RECENT) return recent
        val byPriority = recent.sortedBy(::entryRank)
        val pinned = pinnedKey
            ?.takeIf { mode == SettingsRepository.ISLAND_NOTIF_HUB_ORDER_DYNAMIC }
            ?.let { key -> byPriority.firstOrNull { entry -> entry.alerts.any { it.key == key } } }
        return if (pinned != null) listOf(pinned) + byPriority.filter { it !== pinned } else byPriority
    }

    private fun carouselOrder(): List<ActiveNotificationAlert> {
        if (!hub()) return alerts
        val ordered = hubEntries().flatMap { it.alerts }
        return ordered + alerts.filter { a -> ordered.none { it === a } }
    }

    private fun hubIconFor(entry: HubEntry): StackIcon {
        val highlight = pinnedKey?.let { key -> entry.alerts.any { it.key == key } } == true
        if (!entry.grouped) return stackIconFor(entry.lead, current = false, highlight = highlight)
        val icon = entry.lead.appIcon ?: entry.lead.icon
        return StackIcon(entry.key, onSelect = { select(entry.lead.key) }, highlight = highlight) { size ->
            AlertIcon(entry.lead, icon, size, circle = true)
        }
    }

    private fun scheduleTimeout() {
        val handler = ctx?.mainHandler ?: return
        handler.removeCallbacks(timeoutRunnable)
        handler.postDelayed(timeoutRunnable, timeoutMs())
    }

    private fun cancelTimers() {
        ctx?.mainHandler?.removeCallbacks(timeoutRunnable)
        ctx?.mainHandler?.removeCallbacks(catchUpRunnable)
        ctx?.mainHandler?.removeCallbacks(copiedRunnable)
    }

    private fun endSession() {
        if (!hub()) {
            clearAll()
            return
        }
        cancelTimers()
        ctx?.mainHandler?.removeCallbacks(unpinRunnable)
        pinnedKey = null
        catchingUp = false
        catchUpPaused = false
        manualPick = false
        pendingPopUp = false
        for (i in alerts.indices) if (!alerts[i].hubOnly) alerts[i] = alerts[i].copy(hubOnly = true)
        render()
    }

    private fun clearAll() {
        ctx?.mainHandler?.removeCallbacks(unpinRunnable)
        pinnedKey = null
        catchingUp = false
        catchUpPaused = false
        copiedKey = null
        postedWhileCopied = false
        cancelTimers()
        alerts.clear()
        seen.clear()
        currentIndex = 0
        manualPick = false
        pendingPopUp = false
        render()
    }

    private fun advanceQueue() {
        catchingUp = false
        advanceCurrent()
        scheduleTimeout()
        render()
    }

    private fun popCurrent(reExpand: Boolean) {
        val simulated = currentAlert()?.takeIf { it.key.startsWith("simulated_") }
        if (simulated != null) {
            catchingUp = false
            onRemoved(simulated.key)
            if (reExpand && alerts.isNotEmpty()) ctx?.request?.invoke(PluginRequest.Expand(ITEM_KEY))
            return
        }
        advanceQueue()
        if (reExpand) ctx?.request?.invoke(PluginRequest.Expand(ITEM_KEY))
    }

    private fun updateSummaries() {
        if (concealed()) {
            ShadeSummaries.clear()
            return
        }
        val grouped = alerts.filter { !it.ongoing && !it.isConversation && !it.isSilent && otpCodeOf(it) == null }
            .groupBy { it.packageName }
            .filterValues { it.size >= SHADE_COLLAPSE_COUNT }
        val ai = settings.isIslandNotifSummariesEnabled()
        grouped.forEach { (pkg, members) ->
            val lines = members.sortedByDescending { it.timestamp }.map { senderAndMessage(context, it) }
            ShadeSummaries.update(context, "${ShadeSection.Normal}:$pkg", pkg, appNameFor(context, members.first()), lines, ai)
        }
        ShadeSummaries.retain(grouped.keys.mapTo(HashSet()) { "${ShadeSection.Normal}:$it" })
    }

    private fun render() {
        updateSummaries()
        syncShade()
        if (IslandShade.isOpen && hideListed) {
            renderUnlisted()
            return
        }
        if (copiedKey != null) {
            publish(copiedItem())
            return
        }
        val alert = currentAlert()?.takeIf { !hub() || passesFilters(it, forHub = true) }
            ?: if (hub()) alerts.firstOrNull { passesFilters(it, forHub = true) } else null
        if (alert == null || lockedOut()) {
            publish(null)
            return
        }
        val index = alerts.indexOf(alert)
        val next = if (queueEnabled()) {
            alerts.drop(index + 1).firstOrNull { cycles(alert, it) } ?: alerts.take(index).lastOrNull { cycles(alert, it) }
        } else {
            null
        }
        val row = carouselOrder()
        val stack = row.map { stackIconFor(it, current = it === alert) }
        val waitingAlerts = waitingInOrder(alert).filter { !it.hubOnly && it.key !in seen }
        val queued = if (hub()) {
            hubEntries().filter { entry -> entry.alerts.none { it === alert } }.map { hubIconFor(it) }
        } else {
            waitingAlerts.map { stackIconFor(it, current = false) }
        }
        val minimal = minimal()
        val waitingRow = alerts.filter { a -> waitingAlerts.any { it === a } }.asReversed()
        val waiting = if (minimal) waitingRow.map { stackIconFor(it, current = false) } else emptyList()
        val inlineQueue = minimal && waiting.isNotEmpty() && !settings.isIslandSecondaryBubbleEnabled()
        val bubble = when {
            minimal && waiting.isNotEmpty() && !inlineQueue -> SideBubble(
                priority = SideBubblePriority.NOTIFICATION,
                icons = waiting,
                onOpen = { select(waitingAlerts.first().key) },
                onDismiss = { clearWaiting() },
            )
            minimal -> null
            hub() && hubEntries().isEmpty() -> null
            settings.isIslandCatchUpEnabled() -> SideBubble(
                priority = SideBubblePriority.NOTIFICATION,
                icons = if (hub()) {
                    hubEntries().map { hubIconFor(it) }
                } else {
                    alerts.asReversed().map { stackIconFor(it, current = false) }
                },
                onOpen = { select(alert.key) },
                onDismiss = if (hub()) null else ({ clearAll() }),
                maxIcons = if (hub()) settings.getIslandNotifHubIcons() else null,
                overflow = if (hub()) settings.getIslandNotifHubOverflow() else QueueOverflow.Number,
                cells = bubbleCells(),
            )
            else -> null
        }
        publish(
            itemFor(alert).let { current ->
                current.withStack(
                    onClearAll = { dismissEverything() },
                    onSnoozeAll = if (snoozeAvailable()) ({ minutes: Int -> snoozeCurrent(minutes) }) else null,
                    sideBubble = bubble,
                    compactVisible = minimal || bubble == null,
                    leadingCell = if (inlineQueue) queueCell(waiting) else null,
                    queue = next?.let {
                        QueueInfo(
                            next = itemFor(it).withStack(null, row.map { a -> stackIconFor(a, current = a === it) }),
                            onAdvance = { advanceQueue() },
                        )
                    },
                    stack = stack,
                    queued = queued,
                )
            },
        )
    }

    private fun queueEnabled() = settings.isIslandNotifQueueEnabled()

    private fun queueCell(icons: List<StackIcon>): CompactCell = CompactCell("notif.queue") {
        IslandStackOverlap(icons, 22.dp)
    }

    private fun dismissEverything() {
        val keys = alerts.map { it.key }
        clearAll()
        keys.forEach { NotificationListener.dismissNotification(it) }
        NotificationListener.dismissSilentNotifications()
        ctx?.request?.invoke(PluginRequest.Collapse(ITEM_KEY))
    }

    private fun snoozeAvailable(): Boolean =
        NotificationListener.instance != null &&
            runCatching { android.provider.Settings.Secure.getInt(context.contentResolver, "show_notification_snooze", 0) == 1 }.getOrDefault(false)

    private fun snoozeCurrent(minutes: Int) {
        val key = currentAlert()?.key ?: return
        runCatching { NotificationListener.instance?.snoozeNotification(key, minutes * 60_000L) }
        val remaining = alerts.any { it.key != key }
        onRemoved(key)
        if (!remaining) ctx?.request?.invoke(PluginRequest.Collapse(ITEM_KEY))
    }

    private fun clearWaiting() {
        val current = currentAlert() ?: return
        alerts.removeAll { it !== current }
        seen.retainAll { it == current.key }
        currentIndex = 0
        render()
    }

    private fun peekStyle(): String =
        if (settings.isIslandLineStageEnabled()) {
            settings.getIslandNotifPeekStyle()
        } else {
            SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_FULL
        }

    private fun peeksForLandscape(): Boolean =
        context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE &&
            settings.getBoolean(SettingsRepository.KEY_ISLAND_NOTIF_PEEK_ON_LANDSCAPE, false)

    private fun condensedLine() = peekStyle() == SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_COMPACT

    private fun minimal() = peekStyle() == SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_MINIMAL

    private fun itemFor(alert: ActiveNotificationAlert): IslandItem {
        if (concealed()) return concealedItemFor(alert)
        val code = otpCodeOf(alert)
        if (code != null) return otpItemFor(alert, code)
        val (sender, message) = senderAndMessage(context, alert)
        val showGlow = settings.isIslandShowGlowEnabled()
        val icon = alert.chatIcon ?: alert.appIcon ?: alert.icon
        val accent = alert.appColor?.let { Color(soften(it)) }
        return IslandItem(
            key = ITEM_KEY,
            priority = IslandPriority.NOTIFICATION,
            placement = CompactPlacement.Dynamic,
            compact = buildList {
                add(
                    CompactCell("notif.icon") {
                        AlertIcon(alert, icon, 22.dp)
                    },
                )
                val appIcon = alert.appIcon
                if (!minimal() && !themedBubble() && alert.chatIcon != null && appIcon != null) {
                    add(CompactCell("notif.app", soloOnly = true) { IslandBitmap(appIcon, 22.dp, circle = true) })
                }
            },
            line = LineContent(
                icon = { AlertIcon(alert, icon, 24.dp) },
                start = sender,
                end = message,
                condensed = condensedLine(),
            ),
            expanded = ExpandedContent { scope ->
                NotificationExpanded(
                    alert = alert,
                    sender = sender,
                    message = alert.expandedText ?: message,
                    showGlow = showGlow,
                    showTime = settings.isIslandNotifShowTimeEnabled(),
                    onAction = { runAction(alert, it) },
                    onReply = { action, text -> sendReply(alert, action, text) },
                    scope = scope,
                )
            },
            accent = accent,
            dismissible = true,
            onDismiss = {
                NotificationListener.dismissNotification(alert.key)
                popCurrent(reExpand = false)
            },
            onOpen = {
                openAlert(alert)
            },
            sourcePackage = alert.packageName,
            contentId = alert.key,
        )
    }

    private fun openAlert(alert: ActiveNotificationAlert) {
        if (!sendPendingIntent(context, alert.contentIntent)) launchPackage(context, alert.packageName)
        if (!alert.ongoing && (alert.autoCancel || settings.isIslandNotifForceDismissOnOpen())) NotificationListener.dismissNotification(alert.key)
        popCurrent(reExpand = false)
    }

    private fun hidesChatPictures() = settings.getBoolean(SettingsRepository.KEY_ISLAND_NOTIF_CONCEAL_CHAT_PICTURES, false)

    private fun concealedItemFor(alert: ActiveNotificationAlert): IslandItem {
        val hideChat = hidesChatPictures()
        val icon = if (hideChat) alert.appIcon ?: alert.icon else alert.chatIcon ?: alert.appIcon ?: alert.icon
        val open = { openAlert(alert) }
        return IslandItem(
            key = ITEM_KEY,
            priority = IslandPriority.NOTIFICATION,
            placement = CompactPlacement.Dynamic,
            compact = buildList {
                add(
                    CompactCell("notif.icon") {
                        AlertIcon(alert, icon, 22.dp)
                    },
                )
                val appIcon = alert.appIcon
                if (!minimal() && !themedBubble() && !hideChat && alert.chatIcon != null && appIcon != null) {
                    add(CompactCell("notif.app", soloOnly = true) { IslandBitmap(appIcon, 22.dp, circle = true) })
                }
            },
            line = if (isOtp(alert)) {
                LineContent(
                    icon = { AlertIcon(alert, alert.appIcon ?: alert.icon, 24.dp, fallbackRes = R.drawable.rounded_lock_24) },
                    start = "${appNameFor(context, alert)} · ${context.getString(R.string.island_otp_label)}",
                    end = alert.otpCode?.let(::maskOtp).orEmpty(),
                    endSlot = { IslandIcon(R.drawable.rounded_lock_24, size = 18.dp) },
                )
            } else {
                LineContent(
                    icon = { AlertIcon(alert, icon, 24.dp) },
                    start = appNameFor(context, alert),
                    end = "",
                    condensed = condensedLine(),
                )
            },
            accent = alert.appColor?.let { Color(soften(it)) },
            dismissible = true,
            onDismiss = {
                NotificationListener.dismissNotification(alert.key)
                popCurrent(reExpand = false)
            },
            onOpen = open,
            interactions = InteractionOverrides(onTap = { open(); true }),
            sourcePackage = alert.packageName,
            contentId = alert.key,
        )
    }

    private fun otpItemFor(alert: ActiveNotificationAlert, code: String): IslandItem {
        val (sender, message) = senderAndMessage(context, alert)
        val showGlow = settings.isIslandShowGlowEnabled()
        val icon = alert.appIcon ?: alert.icon
        val copy = { copyCode(alert, code) }
        val dismiss = {
            NotificationListener.dismissNotification(alert.key)
            popCurrent(reExpand = false)
        }
        return IslandItem(
            key = ITEM_KEY,
            priority = IslandPriority.NOTIFICATION,
            placement = CompactPlacement.Dynamic,
            compact = listOf(
                CompactCell("notif.icon") {
                    AlertIcon(alert, icon, 22.dp)
                },
            ),
            line = LineContent(
                icon = { AlertIcon(alert, icon, 24.dp) },
                start = sender,
                end = formatOtp(code),
                endSlot = { IslandIcon(R.drawable.rounded_content_copy_24, size = 18.dp) },
            ),
            expanded = ExpandedContent { scope ->
                OtpExpanded(
                    alert = alert,
                    code = code,
                    sender = sender,
                    message = message,
                    showGlow = showGlow,
                    onCopy = copy,
                    onDismiss = dismiss,
                    scope = scope,
                )
            },
            accent = alert.appColor?.let { Color(soften(it)) },
            dismissible = true,
            onDismiss = dismiss,
            onOpen = {
                openAlert(alert)
            },
            interactions = if (settings.isIslandOtpTapToCopyEnabled()) {
                InteractionOverrides(onTap = { copy(); true }, onLineTap = { copy(); true })
            } else {
                InteractionOverrides.Default
            },
            sourcePackage = alert.packageName,
            contentId = alert.key,
        )
    }

    private fun copiedItem() = IslandItem(
        key = ITEM_KEY,
        priority = IslandPriority.NOTIFICATION,
        placement = CompactPlacement.Dynamic,
        compact = listOf(CompactCell("notif.copied") { IslandIcon(R.drawable.rounded_check_24, size = 20.dp) }),
        line = LineContent(
            icon = { IslandIcon(R.drawable.rounded_check_24, size = 22.dp) },
            start = context.getString(R.string.island_otp_copied),
            end = "",
        ),
        contentId = "otp.copied",
    )

    private fun copyCode(alert: ActiveNotificationAlert, code: String) {
        val c = ctx ?: return
        if (!OtpClipboard.copy(context, code)) return
        HapticUtil.performStrongTickHaptic(context)
        cancelTimers()
        copiedKey = alert.key
        render()
        c.request(PluginRequest.Collapse(ITEM_KEY))
        c.request(PluginRequest.Peek(ITEM_KEY, COPIED_MS))
        c.mainHandler.postDelayed(copiedRunnable, COPIED_MS)
    }

    private fun finishCopy() {
        val key = copiedKey ?: return
        copiedKey = null
        if (settings.isIslandOtpDismissAfterCopyEnabled()) NotificationListener.dismissNotification(key)
        val index = alerts.indexOfFirst { it.key == key }
        if (index >= 0) currentIndex = alerts.removeKeepingCurrent(index, currentIndex)
        if (alerts.isEmpty()) {
            clearAll()
            return
        }
        if (postedWhileCopied) {
            postedWhileCopied = false
            if (!queueEnabled()) while (alerts.size > 1) alerts.removeFirst()
            currentIndex = alerts.lastIndex
            manualPick = false
            scheduleTimeout()
            render()
            popUp()
            return
        }
        scheduleTimeout()
        render()
    }

    private fun stackIconFor(alert: ActiveNotificationAlert, current: Boolean, highlight: Boolean = false): StackIcon {
        val icon = if ((concealed() && hidesChatPictures()) || (hub() && !settings.isIslandNotifHubPreferChatPictures())) alert.appIcon ?: alert.icon else alert.chatIcon ?: alert.appIcon ?: alert.icon
        return StackIcon(alert.key, current = current, onSelect = { select(alert.key) }, highlight = highlight) { size ->
            AlertIcon(alert, icon, size, circle = true)
        }
    }

    private fun themedBubble() = settings.isIslandNotifThemedBubbleActive()

    @Composable
    private fun AlertIcon(
        alert: ActiveNotificationAlert,
        bitmap: Bitmap?,
        size: Dp,
        circle: Boolean = false,
        fallbackRes: Int = R.drawable.rounded_notifications_unread_24,
    ) {
        if (themedBubble()) {
            NotificationGlyph(alert.themedIcon, alert.smallIcon, alert.appColor?.let { Color(soften(it)) }, size, fallbackRes = fallbackRes)
        } else {
            IslandBitmap(bitmap, size, circle = circle, fallbackRes = fallbackRes)
        }
    }

    private fun IslandItem.withStack(
        queue: QueueInfo?,
        stack: List<StackIcon>,
        onClearAll: (() -> Unit)? = this.onClearAll,
        onSnoozeAll: ((Int) -> Unit)? = this.onSnoozeAll,
        sideBubble: SideBubble? = null,
        compactVisible: Boolean = sideBubble == null,
        leadingCell: CompactCell? = null,
        queued: List<StackIcon>? = null,
    ) = IslandItem(
        key = key,
        priority = priority,
        placement = placement,
        compact = if (leadingCell != null) listOf(leadingCell) + compact.take(1) else compact,
        line = line,
        expanded = expanded,
        accent = accent,
        dismissible = dismissible,
        onDismiss = onDismiss,
        onClearAll = onClearAll,
        onSnoozeAll = onSnoozeAll,
        onOpen = onOpen,
        interactions = interactions,
        queue = queue,
        sourcePackage = sourcePackage,
        contentId = contentId,
        stack = stack,
        queued = queued,
        compactVisible = compactVisible,
        sideBubble = sideBubble,
    )

    private fun sendReply(alert: ActiveNotificationAlert, action: NotificationActionItem, text: String) {
        val canCarryText = !action.remoteInputs.isNullOrEmpty()
        val sent = canCarryText && NotificationListener.instance?.performNotificationAction(action, text) == true
        if (sent) {
            Toast.makeText(context, R.string.island_reply_sent, Toast.LENGTH_SHORT).show()
            dismissAfterReply(alert)
        } else {
            dismissAfterReply(alert)
            context.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
        }
    }

    private fun dismissAfterReply(alert: ActiveNotificationAlert) {
        val c = ctx ?: return
        replied[alert.key] = System.currentTimeMillis()
        val wasFocused = c.focusedKey() == ITEM_KEY
        onRemoved(alert.key)
        if (wasFocused) c.request(PluginRequest.Collapse(ITEM_KEY))
    }

    private fun runAction(alert: ActiveNotificationAlert, action: NotificationActionItem) {
        HapticUtil.performStrongTickHaptic(context)
        if (action.isQuickReply) {
            popCurrent(reExpand = false)
            context.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            return
        }
        if (action.pendingIntent != null) NotificationListener.instance?.performNotificationAction(action)
        if (currentAlert()?.key == alert.key) popCurrent(reExpand = true)
    }

    companion object {
        private const val MARQUEE_SETTLE_MS = 400L

        const val ITEM_KEY = "notifications"
        private const val MAX_QUEUE = 20
        private const val HUB_MAX_QUEUE = 200
        private const val AUTO_CELL_ICONS = 4
        private const val SHADE_COLLAPSE_COUNT = 3
        private const val SHADE_SNOOZE_MS = 60 * 60_000L
        private const val COPIED_MS = 1_500L
        private const val REPLY_REPOST_WINDOW_MS = 10_000L

        private val GENERIC_TITLES = setOf(
            "you", "whatsapp", "messages", "telegram", "gmail", "instagram", "slack", "discord", "essentials",
        )

        fun appNameFor(context: Context, alert: ActiveNotificationAlert): String =
            alert.appName?.trim() ?: try {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(alert.packageName, 0)).toString().trim()
            } catch (_: Exception) {
                ""
            }

        fun senderAndMessage(context: Context, alert: ActiveNotificationAlert): Pair<String, String> {
            val appName = appNameFor(context, alert)
            var sender = alert.senderName?.trim().orEmpty()
            if (sender.isBlank() || sender.equals("You", true)) {
                val title = alert.title.trim()
                val clean = listOf(": ", " - ", " • ").firstNotNullOfOrNull { sep ->
                    if (appName.isNotBlank() && title.startsWith("$appName$sep", true)) title.substring(appName.length + sep.length).trim() else null
                } ?: title
                val isAppTitle = clean.isBlank() || clean.lowercase() in GENERIC_TITLES ||
                    (appName.isNotBlank() && clean.equals(appName, true)) || clean.equals(alert.packageName, true)
                sender = if (isAppTitle) appName.ifBlank { clean } else clean
            }
            if (sender.isBlank() || sender.equals("You", true)) sender = appName.ifBlank { "Notification" }

            var message = alert.text.trim()
            if (message.isBlank()) {
                val title = alert.title.trim()
                if (!title.equals(sender, true) && !title.equals(appName, true) && !title.equals("You", true)) message = title
            } else if (message.startsWith("$sender: ", true)) {
                message = message.substring(sender.length + 2).trim()
            }
            return sender to message
        }
    }
}
