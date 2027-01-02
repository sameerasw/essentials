/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Unit Tests - Activities
 * File: TopAppMatchesTest.kt
 * Description: Unit tests for the Essentials Search app filter.
 */

package com.sameerasw.essentials.ui.activities

import androidx.compose.ui.graphics.ImageBitmap
import com.sameerasw.essentials.domain.model.NotificationApp
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Proxy

class TopAppMatchesTest {
    private val icon =
        Proxy.newProxyInstance(
            ImageBitmap::class.java.classLoader,
            arrayOf(ImageBitmap::class.java),
        ) { _, _, _ -> null } as ImageBitmap

    private fun app(name: String) = NotificationApp(name, name, false, icon, false, 0L)

    @Test
    fun topAppMatches_filtersThenPutsFrozenFirstAndKeepsSix() {
        val apps = listOf("Map G", "map b", "Map C", "Map D", "Map E", "Map F", "Map A", "Clock").map(::app)

        val result = topAppMatches(apps, "MAP") { it == "Map G" || it == "Clock" }

        assertEquals(listOf("Map G", "Map A", "map b", "Map C", "Map D", "Map E"), result.map { it.appName })
        assertEquals(listOf(true, false, false, false, false, false), result.map { it.isFrozen })
    }
}
