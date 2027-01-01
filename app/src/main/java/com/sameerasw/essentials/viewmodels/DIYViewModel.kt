/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Automation & DIY Rules
 * File: DIYViewModel.kt
 * Description: ViewModel managing custom triggers, system actions, AI automation suggestions,
 * and rule persistent storage.
 */

package com.sameerasw.essentials.viewmodels

import com.sameerasw.essentials.R
import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.diy.Automation
import com.sameerasw.essentials.domain.diy.DIYRepository
import com.sameerasw.essentials.domain.diy.State
import com.sameerasw.essentials.domain.diy.Trigger
import com.sameerasw.essentials.domain.diy.DIYShareManager
import com.sameerasw.essentials.domain.genai.BuildResult
import com.sameerasw.essentials.domain.genai.GenAIAutomationService
import com.sameerasw.essentials.services.NotificationListener
import com.sameerasw.essentials.services.automation.executors.CombinedActionExecutor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class GenAIState {
    object Idle : GenAIState()

    object Loading : GenAIState()

    data class Success(
        val result: BuildResult,
    ) : GenAIState()

    data class Error(
        val message: String,
    ) : GenAIState()
}

class DIYViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val repository = DIYRepository

    private val _genAIState = MutableStateFlow<GenAIState>(GenAIState.Idle)
    val genAIState: StateFlow<GenAIState> = _genAIState.asStateFlow()

    init {
        repository.init(application)
    }

    val automations: StateFlow<List<Automation>> =
        repository.automations
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList(),
            )

    /**
     * Executes the delete automation operation.
     *
     * @param id [String] Target id.
     */
    fun deleteAutomation(id: String) {
        repository.removeAutomation(id)
    }

    /**
     * Executes the toggle automation operation.
     *
     * @param id [String] Target id.
     */
    fun toggleAutomation(id: String) {
        repository.getAutomation(id)?.let { automation ->
            repository.updateAutomation(automation.copy(isEnabled = !automation.isEnabled))
        }
    }

    fun setAutomationsEnabled(ids: Set<String>, enabled: Boolean) {
        ids.forEach { id ->
            repository.getAutomation(id)?.let { automation ->
                if (automation.isEnabled != enabled) {
                    repository.updateAutomation(automation.copy(isEnabled = enabled))
                }
            }
        }
    }

    fun deleteAutomations(ids: Set<String>) {
        ids.forEach { repository.removeAutomation(it) }
    }

    /**
     * Runs the automation's action(s) immediately, without waiting for its trigger/state.
     *
     * @param automation [Automation] Target automation.
     */
    fun testAutomation(automation: Automation) {
        val context = getApplication<Application>().applicationContext
        val actionsToTest =
            if (automation.type == Automation.Type.STATE || automation.type == Automation.Type.APP) {
                automation.entryActionList
            } else {
                automation.actionList
            }
        viewModelScope.launch {
            val matchingNotificationKey =
                (automation.trigger as? Trigger.NotificationReceived)?.let { trigger ->
                    withContext(Dispatchers.IO) {
                        NotificationListener.findNewestMatchingNotificationKey(trigger)
                    }
                }
            CombinedActionExecutor.executeAll(
                context,
                actionsToTest,
                triggerNotificationKey = matchingNotificationKey,
            )
        }
    }

    /**
     * Executes the request gen ai suggestion operation.
     *
     * @param description [String] Target description.
     * @param context [Context?] Target context.
     */
    fun requestGenAISuggestion(
        description: String,
        context: Context? = null,
    ) {
        viewModelScope.launch {
            _genAIState.value = GenAIState.Loading
            val appContext = context ?: getApplication<Application>().applicationContext
            val result = GenAIAutomationService.suggestAutomation(description, appContext)
            _genAIState.value =
                result.fold(
                    onSuccess = { GenAIState.Success(it) },
                    onFailure = { GenAIState.Error(it.message ?: getApplication<Application>().getString(R.string.diy_genai_failed)) },
                )
        }
    }

    /**
     * Executes the dismiss gen ai suggestion operation.
     */
    fun dismissGenAISuggestion() {
        _genAIState.value = GenAIState.Idle
    }

    /**
     * Executes the confirm gen ai suggestion operation.
     *
     * @param result [BuildResult] Target suggestion.
     */
    fun confirmGenAISuggestion(result: BuildResult) {
        val missing = DIYShareManager.missingPermissions(getApplication(), result.automation)
        repository.addAutomation(result.automation.copy(isEnabled = missing.isEmpty()))
        _genAIState.value = GenAIState.Idle
    }
}
