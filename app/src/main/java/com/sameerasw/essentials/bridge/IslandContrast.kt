package com.sameerasw.essentials.bridge

import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.SurfaceControl
import com.sameerasw.essentials.utils.backdrop.BackdropLumaSampler
import com.sameerasw.island.bridge.api.IslandBridgeContract

// Tells the Island app whether the screen behind its Duo ring is light
internal object IslandContrast {
    private class Request(val displayId: Int, val layer: SurfaceControl?, val area: Rect)

    private val handler = Handler(Looper.getMainLooper())
    private var session: BackdropLumaSampler.Session? = null
    private var request: Request? = null

    fun start(context: Context, displayId: Int, layer: SurfaceControl?, area: Rect, onChanged: (Int) -> Unit) {
        handler.post {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !BackdropLumaSampler.isSupported(context)) {
                layer?.release()
                return@post
            }
            release()
            request = Request(displayId, layer, area)
            val current = session ?: BackdropLumaSampler.open(context, onReady = ::sample) { light ->
                onChanged(
                    when (light) {
                        null -> IslandBridgeContract.BACKDROP_UNKNOWN
                        true -> IslandBridgeContract.BACKDROP_LIGHT
                        false -> IslandBridgeContract.BACKDROP_DARK
                    },
                )
            }.also { session = it }
            // A new window can cover the same area
            current.pause()
            sample()
        }
    }

    fun stop() {
        handler.post {
            session?.close()
            session = null
            release()
        }
    }

    private fun sample() {
        val current = request ?: return
        session?.sample(current.displayId, current.area) { current.layer?.takeIf { it.isValid } }
    }

    private fun release() {
        request?.layer?.release()
        request = null
    }
}
