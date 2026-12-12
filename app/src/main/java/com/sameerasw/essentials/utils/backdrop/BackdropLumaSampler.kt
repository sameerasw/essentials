package com.sameerasw.essentials.utils.backdrop

import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.view.SurfaceControl
import com.sameerasw.essentials.utils.PrivilegedMode
import com.sameerasw.essentials.utils.ShellUtils

private const val BIND_RETRY_MS = 10_000L

/** Reports whether the screen behind an area is light. Call from the main thread. */
object BackdropLumaSampler {
    private val handler = Handler(Looper.getMainLooper())
    private val sessions = HashMap<Int, Session>()
    private var nextKey = 0
    private var connection: LumaConnection? = null
    private var service: ILumaSampler? = null
    private var lastBindAttempt = -BIND_RETRY_MS

    private val callback = object : ILumaCallback.Stub() {
        override fun onLightChanged(key: Int, light: Boolean) {
            handler.post { sessions[key]?.onChanged?.invoke(light) }
        }
    }

    fun isSupported(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ShellUtils.resolveMode(context) != PrivilegedMode.DHIZUKU

    fun open(context: Context, onReady: () -> Unit, onChanged: (Boolean?) -> Unit): Session =
        Session(context.applicationContext, nextKey++, onReady, onChanged).also { sessions[it.key] = it }

    class Session internal constructor(
        private val context: Context,
        internal val key: Int,
        internal val onReady: () -> Unit,
        internal val onChanged: (Boolean?) -> Unit,
    ) {
        private val requested = Rect()
        private var requestedDisplay = -1
        internal var isSampling = false

        fun sample(displayId: Int, area: Rect, stopLayer: () -> SurfaceControl?) {
            if (!isSupported(context)) return
            if (isSampling && requested == area && requestedDisplay == displayId) return
            val sampler = service ?: return bind(context)
            val layer = stopLayer()
            runCatching { sampler.start(key, displayId, layer, area, callback) }
                .onSuccess {
                    requested.set(area)
                    requestedDisplay = displayId
                    isSampling = true
                }
        }

        fun pause() {
            if (!isSampling) return
            isSampling = false
            runCatching { service?.stop(key) }
        }

        fun close() {
            pause()
            sessions.remove(key)
            if (sessions.isEmpty()) unbind()
        }
    }

    private fun bind(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (connection != null || now - lastBindAttempt < BIND_RETRY_MS) return
        lastBindAttempt = now
        connection = LumaConnection.open(context, ::onBinder)
    }

    private fun onBinder(binder: IBinder?) {
        service = binder?.takeIf { it.pingBinder() }?.let { ILumaSampler.Stub.asInterface(it) }
        sessions.values.toList().forEach {
            if (service != null) {
                it.onReady()
            } else {
                it.isSampling = false
                it.onChanged(null)
            }
        }
        if (service == null) unbind()
    }

    private fun unbind() {
        val current = connection ?: return
        connection = null
        if (service != null) lastBindAttempt = -BIND_RETRY_MS
        service = null
        current.disconnect()
    }
}
