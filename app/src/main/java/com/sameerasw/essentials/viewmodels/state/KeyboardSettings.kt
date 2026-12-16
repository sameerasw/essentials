/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: ViewModel State Holders
 * File: KeyboardSettings.kt
 * Description: Observable settings holder for the Essentials keyboard customization.
 */

package com.sameerasw.essentials.viewmodels.state

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.sameerasw.essentials.data.repository.SettingsRepository

class KeyboardSettings(
    private val repository: () -> SettingsRepository,
) {
    val height = mutableFloatStateOf(54f)
    val bottomPadding = mutableFloatStateOf(0f)
    val roundness = mutableFloatStateOf(24f)
    val hapticsEnabled = mutableStateOf(true)
    val functionsBottom = mutableStateOf(false)
    val functionsPadding = mutableFloatStateOf(0f)
    val hapticStrength = mutableFloatStateOf(0.5f)
    val shape = mutableIntStateOf(0)
    val alwaysDark = mutableStateOf(false)
    val pitchBlack = mutableStateOf(false)
    val clipboardEnabled = mutableStateOf(true)
    val longPressSymbols = mutableStateOf(false)
    val accentedCharacters = mutableStateOf(false)

    fun load() {
        val repo = repository()
        height.floatValue = repo.getFloat(SettingsRepository.KEY_KEYBOARD_HEIGHT, 54f)
        bottomPadding.floatValue = repo.getFloat(SettingsRepository.KEY_KEYBOARD_BOTTOM_PADDING, 0f)
        roundness.floatValue = repo.getFloat(SettingsRepository.KEY_KEYBOARD_ROUNDNESS, 24f)
        hapticsEnabled.value = repo.getBoolean(SettingsRepository.KEY_KEYBOARD_HAPTICS_ENABLED, true)
        functionsBottom.value = repo.getBoolean(SettingsRepository.KEY_KEYBOARD_FUNCTIONS_BOTTOM, false)
        functionsPadding.floatValue = repo.getFloat(SettingsRepository.KEY_KEYBOARD_FUNCTIONS_PADDING, 0f)
        hapticStrength.floatValue = repo.getFloat(SettingsRepository.KEY_KEYBOARD_HAPTIC_STRENGTH, 0.5f)
        shape.intValue = repo.getInt(SettingsRepository.KEY_KEYBOARD_SHAPE, 0)
        alwaysDark.value = repo.getBoolean(SettingsRepository.KEY_KEYBOARD_ALWAYS_DARK, false)
        pitchBlack.value = repo.getBoolean(SettingsRepository.KEY_KEYBOARD_PITCH_BLACK, false)
        clipboardEnabled.value = repo.getBoolean(SettingsRepository.KEY_KEYBOARD_CLIPBOARD_ENABLED, true)
        longPressSymbols.value = repo.getBoolean(SettingsRepository.KEY_KEYBOARD_LONG_PRESS_SYMBOLS, false)
        accentedCharacters.value = repo.getBoolean(SettingsRepository.KEY_KEYBOARD_ACCENTED_CHARACTERS, false)
    }

    fun setHeight(value: Float) {
        height.floatValue = value
        repository().putFloat(SettingsRepository.KEY_KEYBOARD_HEIGHT, value)
    }

    fun setBottomPadding(value: Float) {
        bottomPadding.floatValue = value
        repository().putFloat(SettingsRepository.KEY_KEYBOARD_BOTTOM_PADDING, value)
    }

    fun setRoundness(value: Float) {
        roundness.floatValue = value
        repository().putFloat(SettingsRepository.KEY_KEYBOARD_ROUNDNESS, value)
    }

    fun setHapticsEnabled(value: Boolean) {
        hapticsEnabled.value = value
        repository().putBoolean(SettingsRepository.KEY_KEYBOARD_HAPTICS_ENABLED, value)
    }

    fun setFunctionsBottom(value: Boolean) {
        functionsBottom.value = value
        repository().putBoolean(SettingsRepository.KEY_KEYBOARD_FUNCTIONS_BOTTOM, value)
    }

    fun setFunctionsPadding(value: Float) {
        functionsPadding.floatValue = value
        repository().putFloat(SettingsRepository.KEY_KEYBOARD_FUNCTIONS_PADDING, value)
    }

    fun setHapticStrength(value: Float) {
        hapticStrength.floatValue = value
        repository().putFloat(SettingsRepository.KEY_KEYBOARD_HAPTIC_STRENGTH, value)
    }

    fun setShape(value: Int) {
        shape.intValue = value
        repository().putInt(SettingsRepository.KEY_KEYBOARD_SHAPE, value)
    }

    fun setAlwaysDark(value: Boolean) {
        alwaysDark.value = value
        repository().putBoolean(SettingsRepository.KEY_KEYBOARD_ALWAYS_DARK, value)
    }

    fun setPitchBlack(value: Boolean) {
        pitchBlack.value = value
        repository().putBoolean(SettingsRepository.KEY_KEYBOARD_PITCH_BLACK, value)
    }

    fun setClipboardEnabled(value: Boolean) {
        clipboardEnabled.value = value
        repository().putBoolean(SettingsRepository.KEY_KEYBOARD_CLIPBOARD_ENABLED, value)
    }

    fun setLongPressSymbols(value: Boolean) {
        longPressSymbols.value = value
        repository().putBoolean(SettingsRepository.KEY_KEYBOARD_LONG_PRESS_SYMBOLS, value)
    }

    fun setAccentedCharacters(value: Boolean) {
        accentedCharacters.value = value
        repository().putBoolean(SettingsRepository.KEY_KEYBOARD_ACCENTED_CHARACTERS, value)
    }

    companion object {
        val KEYS: Set<String> =
            setOf(
                SettingsRepository.KEY_KEYBOARD_HEIGHT,
                SettingsRepository.KEY_KEYBOARD_BOTTOM_PADDING,
                SettingsRepository.KEY_KEYBOARD_ROUNDNESS,
                SettingsRepository.KEY_KEYBOARD_HAPTICS_ENABLED,
                SettingsRepository.KEY_KEYBOARD_FUNCTIONS_BOTTOM,
                SettingsRepository.KEY_KEYBOARD_FUNCTIONS_PADDING,
                SettingsRepository.KEY_KEYBOARD_HAPTIC_STRENGTH,
                SettingsRepository.KEY_KEYBOARD_SHAPE,
                SettingsRepository.KEY_KEYBOARD_ALWAYS_DARK,
                SettingsRepository.KEY_KEYBOARD_PITCH_BLACK,
                SettingsRepository.KEY_KEYBOARD_CLIPBOARD_ENABLED,
                SettingsRepository.KEY_KEYBOARD_LONG_PRESS_SYMBOLS,
                SettingsRepository.KEY_KEYBOARD_ACCENTED_CHARACTERS,
            )
    }
}
