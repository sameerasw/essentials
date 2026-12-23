package com.sameerasw.essentials.utils

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.IBinder
import android.provider.Settings
import android.view.Display
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.lang.reflect.Method
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

class LinearBrightness(private val context: Context) {
    private val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "brightness-write") }
    private val latest = AtomicReference<Float?>(null)
    private var baseGamma = 0f
    private var service: Any? = null
    private var setBrightness: Method? = null

    fun begin() {
        baseGamma = gammaOf(read())
    }

    fun slide(dx: Float, rangePx: Float): Int {
        val gamma = (baseGamma + dx / rangePx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val (min, max) = range()
        submit((min + linearOf(gamma) * (max - min)).coerceIn(maxOf(min, MIN_LINEAR), max))
        return (gamma * 100f).roundToInt()
    }

    fun set(value: Float): Boolean {
        if (!ShellUtils.isAvailable(context) || !ShellUtils.hasPermission(context)) return false
        val (min, max) = range()
        submit((min + value * (max - min)).coerceIn(maxOf(min, MIN_LINEAR), max))
        return true
    }

    fun percent(): Int = (gammaOf(read()) * 100f).roundToInt()

    private fun info(): Any? =
        runCatching {
            val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY)
            Display::class.java.getMethod("getBrightnessInfo").invoke(display)
        }.getOrNull()

    private fun field(info: Any?, name: String): Float? =
        info?.let { runCatching { it.javaClass.getField(name).getFloat(it) }.getOrNull() }

    private fun range(): Pair<Float, Float> {
        val info = info()
        val min = field(info, "brightnessMinimum") ?: 0f
        val max = field(info, "brightnessMaximum") ?: 1f
        return if (max > min) min to max else 0f to 1f
    }

    private fun read(): Float {
        val (min, max) = range()
        val current = field(info(), "brightness") ?: legacyLevel()
        return ((current - min) / (max - min)).coerceIn(0f, 1f)
    }

    private fun legacyLevel(): Float =
        runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f
        }.getOrDefault(0.5f)

    private fun submit(value: Float) {
        if (latest.getAndSet(value) != null) return
        worker.execute {
            while (true) {
                val next = latest.getAndSet(null) ?: break
                write(next)
            }
        }
    }

    private fun write(value: Float) {
        if (writeBinder(value)) return
        if (ShellUtils.isAvailable(context) && ShellUtils.hasPermission(context)) {
            ShellUtils.runCommand(
                context,
                String.format(Locale.US, "cmd display set-brightness %.6f", value),
                notifyOnError = false,
            )
            return
        }
        runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                (value * 255f).roundToInt().coerceIn(1, 255),
            )
        }
    }

    private fun writeBinder(value: Float): Boolean {
        if (!ShellUtils.usesShizukuBinder(context)) return false
        return runCatching {
            if (service == null) {
                if (!ShizukuUtils.isShizukuAvailable() || !ShizukuUtils.hasPermission()) return false
                val binder = SystemServiceHelper.getSystemService(Context.DISPLAY_SERVICE) ?: return false
                val iface = Class.forName(DISPLAY_MANAGER)
                service = Class.forName("$DISPLAY_MANAGER\$Stub")
                    .getMethod("asInterface", IBinder::class.java)
                    .invoke(null, ShizukuBinderWrapper(binder))
                setBrightness = iface.getMethod("setBrightness", Int::class.javaPrimitiveType, Float::class.javaPrimitiveType)
            }
            setBrightness!!.invoke(service, Display.DEFAULT_DISPLAY, value)
            true
        }.getOrElse {
            service = null
            setBrightness = null
            false
        }
    }

    private fun gammaOf(linear: Float): Float {
        val norm = linear * 12f
        val ret = if (norm <= 1f) sqrt(norm) * R else A * ln(norm - B) + C
        return ret.coerceIn(0f, 1f)
    }

    private fun linearOf(gamma: Float): Float {
        val ret = if (gamma <= R) (gamma / R) * (gamma / R) else exp((gamma - C) / A) + B
        return (ret / 12f).coerceIn(0f, 1f)
    }

    companion object {
        private const val DISPLAY_MANAGER = "android.hardware.display.IDisplayManager"
        private const val MIN_LINEAR = 0.0001f
        private const val R = 0.5f
        private const val A = 0.17883277f
        private const val B = 0.28466892f
        private const val C = 0.55991073f
    }
}
