/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Models & Registries
 * File: GenAIEvaluator.kt
 * Description: Runs the bundled request set on the device, for debug builds.
 */

package com.sameerasw.essentials.domain.genai

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.sameerasw.essentials.domain.diy.Automation

data class EvaluationCase(
    val request: String = "",
    val type: String = "",
    val `when`: String? = null,
    val actions: List<String> = emptyList(),
    val exitActions: List<String>? = null,
)

object GenAIEvaluator {
    private const val TAG = "GenAIEvaluator"
    private const val ASSET = "genai_requests.json"

    fun parse(json: String): List<EvaluationCase> = Gson().fromJson(json, Array<EvaluationCase>::class.java).toList()

    fun matches(
        case: EvaluationCase,
        automation: Automation,
    ): Boolean {
        val isTrigger = automation.type == Automation.Type.TRIGGER
        val condition = automation.trigger ?: automation.state
        val actions = if (isTrigger) automation.actionList else automation.entryActionList
        return automation.type.name == case.type &&
            condition?.javaClass?.simpleName == case.`when` &&
            actions.map { it.javaClass.simpleName } == case.actions &&
            automation.exitActionList.map { it.javaClass.simpleName } == case.exitActions.orEmpty()
    }

    suspend fun run(context: Context): Pair<Int, Int> {
        val cases = parse(context.assets.open(ASSET).bufferedReader().use { it.readText() })
        var passed = 0
        cases.forEach { case ->
            val result = GenAIAutomationService.suggestAutomation(case.request, context)
            val automation = result.getOrNull()?.automation
            if (automation != null && matches(case, automation)) {
                passed++
            } else {
                Log.w(TAG, "Failed: ${case.request} -> ${automation ?: result.exceptionOrNull()}")
            }
        }
        Log.i(TAG, "Passed $passed of ${cases.size}")
        return passed to cases.size
    }
}
