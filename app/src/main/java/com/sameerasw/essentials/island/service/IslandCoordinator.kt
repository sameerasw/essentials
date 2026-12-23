package com.sameerasw.essentials.island.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.bridge.ExternalIsland
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.IslandChips
import com.sameerasw.essentials.island.gestures.CompactGestureController
import com.sameerasw.essentials.island.gestures.CompactGestures
import com.sameerasw.essentials.island.gestures.HiddenGestureDetector
import com.sameerasw.essentials.island.model.CompactCell
import com.sameerasw.essentials.island.model.CompactPlacement
import com.sameerasw.essentials.island.model.ExpandedContent
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.IslandPlugin
import com.sameerasw.essentials.island.model.IslandPluginContext
import com.sameerasw.essentials.island.model.IslandPriority
import com.sameerasw.essentials.island.model.IslandPriorityEntries
import com.sameerasw.essentials.island.model.IslandStage
import com.sameerasw.essentials.island.model.LineContent
import com.sameerasw.essentials.island.model.SideBubble
import com.sameerasw.essentials.island.model.SideBubblePriority
import com.sameerasw.essentials.island.model.StackIcon
import com.sameerasw.essentials.island.model.IslandShade
import com.sameerasw.essentials.island.ui.IslandShadeLayer
import com.sameerasw.essentials.island.ui.IslandSurfaceBridge
import androidx.compose.runtime.Composable
import com.sameerasw.essentials.island.plugins.alarm.AlarmPlugin
import com.sameerasw.essentials.island.plugins.brief.BriefPlugin
import com.sameerasw.essentials.island.plugins.caffeinate.CaffeinatePlugin
import com.sameerasw.essentials.island.plugins.calendar.CalendarPlugin
import com.sameerasw.essentials.island.plugins.call.CallPlugin
import com.sameerasw.essentials.island.plugins.consciousgate.ConsciousGatePlugin
import com.sameerasw.essentials.island.plugins.devices.DevicesPlugin
import com.sameerasw.essentials.island.plugins.flashlight.FlashlightPlugin
import com.sameerasw.essentials.island.plugins.hotspot.HotspotPlugin
import com.sameerasw.essentials.island.plugins.devicestate.DeviceStatePlugin
import com.sameerasw.essentials.island.plugins.media.MediaPlugin
import com.sameerasw.essentials.island.plugins.navigation.NavigationPlugin
import com.sameerasw.essentials.island.plugins.network.NetworkPlugin
import com.sameerasw.essentials.island.plugins.notifications.NotificationsPlugin
import com.sameerasw.essentials.island.plugins.progress.ProgressPlugin
import com.sameerasw.essentials.island.plugins.signal.SignalPlugin
import com.sameerasw.essentials.island.plugins.soundmode.SoundModePlugin
import com.sameerasw.essentials.island.plugins.starlink.StarlinkPlugin
import com.sameerasw.essentials.island.plugins.timebattery.TimeBatteryPlugin
import com.sameerasw.essentials.island.plugins.timer.TimerPlugin
import com.sameerasw.essentials.island.plugins.travel.TravelPlugin
import com.sameerasw.essentials.island.remote.ProviderPriorities
import com.sameerasw.essentials.island.remote.ProviderTrustStore
import com.sameerasw.essentials.island.provider.EssentialsIslandService
import com.sameerasw.essentials.island.remote.RemoteProvidersPlugin
import com.sameerasw.essentials.island.state.CameraAnchor
import com.sameerasw.essentials.island.state.CameraGeometry
import com.sameerasw.essentials.island.state.Cancellable
import com.sameerasw.essentials.island.state.CompactCellWidths
import com.sameerasw.essentials.island.state.CompactSideLimits
import com.sameerasw.essentials.island.state.DelayScheduler
import com.sameerasw.essentials.island.state.IslandController
import com.sameerasw.essentials.island.state.IslandStillness
import com.sameerasw.essentials.island.state.IslandUiState
import com.sameerasw.essentials.island.ui.IslandActions
import com.sameerasw.essentials.island.ui.IslandFontFamily
import com.sameerasw.essentials.island.ui.IslandLayoutSpec
import com.sameerasw.essentials.island.ui.IslandMotion
import com.sameerasw.essentials.island.ui.IslandRoot
import com.sameerasw.essentials.island.ui.IslandStackOverlap
import com.sameerasw.essentials.island.ui.components.IslandIcon
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.utils.OwnAppForeground
import com.sameerasw.essentials.services.NotificationListener
import com.sameerasw.essentials.utils.StatusBarLayoutUtil
import com.sameerasw.essentials.utils.StatusBarManager
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class IslandCoordinator(
    private val service: AccessibilityService,
) : SharedPreferences.OnSharedPreferenceChangeListener {

    private val settings by lazy { SettingsRepository(service) }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val lockPoll = Runnable { applyVisibilityRules() }
    private val wm by lazy { service.getSystemService(Context.WINDOW_SERVICE) as WindowManager }
    private val keyguardManager by lazy { service.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager }
    private val windowHost by lazy { IslandWindowHost(service, wm) }
    private val shadeWindow by lazy { IslandShadeWindow(service, wm) }

    private val controller = IslandController(
        scheduler = DelayScheduler { delayMs, action ->
            val runnable = Runnable(action)
            mainHandler.postDelayed(runnable, delayMs)
            Cancellable { mainHandler.removeCallbacks(runnable) }
        },
        anchorProvider = { geometry?.anchor ?: CameraAnchor.Center },
    )

    private val latestItems = HashMap<String, List<IslandItem>>()
    private var userPriorities: Map<String, Int> = emptyMap()

    private fun publishItems(pluginId: String, items: List<IslandItem>) {
        latestItems[pluginId] = items
        items.forEach { it.userPriority = userPriorities[it.priorityGroup ?: pluginId] }
        controller.setItems(pluginId, items)
    }

    private fun resolvePriorities(): Map<String, Int> =
        IslandPriorityEntries.resolve(settings.getIslandPriorityOrder(), ProviderPriorities.entries(service, settings))

    private fun reloadPriorities() {
        userPriorities = resolvePriorities()
        applyVisibilityRules()
        latestItems.toMap().forEach { (id, items) -> publishItems(id, items) }
    }

    private val plugins: List<IslandPlugin> = listOf(
        CallPlugin(),
        TimeBatteryPlugin(),
        NotificationsPlugin(),
        ProgressPlugin(),
        MediaPlugin(),
        CalendarPlugin(),
        ConsciousGatePlugin(),
        FlashlightPlugin(),
        TimerPlugin(),
        SoundModePlugin(),
        AlarmPlugin(),
        RemoteProvidersPlugin(),
        CaffeinatePlugin(),
        TravelPlugin(),
        NavigationPlugin(),
        NetworkPlugin(),
        SignalPlugin(),
        HotspotPlugin(),
        DeviceStatePlugin(),
        StarlinkPlugin(),
        DevicesPlugin(),
        BriefPlugin(),
    )

    private var scope: CoroutineScope? = null
    private var geometry: CameraGeometry? = null
    private val spec = MutableStateFlow(IslandLayoutSpec())
    private val showRing = MutableStateFlow(false)

    private var isScreenOff = false
    private var isLandscape = false
    private var colorRevision by mutableIntStateOf(0)
    private var isFullscreenApp = false
    private var isShadeExpanded = false
    private var running = false
    private var foregroundPackage: String? = null
    private var textInputActive = false

    private val isWindowSuppressed get() = (isFullscreenApp && !settings.isIslandKeepInFullscreenEnabled()) ||
        if (settings.isFoldableDevice()) {
            settings.isIslandHiddenInCurrentOrientation()
        } else {
            isLandscape && !settings.isIslandKeepOnLandscapeEnabled()
        }
    private val isContentSuppressed: Boolean
        get() = isWindowSuppressed ||
            when (settings.getIslandShowWhen()) {
                SettingsRepository.ISLAND_SHOW_WHEN_ALWAYS -> false
                SettingsRepository.ISLAND_SHOW_WHEN_SCREEN_ON -> isScreenOff
                else -> isScreenOff || keyguardManager?.isKeyguardLocked == true
            } ||
            (settings.isIslandHideOnShadeEnabled() && isShadeExpanded)

    private val compactGestures = CompactGestureController(
        context = service,
        settings = settings,
        scope = { scope },
        openBrief = { openBrief() },
    )

    private val hiddenGestures = HiddenGestureDetector(
        context = service,
        gestures = { if (alwaysGesturesActive()) compactGestures else CompactGestures.None },
        onTap = { showDismissed() },
        onFeedback = { controller.setFeedbackActive(it) },
    )

    private fun alwaysGesturesActive() =
        settings.isIslandAlwaysGesturesEnabled() && !(settings.isIslandAlwaysGesturesPortraitOnlyEnabled() && isLandscape)

    private fun gesturesBlockedByOrientation() =
        settings.isIslandAlwaysGesturesEnabled() && settings.isIslandAlwaysGesturesPortraitOnlyEnabled() && isLandscape

    private fun syncGestureHitbox() {
        val duoTakesTap = settings.isDuoOnlyWhenIslandDismissed() &&
            !(settings.isFoldableDevice() && settings.isDuoHiddenInCurrentOrientation())
        val wanted = alwaysGesturesActive() || (controller.isDismissed && !duoTakesTap && !gesturesBlockedByOrientation())
        windowHost.setAlwaysGestures(running && wanted && !isContentSuppressed)
    }

    fun showDismissed() {
        mainHandler.post {
            if (isContentSuppressed) return@post
            if (!controller.restoreIsland()) openBriefIfEnabled()
        }
    }

    private val rejections = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val actions = object : IslandActions {
        override val rejections: Flow<Unit> get() = this@IslandCoordinator.rejections
        override val compactGestures: CompactGestures get() = this@IslandCoordinator.compactGestures
        override fun onTap(itemKey: String?) = controller.onTap(itemKey)
        override fun onLongPress(itemKey: String?) = controller.onLongPress(itemKey)
        override fun onCollapse() = controller.collapse()
        override fun onDismiss(): Boolean = controller.dismissFocused()
        override fun onDismissIsland() = controller.dismissIsland()
        override fun onInteraction() {
            pokeStillness()
            controller.onUserInteraction()
            val focused = controller.state.value.focusedKey
            plugins.forEach { it.onUserInteraction(focused) }
        }

        override fun onHold(held: Boolean) {
            mainHandler.removeCallbacks(holdTick)
            controller.setUserHold(held)
            onInteraction()
            if (held) mainHandler.postDelayed(holdTick, HOLD_TICK_MS)
        }

        override fun onTextInputChanged(active: Boolean) {
            textInputActive = active
            windowHost.setTextInput(active)
        }

        override fun onAdvance(): Boolean = controller.advanceFocused()

        override fun onExpandItem(itemKey: String) {
            controller.expand(itemKey)
        }

        override fun onOpenFocused() {
            controller.state.value.focused?.onOpen?.invoke()
            controller.collapse()
        }
    }

    private val powerSaveReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            pokeStillness()
            applyConfig()
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> isScreenOff = true
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> isScreenOff = false
                else -> return
            }
            if (!running) return
            applySuppression()
            applyVisibilityRules()
            plugins.forEach { it.onScreenStateChanged() }
        }
    }

    init {
        settings.registerOnSharedPreferenceChangeListener(this)
        isLandscape = service.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        service.registerReceiver(
            screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            },
        )
        service.registerReceiver(powerSaveReceiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        controller.fallbackTapKey = { BriefPlugin.ITEM_KEY.takeIf { settings.isIslandBriefEnabled() } }
        controller.opensOnExpandedTap = { it.key != BriefPlugin.ITEM_KEY && settings.isIslandTapToOpenExpandedEnabled() }
        controller.onStageChanged = { stage ->
            if (stage != IslandStage.Expanded) windowHost.setTextInput(false)
            windowHost.onStageChanged(stage)
            syncStatusBar()
            reportVisibility(stage != IslandStage.Hidden)
            (stage == IslandStage.Expanded).let { expanded ->
                if (expanded != lastExpanded) {
                    lastExpanded = expanded
                    onExpandedChanged?.invoke(expanded)
                }
            }
        }
        controller.onStateChanged = { state ->
            reportCameraOccupied(state.stage != IslandStage.Hidden && !(state.stage == IslandStage.Compact && state.arrangement.visibleItems.isEmpty()))
            publishSideLimits()
            reportDismissed(controller.isDismissed && state.stage == IslandStage.Hidden)
        }
        settings.setIslandPreviewRingEnabled(false)
        settings.setIslandPreviewStage(SettingsRepository.ISLAND_PREVIEW_STAGE_AUTO)
        updateState()
    }

    // Fires with true while the island has anything on screen
    var onVisibilityChanged: ((Boolean) -> Unit)? = null
    private var lastVisible = false

    var onExpandedChanged: ((Boolean) -> Unit)? = null
    private var lastExpanded = false

    var onCameraOccupiedChanged: ((Boolean) -> Unit)? = null
    private var lastCameraOccupied = false

    private fun reportCameraOccupied(occupied: Boolean) {
        if (occupied == lastCameraOccupied) return
        lastCameraOccupied = occupied
        onCameraOccupiedChanged?.invoke(occupied)
    }

    var onDismissedChanged: ((Boolean) -> Unit)? = null
    private var lastDismissed = false

    private fun reportDismissed(dismissed: Boolean) {
        if (dismissed == lastDismissed) return
        lastDismissed = dismissed
        syncGestureHitbox()
        onDismissedChanged?.invoke(dismissed)
    }

    private fun reportVisibility(visible: Boolean) {
        if (visible == lastVisible) return
        lastVisible = visible
        onVisibilityChanged?.invoke(visible)
    }

    fun openBrief() {
        mainHandler.post { expandBrief() }
    }

    private fun expandBrief() {
        if (controller.canExpand(BriefPlugin.ITEM_KEY)) controller.expand(BriefPlugin.ITEM_KEY) else rejections.tryEmit(Unit)
    }

    fun openBriefIfEnabled() {
        if (settings.isIslandBriefEnabled()) openBrief()
    }

    fun openHub() {
        mainHandler.post {
            val state = controller.state.value
            val hub = state.items[NotificationsPlugin.ITEM_KEY]?.takeIf { it.expanded != null }
            when {
                hub != null -> controller.expand(hub.key)
                settings.isIslandBriefEnabled() -> expandBrief()
            }
        }
    }

    fun updateState() {
        mainHandler.post {
            if (!settings.isIslandEnabled()) controller.restoreIsland()
            val shouldRun = settings.isIslandEnabled() && !ExternalIsland.active && !isWindowSuppressed
            if (shouldRun) start() else stop(animate = true)
            if (running) {
                applyConfig()
                applySuppression()
                plugins.forEach { it.refresh() }
            }
        }
    }

    private var autoExpandedAt = 0L

    private val stillRunnable = Runnable {
        val stage = controller.state.value.stage
        if (running && preferStill() && (stage == IslandStage.Compact || stage == IslandStage.Hidden)) {
            setStill(true)
        }
    }

    private fun preferStill(): Boolean =
        settings.isIslandPreferStillEnabled() || service.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true

    private fun pokeStillness() {
        mainHandler.removeCallbacks(stillRunnable)
        setStill(false)
        if (running && preferStill()) mainHandler.postDelayed(stillRunnable, IslandStillness.IDLE_MS)
    }

    private fun setStill(still: Boolean) {
        if (IslandStillness.set(still) && running) plugins.forEach { it.refresh() }
    }

    private val holdTick: Runnable = object : Runnable {
        override fun run() {
            val focused = controller.state.value.focusedKey
            plugins.forEach { it.onUserInteraction(focused) }
            mainHandler.postDelayed(this, HOLD_TICK_MS)
        }
    }

    private fun onOutsideTouch() {
        if (!running || !settings.isIslandDismissOnOutsideEnabled()) return
        if (textInputActive) return
        if (settings.getIslandPreviewStage() == SettingsRepository.ISLAND_PREVIEW_STAGE_EXPANDED) return
        if (controller.state.value.stage != IslandStage.Expanded) return
        if (controller.state.value.focusedKey?.let(controller.keepExpanded) == true) return
        if (SystemClock.uptimeMillis() - autoExpandedAt < OUTSIDE_DISMISS_GRACE_MS) return
        mainHandler.post { controller.collapse() }
    }

    private var pendingPackage: String? = null
    private val applyForegroundPackage = Runnable {
        val packageName = pendingPackage ?: return@Runnable
        if (isTransientPackage(packageName) || foregroundPackage == packageName) return@Runnable
        if (isExpandedCardOwner(packageName)) {
            pendingPackage = null
            return@Runnable
        }
        foregroundPackage = packageName
        IslandShade.close()
        applyOwnerAppHiding()
        onLauncher = packageName in launcherPackages
        applyVisibilityRules()
    }

    private fun isExpandedCardOwner(packageName: String): Boolean {
        val state = controller.state.value
        return state.stage == IslandStage.Expanded && state.focusedKey?.startsWith("$packageName:") == true
    }

    fun onForegroundPackage(packageName: String) {
        if (IslandShade.isOpen && packageName == service.packageName) return
        if (pendingPackage == packageName) return
        pendingPackage = packageName
        mainHandler.removeCallbacks(applyForegroundPackage)
        mainHandler.postDelayed(applyForegroundPackage, SETTLE_MS)
    }

    private var onLauncher = true

    private val launcherPackages: Set<String> by lazy {
        try {
            service.packageManager
                .queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
                .map { it.activityInfo.packageName }
                .filter { it != service.packageName }
                .toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun isTransientPackage(packageName: String): Boolean =
        packageName == "android" ||
            packageName == "com.android.systemui" ||
            (packageName == service.packageName && !OwnAppForeground.isVisible) ||
            packageName == Settings.Secure.getString(service.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')

    private fun applyVisibilityRules() {
        val entries = IslandPriorityEntries.entries(ProviderPriorities.entries(service, settings)).map { it.id to it.pluginIds } +
            (CALLS_ENTRY to setOf("call")) +
            (BriefPlugin.ITEM_KEY to setOf(BriefPlugin.ITEM_KEY))
        val launcherModes = HashMap<String, String>()
        val rotationModes = HashMap<String, String>()
        val lockModes = HashMap<String, String>()
        val chipOverrides = HashMap<String, Boolean>()
        entries.forEach { (entryId, groups) ->
            val launcher = settings.getIslandLauncherMode(entryId)
            val rotation = settings.getIslandRotationMode(entryId)
            val lock = settings.getIslandLockMode(entryId)
            val chip = settings.getIslandChipOverride(entryId)
            groups.forEach { group ->
                if (launcher != SettingsRepository.ISLAND_LAUNCHER_DEFAULT) launcherModes[group] = launcher
                if (rotation != SettingsRepository.ISLAND_ROTATION_DEFAULT) rotationModes[group] = rotation
                if (lock != SettingsRepository.ISLAND_LOCK_ALWAYS) lockModes[group] = lock
                if (chip != null) chipOverrides[group] = chip
            }
        }
        controller.setBubbledSources(IslandChips.bubbleable.filterTo(HashSet()) { settings.isIslandShowInBubble(it) })
        val briefOnly = if (settings.isIslandBriefEnabled()) {
            entries.filter { (entryId, _) -> settings.isIslandBriefOnly(entryId) }.flatMapTo(HashSet()) { it.second }
        } else {
            HashSet()
        }
        controller.setBriefOnlySources(briefOnly)
        val keyguardLocked = keyguardManager?.isKeyguardLocked == true
        controller.setVisibilityRules(
            onLauncher, isLandscape, launcherModes, rotationModes, chipOverrides,
            locked = isScreenOff || keyguardLocked,
            lockModes = lockModes,
            deviceLocked = keyguardLocked && keyguardManager?.isDeviceLocked != false,
        )
        mainHandler.removeCallbacks(lockPoll)
        if (running && keyguardLocked && !isScreenOff && SettingsRepository.ISLAND_LOCK_UNLOCKED_KEYGUARD in lockModes.values) {
            mainHandler.postDelayed(lockPoll, LOCK_POLL_MS)
        }
    }


    private fun applyUpdateOnly() {
        controller.setUpdateOnly(emptySet(), ProviderTrustStore(settings).showOnUpdate(), settings.getIslandPeekDurationMs())
    }

    private fun applyOwnerAppHiding() {
        if (settings.isIslandHideInOwnerAppEnabled()) {
            controller.setHiddenPackage(foregroundPackage)
            return
        }
        val sources = buildSet {
            if (settings.isIslandHideMediaInOwnerAppEnabled()) add(MediaPlugin.ID)
            if (settings.isIslandNavigationHideInAppEnabled()) add(NavigationPlugin.ID)
        }
        controller.setHiddenPackage(foregroundPackage.takeIf { sources.isNotEmpty() }, sources)
    }

    fun updateConsciousGateState() {
        EssentialsIslandService.refreshConsciousGate()
        mainHandler.post { plugins.filterIsInstance<ConsciousGatePlugin>().forEach { it.refresh() } }
    }

    private var pendingFullscreen = false
    private val applyFullscreen = Runnable {
        if (isFullscreenApp == pendingFullscreen) return@Runnable
        isFullscreenApp = pendingFullscreen
        updateState()
    }

    fun setFullscreen(fullscreen: Boolean) {
        mainHandler.post {
            if (pendingFullscreen == fullscreen) return@post
            pendingFullscreen = fullscreen
            mainHandler.removeCallbacks(applyFullscreen)
            when {
                isFullscreenApp == fullscreen -> Unit
                fullscreen -> applyFullscreen.run()
                else -> mainHandler.postDelayed(applyFullscreen, SETTLE_MS)
            }
        }
    }

    private var pendingShadeExpanded = false
    private val applyShadeExpanded = Runnable {
        if (isShadeExpanded == pendingShadeExpanded) return@Runnable
        isShadeExpanded = pendingShadeExpanded
        if (running) applySuppression()
    }

    fun setShadeExpanded(expanded: Boolean) {
        mainHandler.post {
            if (pendingShadeExpanded == expanded) return@post
            pendingShadeExpanded = expanded
            mainHandler.removeCallbacks(applyShadeExpanded)
            when {
                isShadeExpanded == expanded -> Unit
                expanded -> applyShadeExpanded.run()
                else -> mainHandler.postDelayed(applyShadeExpanded, SETTLE_MS)
            }
        }
    }

    fun onConfigurationChanged() {
        colorRevision++
        val landscape = service.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (landscape != isLandscape) {
            isLandscape = landscape
            applyVisibilityRules()
            updateState()
            syncGestureHitbox()
        } else if (running) {
            applyConfig()
        }
    }

    fun restart() {
        mainHandler.post {
            stop()
            updateState()
        }
    }

    fun onDestroy() {
        mainHandler.removeCallbacks(attachRetry)
        mainHandler.removeCallbacks(applyForegroundPackage)
        mainHandler.removeCallbacks(applyFullscreen)
        mainHandler.removeCallbacks(applyShadeExpanded)
        mainHandler.removeCallbacks(lockPoll)
        settings.unregisterOnSharedPreferenceChangeListener(this)
        try {
            service.unregisterReceiver(screenReceiver)
        } catch (_: Exception) {
        }
        try {
            service.unregisterReceiver(powerSaveReceiver)
        } catch (_: Exception) {
        }
        stop()
    }

    private var attachRetries = 0
    private val attachRetry = Runnable {
        if (!running && settings.isIslandEnabled() && !ExternalIsland.active && !isWindowSuppressed) start()
    }

    private fun scheduleAttachRetry() {
        if (attachRetries >= MAX_ATTACH_RETRIES) {
            attachRetries = 0
            return
        }
        attachRetries++
        mainHandler.removeCallbacks(attachRetry)
        mainHandler.postDelayed(attachRetry, ATTACH_RETRY_BASE_MS * attachRetries)
    }

    private val animationScaleObserver = object : android.database.ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = syncSystemAnimationScale()
    }

    private fun syncSystemAnimationScale() {
        IslandMotion.systemScale = Settings.Global.getFloat(service.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f).coerceIn(0.1f, 10f)
    }

    private fun start() {
        pendingStop?.let {
            mainHandler.removeCallbacks(it)
            pendingStop = null
            hiding = false
            applySuppression()
        }
        if (running) return
        running = true
        service.contentResolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, animationScaleObserver)
        revealing = true
        controller.setSuppressed(true)
        applyVisibilityRules()
        applyUpdateOnly()
        val newScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        scope = newScope
        newScope.launch {
            controller.state
                .map { Triple(it.stage, it.focusedKey, it.arrangement.visibleItems) }
                .distinctUntilChanged()
                .collect { pokeStillness() }
        }
        applyConfig()
        val geo = geometry ?: return
        windowHost.onOutsideTouch = ::onOutsideTouch
        windowHost.hiddenTouch = hiddenGestures::onTouch
        IslandShade.onOpenChanged = { open ->
            windowHost.onShadeOpenChanged()
            if (open) showShade() else shadeWindow.setInteractive(false)
        }
        val attached = windowHost.attach(geo) {
            val state by controller.state.collectAsState()
            IslandThemed { layoutSpec ->
                val ring by showRing.collectAsState()
                IslandRoot(
                    state, layoutSpec, actions, windowHost::onTargetBoundsChanged,
                    registerCollapseAnimator = { controller.collapseAnimator = it },
                    showCameraRing = ring,
                    cameraGeometry = geometry,
                )
            }
        }
        // Fails until the accessibility service is connected; onServiceConnected calls updateState() again.
        if (!attached) {
            running = false
            revealing = false
            newScope.cancel()
            scope = null
            scheduleAttachRetry()
            return
        }
        attachRetries = 0
        mainHandler.postDelayed(endReveal, REVEAL_DELAY_MS)
        val context = IslandPluginContext(
            service = service,
            settings = settings,
            scope = newScope,
            mainHandler = mainHandler,
            request = { request -> mainHandler.post { controller.handle(request) } },
            isContentSuppressed = { isContentSuppressed },
            currentStage = { controller.state.value.stage },
            focusedKey = { controller.state.value.focusedKey },
        )
        latestItems.clear()
        userPriorities = resolvePriorities()
        plugins.forEach { plugin ->
            plugin.start(context)
            newScope.launch { plugin.items.collect { publishItems(plugin.id, it) } }
        }
        newScope.launch {
            controller.state
                .map { it.stage to complicationCount(it) }
                .distinctUntilChanged()
                .collect { syncStatusBar() }
        }
        newScope.launch {
            controller.state
                .map { it.stage to it.focusedKey }
                .distinctUntilChanged()
                .collect { (stage, key) -> plugins.forEach { it.onFocusChanged(stage, key) } }
        }
        controller.onAutoExpand = { autoExpandedAt = SystemClock.uptimeMillis() }
        newScope.launch { IslandPreviewRequests.queue.collect { showQueuePreview() } }
        if (settings.isIslandSuppressSystemHeadsUpEnabled()) settings.applyHeadsUpSuppression(true)
        applyPreviewStage()
    }

    private val endQueuePreview = Runnable {
        controller.holdFocus = settings.getIslandPreviewStage() != SettingsRepository.ISLAND_PREVIEW_STAGE_AUTO
        controller.setItems(QUEUE_PREVIEW_SOURCE, emptyList())
    }

    private fun showQueuePreview() {
        mainHandler.post {
            if (!running) return@post
            mainHandler.removeCallbacks(endQueuePreview)
            val minimal = settings.isIslandLineStageEnabled() &&
                settings.getIslandNotifPeekStyle() == SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_MINIMAL
            val layout = when {
                !minimal -> QueuePreviewLayout.Peek
                !settings.isIslandSecondaryBubbleEnabled() -> QueuePreviewLayout.MinimalInline
                else -> QueuePreviewLayout.MinimalStack
            }
            controller.holdFocus = layout == QueuePreviewLayout.Peek
            controller.setItems(
                QUEUE_PREVIEW_SOURCE,
                listOf(
                    queuePreviewItem(
                        service.getString(R.string.island_preview_sample_title),
                        service.getString(R.string.island_preview_sample_text),
                        layout,
                    ),
                ),
            )
            val state = controller.state.value
            if (layout == QueuePreviewLayout.Peek) {
                if (state.focusedKey != QUEUE_PREVIEW_KEY || state.stage != IslandStage.Line) {
                    controller.collapseImmediately()
                    controller.peek(QUEUE_PREVIEW_KEY, 0L, force = true)
                }
            } else if (state.focusedKey == QUEUE_PREVIEW_KEY) {
                controller.collapseImmediately()
            }
            mainHandler.postDelayed(endQueuePreview, QUEUE_PREVIEW_HOLD_MS)
        }
    }

    private fun applyPreviewRing() {
        showRing.value = settings.isIslandPreviewRingEnabled()
    }

    private fun applyPreviewStage() {
        if (settings.getIslandPreviewStage() != SettingsRepository.ISLAND_PREVIEW_STAGE_AUTO) controller.restoreIsland()
        mainHandler.post {
            if (!running) return@post
            val stage = settings.getIslandPreviewStage()
            val locked = stage != SettingsRepository.ISLAND_PREVIEW_STAGE_AUTO
            controller.holdFocus = locked
            controller.setItems(PREVIEW_SOURCE, if (locked) listOf(previewItem()) else emptyList())
            controller.collapseImmediately()
            when (stage) {
                SettingsRepository.ISLAND_PREVIEW_STAGE_PEEK -> controller.peek(PREVIEW_KEY, 0L, force = true)
                SettingsRepository.ISLAND_PREVIEW_STAGE_EXPANDED -> {
                    val hasBrief = controller.state.value.items[BriefPlugin.ITEM_KEY]?.expanded != null
                    controller.expand(if (hasBrief) BriefPlugin.ITEM_KEY else PREVIEW_KEY)
                }
            }
        }
    }

    private fun previewItem() = IslandItem(
        key = PREVIEW_KEY,
        priority = IslandPriority.NOTIFICATION,
        placement = CompactPlacement.Dynamic,
        compact = listOf(CompactCell("preview.icon") { IslandIcon(R.drawable.rounded_notifications_unread_24, size = 18.dp) }),
        line = LineContent(
            icon = { IslandIcon(R.drawable.rounded_notifications_unread_24, size = 24.dp) },
            start = service.getString(R.string.island_preview_sample_title),
            end = service.getString(R.string.island_preview_sample_text),
        ),
        expanded = ExpandedContent { scope ->
            Column(
                Modifier
                    .padding(scope.spec.expandedOutset)
                    .padding(horizontal = 20.dp)
                    .padding(top = scope.spec.expandedTopPadding + scope.spec.compactHeight, bottom = scope.spec.expandedBottomPadding),
            ) {
                TranslatableText(R.string.island_preview_sample_title, style = MaterialTheme.typography.titleMedium)
                TranslatableText(R.string.island_preview_sample_text, style = MaterialTheme.typography.bodyMedium)
            }
        },
        compactVisible = false,
    )

    private enum class QueuePreviewLayout { Peek, MinimalInline, MinimalStack }

    private fun queuePreviewItem(title: String, text: String, layout: QueuePreviewLayout): IslandItem {
        fun icon(key: String, current: Boolean = false) = StackIcon(key, current = current) { size ->
            IslandIcon(R.drawable.rounded_notifications_unread_24, size = size * 0.7f)
        }
        val waiting = listOf(icon("$QUEUE_PREVIEW_KEY.1"), icon("$QUEUE_PREVIEW_KEY.2"))
        val iconCell = CompactCell("preview.queue.icon") { IslandIcon(R.drawable.rounded_notifications_unread_24, size = 18.dp) }
        val queueCell = CompactCell("preview.queue.stack") {
            IslandStackOverlap(waiting, 22.dp)
        }
        return IslandItem(
            key = QUEUE_PREVIEW_KEY,
            priority = IslandPriority.NOTIFICATION,
            placement = CompactPlacement.Dynamic,
            compact = if (layout == QueuePreviewLayout.MinimalInline) listOf(queueCell, iconCell) else listOf(iconCell),
            line = LineContent(
                icon = { IslandIcon(R.drawable.rounded_notifications_unread_24, size = 24.dp) },
                start = title,
                end = text,
            ),
            compactVisible = layout != QueuePreviewLayout.Peek,
            sideBubble = if (layout == QueuePreviewLayout.MinimalStack) {
                SideBubble(priority = SideBubblePriority.NOTIFICATION, onOpen = {}, icons = waiting)
            } else {
                null
            },
            stack = listOf(icon(QUEUE_PREVIEW_KEY, current = true)) + waiting,
            queued = waiting,
        )
    }

    private var revealing = false
    private var hiding = false
    private var pendingStop: Runnable? = null
    private val endReveal = Runnable {
        revealing = false
        applySuppression()
    }

    private fun stop(animate: Boolean = false) {
        if (!running) return
        if (animate) {
            if (pendingStop != null) return
            hiding = true
            applySuppression()
            val task = Runnable {
                pendingStop = null
                hiding = false
                stop()
            }
            pendingStop = task
            mainHandler.postDelayed(task, IslandMotion.HIDE_BUBBLE_MS + IslandMotion.SQUASH_MS + HIDE_SETTLE_MS)
            return
        }
        mainHandler.removeCallbacks(endReveal)
        mainHandler.removeCallbacks(stillRunnable)
        IslandStillness.set(false)
        revealing = false
        runCatching { service.contentResolver.unregisterContentObserver(animationScaleObserver) }
        running = false
        controller.holdFocus = false
        controller.setItems(PREVIEW_SOURCE, emptyList())
        mainHandler.removeCallbacks(endQueuePreview)
        controller.setItems(QUEUE_PREVIEW_SOURCE, emptyList())
        plugins.forEach {
            it.stop()
            controller.setItems(it.id, emptyList())
        }
        scope?.cancel()
        scope = null
        mainHandler.removeCallbacks(widthRelayout)
        mainHandler.removeCallbacks(holdTick)
        controller.setUserHold(false)
        CompactCellWidths.onChange = null
        controller.compactCellWidth = { 1f }
        controller.compactBubbleWidth = { cells, _ -> cells.toFloat() }
        CompactSideLimits.set(Int.MAX_VALUE, Int.MAX_VALUE)
        windowHost.detach()
        IslandShade.onOpenChanged = null
        shadeWindow.dismiss()
        reportVisibility(false)
        reportCameraOccupied(false)
        IslandStatusBarHider.restore(service)
        if (settings.isIslandSuppressSystemHeadsUpEnabled()) settings.applyHeadsUpSuppression(false)
    }

    @Composable
    private fun IslandThemed(darkTheme: Boolean = true, content: @Composable (IslandLayoutSpec) -> Unit) {
        val layoutSpec by spec.collectAsState()
        val revision = colorRevision
        val colors =
            remember(revision, darkTheme) {
                when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                        if (darkTheme) dynamicDarkColorScheme(service) else dynamicLightColorScheme(service)
                    darkTheme -> darkColorScheme()
                    else -> lightColorScheme()
                }
            }
        MaterialTheme(colorScheme = colors, typography = islandTypography()) {
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(base.density, base.fontScale * layoutSpec.fontScale),
            ) {
                content(layoutSpec)
            }
        }
    }

    private fun showShade() {
        val layout = spec.value
        val windowTop = layout.surfaceTop
        val topPx = (windowTop.value * service.resources.displayMetrics.density).roundToInt()
        val darkTheme = when (settings.getIslandShadeTheme()) {
            SettingsRepository.ISLAND_SHADE_THEME_LIGHT -> false
            SettingsRepository.ISLAND_SHADE_THEME_AUTO ->
                (service.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            else -> true
        }
        shadeWindow.show(topPx) {
            IslandThemed(darkTheme = darkTheme) { layoutSpec ->
                IslandShadeLayer(layoutSpec, windowTop, ::shadeAnchor, onExited = shadeWindow::dismissWhenClosed)
            }
        }
    }

    private fun shadeAnchor(): androidx.compose.ui.geometry.Rect {
        val geo = geometry ?: return androidx.compose.ui.geometry.Rect.Zero
        val state = controller.state.value
        val shown = state.stage != IslandStage.Hidden && !(state.stage == IslandStage.Compact && state.arrangement.visibleItems.isEmpty())
        val surface = IslandSurfaceBridge.bounds
        if (shown && surface != null && surface.width() > 0f) {
            val offsetX = islandDrawViewport(geo).left
            return androidx.compose.ui.geometry.Rect(surface.left + offsetX, surface.top, surface.right + offsetX, surface.bottom)
        }
        val radius = geo.diameter / 2f
        val centerY = geo.surfaceTop + geo.compactHeight / 2f
        return androidx.compose.ui.geometry.Rect(geo.centerX - radius, centerY - radius, geo.centerX + radius, centerY + radius)
    }

    private fun applyConfig() {
        val powerSaving = service.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
        val transparent = !powerSaving && settings.isIslandTransparencyEnabled()
        val geo = CameraGeometryResolver.resolve(service, wm, settings)
        geometry = geo
        val density = service.resources.displayMetrics.density
        val screenWidthDp = geo.screenWidth / density
        val slotDp = geo.cameraSlotWidth / density
        val available = when (geo.anchor) {
            CameraAnchor.Center -> screenWidthDp - 16f
            CameraAnchor.Start -> screenWidthDp - (geo.centerX / density - slotDp / 2f) - 8f
            CameraAnchor.End -> geo.centerX / density + slotDp / 2f - 8f
        }.coerceAtLeast(slotDp * 3f)
        val alwaysBond = settings.isIslandAlwaysBondEnabled()
        val flatExpanded = !geo.hasCamera && settings.isIslandBondEdgeEnabled()
        val scale = if (flatExpanded) 1f else settings.getIslandExpandedScale().coerceIn(1f, 1.3f)
        val lineWidth = minOf(settings.getIslandMaxWidth(), available)
        val peekWidth = settings.getIslandPeekWidth().takeIf { it > 0f }?.let { minOf(it, lineWidth) } ?: lineWidth
        val expandedWidth = minOf(settings.getIslandExpandedWidth(), available / scale)
        val iconCustomMode = settings.getString(SettingsRepository.KEY_ISLAND_ICON_COLOR_MODE, null) == SettingsRepository.ISLAND_ICON_COLOR_CUSTOM
        val iconMaterialYou = settings.getBoolean(SettingsRepository.KEY_ISLAND_ICON_MATERIAL_YOU, true)
        IslandMotion.speed = settings.getIslandAnimationSpeed().coerceIn(0.5f, 1.5f)
        IslandMotion.bounce = settings.getIslandAnimationBounce().coerceIn(0f, 1f)
        syncSystemAnimationScale()
        spec.value = IslandLayoutSpec(
            cameraDiameter = (geo.diameter / density).dp,
            cameraGap = (geo.gap / density).dp,
            contentGap = (geo.contentGap / density).dp,
            verticalGap = (geo.verticalGap / density).dp,
            surfaceTop = (geo.surfaceTop / density).dp,
            lineWidth = lineWidth.dp,
            peekWidth = peekWidth.dp,
            expandedWidth = expandedWidth.dp,
            expandedCorner = settings.getIslandExpandedRoundness().dp,
            expandedPadding = settings.getIslandExpandedPadding().dp,
            expandedTopPadding = settings.getIslandExpandedTopPadding().dp,
            expandedOffsetY = settings.getIslandExpandedOffsetY().coerceIn(0f, 120f).dp,
            expandedBottomPadding = settings.getIslandExpandedBottomPadding().dp,
            expandedScale = scale,
            carouselScale = settings.getIslandCarouselScale().coerceIn(0.6f, 1.6f),
            fontScale = settings.getIslandFontScale().coerceIn(0.8f, 1.3f),
            expandedOutset = (expandedWidth * (scale - 1f) / 2f).dp,
            cameraAnchor = geo.anchor,
            cameraPresence = if (geo.hasSlot) 1f else 0f,
            landscape = isLandscape,
            bondEdge = alwaysBond || (!geo.hasCamera && settings.isIslandBondEdgeEnabled()),
            swipeDismiss = settings.isIslandDismissibleEnabled(),
            bondKeepGap = alwaysBond && geo.hasSlot && settings.isIslandBondKeepGapEnabled(),
            bondRemoveGap = alwaysBond && geo.hasSlot && !settings.isIslandBondKeepGapEnabled(),
            bondScale = settings.getIslandBondScale(),
            bondFlatExpanded = flatExpanded,
            balanceCompact = settings.isIslandBalanceCompactEnabled(),
            dismissDown = settings.getIslandDismissDirection() == SettingsRepository.ISLAND_DISMISS_DOWN,
            gestureHints = settings.isIslandGestureHintsEnabled(),
            neuralExpressive = transparent && settings.isIslandNeuralExpressiveEnabled(),
            neuralExpressiveAlways = settings.isIslandNeuralExpressiveAlwaysEnabled(),
            glowIntensity = if (settings.isIslandShowGlowEnabled()) settings.getIslandGlowIntensity().coerceIn(0f, 2f) else 0f,
            glowSize = settings.getIslandGlowSize().coerceIn(0.25f, 2f),
            glowColor = if (settings.isIslandGlowDynamicEnabled()) null else {
                runCatching { Color(AndroidColor.parseColor(settings.getIslandGlowColor())) }.getOrNull()
            },
            transparency = transparent,
            backdropBlur = transparent && settings.isIslandBackdropBlurEnabled(),
            backdropBlurRadius = settings.getIslandBackdropBlurRadius().coerceIn(5f, 120f).dp,
            transparencyIntensity = settings.getIslandTransparencyIntensity().coerceIn(0.25f, 5f),
            progressiveBlur = transparent && !powerSaving && settings.isIslandProgressiveBlurEnabled(),
            maxExpandedHeight = if (isLandscape) ((geo.screenHeight - geo.surfaceTop) / density - 12f).dp else Dp.Unspecified,
            outlineColor = if (settings.isIslandBorderOutlineEnabled()) {
                runCatching { Color(AndroidColor.parseColor(settings.getIslandBorderOutlineColor())) }
                    .getOrElse { Color(AndroidColor.parseColor(SettingsRepository.ISLAND_BORDER_OUTLINE_DEFAULT_COLOR)) }
            } else {
                null
            },
            outlineDynamic = settings.isIslandBorderOutlineDynamicEnabled(),
            outlineThickness = settings.getIslandBorderOutlineThickness().coerceIn(0.5f, 5f).dp,
            outlineHiddenWhenExpanded = settings.isIslandBorderOutlineHiddenWhenExpanded(),
            shadow = settings.isIslandShadowEnabled(),
            shadowBlur = settings.getIslandShadowBlur().coerceIn(0f, 48f).dp,
            shadowSpread = settings.getIslandShadowSpread().coerceIn(0f, 24f).dp,
            shadowOffsetY = settings.getIslandShadowOffsetY().coerceIn(-8f, 16f).dp,
            shadowOpacity = settings.getIslandShadowOpacity().coerceIn(0.1f, 1f),
            shadowDynamic = settings.isIslandShadowDynamicEnabled(),
            shadowInvertDark = settings.isIslandShadowInvertDarkEnabled(),
            shadowWhen = settings.getIslandShadowWhen(),
            pulseShadow = settings.isIslandPulseShadowEnabled(),
            pulseBlur = settings.getIslandPulseShadowBlur().coerceIn(0f, 48f).dp,
            pulseSpread = settings.getIslandPulseShadowSpread().coerceIn(0f, 24f).dp,
            pulseOffsetY = settings.getIslandPulseShadowOffsetY().coerceIn(-8f, 16f).dp,
            pulseOpacity = settings.getIslandPulseShadowOpacity().coerceIn(0.1f, 1f),
            pulseDurationMs = settings.getIslandPulseShadowDurationMs().coerceIn(300f, 4000f).toInt(),
            queueInline = !settings.isIslandSecondaryBubbleEnabled(),
            bubbleOnRight = settings.getIslandSecondaryBubbleSide() == SettingsRepository.ISLAND_CAMERA_POSITION_RIGHT,
            splitBubbles = settings.isIslandSecondaryBubbleEnabled() && settings.isIslandSecondaryBubbleSplitEnabled(),
            iconColorCustom = if (iconCustomMode && !iconMaterialYou) {
                runCatching {
                    Color(AndroidColor.parseColor(settings.getString(SettingsRepository.KEY_ISLAND_ICON_COLOR_CUSTOM, null) ?: "#FFFFFF"))
                }.getOrDefault(Color.White)
            } else {
                null
            },
            iconDynamic = !iconCustomMode,
            themedText = settings.getBoolean(SettingsRepository.KEY_ISLAND_THEMED_TEXT, false),
            chips = true,
            iconMaterialYou = iconMaterialYou,
        )
        windowHost.maxWidthPx = (maxOf(lineWidth, expandedWidth * scale) * density).toInt()
        windowHost.updateGeometry(geo)
        controller.lineStageEnabled = settings.isIslandLineStageEnabled()
        controller.inlinePeekEnabled = settings.isIslandInlinePeekEnabled()
        controller.maxCells = settings.getIslandMaxItems() * 2
        compactMaxWidthPx = (lineWidth * density).toInt()
        applyStatusBarAwareWidth()
        controller.balanceCompact = settings.isIslandBalanceCompactEnabled()
        controller.persistentOrder = settings.isIslandPersistentOrderEnabled()
        controller.secondaryBubbleEnabled = settings.isIslandSecondaryBubbleEnabled()
        controller.secondaryBubbleMax = settings.getIslandNotifHubIcons()
        controller.expandedBubbles = settings.isIslandLiveUpdatesExpandedEnabled()
        controller.bubbleOnRight = settings.getIslandSecondaryBubbleSide() == SettingsRepository.ISLAND_CAMERA_POSITION_RIGHT
        controller.splitBubbles = settings.isIslandSecondaryBubbleSplitEnabled()
        controller.liveByPriority = settings.getIslandLiveOrder() == SettingsRepository.ISLAND_LIVE_ORDER_PRIORITY
        controller.swipeSwitch = settings.isIslandSwipeSwitchBubblesEnabled()
        controller.relayout()
        controller.expandedTimeoutMs = settings.getIslandExpandedTimeoutMs()
        controller.keepExpanded = {
            (it == MediaPlugin.ITEM_KEY && settings.isIslandMediaKeepExpandedEnabled()) ||
                (it == BriefPlugin.ITEM_KEY && settings.getBoolean(SettingsRepository.KEY_ISLAND_BRIEF_KEEP_EXPANDED, false)) ||
                controller.holdsExpanded(it)
        }
        applyPreviewRing()
    }

    private var statusBarEdges: StatusBarLayoutUtil.Edges? = null
    private var pendingStatusBarEdges: StatusBarLayoutUtil.Edges? = null

    private fun StatusBarLayoutUtil.Edges?.closeTo(other: StatusBarLayoutUtil.Edges?): Boolean {
        if (this == null || other == null) return this == other
        val tolerance = (STATUS_BAR_TOLERANCE_DP * service.resources.displayMetrics.density).toInt()
        fun near(a: Int?, b: Int?) = if (a == null || b == null) a == b else abs(a - b) <= tolerance
        return near(startContentEnd, other.startContentEnd) && near(endContentStart, other.endContentStart)
    }

    private var statusBarPollJob: Job? = null

    private fun startStatusBarPoll() {
        statusBarPollJob = scope?.launch {
            while (isActive) {
                pollStatusBar()
                delay(STATUS_BAR_POLL_MS)
            }
        }
    }

    private suspend fun pollStatusBar() {
        val stage = controller.state.value.stage
        if (stage != IslandStage.Compact && stage != IslandStage.Hidden) return
        val ignoreNotifications = settings.isIslandStatusBarIgnoreNotificationsEnabled()
        val edges = withContext(Dispatchers.IO) { StatusBarLayoutUtil.edges(service, ignoreNotifications) }
        val stable = edges.closeTo(pendingStatusBarEdges)
        pendingStatusBarEdges = edges
        if (stable && !edges.closeTo(statusBarEdges)) {
            statusBarEdges = edges
            controller.relayout()
            publishSideLimits()
        }
    }

    private fun applyStatusBarAwareWidth() {
        statusBarPollJob?.cancel()
        controller.compactFits = ::fitsCompactWidth
        controller.compactCellWidth = ::compactCellUnits
        controller.compactBubbleWidth = { cells, split ->
            val extent = if (split) CompactCellWidths.splitBubbleExtent else CompactCellWidths.bubbleExtent
            maxOf(cells.toFloat(), ((extent / compactCellUnitPx().coerceAtLeast(1f)) * 4f).roundToInt() / 4f)
        }
        CompactCellWidths.onChange = {
            mainHandler.removeCallbacks(widthRelayout)
            mainHandler.post(widthRelayout)
        }
        if (!settings.isIslandStatusBarAwareWidthEnabled()) {
            statusBarEdges = null
            pendingStatusBarEdges = null
            publishSideLimits()
            return
        }
        publishSideLimits()
        StatusBarLayoutUtil.ensureFlags(service)
        startStatusBarPoll()
    }

    private var compactMaxWidthPx = Int.MAX_VALUE

    private fun sideRooms(): Pair<Int, Int> {
        val geo = geometry ?: return Int.MAX_VALUE to Int.MAX_VALUE
        val slot = geo.cameraSlotWidth.toInt()
        val maxSide = if (compactMaxWidthPx == Int.MAX_VALUE) Int.MAX_VALUE else when (geo.anchor) {
            CameraAnchor.Center -> (compactMaxWidthPx - slot) / 2
            else -> compactMaxWidthPx - slot
        }.coerceAtLeast(0)
        var left = maxSide
        var right = maxSide
        statusBarEdges?.let { edges ->
            val margin = (STATUS_BAR_MARGIN_DP * service.resources.displayMetrics.density).toInt()
            val half = geo.cameraSlotWidth / 2f
            edges.startContentEnd?.let { left = minOf(left, ((geo.centerX - half).toInt() - it - margin).coerceAtLeast(0)) }
            edges.endContentStart?.let { right = minOf(right, (it - (geo.centerX + half).toInt() - margin).coerceAtLeast(0)) }
        }
        return left to right
    }

    private fun publishSideLimits() {
        val (left, right) = sideRooms()
        val mirrored = geometry?.anchor == CameraAnchor.Center && controller.state.value.sideBubble == null && controller.state.value.splitBubble == null && settings.isIslandBalanceCompactEnabled()
        if (mirrored) {
            val both = minOf(left, right)
            CompactSideLimits.set(both, both)
        } else {
            CompactSideLimits.set(left, right)
        }
    }

    private val widthRelayout = Runnable { controller.relayout() }

    private fun compactCellUnitPx(): Float = geometry?.let { it.contentSize + it.contentGap } ?: 0f

    private fun compactCellUnits(key: String): Float {
        val px = CompactCellWidths.get(key) ?: return 1f
        if (px == 0) return 0f
        val unit = compactCellUnitPx().takeIf { it > 0f } ?: return 1f
        return (((px + (geometry?.contentGap ?: 0f)) / unit) * 4f).roundToInt() / 4f
    }

    private fun fitsCompactWidth(before: List<String>, after: List<String>, leftHub: Float, rightHub: Float, growing: Boolean): Int? {
        val geo = geometry ?: return 0
        val density = service.resources.displayMetrics.density
        val cell = geo.contentSize.toInt()
        val spacing = geo.contentGap.toInt()
        val inset = geo.edgeInset.toInt()
        fun need(keys: List<String>, hub: Float): Int =
            if (keys.isEmpty() && hub <= 0f) 0 else keys.sumOf { CompactCellWidths.get(it) ?: cell } + spacing * keys.size + inset +
                if (hub > 0f) (geo.compactHeight * hub).roundToInt() + spacing else 0
        val slack = if (growing) (GROW_SLACK_DP * density).toInt() else 0
        val (leftRoom, rightRoom) = sideRooms()
        val left = if (leftRoom == Int.MAX_VALUE) leftRoom else leftRoom - slack
        val right = if (rightRoom == Int.MAX_VALUE) rightRoom else rightRoom - slack
        val needLeft = need(before, leftHub)
        val needRight = need(after, rightHub)
        if (needLeft > left || needRight > right) return null
        val symmetric = geo.anchor == CameraAnchor.Center && leftHub > 0f && rightHub > 0f &&
            settings.isIslandSecondaryBubbleEnabled() && settings.isIslandSecondaryBubbleSplitEnabled()
        if (symmetric) {
            val bodyLeft = need(before, 0f)
            val bodyRight = need(after, 0f)
            val body = maxOf(bodyLeft, bodyRight)
            if (body + (needLeft - bodyLeft) > left || body + (needRight - bodyRight) > right) return null
        }
        val mirrored = geo.anchor == CameraAnchor.Center && leftHub <= 0f && rightHub <= 0f && settings.isIslandBalanceCompactEnabled()
        if (mirrored && maxOf(needLeft, needRight) > minOf(left, right)) return null
        return maxOf(needLeft, needRight)
    }

    private var lastContentSuppressed = false

    private fun applySuppression() {
        val contentSuppressed = isContentSuppressed
        if (contentSuppressed != lastContentSuppressed) {
            lastContentSuppressed = contentSuppressed
            plugins.forEach { it.onSuppressionChanged(contentSuppressed) }
        }
        controller.setSuppressed(contentSuppressed || revealing || hiding)
        windowHost.setInteractionsDisabled(
            isFullscreenApp && settings.isIslandKeepInFullscreenEnabled() && settings.isIslandDisableInteractionsInFullscreenEnabled(),
        )
        syncGestureHitbox()
    }

    private fun complicationCount(state: IslandUiState): Int =
        state.arrangement.visibleItems.count { state.items[it]?.placement == CompactPlacement.Dynamic } +
            listOfNotNull(state.sideBubble, state.splitBubble).size

    private fun syncStatusBar() {
        val dynamic = settings.getBoolean(SettingsRepository.KEY_ISLAND_DYNAMIC_HIDE_STATUS_BAR, false)
        val compact = settings.getBoolean(SettingsRepository.KEY_ISLAND_COMPACT_HIDE_STATUS_BAR, false)
        val selective = settings.getBoolean(SettingsRepository.KEY_ISLAND_HIDE_ICONS_ENABLED, false)
        if (!dynamic && !compact && !selective) {
            IslandStatusBarHider.restore(service)
            return
        }
        val state = controller.state.value
        val peekOrExpanded = dynamic && (state.stage == IslandStage.Line || state.stage == IslandStage.Expanded)
        val crowdedCompact = compact && state.stage == IslandStage.Compact && complicationCount(state) >= 2
        val flags = mutableSetOf<String>()
        if (peekOrExpanded || crowdedCompact) {
            flags += StatusBarManager.FLAG_SYSTEM_ICONS
            flags += StatusBarManager.FLAG_NOTIFICATION_ICONS
            flags += StatusBarManager.FLAG_CLOCK
        }
        if (selective && state.stage != IslandStage.Hidden) {
            settings.getIslandHideIcons().forEach {
                when (it) {
                    SettingsRepository.ISLAND_HIDE_ICON_SYSTEM -> flags += StatusBarManager.FLAG_SYSTEM_ICONS
                    SettingsRepository.ISLAND_HIDE_ICON_NOTIFICATIONS -> flags += StatusBarManager.FLAG_NOTIFICATION_ICONS
                    SettingsRepository.ISLAND_HIDE_ICON_CLOCK -> flags += StatusBarManager.FLAG_CLOCK
                }
            }
        }
        IslandStatusBarHider.applyFlags(service, flags)
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        key ?: return
        val baseKey = key.substringBefore('@')
        if (VISIBILITY_PREFIXES.any { baseKey.startsWith(it) }) applyVisibilityRules()
        when (baseKey) {
            SettingsRepository.KEY_ISLAND_ENABLED, SettingsRepository.KEY_ISLAND_KEEP_ON_LANDSCAPE,
            SettingsRepository.KEY_ISLAND_KEEP_IN_FULLSCREEN, SettingsRepository.KEY_ISLAND_DISABLE_INTERACTIONS_IN_FULLSCREEN -> updateState()
            SettingsRepository.KEY_ISLAND_HIDE_PORTRAIT,
            SettingsRepository.KEY_ISLAND_HIDE_LANDSCAPE -> updateState()
            SettingsRepository.KEY_ISLAND_ALWAYS_GESTURES, SettingsRepository.KEY_ISLAND_ALWAYS_GESTURES_PORTRAIT_ONLY, SettingsRepository.KEY_DUO_ENABLED,
            SettingsRepository.KEY_DUO_SHOW_WHEN_ISLAND_DISMISSED, SettingsRepository.KEY_DUO_ISLAND_COMBINED -> syncGestureHitbox()
            SettingsRepository.KEY_ISLAND_DISMISSIBLE -> {
                if (!settings.isIslandDismissibleEnabled()) controller.restoreIsland()
                if (running) applyConfig()
                syncGestureHitbox()
            }
            SettingsRepository.KEY_ISLAND_PREFER_STILL -> pokeStillness()
            SettingsRepository.KEY_ISLAND_PRIORITY_ORDER, SettingsRepository.KEY_ISLAND_PROVIDERS -> if (running) reloadPriorities()
            SettingsRepository.KEY_ISLAND_DYNAMIC_HIDE_STATUS_BAR, SettingsRepository.KEY_ISLAND_COMPACT_HIDE_STATUS_BAR,
            SettingsRepository.KEY_ISLAND_HIDE_ICONS_ENABLED, SettingsRepository.KEY_ISLAND_HIDE_ICONS -> syncStatusBar()
            SettingsRepository.KEY_ISLAND_HIDE_WHEN_SCREEN_OFF, SettingsRepository.KEY_ISLAND_SHOW_WHEN -> applySuppression()
            SettingsRepository.KEY_ISLAND_HIDE_IN_OWNER_APP, SettingsRepository.KEY_ISLAND_HIDE_MEDIA_IN_OWNER_APP,
            SettingsRepository.KEY_ISLAND_NAVIGATION_HIDE_IN_APP -> applyOwnerAppHiding()
            in LAUNCHER_ONLY_KEYS, SettingsRepository.KEY_ISLAND_PROVIDERS_LAUNCHER_ONLY -> applyVisibilityRules()
            SettingsRepository.KEY_ISLAND_PROVIDERS_ON_UPDATE, SettingsRepository.KEY_ISLAND_PEEK_DURATION_MS -> applyUpdateOnly()
            SettingsRepository.KEY_ISLAND_HIDE_ON_SHADE -> applySuppression()
            SettingsRepository.KEY_ISLAND_PREVIEW_RING -> if (running) applyPreviewRing()
            SettingsRepository.KEY_ISLAND_PREVIEW_STAGE -> applyPreviewStage()
            SettingsRepository.KEY_ISLAND_SUPPRESS_SYSTEM_HEADS_UP ->
                if (running) settings.applyHeadsUpSuppression(settings.isIslandSuppressSystemHeadsUpEnabled())
            in CONFIG_KEYS -> if (running) applyConfig()
        }
        if (running) {
            plugins.filter { key in it.settingKeys }.forEach { it.refresh() }
            NotificationListener.instance?.refreshProgressNow()
        }
    }

    private companion object {
        const val REVEAL_DELAY_MS = 160L
        const val OUTSIDE_DISMISS_GRACE_MS = 1000L
        const val HIDE_SETTLE_MS = 700L
        const val SETTLE_MS = 300L
        const val MAX_ATTACH_RETRIES = 4
        const val ATTACH_RETRY_BASE_MS = 60L
        const val HOLD_TICK_MS = 1000L
        private const val LOCK_POLL_MS = 300L
        const val PREVIEW_SOURCE = "preview"
        const val PREVIEW_KEY = "preview.sample"
        const val QUEUE_PREVIEW_SOURCE = "preview.queue"
        const val QUEUE_PREVIEW_KEY = "preview.queue.sample"
        const val QUEUE_PREVIEW_HOLD_MS = 5000L
        const val CALLS_ENTRY = "calls"
        val LAUNCHER_ONLY_KEYS = setOf(
            SettingsRepository.KEY_ISLAND_TIME_BATTERY_LAUNCHER_ONLY,
            SettingsRepository.KEY_ISLAND_CALENDAR_LAUNCHER_ONLY,
            SettingsRepository.KEY_ISLAND_ALARM_LAUNCHER_ONLY,
        )
        val VISIBILITY_PREFIXES = listOf(
            SettingsRepository.KEY_ISLAND_LAUNCHER_MODE_PREFIX,
            SettingsRepository.KEY_ISLAND_ROTATION_MODE_PREFIX,
            SettingsRepository.KEY_ISLAND_LOCK_MODE_PREFIX,
            SettingsRepository.KEY_ISLAND_CHIP_PREFIX,
            SettingsRepository.KEY_ISLAND_BRIEF_ONLY_PREFIX,
            SettingsRepository.KEY_ISLAND_BRIEF_ENABLED,
            SettingsRepository.KEY_ISLAND_BUBBLE_PREFIX,
        )
        val CONFIG_KEYS = setOf(
            SettingsRepository.KEY_ISLAND_NOTIF_THEMED_BUBBLE,
            SettingsRepository.KEY_ISLAND_SECONDARY_BUBBLE_SIDE,
            SettingsRepository.KEY_ISLAND_SECONDARY_BUBBLE_SPLIT,
            SettingsRepository.KEY_ISLAND_LIVE_ORDER,
            SettingsRepository.KEY_ISLAND_SWIPE_SWITCH_BUBBLES,
            SettingsRepository.KEY_ISLAND_LIVE_UPDATES_EXPANDED,
            SettingsRepository.KEY_ISLAND_SECONDARY_BUBBLE,
            SettingsRepository.KEY_ISLAND_USE_AUTO_DETECT,
            SettingsRepository.KEY_ISLAND_CAMERA_OFFSET_X,
            SettingsRepository.KEY_ISLAND_CAMERA_OFFSET_Y,
            SettingsRepository.KEY_ISLAND_CAMERA_SIZE,
            SettingsRepository.KEY_ISLAND_MAX_WIDTH,
            SettingsRepository.KEY_ISLAND_PEEK_WIDTH,
            SettingsRepository.KEY_ISLAND_INLINE_PEEK,
            SettingsRepository.KEY_ISLAND_CUTOUT_GAP,
            SettingsRepository.KEY_ISLAND_CAMERA_GAP_ENABLED,
            SettingsRepository.KEY_ISLAND_PADDING_AROUND,
            SettingsRepository.KEY_ISLAND_EXPANDED_WIDTH,
            SettingsRepository.KEY_ISLAND_ICON_COLOR_MODE,
            SettingsRepository.KEY_ISLAND_ICON_COLOR_CUSTOM,
            SettingsRepository.KEY_ISLAND_ICON_MATERIAL_YOU,
            SettingsRepository.KEY_ISLAND_THEMED_TEXT,
            SettingsRepository.KEY_ISLAND_BORDER_OUTLINE_ENABLED,
            SettingsRepository.KEY_ISLAND_BORDER_OUTLINE_COLOR,
            SettingsRepository.KEY_ISLAND_BORDER_OUTLINE_DYNAMIC,
            SettingsRepository.KEY_ISLAND_BORDER_OUTLINE_THICKNESS,
            SettingsRepository.KEY_ISLAND_BORDER_OUTLINE_HIDE_EXPANDED,
            SettingsRepository.KEY_ISLAND_SHADOW,
            SettingsRepository.KEY_ISLAND_SHADOW_BLUR,
            SettingsRepository.KEY_ISLAND_SHADOW_SPREAD,
            SettingsRepository.KEY_ISLAND_SHADOW_OFFSET_Y,
            SettingsRepository.KEY_ISLAND_SHADOW_OPACITY,
            SettingsRepository.KEY_ISLAND_SHADOW_DYNAMIC,
            SettingsRepository.KEY_ISLAND_SHADOW_INVERT_DARK,
            SettingsRepository.KEY_ISLAND_SHADOW_WHEN,
            SettingsRepository.KEY_ISLAND_PULSE_SHADOW_ON_NOTIFICATION,
            SettingsRepository.KEY_ISLAND_PULSE_SHADOW_BLUR,
            SettingsRepository.KEY_ISLAND_PULSE_SHADOW_SPREAD_DP,
            SettingsRepository.KEY_ISLAND_PULSE_SHADOW_OFFSET_Y,
            SettingsRepository.KEY_ISLAND_PULSE_SHADOW_OPACITY,
            SettingsRepository.KEY_ISLAND_PULSE_SHADOW_DURATION_MS,
            SettingsRepository.KEY_ISLAND_EXPANDED_ROUNDNESS,
            SettingsRepository.KEY_ISLAND_EXPANDED_PADDING,
            SettingsRepository.KEY_ISLAND_EXPANDED_TOP_PADDING,
            SettingsRepository.KEY_ISLAND_EXPANDED_OFFSET_Y,
            SettingsRepository.KEY_ISLAND_EXPANDED_BOTTOM_PADDING,
            SettingsRepository.KEY_ISLAND_EXPANDED_TIMEOUT_MS,
            SettingsRepository.KEY_ISLAND_LINE_STAGE_ENABLED,
            SettingsRepository.KEY_ISLAND_EXPANDED_SCALE,
            SettingsRepository.KEY_ISLAND_CAROUSEL_SCALE,
            SettingsRepository.KEY_ISLAND_FONT_SCALE,
            SettingsRepository.KEY_ISLAND_ANIMATION_SPEED,
            SettingsRepository.KEY_ISLAND_ANIMATION_BOUNCE,
            SettingsRepository.KEY_ISLAND_CAMERA_POSITION,
            SettingsRepository.KEY_ISLAND_ORIENTATION_PROFILES,
            SettingsRepository.KEY_ISLAND_HIDE_PORTRAIT,
            SettingsRepository.KEY_ISLAND_HIDE_LANDSCAPE,
            SettingsRepository.KEY_ISLAND_LANDSCAPE_TOP_SPACING,
            SettingsRepository.KEY_ISLAND_BOND_EDGE,
            SettingsRepository.KEY_ISLAND_BOND_SCALE,
            SettingsRepository.KEY_ISLAND_ALWAYS_BOND,
            SettingsRepository.KEY_ISLAND_BOND_KEEP_GAP,
            SettingsRepository.KEY_ISLAND_BALANCE_COMPACT,
            SettingsRepository.KEY_ISLAND_PERSISTENT_ORDER,
            SettingsRepository.KEY_ISLAND_DISMISS_DIRECTION,
            SettingsRepository.KEY_ISLAND_GESTURE_HINTS,
            SettingsRepository.KEY_ISLAND_NEURAL_EXPRESSIVE,
            SettingsRepository.KEY_ISLAND_NEURAL_EXPRESSIVE_ALWAYS,
            SettingsRepository.KEY_ISLAND_TRANSPARENCY,
            SettingsRepository.KEY_ISLAND_TRANSPARENCY_INTENSITY,
            SettingsRepository.KEY_ISLAND_BACKDROP_BLUR,
            SettingsRepository.KEY_ISLAND_BACKDROP_BLUR_RADIUS,
            SettingsRepository.KEY_ISLAND_PROGRESSIVE_BLUR,
            SettingsRepository.KEY_ISLAND_SHOW_GLOW,
            SettingsRepository.KEY_ISLAND_GLOW_INTENSITY,
            SettingsRepository.KEY_ISLAND_GLOW_SIZE,
            SettingsRepository.KEY_ISLAND_GLOW_DYNAMIC,
            SettingsRepository.KEY_ISLAND_GLOW_COLOR,
            SettingsRepository.KEY_ISLAND_SECONDARY_BUBBLE,
            SettingsRepository.KEY_ISLAND_NOTIF_HUB_ICONS,
            SettingsRepository.KEY_ISLAND_SECONDARY_BUBBLE_SIDE,
            SettingsRepository.KEY_ISLAND_SECONDARY_BUBBLE_SPLIT,
            SettingsRepository.KEY_ISLAND_LIVE_ORDER,
            SettingsRepository.KEY_ISLAND_SWIPE_SWITCH_BUBBLES,
            SettingsRepository.KEY_ISLAND_LIVE_UPDATES_EXPANDED,
            SettingsRepository.KEY_ISLAND_MAX_ITEMS,
            SettingsRepository.KEY_ISLAND_STATUSBAR_AWARE_WIDTH,
            SettingsRepository.KEY_ISLAND_STATUSBAR_IGNORE_NOTIFICATIONS,
        )
        private const val STATUS_BAR_POLL_MS = 1000L
        private const val STATUS_BAR_MARGIN_DP = 10f
        private const val STATUS_BAR_TOLERANCE_DP = 2f
        private const val GROW_SLACK_DP = 12f
    }
}

private fun islandTypography() = Typography().run {
    copy(
        bodyLarge = bodyLarge.copy(fontFamily = IslandFontFamily),
        bodyMedium = bodyMedium.copy(fontFamily = IslandFontFamily),
        bodySmall = bodySmall.copy(fontFamily = IslandFontFamily),
        labelLarge = labelLarge.copy(fontFamily = IslandFontFamily),
        labelMedium = labelMedium.copy(fontFamily = IslandFontFamily),
        labelSmall = labelSmall.copy(fontFamily = IslandFontFamily),
        titleMedium = titleMedium.copy(fontFamily = IslandFontFamily),
        titleSmall = titleSmall.copy(fontFamily = IslandFontFamily),
    )
}
