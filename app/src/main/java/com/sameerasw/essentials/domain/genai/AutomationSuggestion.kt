/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Models & Registries
 * File: AutomationSuggestion.kt
 * Description: Structured model output for AI automation creation.
 */

package com.sameerasw.essentials.domain.genai

import androidx.annotation.Keep
import com.google.mlkit.genai.schema.annotations.Generable
import com.google.mlkit.genai.schema.annotations.Guide

@Keep
@Generable("The parts of an automation picked from the allowed IDs")
data class AutomationOutline(
    @Guide(description = "Automation type", enumValues = ["TRIGGER", "STATE", "APP"])
    val type: String = "TRIGGER",
    @Guide(description = "Trigger ID, only for TRIGGER")
    val trigger: String? = null,
    @Guide(description = "State ID, only for STATE")
    val state: String? = null,
    @Guide(description = "Action IDs in order, only for TRIGGER", maxItems = 8)
    val actions: List<String> = emptyList(),
    @Guide(description = "Action IDs run when the state or app starts", maxItems = 8)
    val entryActions: List<String> = emptyList(),
    @Guide(description = "Action IDs run when the state or app ends", maxItems = 8)
    val exitActions: List<String> = emptyList(),
    @Guide(description = "App names the automation watches, only for APP")
    val apps: List<String> = emptyList(),
    @Guide(description = "Part of the request that no ID can do")
    val unsupported: String? = null,
)

@Keep
@Generable("Values for one numbered slot")
data class StepValues(
    @Guide(description = "Slot number")
    val slot: Int = 0,
    val hour: Int? = null,
    val minute: Int? = null,
    val endHour: Int? = null,
    val endMinute: Int? = null,
    @Guide(description = "Days, 1 is Sunday and 7 is Saturday")
    val days: List<Int> = emptyList(),
    @Guide(description = "Device, network, keyboard or mode name")
    val name: String? = null,
    @Guide(description = "App or tag names")
    val apps: List<String> = emptyList(),
    val text: String? = null,
    val body: String? = null,
    val number: Int? = null,
    val upper: Int? = null,
    val option: String? = null,
    val options: List<String> = emptyList(),
)

@Keep
@Generable("Values for the numbered slots")
data class AutomationDetails(
    val steps: List<StepValues> = emptyList(),
)

data class AutomationSuggestion(
    val outline: AutomationOutline,
    val values: Map<Int, StepValues> = emptyMap(),
)

enum class SlotSection { TRIGGER, STATE, ACTION, ENTRY, EXIT }

data class Slot(
    val number: Int,
    val section: SlotSection,
    val id: String,
)

// Gson leaves explicit JSON nulls in non-null fields
@Suppress("USELESS_ELVIS")
fun AutomationOutline.sanitized() =
    AutomationOutline(
        type = (type ?: "TRIGGER").uppercase(),
        trigger = trigger?.takeIf { it.isNotBlank() && it != "null" },
        state = state?.takeIf { it.isNotBlank() && it != "null" },
        actions = actions?.filterNotNull().orEmpty(),
        entryActions = entryActions?.filterNotNull().orEmpty(),
        exitActions = exitActions?.filterNotNull().orEmpty(),
        apps = apps?.filterNotNull().orEmpty(),
        unsupported = unsupported?.takeIf { it.isNotBlank() && it != "null" },
    )

@Suppress("USELESS_ELVIS")
fun StepValues.sanitized() =
    copy(
        days = days?.filterNotNull().orEmpty(),
        apps = apps?.filterNotNull().orEmpty(),
        options = options?.filterNotNull().orEmpty(),
    )

fun AutomationOutline.slots(): List<Slot> {
    val items =
        when (type) {
            "STATE" -> listOfNotNull(state?.let { SlotSection.STATE to it }) + entryAndExit()
            "APP" -> entryAndExit()
            else ->
                listOfNotNull(trigger?.let { SlotSection.TRIGGER to it }) +
                    actions.map { SlotSection.ACTION to it }
        }
    return items.mapIndexed { index, (section, id) -> Slot(index + 1, section, id) }
}

private fun AutomationOutline.entryAndExit(): List<Pair<SlotSection, String>> =
    entryActions.ifEmpty { actions }.map { SlotSection.ENTRY to it } + exitActions.map { SlotSection.EXIT to it }
