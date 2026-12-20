package com.sameerasw.essentials.island.ui

import android.content.Context
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.util.lerp
import com.sameerasw.essentials.island.model.IslandShade
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val FRICTION = 0.4f
private const val MIN_BREAK_SCALE = 0.5f
private const val PINNED_FRICTION = 0.15f
private const val REATTACH = 0.8f
private val NEIGHBOR_PULL = floatArrayOf(0.45f, 0.18f, 0.06f)

// One swipe at a time, shared so the cards around the dragged one can react to it
internal class ShadeSwipe(private val scope: CoroutineScope) {
    var order by mutableStateOf(emptyList<String>())
    var activeKey by mutableStateOf<String?>(null)
        private set
    var raw by mutableFloatStateOf(0f)
        private set
    var detached = false
        private set

    private var frozen: List<String>? = null
    private val follow = Animatable(0f)
    private val pull: Animatable<Float, AnimationVector1D> = Animatable(0f)
    private val rounding = Animatable(0f)
    private var dismissible = true
    private var threshold = 1f
    private var strength = 1f
    private var lastRumble = 0L
    private var deadZone = 0f
    private var felt = 0f
    private var idle: Job? = null

    fun start(key: String, canDismiss: Boolean, thresholdPx: Float, deadZonePx: Float) {
        frozen = null
        activeKey = key
        dismissible = canDismiss
        strength = IslandShade.elasticity
        threshold = thresholdPx * strength.coerceAtLeast(MIN_BREAK_SCALE)
        raw = 0f
        lastRumble = 0L
        deadZone = deadZonePx
        felt = 0f
        detached = false
        scope.launch {
            follow.snapTo(0f)
            pull.snapTo(0f)
        }
    }

    fun drag(context: Context, delta: Float) {
        if (activeKey == null) return
        raw += delta
        val distance = abs(raw)
        val attached = raw * friction()
        if (dismissible && !detached && distance >= threshold) {
            detached = true
            stopRumble(context)
            IslandHaptics.swipeDetach(context)
            scope.launch { follow.animateTo(1f, motionSpring(0.6f, 700f)) }
            scope.launch { pull.animateTo(0f, motionSpring(0.55f, 500f)) }
            scope.launch { rounding.animateTo(1f, IslandMotion.expressiveFastSpatial()) }
            return
        }
        if (detached && distance < threshold * REATTACH) {
            detached = false
            IslandHaptics.swipeAttach(context)
            scope.launch { follow.animateTo(0f, motionSpring(0.7f, 700f)) }
        }
        if (!detached) {
            scope.launch {
                pull.snapTo(attached)
                rounding.snapTo((distance / threshold).coerceIn(0f, 1f))
            }
        }
        // Finger jitter stays inside the dead zone, so a resting finger goes quiet
        if (!detached && abs(raw - felt) >= deadZone) {
            felt = raw
            if (strength > 0f) rumble(context, (distance / threshold).coerceIn(0f, 1f) * strength.coerceAtMost(1f))
        }
    }

    // One unbroken buzz whose strength follows the pull, ending shortly after the finger rests
    private fun rumble(context: Context, pressure: Float) {
        val now = SystemClock.uptimeMillis()
        if (now - lastRumble >= RUMBLE_UPDATE_MS) {
            lastRumble = now
            IslandHaptics.swipeRumble(context, pressure)
        }
        idle?.cancel()
        idle = scope.launch {
            delay(RUMBLE_IDLE_MS)
            stopRumble(context)
        }
    }

    fun stopRumble(context: Context) {
        idle?.cancel()
        lastRumble = 0L
        IslandHaptics.swipeRumbleStop(context)
    }

    suspend fun flingOut(width: Float) {
        val direction = if (raw >= 0f) 1f else -1f
        val start = offset()
        detached = true
        follow.snapTo(1f)
        raw = start
        Animatable(start).animateTo(direction * width * 1.1f, IslandMotion.fling()) { raw = value }
    }

    fun release() {
        val from = raw
        detached = false
        scope.launch { pull.animateTo(0f, motionSpring(0.6f, 500f)) }
        scope.launch { rounding.animateTo(0f, IslandMotion.expressiveDefaultSpatial()) }
        scope.launch {
            Animatable(from).animateTo(0f, motionSpring(0.62f, 450f)) { raw = value }
            follow.snapTo(0f)
            activeKey = null
        }
    }

    // Keeps the old order until the neighbours have settled, as the dragged card is about to leave it
    fun finish() {
        frozen = order
        raw = 0f
        detached = false
        scope.launch { follow.snapTo(0f) }
        scope.launch { pull.animateTo(0f, motionSpring(0.6f, 500f)) }
        scope.launch {
            rounding.animateTo(0f, IslandMotion.expressiveDefaultSpatial())
            activeKey = null
            frozen = null
        }
    }

    // 0 follows the finger freely, 1 is the default stickiness, 2 holds twice as hard
    private fun friction(): Float = when {
        !dismissible -> PINNED_FRICTION
        strength <= 1f -> 1f - (1f - FRICTION) * strength
        else -> FRICTION / strength
    }

    fun offset(): Float = lerp(raw * friction(), raw, follow.value)

    private fun steps(key: String): Int? {
        val keys = frozen ?: order
        val active = keys.indexOf(activeKey ?: return null)
        val own = keys.indexOf(key)
        return if (active < 0 || own < 0) null else own - active
    }

    fun offsetFor(key: String): Float {
        if (key == activeKey) return offset()
        val distance = abs(steps(key) ?: return 0f)
        return pull.value * NEIGHBOR_PULL.getOrElse(distance - 1) { 0f } * strength.coerceAtMost(1.5f)
    }

    private fun amount(): Float = rounding.value.coerceIn(0f, 1f)
    fun roundTop(key: String): Float = steps(key).let { if (it == 0 || it == 1) amount() else 0f }
    fun roundBottom(key: String): Float = steps(key).let { if (it == 0 || it == -1) amount() else 0f }

    private companion object {
        const val RUMBLE_UPDATE_MS = 40L
        const val RUMBLE_IDLE_MS = 110L
    }
}

internal val LocalShadeSwipe = compositionLocalOf<ShadeSwipe?> { null }
