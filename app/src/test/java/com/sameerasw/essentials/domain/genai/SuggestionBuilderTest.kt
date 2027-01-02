/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Tests
 * File: SuggestionBuilderTest.kt
 * Description: Builds automations from recorded model replies.
 */

package com.sameerasw.essentials.domain.genai

import com.google.gson.Gson
import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.diy.Automation
import com.sameerasw.essentials.domain.diy.Trigger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionBuilderTest {
    private val names =
        DeviceNames(
            apps = listOf(Named("com.spotify.music", "Spotify"), Named("com.google.android.youtube", "YouTube")),
            bluetooth = listOf(Named("00:11:22:33:44:55", "Pixel Buds Pro")),
        )

    private fun build(
        outline: String,
        details: String = """{"steps":[]}""",
    ): BuildResult {
        val gson = Gson()
        val steps = gson.fromJson(details, AutomationDetails::class.java).steps
        val suggestion =
            AutomationSuggestion(
                gson.fromJson(outline, AutomationOutline::class.java).sanitized(),
                steps.associate { it.slot to it.sanitized() },
            )
        return SuggestionBuilder.build(suggestion, names, "id")
    }

    @Test
    fun keepsRepeatedActionsWithTheirOwnValues() {
        val result =
            build(
                """{"type":"TRIGGER","trigger":"ChargerConnected","actions":["Wait","TurnOnWifi","Wait"]}""",
                """{"steps":[{"slot":2,"number":5},{"slot":4,"number":10}]}""",
            )

        assertTrue(result.canCreate)
        assertEquals(listOf(Action.Wait(5), Action.TurnOnWifi, Action.Wait(10)), result.automation.actionList)
    }

    @Test
    fun keepsEveryEntryAndExitAction() {
        val result =
            build(
                """{"type":"STATE","state":"Charging","entryActions":["TurnOnCaffeinate","TurnOnDarkTheme"],"exitActions":["TurnOffCaffeinate"]}""",
            )

        assertEquals(listOf(Action.TurnOnCaffeinate, Action.TurnOnDarkTheme), result.automation.entryActionList)
        assertEquals(listOf(Action.TurnOffCaffeinate), result.automation.exitActionList)
    }

    @Test
    fun resolvesSpokenNames() {
        val result =
            build(
                """{"type":"TRIGGER","trigger":"BluetoothConnected","actions":["OpenApp"]}""",
                """{"steps":[{"slot":1,"name":"pixel buds"},{"slot":2,"apps":["spotify"]}]}""",
            )

        assertEquals(Trigger.BluetoothConnected("00:11:22:33:44:55", "Pixel Buds Pro"), result.automation.trigger)
        assertEquals(listOf(Action.OpenApp("com.spotify.music")), result.automation.actionList)
    }

    @Test
    fun unknownTriggerIsNotReplaced() {
        val result = build("""{"type":"TRIGGER","trigger":"PhoneShaken","actions":["ToggleFlashlight"]}""")

        assertNull(result.automation.trigger)
        assertFalse(result.canCreate)
        assertTrue(Problem.UnknownId("PhoneShaken") in result.problems)
    }

    @Test
    fun unknownDeviceBlocksCreation() {
        val result =
            build(
                """{"type":"TRIGGER","trigger":"BluetoothConnected","actions":["ToggleFlashlight"]}""",
                """{"steps":[{"slot":1,"name":"car stereo"}]}""",
            )

        assertFalse(result.canCreate)
        assertTrue(Problem.NameNotFound("car stereo") in result.problems)
    }

    @Test
    fun missingTimeIsNotMidnight() {
        val result = build("""{"type":"TRIGGER","trigger":"Schedule","actions":["ToggleFlashlight"]}""")

        assertNull(result.automation.trigger)
        assertTrue(Problem.MissingValue("Schedule") in result.problems)
    }

    @Test
    fun reportsUnsupportedPartsButStillCreates() {
        val result = build("""{"type":"TRIGGER","trigger":"ScreenOff","actions":["ClearRecents"],"unsupported":"order a pizza"}""")

        assertTrue(result.canCreate)
        assertTrue(Problem.Unsupported("order a pizza") in result.problems)
    }

    @Test
    fun dismissNeedsANotificationTrigger() {
        val result = build("""{"type":"TRIGGER","trigger":"ScreenOff","actions":["DismissTriggerNotification","ClearRecents"]}""")

        assertEquals(listOf(Action.ClearRecents), result.automation.actionList)
        assertTrue(Problem.DismissNeedsNotification in result.problems)
    }

    @Test
    fun appAutomationUsesInstalledPackages() {
        val result = build("""{"type":"APP","apps":["YouTube"],"entryActions":["TurnOffAutoBrightness"]}""")

        assertEquals(Automation.Type.APP, result.automation.type)
        assertEquals(listOf("com.google.android.youtube"), result.automation.selectedApps)
    }

    @Test
    fun nullListsFromTheModelAreEmpty() {
        val result = build("""{"type":"TRIGGER","trigger":"ScreenOff","actions":null,"apps":null}""")

        assertTrue(Problem.MissingActions in result.problems)
    }
}
