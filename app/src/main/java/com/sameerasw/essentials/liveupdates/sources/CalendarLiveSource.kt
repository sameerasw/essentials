package com.sameerasw.essentials.liveupdates.sources

import android.Manifest
import android.content.ContentUris
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.text.format.DateUtils
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.CalendarRepository
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.liveupdates.LiveUpdate
import com.sameerasw.essentials.liveupdates.LiveUpdateProgress
import com.sameerasw.essentials.liveupdates.LiveUpdateSource
import com.sameerasw.essentials.liveupdates.LiveUpdatesNotifier
import com.sameerasw.essentials.liveupdates.LiveUpdatesPlugins
import com.sameerasw.essentials.utils.CalendarEventUtil
import com.sameerasw.essentials.utils.UpcomingCalendarEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CalendarLiveSource : LiveUpdateSource(LiveUpdatesPlugins.CALENDAR) {
    override val settingKeys = setOf(
        SettingsRepository.KEY_STATUS_GLANCE_CALENDAR_SELECTED_CALENDARS,
        SettingsRepository.KEY_STATUS_GLANCE_CALENDAR_TIMEFRAME,
        SettingsRepository.KEY_STATUS_GLANCE_CALENDAR_SHOW_ALL_DAY,
    )

    private var events: List<UpcomingCalendarEvent> = emptyList()
    private var queryJob: Job? = null
    private val tick = Runnable { render() }
    private val requery = Runnable { refresh() }
    private val onCalendarChanged: () -> Unit = { host?.handler?.post(requery) }

    override fun onStart() {
        CalendarRepository.addListener(context, onCalendarChanged)
    }

    override fun onStop() {
        CalendarRepository.removeListener(onCalendarChanged)
        host?.handler?.removeCallbacks(tick)
        host?.handler?.removeCallbacks(requery)
        queryJob?.cancel()
        queryJob = null
        events = emptyList()
    }

    override fun refresh() {
        val h = host ?: return
        h.handler.removeCallbacks(requery)
        // Upcoming events are not queried for this timeframe, so new ones only show up on the next query
        h.handler.postDelayed(requery, if (onlyOngoingTimeframe()) NOW_REQUERY_MS else REQUERY_MS)
        if (context.checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            events = emptyList()
            render()
            return
        }
        queryJob?.cancel()
        queryJob = h.scope.launch {
            val next = withContext(Dispatchers.IO) {
                val ids = settings.getStatusGlanceCalendarSelectedCalendars().mapNotNull { it.toLongOrNull() }.toSet()
                CalendarEventUtil.queryUpcomingEvents(
                    context,
                    settings.getStatusGlanceCalendarTimeframe(),
                    ids,
                    settings.isStatusGlanceCalendarShowAllDayEnabled(),
                    includeOngoing = true,
                    limit = QUERY_LIMIT,
                )
            }
            if (host == null) return@launch
            events = next
            render()
        }
    }

    override fun onVisibilityChanged(visible: Boolean) = render()

    private fun render() {
        val h = host ?: return
        h.handler.removeCallbacks(tick)
        val now = System.currentTimeMillis()
        val event = pick(now)
        if (event == null) {
            publish(null)
            if (events.isNotEmpty()) scheduleTick(now)
            return
        }
        val ongoing = event.startTimeMillis <= now
        publish(
            LiveUpdate(
                sourceId = id,
                iconRes = R.drawable.rounded_calendar_today_24,
                title = event.title.ifBlank { context.getString(R.string.status_glance_show_calendar_title) },
                chipText = CalendarEventUtil.formatRelativeTimeCompact(if (ongoing) endOf(event) else event.startTimeMillis, now),
                text = listOfNotNull(timeRange(event), event.location?.takeIf { it.isNotBlank() }).joinToString(" · "),
                subText = event.calendarName,
                progress = progress(event, now, ongoing),
                color = event.calendarColor,
                contentIntent = LiveUpdatesNotifier.activityIntent(context, REQUEST_CODE, openIntent(event)),
            ),
        )
        scheduleTick(now)
    }

    private fun onlyOngoingTimeframe() = settings.getStatusGlanceCalendarTimeframe() == CalendarEventUtil.TIMEFRAME_NOW

    private fun pick(now: Long): UpcomingCalendarEvent? {
        val leadMinutes = settings.getLiveUpdatesCalendarLeadMinutes()
        val nowOnly = leadMinutes == SettingsRepository.LIVE_UPDATES_CALENDAR_LEAD_NOW || onlyOngoingTimeframe()
        val lead = leadMinutes * 60_000L
        val showOngoing = nowOnly || settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_CALENDAR_ONGOING, true)
        val (started, upcoming) = events.filter { endOf(it) > now }.partition { it.startTimeMillis <= now }
        val next = upcoming.minByOrNull { it.startTimeMillis }?.takeIf { !nowOnly && (lead == 0L || it.startTimeMillis - now <= lead) }
        val current = if (showOngoing) started.filter { !it.allDay }.minByOrNull { endOf(it) } else null
        return when {
            next != null && (current == null || next.startTimeMillis - now <= SWITCH_TO_NEXT_MS) -> next
            else -> current
        }
    }

    // Ongoing events fill as they run; upcoming ones fill as the start gets closer
    private fun progress(event: UpcomingCalendarEvent, now: Long, ongoing: Boolean): LiveUpdateProgress? {
        if (ongoing) {
            val total = ((endOf(event) - event.startTimeMillis) / 60_000L).toInt().coerceAtLeast(1)
            val elapsed = ((now - event.startTimeMillis) / 60_000L).toInt()
            return LiveUpdateProgress(elapsed.coerceIn(0, total), total, event.calendarColor)
        }
        val window = settings.getLiveUpdatesCalendarLeadMinutes().takeIf { it > 0 } ?: DEFAULT_WINDOW_MINUTES
        val remaining = ((event.startTimeMillis - now) / 60_000L).toInt()
        if (remaining > window) return null
        return LiveUpdateProgress((window - remaining).coerceIn(0, window), window, event.calendarColor)
    }

    private fun timeRange(event: UpcomingCalendarEvent): String {
        if (event.allDay) return context.getString(R.string.island_calendar_all_day)
        return DateUtils.formatDateRange(context, event.startTimeMillis, endOf(event), DateUtils.FORMAT_SHOW_TIME)
    }

    private fun endOf(event: UpcomingCalendarEvent): Long =
        if (event.endTimeMillis > event.startTimeMillis) event.endTimeMillis else event.startTimeMillis + DEFAULT_DURATION_MS

    private fun scheduleTick(now: Long) {
        host?.handler?.postDelayed(tick, 60_000L - now % 60_000L)
    }

    private fun openIntent(event: UpcomingCalendarEvent): Intent =
        if (event.eventId >= 0) {
            Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.eventId))
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.startTimeMillis)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.endTimeMillis)
        } else {
            Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(event.startTimeMillis.toString()).build())
        }

    private companion object {
        const val REQUEST_CODE = 7300
        const val QUERY_LIMIT = 20
        const val REQUERY_MS = 15 * 60_000L
        const val NOW_REQUERY_MS = 60_000L
        const val SWITCH_TO_NEXT_MS = 10 * 60_000L
        const val DEFAULT_WINDOW_MINUTES = 60
        const val DEFAULT_DURATION_MS = 60 * 60_000L
    }
}
