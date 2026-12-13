package com.sameerasw.essentials.utils.backdrop

import android.graphics.Rect
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.CompositionSamplingListener
import android.view.SurfaceControl
import kotlin.system.exitProcess

private const val REPORT_INTERVAL_MS = 1000L
private const val LIGHT_ABOVE = 0.55f
private const val DARK_BELOW = 0.45f

class LumaSamplerService : ILumaSampler.Stub() {
    private val handler = Handler(HandlerThread("luma").apply { start() }.looper)
    private val samplers = HashMap<Int, Sampler>()
    private val states = HashMap<Int, Boolean>()

    override fun start(key: Int, displayId: Int, stopLayer: SurfaceControl?, area: Rect, callback: ILumaCallback) {
        handler.post {
            remove(key)
            val sampler = Sampler(key, stopLayer, callback)
            runCatching { CompositionSamplingListener.register(sampler, displayId, stopLayer, area) }
                .onSuccess { samplers[key] = sampler }
                .onFailure { stopLayer?.release() }
        }
    }

    override fun stop(key: Int) {
        handler.post { remove(key) }
    }

    override fun destroy() {
        exitProcess(0)
    }

    private fun remove(key: Int) {
        samplers.remove(key)?.release()
    }

    private inner class Sampler(
        private val key: Int,
        private val stopLayer: SurfaceControl?,
        private val callback: ILumaCallback,
    ) : CompositionSamplingListener({ handler.post(it) }) {
        private var luma = 0f
        private var lastReport = 0L
        private var pending = false
        private var reported = false
        private val report = Runnable { report() }

        override fun onSampleCollected(medianLuma: Float) {
            luma = medianLuma
            if (pending) return
            pending = true
            handler.postDelayed(report, (lastReport + REPORT_INTERVAL_MS - SystemClock.uptimeMillis()).coerceAtLeast(0L))
        }

        private fun report() {
            pending = false
            lastReport = SystemClock.uptimeMillis()
            val previous = states[key]
            val light = when (previous) {
                true -> luma >= DARK_BELOW
                false -> luma > LIGHT_ABOVE
                null -> luma > 0.5f
            }
            if (reported && light == previous) return
            reported = true
            states[key] = light
            runCatching { callback.onLightChanged(key, light) }
        }

        fun release() {
            handler.removeCallbacks(report)
            runCatching { CompositionSamplingListener.unregister(this) }
            stopLayer?.release()
        }
    }
}
