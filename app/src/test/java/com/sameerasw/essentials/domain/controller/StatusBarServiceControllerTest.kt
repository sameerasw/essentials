/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Controllers
 * File: StatusBarServiceControllerTest.kt
 * Description: Unit tests for StatusBarManager disable flag mapping and shell command formatting.
 */

package com.sameerasw.essentials.domain.controller

import com.sameerasw.essentials.utils.StatusBarManager
import org.junit.Assert.assertEquals
import org.junit.Test

class StatusBarServiceControllerTest {
    @Test
    fun emptyFlagsMapToNoPrimaryMask() {
        assertEquals(StatusBarServiceController.DISABLE_NONE, StatusBarManager.toPrimaryMask(emptySet()))
    }

    @Test
    fun individualFlagsMapToTheirOwnBits() {
        assertEquals(
            StatusBarServiceController.DISABLE_EXPAND,
            StatusBarManager.toPrimaryMask(setOf(StatusBarManager.FLAG_STATUSBAR_EXPANSION)),
        )
        assertEquals(
            StatusBarServiceController.DISABLE_NOTIFICATION_ICONS,
            StatusBarManager.toPrimaryMask(setOf(StatusBarManager.FLAG_NOTIFICATION_ICONS)),
        )
        assertEquals(
            StatusBarServiceController.DISABLE_NOTIFICATION_ALERTS,
            StatusBarManager.toPrimaryMask(setOf(StatusBarManager.FLAG_NOTIFICATION_PEEK)),
        )
        assertEquals(
            StatusBarServiceController.DISABLE_SYSTEM_INFO,
            StatusBarManager.toPrimaryMask(setOf(StatusBarManager.FLAG_SYSTEM_ICONS)),
        )
        assertEquals(
            StatusBarServiceController.DISABLE_HOME,
            StatusBarManager.toPrimaryMask(setOf(StatusBarManager.FLAG_HOME)),
        )
        assertEquals(
            StatusBarServiceController.DISABLE_CLOCK,
            StatusBarManager.toPrimaryMask(setOf(StatusBarManager.FLAG_CLOCK)),
        )
        assertEquals(
            StatusBarServiceController.DISABLE_RECENT,
            StatusBarManager.toPrimaryMask(setOf(StatusBarManager.FLAG_RECENTS)),
        )
        assertEquals(
            StatusBarServiceController.DISABLE_SEARCH,
            StatusBarManager.toPrimaryMask(setOf(StatusBarManager.FLAG_SEARCH)),
        )
    }

    @Test
    fun statusBarIconFlagsCombineIntoSingleMask() {
        val flags =
            setOf(
                StatusBarManager.FLAG_SYSTEM_ICONS,
                StatusBarManager.FLAG_CLOCK,
                StatusBarManager.FLAG_NOTIFICATION_ICONS,
                StatusBarManager.FLAG_NOTIFICATION_PEEK,
            )

        assertEquals(0x00960000, StatusBarManager.toPrimaryMask(flags))
    }

    @Test
    fun unknownFlagsAreIgnored() {
        val flags = setOf(StatusBarManager.FLAG_NONE, "not-a-flag")

        assertEquals(StatusBarServiceController.DISABLE_NONE, StatusBarManager.toPrimaryMask(flags))
    }

    @Test
    fun quickSettingsMapsToSecondaryMask() {
        assertEquals(
            StatusBarServiceController.DISABLE2_QUICK_SETTINGS,
            StatusBarManager.toSecondaryMask(setOf(StatusBarManager.FLAG_QUICK_SETTINGS)),
        )
    }

    @Test
    fun primaryFlagsDoNotProduceSecondaryMask() {
        val flags = setOf(StatusBarManager.FLAG_CLOCK, StatusBarManager.FLAG_HOME, StatusBarManager.FLAG_NOTIFICATION_PEEK)

        assertEquals(StatusBarServiceController.DISABLE2_NONE, StatusBarManager.toSecondaryMask(flags))
        assertEquals(StatusBarServiceController.DISABLE2_NONE, StatusBarManager.toSecondaryMask(emptySet()))
    }

    @Test
    fun commandForFormatsShellFlags() {
        assertEquals("notification-peek", StatusBarManager.FLAG_NOTIFICATION_PEEK)
        assertEquals(
            "cmd statusbar send-disable-flag notification-peek",
            StatusBarManager.commandFor(setOf(StatusBarManager.FLAG_NOTIFICATION_PEEK)),
        )
        assertEquals("cmd statusbar send-disable-flag none", StatusBarManager.commandFor(emptySet()))
    }
}
