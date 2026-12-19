package com.sameerasw.essentials.island.plugins.brief

import com.sameerasw.essentials.island.model.IslandPriorityEntries

object BriefSections {
    const val BATTERY = "battery"
    const val CALENDAR = "calendar"
    const val SQUARES = "squares"
    const val LIVE = "live"

    // Saved by builds that kept every plugin card in one section
    private const val LEGACY_CARDS = "cards"

    val SHAREABLE = setOf(BATTERY, CALENDAR, LIVE, LEGACY_CARDS)

    fun ordered(saved: List<String>, packages: List<String>): List<String> {
        val providers = packages.map(IslandPriorityEntries::providerId)
        val defaults = listOf(BATTERY, LIVE) + providers + CALENDAR
        val result = saved.flatMap { if (it == LEGACY_CARDS) providers else listOf(it) }
            .filter { it in defaults }
            .distinct()
            .toMutableList()
        if (result.isEmpty()) return defaults
        defaults.filterNot { it in result }.forEach { id ->
            when {
                id == BATTERY -> result.add(0, id)
                id == CALENDAR -> result.add(id)
                else -> result.add(result.indexOfLast { it == BATTERY || IslandPriorityEntries.isProvider(it) } + 1, id)
            }
        }
        return result
    }

    // Square cards share one block, so their sections stay together above the hide line
    fun grouped(order: List<String>, squares: Set<String>, line: String? = null, anchor: String? = null): List<String> {
        val members = order.takeWhile { it != line }.filter { it in squares }
        if (members.size < 2) return order
        val keep = anchor?.takeIf { it in members } ?: members.first()
        val rest = order.filterNot { it in members && it != keep }
        val at = rest.indexOf(keep)
        return rest.subList(0, at) + members + rest.subList(at + 1, rest.size)
    }

    fun hidden(saved: Set<String>, packages: List<String>): Set<String> =
        if (LEGACY_CARDS in saved) saved - LEGACY_CARDS + packages.map(IslandPriorityEntries::providerId) else saved
}

internal data class BriefLayout(
    val order: List<String>,
    val hidden: Set<String>,
    val shapes: Map<String, String>,
    val translucentCards: Boolean,
)
