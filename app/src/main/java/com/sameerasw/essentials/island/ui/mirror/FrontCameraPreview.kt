package com.sameerasw.essentials.island.ui.mirror

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import android.view.Surface
import android.view.TextureView
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs

@Composable
fun FrontCameraPreview(
    zoomFactor: Float,
    active: Boolean,
    modifier: Modifier = Modifier,
    onBitmapProviderReady: ((() -> Bitmap?)?) -> Unit = {},
    onUnavailable: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentZoom by rememberUpdatedState(zoomFactor)
    val onUnavailableLatest by rememberUpdatedState(onUnavailable)

    var resumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> resumed = true
                Lifecycle.Event.ON_PAUSE -> resumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val controller = remember(context) { FrontCameraController(context) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }

    LaunchedEffect(active, resumed, textureViewRef) {
        val view = textureViewRef ?: return@LaunchedEffect
        if (active && resumed && view.isAvailable) {
            controller.start(view, currentZoom, onUnavailableLatest)
        } else {
            controller.stop()
        }
    }

    LaunchedEffect(zoomFactor, active, resumed) {
        if (active && resumed) {
            controller.updateZoom(zoomFactor)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onBitmapProviderReady(null)
            controller.release()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = true
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        textureViewRef = this@apply
                        onBitmapProviderReady { runCatching { this@apply.bitmap }.getOrNull() }
                        if (active && resumed) {
                            controller.start(this@apply, currentZoom, onUnavailableLatest)
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                        controller.configureTransform(this@apply, width, height, currentZoom)
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        onBitmapProviderReady(null)
                        controller.stop()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
                textureViewRef = this
            }
        },
        update = { view ->
            if (view.isAvailable) {
                controller.configureTransform(view, view.width, view.height, currentZoom)
            }
        },
    )
}

private class FrontCameraController(
    private val context: Context,
) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var previewBuilder: CaptureRequest.Builder? = null
    private var textureView: TextureView? = null

    private var previewSize = Size(1280, 720)
    private var sensorOrientation = 270
    private var activeArraySize: Rect? = null
    private var maxDigitalZoom = 1f
    private var requestedZoom = 1f
    private var hardwareZoomActive = false
    private var running = false

    private fun ensureThread(): Handler {
        val existing = handler
        if (existing != null && thread?.isAlive == true) return existing
        val t = HandlerThread("NotchMirrorCamera").apply { start() }
        thread = t
        return Handler(t.looper).also { handler = it }
    }

    @SuppressLint("MissingPermission")
    fun start(view: TextureView, zoom: Float, onUnavailable: () -> Unit) {
        textureView = view
        requestedZoom = zoom
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        if (running) {
            configureTransform(view, view.width, view.height, zoom)
            return
        }
        val info = findFrontCamera()
        if (info == null) {
            onUnavailable()
            return
        }
        val (cameraId, characteristics) = info
        sensorOrientation = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 270
        activeArraySize = characteristics.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
        maxDigitalZoom = characteristics.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1f
        val map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        previewSize = choosePreviewSize(map?.getOutputSizes(SurfaceTexture::class.java))

        running = true
        val bgHandler = ensureThread()
        try {
            cameraManager.openCamera(
                cameraId,
                object : CameraDevice.StateCallback() {
                    override fun onOpened(device: CameraDevice) {
                        if (!running) {
                            device.close()
                            return
                        }
                        cameraDevice = device
                        createPreviewSession(device, view, bgHandler)
                    }

                    override fun onDisconnected(device: CameraDevice) {
                        device.close()
                        if (cameraDevice === device) cameraDevice = null
                    }

                    override fun onError(device: CameraDevice, error: Int) {
                        device.close()
                        if (cameraDevice === device) cameraDevice = null
                        running = false
                        view.post { onUnavailable() }
                    }
                },
                bgHandler,
            )
        } catch (_: Exception) {
            running = false
            onUnavailable()
        }
    }

    private fun createPreviewSession(device: CameraDevice, view: TextureView, bgHandler: Handler) {
        val surfaceTexture = view.surfaceTexture ?: return
        surfaceTexture.setDefaultBufferSize(previewSize.width, previewSize.height)
        val surface = Surface(surfaceTexture)
        try {
            val builder = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                addTarget(surface)
                set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                applyHardwareZoom(this, requestedZoom)
            }
            previewBuilder = builder
            view.post { configureTransform(view, view.width, view.height, requestedZoom) }
            @Suppress("DEPRECATION")
            device.createCaptureSession(
                listOf(surface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (!running || cameraDevice == null) {
                            session.close()
                            return
                        }
                        captureSession = session
                        try {
                            session.setRepeatingRequest(builder.build(), null, bgHandler)
                        } catch (_: Exception) {
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) = Unit
                },
                bgHandler,
            )
        } catch (_: Exception) {
        }
    }

    fun updateZoom(zoom: Float) {
        requestedZoom = zoom
        val session = captureSession
        val builder = previewBuilder
        val view = textureView
        if (session != null && builder != null) {
            applyHardwareZoom(builder, zoom)
            try {
                session.setRepeatingRequest(builder.build(), null, handler)
            } catch (_: Exception) {
            }
        }
        if (view != null && view.isAvailable) {
            configureTransform(view, view.width, view.height, zoom)
        }
    }

    private fun applyHardwareZoom(builder: CaptureRequest.Builder, zoom: Float) {
        val rect = activeArraySize
        if (rect == null || maxDigitalZoom <= 1.05f) {
            hardwareZoomActive = false
            return
        }
        val clamped = zoom.coerceIn(1f, maxDigitalZoom)
        hardwareZoomActive = clamped <= maxDigitalZoom
        val cropW = (rect.width() / clamped).toInt().coerceAtLeast(1)
        val cropH = (rect.height() / clamped).toInt().coerceAtLeast(1)
        val left = ((rect.width() - cropW) / 2).coerceAtLeast(0)
        val top = ((rect.height() - cropH) / 2).coerceAtLeast(0)
        builder.set(CaptureRequest.SCALER_CROP_REGION, Rect(left, top, left + cropW, top + cropH))
    }

    fun configureTransform(view: TextureView, viewWidth: Int, viewHeight: Int, zoom: Float) {
        if (viewWidth <= 0 || viewHeight <= 0) return
        val rotation = currentDisplayRotation()
        val matrix = Matrix()
        val centerX = viewWidth / 2f
        val centerY = viewHeight / 2f
        val matrixZoom = if (hardwareZoomActive) 1f else zoom.coerceAtLeast(1f)

        if (rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270) {
            val viewRect = RectF(0f, 0f, viewWidth.toFloat(), viewHeight.toFloat())
            val bufferRect = RectF(0f, 0f, previewSize.height.toFloat(), previewSize.width.toFloat())
            bufferRect.offset(centerX - bufferRect.centerX(), centerY - bufferRect.centerY())
            matrix.setRectToRect(viewRect, bufferRect, Matrix.ScaleToFit.FILL)
            val scale = maxOf(
                viewWidth.toFloat() / previewSize.height,
                viewHeight.toFloat() / previewSize.width,
            ) * matrixZoom
            matrix.postScale(scale, scale, centerX, centerY)
            matrix.postRotate(90f * (rotation - 2), centerX, centerY)
        } else {
            val sensorRotated = sensorOrientation == 90 || sensorOrientation == 270
            val bufW = (if (sensorRotated) previewSize.height else previewSize.width).toFloat()
            val bufH = (if (sensorRotated) previewSize.width else previewSize.height).toFloat()
            val viewRatio = viewWidth.toFloat() / viewHeight.toFloat()
            val bufRatio = bufW / bufH
            val scaleX = (if (viewRatio < bufRatio) bufRatio / viewRatio else 1f) * matrixZoom
            val scaleY = (if (viewRatio > bufRatio) viewRatio / bufRatio else 1f) * matrixZoom
            matrix.setScale(scaleX, scaleY, centerX, centerY)
            if (rotation == Surface.ROTATION_180) {
                matrix.postRotate(180f, centerX, centerY)
            }
        }
        view.setTransform(matrix)
    }

    private fun currentDisplayRotation(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { context.display?.rotation }.getOrNull() ?: Surface.ROTATION_0
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.rotation
        }

    private fun findFrontCamera(): Pair<String, CameraCharacteristics>? {
        return try {
            for (id in cameraManager.cameraIdList) {
                val chars = cameraManager.getCameraCharacteristics(id)
                if (chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT) {
                    return id to chars
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun choosePreviewSize(sizes: Array<Size>?): Size {
        if (sizes.isNullOrEmpty()) return Size(1280, 720)
        val preferred = sizes
            .filter { it.width in 480..1280 && it.height in 360..1280 }
            .maxByOrNull { size ->
                val areaScore = size.width * size.height
                val ratioDiff = abs(size.width.toFloat() / size.height - 4f / 3f)
                areaScore - (ratioDiff * 200_000f).toInt()
            }
        return preferred ?: sizes.minByOrNull { abs(it.width - 1280) + abs(it.height - 720) } ?: sizes[0]
    }

    fun stop() {
        running = false
        try {
            captureSession?.close()
        } catch (_: Exception) {
        }
        captureSession = null
        previewBuilder = null
        try {
            cameraDevice?.close()
        } catch (_: Exception) {
        }
        cameraDevice = null
    }

    fun release() {
        stop()
        thread?.quitSafely()
        thread = null
        handler = null
        textureView = null
    }
}
