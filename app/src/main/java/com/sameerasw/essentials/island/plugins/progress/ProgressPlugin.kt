package com.sameerasw.essentials.island.plugins.progress

import com.sameerasw.essentials.island.model.IslandLiveCard
import com.sameerasw.essentials.island.ui.BUBBLE_PILL_WIDTH
import com.sameerasw.essentials.island.ui.BubblePillContent
import com.sameerasw.essentials.island.ui.components.rememberLoopValue
import com.sameerasw.essentials.island.ui.components.islandStill
import com.sameerasw.essentials.island.ui.components.islandAccent

import com.sameerasw.essentials.island.ui.motionTween

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.animation.fadeOut
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ColorFilter
import com.sameerasw.essentials.utils.AppIconUtil
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.model.ProgressNotificationData
import com.sameerasw.essentials.island.model.CompactCell
import com.sameerasw.essentials.island.model.CompactPlacement
import com.sameerasw.essentials.island.model.ExpandedContent
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.IslandPriority
import com.sameerasw.essentials.island.model.PluginRequest
import com.sameerasw.essentials.island.model.SideBubble
import com.sameerasw.essentials.island.model.SideBubblePriority
import com.sameerasw.essentials.island.model.StackIcon
import com.sameerasw.essentials.island.plugins.BaseIslandPlugin
import com.sameerasw.essentials.island.plugins.launchPackage
import com.sameerasw.essentials.island.plugins.sendPendingIntent
import com.sameerasw.essentials.island.ui.IslandHaptics
import com.sameerasw.essentials.island.ui.IslandMotion
import com.sameerasw.essentials.services.NotificationListener
import androidx.compose.foundation.layout.Spacer
import com.sameerasw.essentials.island.ui.components.pillProgressOutline

class ProgressPlugin : BaseIslandPlugin() {
    override val id = "progress"

    override val settingKeys = setOf(
        SettingsRepository.KEY_ISLAND_NOTIF_SKIP_SILENT,
        SettingsRepository.KEY_ISLAND_SECONDARY_BUBBLE,
        SettingsRepository.KEY_ISLAND_NOTIF_KEEP_PROGRESS,
        SettingsRepository.KEY_ISLAND_LIVE_UPDATES_FILTER_APPS,
        SettingsRepository.KEY_ISLAND_LIVE_UPDATES_SELECTED_APPS,
    )

    private var data: ProgressNotificationData? = null
    private var icon: ImageBitmap? = null
    private var all: List<ProgressNotificationData> = emptyList()
    private val icons = HashMap<String, Pair<Bitmap?, ImageBitmap?>>()
    private val order = mutableListOf<String>()
    private val themed = HashMap<String, ImageBitmap?>()
    private var selectedKey: String? = null

    private val listener = object : NotificationListener.ProgressNotificationListener {
        override fun onProgressNotificationUpdated(data: ProgressNotificationData?) {}

        override fun onProgressNotificationsUpdated(all: List<ProgressNotificationData>) {
            ctx?.mainHandler?.post { update(all) }
        }
    }

    override fun onStart() {
        NotificationListener.addProgressNotificationListener(listener)
        NotificationListener.instance?.refreshProgressNow()
    }

    override fun onStop() {
        NotificationListener.removeProgressNotificationListener(listener)
        data = null
        icon = null
        all = emptyList()
        icons.clear()
        order.clear()
        themed.clear()
        selectedKey = null
    }

    override fun refresh() {
        ctx ?: return
        update(NotificationListener.getProgressNotifications())
    }

    private fun update(incoming: List<ProgressNotificationData>) {
        if (ctx == null) return
        val skipSilent = settings.isIslandNotifSkipSilentEnabled()
        val allowed = settings.getIslandLiveUpdatesAllowedApps()
        val next = incoming.filter { (allowed == null || it.packageName in allowed) && !(skipSilent && it.isSilent && it.isIndeterminate) }
        val keys = next.mapTo(HashSet()) { it.key }
        order.retainAll(keys)
        next.asReversed().forEach { if (it.key !in order) order.add(it.key) }
        val byKey = next.associateBy { it.key }
        all = order.mapNotNull { byKey[it] }
        icons.keys.retainAll(keys)
        themed.keys.retainAll(next.mapTo(HashSet()) { it.packageName })
        next.forEach { d ->
            if (d.packageName !in themed) {
                themed[d.packageName] = runCatching { AppIconUtil.monochromeAppIcon(context, d.packageName)?.asImageBitmap() }.getOrNull()
            }
            val cached = icons[d.key]
            val fresh = d.icon
            val same = cached != null && (cached.first === fresh || (fresh != null && cached.first?.sameAs(fresh) == true))
            if (!same) icons[d.key] = fresh to fresh?.asImageBitmap()
        }
        if (selectedKey !in keys) selectedKey = null
        data = all.firstOrNull { it.key == selectedKey } ?: all.firstOrNull()
        icon = data?.let { icons[it.key]?.second }
        render()
    }

    private fun bubblesMode(): Boolean = settings.isIslandSecondaryBubbleEnabled()

    private fun select(key: String) {
        selectedKey = key
        data = all.firstOrNull { it.key == key } ?: return
        icon = icons[key]?.second
        render()
        ctx?.request?.invoke(PluginRequest.Expand(ITEM_KEY))
    }

    private fun render() {
        val d = data
        if (ctx == null || d == null || !settings.isIslandNotifKeepProgressEnabled()) {
            publish(null)
            return
        }
        val image = icon
        val progress = d.progress / 100f
        val indeterminate = d.isIndeterminate
        val bubbles = bubblesMode()
        publish(
            IslandItem(
                key = ITEM_KEY,
                priority = IslandPriority.PROGRESS,
                expandedParticles = true,
                placement = CompactPlacement.Dynamic,
                compact = listOf(
                    CompactCell("progress.ring") {
                        ProgressRing(progress, indeterminate, image, islandAccent(), tinted = d.iconIsGlyph)
                    },
                ),
                expanded = ExpandedContent { scope ->
                    ProgressExpanded(
                        icon = icons[d.key]?.first ?: d.icon,
                        iconIsGlyph = d.iconIsGlyph,
                        title = d.title ?: d.appName ?: d.packageName,
                        text = d.text,
                        progress = progress,
                        indeterminate = indeterminate,
                        accent = islandAccent(),
                        actions = d.actions,
                        onAction = { action ->
                            IslandHaptics.button(context)
                            NotificationListener.instance?.performNotificationAction(action)
                        },
                        onOpen = { open(d) },
                        scope = scope,
                    )
                },
                onOpen = { open(d) },
                sourcePackage = d.packageName,
                liveCards = all.map { entry ->
                    val glyph = if (entry.iconIsGlyph) icons[entry.key]?.second else themed[entry.packageName]
                    val ringIcon = glyph ?: icons[entry.key]?.second
                    IslandLiveCard(
                        key = "$ITEM_KEY:${entry.key}",
                        icon = { ProgressRing(entry.progress / 100f, entry.isIndeterminate, ringIcon, islandAccent(), 36.dp, tinted = glyph != null) },
                        value = pillLabel(entry),
                        label = entry.title ?: entry.appName ?: entry.packageName,
                        onClick = { select(entry.key) },
                    )
                },
                compactVisible = !bubbles,
                sideBubble = if (bubbles) {
                    SideBubble(
                        priority = SideBubblePriority.PROGRESS,
                        onOpen = { select(d.key) },
                        icons = all.map { entry ->
                            val glyph = if (entry.iconIsGlyph) icons[entry.key]?.second else themed[entry.packageName]
                            val ringIcon = glyph ?: icons[entry.key]?.second
                            StackIcon(entry.key, onSelect = { select(entry.key) }, fill = true) { size ->
                                ProgressRing(entry.progress / 100f, entry.isIndeterminate, ringIcon, islandAccent(), size, tinted = glyph != null)
                            }
                        },
                        soloIcons = all.map { entry ->
                            val glyph = if (entry.iconIsGlyph) icons[entry.key]?.second else themed[entry.packageName]
                            val ringIcon = glyph ?: icons[entry.key]?.second
                            StackIcon(entry.key, onSelect = { select(entry.key) }, fill = true, widthFactor = BUBBLE_PILL_WIDTH) { size ->
                                ProgressPill(entry.progress / 100f, entry.isIndeterminate, ringIcon, pillLabel(entry), islandAccent(), size, tinted = glyph != null)
                            }
                        },
                    )
                } else {
                    SideBubble(
                        priority = SideBubblePriority.PROGRESS,
                        whenOccupiedOnly = true,
                        onOpen = { ctx?.request?.invoke(PluginRequest.Expand(ITEM_KEY)) },
                        content = { bubbleSize ->
                            ProgressRing(progress, indeterminate, image, islandAccent(), bubbleSize, tinted = d.iconIsGlyph)
                        },
                    )
                },
            ),
        )
    }

    private fun open(d: ProgressNotificationData) {
        if (!sendPendingIntent(context, d.contentIntent)) launchPackage(context, d.packageName)
    }

    private fun pillLabel(entry: ProgressNotificationData): String =
        entry.shortText ?: if (entry.isIndeterminate) "" else "${entry.progress.toInt()}%"

    companion object {
        const val ITEM_KEY = "progress"
    }
}

@Composable
private fun ProgressPill(progress: Float, indeterminate: Boolean, icon: ImageBitmap?, label: String, color: Color, height: Dp, tinted: Boolean = false) {
    val fraction by animateFloatAsState(progress.coerceIn(0f, 1f), IslandMotion.float(), label = "pillProgress")
    val phase by rememberLoopValue(indeterminate && !islandStill(), 1f, 1600)
    Box(Modifier.fillMaxSize()) {
        Spacer(
            Modifier.fillMaxSize().pillProgressOutline(color) { measure, segment ->
                val length = measure.length
                if (indeterminate) {
                    val start = phase * length
                    val end = start + length * 0.25f
                    measure.getSegment(start, minOf(end, length), segment, true)
                    if (end > length) measure.getSegment(0f, end - length, segment, true)
                } else {
                    measure.getSegment(0f, length * fraction, segment, true)
                }
            },
        )
        BubblePillContent(
            label,
            color,
            height,
            icon = icon?.let {
                {
                    Image(
                        bitmap = it,
                        contentDescription = null,
                        contentScale = if (tinted) ContentScale.Fit else ContentScale.Crop,
                        colorFilter = if (tinted) ColorFilter.tint(color) else null,
                        modifier = Modifier.size(height * if (tinted) 0.8f else 0.62f).clip(CircleShape),
                    )
                }
            },
        )
    }
}

@Composable
internal fun ProgressRing(progress: Float, indeterminate: Boolean, icon: ImageBitmap?, color: Color, size: Dp = 24.dp, tinted: Boolean = false) {
    val sweep by animateFloatAsState(360f * progress.coerceIn(0f, 1f), IslandMotion.float(), label = "progressSweep")
    val rotation by rememberLoopValue(indeterminate && !islandStill(), 360f, 1200)
    Box(
        Modifier
            .sizeIn(maxWidth = size, maxHeight = size)
            .aspectRatio(1f, matchHeightConstraintsFirst = true),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val diameter = this.size.minDimension
            val stroke = diameter * 0.1f
            val topLeft = Offset((this.size.width - diameter + stroke) / 2f, (this.size.height - diameter + stroke) / 2f)
            val arcSize = Size(diameter - stroke, diameter - stroke)
            drawArc(color.copy(alpha = 0.25f), 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            if (indeterminate) {
                drawArc(color, rotation - 90f, 90f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            } else {
                drawArc(color, -90f, sweep, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = null,
                contentScale = if (tinted) ContentScale.Fit else ContentScale.Crop,
                colorFilter = if (tinted) ColorFilter.tint(color) else null,
                modifier = Modifier.fillMaxSize(if (tinted) 0.8f else 0.62f).aspectRatio(1f).clip(CircleShape),
            )
        }
    }
}
