package com.sameerasw.essentials.island.plugins.media

import com.sameerasw.essentials.island.ui.BUBBLE_PILL_WIDTH
import com.sameerasw.essentials.island.model.StackIcon
import com.sameerasw.essentials.island.model.IslandStage
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import android.media.session.MediaSession
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.Rating
import android.media.session.MediaController
import android.media.session.PlaybackState
import androidx.compose.ui.graphics.Color
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.CompactCell
import com.sameerasw.essentials.island.model.CompactPlacement
import com.sameerasw.essentials.island.model.ExpandedContent
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.IslandPriority
import com.sameerasw.essentials.island.model.LineContent
import com.sameerasw.essentials.island.model.PluginRequest
import androidx.compose.ui.graphics.asImageBitmap
import com.sameerasw.essentials.island.model.SideBubblePriority
import com.sameerasw.essentials.island.model.SideBubble
import com.sameerasw.essentials.island.plugins.BaseIslandPlugin
import com.sameerasw.essentials.island.plugins.accentFrom
import com.sameerasw.essentials.island.plugins.launchPackage
import com.sameerasw.essentials.island.plugins.sendPendingIntent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.sameerasw.essentials.island.gestures.IslandSlideFeedback
import com.sameerasw.essentials.island.gestures.SlideFeedback
import com.sameerasw.essentials.island.state.IslandStillness
import com.sameerasw.essentials.island.ui.components.EqualizerBars
import com.sameerasw.essentials.island.ui.components.MediaArtCue
import com.sameerasw.essentials.island.ui.components.TrackSkipPill
import com.sameerasw.essentials.island.ui.components.IslandBitmap
import com.sameerasw.essentials.services.NotificationListener
import com.sameerasw.island.sdk.IslandAnchor
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MediaPlugin : BaseIslandPlugin() {
    override val id = ID

    override val settingKeys = setOf(
        SettingsRepository.KEY_ISLAND_SHOW_MEDIA,
        SettingsRepository.KEY_ISLAND_MEDIA_EXCLUDED_APPS,
        SettingsRepository.KEY_ISLAND_MEDIA_SHOW_PREVIOUS,
        SettingsRepository.KEY_ISLAND_MEDIA_SHOW_LIKE,
        *MediaButtonKind.entries.map { it.key }.toTypedArray(),
        SettingsRepository.KEY_ISLAND_MEDIA_USE_ART_COLOR,
        SettingsRepository.KEY_ISLAND_MEDIA_PLAYER_STYLE,
        SettingsRepository.KEY_ISLAND_MEDIA_BUBBLE,
        SettingsRepository.KEY_ISLAND_MEDIA_BUBBLE_FILL_ART,
        SettingsRepository.KEY_ISLAND_PREFER_STILL,
        SettingsRepository.KEY_ISLAND_STILL_HIDE_MEDIA_ICON,
    )

    private val ART_RETRY_DELAYS_MS = longArrayOf(1500L, 3000L)

    private data class Track(
        val key: String,
        val packageName: String,
        val title: String,
        val artist: String,
        val artwork: Bitmap?,
        val accent: Int?,
    )

    private var source: MediaSessionSource? = null
    private var active: MediaController? = null
    private var track: Track? = null
    private var playing = false
    private var liked = false
    // A paused session brought back on demand: player only, never compact, dropped on close
    private var revived = false
    private var revivedShown = false

    private var lastController: MediaController? = null
    private var selectedToken: MediaSession.Token? = null
    private var sessions: List<MediaController> = emptyList()
    private val appIcons = HashMap<String, Bitmap?>()
    private var lastTrack: Track? = null
    private val pausedGrace = Runnable {
        active = null
        track = null
        render()
    }

    override fun onStart() {
        source = MediaSessionSource(context, ctx!!.mainHandler) { evaluate() }.also { it.start() }
        IslandMediaState.expandPlayer = ::expandPlayer
    }

    override fun onStop() {
        IslandMediaState.current.value = null
        IslandMediaState.expandPlayer = null
        IslandMediaState.skip = null
        revived = false
        lastController = null
        lastTrack = null
        ctx?.mainHandler?.removeCallbacks(pausedGrace)
        source?.stop()
        source = null
        active = null
        track = null
    }

    override fun refresh() = evaluate()

    private fun evaluate() {
        val c = ctx ?: return
        if (!settings.isIslandShowMediaEnabled()) {
            c.mainHandler.removeCallbacks(pausedGrace)
            active = null
            track = null
            render()
            return
        }
        val excluded = settings.loadIslandMediaExcludedApps().filter { it.isEnabled }.map { it.packageName }.toSet()
        val controllers = source?.all.orEmpty()
        val ordered = controllers
            .filter { it.packageName !in excluded && hasMedia(it) }
            .sortedByDescending { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        sessions = ordered
        val selected = selectedToken?.let { token -> ordered.firstOrNull { it.sessionToken == token } }
        if (selected == null) selectedToken = null
        val playingController = selected ?: ordered.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }

        if (playingController != null) {
            c.mainHandler.removeCallbacks(pausedGrace)
            if (playingController.playbackState?.state == PlaybackState.STATE_PLAYING) revived = false
            active = playingController
            lastController = playingController
            playing = playingController.playbackState?.state == PlaybackState.STATE_PLAYING
            liked = MediaSessionSource.isLiked(context, playingController)
            val metadata = playingController.metadata
            val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
            val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
            if (title.isBlank() && artist.isBlank()) return
            val key = "${playingController.packageName}_${title}_$artist"
            if (track?.key == key) {
                render()
                return
            }
            val isNewTrack = track != null
            c.scope.launch {
                var hadArt = true
                val (art, accent) = withContext(Dispatchers.IO) {
                    val bmp = MediaSessionSource.artwork(context, metadata)
                    hadArt = bmp != null
                    val resolved = bmp ?: MediaSessionSource.appIcon(context, playingController.packageName)
                    resolved to accentFrom(resolved)
                }
                if (active?.sessionToken != playingController.sessionToken) return@launch
                track = Track(key, playingController.packageName, title, artist, art, accent)
                lastTrack = track
                render()
                if (isNewTrack && settings.isIslandMediaPeekSongChangeEnabled()) {
                    c.request(PluginRequest.Peek(ITEM_KEY, settings.getIslandPeekDurationMs()))
                }
                if (!hadArt) retryArtwork(key, playingController)
            }
            return
        }

        val current = active
        val paused = current != null && track != null &&
            controllers.any { it.sessionToken == current.sessionToken } &&
            current.packageName !in excluded &&
            (revived || current.playbackState?.state == PlaybackState.STATE_PAUSED)
        val transient = current != null && track != null &&
            controllers.any { it.sessionToken == current.sessionToken } &&
            current.packageName !in excluded &&
            current.playbackState?.state.let { it == PlaybackState.STATE_BUFFERING || it == PlaybackState.STATE_CONNECTING || it == PlaybackState.STATE_SKIPPING_TO_NEXT || it == PlaybackState.STATE_SKIPPING_TO_PREVIOUS || it == PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM }
        if (transient) return
        if (paused) {
            playing = false
            render()
            c.mainHandler.removeCallbacks(pausedGrace)
            val keep = settings.isIslandMediaKeepWhenPausedEnabled()
            if (!revived && (!keep || !settings.isIslandCatchUpStoredInfinite())) {
                c.mainHandler.postDelayed(pausedGrace, if (keep) settings.getIslandCatchUpStoredMs() else PAUSED_GRACE_MS)
            }
        } else {
            c.mainHandler.removeCallbacks(pausedGrace)
            active = null
            track = null
            render()
        }
    }

    override fun onFocusChanged(stage: IslandStage, focusedKey: String?) {
        if (stage == IslandStage.Expanded && focusedKey == ITEM_KEY) {
            revivedShown = revived
            return
        }
        val closedRevived = revived && revivedShown
        if (closedRevived) {
            revived = false
            active = null
            track = null
            render()
        }
        if (selectedToken == null && !closedRevived) return
        selectedToken = null
        evaluate()
    }

    private fun expandPlayer() {
        val c = ctx ?: return
        if (active == null || track == null) {
            val controller = lastController ?: return
            track = lastTrack ?: return
            active = controller
            playing = false
            liked = MediaSessionSource.isLiked(context, controller)
            revived = true
            revivedShown = false
            render()
        }
        c.request(PluginRequest.Expand(ITEM_KEY))
    }

    private fun hasMedia(controller: MediaController): Boolean {
        val metadata = controller.metadata ?: return false
        return !metadata.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank() ||
            !metadata.getString(MediaMetadata.METADATA_KEY_ARTIST).isNullOrBlank()
    }

    private fun sessionStack(current: MediaController): List<StackIcon> {
        if (sessions.size < 2) return emptyList()
        return sessions.map { controller ->
            val pkg = controller.packageName
            val icon = appIcons.getOrPut(pkg) { MediaSessionSource.appIcon(context, pkg) }
            val sessionPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
            val token = controller.sessionToken
            StackIcon(
                key = "media:$pkg:${System.identityHashCode(token)}",
                current = token == current.sessionToken,
                onSelect = {
                    if (selectedToken != token) {
                        selectedToken = token
                        evaluate()
                    }
                },
            ) { size -> MediaSessionIcon(icon, sessionPlaying, size) }
        }
    }

    private fun hideEqualizer() =
        IslandStillness.isStill && settings.isIslandPreferStillEnabled() && settings.isIslandStillHideMediaIconEnabled()

    private fun artAccent(t: Track): Color? =
        if (settings.isIslandMediaUseArtColorEnabled()) t.accent?.let { Color(it) } else null

    private fun canShowLike(controller: MediaController) =
        settings.isIslandMediaShowLikeEnabled() &&
            (controller.ratingType != 0 || controller.playbackState?.customActions.orEmpty().any(MediaSessionSource::isLikeAction))

    private fun extraActions(controller: MediaController): List<MediaExtraAction> {
        val enabled = MediaButtonKind.entries.filter { settings.getBoolean(it.key) }.toSet()
        if (enabled.isEmpty()) return emptyList()
        val hideLike = !settings.isIslandMediaShowLikeEnabled() || canShowLike(controller)
        return controller.playbackState?.customActions.orEmpty()
            .filterNot { hideLike && MediaSessionSource.isLikeAction(it) }
            .filter { MediaButtonKind.of(it) in enabled }
            .mapNotNull { action ->
                val icon = MediaSessionSource.actionIcon(context, controller.packageName, action.icon) ?: return@mapNotNull null
                MediaExtraAction(icon) { controller.transportControls.sendCustomAction(action, action.extras) }
            }
            .take(MAX_EXTRA_ACTIONS)
    }

    private fun supportsAction(controller: MediaController, action: Long) =
        (controller.playbackState?.actions ?: 0L) and action != 0L

    private fun render() {
        val t = track
        val controller = active
        publishLastPlayer()
        if (t == null || controller == null) {
            IslandMediaState.skip = null
            publish(null)
            return
        }
        val artAccent = artAccent(t)
        val playerStyle = MediaPlayerStyle.from(settings.getIslandMediaPlayerStyle())
        val isPlaying = playing
        val isLiked = liked
        val canSkipBack = supportsAction(controller, PlaybackState.ACTION_SKIP_TO_PREVIOUS)
        val canSkipForward = supportsAction(controller, PlaybackState.ACTION_SKIP_TO_NEXT)
        val stack = sessionStack(controller)
        val hideEqualizer = hideEqualizer()
        val actions = MediaActions(
            playPause = { togglePlay() },
            next = { active?.transportControls?.skipToNext() },
            previous = if (settings.isIslandMediaShowPreviousEnabled()) ({ active?.transportControls?.skipToPrevious() }) else null,
            like = if (canShowLike(controller)) ({ like() }) else null,
            dislike = if (canShowLike(controller)) dislikeAction(controller) else null,
            progress = { active?.let(MediaSessionSource::position) ?: 0f },
            canSeek = { active?.let(MediaSessionSource::canSeek) ?: false },
            seekTo = { fraction -> active?.let { MediaSessionSource.seekTo(it, fraction) } },
            extras = extraActions(controller),
        )
        IslandMediaState.skip = { forward ->
            if (forward) {
                if (canSkipForward) actions.next()
            } else if (canSkipBack) {
                active?.transportControls?.skipToPrevious()
            }
            true
        }
        publish(
            IslandItem(
                key = ITEM_KEY,
                expandedParticles = true,
                priority = IslandPriority.MEDIA,
                placement = CompactPlacement.Dynamic,
                compact = listOfNotNull(
                    CompactCell("media.art") { MediaArtCue(t.artwork, mediaAccent(artAccent), 22.dp) },
                    CompactCell("media.eq") {
                        val slide by IslandSlideFeedback.state.collectAsState()
                        val track = slide as? SlideFeedback.Track
                        if (track != null) {
                            TrackSkipPill(track.next, track.armed, mediaAccent(artAccent))
                        } else {
                            EqualizerBars(isPlaying, mediaAccent(artAccent))
                        }
                    }.takeUnless { hideEqualizer },
                ),
                compactVisible = !revived,
                line = LineContent(
                    icon = { IslandBitmap(t.artwork, 24.dp, circle = true) },
                    start = t.artist,
                    end = t.title,
                    endSlot = if (hideEqualizer) null else ({ EqualizerBars(isPlaying, mediaAccent(artAccent)) }),
                ).takeUnless { revived },
                expanded = ExpandedContent { scope ->
                    MediaExpanded(t.title, t.artist, t.artwork, mediaAccent(t.accent?.let { Color(it) }), isPlaying, isLiked, actions, scope, canSkipBack = canSkipBack, canSkipForward = canSkipForward, packageName = t.packageName, style = playerStyle)
                },
                accent = artAccent,
                onOpen = { openPlayer() },
                sourcePackage = t.packageName,
                hideExpandedQueue = stack.isEmpty(),
                expandedQueueOnly = true,
                queueAccent = t.accent?.let { Color(it) },
                stack = stack,
                sideBubble = if (!revived && settings.isIslandMediaBubbleEnabled()) mediaBubble(t, isPlaying, artAccent) else null,
                attachmentAnchor = IslandAnchor.MEDIA,
                attachmentTitle = t.title,
                attachmentActive = isPlaying,
                attachmentPositionMs = { active?.let(MediaSessionSource::positionMs) ?: 0L },
            ),
        )
    }

    private fun mediaBubble(t: Track, playing: Boolean, artAccent: Color?): SideBubble {
        val art = t.artwork?.asImageBitmap()
        val progress = { active?.let(MediaSessionSource::position) ?: 0f }
        val open = { ctx?.request?.invoke(PluginRequest.Expand(ITEM_KEY)); Unit }
        val fillArt = settings.isIslandMediaBubbleFillArtEnabled()
        val round = StackIcon("media.bubble", onSelect = open, fill = true) { size ->
            MediaBubbleRing(art, playing, progress, mediaAccent(artAccent), size)
        }
        // Without the bars the wide pill has nothing next to the art
        val wide = if (fillArt || !hideEqualizer()) {
            listOf(
                StackIcon("media.bubble", onSelect = open, fill = true, widthFactor = BUBBLE_PILL_WIDTH) { size ->
                    MediaBubblePill(art, playing, progress, mediaAccent(artAccent), size, fillArt)
                },
            )
        } else {
            null
        }
        return SideBubble(priority = SideBubblePriority.MEDIA, onOpen = open, icons = listOf(round), soloIcons = wide)
    }

    private fun publishLastPlayer() {
        val controller = lastController
        val t = lastTrack
        val alive = controller != null && source?.all.orEmpty().any { it.sessionToken == controller.sessionToken }
        if (!settings.isIslandShowMediaEnabled() || !alive || t == null || controller == null) {
            if (!alive) {
                lastController = null
                lastTrack = null
            }
            IslandMediaState.current.value = null
            return
        }
        val actions = MediaActions(
            playPause = {
                if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
                    controller.transportControls.pause()
                } else {
                    controller.transportControls.play()
                }
            },
            next = { controller.transportControls.skipToNext() },
            previous = if (settings.isIslandMediaShowPreviousEnabled()) ({ controller.transportControls.skipToPrevious() }) else null,
            like = if (canShowLike(controller)) ({ like() }) else null,
            dislike = if (canShowLike(controller)) dislikeAction(controller) else null,
            progress = { MediaSessionSource.position(controller) },
            canSeek = { MediaSessionSource.canSeek(controller) },
            seekTo = { fraction -> MediaSessionSource.seekTo(controller, fraction) },
            extras = extraActions(controller),
        )
        IslandMediaState.current.value = MediaSnapshot(
            title = t.title,
            artist = t.artist,
            artwork = t.artwork,
            accent = artAccent(t),
            playing = controller.playbackState?.state == PlaybackState.STATE_PLAYING,
            liked = MediaSessionSource.isLiked(context, controller),
            actions = actions,
            canSkipBack = supportsAction(controller, PlaybackState.ACTION_SKIP_TO_PREVIOUS),
            canSkipForward = supportsAction(controller, PlaybackState.ACTION_SKIP_TO_NEXT),
            packageName = t.packageName,
        )
    }

    private suspend fun retryArtwork(key: String, controller: MediaController) {
        ART_RETRY_DELAYS_MS.forEach { wait ->
            delay(wait)
            if (track?.key != key || active?.sessionToken != controller.sessionToken) return
            val art = withContext(Dispatchers.IO) { MediaSessionSource.artwork(context, controller.metadata) } ?: return@forEach
            if (track?.key != key || active?.sessionToken != controller.sessionToken) return
            track = track?.copy(artwork = art, accent = accentFrom(art))
            lastTrack = track
            render()
            return
        }
    }

    private fun togglePlay() {
        val controller = active ?: return
        if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
            controller.transportControls.pause()
        } else {
            controller.transportControls.play()
        }
    }

    private fun like() {
        context.sendBroadcast(
            Intent(NotificationListener.ACTION_LIKE_CURRENT_SONG)
                .setPackage(context.packageName)
                .putExtra(NotificationListener.EXTRA_LIKE_TARGET_PACKAGE, active?.packageName),
        )
        refreshLiked()
    }

    private fun dislikeAction(controller: MediaController): (() -> Unit)? {
        val custom = controller.playbackState?.customActions.orEmpty().firstOrNull { MediaButtonKind.of(it) == MediaButtonKind.Dislike }
        if (custom == null && controller.ratingType != Rating.RATING_THUMB_UP_DOWN) return null
        return {
            if (custom != null) {
                controller.transportControls.sendCustomAction(custom, custom.extras)
            } else {
                controller.transportControls.setRating(Rating.newThumbRating(false))
            }
            refreshLiked()
        }
    }

    private fun refreshLiked() {
        ctx?.mainHandler?.postDelayed({
            active?.let { liked = MediaSessionSource.isLiked(context, it) }
            render()
        }, 400L)
    }

    private fun openPlayer() {
        val controller = active ?: return
        if (!sendPendingIntent(context, controller.sessionActivity)) launchPackage(context, controller.packageName)
    }

    companion object {
        const val ID = "media"
        const val ITEM_KEY = "media"
        private const val PAUSED_GRACE_MS = 3000L
        private const val MAX_EXTRA_ACTIONS = 5
    }
}

@Composable
private fun MediaSessionIcon(icon: Bitmap?, playing: Boolean, size: Dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        IslandBitmap(icon, size * 0.72f)
        if (playing) EqualizerBars(true, Color.White, size = size * 0.4f)
    }
}
