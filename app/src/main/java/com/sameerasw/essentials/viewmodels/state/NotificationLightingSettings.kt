/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: ViewModel State Holders
 * File: NotificationLightingSettings.kt
 * Description: Observable appearance settings holder for notification lighting.
 */

package com.sameerasw.essentials.viewmodels.state

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.model.NotificationLightingColorMode
import com.sameerasw.essentials.domain.model.NotificationLightingSide
import com.sameerasw.essentials.domain.model.NotificationLightingStyle
import com.sameerasw.essentials.domain.model.NotificationLightingSweepPosition

class NotificationLightingSettings(
    private val repository: () -> SettingsRepository,
) {
    val style = mutableStateOf(NotificationLightingStyle.STROKE)
    val colorMode = mutableStateOf(NotificationLightingColorMode.SYSTEM)
    val customColor = mutableIntStateOf(0xFF6200EE.toInt())
    val pulseCount = mutableStateOf(1f)
    val pulseDuration = mutableStateOf(3000f)
    val indicatorX = mutableStateOf(50f)
    val indicatorY = mutableStateOf(2f)
    val indicatorScale = mutableStateOf(1.0f)
    val glowSides = mutableStateOf(setOf(NotificationLightingSide.LEFT, NotificationLightingSide.RIGHT))
    val sweepPosition = mutableStateOf(NotificationLightingSweepPosition.CENTER)
    val sweepThickness = mutableFloatStateOf(8f)
    val sweepRandomShapes = mutableStateOf(false)
    val systemMode = mutableIntStateOf(0)
    val sweepSelectedShapes = mutableStateOf<Set<String>>(emptySet())

    fun load() {
        val repo = repository()
        style.value = repo.getNotificationLightingStyle()
        colorMode.value = repo.getNotificationLightingColorMode()
        customColor.intValue = repo.getInt(SettingsRepository.KEY_EDGE_LIGHTING_CUSTOM_COLOR, 0xFF6200EE.toInt())
        pulseCount.value = repo.getFloat(SettingsRepository.KEY_EDGE_LIGHTING_PULSE_COUNT, 1f)
        pulseDuration.value = repo.getFloat(SettingsRepository.KEY_EDGE_LIGHTING_PULSE_DURATION, 3000f)
        indicatorX.value = repo.getFloat(SettingsRepository.KEY_EDGE_LIGHTING_INDICATOR_X, 50f)
        indicatorY.value = repo.getFloat(SettingsRepository.KEY_EDGE_LIGHTING_INDICATOR_Y, 2f)
        indicatorScale.value = repo.getFloat(SettingsRepository.KEY_EDGE_LIGHTING_INDICATOR_SCALE, 1.0f)
        glowSides.value = repo.getNotificationLightingGlowSides()
        sweepPosition.value = repo.getNotificationLightingSweepPosition()
        sweepThickness.floatValue = repo.getFloat(SettingsRepository.KEY_EDGE_LIGHTING_SWEEP_THICKNESS, 8f)
        sweepRandomShapes.value = repo.getBoolean(SettingsRepository.KEY_EDGE_LIGHTING_SWEEP_RANDOM_SHAPES, true)
        systemMode.intValue = repo.getNotificationLightingSystemMode()
        sweepSelectedShapes.value = repo.getEdgeLightingSweepSelectedShapes()
    }

    fun setColorMode(value: NotificationLightingColorMode) {
        colorMode.value = value
        repository().putString(SettingsRepository.KEY_EDGE_LIGHTING_COLOR_MODE, value.name)
    }

    fun setCustomColor(value: Int) {
        customColor.intValue = value
        repository().putInt(SettingsRepository.KEY_EDGE_LIGHTING_CUSTOM_COLOR, value)
    }

    fun setSystemMode(value: Int) {
        systemMode.intValue = value
        repository().saveNotificationLightingSystemMode(value)
    }

    fun setPulseCount(value: Float) {
        pulseCount.value = value
        repository().putFloat(SettingsRepository.KEY_EDGE_LIGHTING_PULSE_COUNT, value)
    }

    fun setPulseDuration(value: Float) {
        pulseDuration.value = value
        repository().putFloat(SettingsRepository.KEY_EDGE_LIGHTING_PULSE_DURATION, value)
    }

    fun setGlowSides(value: Set<NotificationLightingSide>) {
        glowSides.value = value
        repository().saveNotificationLightingGlowSides(value)
    }

    fun setIndicatorX(value: Float) {
        indicatorX.value = value
        repository().putFloat(SettingsRepository.KEY_EDGE_LIGHTING_INDICATOR_X, value)
    }

    fun setIndicatorY(value: Float) {
        indicatorY.value = value
        repository().putFloat(SettingsRepository.KEY_EDGE_LIGHTING_INDICATOR_Y, value)
    }

    fun setIndicatorScale(value: Float) {
        indicatorScale.value = value
        repository().putFloat(SettingsRepository.KEY_EDGE_LIGHTING_INDICATOR_SCALE, value)
    }

    fun setSweepPosition(value: NotificationLightingSweepPosition) {
        sweepPosition.value = value
        repository().saveNotificationLightingSweepPosition(value)
    }

    fun setSweepThickness(value: Float) {
        sweepThickness.floatValue = value
        repository().putFloat(SettingsRepository.KEY_EDGE_LIGHTING_SWEEP_THICKNESS, value)
    }

    fun setSweepRandomShapes(value: Boolean) {
        sweepRandomShapes.value = value
        repository().putBoolean(SettingsRepository.KEY_EDGE_LIGHTING_SWEEP_RANDOM_SHAPES, value)
    }

    fun setSweepSelectedShapes(value: Set<String>) {
        sweepSelectedShapes.value = value
        repository().saveEdgeLightingSweepSelectedShapes(value)
    }
}
