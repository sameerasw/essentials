package com.sameerasw.essentials.island.plugins.brief

import androidx.compose.ui.layout.Placeable
import com.sameerasw.essentials.island.model.IslandLiveCard
import com.sameerasw.essentials.island.remote.LiveWideCards
import com.sameerasw.essentials.island.state.IslandStillness
import com.sameerasw.essentials.island.ui.components.RollingText
import com.sameerasw.essentials.island.plugins.brief.search.BRIEF_SEARCH_KEY
import com.sameerasw.essentials.island.plugins.brief.search.BriefAppSearch
import com.sameerasw.essentials.island.plugins.brief.search.PullToSearch
import com.sameerasw.essentials.island.plugins.brief.search.claimDrag
import com.sameerasw.essentials.island.plugins.brief.search.rememberKeyguardLocked
import com.sameerasw.essentials.island.ui.components.islandAccent

import com.sameerasw.essentials.island.ui.motionSpring

import com.sameerasw.essentials.island.ui.motionTween

import com.sameerasw.essentials.island.IslandTimeFormat
import com.sameerasw.essentials.utils.ClockLauncher
import com.sameerasw.essentials.island.ui.components.LocalIslandIconColor
import com.sameerasw.essentials.island.plugins.alarm.NextAlarm
import androidx.compose.foundation.layout.fillMaxSize
import com.sameerasw.essentials.island.remote.AirSyncLink
import com.sameerasw.essentials.island.remote.RemoteBriefCardGroup
import com.sameerasw.essentials.island.remote.isSquare
import com.sameerasw.essentials.island.remote.activate
import com.sameerasw.essentials.island.remote.RemoteBriefCard
import com.sameerasw.essentials.island.remote.withShape
import com.sameerasw.essentials.island.model.IslandPriorityEntries
import com.sameerasw.essentials.island.remote.RemoteBriefCards
import com.sameerasw.essentials.island.remote.LocalRemotePaused
import com.sameerasw.essentials.island.remote.RemoteExpanded
import com.sameerasw.essentials.island.ui.SurfaceBackdrop
import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import com.sameerasw.island.sdk.IslandCardShape
import kotlin.math.abs
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.runtime.DisposableEffect
import android.content.Intent
import android.content.pm.PackageManager
import android.content.ContentUris
import androidx.compose.foundation.Image
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.EnterExitState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.sameerasw.essentials.island.plugins.media.IslandMediaState
import com.sameerasw.essentials.island.model.PluginRequest
import com.sameerasw.essentials.island.plugins.media.MediaSnapshot
import com.sameerasw.essentials.island.plugins.media.mediaAccent
import com.sameerasw.essentials.island.ui.components.ArtworkBackdrop
import com.sameerasw.essentials.island.ui.components.accentGlow
import com.sameerasw.essentials.island.ui.components.cameraClearance
import com.sameerasw.essentials.island.ui.components.IslandIcon
import com.sameerasw.essentials.island.ui.components.MarqueeText
import android.provider.CalendarContract
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import com.sameerasw.essentials.island.ui.IslandMotion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import com.sameerasw.essentials.island.plugins.calendar.CalendarExpanded
import com.sameerasw.essentials.island.plugins.calendar.CalendarGlyph
import com.sameerasw.essentials.island.plugins.soften
import com.sameerasw.essentials.island.plugins.signal.IslandSignalState
import com.sameerasw.essentials.island.plugins.signal.SignalPlugin
import com.sameerasw.essentials.island.plugins.soundmode.IslandSoundState
import com.sameerasw.essentials.island.plugins.soundmode.SoundModePlugin
import com.sameerasw.essentials.island.plugins.soundmode.SoundStatus
import com.sameerasw.essentials.island.ui.IslandHaptics
import com.sameerasw.essentials.translation.TranslatableText
import kotlinx.coroutines.launch
import android.os.Build
import com.sameerasw.essentials.utils.BluetoothBatteryUtils
import com.sameerasw.essentials.utils.BluetoothDeviceIcons
import com.sameerasw.essentials.utils.BluetoothDeviceOrder
import android.text.format.DateFormat
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.island.plugins.notifications.NotificationsPlugin
import com.sameerasw.essentials.ui.activities.BatteryDetailsActivity
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.CompactCell
import com.sameerasw.essentials.island.model.CompactPlacement
import com.sameerasw.essentials.island.model.ExpandedContent
import com.sameerasw.essentials.island.model.IslandExpandedScope
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.IslandPriority
import com.sameerasw.essentials.island.plugins.BaseIslandPlugin
import com.sameerasw.essentials.island.ui.IslandTextStyles
import com.sameerasw.essentials.island.ui.islandTextColor
import com.sameerasw.essentials.island.plugins.timebattery.BatteryStatus
import com.sameerasw.essentials.island.state.IslandItemEntry
import com.sameerasw.essentials.island.state.IslandItemsState
import com.sameerasw.essentials.island.plugins.timebattery.batteryIdleColor
import com.sameerasw.essentials.island.plugins.timebattery.batteryStateColor
import com.sameerasw.essentials.island.plugins.timebattery.readBatteryStatus
import com.sameerasw.essentials.utils.CalendarEventUtil
import com.sameerasw.essentials.utils.UpcomingCalendarEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


class BriefPlugin : BaseIslandPlugin() {
    override val id = "brief"

    private var pageOpen: (() -> Unit)? = null

    override val settingKeys = setOf(
        SettingsRepository.KEY_ISLAND_BRIEF_ENABLED,
        SettingsRepository.KEY_ISLAND_BATTERY_STYLE,
        SettingsRepository.KEY_ISLAND_BATTERY_STATUS_ICON,
        SettingsRepository.KEY_ISLAND_DEVICES_BATTERY_STYLE,
        SettingsRepository.KEY_STATUS_GLANCE_CALENDAR_SHOW_ALL_DAY,
        SettingsRepository.KEY_ISLAND_SHOW_CALENDAR,
        SettingsRepository.KEY_ISLAND_BRIEF_SHOW_ALARM,
        SettingsRepository.KEY_ISLAND_BRIEF_SECTION_ORDER,
        SettingsRepository.KEY_ISLAND_BRIEF_HIDDEN_SECTIONS,
        SettingsRepository.KEY_ISLAND_BRIEF_PHONE_BATTERY,
        SettingsRepository.KEY_ISLAND_BRIEF_WIFI_NAME,
        SettingsRepository.KEY_ISLAND_BRIEF_SHOW_SECONDS,
        SettingsRepository.KEY_ISLAND_BRIEF_WIDE_FONT,
        SettingsRepository.KEY_ISLAND_BRIEF_CARD_SHAPES,
        SettingsRepository.KEY_ISLAND_BRIEF_TRANSLUCENT_CARDS,
        SettingsRepository.KEY_ISLAND_BRIEF_EVENT_COUNT,
        SettingsRepository.KEY_ISLAND_ALARM_WINDOW_HOURS,
        SettingsRepository.KEY_ISLAND_BRIEF_APP_SEARCH,
    )

    override fun refresh() {
        if (ctx == null || !settings.isIslandBriefEnabled()) {
            publish(null)
            return
        }
        val statusIcon = settings.isIslandBatteryStatusIconEnabled()
        val iconStyle = settings.getIslandBatteryStyle() == SettingsRepository.ISLAND_BATTERY_STYLE_ICON
        val alarmHours = if (settings.isIslandBriefShowAlarmEnabled()) settings.getIslandAlarmWindowHours() else null
        val calendarIds = settings.getStatusGlanceCalendarSelectedCalendars().mapNotNull { it.toLongOrNull() }.toSet()
        val showAllDay = settings.isStatusGlanceCalendarShowAllDayEnabled()
        val showGlow = settings.isIslandShowGlowEnabled()
        val eventCount = settings.getIslandBriefEventCount()
        val calendarEnabled = settings.isIslandShowCalendarEnabled() &&
            context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
        val layout = BriefLayout(settings.getIslandBriefSectionOrder(), settings.getIslandBriefHiddenSections(), settings.getIslandBriefCardShapes(), settings.getBoolean(SettingsRepository.KEY_ISLAND_BRIEF_TRANSLUCENT_CARDS, false))
        val phoneInSection = BriefSections.BATTERY !in layout.hidden && settings.getBoolean(SettingsRepository.KEY_ISLAND_BRIEF_PHONE_BATTERY, false)
        val wifiName = settings.getBoolean(SettingsRepository.KEY_ISLAND_BRIEF_WIFI_NAME, false)
        val showPercentage = settings.isBatteryShowPercentageEnabled()
        val showSeconds = settings.getBoolean(SettingsRepository.KEY_ISLAND_BRIEF_SHOW_SECONDS, false)
        val wideFont = settings.getBoolean(SettingsRepository.KEY_ISLAND_BRIEF_WIDE_FONT, false)
        val appSearch = settings.isIslandBriefAppSearchEnabled()
        ctx?.scope?.launch(Dispatchers.IO) {
            BriefDevicesCache.dateFormat()
            BriefDevicesCache.settings(context)
            BriefDevicesCache.devices = readDevices(context)
            BriefDevicesCache.stamp = System.currentTimeMillis()
            if (calendarEnabled) BriefDevicesCache.events = CalendarEventUtil.queryBriefEvents(context, calendarIds, showAllDay, eventCount)
        }
        publish(
            IslandItem(
                key = ITEM_KEY,
                expandedParticles = true,
                priority = IslandPriority.DEFAULT,
                placement = CompactPlacement.Dynamic,
                compact = listOf(CompactCell("brief.placeholder") {}),
                expanded = ExpandedContent { scope ->
                    BriefExpanded(
                        scope, iconStyle, statusIcon, alarmHours, calendarEnabled, calendarIds, showAllDay, eventCount, showGlow, showSeconds, appSearch,
                        layout, phoneInSection, wifiName, showPercentage, wideFont,
                        onRequestExpand = { ctx?.request?.invoke(PluginRequest.Expand(it)) },
                    ) { open ->
                        pageOpen = open
                    }
                },
                onOpen = { pageOpen?.invoke() },
                compactVisible = false,
            ),
        )
    }

    companion object {
        const val ITEM_KEY = "brief"
    }
}

private const val SEARCH_RESIZE_STIFFNESS = 900f
private val SCREEN_BOTTOM_RESERVE = 96.dp

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun BriefExpanded(
    scope: IslandExpandedScope,
    iconStyle: Boolean,
    statusIcon: Boolean,
    alarmHours: Int?,
    calendarEnabled: Boolean,
    calendarIds: Set<Long>,
    showAllDay: Boolean,
    eventCount: Int,
    showGlow: Boolean,
    showSeconds: Boolean,
    appSearch: Boolean,
    layout: BriefLayout,
    phoneInSection: Boolean,
    wifiName: Boolean,
    showPercentage: Boolean,
    wideFont: Boolean,
    onRequestExpand: (String) -> Unit,
    onPageOpenChanged: ((() -> Unit)?) -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var page by remember { mutableStateOf<BriefPage>(BriefPage.Overview) }
    val media by IslandMediaState.current.collectAsState()
    val searchAllowed = appSearch && !rememberKeyguardLocked()
    LaunchedEffect(searchAllowed) {
        if (!searchAllowed && page == BriefPage.Search) page = BriefPage.Overview
    }
    val current = page
    SideEffect {
        onPageOpenChanged(
            when (current) {
                BriefPage.Overview -> null
                is BriefPage.Event -> ({ openEvent(context, current.event) })
                is BriefPage.Remote -> null
                BriefPage.Search -> null
            },
        )
    }
    
    val pageShape = RoundedCornerShape(scope.spec.expandedCorner)
    SharedTransitionScope { sharedModifier ->
    Box(propagateMinConstraints = true, modifier = sharedModifier) {
        if (!SurfaceBackdrop { BriefBackground(page, media, showGlow, scope, Modifier.fillMaxSize()) }) {
            BriefBackground(page, media, showGlow, scope, Modifier.matchParentSize())
        }
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val forward = targetState != BriefPage.Overview
                val pulled = targetState == BriefPage.Search
                val content = if (pulled || initialState == BriefPage.Search) {
                    (slideInVertically { if (pulled) -it / 4 else it / 4 } + fadeIn()) togetherWith
                        (slideOutVertically { if (pulled) it / 4 else -it / 4 } + fadeOut(if (pulled) motionTween(90) else motionSpring(stiffness = Spring.StiffnessMediumLow)))
                } else {
                    (slideInHorizontally(initialOffsetX = { if (forward) it / 3 else -it / 3 }) + fadeIn()) togetherWith
                        (slideOutHorizontally(targetOffsetX = { if (forward) -it / 3 else it / 3 }) + fadeOut())
                }
                val resize = if (pulled) SEARCH_RESIZE_STIFFNESS else IslandMotion.STIFFNESS
                content using
                    SizeTransform(clip = false) { _, _ -> motionSpring(stiffness = resize, dampingRatio = Spring.DampingRatioNoBouncy) }
            },
            label = "brief",
        ) { target ->
            val searchMorph = Modifier.sharedBounds(
                rememberSharedContentState(BRIEF_SEARCH_KEY),
                animatedVisibilityScope = this@AnimatedContent,
                clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(50)),
            )
            Box(propagateMinConstraints = true, modifier = Modifier.clip(pageShape)) {
                when (target) {
                    BriefPage.Overview -> CompositionLocalProvider(
                        LocalRemotePaused provides { !(transition.currentState == EnterExitState.Visible && transition.targetState == EnterExitState.Visible) },
                    ) {
                        PullToSearch(searchAllowed, scope, searchMorph, leaving = transition.targetState == EnterExitState.PostExit, onOpen = { page = BriefPage.Search }) { BriefOverview(
                        scope = scope,
                        iconStyle = iconStyle,
                        statusIcon = statusIcon,
                        alarmHours = alarmHours,
                        calendarEnabled = calendarEnabled,
                        calendarIds = calendarIds,
                        showAllDay = showAllDay,
                        eventCount = eventCount,
                        media = media,
                        layout = layout,
                        phoneInSection = phoneInSection,
                        wifiName = wifiName,
                        showPercentage = showPercentage,
                        wideFont = wideFont,
                        showSeconds = showSeconds,
                        onEventClick = { page = BriefPage.Event(it) },
                        onPlayerClick = { IslandMediaState.expandPlayer?.invoke() },
                        onCardClick = { page = BriefPage.Remote(it) },
                        onItemClick = { entry ->
                            val item = entry.item
                            if (item.expanded != null) onRequestExpand(item.key) else item.onOpen?.invoke()
                        },
                    ) }
                    }
                    BriefPage.Search -> SwipeBackPage(scope, onBack = { page = BriefPage.Overview }) {
                        BriefAppSearch(scope, searchMorph, onBack = { page = BriefPage.Overview })
                    }
                    is BriefPage.Event -> SwipeBackPage(scope, onBack = { page = BriefPage.Overview }) {
                        BriefEventDetail(target.event, showGlow, scope)
                    }
                    is BriefPage.Remote -> CompositionLocalProvider(
                        LocalRemotePaused provides { !(transition.currentState == EnterExitState.Visible && transition.targetState == EnterExitState.Visible) },
                    ) {
                        SwipeBackPage(scope, onBack = { page = BriefPage.Overview }) {
                        val card = RemoteBriefCards.all().firstOrNull { it.key == target.cardKey }
                        val height = card?.payload?.pageHeightDp
                        if (card != null && height != null) {
                            RemoteExpanded(
                                session = card.handler.surfaceSession(card.surfaceKey),
                                scope = scope,
                                heightDp = height,
                                reportedHeightPx = card.handler.reportedHeightPx(card.surfaceKey),
                                snapshot = card.handler.snapshot(card.surfaceKey),
                                onScope = { card.handler.bindScope(card.surfaceKey, it) },
                                onLayout = card.handler::onLayout,
                            )
                        }
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun BriefBackground(
    page: BriefPage,
    media: MediaSnapshot?,
    showGlow: Boolean,
    scope: IslandExpandedScope,
    modifier: Modifier,
) {
    val artwork = remember(media?.artwork) { media?.artwork?.asImageBitmap() }
    val artAlpha by animateFloatAsState(
        when (page) {
            BriefPage.Overview -> if (media?.playing == true) 1f else 0f
            is BriefPage.Event -> 0f
            is BriefPage.Remote -> 0f
            BriefPage.Search -> 0f
        },
        motionTween(400),
        label = "briefArt",
    )
    val event = (page as? BriefPage.Event)?.event
    val glowColor = scope.spec.glowColor ?: event?.calendarColor?.let { Color(soften(it)) } ?: islandAccent()
    val glowAlpha by animateFloatAsState(if (event != null) 1f else 0f, motionTween(400), label = "briefGlow")
    Box(modifier) {
        if (artAlpha > 0f) {
            scope.ArtworkBackdrop(artwork, Modifier.matchParentSize().graphicsLayer { alpha = artAlpha })
        }
        if (glowAlpha > 0f) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = glowAlpha }
                    .accentGlow(glowColor, showGlow, scope.cameraClearance, scope.spec.glowIntensity),
            )
        }
    }
}

private sealed interface BriefPage {
    data object Overview : BriefPage
    data class Event(val event: UpcomingCalendarEvent) : BriefPage
    data class Remote(val cardKey: String) : BriefPage
    data object Search : BriefPage
}

@Composable
private fun SwipeBackPage(scope: IslandExpandedScope, onBack: () -> Unit, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val backThreshold = with(density) { 64.dp.toPx() }
    val offset = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    val outerPaused = LocalRemotePaused.current
    CompositionLocalProvider(LocalRemotePaused provides { outerPaused() || offset.value > 0.5f }) {
    Box(
        propagateMinConstraints = true,
        modifier = Modifier
            .graphicsLayer {
                translationX = offset.value
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val released = claimDrag(
                        accept = { it.x > 0f && abs(it.x) >= abs(it.y) },
                        onClaim = { scope.keepAlive() },
                    ) { total ->
                        coroutineScope.launch { offset.snapTo(total.x.coerceAtLeast(0f)) }
                    } ?: return@awaitEachGesture
                    if (released && offset.value > backThreshold) {
                        IslandHaptics.commit(context)
                        onBack()
                    } else {
                        coroutineScope.launch { offset.animateTo(0f) }
                    }
                }
            },
    ) {
        content()
    }
    }
}

@Composable
private fun BriefEventDetail(event: UpcomingCalendarEvent, showGlow: Boolean, scope: IslandExpandedScope) {
    val context = LocalContext.current
    val now = System.currentTimeMillis()
    Box(propagateMinConstraints = true) {
        CalendarExpanded(
            event = event,
            relative = CalendarEventUtil.formatRelativeTime(context, event.startTimeMillis, now),
            countdown = CalendarEventUtil.formatRelativeTimeCompact(event.startTimeMillis, now),
            showGlow = showGlow,
            onView = {
                openEvent(context, event)
                scope.collapse()
            },
            scope = scope,
            icon = remember(event.calendarId) {
                SettingsRepository(context).getIslandCalendarIcons()[event.calendarId]
            },
            drawBackground = false,
        )
    }
}

private fun openEvent(context: Context, event: UpcomingCalendarEvent) {
    val intent = if (event.eventId >= 0) {
        Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.eventId))
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.startTimeMillis)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.endTimeMillis)
    } else {
        Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(event.startTimeMillis.toString()).build())
    }
    try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
    }
}

@Composable
private fun BriefOverview(
    scope: IslandExpandedScope,
    iconStyle: Boolean,
    statusIcon: Boolean,
    alarmHours: Int?,
    calendarEnabled: Boolean,
    calendarIds: Set<Long>,
    showAllDay: Boolean,
    eventCount: Int,
    media: MediaSnapshot?,
    layout: BriefLayout,
    phoneInSection: Boolean,
    wifiName: Boolean,
    showPercentage: Boolean,
    wideFont: Boolean,
    showSeconds: Boolean,
    onEventClick: (UpcomingCalendarEvent) -> Unit,
    onPlayerClick: () -> Unit,
    onCardClick: (String) -> Unit,
    onItemClick: (IslandItemEntry) -> Unit,
) {
    val context = LocalContext.current
    val spec = scope.spec
    val allItemEntries by IslandItemsState.entries.collectAsState()
    val sidePadding = spec.expandedPadding * 0.6f + spec.expandedCorner * 0.25f
    val accent = islandAccent()
    val cardsByPackage by RemoteBriefCards.cards.collectAsState()
    val cardPackages = remember(cardsByPackage) { cardsByPackage.filterValues { it.isNotEmpty() }.keys.sorted() }
    val sections = remember(layout, cardPackages) {
        val hidden = BriefSections.hidden(layout.hidden, cardPackages)
        BriefSections.ordered(layout.order, cardPackages).filterNot { it in hidden }
    }
    // Cards of neighbouring plugins are merged so their squares can share a row
    val liveItems by IslandItemsState.live.collectAsState()
    val liveShown = BriefSections.LIVE in sections
    val liveSquare = (layout.shapes[BriefSections.LIVE] ?: IslandCardShape.SQUARE) == IslandCardShape.SQUARE
    val liveCards = if (!liveShown) {
        emptyList()
    } else {
        liveItems.flatMap { item ->
            val open = { onItemClick(IslandItemEntry(item, true)) }
            item.liveCards.ifEmpty {
                val line = item.line
                val cell = item.compact.firstOrNull()
                val icon: @Composable () -> Unit = line?.icon ?: { cell?.content?.invoke() }
                listOf(
                    IslandLiveCard(
                        key = item.key,
                        icon = icon,
                        value = line?.end ?: item.chipLabel.orEmpty(),
                        label = line?.start.orEmpty(),
                    ),
                )
            }.map { card -> IslandLiveCard(card.key, card.icon, card.value, card.label, card.onClick ?: open) }
        }
    }
    val segments = remember(sections, cardsByPackage, layout.shapes) {
        val result = mutableListOf<Pair<String?, MutableList<RemoteBriefCard>>>()
        val cards = sections.filter(IslandPriorityEntries::isProvider).associateWith { id ->
            val packageName = IslandPriorityEntries.providerPackage(id)
            cardsByPackage[packageName].orEmpty().map { it.withShape(layout.shapes[packageName]) }
        }
        val squares = cards.values.flatten().filter { it.isSquare }.toMutableList()
        var squaresPlaced = false
        sections.forEach { id ->
            val own = cards[id]
            if (id == BriefSections.LIVE && liveSquare) {
                if (!squaresPlaced) {
                    result += BriefSections.SQUARES to squares.toMutableList()
                    squares.clear()
                    squaresPlaced = true
                }
            } else if (own == null) {
                result += id to mutableListOf()
            } else {
                val wide = own.filterNot { it.isSquare }
                val last = result.lastOrNull()
                if (last != null && last.first == null) last.second += wide else result += null to wide.toMutableList()
                if (squares.isNotEmpty() && own.any { it.isSquare }) {
                    result += BriefSections.SQUARES to squares.toMutableList()
                    squares.clear()
                    squaresPlaced = true
                }
            }
        }
        result
    }
    val airSyncCard = IslandPriorityEntries.providerId(AirSyncLink.PACKAGE) in sections
    val signal by IslandSignalState.current.collectAsState()
    val sound by IslandSoundState.current.collectAsState()
    val itemEntries = remember(allItemEntries, cardsByPackage) {
        val briefPackages = cardsByPackage.filterValues { it.isNotEmpty() }.keys
        allItemEntries.filter { entry -> !entry.shown && briefPackages.none { entry.item.key.startsWith("$it:") } }
    }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L - now % 60_000L)
            now = System.currentTimeMillis()
        }
    }
    var batteryState by remember {
        mutableStateOf<BatteryStatus?>(
            readBatteryStatus(context, context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))),
        )
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                batteryState = readBatteryStatus(context, if (intent.action == Intent.ACTION_BATTERY_CHANGED) intent else null)
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED).apply { addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) }
        val sticky = context.registerReceiver(receiver, filter)
        batteryState = readBatteryStatus(context, sticky)
        onDispose { context.unregisterReceiver(receiver) }
    }
    val alarm = remember(now, alarmHours) { alarmHours?.let { NextAlarm.within(context, it) } }
    val devices by produceState(BriefDevicesCache.devices, now) {
        if (BriefDevicesCache.isFresh()) return@produceState
        delay(1000L)
        val fresh = withContext(Dispatchers.IO) { readDevices(context) }
        BriefDevicesCache.devices = fresh
        BriefDevicesCache.stamp = System.currentTimeMillis()
        if (fresh != value) value = fresh
    }
    val events by produceState<List<UpcomingCalendarEvent>?>(if (calendarEnabled) BriefDevicesCache.events?.take(eventCount) else emptyList(), calendarEnabled, eventCount) {
        if (!calendarEnabled) {
            value = emptyList()
            return@produceState
        }
        val fresh = withContext(Dispatchers.IO) { CalendarEventUtil.queryBriefEvents(context, calendarIds, showAllDay, eventCount) }
        BriefDevicesCache.events = fresh
        if (fresh != value) value = fresh
    }

    val battery = batteryState
    val timeSettings = remember { BriefDevicesCache.settings(context) }
    val still by IslandStillness.still.collectAsState()
    val tickSeconds = showSeconds && !still
    // Separate from now so the alarm and device lookups stay on the minute
    var clock by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(tickSeconds) {
        while (tickSeconds) {
            clock = System.currentTimeMillis()
            delay(1000L - clock % 1000L)
        }
    }
    val time = if (tickSeconds) {
        remember(clock) { IslandTimeFormat.format(context, timeSettings, clock, seconds = true) }
    } else {
        remember(now) { IslandTimeFormat.format(context, timeSettings, now) }
    }
    val batteryColor = remember(battery, accent) { battery?.let { batteryStateColor(timeSettings, it) ?: batteryIdleColor(timeSettings) } ?: accent }
    val date = remember(now) { BriefDevicesCache.dateFormat().format(Date(now)) }

    val openClock = {
        IslandHaptics.button(context)
        scope.collapse()
        ClockLauncher.open(context)
    }

    val artwork = remember(media?.artwork) { media?.artwork?.asImageBitmap() }
    val macEntry = allItemEntries.firstOrNull { it.item.key == AirSyncLink.DEVICE_ITEM_KEY }
    val tiles = remember(devices, battery, batteryColor, phoneInSection, airSyncCard) {
        val phone = battery?.takeIf { phoneInSection }?.let {
            BriefDevice(BluetoothDeviceOrder.PHONE, R.drawable.rounded_mobile_24, it.level, it.charging, it.limited, batteryColor)
        }
        val all = listOfNotNull(phone) + devices.filterNot { airSyncCard && it.key == BluetoothDeviceOrder.MAC }
        BluetoothDeviceOrder.apply(context, all) { it.key }.take(timeSettings.getBatteryWidgetMaxDevices())
    }
    val batteryShown = BriefSections.BATTERY in sections && tiles.isNotEmpty()
    val hasMacTile = batteryShown && tiles.any { it.key == BluetoothDeviceOrder.MAC }
    val moreItems = remember(itemEntries, hasMacTile, signal != null, sound != null, liveShown, accent) { itemEntries.filter {
        !(liveShown && IslandItemsState.isLive(it.item.key)) &&
        !(hasMacTile && it.item.key == AirSyncLink.DEVICE_ITEM_KEY) &&
            !(signal != null && it.item.key == SignalPlugin.KEY) &&
            !(sound != null && it.item.key == SoundModePlugin.ITEM_KEY) &&
            it.item.key != NotificationsPlugin.ITEM_KEY
    }.map { entry ->
        BriefCarouselItem(entry.item.key, { onItemClick(entry) }, entry.item.accent ?: accent) {
            entry.item.compact.forEach { it.content() }
        }
    } }
    val settledItems = rememberSettledItems(moreItems)
    val moreOwner = remember { Any() }
    SideEffect { BriefMore.items = settledItems }
    DisposableEffect(Unit) {
        BriefMore.owner = moreOwner
        BriefMore.open = timeSettings.isIslandBriefCarouselOpensHidden()
        onDispose { if (BriefMore.owner === moreOwner) BriefMore.clear() }
    }

    CompositionLocalProvider(LocalBriefTranslucentCards provides layout.translucentCards) {
        Box(propagateMinConstraints = true) {
            Column(Modifier.fillMaxWidth().padding(spec.expandedOutset).padding(bottom = spec.expandedBottomPadding)) {
                Spacer(Modifier.height(spec.expandedTopPadding))
                val shownBattery = battery?.takeUnless { phoneInSection }
                BriefHeader(
                    scope = scope,
                    time = time,
                    seconds = showSeconds,
                    wideFont = wideFont,
                    date = date,
                    accent = accent,
                    alarm = alarm?.let { NextAlarm.format(context, it.triggerTime, withPeriod = false) },
                    sound = sound,
                    signal = signal,
                    battery = shownBattery,
                    batteryColor = batteryColor,
                    iconStyle = iconStyle,
                    statusIcon = statusIcon,
                    wifiName = wifiName,
                    onClockClick = openClock,
                    onSignalClick = {
                        IslandHaptics.button(context)
                        scope.collapse()
                        runCatching {
                            context.startActivity(
                                Intent("android.settings.panel.action.INTERNET_CONNECTIVITY")
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                )

                val blockPadding = sidePadding
                val batteryBlock: @Composable () -> Unit = {
                    if (batteryShown) {
                        Spacer(Modifier.height(12.dp))
                        BriefBatterySection(
                            devices = tiles,
                            accent = accent,
                            showPercentage = showPercentage,
                            onClick = { device ->
                                IslandHaptics.button(context)
                                val mac = macEntry?.takeIf { device.key == BluetoothDeviceOrder.MAC }
                                if (mac != null) {
                                    onItemClick(mac)
                                } else {
                                    scope.collapse()
                                    runCatching {
                                        context.startActivity(Intent(context, BatteryDetailsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }
                                }
                            },
                            modifier = Modifier.padding(horizontal = blockPadding),
                        )
                    }
                }
                val squareTiles = if (liveSquare) liveCards else emptyList()
                val tilesAt = sections.takeWhile { it != BriefSections.LIVE }.sumOf { id ->
                    segments.firstOrNull { it.first == BriefSections.SQUARES }?.second.orEmpty()
                        .count { IslandPriorityEntries.providerId(it.packageName) == id }
                }
                val squaresBlock: @Composable (List<RemoteBriefCard>) -> Unit = { cards ->
                    if (cards.isNotEmpty() || squareTiles.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        RemoteBriefCardGroup(cards, scope, { card -> card.activate(scope) { onCardClick(card.key) } }, Modifier.padding(horizontal = blockPadding), squareTiles, tilesAt)
                    }
                }
                val cardsBlock: @Composable (List<List<RemoteBriefCard>>) -> Unit = { blocks ->
                blocks.forEach { block ->
                    Spacer(Modifier.height(12.dp))
                    RemoteBriefCardGroup(block, scope, { card -> card.activate(scope) { onCardClick(card.key) } }, Modifier.padding(horizontal = blockPadding))
                }
            }
            val calendarBlock: @Composable () -> Unit = {
                    if (calendarEnabled) {
                        Spacer(Modifier.height(12.dp))
                        val list = events
                        Box(Modifier.fillMaxWidth().padding(horizontal = blockPadding)) {
                            when {
                                list == null -> Unit
                                list.isEmpty() -> TranslatableText(
                                    stringResId = R.string.island_brief_no_events,
                                    style = IslandTextStyles.body,
                                )
                                else -> BriefEventList(list, now, accent, timeSettings, onEventClick)
                            }
                        }
                    }
                }
                val density = LocalDensity.current
                val screenHeight = LocalContext.current.resources.displayMetrics.heightPixels
                val room = with(density) {
                    val outer = (screenHeight - (spec.surfaceTop + spec.expandedOffsetY + SCREEN_BOTTOM_RESERVE).toPx()) / spec.expandedScale
                    val chrome = spec.expandedTopPadding + spec.expandedBottomPadding + spec.compactHeight + ChipAreaHeight + spec.expandedOutset * 2
                    (outer - chrome.toPx()).toInt().coerceAtLeast(0)
                }
                val playerBlock: @Composable () -> Unit = {
                    if (media != null) {
                        Column {
                            Spacer(Modifier.height(8.dp))
                            BriefPlayer(media, artwork, onPlayerClick, Modifier.padding(horizontal = blockPadding))
                        }
                    }
                }
                if (spec.landscape) {
                    val landscapeItems = buildList<@Composable () -> Unit> {
                        segments.forEach { (section, cards) ->
                            when (section) {
                                null -> cards.forEach { card ->
                                add { RemoteBriefCardGroup(listOf(card), scope, { card -> card.activate(scope) { onCardClick(card.key) } }) }
                            }
                            BriefSections.SQUARES -> if (cards.isNotEmpty() || squareTiles.isNotEmpty()) {
                                add { RemoteBriefCardGroup(cards, scope, { card -> card.activate(scope) { onCardClick(card.key) } }, tiles = squareTiles, tilesAt = tilesAt) }
                            }
                            BriefSections.LIVE -> if (liveCards.isNotEmpty()) add { LiveWideCards(liveCards) }
                            BriefSections.CALENDAR -> if (calendarEnabled) {
                                    val list = events
                                    when {
                                        list == null -> Unit
                                        list.isEmpty() -> add { TranslatableText(R.string.island_brief_no_events, style = IslandTextStyles.body) }
                                        else -> add { BriefEventList(list, now, accent, timeSettings, onEventClick) }
                                    }
                                }
                            }
                        }
                    }
                    FitColumn(room, pinned = playerBlock) {
                        if (BriefSections.BATTERY in sections) Column { batteryBlock() }
                        if (landscapeItems.isNotEmpty()) {
                            Column {
                                Spacer(Modifier.height(12.dp))
                                BalancedColumns(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = blockPadding),
                                    rowGap = 6.dp,
                                    columnGap = 8.dp,
                                    maxHeight = room,
                                ) { landscapeItems.forEach { it() } }
                            }
                        }
                    }
                } else {
                    FitColumn(room, pinned = playerBlock) {
                        segments.forEach { (section, cards) ->
                            when (section) {
                                null -> cards.forEach { card -> Column { cardsBlock(listOf(listOf(card))) } }
                                BriefSections.SQUARES -> Column { squaresBlock(cards) }
                                BriefSections.LIVE -> liveCards.forEachIndexed { index, card ->
                                    Column {
                                        Spacer(Modifier.height(if (index == 0) 12.dp else 8.dp))
                                        LiveWideCards(listOf(card), Modifier.padding(horizontal = blockPadding))
                                    }
                                }
                                BriefSections.BATTERY -> Column { batteryBlock() }
                                BriefSections.CALENDAR -> Column { calendarBlock() }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BriefEventList(
    events: List<UpcomingCalendarEvent>,
    now: Long,
    accent: Color,
    timeSettings: SettingsRepository,
    onEventClick: (UpcomingCalendarEvent) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        events.forEachIndexed { index, event ->
            val top = if (index == 0) 24.dp else 4.dp
            val bottom = if (index == events.lastIndex) 24.dp else 4.dp
            val shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
            BriefEventRow(event, now, accent, timeSettings, shape) { onEventClick(event) }
        }
    }
}

@Composable
private fun BriefEventRow(
    event: UpcomingCalendarEvent,
    now: Long,
    accent: Color,
    timeSettings: SettingsRepository,
    shape: Shape,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val whenText = remember(event, now) { briefWhen(context, timeSettings, event, now) }
    val color = event.calendarColor?.let { Color(soften(it)) } ?: accent
    val icon = remember(event.calendarId) { timeSettings.getIslandCalendarIcons()[event.calendarId] }
    val pastel = Color.White.copy(alpha = 0.45f).compositeOver(color)
    val ongoing = event.startTimeMillis <= now
    val length = remember(event, ongoing) {
        if (ongoing || event.allDay) null else eventLength(event.endTimeMillis - event.startTimeMillis)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(briefCardColor(color))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .background(pastel, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalIslandIconColor provides null) {
                CalendarGlyph(icon, size = 18.dp, tint = Color.Black.copy(alpha = 0.8f))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = event.title,
                style = IslandTextStyles.body.copy(color = islandTextColor(), fontSize = 15.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listOfNotNull(whenText, event.location).joinToString(" · "),
                style = IslandTextStyles.body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (ongoing) {
            Box(Modifier.padding(start = 12.dp, end = 4.dp).size(10.dp).background(pastel, CircleShape))
        } else if (length != null) {
            Text(length, style = IslandTextStyles.body, maxLines = 1, modifier = Modifier.padding(start = 12.dp, end = 4.dp))
        }
    }
}

@Composable
private fun BriefPlayer(media: MediaSnapshot, artwork: ImageBitmap?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.1f)),
        ) {
            if (artwork != null) {
                Image(artwork, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            MarqueeText(text = media.title, style = IslandTextStyles.body.copy(color = islandTextColor(), fontSize = 15.sp))
            MarqueeText(text = media.artist, style = IslandTextStyles.body)
        }
        media.actions.like?.let {
            BriefPlayerButton(
                icon = if (media.liked) R.drawable.round_favorite_24 else R.drawable.rounded_favorite_24,
                tint = if (media.liked) mediaAccent(media.accent) else Color.White,
            ) {
                IslandHaptics.button(context)
                it()
            }
        }
        val playContainer = LocalIslandIconColor.current ?: mediaAccent(media.accent)
        BriefPlayerButton(
            icon = if (media.playing) R.drawable.rounded_pause_24 else R.drawable.rounded_play_arrow_24,
            tint = if (playContainer.luminance() > 0.5f) Color.Black else Color.White,
            container = playContainer,
            width = 64.dp,
            iconSize = 26.dp,
        ) {
            IslandHaptics.button(context)
            media.actions.playPause()
        }
        BriefPlayerButton(R.drawable.rounded_skip_next_24) {
            IslandHaptics.button(context)
            media.actions.next()
        }
    }
}

@Composable
private fun BriefPlayerButton(
    icon: Int,
    tint: Color = Color.White,
    container: Color? = null,
    width: Dp = 44.dp,
    iconSize: Dp = 24.dp,
    onClick: () -> Unit,
) {
    val background by animateColorAsState(container ?: Color.Transparent, label = "briefButton")
    Box(
        Modifier
            .padding(horizontal = 2.dp)
            .size(width = width, height = 44.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalIslandIconColor provides if (container != null) null else LocalIslandIconColor.current) {
            IslandIcon(icon, tint = tint, size = iconSize)
        }
    }
}

private fun eventLength(millis: Long): String? {
    val minutes = (millis / 60_000L).toInt()
    if (minutes <= 0) return null
    val measures = if (minutes >= 24 * 60) {
        listOf(Measure(minutes / (24 * 60), MeasureUnit.DAY))
    } else {
        listOfNotNull(
            (minutes / 60).takeIf { it > 0 }?.let { Measure(it, MeasureUnit.HOUR) },
            (minutes % 60).takeIf { it > 0 }?.let { Measure(it, MeasureUnit.MINUTE) },
        )
    }
    return MeasureFormat.getInstance(Locale.getDefault(), MeasureFormat.FormatWidth.NARROW).formatMeasures(*measures.toTypedArray())
}

private fun briefWhen(context: Context, timeSettings: SettingsRepository, event: UpcomingCalendarEvent, now: Long): String {
    val timeText = { millis: Long -> IslandTimeFormat.format(context, timeSettings, millis) }
    val start = event.startTimeMillis
    val tomorrow = !isSameDay(start, now) && start > now
    if (event.allDay) {
        val all = context.getString(R.string.island_brief_all_day)
        return if (tomorrow) context.getString(R.string.island_brief_tomorrow, all) else all
    }
    if (start <= now) {
        return context.getString(R.string.island_brief_now_until, timeText(event.endTimeMillis))
    }
    val minutes = ((start - now + 59_999L) / 60_000L).toInt()
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        minutes < 60 -> context.getString(R.string.island_brief_in_minutes, minutes)
        minutes < 3 * 60 -> if (rest == 0) {
            context.getString(R.string.island_brief_in_hours, hours)
        } else {
            context.getString(R.string.island_brief_in_hours_minutes, hours, rest)
        }
        minutes < 12 * 60 -> context.getString(R.string.island_brief_in_hours, if (rest >= 30) hours + 1 else hours)
        tomorrow -> context.getString(R.string.island_brief_tomorrow, timeText(start))
        else -> context.getString(R.string.island_brief_today, timeText(start))
    }
}

private fun isSameDay(a: Long, b: Long): Boolean {
    val ca = java.util.Calendar.getInstance().apply { timeInMillis = a }
    val cb = java.util.Calendar.getInstance().apply { timeInMillis = b }
    return ca.get(java.util.Calendar.YEAR) == cb.get(java.util.Calendar.YEAR) &&
        ca.get(java.util.Calendar.DAY_OF_YEAR) == cb.get(java.util.Calendar.DAY_OF_YEAR)
}

private object BriefDevicesCache {
    @Volatile
    var devices: List<BriefDevice> = emptyList()

    @Volatile
    var events: List<UpcomingCalendarEvent>? = null

    @Volatile
    var stamp = 0L

    fun isFresh() = System.currentTimeMillis() - stamp < 30_000L

    @Volatile
    private var settingsCache: SettingsRepository? = null

    fun settings(context: Context): SettingsRepository =
        settingsCache ?: SettingsRepository(context.applicationContext).also { settingsCache = it }

    private var dateFormatCache: Pair<Locale, SimpleDateFormat>? = null

    fun dateFormat(): SimpleDateFormat {
        val locale = Locale.getDefault()
        dateFormatCache?.takeIf { it.first == locale }?.let { return it.second }
        return SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "EEEMMMd"), locale).also { dateFormatCache = locale to it }
    }
}

private fun readDevices(context: Context): List<BriefDevice> {
    val settings = SettingsRepository(context)
    val devices = mutableListOf<BriefDevice>()
    val macLevel = settings.getInt(SettingsRepository.KEY_MAC_BATTERY_LEVEL, -1)
    if (settings.getBoolean(SettingsRepository.KEY_AIRSYNC_CONNECTION_ENABLED) &&
        settings.getBoolean(SettingsRepository.KEY_AIRSYNC_MAC_CONNECTED) &&
        macLevel >= 0
    ) {
        devices += BriefDevice(BluetoothDeviceOrder.MAC, R.drawable.rounded_laptop_mac_24, macLevel, settings.getBoolean(SettingsRepository.KEY_MAC_BATTERY_IS_CHARGING))
    }
    val hasPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    if (hasPermission && settings.isBluetoothDevicesEnabled()) {
        BluetoothBatteryUtils.getPairedDevicesBattery(context).forEach { device ->
            if (device.hasParts) {
                device.left?.let { devices += BriefDevice(device.address, R.drawable.rounded_earbud_left_24, it) }
                device.right?.let { devices += BriefDevice(device.address, R.drawable.rounded_earbud_right_24, it) }
                device.case?.let { devices += BriefDevice(device.address, R.drawable.rounded_earbud_case_24, it) }
            } else {
                devices += BriefDevice(device.address, BluetoothDeviceIcons.resolve(context, device.address, device.name), device.level)
            }
        }
    }
    return devices
}

@Composable
private fun FitColumn(maxHeight: Int, pinned: @Composable () -> Unit, content: @Composable () -> Unit) {
    Layout(contents = listOf(content, pinned)) { (blocks, last), constraints ->
        val loose = Constraints(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth)
        val footer = last.map { it.measure(loose) }
        var used = footer.sumOf { it.height }
        val fitting = mutableListOf<Placeable>()
        for (block in blocks) {
            val placeable = block.measure(loose)
            if (used + placeable.height > maxHeight) break
            used += placeable.height
            fitting += placeable
        }
        layout(constraints.maxWidth, used) {
            var y = 0
            (fitting + footer).forEach {
                it.placeRelative(0, y)
                y += it.height
            }
        }
    }
}

@Composable
private fun BalancedColumns(modifier: Modifier = Modifier, rowGap: Dp, columnGap: Dp, maxHeight: Int = Int.MAX_VALUE, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val gapX = columnGap.roundToPx()
        val gapY = rowGap.roundToPx()
        val columnWidth = ((constraints.maxWidth - gapX) / 2).coerceAtLeast(0)
        val childConstraints = Constraints(minWidth = columnWidth, maxWidth = columnWidth)
        val placeables = measurables.map { it.measure(childConstraints) }
        val heights = IntArray(2)
        val counts = IntArray(2)
        val columnOf = mutableListOf<Int>()
        for (placeable in placeables) {
            val column = if (heights[1] < heights[0]) 1 else 0
            val next = heights[column] + placeable.height + if (counts[column] > 0) gapY else 0
            if (next > maxHeight) break
            heights[column] = next
            counts[column]++
            columnOf += column
        }
        layout(constraints.maxWidth, maxOf(heights[0], heights[1])) {
            val y = IntArray(2)
            placeables.take(columnOf.size).forEachIndexed { index, placeable ->
                val column = columnOf[index]
                placeable.placeRelative(column * (columnWidth + gapX), y[column])
                y[column] += placeable.height + gapY
            }
        }
    }
}
