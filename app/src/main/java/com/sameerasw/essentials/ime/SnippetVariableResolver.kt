/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Ime
 * File: SnippetVariableResolver.kt
 * Description: Resolves dynamic date/time variables and cursor placement markers in text snippets.
 */

package com.sameerasw.essentials.ime

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ResolvedSnippet(
    val text: String,
    val cursorOffset: Int? = null,
)

object SnippetVariableResolver {
    const val CURSOR_TOKEN = "{{cursor}}"

    val SUGGESTED_VARIABLES: List<String> =
        listOf(
            "{{date}}",
            "{{time}}",
            "{{datetime}}",
            "{{day}}",
            "{{weekday}}",
            "{{month}}",
            "{{month_name}}",
            "{{year}}",
            CURSOR_TOKEN,
        )

    private val VARIABLE_REGEX = Regex("""\{\{([a-zA-Z_]+)(?::([^}]+))?\}\}""")

    fun resolve(
        template: String,
        now: Date = Date(),
        locale: Locale = Locale.getDefault(),
    ): ResolvedSnippet {
        if (!template.contains("{{")) {
            return ResolvedSnippet(text = template, cursorOffset = null)
        }

        val result = StringBuilder(template.length)
        var cursorOffset: Int? = null
        var lastIndex = 0

        for (match in VARIABLE_REGEX.findAll(template)) {
            result.append(template, lastIndex, match.range.first)
            val name = match.groupValues[1].lowercase(Locale.ROOT)
            val formatArg = if (match.value.contains(':')) match.groupValues[2] else null

            if (name == "cursor" && formatArg == null) {
                if (cursorOffset == null) {
                    cursorOffset = result.length
                }
            } else {
                val replacement = resolveToken(name, formatArg, now, locale)
                result.append(replacement ?: match.value)
            }
            lastIndex = match.range.last + 1
        }
        result.append(template, lastIndex, template.length)

        return ResolvedSnippet(text = result.toString(), cursorOffset = cursorOffset)
    }

    private fun resolveToken(
        name: String,
        formatArg: String?,
        now: Date,
        locale: Locale,
    ): String? {
        if (formatArg != null) {
            if (formatArg.isEmpty()) return null
            return when (name) {
                "date", "time", "datetime" -> formatDate(formatArg, now, locale)
                else -> null
            }
        }

        val pattern =
            when (name) {
                "date" -> "yyyy-MM-dd"
                "time" -> "HH:mm"
                "datetime" -> "yyyy-MM-dd HH:mm"
                "day" -> "dd"
                "weekday" -> "EEEE"
                "month" -> "MM"
                "month_name" -> "MMMM"
                "year" -> "yyyy"
                else -> return null
            }
        return formatDate(pattern, now, locale)
    }

    private fun formatDate(
        pattern: String,
        now: Date,
        locale: Locale,
    ): String? =
        try {
            SimpleDateFormat(pattern, locale).format(now)
        } catch (_: IllegalArgumentException) {
            null
        }
}
