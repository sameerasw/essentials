package com.sameerasw.essentials.island.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.sameerasw.essentials.island.model.IslandBeat
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

internal class MovingGlowSource(val beat: IslandBeat?, val positionMs: (() -> Long)?, val lights: Boolean)

internal object MovingGlowLink {
    var player by mutableStateOf<MovingGlowSource?>(null)
}

internal class MovingGlowFrame(val drift: Float, val pulse: Float, val beatIndex: Long, val onBeat: Boolean)

internal fun movingGlowFrame(frameNanos: Long, beat: IslandBeat?, positionMs: (() -> Long)?, animate: Boolean): MovingGlowFrame {
    if (beat == null || positionMs == null) {
        val drift = ((frameNanos / 1_000_000L) % LOOP_MS).toFloat() / LOOP_MS * TWO_PI
        return MovingGlowFrame(drift, 0f, 0L, false)
    }
    val beats = (positionMs() - beat.offsetMs) / beat.periodMs
    val whole = floor(beats)
    val index = whole.toLong()
    val accent = if (Math.floorMod(index, BEATS_PER_BAR) == 0L) 1f else OFF_BEAT_ACCENT
    val pulse = if (animate) exp(-(beats - whole) * KICK_DECAY) * accent else 0f
    return MovingGlowFrame((beats / DRIFT_BEATS % 1f) * TWO_PI, pulse, index, true)
}

@Composable
internal fun rememberMovingGlowClock(animate: Boolean): State<Long> {
    val clock = remember { mutableLongStateOf(0L) }
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        while (true) withFrameNanos { clock.longValue = it }
    }
    return clock
}

internal fun DrawScope.drawMovingGlow(
    area: Rect,
    color: Color,
    strength: Float,
    glowSize: Float,
    frame: MovingGlowFrame,
    lights: Boolean,
    fromBottom: Boolean,
    hsv: FloatArray,
) {
    val w = area.width
    val h = area.height
    if (w <= 0f || h <= 0f || strength <= 0f) return
    val pulse = frame.pulse
    fun y(fraction: Float) = if (fromBottom) area.bottom - h * fraction else area.top + h * fraction
    val near = y(0f)
    val far = y(1f)
    val canvas = drawContext.canvas.nativeCanvas
    val layer = canvas.saveLayer(area.left, area.top, area.right, area.bottom, null)
    drawRect(
        Brush.verticalGradient(
            0f to color.copy(alpha = ((if (frame.onBeat) 0.3f + 0.35f * pulse else 0.45f) * strength).coerceAtMost(1f)),
            1f to color.copy(alpha = (0.18f * strength).coerceAtMost(1f)),
            startY = near,
            endY = far,
        ),
        topLeft = area.topLeft,
        size = area.size,
    )
    if (lights) {
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        val baseHue = hsv[0]
        val baseSat = if (hsv[1] < 0.08f) hsv[1] else max(hsv[1], 0.6f)
        val baseVal = max(hsv[2], 0.75f)
        LIGHTS.forEachIndexed { i, light ->
            val t = frame.drift * light.speed + light.offset
            val spot = if (frame.onBeat && Math.floorMod(frame.beatIndex, LIGHTS.size.toLong()) == i.toLong()) pulse else 0f
            hsv[0] = (baseHue + light.hueShift + 360f) % 360f
            hsv[1] = (baseSat * (light.saturation + 0.3f * sin(t * 2f + i)) + 0.25f * pulse + 0.15f * spot).coerceIn(0f, 1f)
            hsv[2] = baseVal
            val level = if (frame.onBeat) 0.4f + 0.45f * pulse + 0.3f * spot else 0.6f + 0.4f * sin(t * 3f + i * 2f)
            val c = Color(android.graphics.Color.HSVToColor(hsv)).copy(alpha = (0.9f * strength * level).coerceIn(0f, 1f))
            val center = Offset(area.left + w * (light.x + 0.18f * sin(t)), y(0.1f + 0.15f * sin(t + i)))
            val swell = if (frame.onBeat) 0.8f + 0.3f * pulse + 0.1f * spot else 0.8f + 0.2f * sin(t * 2f)
            val radius = (max(w * 0.3f, h * 1.1f) * glowSize * swell).coerceAtLeast(1f)
            drawCircle(Brush.radialGradient(listOf(c, c.copy(alpha = 0f)), center, radius), radius, center)
        }
    }
    drawRect(
        Brush.verticalGradient(
            0f to Color.White,
            0.6f to Color.White.copy(alpha = if (fromBottom) 0.5f else 0.75f),
            1f to Color.White.copy(alpha = if (fromBottom) 0f else 0.2f),
            startY = near,
            endY = far,
        ),
        topLeft = area.topLeft,
        size = area.size,
        blendMode = BlendMode.DstIn,
    )
    canvas.restoreToCount(layer)
}

@Composable
internal fun rememberPowerSaveMode(): Boolean {
    val context = LocalContext.current
    val power = remember(context) { context.getSystemService(PowerManager::class.java) }
    var powerSave by remember(power) { mutableStateOf(power?.isPowerSaveMode == true) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                powerSave = power?.isPowerSaveMode == true
            }
        }
        ContextCompat.registerReceiver(
            context, receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
    return powerSave
}

private class Light(val x: Float, val hueShift: Float, val saturation: Float, val speed: Float, val offset: Float)

private val LIGHTS = listOf(
    Light(x = 0.15f, hueShift = -24f, saturation = 1f, speed = 1f, offset = 0f),
    Light(x = 0.4f, hueShift = 0f, saturation = 0.75f, speed = 2f, offset = 2.1f),
    Light(x = 0.62f, hueShift = 30f, saturation = 1.2f, speed = 3f, offset = 4.2f),
    Light(x = 0.85f, hueShift = -10f, saturation = 0.9f, speed = 2f, offset = 5.3f),
)

private const val LOOP_MS = 9_000L
private const val TWO_PI = (2 * PI).toFloat()
private const val KICK_DECAY = 3f
private const val BEATS_PER_BAR = 4L
private const val OFF_BEAT_ACCENT = 0.65f
private const val DRIFT_BEATS = 16f
