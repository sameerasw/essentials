package com.sameerasw.essentials.ui.activities

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.NotchMirrorShape
import com.sameerasw.essentials.island.service.CameraGeometryResolver
import com.sameerasw.essentials.island.state.CameraGeometry
import com.sameerasw.essentials.island.ui.mirror.FrontCameraPreview
import com.sameerasw.essentials.ui.theme.EssentialsTheme
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.PermissionUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import kotlin.math.roundToInt

class NotchMirrorActivity : ComponentActivity() {
    private var dismissHandler: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activeInstance = WeakReference(this)
        disableTransition()
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val settings = SettingsRepository(this)
        val geometry = CameraGeometryResolver.resolve(this, windowManager, settings)
        val shape = settings.getIslandMirrorShape()

        setContent {
            EssentialsTheme(
                pitchBlackTheme = settings.getBoolean(SettingsRepository.KEY_PITCH_BLACK_THEME_ENABLED),
            ) {
                NotchMirrorOverlay(
                    geometry = geometry,
                    shape = shape,
                    onFillLightChanged = { enabled ->
                        window.attributes = window.attributes.apply {
                            screenBrightness = if (enabled) 0.92f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                        }
                    },
                    registerDismiss = { handler -> dismissHandler = handler },
                    onClosed = { finishImmediately() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_TOGGLE) {
            dismissHandler?.invoke() ?: finishImmediately()
        }
    }

    override fun onDestroy() {
        if (activeInstance?.get() === this) activeInstance = null
        dismissHandler = null
        super.onDestroy()
    }

    private fun finishImmediately() {
        if (!isFinishing && !isDestroyed) {
            finish()
            disableTransition()
        }
    }

    private fun disableTransition() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    companion object {
        private const val ACTION_TOGGLE = "com.sameerasw.essentials.action.TOGGLE_NOTCH_MIRROR"
        private const val AUTO_CLOSE_IDLE_MS = 60_000L
        private var activeInstance: WeakReference<NotchMirrorActivity>? = null

        fun open(context: Context) {
            context.startActivity(
                Intent(context, NotchMirrorActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                },
            )
        }

        fun toggle(context: Context) {
            val active = activeInstance?.get()
            if (active != null && !active.isFinishing && !active.isDestroyed) {
                active.runOnUiThread {
                    active.dismissHandler?.invoke() ?: active.finishImmediately()
                }
            } else {
                open(context)
            }
        }
    }
}

@Composable
private fun NotchMirrorOverlay(
    geometry: CameraGeometry,
    shape: NotchMirrorShape,
    onFillLightChanged: (Boolean) -> Unit,
    registerDismiss: (() -> Unit) -> Unit,
    onClosed: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var hasPermission by remember { mutableStateOf(PermissionUtils.hasCameraPermission(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
    }

    var fillLight by remember { mutableStateOf(false) }
    var zoomFactor by remember { mutableFloatStateOf(1f) }
    var frozenBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var bitmapProvider by remember { mutableStateOf<(() -> Bitmap?)?>(null) }
    var cameraUnavailable by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var cardWidthPx by remember { mutableIntStateOf(0) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var closing by remember { mutableStateOf(false) }

    val reveal = remember { Animatable(0f) }

    fun dismiss() {
        if (closing) return
        if (frozenBitmap == null && hasPermission && !cameraUnavailable) {
            frozenBitmap = bitmapProvider?.invoke()
        }
        closing = true
        scope.launch {
            onFillLightChanged(false)
            reveal.animateTo(0f, tween(durationMillis = 260, easing = FastOutSlowInEasing))
            onClosed()
        }
    }

    DisposableEffect(Unit) {
        registerDismiss(::dismiss)
        onDispose { onFillLightChanged(false) }
    }

    BackHandler(enabled = true) { dismiss() }

    LaunchedEffect(Unit) {
        reveal.animateTo(
            1f,
            spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow),
        )
    }

    LaunchedEffect(interactionTick, closing) {
        if (closing) return@LaunchedEffect
        delay(60_000L)
        dismiss()
    }

    LaunchedEffect(fillLight) {
        onFillLightChanged(fillLight)
    }

    val (rawPreviewW, rawPreviewH, mirrorShape) = mirrorSpec(shape)
    val maxMirrorW = with(density) { (geometry.screenWidth / density.density - 56f).coerceAtLeast(160f).dp }
    val previewW = minOf(rawPreviewW, maxMirrorW)
    val previewH = if (shape == NotchMirrorShape.CIRCLE) previewW else rawPreviewH

    val marginPx = with(density) { 12.dp.roundToPx() }
    val topAnchorPx = (geometry.surfaceTop + geometry.compactHeight + with(density) { 8.dp.toPx() })
        .roundToInt()
        .coerceAtLeast(marginPx)
    val idealLeft = (geometry.centerX - cardWidthPx / 2f).roundToInt()
    val maxLeft = (geometry.screenWidth - cardWidthPx - marginPx).coerceAtLeast(marginPx)
    val cardLeftPx = if (cardWidthPx > 0) idealLeft.coerceIn(marginPx, maxLeft) else marginPx
    val pivotX = if (cardWidthPx > 0) {
        ((geometry.centerX - cardLeftPx) / cardWidthPx.toFloat()).coerceIn(0.15f, 0.85f)
    } else {
        0.5f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.32f * reveal.value))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { dismiss() },
    ) {
        Column(
            modifier = Modifier
                .offset { IntOffset(cardLeftPx, (topAnchorPx + dragY.roundToInt()).coerceAtLeast(0)) }
                .onSizeChanged { cardWidthPx = it.width }
                .graphicsLayer {
                    val p = reveal.value.coerceIn(0f, 1f)
                    scaleX = 0.14f + 0.86f * p
                    scaleY = 0.08f + 0.92f * p
                    translationY = -with(density) { 18.dp.toPx() } * (1f - p)
                    alpha = p
                    transformOrigin = TransformOrigin(pivotX, 0f)
                }
                .clip(RoundedCornerShape(32.dp))
                .background(if (fillLight) Color(0xFF141414) else Color.Black)
                .border(
                    width = if (fillLight) 2.5.dp else 1.dp,
                    color = if (fillLight) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(32.dp),
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { interactionTick++ }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onVerticalDrag = { _, amount ->
                            dragY = (dragY + amount).coerceIn(-160f, 32f)
                        },
                        onDragEnd = {
                            if (dragY < -72f) {
                                HapticUtil.performUIHaptic(view)
                                dismiss()
                            } else {
                                dragY = 0f
                            }
                        },
                        onDragCancel = { dragY = 0f },
                    )
                }
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(width = previewW, height = previewH)
                    .clip(mirrorShape)
                    .background(Color(0xFF101216))
                    .border(
                        width = if (fillLight) 3.dp else 1.5.dp,
                        color = if (fillLight) Color.White else Color.White.copy(alpha = 0.16f),
                        shape = mirrorShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    !hasPermission -> {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.rounded_photo_camera_24),
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(30.dp),
                            )
                            Text(
                                text = stringResource(R.string.notch_mirror_permission_needed),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center,
                            )
                            Button(
                                onClick = {
                                    HapticUtil.performUIHaptic(view)
                                    interactionTick++
                                    permissionLauncher.launch(Manifest.permission.CAMERA)
                                },
                            ) {
                                Text(text = stringResource(R.string.perm_action_grant))
                            }
                        }
                    }

                    cameraUnavailable -> {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.rounded_photo_camera_24),
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(28.dp),
                            )
                            Text(
                                text = stringResource(R.string.notch_mirror_no_front_camera),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    else -> {
                        val frozen = frozenBitmap
                        if (frozen == null) {
                            FrontCameraPreview(
                                zoomFactor = zoomFactor,
                                active = !closing,
                                modifier = Modifier.fillMaxSize(),
                                onBitmapProviderReady = { bitmapProvider = it },
                                onUnavailable = { cameraUnavailable = true },
                            )
                        } else {
                            Image(
                                bitmap = remember(frozen) { frozen.asImageBitmap() },
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = fillLight,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.notch_mirror_fill_light),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.width(previewW.coerceAtLeast(208.dp)),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasPermission && !cameraUnavailable) {
                    val isFrozen = frozenBitmap != null
                    MirrorControlChip(
                        active = isFrozen,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            HapticUtil.performUIHaptic(view)
                            interactionTick++
                            frozenBitmap = if (isFrozen) {
                                null
                            } else {
                                bitmapProvider?.invoke()
                            }
                        },
                    ) {
                        Icon(
                            painter = painterResource(
                                if (isFrozen) R.drawable.rounded_play_arrow_24 else R.drawable.rounded_pause_24,
                            ),
                            contentDescription = stringResource(
                                if (isFrozen) R.string.notch_mirror_resume else R.string.notch_mirror_freeze,
                            ),
                            tint = if (isFrozen) Color.Black else Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    MirrorControlChip(
                        active = fillLight,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            HapticUtil.performUIHaptic(view)
                            interactionTick++
                            fillLight = !fillLight
                        },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.rounded_wb_sunny_24),
                            contentDescription = stringResource(R.string.notch_mirror_fill_light),
                            tint = if (fillLight) Color.Black else Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    MirrorControlChip(
                        active = zoomFactor > 1f,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            HapticUtil.performUIHaptic(view)
                            interactionTick++
                            zoomFactor = when {
                                zoomFactor < 1.25f -> 1.5f
                                zoomFactor < 1.75f -> 2f
                                else -> 1f
                            }
                        },
                    ) {
                        val label = if (zoomFactor == 1.5f) "1.5" else zoomFactor.toInt().toString()
                        Text(
                            text = stringResource(R.string.notch_mirror_zoom_format, label),
                            color = if (zoomFactor > 1f) Color.Black else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }

                MirrorControlChip(
                    active = false,
                    modifier = Modifier.width(44.dp),
                    onClick = {
                        HapticUtil.performUIHaptic(view)
                        dismiss()
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.rounded_close_24),
                        contentDescription = stringResource(R.string.conscious_gate_close_button),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MirrorControlChip(
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(CircleShape)
            .background(if (active) Color.White else Color.White.copy(alpha = 0.14f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = if (active) Color.Black else Color.White),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

private data class MirrorSpec(
    val width: Dp,
    val height: Dp,
    val shape: Shape,
)

private fun mirrorSpec(shape: NotchMirrorShape): MirrorSpec = when (shape) {
    NotchMirrorShape.SQUIRCLE -> MirrorSpec(228.dp, 244.dp, RoundedCornerShape(46.dp))
    NotchMirrorShape.PORTRAIT_OVAL -> MirrorSpec(192.dp, 264.dp, RoundedCornerShape(50))
    NotchMirrorShape.CIRCLE -> MirrorSpec(236.dp, 236.dp, CircleShape)
    NotchMirrorShape.WIDE_PILL -> MirrorSpec(304.dp, 180.dp, RoundedCornerShape(50))
}
