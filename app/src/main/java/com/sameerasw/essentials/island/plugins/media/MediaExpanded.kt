 package com.sameerasw.essentials.island.plugins.media

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import com.sameerasw.essentials.island.ui.IslandSurfaceAccent
import com.sameerasw.essentials.island.ui.components.LocalIslandIconColor
import androidx.compose.foundation.layout.fillMaxSize
import com.sameerasw.essentials.island.ui.components.IslandIcon
import com.sameerasw.essentials.island.ui.components.ConnectedItem
import com.sameerasw.essentials.island.ui.components.ConnectedButtonRow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.luminance
import com.sameerasw.essentials.island.ui.SurfaceBackdrop
import com.sameerasw.essentials.island.ui.components.ArtworkBackdrop
import com.sameerasw.essentials.island.ui.components.MarqueeText
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import com.sameerasw.essentials.island.ui.components.EqualizerBars
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.utils.MediaOutputSwitcher
import com.sameerasw.essentials.island.model.IslandExpandedScope
import androidx.compose.ui.platform.LocalContext
import com.sameerasw.essentials.island.ui.IslandHaptics
import com.sameerasw.essentials.island.ui.IslandMotion
import com.sameerasw.essentials.island.ui.IslandTextStyles
import com.sameerasw.essentials.island.ui.components.IslandSeekBar
import kotlinx.coroutines.delay
import kotlin.math.abs

private const val SEEK_SETTLE_MS = 1500L

class MediaActions(
    val playPause: () -> Unit,
    val next: () -> Unit,
    val previous: (() -> Unit)?,
    val like: (() -> Unit)?,
    val dislike: (() -> Unit)? = null,
    val progress: () -> Float,
    val canSeek: () -> Boolean = { false },
    val seekTo: (Float) -> Unit = {},
    val extras: List<MediaExtraAction> = emptyList(),
)

class MediaExtraAction(
    val icon: Bitmap,
    val onClick: () -> Unit,
)

class MediaSnapshot(
    val title: String,
    val artist: String,
    val artwork: Bitmap?,
    val accent: Color?,
    val playing: Boolean,
    val liked: Boolean,
    val actions: MediaActions,
    val open: () -> Unit,
    val canSkipBack: Boolean = true,
    val canSkipForward: Boolean = true,
    val packageName: String? = null,
    val playerAccent: Color? = null,
    val style: MediaPlayerStyle = MediaPlayerStyle.Default,
)

enum class MediaPlayerStyle(val key: String) {
    Default("default"),
    ArtControls("art_controls"),
    Tall("tall"),
    Square("square"),
    ;

    companion object {
        fun from(key: String?): MediaPlayerStyle = entries.firstOrNull { it.key == key } ?: Default
    }
}

object IslandMediaState {
    val current = kotlinx.coroutines.flow.MutableStateFlow<MediaSnapshot?>(null)
    val live = kotlinx.coroutines.flow.MutableStateFlow(false)
    @Volatile var skip: ((forward: Boolean) -> Boolean)? = null
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MediaExpanded(
    title: String,
    artist: String,
    artwork: Bitmap?,
    accent: Color,
    playing: Boolean,
    liked: Boolean,
    actions: MediaActions,
    scope: IslandExpandedScope,
    canSkipBack: Boolean = false,
    canSkipForward: Boolean = false,
    drawBackground: Boolean = true,
    packageName: String? = null,
    style: MediaPlayerStyle = MediaPlayerStyle.Default,
) {
    @Suppress("NAME_SHADOWING")
    val style = if (!drawBackground && style == MediaPlayerStyle.Square) MediaPlayerStyle.Default else style
    val spec = scope.spec
    if (drawBackground) IslandSurfaceAccent(accent)
    val context = LocalContext.current
    var progress by remember { mutableFloatStateOf(actions.progress()) }
    var pendingSeek by remember { mutableStateOf<Pair<Float, Long>?>(null) }
    val canSeek = remember(playing, title) { actions.canSeek() }
    LaunchedEffect(playing) {
        while (true) {
            val actual = actions.progress()
            val pending = pendingSeek
            progress =
                if (pending != null && SystemClock.elapsedRealtime() - pending.second < SEEK_SETTLE_MS && abs(actual - pending.first) > 0.02f) {
                    pending.first
                } else {
                    pendingSeek = null
                    actual
                }
            if (!playing) break
            delay(200L)
        }
    }
    val image = remember(artwork) { artwork?.asImageBitmap() }

    Box {
        if (drawBackground && style != MediaPlayerStyle.Square && !SurfaceBackdrop { scope.ArtworkBackdrop(image, Modifier.fillMaxSize()) }) {
            scope.ArtworkBackdrop(image, Modifier.matchParentSize())
        }
        val art: @Composable (Dp) -> Unit = { artSize ->
            AnimatedContent(
                targetState = image,
                transitionSpec = { fadeIn(IslandMotion.contentIn()) togetherWith fadeOut(IslandMotion.contentOut()) },
                label = "playerArt",
            ) { bitmap ->
                Box(
                    Modifier
                        .size(artSize)
                        .clip(RoundedCornerShape(if (style == MediaPlayerStyle.Tall) 12.dp else (spec.expandedCorner - spec.expandedOutset - 12.dp).coerceAtLeast(6.dp)))
                        .background(Color.White.copy(alpha = 0.1f))
                        .combinedClickable(
                            onLongClick = (actions.dislike.takeIf { style == MediaPlayerStyle.Default } ?: actions.like)?.let { action ->
                                {
                                    IslandHaptics.longPress(context)
                                    action()
                                }
                            },
                        ) {
                            IslandHaptics.button(context)
                            val like = actions.like
                            when {
                                style == MediaPlayerStyle.ArtControls -> actions.playPause()
                                style == MediaPlayerStyle.Tall -> scope.openApp()
                                like != null -> like()
                                else -> scope.openApp()
                            }
                        },
                ) {
                    if (bitmap != null) {
                        Image(bitmap, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                    }
                }
            }
        }
        val seekBar: @Composable () -> Unit = {
            IslandSeekBar(
                value = progress,
                color = accent,
                enabled = canSeek,
                wavy = playing,
                modifier = Modifier.padding(horizontal = 2.dp),
                onInteraction = scope::keepAlive,
                onValueChangeFinished = { target ->
                    actions.seekTo(target)
                    pendingSeek = target to SystemClock.elapsedRealtime()
                    progress = target
                },
            )
        }
        val buttonContainer = accent
        val openOutput: () -> Unit = {
            MediaOutputSwitcher.open(context.applicationContext)
            scope.collapse()
        }
        val buttonInk = Color.Black
        val artOnEnd = spec.growDirection > 0
        val appIcon = remember(packageName) { packageName?.let { MediaSessionSource.appIcon(context, it)?.asImageBitmap() } }
        val artBlock: @Composable () -> Unit = {
            Box {
                art(ART_SIZE)
                when {
                    style == MediaPlayerStyle.ArtControls -> ArtPlaybackMark(playing, accent, Modifier.align(Alignment.Center))
                    actions.like != null -> LikeMark(liked, accent, Modifier.align(Alignment.Center))
                }
                if (appIcon != null) {
                    Box(
                        Modifier
                            .align(if (artOnEnd) Alignment.BottomStart else Alignment.BottomEnd)
                            .offset(x = if (artOnEnd) (-4).dp else 4.dp, y = 4.dp)
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.Black)
                            .padding(3.dp)
                            .clip(CircleShape),
                    ) {
                        Image(appIcon, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                    }
                }
            }
        }
        val titleText: @Composable () -> Unit = {
            MarqueeText(
                text = title,
                style = IslandTextStyles.title.copy(fontSize = 18.sp),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        val extraButtons: @Composable () -> Unit = {
            actions.extras.forEach { extra ->
                ExtraButton(extra.icon, accent) {
                    scope.keepAlive()
                    extra.onClick()
                }
            }
        }
        val splitControls = style != MediaPlayerStyle.Tall && actions.extras.isNotEmpty()
        val heart: @Composable () -> Unit = {
            actions.like?.let { like -> HeartButton(liked = liked, fill = accent, onClick = like, onLongClick = actions.dislike) }
        }
        val controlsRow: @Composable () -> Unit = {
            Row(
                modifier = Modifier
                    .height(TOUCH_SIZE)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions.previous?.let { previous ->
                    SkipButton(R.drawable.rounded_skip_previous_24, buttonContainer, canSkipBack, previous)
                }
                Box(Modifier.weight(1f)) { seekBar() }
                SkipButton(R.drawable.rounded_skip_next_24, buttonContainer, canSkipForward, actions.next)
            }
        }
        val details: @Composable ColumnScope.() -> Unit = {
            if (style == MediaPlayerStyle.ArtControls) {
                val titleBlock: @Composable () -> Unit = {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, bottom = 6.dp),
                    ) {
                        titleText()
                        MarqueeText(
                            text = artist,
                            style = IslandTextStyles.body,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    if (!splitControls) {
                        Box(Modifier.align(if (spec.growDirection < 0) Alignment.TopStart else Alignment.TopEnd)) { heart() }
                    }
                    Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()) {
                        if (splitControls) {
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                heart()
                                extraButtons()
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        titleBlock()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (splitControls) {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            extraButtons()
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            titleText()
                            MarqueeText(
                                text = artist,
                                style = IslandTextStyles.body,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(Modifier.size(8.dp))
                        PlayerButton(
                            onClick = actions.playPause,
                            container = buttonContainer,
                            modifier = Modifier.size(width = 64.dp, height = 48.dp),
                        ) {
                            AnimatedContent(
                                targetState = playing,
                                transitionSpec = { fadeIn(IslandMotion.contentIn()) togetherWith fadeOut(IslandMotion.contentOut()) },
                                label = "playPause",
                            ) {
                                ButtonGlyph(if (it) R.drawable.rounded_pause_24 else R.drawable.rounded_play_arrow_24, buttonInk, 28.dp)
                            }
                        }
                    }
                }
            }
        }
        val info: @Composable RowScope.() -> Unit = {
            Column(
                Modifier
                    .weight(1f)
                    .height(if (splitControls) INFO_HEIGHT_SPLIT else INFO_HEIGHT),
            ) {
                Row(Modifier.fillMaxWidth().height(OUTPUT_CHIP_HEIGHT)) {
                    if (!artOnEnd) Spacer(Modifier.weight(1f))
                    MediaOutputChip(
                        accent = accent,
                        onClick = openOutput,
                        modifier = Modifier.widthIn(max = if (artOnEnd) 130.dp else 150.dp),
                    )
                    if (artOnEnd) Spacer(Modifier.weight(1f))
                }
                details()
                if (!splitControls) controlsRow()
            }
        }
        val extraRow: @Composable (Dp) -> Unit = { rowHeight ->
            ConnectedButtonRow(
                height = rowHeight,
                items = actions.extras.map { extra ->
                    ConnectedItem({
                        scope.keepAlive()
                        extra.onClick()
                    }) {
                        Icon(extra.icon.asImageBitmap(), contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                    }
                },
                container = accent.copy(alpha = 0.16f),
            )
        }
        if (style == MediaPlayerStyle.Square) {
            val fullSide = spec.expandedWidth + spec.expandedOutset * 2
            val side = if (spec.maxExpandedHeight != Dp.Unspecified) minOf(fullSide, spec.maxExpandedHeight) else fullSide
            val titleStyle = IslandTextStyles.title.copy(fontSize = 20.sp)
            val artistStyle = IslandTextStyles.body
            val measurer = rememberTextMeasurer()
            val titleWidth = remember(title, titleStyle, measurer) { measurer.measure(title, titleStyle, softWrap = false, maxLines = 1).size.width }
            val artistWidth = remember(artist, artistStyle, measurer) { measurer.measure(artist, artistStyle, softWrap = false, maxLines = 1).size.width }
            val card = remember { arrayOfNulls<LayoutCoordinates>(1) }
            var titleBounds by remember { mutableStateOf(Rect.Zero) }
            var artistBounds by remember { mutableStateOf(Rect.Zero) }
            val textLines = remember(titleBounds, artistBounds, titleWidth, artistWidth) {
                listOfNotNull(titleBounds.hugging(titleWidth), artistBounds.hugging(artistWidth))
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(side)
                    .onPlaced { card[0] = it }
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onLongClick = actions.like?.let { like ->
                            {
                                IslandHaptics.longPress(context)
                                like()
                            }
                        },
                    ) {
                        IslandHaptics.button(context)
                        actions.playPause()
                    },
            ) {
                scope.FullArtBackdrop(image, textLines, Modifier.matchParentSize())
                Box(Modifier.matchParentSize().padding(spec.expandedOutset)) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(top = spec.expandedTopPadding)
                            .height(spec.compactHeight)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Spacer(Modifier.weight(1f))
                        MediaOutputChip(accent = accent, onClick = openOutput, modifier = Modifier.widthIn(max = 130.dp))
                        if (spec.growDirection < 0) Spacer(Modifier.width(spec.cameraSlotWidth))
                    }
                    appIcon?.let { icon ->
                        Box(
                            Modifier
                                .align(Alignment.TopStart)
                                .clickable(interactionSource = null, indication = null) {
                                    IslandHaptics.button(context)
                                    scope.openApp()
                                }
                                .padding(
                                    start = 14.dp + if (spec.growDirection > 0) spec.cameraSlotWidth else 0.dp,
                                    top = spec.expandedTopPadding,
                                    end = 36.dp,
                                    bottom = 28.dp,
                                )
                                .height(spec.compactHeight),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Image(
                                icon,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape),
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MarqueeText(
                            text = title,
                            style = titleStyle,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onPlaced { text -> card[0]?.let { titleBounds = it.localBoundingBoxOf(text, clipBounds = false) } },
                        )
                        Spacer(Modifier.height(4.dp))
                        MarqueeText(
                            text = artist,
                            style = artistStyle,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onPlaced { text -> card[0]?.let { artistBounds = it.localBoundingBoxOf(text, clipBounds = false) } },
                        )
                        Spacer(Modifier.height(8.dp))
                        heart()
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding((spec.expandedCorner - SQUARE_PILL_RADIUS).coerceIn(SQUARE_PILL_MIN_INSET, SQUARE_PILL_MAX_INSET))
                            .clip(CircleShape)
                            .background(SQUARE_PILL_COLOR)
                            .padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        actions.previous?.let { previous ->
                            SkipButton(R.drawable.rounded_skip_previous_24, accent, canSkipBack, previous)
                        }
                        if (actions.extras.isNotEmpty()) {
                            Row(
                                Modifier
                                    .widthIn(max = TOUCH_SIZE * SQUARE_EXTRAS_VISIBLE)
                                    .horizontalScroll(rememberScrollState()),
                            ) {
                                extraButtons()
                            }
                        }
                        Box(Modifier.weight(1f)) { seekBar() }
                        SkipButton(R.drawable.rounded_skip_next_24, accent, canSkipForward, actions.next)
                    }
                }
            }
        } else if (style == MediaPlayerStyle.Tall) {
            val playPauseContainer = accent
            val playPauseInk = if (playPauseContainer.luminance() > 0.5f) Color.Black else Color.White
            val controls: @Composable (Dp) -> Unit = { rowHeight ->
                ConnectedButtonRow(
                    height = rowHeight,
                    items = listOfNotNull(
                        actions.like?.let {
                            ConnectedItem(it, onLongClick = actions.dislike) {
                                ButtonGlyph(
                                    if (liked) R.drawable.round_favorite_24 else R.drawable.rounded_favorite_24,
                                    if (liked) accent else Color.White,
                                    24.dp,
                                )
                            }
                        },
                        actions.previous?.let {
                            ConnectedItem(it, enabled = canSkipBack) {
                                ButtonGlyph(R.drawable.rounded_skip_previous_24, accent.copy(alpha = if (canSkipBack) 1f else 0.38f), 24.dp)
                            }
                        },
                        ConnectedItem(actions.playPause, container = playPauseContainer) {
                            AnimatedContent(
                                targetState = playing,
                                transitionSpec = { fadeIn(IslandMotion.contentIn()) togetherWith fadeOut(IslandMotion.contentOut()) },
                                label = "playPause",
                            ) {
                                ButtonGlyph(if (it) R.drawable.rounded_pause_24 else R.drawable.rounded_play_arrow_24, playPauseInk, 26.dp)
                            }
                        },
                        ConnectedItem(actions.next, enabled = canSkipForward) {
                            ButtonGlyph(R.drawable.rounded_skip_next_24, accent.copy(alpha = if (canSkipForward) 1f else 0.38f), 24.dp)
                        },
                        ConnectedItem(openOutput) {
                            ButtonGlyph(R.drawable.rounded_speaker_group_24, accent, 24.dp)
                        },
                    ),
                    container = accent.copy(alpha = 0.16f),
                )
            }
            if (spec.landscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spec.expandedOutset)
                        .padding(start = 16.dp, end = 16.dp, top = spec.expandedTopPadding + 12.dp, bottom = spec.expandedBottomPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        art(88.dp)
                        Column(Modifier.weight(1f)) {
                            MarqueeText(
                                text = title,
                                style = IslandTextStyles.title.copy(fontSize = 16.sp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(2.dp))
                            MarqueeText(
                                text = artist,
                                style = IslandTextStyles.body,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        seekBar()
                        Spacer(Modifier.height(4.dp))
                        controls(44.dp)
                        if (actions.extras.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            extraRow(44.dp)
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spec.expandedOutset)
                        .padding(start = 12.dp, end = 12.dp, bottom = spec.expandedBottomPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(spec.cameraDiameter + 28.dp + spec.expandedTopPadding))
                    art(124.dp)
                    Spacer(Modifier.height(12.dp))
                    MarqueeText(
                        text = title,
                        style = IslandTextStyles.title.copy(fontSize = 16.sp),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    MarqueeText(
                        text = artist,
                        style = IslandTextStyles.body,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    seekBar()
                    Spacer(Modifier.height(4.dp))
                    controls(52.dp)
                    if (actions.extras.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        extraRow(52.dp)
                    }
                }
            }
        } else Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spec.expandedOutset)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (artOnEnd) {
                    info()
                    artBlock()
                } else {
                    artBlock()
                    info()
                }
            }
            if (splitControls) controlsRow()
        }
    }
}

@Composable
private fun IslandExpandedScope.FullArtBackdrop(image: ImageBitmap?, textLines: List<Rect>, modifier: Modifier = Modifier) {
    val cameraBottom = spec.expandedOutset + spec.expandedTopPadding + spec.compactHeight
    Box(
        modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                fadeBottom(ART_BOTTOM_FADE.toPx())
            },
    ) {
        Crossfade(image, modifier = Modifier.textStrokeBlur(textLines), animationSpec = IslandMotion.contentIn(), label = "fullArt") { bitmap ->
            if (bitmap != null) {
                Image(bitmap, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(Color.Black.copy(alpha = 0.35f))
                val inset = spec.expandedOutset.toPx()
                val slot = inset + spec.cameraSlotWidth.toPx() / 2f
                val camera = Offset(
                    x = when {
                        spec.growDirection > 0 -> slot
                        spec.growDirection < 0 -> size.width - slot
                        else -> size.width / 2f
                    },
                    y = cameraBottom.toPx() - spec.compactHeight.toPx() / 2f,
                )
                val radiusY = spec.compactHeight.toPx() / 2f + SQUARE_CAMERA_FADE.toPx()
                val radiusX = maxOf(size.width * 0.65f, radiusY * 1.6f)
                scale(scaleX = radiusX / radiusY, scaleY = 1f, pivot = camera) {
                    drawCircle(Brush.radialGradient(*SQUARE_CAMERA_STOPS, center = camera, radius = radiusY), radiusY, camera)
                }
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.7f),
                        startY = size.height * 0.65f,
                        endY = size.height,
                    ),
                )
            },
        )
    }
}

private fun Rect.hugging(textWidth: Int): Rect? {
    if (isEmpty || textWidth <= 0) return null
    val half = minOf(textWidth.toFloat(), width) / 2f
    return Rect(center.x - half, top, center.x + half, bottom)
}

private fun DrawScope.fadeBottom(length: Float) {
    val end = (length / size.height).coerceIn(0f, 1f)
    drawRect(
        Brush.verticalGradient(0f to Color.Black, 1f - end to Color.Black, 1f - end / 2f to ART_FADE_MID, 1f to Color.Transparent),
        blendMode = BlendMode.DstIn,
    )
}

private val ART_BOTTOM_FADE = 210.dp
private val ART_FADE_MID = Color.Black.copy(alpha = 0.3f)
private val ART_SIZE = 136.dp
private val TOUCH_SIZE = 44.dp
private val GLYPH_SIZE = 28.dp
private val INFO_HEIGHT = 172.dp
private val INFO_HEIGHT_SPLIT = 148.dp
private const val SQUARE_EXTRAS_VISIBLE = 3
private val SQUARE_CAMERA_FADE = 104.dp
private val SQUARE_CAMERA_STOPS = arrayOf(
    0f to Color.Black,
    0.2f to Color.Black.copy(alpha = 0.96f),
    0.4f to Color.Black.copy(alpha = 0.75f),
    0.6f to Color.Black.copy(alpha = 0.44f),
    0.8f to Color.Black.copy(alpha = 0.16f),
    1f to Color.Transparent,
)
private val SQUARE_PILL_RADIUS = 28.dp
private val SQUARE_PILL_MIN_INSET = 14.dp
private val SQUARE_PILL_MAX_INSET = 22.dp
private val SQUARE_PILL_COLOR = Color.Black.copy(alpha = 0.55f)
private const val PLAYBACK_FLASH_MS = 900L
private val ART_MARK_OUTLINE = Color.Black.copy(alpha = 0.35f)

@Composable
private fun PlayerButton(
    onClick: () -> Unit,
    container: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    Box(
        modifier
            .clip(CircleShape)
            .background(container)
            .clickable {
                IslandHaptics.button(context)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun LikeMark(liked: Boolean, fill: Color, modifier: Modifier = Modifier) {
    val scale by animateFloatAsState(if (liked) 1f else 0.9f, IslandMotion.expressiveFastSpatial(), label = "likeMark")
    Box(
        modifier
            .size(52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = liked,
            transitionSpec = { fadeIn(IslandMotion.contentIn()) togetherWith fadeOut(IslandMotion.contentOut()) },
            label = "likeMarkIcon",
        ) {
            ButtonGlyph(if (it) R.drawable.round_favorite_24 else R.drawable.rounded_favorite_24, if (it) fill else Color.White, 32.dp)
        }
    }
}

@Composable
private fun ArtPlaybackMark(playing: Boolean, color: Color, modifier: Modifier = Modifier) {
    var flash by remember { mutableStateOf<Boolean?>(null) }
    var seen by remember { mutableStateOf(false) }
    LaunchedEffect(playing) {
        if (!seen) {
            seen = true
            return@LaunchedEffect
        }
        flash = playing
        delay(PLAYBACK_FLASH_MS)
        flash = null
    }
    Box(modifier.size(52.dp), contentAlignment = Alignment.Center) {
        AnimatedContent(
            targetState = flash,
            transitionSpec = { (fadeIn(IslandMotion.contentIn()) + scaleIn(IslandMotion.expressiveFastSpatial(), initialScale = 0.7f)) togetherWith fadeOut(IslandMotion.contentOut()) },
            label = "artPlayback",
        ) { shown ->
            when (shown) {
                null -> EqualizerBars(playing, color, size = 30.dp, outline = ART_MARK_OUTLINE)
                true -> OutlinedGlyph(R.drawable.rounded_play_arrow_24, color, 40.dp)
                false -> OutlinedGlyph(R.drawable.rounded_pause_24, color, 40.dp)
            }
        }
    }
}

@Composable
private fun OutlinedGlyph(icon: Int, tint: Color, size: Dp) {
    Box(contentAlignment = Alignment.Center) {
        listOf(-1, 1).forEach { dx ->
            listOf(-1, 1).forEach { dy ->
                Box(Modifier.offset(dx.dp, dy.dp)) { ButtonGlyph(icon, ART_MARK_OUTLINE, size) }
            }
        }
        ButtonGlyph(icon, tint, size)
    }
}

@Composable
private fun HeartButton(liked: Boolean, fill: Color, onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scale by animateFloatAsState(if (liked) 1f else 0.9f, IslandMotion.expressiveFastSpatial(), label = "heartButton")
    Box(
        modifier
            .size(TOUCH_SIZE)
            .clip(CircleShape)
            .combinedClickable(
                onLongClick = onLongClick?.let { action ->
                    {
                        IslandHaptics.longPress(context)
                        action()
                    }
                },
            ) {
                IslandHaptics.button(context)
                onClick()
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = liked,
            transitionSpec = { fadeIn(IslandMotion.contentIn()) togetherWith fadeOut(IslandMotion.contentOut()) },
            label = "heartButtonIcon",
        ) {
            ButtonGlyph(if (it) R.drawable.round_favorite_24 else R.drawable.rounded_favorite_24, if (it) fill else Color.White, GLYPH_SIZE)
        }
    }
}

@Composable
private fun ExtraButton(icon: Bitmap, tint: Color, onClick: () -> Unit) {
    val context = LocalContext.current
    Box(
        Modifier
            .size(TOUCH_SIZE)
            .clip(CircleShape)
            .clickable {
                IslandHaptics.button(context)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon.asImageBitmap(), contentDescription = null, tint = tint, modifier = Modifier.size(GLYPH_SIZE))
    }
}

@Composable
private fun ButtonGlyph(icon: Int, ink: Color, size: Dp) {
    Icon(painterResource(icon), contentDescription = null, tint = ink, modifier = Modifier.size(size))
}

@Composable
private fun SkipButton(icon: Int, tint: Color, enabled: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    Box(
        Modifier
            .size(TOUCH_SIZE)
            .clip(CircleShape)
            .clickable(enabled = enabled) {
                IslandHaptics.button(context)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        ButtonGlyph(icon, tint.copy(alpha = if (enabled) 1f else 0.38f), GLYPH_SIZE)
    }
}

@Composable
fun mediaAccent(artAccent: Color?): Color = artAccent ?: LocalIslandIconColor.current ?: Color.White
