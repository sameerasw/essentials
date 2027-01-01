/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Models & Registries
 * File: SuggestionBuilder.kt
 * Description: Turns model output into an automation without guessing missing parts.
 */

package com.sameerasw.essentials.domain.genai

import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.diy.Automation
import com.sameerasw.essentials.domain.diy.Trigger
import java.util.UUID
import com.sameerasw.essentials.domain.diy.State as DIYState

sealed interface Problem {
    val blocking: Boolean get() = true

    data class UnknownId(
        val id: String,
    ) : Problem {
        override val blocking: Boolean get() = false
    }

    data class Unsupported(
        val text: String,
    ) : Problem {
        override val blocking: Boolean get() = false
    }

    data class NameNotFound(
        val name: String,
    ) : Problem

    data class MissingValue(
        val id: String,
    ) : Problem

    data object DismissNeedsNotification : Problem {
        override val blocking: Boolean get() = false
    }

    data object MissingTrigger : Problem

    data object MissingState : Problem

    data object MissingApps : Problem

    data object MissingActions : Problem
}

data class BuildResult(
    val automation: Automation,
    val problems: List<Problem>,
) {
    val canCreate: Boolean get() = problems.none { it.blocking }
}

object SuggestionBuilder {
    fun build(
        suggestion: AutomationSuggestion,
        names: DeviceNames,
        id: String = UUID.randomUUID().toString(),
    ): BuildResult {
        val outline = suggestion.outline
        val scope = BuildScope(names)
        val type =
            when (outline.type) {
                "STATE" -> Automation.Type.STATE
                "APP" -> Automation.Type.APP
                else -> Automation.Type.TRIGGER
            }

        var trigger: Trigger? = null
        var state: DIYState? = null
        val actions = mutableListOf<Action>()
        val entryActions = mutableListOf<Action>()
        val exitActions = mutableListOf<Action>()

        outline.slots().forEach { slot ->
            val values = suggestion.values[slot.number] ?: StepValues(slot.number)
            when (slot.section) {
                SlotSection.TRIGGER -> trigger = scope.build(AutomationCatalog.triggers, slot.id, values)
                SlotSection.STATE -> state = scope.build(AutomationCatalog.states, slot.id, values)
                SlotSection.ACTION -> scope.build(AutomationCatalog.actions, slot.id, values)?.let(actions::add)
                SlotSection.ENTRY -> scope.build(AutomationCatalog.actions, slot.id, values)?.let(entryActions::add)
                SlotSection.EXIT -> scope.build(AutomationCatalog.actions, slot.id, values)?.let(exitActions::add)
            }
        }

        val problems = scope.problems
        outline.unsupported?.let { problems += Problem.Unsupported(it) }

        if (trigger !is Trigger.NotificationReceived) {
            listOf(actions, entryActions, exitActions).forEach { list ->
                if (list.remove(Action.DismissTriggerNotification)) {
                    problems += Problem.DismissNeedsNotification
                }
            }
        }

        val apps = if (type == Automation.Type.APP) scope.resolveAll(outline.apps, names.apps).map { it.id } else emptyList()

        if (type == Automation.Type.TRIGGER && trigger == null) problems += Problem.MissingTrigger
        if (type == Automation.Type.STATE && state == null) problems += Problem.MissingState
        if (type == Automation.Type.APP && apps.isEmpty()) problems += Problem.MissingApps
        if (actions.isEmpty() && entryActions.isEmpty() && exitActions.isEmpty()) problems += Problem.MissingActions

        val isSequence = type != Automation.Type.TRIGGER
        return BuildResult(
            automation =
                Automation(
                    id = id,
                    type = type,
                    trigger = trigger,
                    state = state,
                    selectedApps = apps,
                    actions = actions,
                    entryActions = entryActions.takeIf { isSequence },
                    exitActions = exitActions.takeIf { isSequence },
                ),
            problems = problems.distinct(),
        )
    }

    private fun <T : Any> BuildScope.build(
        entries: List<CatalogEntry<T>>,
        id: String,
        values: StepValues,
    ): T? {
        val entry = entries.find { it.id.equals(id, true) }
        if (entry == null) {
            problems += Problem.UnknownId(id)
            return null
        }
        val built = entry.build(this, values)
        if (built == null) problems += Problem.MissingValue(entry.id)
        return built
    }
}
