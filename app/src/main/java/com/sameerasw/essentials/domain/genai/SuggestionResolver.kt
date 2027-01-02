/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Models & Registries
 * File: SuggestionResolver.kt
 * Description: Matches names written by the user to things on the device.
 */

package com.sameerasw.essentials.domain.genai

data class Named(
    val id: String,
    val name: String,
)

data class DeviceNames(
    val apps: List<Named> = emptyList(),
    val bluetooth: List<Named> = emptyList(),
    val freezeTags: List<Named> = emptyList(),
    val keyboards: List<Named> = emptyList(),
    val modes: List<Named> = emptyList(),
)

object SuggestionResolver {
    // Returns null when nothing matches or when several candidates match equally well
    fun resolve(
        query: String,
        candidates: List<Named>,
    ): Named? {
        val wanted = normalize(query)
        if (wanted.isEmpty()) return null
        val words = words(query)
        val tiers: List<(Named) -> Boolean> =
            listOf(
                { it.id == query },
                { normalize(it.name) == wanted },
                { words(it.name).containsAll(words) },
                { normalize(it.name).startsWith(wanted) },
                { wanted.length >= MIN_CONTAINS && normalize(it.name).contains(wanted) },
            )
        for (matches in tiers) {
            val found = candidates.filter(matches)
            if (found.isNotEmpty()) return found.singleOrNull()
        }
        return null
    }

    private fun normalize(value: String): String = value.lowercase().filter { it.isLetterOrDigit() }

    private fun words(value: String): Set<String> =
        value.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.toSet()

    private const val MIN_CONTAINS = 4
}
