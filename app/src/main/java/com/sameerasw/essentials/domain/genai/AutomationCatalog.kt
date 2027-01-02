/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Models & Registries
 * File: AutomationCatalog.kt
 * Description: Every trigger, state and action the AI builder can create.
 */

package com.sameerasw.essentials.domain.genai

import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.diy.Comparison
import com.sameerasw.essentials.domain.diy.Metric
import com.sameerasw.essentials.domain.diy.NotificationContentFilter
import com.sameerasw.essentials.domain.diy.Trigger
import com.sameerasw.essentials.utils.battery.ChargingMode
import kotlin.reflect.KClass
import com.sameerasw.essentials.domain.diy.State as DIYState

class CatalogEntry<T : Any>(
    val id: String,
    val description: String,
    val values: String,
    val type: KClass<out T>,
    val build: BuildScope.(StepValues) -> T?,
)

class BuildScope(
    val names: DeviceNames,
) {
    val problems = mutableListOf<Problem>()

    fun resolve(
        query: String?,
        candidates: List<Named>,
    ): Named? {
        if (query.isNullOrBlank()) return null
        val match = SuggestionResolver.resolve(query, candidates)
        if (match == null) problems += Problem.NameNotFound(query)
        return match
    }

    fun resolveAll(
        queries: List<String>,
        candidates: List<Named>,
    ): List<Named> = queries.mapNotNull { resolve(it, candidates) }.distinct()
}

object AutomationCatalog {
    private const val TIME = "hour, minute (24h), days (1=Sunday to 7=Saturday, empty for every day)"
    private const val PERIOD = "hour, minute, endHour, endMinute (24h), days (1=Sunday to 7=Saturday, empty for every day)"
    private const val APPS = "apps: app names"

    val triggers: List<CatalogEntry<Trigger>> =
        listOf(
            simple("ScreenOff", "the screen turns off", Trigger.ScreenOff),
            simple("ScreenOn", "the screen turns on", Trigger.ScreenOn),
            simple("DeviceUnlock", "the phone is unlocked", Trigger.DeviceUnlock),
            simple("ChargerConnected", "the charger is plugged in", Trigger.ChargerConnected),
            simple("ChargerDisconnected", "the charger is unplugged", Trigger.ChargerDisconnected),
            simple("PowerSavingOn", "battery saver turns on", Trigger.PowerSavingOn),
            simple("PowerSavingOff", "battery saver turns off", Trigger.PowerSavingOff),
            simple("DndOn", "Do Not Disturb turns on", Trigger.DndOn),
            simple("DndOff", "Do Not Disturb turns off", Trigger.DndOff),
            simple("AndroidAutoConnected", "Android Auto connects", Trigger.AndroidAutoConnected),
            simple("AndroidAutoDisconnected", "Android Auto disconnects", Trigger.AndroidAutoDisconnected),
            entry<Trigger, Trigger.Schedule>("Schedule", "at a clock time", TIME) { v ->
                val hour = v.hour?.takeIf { it in 0..23 } ?: return@entry null
                Trigger.Schedule(hour, (v.minute ?: 0).coerceIn(0, 59), weekdays(v.days))
            },
            entry<Trigger, Trigger.BluetoothConnected>("BluetoothConnected", "a Bluetooth device connects", "name: device name, empty for any device") { v ->
                val device = resolve(v.name, names.bluetooth)
                Trigger.BluetoothConnected(device?.id.orEmpty(), device?.name.orEmpty())
            },
            entry<Trigger, Trigger.BluetoothDisconnected>("BluetoothDisconnected", "a Bluetooth device disconnects", "name: device name, empty for any device") { v ->
                val device = resolve(v.name, names.bluetooth)
                Trigger.BluetoothDisconnected(device?.id.orEmpty(), device?.name.orEmpty())
            },
            entry<Trigger, Trigger.WifiConnected>("WifiConnected", "Wi-Fi connects", "name: network name, empty for any network") { v ->
                Trigger.WifiConnected(v.name.orEmpty())
            },
            entry<Trigger, Trigger.WifiDisconnected>("WifiDisconnected", "Wi-Fi disconnects", "name: network name, empty for any network") { v ->
                Trigger.WifiDisconnected(v.name.orEmpty())
            },
            entry<Trigger, Trigger.NotificationReceived>(
                "NotificationReceived",
                "a notification arrives",
                "apps: app names, text: words it must contain, options: any of EMOJI NUMBER OTP LINK EMAIL PHONE CURRENCY MENTION HASHTAG ALL_CAPS",
            ) { v ->
                val apps = resolveAll(v.apps, names.apps)
                val filters =
                    v.options.mapNotNull { option -> NotificationContentFilter.entries.find { it.name.equals(option, true) } }.toSet()
                Trigger.NotificationReceived(
                    textContains = v.text.orEmpty(),
                    contentFilters = filters,
                    packageNames = apps.map { it.id },
                    appNames = apps.map { it.name },
                ).takeIf { it.isConfigured }
            },
            entry<Trigger, Trigger.SystemMetric>("BatteryLevelReaches", "the battery reaches a level", "option: ABOVE, BELOW or EQUALS, number: percent") { v ->
                val level = percent(v.number) ?: return@entry null
                val operator =
                    when (v.option?.uppercase()) {
                        "ABOVE" -> Comparison.Operator.RISES_ABOVE
                        "BELOW" -> Comparison.Operator.FALLS_BELOW
                        "EQUALS" -> Comparison.Operator.EQ
                        else -> return@entry null
                    }
                Trigger.SystemMetric(Metric.BATTERY_LEVEL, Comparison(operator, level))
            },
        )

    val states: List<CatalogEntry<DIYState>> =
        listOf(
            simple("Charging", "while charging", DIYState.Charging),
            simple("ScreenOn", "while the screen is on", DIYState.ScreenOn),
            simple("PowerSaving", "while battery saver is on", DIYState.PowerSaving),
            entry<DIYState, DIYState.TimePeriod>("TimePeriod", "between two clock times", PERIOD) { v ->
                val start = v.hour?.takeIf { it in 0..23 } ?: return@entry null
                val end = v.endHour?.takeIf { it in 0..23 } ?: return@entry null
                DIYState.TimePeriod(start, (v.minute ?: 0).coerceIn(0, 59), end, (v.endMinute ?: 0).coerceIn(0, 59), weekdays(v.days))
            },
            entry<DIYState, DIYState.CalendarEvent>("CalendarEvent", "during a calendar event", "text: words in the event title, empty for any event") { v ->
                DIYState.CalendarEvent(titleContains = v.text.orEmpty())
            },
            entry<DIYState, DIYState.SystemMetric>(
                "BatteryRange",
                "while the battery is at some level",
                "option: ABOVE, BELOW, EQUALS or BETWEEN, number: percent, upper: second percent for BETWEEN",
            ) { v ->
                val level = percent(v.number) ?: return@entry null
                val comparison =
                    when (v.option?.uppercase()) {
                        "ABOVE" -> Comparison(Comparison.Operator.GT, level)
                        "BELOW" -> Comparison(Comparison.Operator.LT, level)
                        "EQUALS" -> Comparison(Comparison.Operator.EQ, level)
                        "BETWEEN" -> Comparison(Comparison.Operator.BETWEEN, level, percent(v.upper) ?: return@entry null, hysteresis = 0.0)
                        else -> return@entry null
                    }
                DIYState.SystemMetric(Metric.BATTERY_LEVEL, comparison)
            },
        )

    val actions: List<CatalogEntry<Action>> =
        listOf(
            simple("HapticVibration", "one short vibration buzz", Action.HapticVibration),
            simple("TurnOnFlashlight", "flashlight on", Action.TurnOnFlashlight),
            simple("TurnOffFlashlight", "flashlight off", Action.TurnOffFlashlight),
            simple("ToggleFlashlight", "toggle flashlight", Action.ToggleFlashlight),
            simple("TurnOnLowPower", "battery saver on", Action.TurnOnLowPower),
            simple("TurnOffLowPower", "battery saver off", Action.TurnOffLowPower),
            simple("TurnOnCaffeinate", "keep the screen awake", Action.TurnOnCaffeinate),
            simple("TurnOffCaffeinate", "stop keeping the screen awake", Action.TurnOffCaffeinate),
            simple("DismissTriggerNotification", "dismiss the notification that triggered this", Action.DismissTriggerNotification),
            simple("MediaPlayPause", "play or pause media", Action.MediaPlayPause),
            simple("MediaNext", "next track", Action.MediaNext),
            simple("MediaPrevious", "previous track", Action.MediaPrevious),
            simple("LikeCurrentSong", "like the current song", Action.LikeCurrentSong),
            simple("OpenNowPlayingApp", "open the app playing media", Action.OpenNowPlayingApp),
            simple("AIAssistant", "open the AI assistant", Action.AIAssistant),
            simple("TakeScreenshot", "take a screenshot", Action.TakeScreenshot),
            simple("ToggleMediaVolume", "mute or restore media volume", Action.ToggleMediaVolume),
            simple("OpenVolumePanel", "show the volume slider", Action.OpenVolumePanel),
            simple("CycleSoundModes", "cycle ring, vibrate, silent", Action.CycleSoundModes),
            simple("ToggleMute", "toggle silent mode", Action.ToggleMute),
            simple("ToggleVibrate", "toggle vibrate mode", Action.ToggleVibrate),
            simple("ToggleDoNotDisturb", "toggle Do Not Disturb", Action.ToggleDoNotDisturb),
            simple("OpenCamera", "open the camera", Action.OpenCamera),
            simple("OpenVideoCamera", "open the video camera", Action.OpenVideoCamera),
            simple("OpenQrScanner", "open the QR scanner", Action.OpenQrScanner),
            simple("PinApp", "pin the current app", Action.PinApp),
            simple("ClearRecents", "clear recent apps", Action.ClearRecents),
            simple("SplitScreen", "split screen", Action.SplitScreen),
            simple("BubbleForegroundApp", "put the current app in a bubble", Action.BubbleForegroundApp),
            simple("EssentialSearch", "open Essentials search", Action.EssentialSearch),
            simple("TurnOnBackGesture", "enable the back gesture", Action.TurnOnBackGesture),
            simple("TurnOffBackGesture", "disable the back gesture", Action.TurnOffBackGesture),
            simple("TurnOnDuo", "Duo overlay on", Action.TurnOnDuo),
            simple("TurnOffDuo", "Duo overlay off", Action.TurnOffDuo),
            simple("ToggleDuo", "toggle Duo overlay", Action.ToggleDuo),
            simple("TurnOnIsland", "Island on", Action.TurnOnIsland),
            simple("TurnOffIsland", "Island off", Action.TurnOffIsland),
            simple("ToggleIsland", "toggle Island", Action.ToggleIsland),
            simple("TurnOnStatusGlance", "Status Glance on", Action.TurnOnStatusGlance),
            simple("TurnOffStatusGlance", "Status Glance off", Action.TurnOffStatusGlance),
            simple("ToggleStatusGlance", "toggle Status Glance", Action.ToggleStatusGlance),
            simple("TurnOnDarkTheme", "dark theme on", Action.TurnOnDarkTheme),
            simple("TurnOffDarkTheme", "dark theme off", Action.TurnOffDarkTheme),
            simple("ToggleDarkTheme", "toggle dark theme", Action.ToggleDarkTheme),
            simple("TurnOnShowTaps", "show taps on", Action.TurnOnShowTaps),
            simple("TurnOffShowTaps", "show taps off", Action.TurnOffShowTaps),
            simple("ToggleShowTaps", "toggle show taps", Action.ToggleShowTaps),
            simple("TurnOnBluetooth", "Bluetooth on", Action.TurnOnBluetooth),
            simple("TurnOffBluetooth", "Bluetooth off", Action.TurnOffBluetooth),
            simple("ToggleBluetooth", "toggle Bluetooth", Action.ToggleBluetooth),
            simple("TurnOnWifi", "Wi-Fi on", Action.TurnOnWifi),
            simple("TurnOffWifi", "Wi-Fi off", Action.TurnOffWifi),
            simple("ToggleWifi", "toggle Wi-Fi", Action.ToggleWifi),
            simple("TurnOnCellularData", "mobile data on", Action.TurnOnCellularData),
            simple("TurnOffCellularData", "mobile data off", Action.TurnOffCellularData),
            simple("ToggleCellularData", "toggle mobile data", Action.ToggleCellularData),
            simple("TurnOnLocation", "location on", Action.TurnOnLocation),
            simple("TurnOffLocation", "location off", Action.TurnOffLocation),
            simple("ToggleLocation", "toggle location", Action.ToggleLocation),
            simple("TurnOnAutoBrightness", "auto brightness on", Action.TurnOnAutoBrightness),
            simple("TurnOffAutoBrightness", "auto brightness off", Action.TurnOffAutoBrightness),
            simple("ToggleAutoBrightness", "toggle auto brightness", Action.ToggleAutoBrightness),
            simple("TurnOnHotspot", "hotspot on", Action.TurnOnHotspot),
            simple("TurnOffHotspot", "hotspot off", Action.TurnOffHotspot),
            simple("ToggleHotspot", "toggle hotspot", Action.ToggleHotspot),
            simple("ScreenOff", "turn the screen off or lock", Action.ScreenOff()),
            simple("CircleToSearch", "start Circle to Search", Action.CircleToSearch()),
            simple("TriggerNotificationLighting", "flash the edge lighting once", Action.TriggerNotificationLighting()),
            entry<Action, Action.Wait>("Wait", "pause before the next action", "number: seconds") { v ->
                v.number?.takeIf { it > 0 }?.let { Action.Wait(it) }
            },
            entry<Action, Action.SendNotification>("SendNotification", "show a notification or reminder", "text: title, body: message") { v ->
                if (v.text.isNullOrBlank() && v.body.isNullOrBlank()) return@entry null
                Action.SendNotification(v.text.orEmpty(), v.body.orEmpty())
            },
            entry<Action, Action.SoundMode>("SoundMode", "set ringer to sound, vibrate or silent", "option: SOUND, VIBRATE or SILENT") { v ->
                Action.SoundModeType.entries.find { it.name.equals(v.option, true) }?.let { Action.SoundMode(it) }
            },
            entry<Action, Action.SetVolume>("SetVolume", "set a volume level", "option: MUSIC, RING, ALARM, CALL, NOTIFICATION or SYSTEM, number: percent") { v ->
                val level = v.number?.takeIf { it in 0..100 } ?: return@entry null
                val channel = Action.VolumeChannel.entries.find { it.name.equals(v.option ?: "MUSIC", true) } ?: return@entry null
                Action.SetVolume(channel, level)
            },
            entry<Action, Action.DimWallpaper>("DimWallpaper", "dim the wallpaper", "number: percent") { v ->
                percent(v.number)?.let { Action.DimWallpaper((it / 100).toFloat()) }
            },
            entry<Action, Action.DeviceEffects>(
                "DeviceEffects",
                "display effects such as grayscale or night light",
                "options: any of GRAYSCALE SUPPRESS_AMBIENT DIM_WALLPAPER NIGHT_MODE, option: OFF to turn them off",
            ) { v ->
                val wanted = v.options.map { it.uppercase() }.toSet()
                val enabled = !v.option.equals("OFF", true)
                if (enabled && wanted.isEmpty()) return@entry null
                Action.DeviceEffects(
                    enabled = enabled,
                    grayscale = "GRAYSCALE" in wanted,
                    suppressAmbient = "SUPPRESS_AMBIENT" in wanted,
                    dimWallpaper = "DIM_WALLPAPER" in wanted,
                    nightMode = "NIGHT_MODE" in wanted,
                )
            },
            entry<Action, Action.SetChargingMode>("SetChargingMode", "set the charging limit mode", "option: OFF, ADAPTIVE or LIMITED") { v ->
                ChargingMode.entries.find { it.name.equals(v.option, true) }?.let { Action.SetChargingMode(it) }
            },
            entry<Action, Action.SetMode>("SetMode", "turn a named system mode such as Bedtime on or off", "name: mode name, option: ON or OFF") { v ->
                val mode = resolve(v.name, names.modes)
                if (v.name.isNullOrBlank()) return@entry null
                Action.SetMode(mode?.id.orEmpty(), mode?.name ?: v.name.orEmpty(), !v.option.equals("OFF", true))
            },
            entry<Action, Action.OpenApp>("OpenApp", "open an app", "apps: one app name") { v ->
                if (v.apps.isEmpty()) return@entry null
                Action.OpenApp(resolve(v.apps.first(), names.apps)?.id.orEmpty())
            },
            entry<Action, Action.FreezeApps>("FreezeApps", "freeze specific apps", APPS) { v ->
                if (v.apps.isEmpty()) return@entry null
                Action.FreezeApps(resolveAll(v.apps, names.apps).map { it.id })
            },
            entry<Action, Action.UnfreezeApps>("UnfreezeApps", "unfreeze specific apps", APPS) { v ->
                if (v.apps.isEmpty()) return@entry null
                Action.UnfreezeApps(resolveAll(v.apps, names.apps).map { it.id })
            },
            entry<Action, Action.FreezeTag>("FreezeTag", "freeze apps with a tag", "apps: tag names") { v -> freezeTag("Freeze", v) },
            entry<Action, Action.FreezeTag>("UnfreezeTag", "unfreeze apps with a tag", "apps: tag names") { v -> freezeTag("Unfreeze", v) },
            entry<Action, Action.Keyboard>("Keyboard", "switch keyboard", "name: keyboard name") { v ->
                if (v.name.isNullOrBlank()) return@entry null
                Action.Keyboard(resolve(v.name, names.keyboards)?.id)
            },
            essentials("NotificationLighting", "turn the notification lighting feature on or off", "option: ON or OFF") { v ->
                onOff(v.option)?.let { Action.SometimesEssentials(changeNotificationLighting = true, notificationLightingEnabled = it) }
            },
            essentials("FlashlightPulse", "turn flashlight pulse for notifications on or off", "option: ON or OFF") { v ->
                onOff(v.option)?.let { Action.SometimesEssentials(changeFlashlightPulse = true, flashlightPulseEnabled = it) }
            },
            essentials("SmartPixels", "turn Smart Pixels on or off", "option: ON or OFF") { v ->
                onOff(v.option)?.let { Action.SometimesEssentials(changeSmartPixels = true, smartPixelsEnabled = it) }
            },
            essentials("AlwaysOnDisplay", "set the always-on display", "option: Off, Dynamic or On") { v ->
                choice(v.option, "Off", "Dynamic", "On")?.let {
                    Action.SometimesEssentials(changeAlwaysOnDisplay = true, alwaysOnDisplayMode = it)
                }
            },
            essentials("EssentialsOnDisplay", "set Essentials on Display", "option: Off, On or Docked") { v ->
                choice(v.option, "Off", "On", "Docked")?.let {
                    Action.SometimesEssentials(changeEssentialsOnDisplay = true, essentialsOnDisplayMode = it)
                }
            },
            essentials("LockScreenClock", "set the lock screen clock style", "option: DEFAULT, METRO, EXPRESSIVE, PRIDE, MONOSPACE or BUBBLE") { v ->
                choice(v.option, "DEFAULT", "METRO", "EXPRESSIVE", "PRIDE", "MONOSPACE", "BUBBLE")?.let {
                    Action.SometimesEssentials(changeLockScreenClock = true, lockScreenClockStyle = it)
                }
            },
        )

    // Left out because they need a picker or are only used internally
    val excludedTriggers: Set<KClass<out Trigger>> =
        setOf(Trigger.ArriveAtLocation::class, Trigger.LeaveLocation::class)

    val excludedStates: Set<KClass<out DIYState>> =
        setOf(DIYState.BatteryLevel::class)

    val excludedActions: Set<KClass<out Action>> =
        setOf(
            Action.Hilight::class,
            Action.SetWallpaper::class,
            Action.ModeConditionChanged::class,
            Action.OpenActivity::class,
            Action.ExternalApp::class,
            Action.OverlayControl::class,
            Action.CustomSettings::class,
        )

    private inline fun <T : Any, reified S : T> entry(
        id: String,
        description: String,
        values: String,
        noinline build: BuildScope.(StepValues) -> S?,
    ): CatalogEntry<T> = CatalogEntry(id, description, values, S::class, build)

    private fun <T : Any> simple(
        id: String,
        description: String,
        value: T,
    ): CatalogEntry<T> = CatalogEntry(id, description, "", value::class) { value }

    private fun essentials(
        id: String,
        description: String,
        values: String,
        build: BuildScope.(StepValues) -> Action.SometimesEssentials?,
    ): CatalogEntry<Action> = CatalogEntry(id, description, values, Action.SometimesEssentials::class, build)

    private fun weekdays(days: List<Int>): Set<Int> = days.filter { it in 1..7 }.toSet()

    private fun percent(value: Int?): Double? = value?.takeIf { it in 0..100 }?.toDouble()

    private fun onOff(value: String?): Boolean? = choice(value, "ON", "OFF")?.let { it == "ON" }

    private fun choice(
        value: String?,
        vararg allowed: String,
    ): String? = allowed.find { it.equals(value, true) }

    private fun BuildScope.freezeTag(
        mode: String,
        values: StepValues,
    ): Action.FreezeTag? {
        if (values.apps.isEmpty()) return null
        return Action.FreezeTag(mode, resolveAll(values.apps, names.freezeTags).map { it.id })
    }
}
