package com.sameerasw.essentials.island.plugins.caffeinate

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.controller.CaffeinateController
import com.sameerasw.essentials.island.model.IslandExpandedScope
import com.sameerasw.essentials.island.state.IslandStillness
import com.sameerasw.essentials.island.ui.IslandTextStyles
import com.sameerasw.essentials.island.ui.components.CameraRow
import com.sameerasw.essentials.island.ui.components.ConnectedButtonRow
import com.sameerasw.essentials.island.ui.components.ConnectedItem
import com.sameerasw.essentials.island.ui.components.ConnectedTextLabel
import com.sameerasw.essentials.island.ui.components.IslandIcon
import com.sameerasw.essentials.island.ui.components.MarqueeText
import com.sameerasw.essentials.island.ui.components.RollingText
import com.sameerasw.essentials.island.ui.components.islandAccent
import com.sameerasw.essentials.utils.AppIconUtil

internal class CaffeinateState(
    val title: String,
    val value: String,
    val subtitle: String,
    val progress: Float?,
    val starting: Boolean,
    val showTime: Boolean,
) {
    companion object {
        fun read(context: Context, settings: SettingsRepository): CaffeinateState? {
            if (!settings.isIslandShowCaffeinateEnabled()) return null
            val active = CaffeinateController.isActive.value
            val starting = CaffeinateController.isStarting.value && !active
            if (!starting && !active) return null
            val end = CaffeinateController.endTime.value
            val duration = CaffeinateController.durationMillis.value
            val remaining = if (end > 0L) end - System.currentTimeMillis() else 0L
            val value = when {
                starting -> presetLabel(CaffeinateController.selectedTimeout.value)
                end <= 0L -> ""
                else -> format(remaining)
            }
            return CaffeinateState(
                title = context.getString(R.string.feat_caffeinate_title),
                value = value,
                subtitle = when {
                    starting -> context.getString(R.string.caffeinate_starting_in, CaffeinateController.startingTimeLeft.value)
                    end <= 0L -> context.getString(R.string.caffeinate_notification_desc)
                    else -> context.getString(R.string.caffeinate_remaining, value)
                },
                progress = if (!starting && end > 0L && duration > 0L) (remaining.toFloat() / duration).coerceIn(0f, 1f) else null,
                starting = starting,
                showTime = value.isNotEmpty() && settings.isIslandCaffeinateShowTimeEnabled(),
            )
        }

        private fun format(ms: Long): String {
            if (IslandStillness.isStill && ms >= 60_000L) return IslandStillness.coarse(ms, true)
            val total = (ms.coerceAtLeast(0L) + 999L) / 1000L
            val h = total / 3600
            val m = (total % 3600) / 60
            val s = total % 60
            return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
        }

        private fun presetLabel(minutes: Int): String =
            if (minutes == -1) "" else if (minutes >= 60) "${minutes / 60}h" else "${minutes}m"
    }
}

internal fun openCaffeinate(context: Context) {
    try {
        context.startActivity(
            AppIconUtil.mainIntent(context)
                .putExtra("feature", "Caffeinate")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    } catch (_: Exception) {
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CaffeinateExpanded(state: CaffeinateState, scope: IslandExpandedScope, onOpen: () -> Unit) {
    val context = LocalContext.current
    val spec = scope.spec
    val sidePadding = spec.expandedPadding + spec.expandedCorner * 0.35f
    val accent = islandAccent()
    Box(propagateMinConstraints = true) {
        Column(Modifier.fillMaxWidth().padding(spec.expandedOutset)) {
            Spacer(Modifier.height(spec.expandedTopPadding))
            scope.CameraRow(
                title = state.title,
                start = {
                    IslandIcon(R.drawable.rounded_coffee_24, size = 20.dp, tint = accent)
                },
                end = { if (state.value.isNotEmpty()) RollingText(state.value) },
            )
            Spacer(Modifier.height(4.dp))
            MarqueeText(
                text = state.subtitle,
                style = IslandTextStyles.body,
                modifier = Modifier.fillMaxWidth().padding(horizontal = sidePadding),
            )
            val progress = state.progress
            if (progress != null) {
                Spacer(Modifier.height(16.dp))
                LinearWavyProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = sidePadding),
                    color = accent,
                    trackColor = Color.White.copy(alpha = 0.2f),
                )
            }
            Spacer(Modifier.height(16.dp))
            val items = buildList {
                if (state.starting) {
                    add(ConnectedItem({ CaffeinateController.cycleTimeout(context) }) { ConnectedTextLabel(stringResource(R.string.caffeinate_timeout_presets_title)) })
                }
                add(
                    ConnectedItem({
                        CaffeinateController.cancelAll(context)
                        scope.collapse()
                    }) { ConnectedTextLabel(stringResource(R.string.action_stop)) },
                )
                add(
                    ConnectedItem({
                        onOpen()
                        scope.collapse()
                    }) { ConnectedTextLabel(stringResource(R.string.island_progress_open)) },
                )
            }
            ConnectedButtonRow(
                height = 44.dp,
                modifier = Modifier.padding(horizontal = sidePadding).padding(bottom = spec.expandedBottomPadding),
                container = Color.White.copy(alpha = 0.2f),
                items = items,
            )
        }
    }
}
