package com.sameerasw.essentials.island.plugins.caffeinate

import com.sameerasw.essentials.island.state.IslandStillness
import com.sameerasw.essentials.island.ui.components.islandAccent

import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.controller.CaffeinateController
import com.sameerasw.essentials.island.model.CompactCell
import com.sameerasw.essentials.island.model.CompactPlacement
import com.sameerasw.essentials.island.model.ExpandedContent
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.IslandPriority
import com.sameerasw.essentials.island.model.LineContent
import com.sameerasw.essentials.island.plugins.BaseIslandPlugin
import com.sameerasw.essentials.island.ui.components.IslandIcon
import com.sameerasw.essentials.island.ui.components.RollingText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class CaffeinatePlugin : BaseIslandPlugin() {
    override val id = "caffeinate"

    override val settingKeys = setOf(
        SettingsRepository.KEY_ISLAND_SHOW_CAFFEINATE,
        SettingsRepository.KEY_ISLAND_CAFFEINATE_SHOW_TIME,
    )

    private var observer: Job? = null
    private var ticker: Job? = null

    override fun onStart() {
        observer = ctx?.scope?.launch {
            snapshotFlow {
                listOf(
                    CaffeinateController.isActive.value,
                    CaffeinateController.isStarting.value,
                    CaffeinateController.startingTimeLeft.value,
                    CaffeinateController.selectedTimeout.value,
                    CaffeinateController.endTime.value,
                )
            }.collect {
                render()
                restartTicker()
            }
        }
    }

    override fun onStop() {
        observer?.cancel()
        ticker?.cancel()
    }

    override fun refresh() = render()

    private fun restartTicker() {
        ticker?.cancel()
        if (!CaffeinateController.isActive.value || CaffeinateController.endTime.value <= 0L) return
        ticker = ctx?.scope?.launch {
            while (isActive) {
                val remaining = CaffeinateController.endTime.value - System.currentTimeMillis()
                val secondTick = (remaining % 1000L).let { if (it <= 0L) 1000L else it } + 2L
                if (remaining < 60_000L) delay(secondTick) else IslandStillness.awaitTick(secondTick, IslandStillness.msToMinuteChange(remaining, true))
                render()
            }
        }
    }

    private fun render() {
        val state = if (ctx == null) null else CaffeinateState.read(context, settings)
        if (state == null) {
            publish(null)
            return
        }
        publish(
            IslandItem(
                key = ITEM_KEY,
                priority = IslandPriority.CAFFEINATE,
                placement = CompactPlacement.Dynamic,
                compact = listOfNotNull(
                    CompactCell("caffeinate.icon") { IslandIcon(R.drawable.rounded_coffee_24, size = 18.dp, tint = islandAccent()) },
                    if (state.showTime) CompactCell("caffeinate.time", edgePadded = true) { RollingText(state.value) } else null,
                ),
                line = LineContent(
                    icon = { IslandIcon(R.drawable.rounded_coffee_24, tint = islandAccent()) },
                    start = state.title,
                    end = state.value,
                ),
                expanded = ExpandedContent { scope ->
                    CaffeinateExpanded(state, scope) { openCaffeinate(context) }
                },
                chipLabel = state.value.takeIf { state.showTime },
                chipProgress = state.progress,
                onOpen = { openCaffeinate(context) },
            ),
        )
    }

    companion object {
        const val ITEM_KEY = "caffeinate"
    }
}
