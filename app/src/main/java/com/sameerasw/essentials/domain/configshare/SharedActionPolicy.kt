package com.sameerasw.essentials.domain.configshare

import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.diy.ActionGsonAdapter

object SharedActionPolicy {
    internal val allowed: List<Action> =
        listOf(
            Action.HapticVibration,
            Action.TurnOnFlashlight,
            Action.TurnOffFlashlight,
            Action.ToggleFlashlight,
            Action.MediaPlayPause,
            Action.MediaNext,
            Action.MediaPrevious,
            Action.LikeCurrentSong,
            Action.OpenNowPlayingApp,
            Action.ToggleMediaVolume,
            Action.OpenVolumePanel,
            Action.CycleSoundModes,
            Action.ToggleMute,
            Action.ToggleVibrate,
            Action.ToggleDoNotDisturb,
            Action.TakeScreenshot,
            Action.ScreenOff(),
            Action.CircleToSearch(),
            Action.EssentialSearch,
            Action.AIAssistant,
            Action.OpenCamera,
            Action.OpenVideoCamera,
            Action.OpenQrScanner,
            Action.SplitScreen,
            Action.BubbleForegroundApp,
            Action.ClearRecents,
            Action.TurnOnDarkTheme,
            Action.TurnOffDarkTheme,
            Action.ToggleDarkTheme,
            Action.TurnOnAutoBrightness,
            Action.TurnOffAutoBrightness,
            Action.ToggleAutoBrightness,
            Action.TurnOnCaffeinate,
            Action.TurnOffCaffeinate,
        )

    // Re-encodes our own instance, so nothing from the shared payload is stored
    fun sanitize(json: String): String? {
        val action = ActionGsonAdapter.fromJson(json) ?: return null
        return allowed.firstOrNull { it::class == action::class }?.let(ActionGsonAdapter::toJson)
    }
}
