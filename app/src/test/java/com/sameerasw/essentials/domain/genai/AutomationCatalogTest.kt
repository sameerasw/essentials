/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Tests
 * File: AutomationCatalogTest.kt
 * Description: Keeps the AI catalog in step with the automation model.
 */

package com.sameerasw.essentials.domain.genai

import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.diy.State
import com.sameerasw.essentials.domain.diy.Trigger
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import kotlin.reflect.KClass

class AutomationCatalogTest {
    // SettingsEntry and BroadcastExtra are nested values, not subclasses of these sealed types
    private fun <T : Any> assertCovered(
        type: KClass<T>,
        entries: List<CatalogEntry<T>>,
        excluded: Set<KClass<out T>>,
    ) {
        val missing = type.sealedSubclasses - entries.map { it.type }.toSet() - excluded
        assertEquals("Add these to AutomationCatalog or its excluded list", emptyList<KClass<out T>>(), missing)
    }

    @Test
    fun everyTriggerIsCovered() = assertCovered(Trigger::class, AutomationCatalog.triggers, AutomationCatalog.excludedTriggers)

    @Test
    fun everyStateIsCovered() = assertCovered(State::class, AutomationCatalog.states, AutomationCatalog.excludedStates)

    @Test
    fun everyActionIsCovered() = assertCovered(Action::class, AutomationCatalog.actions, AutomationCatalog.excludedActions)

    @Test
    fun idsAreUniqueWithinEachKind() {
        listOf(AutomationCatalog.triggers, AutomationCatalog.states, AutomationCatalog.actions).forEach { entries ->
            val ids = entries.map { it.id.lowercase() }
            assertEquals(ids.distinct(), ids)
        }
    }

    @Test
    fun requestSetOnlyExpectsBuildableClasses() {
        val cases = GenAIEvaluator.parse(File("src/debug/assets/genai_requests.json").readText())
        val conditions = (AutomationCatalog.triggers + AutomationCatalog.states).map { it.type.simpleName }.toSet()
        val actions = AutomationCatalog.actions.map { it.type.simpleName }.toSet()
        cases.forEach { case ->
            case.`when`?.let { assertEquals(case.request, true, it in conditions) }
            assertEquals(case.request, true, actions.containsAll(case.actions + case.exitActions.orEmpty()))
        }
    }
}
