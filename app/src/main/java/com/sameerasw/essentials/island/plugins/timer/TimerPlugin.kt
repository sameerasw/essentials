package com.sameerasw.essentials.island.plugins.timer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import com.sameerasw.essentials.island.model.IslandLiveCard
import com.sameerasw.essentials.island.state.IslandStillness
import com.sameerasw.essentials.island.ui.components.islandAccent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import com.sameerasw.essentials.island.ui.components.IslandBitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.CompactCell
import com.sameerasw.essentials.island.model.CompactPlacement
import com.sameerasw.essentials.island.model.ExpandedContent
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.IslandPriority
import com.sameerasw.essentials.island.model.LineContent
import com.sameerasw.essentials.island.model.PluginRequest
import com.sameerasw.essentials.island.plugins.BaseIslandPlugin
import com.sameerasw.essentials.island.plugins.launchPackage
import com.sameerasw.essentials.island.plugins.sendPendingIntent
import com.sameerasw.essentials.island.ui.IslandTextStyles
import com.sameerasw.essentials.island.ui.components.CameraRow
import com.sameerasw.essentials.island.ui.components.ConnectedButtonRow
import com.sameerasw.essentials.island.ui.components.ConnectedItem
import com.sameerasw.essentials.island.ui.components.ConnectedTextLabel
import com.sameerasw.essentials.island.ui.components.IslandIcon
import com.sameerasw.essentials.island.ui.components.MarqueeText
import com.sameerasw.essentials.island.ui.components.RollingText
import com.sameerasw.essentials.utils.chronometer.ChronometerEntry
import com.sameerasw.essentials.utils.chronometer.ChronometerRepository
import com.sameerasw.essentials.utils.chronometer.ChronometerTimer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

class TimerPlugin : BaseIslandPlugin() {
    override val id = "timer"

    override val settingKeys = setOf(
        SettingsRepository.KEY_ISLAND_SHOW_TIMERS,
        SettingsRepository.KEY_ISLAND_TIMERS_SHOW_SCREEN_RECORDER,
        SettingsRepository.KEY_ISLAND_TIMERS_FILTER_APPS,
        SettingsRepository.KEY_ISLAND_TIMERS_STACK,
        SettingsRepository.KEY_ISLAND_TIMERS_SELECTED_APPS,
        SettingsRepository.KEY_ISLAND_SECONDARY_BUBBLE,
        SettingsRepository.KEY_ISLAND_BUBBLE_PREFIX + "timer",
    )

    private var allEntries: List<ChronometerEntry> = emptyList()

    private var entries: List<ChronometerEntry> = emptyList()
    private val seen = HashSet<String>()
    private val openedFor = HashMap<String, String>()
    private var observer: Job? = null
    private var ticker: Job? = null

    override fun onStart() {
        val c = ctx!!
        observer = c.scope.launch {
            ChronometerRepository.entries.collect { all ->
                allEntries = all
                val next = visible(all)
                entries = next
                val fresh = next.firstOrNull { it.key !in seen && it.running }
                seen.retainAll(next.map { it.key }.toSet())
                next.forEach { seen += it.key }
                render()
                if (fresh != null && settings.isIslandShowTimersEnabled() && settings.getBoolean(SettingsRepository.KEY_ISLAND_TIMERS_PEEK_ON_START, true)) {
                    c.request(PluginRequest.Peek(itemKey(fresh), settings.getIslandPeekDurationMs()))
                }
                restartTicker()
            }
        }
    }

    override fun onStop() {
        observer?.cancel()
        ticker?.cancel()
        entries = emptyList()
        allEntries = emptyList()
    }

    override fun refresh() {
        if (ctx == null) return
        entries = visible(allEntries)
        render()
        restartTicker()
    }

    private fun visible(all: List<ChronometerEntry>): List<ChronometerEntry> {
        val stacked = settings.getBoolean(SettingsRepository.KEY_ISLAND_TIMERS_STACK, false)
        val live = all.flatMap { if (stacked) listOf(it.focused(EXPIRED_GRACE_MS)) else it.split() }.filterNot(::isExpired)
        val byRecorder =
            if (settings.isIslandTimersShowScreenRecorderEnabled()) live else live.filterNot { isScreenRecorder(it.packageName) }
        if (!settings.isIslandTimersFilterAppsEnabled()) return byRecorder
        val allowed = settings.loadIslandTimersSelectedApps().filter { it.isEnabled }.map { it.packageName }.toSet()
        return byRecorder.filter { it.packageName in allowed }
    }

    private fun isScreenRecorder(packageName: String): Boolean =
        packageName == "com.android.systemui" || packageName.contains("screenrecord", ignoreCase = true)

    private fun restartTicker() {
        ticker?.cancel()
        if (entries.none { it.running }) return
        ticker = ctx?.scope?.launch {
            while (isActive) {
                val entry = primary()?.takeIf { it.running }
                if (entry == null || isUrgent(entry)) {
                    delay(msUntilNextTick())
                } else {
                    val minuteChange = ticking().minOf { IslandStillness.msToMinuteChange(it.displayMillis(), it.countDown) }
                    IslandStillness.awaitTick(msUntilNextTick(), minuteChange)
                }
                render()
            }
        }
    }

    private fun separate(): Boolean =
        settings.isIslandSecondaryBubbleEnabled() && settings.isIslandShowInBubble(ITEM_KEY)

    private fun individual(): Boolean = separate() || entries.any { it.fromGroup }

    private fun itemKey(entry: ChronometerEntry): String = if (individual()) "$ITEM_KEY:${entry.key}" else ITEM_KEY

    private fun ticking(): List<ChronometerEntry> =
        if (individual()) entries.filter { it.running } else listOfNotNull(primary()?.takeIf { it.running })

    private fun msUntilNextTick(): Long = ticking().minOfOrNull { msUntilNextTick(it) } ?: 1000L

    private fun msUntilNextTick(entry: ChronometerEntry): Long =
        entry.timers.filter { it.running }
            .minOfOrNull { msUntilNextSecond(it.displayMillis(), it.countDown) }
            ?: msUntilNextSecond(entry.displayMillis(), entry.countDown)

    private fun msUntilNextSecond(ms: Long, countDown: Boolean): Long {
        val untilChange = if (countDown) ms % 1000L else 1000L - ms % 1000L
        return (if (untilChange == 0L) 1000L else untilChange) + 2L
    }

    private fun primary(): ChronometerEntry? {
        val now = System.currentTimeMillis()
        return entries.firstOrNull { it.ringing }
            ?: entries.filter { it.running && it.countDown }.minByOrNull { it.displayMillis(now) }
            ?: entries.filter { it.running }.maxByOrNull { it.postedAt }
            ?: entries.maxByOrNull { it.postedAt }
    }

    private fun isUrgent(entry: ChronometerEntry): Boolean =
        entry.running && entry.countDown && entry.displayMillis() <= URGENT_MS

    private fun isExpired(entry: ChronometerEntry): Boolean =
        !entry.ringing && entry.running && entry.countDown && System.currentTimeMillis() - entry.base > EXPIRED_GRACE_MS

    private fun render() {
        entries = entries.map { it.focused(EXPIRED_GRACE_MS) }
        if (entries.any(::isExpired)) entries = entries.filterNot(::isExpired)
        closeSilenced()
        val main = primary()
        if (ctx == null || main == null || !settings.isIslandShowTimersEnabled()) {
            publish(null)
            return
        }
        if (individual()) {
            publish(entries.sortedByDescending { it.postedAt }.map { itemFor(it, 0) })
        } else {
            publish(itemFor(main, entries.size - 1))
        }
        openRinging()
    }

    private fun openRinging() {
        val ringing = entries.firstOrNull { it.ringing && it.key !in openedFor } ?: return
        val key = itemKey(ringing)
        ctx?.request?.invoke(PluginRequest.Expand(key, sticky = true))
        if (ctx?.focusedKey?.invoke() == key) openedFor[ringing.key] = key
    }

    private fun closeSilenced() {
        val ringing = entries.filter { it.ringing }.map { it.key }.toSet()
        val silenced = openedFor.filterKeys { it !in ringing }
        silenced.forEach { (entryKey, itemKey) ->
            openedFor.remove(entryKey)
            if (ctx?.focusedKey?.invoke() == itemKey) ctx?.request?.invoke(PluginRequest.Collapse(itemKey))
        }
    }

    private fun itemFor(entry: ChronometerEntry, more: Int): IslandItem {
        val key = itemKey(entry)
        val time = if (entry.ringing) {
            "-" + format((System.currentTimeMillis() - entry.base).coerceAtLeast(0L))
        } else if (IslandStillness.isStill && !isUrgent(entry)) {
            IslandStillness.coarse(entry.displayMillis(), entry.countDown)
        } else {
            format(entry.displayMillis())
        }
        val icon = if (entry.countDown) R.drawable.rounded_timer_24 else R.drawable.rounded_av_timer_24
        val label = entry.title ?: context.getString(if (entry.countDown) R.string.island_timer_default else R.string.island_stopwatch_default)
        return IslandItem(
            key = key,
            priority = IslandPriority.TIMER,
            priorityOverride = IslandPriority.TIMER_OVERRIDE.takeIf { isUrgent(entry) },
            placement = CompactPlacement.Dynamic,
            compact = listOf(
                CompactCell("$key.icon") {
                    TimerGlyph(entry, icon, 18.dp, if (entry.running) islandAccent() else islandAccent().copy(alpha = 0.6f))
                },
                CompactCell("$key.time", edgePadded = true) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RollingText(time)
                        if (entry.timers.isNotEmpty()) Box(Modifier.size(6.dp).clip(CircleShape).background(islandAccent()))
                    }
                },
            ),
            line = LineContent(
                icon = { TimerGlyph(entry, icon, 24.dp, islandAccent()) },
                start = label,
                end = time,
                counter = true,
            ),
            expanded = ExpandedContent { scope ->
                val spec = scope.spec
                val side = spec.expandedPadding + spec.expandedCorner * 0.35f
                Box(propagateMinConstraints = true) {
                    Column(Modifier.padding(spec.expandedOutset)) {
                        Spacer(Modifier.height(spec.expandedTopPadding))
                        scope.CameraRow(
                            title = if (entry.timers.isNotEmpty()) null else if (more > 0) "$label  +$more" else label,
                            start = {
                                Box(Modifier.padding(horizontal = 4.dp)) { TimerGlyph(entry, icon, 20.dp, islandAccent()) }
                            },
                            end = {
                                entry.appName?.let {
                                    MarqueeText(it, IslandTextStyles.body, Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                                }
                            },
                        )
                        if (entry.timers.isEmpty()) {
                            RollingText(
                                text = time,
                                style = IslandTextStyles.compact.copy(fontSize = 40.sp, fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = side),
                            )
                        } else {
                            TimerList(entry.timers, Modifier.padding(horizontal = side))
                        }
                        if (entry.actions.isNotEmpty()) {
                            Spacer(Modifier.height(14.dp))
                            ConnectedButtonRow(
                                height = 36.dp,
                                modifier = Modifier.padding(horizontal = side),
                                container = Color.White.copy(alpha = 0.2f),
                                items = entry.actions.take(3).map { action ->
                                    ConnectedItem({ action.perform(context) }) { ConnectedTextLabel(action.title) }
                                },
                            )
                        }
                        Spacer(Modifier.height(spec.expandedBottomPadding))
                    }
                }
            },
            onOpen = { if (!sendPendingIntent(context, entry.contentIntent)) launchPackage(context, entry.packageName) },
            chipLabel = time,
            chipStacked = entry.timers.isNotEmpty(),
            holdsExpanded = entry.ringing,
            liveCards = entry.timers.mapIndexed { index, timer ->
                IslandLiveCard(
                    key = "$key#$index",
                    icon = { TimerGlyph(entry, icon, 36.dp, islandAccent()) },
                    value = format(timer.displayMillis()),
                    label = timer.label ?: label,
                )
            },
            bypassLauncherOnly = entry.ringing,
            sourcePackage = entry.packageName,
        )
    }

    @androidx.compose.runtime.Composable
    private fun TimerList(timers: List<ChronometerTimer>, modifier: Modifier) {
        val now by produceState(System.currentTimeMillis(), timers) {
            while (true) {
                value = System.currentTimeMillis()
                delay(timers.filter { it.running }.minOfOrNull { msUntilNextSecond(it.displayMillis(value), it.countDown) } ?: 1000L)
            }
        }
        Column(modifier.heightIn(max = TIMER_LIST_MAX_HEIGHT).verticalScroll(rememberScrollState())) {
            timers.forEach { timer ->
                val millis = timer.displayMillis(now)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    MarqueeText(
                        timer.label ?: context.getString(if (timer.countDown) R.string.island_timer_default else R.string.island_stopwatch_default),
                        IslandTextStyles.body,
                        Modifier.weight(1f),
                    )
                    RollingText(
                        text = format(millis),
                        style = IslandTextStyles.compact.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                        modifier = Modifier.alpha(if (timer.running) 1f else 0.6f),
                    )
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun TimerGlyph(entry: ChronometerEntry, fallback: Int, size: androidx.compose.ui.unit.Dp, tint: Color) {
        if (entry.glyph != null) IslandBitmap(entry.glyph, size, tint = tint)
        else IslandIcon(fallback, size = size, tint = tint)
    }

    private fun format(millis: Long): String {
        val total = millis / 1000L
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.getDefault(), "%d:%02d:%02d", h, m, s)
        else String.format(Locale.getDefault(), "%d:%02d", m, s)
    }

    companion object {
        const val ITEM_KEY = "timer"
        private const val URGENT_MS = 60_000L
        private const val EXPIRED_GRACE_MS = 10_000L
        private val TIMER_LIST_MAX_HEIGHT = 200.dp
    }
}
