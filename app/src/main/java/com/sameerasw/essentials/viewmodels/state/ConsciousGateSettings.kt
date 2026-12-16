/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: ViewModel State Holders
 * File: ConsciousGateSettings.kt
 * Description: Observable settings holder for the Conscious Gate feature.
 */

package com.sameerasw.essentials.viewmodels.state

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.sameerasw.essentials.data.repository.SettingsRepository

class ConsciousGateSettings(
    private val repository: () -> SettingsRepository,
) {
    val enabled = mutableStateOf(false)
    val delaySeconds = mutableIntStateOf(5)
    val reappearMinutes = mutableIntStateOf(0)
    val feelEverySecond = mutableStateOf(false)
    val title = mutableStateOf("")
    val message = mutableStateOf("")

    fun load(context: Context) {
        val repo = repository()
        enabled.value = repo.getBoolean(SettingsRepository.KEY_CONSCIOUS_GATE_ENABLED)
        delaySeconds.intValue = repo.getConsciousGateDelaySeconds()
        reappearMinutes.intValue = repo.getConsciousGateReappearMinutes()
        feelEverySecond.value = repo.getConsciousGateFeelEverySecond()
        title.value = repo.getConsciousGateTitle(context)
        message.value = repo.getConsciousGateMessage(context)
    }

    fun setDelaySeconds(value: Int) {
        delaySeconds.intValue = value
        repository().setConsciousGateDelaySeconds(value)
    }

    fun setReappearMinutes(value: Int) {
        reappearMinutes.intValue = value
        repository().setConsciousGateReappearMinutes(value)
    }

    fun setFeelEverySecond(value: Boolean) {
        feelEverySecond.value = value
        repository().setConsciousGateFeelEverySecond(value)
    }

    fun setTitle(value: String) {
        title.value = value
        repository().setConsciousGateTitle(value)
    }

    fun setMessage(value: String) {
        message.value = value
        repository().setConsciousGateMessage(value)
    }
}
