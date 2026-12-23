package com.sameerasw.essentials.island.plugins.travel

import com.sameerasw.essentials.island.ui.components.islandAccent

import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.CompactCell
import com.sameerasw.essentials.island.model.CompactPlacement
import com.sameerasw.essentials.island.model.ExpandedContent
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.IslandPriority
import com.sameerasw.essentials.island.model.LineContent
import com.sameerasw.essentials.island.plugins.BaseIslandPlugin
import com.sameerasw.essentials.island.ui.components.IslandIcon
import com.sameerasw.essentials.island.ui.components.RollingText
import com.sameerasw.essentials.services.LocationReachedService

class TravelPlugin : BaseIslandPlugin() {
    override val id = "travel"

    override val settingKeys = Trip.KEYS + SettingsRepository.KEY_ISLAND_SHOW_TRAVEL

    override fun refresh() {
        ctx ?: return
        val trip = Trip.read(context)
        if (trip == null || !settings.isIslandShowTravelEnabled()) {
            publish(null)
            return
        }
        publish(
            IslandItem(
                key = ITEM_KEY,
                chipLabel = trip.distance,
                chipProgress = trip.progress,
                priority = IslandPriority.TRAVEL,
                placement = CompactPlacement.Dynamic,
                compact = listOf(
                    CompactCell("travel.icon") { IslandIcon(trip.iconRes, size = 18.dp, tint = islandAccent()) },
                    CompactCell("travel.distance", edgePadded = true) { RollingText(trip.distance) },
                ),
                line = LineContent(
                    icon = { IslandIcon(trip.iconRes, tint = islandAccent()) },
                    start = trip.name,
                    end = trip.distance,
                ),
                expanded = ExpandedContent { scope ->
                    TravelExpanded(
                        trip = trip,
                        onTogglePause = { sendTravelAction(context, if (trip.paused) LocationReachedService.ACTION_RESUME else LocationReachedService.ACTION_PAUSE) },
                        onStop = { sendTravelAction(context, LocationReachedService.ACTION_STOP) },
                        onOpen = { openTravel(context) },
                        scope = scope,
                    )
                },
                onOpen = { openTravel(context) },
            ),
        )
    }

    companion object {
        const val ITEM_KEY = "travel"
    }
}
