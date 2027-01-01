/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Models & Registries
 * File: GenAIPrompts.kt
 * Description: Prompt text for the two generation passes.
 */

package com.sameerasw.essentials.domain.genai

object GenAIPrompts {
    const val SYSTEM =
        "You turn a request into a phone automation using only the listed IDs. " +
            "Never invent an ID. If no ID can do part of the request, put that part in unsupported."

    private const val OUTLINE_RULES = """
Types:
TRIGGER: something happens once, such as an event or a clock time. Fill trigger and actions.
STATE: something lasts for a while, including between two times. Fill state, entryActions and exitActions.
APP: while certain apps are open. Fill apps, entryActions and exitActions.
exitActions run when the state or app ends. Use them for "while", "during" or "when I leave".
Use only IDs for things the request asks for. Keep actions in the order asked and repeat an ID if it is asked twice.
Leave unsupported empty unless part of the request has no matching ID, then copy that part's own words."""

    private const val OUTLINE_SHAPE = """
Reply with only JSON with these keys: type, trigger, state, actions, entryActions, exitActions, apps, unsupported."""

    private const val DETAILS_SHAPE = """
Reply with only JSON: {"steps":[{"slot":1,...}]} using only the keys each slot asks for."""

    fun outline(
        request: String,
        described: Boolean,
        typed: Boolean,
        problems: String?,
    ): String =
        buildString {
            appendLine("Request: $request")
            appendLine(OUTLINE_RULES)
            appendIds("Trigger IDs", AutomationCatalog.triggers, described)
            appendIds("State IDs", AutomationCatalog.states, described)
            appendIds("Action IDs", AutomationCatalog.actions, described)
            if (!typed) appendLine(OUTLINE_SHAPE)
            problems?.let { appendLine("Your last answer had these mistakes, fix them: $it") }
            appendLine("Answer for this request only.")
            append("Request: $request")
        }

    fun details(
        request: String,
        slots: List<Pair<Slot, CatalogEntry<*>>>,
        typed: Boolean,
    ): String =
        buildString {
            appendLine("Fill the values for each slot, copying them from the request. Leave out anything the request does not say.")
            slots.forEach { (slot, entry) ->
                appendLine("Slot ${slot.number}: ${entry.id}, ${entry.description}. Values: ${entry.values}")
            }
            if (!typed) appendLine(DETAILS_SHAPE)
            append("Request: $request")
        }

    private fun StringBuilder.appendIds(
        title: String,
        entries: List<CatalogEntry<*>>,
        described: Boolean,
    ) {
        appendLine("$title:")
        if (described) {
            entries.forEach { appendLine("${it.id} - ${it.description}") }
        } else {
            appendLine(entries.joinToString { it.id })
        }
    }

    fun entryFor(slot: Slot): CatalogEntry<*>? {
        val entries =
            when (slot.section) {
                SlotSection.TRIGGER -> AutomationCatalog.triggers
                SlotSection.STATE -> AutomationCatalog.states
                SlotSection.ACTION, SlotSection.ENTRY, SlotSection.EXIT -> AutomationCatalog.actions
            }
        return entries.find { it.id.equals(slot.id, true) }
    }
}
