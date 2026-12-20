package com.sameerasw.essentials.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class SnippetVariableResolverTest {
    private val fixedDate =
        Calendar.getInstance(Locale.US).apply {
            set(2026, Calendar.DECEMBER, 20, 14, 35, 9)
            set(Calendar.MILLISECOND, 0)
        }.time

    @Test
    fun plainTextWithoutVariablesReturnsUnchanged() {
        val result = SnippetVariableResolver.resolve("Hello world!", fixedDate, Locale.US)
        assertEquals("Hello world!", result.text)
        assertNull(result.cursorOffset)
    }

    @Test
    fun resolvesBuiltInDateTimeVariables() {
        val template = "{{date}} | {{time}} | {{datetime}} | {{day}}/{{month}}/{{year}} | {{weekday}} | {{month_name}}"
        val result = SnippetVariableResolver.resolve(template, fixedDate, Locale.US)
        assertEquals("2026-12-20 | 14:35 | 2026-12-20 14:35 | 20/12/2026 | Sunday | December", result.text)
        assertNull(result.cursorOffset)
    }

    @Test
    fun resolvesCustomDateAndTimeFormats() {
        val result = SnippetVariableResolver.resolve("{{date:dd MMM yyyy}} at {{time:hh:mm a}}", fixedDate, Locale.US)
        assertEquals("20 Dec 2026 at 02:35 PM", result.text)
        assertNull(result.cursorOffset)
    }

    @Test
    fun invalidCustomFormatLeavesTokenUntouched() {
        val result = SnippetVariableResolver.resolve("Today: {{date:invalid_xyz}}", fixedDate, Locale.US)
        assertEquals("Today: {{date:invalid_xyz}}", result.text)
        assertNull(result.cursorOffset)
    }

    @Test
    fun unknownVariableLeavesTokenUntouched() {
        val result = SnippetVariableResolver.resolve("Hi {{unknown_var}}!", fixedDate, Locale.US)
        assertEquals("Hi {{unknown_var}}!", result.text)
        assertNull(result.cursorOffset)
    }

    @Test
    fun cursorMarkerIsRemovedAndOffsetIsReturned() {
        val result = SnippetVariableResolver.resolve("Hi {{cursor}}, today is {{date}}!", fixedDate, Locale.US)
        assertEquals("Hi , today is 2026-12-20!", result.text)
        assertEquals(3, result.cursorOffset)
    }

    @Test
    fun variableNamesAreCaseInsensitive() {
        val result = SnippetVariableResolver.resolve("{{YEAR}}-{{Month}}-{{DAY}}{{CURSOR}}", fixedDate, Locale.US)
        assertEquals("2026-12-20", result.text)
        assertEquals(10, result.cursorOffset)
    }

    @Test
    fun multipleCursorMarkersUseFirstAndStripAll() {
        val result = SnippetVariableResolver.resolve("Hello {{cursor}}world {{cursor}}!", fixedDate, Locale.US)
        assertEquals("Hello world !", result.text)
        assertEquals(6, result.cursorOffset)
    }

    @Test
    fun emptyCustomFormatLeavesTokenUntouched() {
        val result = SnippetVariableResolver.resolve("Today: {{date:}}", fixedDate, Locale.US)
        assertEquals("Today: {{date:}}", result.text)
        assertNull(result.cursorOffset)
    }
}
