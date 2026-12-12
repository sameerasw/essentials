package com.sameerasw.essentials.domain.configshare

import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.diy.ActionGsonAdapter
import com.sameerasw.essentials.utils.ShellUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedActionPolicyTest {
    @Test
    fun keepsHarmlessAction() {
        val json = ActionGsonAdapter.toJson(Action.ToggleFlashlight)
        assertEquals(json, SharedActionPolicy.sanitize(json))
    }

    @Test
    fun dropsPrivilegedActions() {
        val entry = Action.SettingsEntry(key = "x", value = "1;id")
        listOf(
            Action.CustomSettings(listOf(entry)),
            Action.FreezeApps(listOf("com.example")),
            Action.OpenActivity("com.example", "com.example.Main"),
            Action.Keyboard("com.example/.Ime"),
        ).forEach { assertNull(SharedActionPolicy.sanitize(ActionGsonAdapter.toJson(it))) }
    }

    @Test
    fun dropsUnknownAndMalformed() {
        listOf("", "{}", "[]", "not json", """{"type":"Nope"}""").forEach { assertNull(SharedActionPolicy.sanitize(it)) }
    }

    @Test
    fun quotesShellArguments() {
        assertEquals("'1;id'", ShellUtils.quoteArg("1;id"))
        assertEquals("'a'\\''b'", ShellUtils.quoteArg("a'b"))
    }
}
