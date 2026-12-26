package com.sameerasw.essentials.island.provider

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.sameerasw.essentials.R
import com.sameerasw.essentials.bridge.ExternalIsland
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.island.data.IslandSettings
import com.sameerasw.essentials.domain.controller.CaffeinateController
import com.sameerasw.essentials.island.OwnAlert
import com.sameerasw.island.model.IslandPriority
import com.sameerasw.essentials.island.plugins.caffeinate.CaffeinateExpanded
import com.sameerasw.essentials.island.plugins.caffeinate.CaffeinatePlugin
import com.sameerasw.essentials.island.plugins.caffeinate.CaffeinateState
import com.sameerasw.essentials.island.plugins.caffeinate.openCaffeinate
import com.sameerasw.essentials.island.plugins.consciousgate.ConsciousGateExpanded
import com.sameerasw.essentials.island.plugins.consciousgate.ConsciousGatePlugin
import com.sameerasw.essentials.island.plugins.consciousgate.GateState
import com.sameerasw.essentials.island.plugins.consciousgate.feelGateSecond
import com.sameerasw.island.plugins.launchPackage
import com.sameerasw.essentials.island.plugins.travel.TravelExpanded
import com.sameerasw.essentials.island.plugins.travel.TravelPlugin
import com.sameerasw.essentials.island.plugins.travel.Trip
import com.sameerasw.essentials.island.plugins.travel.openTravel
import com.sameerasw.essentials.island.plugins.travel.sendTravelAction
import com.sameerasw.island.ui.components.LocalIslandIconColor
import com.sameerasw.essentials.services.LocationReachedService
import com.sameerasw.essentials.ui.theme.EssentialsTheme
import com.sameerasw.essentials.utils.AppIconUtil
import com.sameerasw.island.sdk.HostInfo
import com.sameerasw.island.sdk.IslandAction
import com.sameerasw.island.sdk.IslandActionType
import com.sameerasw.island.sdk.IslandCellPayload
import com.sameerasw.island.sdk.IslandExpandedPayload
import com.sameerasw.island.sdk.IslandHostHandle
import com.sameerasw.island.sdk.IslandInteractionsPayload
import com.sameerasw.island.sdk.IslandItemPayload
import com.sameerasw.island.sdk.IslandLinePayload
import com.sameerasw.island.sdk.IslandOptionPayload
import com.sameerasw.island.sdk.IslandPayload
import com.sameerasw.island.sdk.IslandTone
import com.sameerasw.island.sdk.compose.ComposeIslandProviderService
import com.sameerasw.island.sdk.compose.islandSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Shows content that only Essentials has on the standalone Island app
class EssentialsIslandService : ComposeIslandProviderService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val settings by lazy { SettingsRepository(this) }
    private val prefs by lazy { getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE) }

    private var gate by mutableStateOf<GateState?>(null)
    private var caffeinate by mutableStateOf<CaffeinateState?>(null)
    private var trip by mutableStateOf<Trip?>(null)

    private var attached = false
    private var caffeinateObserver: Job? = null
    private var caffeinateTicker: Job? = null
    private var gateTicker: Job? = null
    private var gateIcon: Pair<String, Bitmap?>? = null
    private var lastGateSecond = -1L
    private var lastPayload: IslandPayload? = null
    private val icons = HashMap<Int, Bitmap>()

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key in Trip.KEYS || key in OPTIONS || key == SettingsRepository.KEY_ISLAND_CAFFEINATE_SHOW_TIME) {
            scope.launch { refresh() }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onDestroy() {
        instance = null
        stop()
        scope.cancel()
        super.onDestroy()
    }

    // The user approves Island in Essentials first, so an unknown app can't approve itself here
    override fun onHostGrantRequested(hostPackage: String): Boolean = ExternalIsland.isTrusted(hostPackage)

    override fun onAttached(host: IslandHostHandle, info: HostInfo) {
        scope.launch {
            start()
            lastPayload = null
            refresh()
        }
    }

    override fun onHostDetached() {
        super.onHostDetached()
        scope.launch { stop() }
    }

    override fun onAction(itemKey: String, actionId: String) {
        if (actionId == ACTION_OPEN) scope.launch { open(itemKey) }
    }

    override fun onOptionChanged(key: String, checked: Boolean) {
        if (key in OPTIONS) settings.putBoolean(key, checked)
    }

    private fun start() {
        if (attached) return
        attached = true
        prefs.registerOnSharedPreferenceChangeListener(prefsListener)
        caffeinateObserver = scope.launch {
            snapshotFlow {
                listOf(
                    CaffeinateController.isActive.value,
                    CaffeinateController.isStarting.value,
                    CaffeinateController.startingTimeLeft.value,
                    CaffeinateController.selectedTimeout.value,
                    CaffeinateController.endTime.value,
                )
            }.collect {
                refresh()
                restartCaffeinateTicker()
            }
        }
    }

    private fun stop() {
        if (!attached) return
        attached = false
        prefs.unregisterOnSharedPreferenceChangeListener(prefsListener)
        caffeinateObserver?.cancel()
        caffeinateTicker?.cancel()
        gateTicker?.cancel()
    }

    private fun restartCaffeinateTicker() {
        caffeinateTicker?.cancel()
        if (!CaffeinateController.isActive.value || CaffeinateController.endTime.value <= 0L) return
        caffeinateTicker = scope.launch {
            while (true) {
                val remaining = CaffeinateController.endTime.value - System.currentTimeMillis()
                if (remaining <= 0L) break
                delay((remaining % 1000L).let { if (it == 0L) 1000L else it } + 2L)
                refresh()
            }
        }
    }

    private fun refresh() {
        if (!attached) return
        gate = GateState.read(IslandSettings(this))
        caffeinate = CaffeinateState.read(this, IslandSettings(this))
        trip = if (settings.isIslandShowTravelEnabled()) Trip.read(this) else null
        scheduleGateTick()
        publish()
    }

    private fun scheduleGateTick() {
        gateTicker?.cancel()
        val current = gate
        if (current == null) {
            lastGateSecond = -1L
            return
        }
        if (lastGateSecond != current.secondsLeft) {
            lastGateSecond = current.secondsLeft
            feelGateSecond(this)
        }
        gateTicker = scope.launch {
            delay(current.nextTickMs)
            // Runs on its own, because the next refresh cancels this job
            scope.launch { refresh() }
        }
    }

    private fun publish() {
        val host = host ?: return
        val assets = HashMap<String, Bitmap>()
        val items = listOfNotNull(
            gate?.let { gateItem(it, assets) },
            caffeinate?.let { caffeinateItem(it, assets) },
            trip?.let { travelItem(it, assets) },
        )
        val payload = IslandPayload(items = items, options = options())
        if (payload == lastPayload) return
        lastPayload = payload
        host.publish(payload, assets)
    }

    private fun options(): List<IslandOptionPayload> = OPTIONS.map { (key, title) ->
        IslandOptionPayload(
            key = key,
            title = getString(title),
            checked = when (key) {
                SettingsRepository.KEY_ISLAND_SHOW_CONSCIOUS_GATE -> settings.isIslandShowConsciousGateEnabled()
                SettingsRepository.KEY_ISLAND_SHOW_CAFFEINATE -> settings.isIslandShowCaffeinateEnabled()
                SettingsRepository.KEY_ISLAND_SHOW_TRAVEL -> settings.isIslandShowTravelEnabled()
                else -> settings.getBoolean(key, true)
            },
        )
    }

    private fun gateItem(state: GateState, assets: MutableMap<String, Bitmap>): IslandItemPayload {
        val iconId = "gate.${state.packageName.hashCode()}"
        gateIconFor(state.packageName)?.let { assets[iconId] = it }
        return item(
            key = ConsciousGatePlugin.ITEM_KEY,
            priority = IslandPriority.CONSCIOUS_GATE,
            iconId = iconId,
            tone = IslandTone.NONE,
            title = getString(R.string.conscious_gate_island_wasting_time),
            value = state.timer,
            showValue = true,
        )
    }

    private fun caffeinateItem(state: CaffeinateState, assets: MutableMap<String, Bitmap>): IslandItemPayload {
        assets["caffeinate"] = icon(R.drawable.rounded_coffee_24)
        return item(
            key = CaffeinatePlugin.ITEM_KEY,
            priority = IslandPriority.CAFFEINATE,
            iconId = "caffeinate",
            tone = IslandTone.ACCENT,
            title = state.title,
            value = state.value,
            showValue = state.showTime,
        )
    }

    private fun travelItem(state: Trip, assets: MutableMap<String, Bitmap>): IslandItemPayload {
        val iconId = "travel.${state.iconRes}"
        assets[iconId] = icon(state.iconRes)
        return item(
            key = TravelPlugin.ITEM_KEY,
            priority = IslandPriority.TRAVEL,
            iconId = iconId,
            tone = IslandTone.ACCENT,
            title = state.name,
            value = state.distance,
            showValue = true,
        )
    }

    private fun item(
        key: String,
        priority: Int,
        iconId: String,
        tone: String,
        title: String,
        value: String,
        showValue: Boolean,
    ) = IslandItemPayload(
        key = key,
        priority = priority,
        compact = listOfNotNull(
            IslandCellPayload(key = "$key.icon", iconId = iconId, tone = tone),
            if (showValue) IslandCellPayload(key = "$key.value", text = value, tone = IslandTone.NONE) else null,
        ),
        line = IslandLinePayload(start = title, end = value, iconId = iconId, tone = tone),
        expanded = IslandExpandedPayload(heightDp = EXPANDED_HEIGHT_DP),
        interactions = IslandInteractionsPayload(onOpen = IslandAction(IslandActionType.CALLBACK, ACTION_OPEN)),
    )

    private fun icon(@DrawableRes res: Int): Bitmap = icons.getOrPut(res) {
        checkNotNull(ContextCompat.getDrawable(this, res)).toBitmap(ICON_PX, ICON_PX)
    }

    private fun gateIconFor(packageName: String): Bitmap? {
        gateIcon?.takeIf { it.first == packageName }?.let { return it.second }
        val bitmap = runCatching {
            AppIconUtil.islandAppIconBitmap(this, packageName).scaledToIcon()
        }.getOrNull()
        gateIcon = packageName to bitmap
        return bitmap
    }

    private fun Bitmap.scaledToIcon(): Bitmap = Bitmap.createScaledBitmap(this, ICON_PX, ICON_PX, true)

    private fun open(itemKey: String) {
        when (itemKey) {
            ConsciousGatePlugin.ITEM_KEY -> gate?.let { launchPackage(this, it.packageName) }
            CaffeinatePlugin.ITEM_KEY -> openCaffeinate(this)
            TravelPlugin.ITEM_KEY -> openTravel(this)
        }
    }

    override fun hasExpandedContent(itemKey: String): Boolean = when (itemKey) {
        ConsciousGatePlugin.ITEM_KEY -> gate != null
        CaffeinatePlugin.ITEM_KEY -> caffeinate != null
        TravelPlugin.ITEM_KEY -> trip != null
        else -> false
    }

    @Composable
    override fun ExpandedContent(itemKey: String) {
        val info = hostInfoState.value ?: return
        val accent = Color(info.accent)
        val expandedScope = remember(info, itemKey) {
            HostedExpandedScope(
                spec = info.toLayoutSpec(),
                accent = accent,
                onCollapse = { host?.collapse(itemKey) },
                onOpen = { open(itemKey) },
                onKeepAlive = { host?.keepAlive(itemKey) },
            )
        }
        EssentialsTheme(darkTheme = true) {
            CompositionLocalProvider(LocalIslandIconColor provides accent, LocalContentColor provides Color.White) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(align = Alignment.Top, unbounded = true)
                        .onSizeChanged { host?.resize(itemKey, it.height) }
                        .islandSnapshot { host?.snapshot(itemKey, it) }
                        .clickable(interactionSource = null, indication = null) {
                            open(itemKey)
                            expandedScope.collapse()
                        },
                ) {
                    ItemContent(itemKey, expandedScope)
                }
            }
        }
    }

    @Composable
    private fun ItemContent(itemKey: String, expandedScope: HostedExpandedScope) {
        when (itemKey) {
            ConsciousGatePlugin.ITEM_KEY -> gate?.let {
                ConsciousGateExpanded(getString(R.string.conscious_gate_island_wasting_time), it.timer, gateIconFor(it.packageName), expandedScope)
            }
            CaffeinatePlugin.ITEM_KEY -> caffeinate?.let { state ->
                CaffeinateExpanded(state, expandedScope) { openCaffeinate(this) }
            }
            TravelPlugin.ITEM_KEY -> trip?.let { current ->
                TravelExpanded(
                    trip = current,
                    onTogglePause = {
                        sendTravelAction(this, if (current.paused) LocationReachedService.ACTION_RESUME else LocationReachedService.ACTION_PAUSE)
                    },
                    onStop = { sendTravelAction(this, LocationReachedService.ACTION_STOP) },
                    onOpen = { openTravel(this) },
                    scope = expandedScope,
                )
            }
        }
    }

    companion object {
        private const val ACTION_OPEN = "open"
        private const val ICON_PX = 96
        private const val EXPANDED_HEIGHT_DP = 180

        private val OPTIONS = mapOf(
            SettingsRepository.KEY_ISLAND_SHOW_CONSCIOUS_GATE to R.string.feat_conscious_gate_title,
            SettingsRepository.KEY_ISLAND_SHOW_CAFFEINATE to R.string.feat_caffeinate_title,
            SettingsRepository.KEY_ISLAND_SHOW_TRAVEL to R.string.feat_location_reached_title,
        ) + OwnAlert.entries.associate {
            // Travel's alert would otherwise repeat the title of the travel toggle above
            it.settingKey to if (it == OwnAlert.TRAVEL) R.string.location_reached_channel_name else it.title
        }

        @Volatile
        private var instance: EssentialsIslandService? = null

        fun refreshConsciousGate() {
            instance?.let { service -> service.scope.launch { service.refresh() } }
        }
    }
}
