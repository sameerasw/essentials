/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Tests
 * File: SuggestionResolverTest.kt
 * Description: Name matching for the AI builder.
 */

package com.sameerasw.essentials.domain.genai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SuggestionResolverTest {
    private val apps =
        listOf(
            Named("maps", "Maps"),
            Named("photos", "Google Photos"),
            Named("drive", "Google Drive"),
            Named("wifi", "Wi-Fi Analyzer"),
        )

    private fun resolve(query: String) = SuggestionResolver.resolve(query, apps)?.id

    @Test
    fun matchesIgnoringCaseAndPunctuation() = assertEquals("wifi", resolve("wifi analyzer"))

    @Test
    fun matchesASingleWord() = assertEquals("photos", resolve("photos"))

    @Test
    fun refusesAmbiguousNames() = assertNull(resolve("google"))

    @Test
    fun refusesUnknownNames() = assertNull(resolve("spotify"))
}
