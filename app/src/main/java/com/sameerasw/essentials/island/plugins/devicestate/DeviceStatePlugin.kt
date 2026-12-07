package com.sameerasw.essentials.island.plugins.devicestate

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.CompactCell
import com.sameerasw.essentials.island.model.CompactPlacement
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.IslandPriority
import com.sameerasw.essentials.island.model.LineContent
import com.sameerasw.essentials.island.plugins.BaseIslandPlugin
import com.sameerasw.essentials.island.ui.components.islandAccent
import kotlinx.coroutines.launch

class DeviceStatePlugin : BaseIslandPlugin() {
    override val id = "device_state"

    override val settingKeys = setOf(
        SettingsRepository.KEY_ISLAND_SHOW_DEVICE_STATE,
        SettingsRepository.KEY_ISLAND_DEVICE_STATE_KEEP_UNTIL_DISMISS,
    )

    private enum class Lock { Locked, UnlockedOnKeyguard, Unlocked, Hidden }

    private val keyguard by lazy { context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager }
    private val power by lazy { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    private var state = Lock.Hidden
    private var registered = false
    private var dismissedEarly = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_USER_PRESENT -> onUnlocked()
                else -> update()
            }
        }
    }

    private val poll = object : Runnable {
        override fun run() {
            update()
        }
    }

    private val hide = Runnable {
        if (state == Lock.Unlocked) {
            state = Lock.Hidden
            render()
        }
    }

    private val autoHide = Runnable {
        autoHidePending = false
        when (state) {
            Lock.UnlockedOnKeyguard -> dismissedEarly = true
            Lock.Unlocked -> state = Lock.Hidden
            else -> return@Runnable
        }
        render()
    }

    private var autoHidePending = false

    private fun scheduleAutoHide() {
        val handler = ctx?.mainHandler ?: return
        if (autoHidePending) return
        autoHidePending = true
        handler.postDelayed(autoHide, AUTO_HIDE_MS)
    }

    private fun cancelAutoHide() {
        ctx?.mainHandler?.removeCallbacks(autoHide)
        autoHidePending = false
        dismissedEarly = false
    }

    private fun keepUntilDismiss() =
        settings.getBoolean(SettingsRepository.KEY_ISLAND_DEVICE_STATE_KEEP_UNTIL_DISMISS, true)

    override fun onStart() {
        context.registerReceiver(
            receiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            },
        )
        registered = true
        state = if (keyguard?.isKeyguardLocked == true) readKeyguardState() else Lock.Hidden
    }

    override fun onStop() {
        ctx?.mainHandler?.removeCallbacks(poll)
        ctx?.mainHandler?.removeCallbacks(hide)
        cancelAutoHide()
        if (registered) {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
            registered = false
        }
        state = Lock.Hidden
    }

    override fun refresh() {
        update()
    }

    private fun readKeyguardState(): Lock =
        if (keyguard?.isDeviceLocked == true) Lock.Locked else Lock.UnlockedOnKeyguard

    private fun update() {
        val handler = ctx?.mainHandler ?: return
        handler.removeCallbacks(poll)
        if (keyguard?.isKeyguardLocked == true) {
            handler.removeCallbacks(hide)
            val next = readKeyguardState()
            if (next == Lock.Locked) {
                cancelAutoHide()
            } else if (state == Lock.Locked && !keepUntilDismiss()) {
                scheduleAutoHide()
            }
            state = next
            if (power?.isInteractive == true) handler.postDelayed(poll, POLL_MS)
        } else if (state == Lock.Locked || state == Lock.UnlockedOnKeyguard) {
            onUnlocked()
            return
        }
        render()
    }

    private fun onUnlocked() {
        val handler = ctx?.mainHandler ?: return
        handler.removeCallbacks(poll)
        if (state == Lock.Hidden || state == Lock.Unlocked) return
        val wasOpen = state == Lock.UnlockedOnKeyguard
        handler.removeCallbacks(hide)
        if (!keepUntilDismiss()) {
            if (dismissedEarly) {
                cancelAutoHide()
                state = Lock.Hidden
                render()
                return
            }
            state = Lock.Unlocked
            scheduleAutoHide()
            render()
            return
        }
        cancelAutoHide()
        if (wasOpen) {
            state = Lock.Hidden
            render()
            return
        }
        state = Lock.Unlocked
        handler.postDelayed(hide, UNLOCK_REVEAL_MS)
        render()
    }

    private fun render() {
        if (ctx == null || state == Lock.Hidden || dismissedEarly || !settings.isIslandShowDeviceStateEnabled()) {
            publish(null)
            return
        }
        val locked = state == Lock.Locked
        publish(
            IslandItem(
                key = KEY,
                priority = IslandPriority.DEVICE_STATE,
                placement = CompactPlacement.Dynamic,
                compact = listOf(
                    CompactCell("device_state.lock") { LockIcon(locked) },
                ),
                line = LineContent(
                    icon = { LockIcon(locked) },
                    start = context.getString(R.string.island_show_device_state_title),
                    end = context.getString(if (locked) R.string.island_device_state_locked else R.string.island_device_state_unlocked),
                ),
            )
        )
    }

    companion object {
        const val KEY = "device_state"
        private const val POLL_MS = 250L
        private const val UNLOCK_REVEAL_MS = 350L
        private const val AUTO_HIDE_MS = 2_000L
    }
}

@Composable
private fun LockIcon(locked: Boolean) {
    val open = remember { Animatable(1f) }
    val pop = remember { Animatable(1f) }
    LaunchedEffect(locked) {
        launch {
            open.animateTo(
                if (locked) 0f else 1f,
                spring(dampingRatio = if (locked) 0.55f else 0.45f, stiffness = if (locked) 700f else 380f),
            )
        }
        launch {
            pop.snapTo(1f)
            pop.animateTo(if (locked) 0.88f else 1.08f, spring(stiffness = 2200f))
            pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 500f))
        }
    }
    val tint = islandAccent()
    Canvas(
        Modifier
            .size(24.dp)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        val u = size.minDimension / 24f
        val p = open.value
        scale(pop.value * FIT) {
            val bodyTop = 12f * u
            val bodyHeight = 9.5f * u
            val stroke = 2.4f * u
            val shackleWidth = 8.5f * u
            val left = (size.width - shackleWidth) / 2f
            val right = left + shackleWidth
            val radius = shackleWidth / 2f
            val legTop = 8.5f * u
            val legBottom = bodyTop + 1.5f * u
            val rightBottom = legBottom - 3f * u * p.coerceIn(0f, 1f)
            val shackle = Path().apply {
                moveTo(left, legBottom)
                lineTo(left, legTop)
                arcTo(
                    androidx.compose.ui.geometry.Rect(left, legTop - radius, right, legTop + radius),
                    180f, 180f, false,
                )
                lineTo(right, rightBottom)
            }
            translate(top = -2.2f * u * p) {
                rotate(-10f * p, pivot = Offset(left, legBottom)) {
                    drawPath(shackle, tint, style = Stroke(width = stroke, cap = StrokeCap.Round))
                }
            }
            drawRoundRect(
                color = tint,
                topLeft = Offset(5f * u, bodyTop),
                size = Size(14f * u, bodyHeight),
                cornerRadius = CornerRadius(3f * u),
            )
            drawCircle(Color.Black, radius = 1.6f * u, center = Offset(size.width / 2f, bodyTop + bodyHeight / 2f), blendMode = BlendMode.Clear)
        }
    }
}

private const val FIT = 0.86f
