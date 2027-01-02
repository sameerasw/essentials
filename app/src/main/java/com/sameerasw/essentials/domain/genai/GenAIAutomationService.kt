/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Models & Registries
 * File: GenAIAutomationService.kt
 * Description: Domain model and business logic entry for GenAIAutomationService.kt.
 */

package com.sameerasw.essentials.domain.genai

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.ExperimentalGenAiApi
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.GenerateContentRequest
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.SystemInstruction
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import com.google.mlkit.genai.prompt.generateTypedContentRequest
import com.sameerasw.essentials.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.reflect.KClass

object GenAIAutomationService {
    private const val TAG = "GenAIAutomationService"
    private const val OUTPUT_TOKENS = 1024
    private const val DEFAULT_TOKEN_LIMIT = 4000
    private val gson = Gson()

    @Volatile
    private var cachedSupport: Boolean? = null

    suspend fun isSupported(): Boolean {
        cachedSupport?.let { return it }
        return withContext(Dispatchers.IO) {
            var generativeModel: GenerativeModel? = null
            try {
                generativeModel = Generation.getClient()
                val status = generativeModel.checkStatus()
                (status == FeatureStatus.AVAILABLE || status == FeatureStatus.DOWNLOADABLE || status == FeatureStatus.DOWNLOADING)
                    .also { cachedSupport = it }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to check GenAI status", e)
                false
            } finally {
                generativeModel?.close()
            }
        }
    }

    suspend fun suggestAutomation(
        userPrompt: String,
        context: Context,
    ): Result<BuildResult> =
        withContext(Dispatchers.IO) {
            val model = Generation.getClient()
            try {
                prepare(model)
                val session = Session(model, probe(model))
                val names = DeviceNamesLoader.load(context)
                var result = SuggestionBuilder.build(session.suggest(userPrompt, null), names)
                val mistakes = describeMistakes(result)
                if (mistakes != null) {
                    val retry = SuggestionBuilder.build(session.suggest(userPrompt, mistakes), names)
                    if (retry.problems.count { it.blocking } < result.problems.count { it.blocking }) result = retry
                }
                Result.success(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error generating automation suggestion", e)
                Result.failure(e)
            } finally {
                model.close()
            }
        }

    private suspend fun prepare(model: GenerativeModel) {
        when (model.checkStatus()) {
            FeatureStatus.UNAVAILABLE -> error("GenAI feature is UNAVAILABLE on this device")
            FeatureStatus.DOWNLOADABLE, FeatureStatus.DOWNLOADING ->
                model.download().collect { status ->
                    if (status is DownloadStatus.DownloadFailed) error("Gemini Nano download failed: ${status.e.message}")
                }
        }
    }

    @OptIn(ExperimentalGenAiApi::class)
    private suspend fun probe(model: GenerativeModel): Capabilities {
        val capabilities =
            Capabilities(
                systemPrompt = runCatching { model.isSystemPromptAvailable() }.getOrDefault(false),
                structuredOutput = runCatching { model.isStructuredOutputFeatureAvailable() }.getOrDefault(false),
                tokenLimit = runCatching { model.getTokenLimit() }.getOrDefault(DEFAULT_TOKEN_LIMIT),
            )
        Log.i(TAG, "Model ${runCatching { model.getBaseModelName() }.getOrNull()}: $capabilities")
        return capabilities
    }

    // Names that are not on the device cannot be fixed by asking again
    private fun describeMistakes(result: BuildResult): String? =
        result.problems
            .mapNotNull { problem ->
                when (problem) {
                    is Problem.UnknownId -> "${problem.id} is not a listed ID"
                    is Problem.MissingValue -> "${problem.id} had no usable value"
                    Problem.DismissNeedsNotification -> "DismissTriggerNotification needs the NotificationReceived trigger"
                    Problem.MissingTrigger -> "TRIGGER needs a trigger ID"
                    Problem.MissingState -> "STATE needs a state ID"
                    Problem.MissingApps -> "APP needs apps"
                    Problem.MissingActions -> "no actions were given"
                    is Problem.NameNotFound, is Problem.Unsupported -> null
                }
            }.takeIf { it.isNotEmpty() }
            ?.joinToString("; ")

    private inline fun debugLog(message: () -> String) {
        if (BuildConfig.DEBUG) Log.d(TAG, message())
    }

    private data class Capabilities(
        val systemPrompt: Boolean,
        val structuredOutput: Boolean,
        val tokenLimit: Int,
    )

    private class Session(
        private val model: GenerativeModel,
        private val capabilities: Capabilities,
    ) {
        suspend fun suggest(
            request: String,
            mistakes: String?,
        ): AutomationSuggestion {
            val described = fits(GenAIPrompts.outline(request, true, capabilities.structuredOutput, mistakes))
            val outline =
                generate(AutomationOutline::class) { typed -> GenAIPrompts.outline(request, described, typed, mistakes) }
                    .sanitized()
            debugLog { "Outline for \"$request\": $outline" }

            val slots =
                outline
                    .slots()
                    .mapNotNull { slot -> GenAIPrompts.entryFor(slot)?.let { slot to it } }
                    .filter { (_, entry) -> entry.values.isNotEmpty() }
            if (slots.isEmpty()) return AutomationSuggestion(outline)

            val details = generate(AutomationDetails::class) { typed -> GenAIPrompts.details(request, slots, typed) }
            @Suppress("USELESS_ELVIS")
            val steps = details.steps?.filterNotNull().orEmpty()
            debugLog { "Values: $steps" }
            return AutomationSuggestion(outline, steps.associate { it.slot to it.sanitized() })
        }

        private suspend fun fits(prompt: String): Boolean {
            val tokens = runCatching { model.countTokens(request(prompt)).totalTokens }.getOrDefault(0)
            return tokens + OUTPUT_TOKENS < capabilities.tokenLimit
        }

        @OptIn(ExperimentalGenAiApi::class)
        private suspend fun <T : Any> generate(
            type: KClass<T>,
            prompt: (typed: Boolean) -> String,
        ): T {
            if (capabilities.structuredOutput) {
                try {
                    val typed = generateTypedContentRequest(request(prompt(true)), type, true)
                    model.generateContent(typed).candidates.firstOrNull()?.response?.let { return it }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Structured output failed, reading plain JSON instead", e)
                }
            }
            val candidate = model.generateContent(request(prompt(false))).candidates.firstOrNull()
            val text = candidate?.text.orEmpty()
            val start = text.indexOf('{')
            val end = text.lastIndexOf('}')
            check(start in 0 until end) { "AI response had no JSON. Finish reason: ${candidate?.finishReason}" }
            return gson.fromJson(text.substring(start, end + 1), type.java)
        }

        private fun request(prompt: String): GenerateContentRequest =
            if (capabilities.systemPrompt) {
                generateContentRequest(SystemInstruction(GenAIPrompts.SYSTEM), TextPart(prompt)) {
                    temperature = 0f
                    maxOutputTokens = OUTPUT_TOKENS
                }
            } else {
                generateContentRequest(TextPart("${GenAIPrompts.SYSTEM}\n$prompt")) {
                    temperature = 0f
                    maxOutputTokens = OUTPUT_TOKENS
                }
            }
    }
}
