package com.sameerasw.essentials.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.PowerManager
import android.view.Surface
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.utils.DeviceUtils
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

enum class SeasonalEffect { Snow }

object SeasonalEffects {
    fun isSupported(context: Context): Boolean = !DeviceUtils.isLowEndDevice(context)

    fun isAvailable(context: Context): Boolean = current() != null && isSupported(context)

    fun current(calendar: Calendar = Calendar.getInstance()): SeasonalEffect? =
        when (calendar.get(Calendar.MONTH)) {
            Calendar.DECEMBER -> SeasonalEffect.Snow
            else -> null
        }
}

@Composable
fun SeasonalEffectsOverlay(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val supported = remember(context) { SeasonalEffects.isSupported(context) }
    if (!supported) return
    val effect = remember { SeasonalEffects.current() } ?: return
    val enabled = rememberSeasonalEffectsEnabled(context)
    val powerSave = rememberPowerSave(context)
    if (!enabled || powerSave) return
    when (effect) {
        SeasonalEffect.Snow -> SnowOverlay(modifier)
    }
}

@Composable
private fun SnowOverlay(modifier: Modifier) {
    val context = LocalContext.current
    val dp = LocalDensity.current.density
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val flakeColor = if (dark) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    val field = remember { SnowField() }
    val sprite = remember { softFlakeSprite() }
    val tint = remember(flakeColor) { ColorFilter.tint(flakeColor) }
    val tilt = remember { Tilt() }
    val configuration = LocalConfiguration.current
    LaunchedEffect(configuration) { tilt.rotation = displayRotation(context) }
    var resumed by remember { mutableStateOf(false) }
    val clock = remember { mutableLongStateOf(0L) }

    LifecycleResumeEffect(Unit) {
        resumed = true
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensors?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) = tilt.update(event.values[0], event.values[1])
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (sensor != null) tilt.active = sensors?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI) == true
        onPauseOrDispose {
            resumed = false
            sensors?.unregisterListener(listener)
            tilt.active = false
        }
    }

    LaunchedEffect(resumed) {
        if (!resumed) return@LaunchedEffect
        field.lastNanos = 0L
        while (true) withFrameNanos { clock.longValue = it }
    }

    Canvas(modifier) {
        val now = clock.longValue
        if (now == 0L || size.width <= 0f || size.height <= 0f) return@Canvas
        field.step(now, size.width, size.height, dp, tilt)
        val fadeTop = size.height * 0.06f
        val fadeBottom = size.height * 0.88f
        for (i in 0 until field.count) {
            val y = field.y[i]
            val edge = when {
                y < fadeTop -> (y / fadeTop).coerceAtLeast(0f)
                y > fadeBottom -> (1f - (y - fadeBottom) / (size.height - fadeBottom)).coerceAtLeast(0f)
                else -> 1f
            }
            val alpha = field.alpha[i] * edge * (if (dark) 1f else 0.55f)
            if (alpha < 0.02f) continue
            val half = (field.radius[i] * dp * SOFT_SCALE).roundToInt().coerceAtLeast(1)
            drawImage(
                image = sprite,
                dstOffset = IntOffset(field.x[i].roundToInt() - half, y.roundToInt() - half),
                dstSize = IntSize(half * 2, half * 2),
                alpha = alpha.coerceAtMost(1f),
                colorFilter = tint,
            )
        }
    }
}

private fun softFlakeSprite(): ImageBitmap {
    val size = SPRITE_PX
    val bitmap = ImageBitmap(size, size)
    val canvas = androidx.compose.ui.graphics.Canvas(bitmap)
    val c = size / 2f
    val paint = Paint().apply {
        isAntiAlias = true
        shader = RadialGradientShader(
            center = Offset(c, c),
            radius = c,
            colors = listOf(Color.White, Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.08f), Color.Transparent),
            colorStops = listOf(0f, 0.22f, 0.5f, 0.78f, 1f),
        )
    }
    canvas.drawCircle(Offset(c, c), c, paint)
    return bitmap
}

@Suppress("DEPRECATION")
private fun displayRotation(context: Context): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        context.display?.rotation
    } else {
        (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay?.rotation
    } ?: Surface.ROTATION_0

private class Tilt {
    @Volatile var rotation = Surface.ROTATION_0
    @Volatile var x = 0f
    @Volatile var y = 0.55f
    @Volatile var active = false

    fun update(rawX: Float, rawY: Float) {
        val (ax, ay) = when (rotation) {
            Surface.ROTATION_90 -> -rawY to rawX
            Surface.ROTATION_180 -> -rawX to -rawY
            Surface.ROTATION_270 -> rawY to -rawX
            else -> rawX to rawY
        }
        var nx = (-ax * 0.102f).coerceIn(-1f, 1f)
        var ny = (ay * 0.102f).coerceIn(-1f, 1f)
        if (abs(nx) < 0.06f) nx = 0f
        if (abs(nx) < 0.15f && abs(ny) < 0.25f) ny = 0.55f
        x = x * 0.82f + nx * 0.18f
        y = y * 0.82f + ny * 0.18f
    }
}

private class SnowField {
    val count = FLAKES
    val x = FloatArray(count)
    val y = FloatArray(count)
    val speed = FloatArray(count)
    val swayAmp = FloatArray(count)
    val swayFreq = FloatArray(count)
    val phase = FloatArray(count)
    val radius = FloatArray(count)
    val alpha = FloatArray(count)
    val layer = IntArray(count)
    var lastNanos = 0L
    private var elapsed = 0f
    private var width = 0f
    private var height = 0f

    fun step(now: Long, w: Float, h: Float, dp: Float, tilt: Tilt) {
        if (abs(w - width) > 80f || abs(h - height) > 80f) {
            width = w
            height = h
            for (i in 0 until count) spawn(i, w, h, dp, Random.nextFloat() * h)
        }
        val dt = if (lastNanos == 0L) 0f else ((now - lastNanos) / 1e9f).coerceIn(0f, 0.05f)
        lastNanos = now
        elapsed += dt
        val pull = if (tilt.active) tilt.x * TILT_STRENGTH * 115f * dp else 0f
        val fall = if (tilt.active) (1f - TILT_FALL) + tilt.y * TILT_FALL else 1f
        val margin = 26f * dp
        for (i in 0 until count) {
            val depth = 0.5f + 0.28f * layer[i]
            val sway = sin(elapsed * swayFreq[i] + phase[i]) * swayAmp[i]
            var fy = y[i] + speed[i] * fall * dt
            var fx = x[i] + (pull * depth + sway * 0.45f) * dt
            if (fy > h + margin) {
                fy = -14f * dp
                fx = Random.nextFloat() * (w + 2 * margin) - margin
            } else if (fy < -margin) {
                fy = h + 14f * dp
                fx = Random.nextFloat() * (w + 2 * margin) - margin
            }
            if (fx > w + margin) fx = -margin else if (fx < -margin) fx = w + margin
            x[i] = fx
            y[i] = fy
        }
    }

    private fun spawn(i: Int, w: Float, h: Float, dp: Float, startY: Float) {
        val roll = Random.nextFloat()
        val l = when {
            roll < 0.48f -> 0
            roll < 0.84f -> 1
            else -> 2
        }
        layer[i] = l
        when (l) {
            0 -> {
                speed[i] = rand(22f, 38f) * dp
                swayAmp[i] = rand(5f, 11f) * dp
                swayFreq[i] = rand(0.6f, 1.2f)
                alpha[i] = rand(0.35f, 0.55f)
                radius[i] = rand(1f, 1.6f)
            }
            1 -> {
                speed[i] = rand(42f, 68f) * dp
                swayAmp[i] = rand(10f, 18f) * dp
                swayFreq[i] = rand(0.8f, 1.5f)
                alpha[i] = rand(0.55f, 0.78f)
                radius[i] = rand(1.7f, 2.4f)
            }
            else -> {
                speed[i] = rand(68f, 102f) * dp
                swayAmp[i] = rand(14f, 25f) * dp
                swayFreq[i] = rand(1f, 1.7f)
                alpha[i] = rand(0.7f, 0.92f)
                radius[i] = rand(2.6f, 3.6f)
            }
        }
        phase[i] = Random.nextFloat() * TWO_PI
        x[i] = Random.nextFloat() * (w + 40f * dp) - 20f * dp
        y[i] = startY
    }

    private fun rand(from: Float, to: Float) = from + Random.nextFloat() * (to - from)
}

@Composable
private fun rememberSeasonalEffectsEnabled(context: Context): Boolean {
    val settings = remember(context) { SettingsRepository(context) }
    var enabled by remember { mutableStateOf(settings.isSeasonalEffectsEnabled()) }
    DisposableEffect(settings) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == SettingsRepository.KEY_SEASONAL_EFFECTS) enabled = settings.isSeasonalEffectsEnabled()
        }
        settings.registerOnSharedPreferenceChangeListener(listener)
        onDispose { settings.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return enabled
}

@Composable
private fun rememberPowerSave(context: Context): Boolean {
    val power = remember(context) { context.getSystemService(PowerManager::class.java) }
    var powerSave by remember { mutableStateOf(power?.isPowerSaveMode == true) }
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

private const val FLAKES = 70
private const val SPRITE_PX = 64
private const val SOFT_SCALE = 2.4f
private const val TILT_STRENGTH = 1f
private const val TILT_FALL = 0.55f
private const val TWO_PI = (2 * PI).toFloat()
