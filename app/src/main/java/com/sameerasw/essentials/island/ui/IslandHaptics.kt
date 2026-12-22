package com.sameerasw.essentials.island.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import com.sameerasw.essentials.domain.HapticFeedbackType
import com.sameerasw.essentials.utils.HapticUtil

object IslandHaptics {
    fun tap(context: Context) = HapticUtil.performHapticForService(context, HapticFeedbackType.CLICK)
    fun touchDown(context: Context) = HapticUtil.performCustomHaptic(context, 0.25f)
    fun dragStep(context: Context) = HapticUtil.performCustomHaptic(context, 0.20f)
    fun pullStep(context: Context, fraction: Float) = HapticUtil.performCustomHaptic(context, 0.22f + 0.5f * fraction)
    fun thresholdReached(context: Context) = HapticUtil.performCustomHaptic(context, 0.85f)
    fun thresholdLeft(context: Context) = HapticUtil.performCustomHaptic(context, 0.12f)
    fun longPressRamp(context: Context, step: Int) = HapticUtil.performCustomHaptic(context, RAMP[step])
    fun longPress(context: Context) = HapticUtil.performStrongTickHaptic(context)
    fun commit(context: Context) {
        HapticUtil.performRumbleHaptic(context)
        HapticUtil.performStrongTickHaptic(context)
    }
    fun swipeRumble(context: Context, pressure: Float) = HapticUtil.performRumblePulse(context, 0.04f + 0.4f * pressure * pressure, 160L)
    fun swipeRumbleStop(context: Context) = HapticUtil.stopHoldHaptic(context)
    fun swipeDetach(context: Context) = HapticUtil.performDetachHaptic(context)
    fun shadeMerge(context: Context) = HapticUtil.performDetachHaptic(context, 0.3f)
    fun collapseStart(context: Context, strength: Float) = HapticUtil.performCustomHaptic(context, strength)
    fun collapseEnd(context: Context, strength: Float) = HapticUtil.performDetachHaptic(context, 0.3f * strength)
    fun swipeAttach(context: Context) = HapticUtil.performCustomHaptic(context, 0.3f)
    fun wiggle(context: Context) = HapticUtil.performCustomHaptic(context, 0.15f)
    fun button(context: Context) = HapticUtil.performCustomHaptic(context, 0.5f)
    fun scrollTick(context: Context) = HapticUtil.performCustomHaptic(context, 0.55f)
    fun sliderStep(context: Context) = HapticUtil.performCustomHaptic(context, 0.2f)

    fun holdRumbleStart(context: Context, durationMs: Long) = HapticUtil.startRampingHoldHaptic(context, durationMs)
    fun holdRumbleStop(context: Context) = HapticUtil.stopHoldHaptic(context)
    fun holdTickRampStart(context: Context, durationMs: Long) = HapticUtil.startTickRampHaptic(context, durationMs)
    fun openClick(context: Context) = HapticUtil.performOpenClickHaptic(context)

    private val RAMP = floatArrayOf(0.18f, 0.42f, 0.70f)
    val RAMP_DELAYS_MS = longArrayOf(110L, 100L, 90L)
}

@Composable
internal fun ScrollTickHaptics(
    state: Any,
    position: () -> Int,
    scrolling: () -> Boolean,
) {
    val context = LocalContext.current
    LaunchedEffect(state) {
        var last = position()
        snapshotFlow(position).collect {
            if (it != last) {
                last = it
                if (scrolling()) IslandHaptics.scrollTick(context)
            }
        }
    }
}
