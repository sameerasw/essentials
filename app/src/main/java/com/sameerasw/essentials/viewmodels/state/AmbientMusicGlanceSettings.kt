/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: ViewModel State Holders
 * File: AmbientMusicGlanceSettings.kt
 * Description: Observable settings holder for the Ambient Music Glance feature.
 */

package com.sameerasw.essentials.viewmodels.state

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.sameerasw.essentials.data.repository.SettingsRepository

class AmbientMusicGlanceSettings(
    private val repository: () -> SettingsRepository,
) {
    val enabled = mutableStateOf(false)
    val dockedMode = mutableStateOf(false)
    val randomShapes = mutableStateOf(false)
    val albumArtMode = mutableStateOf("default")
    val clockSize = mutableIntStateOf(80)
    val clockWeight = mutableIntStateOf(400)
    val clockWidth = mutableIntStateOf(100)
    val clockRoundness = mutableIntStateOf(50)
    val forceFillWhileCharging = mutableStateOf(false)
    val respectNotifications = mutableStateOf(true)

    fun load() {
        val repo = repository()
        enabled.value = repo.getBoolean(SettingsRepository.KEY_AMBIENT_MUSIC_GLANCE_ENABLED, false)
        dockedMode.value = repo.getBoolean(SettingsRepository.KEY_AMBIENT_MUSIC_GLANCE_DOCKED_MODE, false)
        randomShapes.value = repo.getBoolean(SettingsRepository.KEY_AMBIENT_MUSIC_GLANCE_RANDOM_SHAPES, false)
        albumArtMode.value = repo.getAmbientMusicGlanceAlbumArtMode()
        clockSize.intValue = repo.getAmbientMusicGlanceClockSize()
        clockWeight.intValue = repo.getAmbientMusicGlanceClockWeight()
        clockWidth.intValue = repo.getAmbientMusicGlanceClockWidth()
        clockRoundness.intValue = repo.getAmbientMusicGlanceClockRoundness()
        forceFillWhileCharging.value = repo.isAmbientMusicGlanceForceFillWhileChargingEnabled()
        respectNotifications.value = repo.isAmbientMusicGlanceRespectNotificationsEnabled()
    }

    fun setEnabled(value: Boolean) {
        enabled.value = value
        repository().putBoolean(SettingsRepository.KEY_AMBIENT_MUSIC_GLANCE_ENABLED, value)
    }

    fun setDockedMode(value: Boolean) {
        dockedMode.value = value
        repository().putBoolean(SettingsRepository.KEY_AMBIENT_MUSIC_GLANCE_DOCKED_MODE, value)
    }

    fun setRandomShapes(value: Boolean) {
        randomShapes.value = value
        repository().putBoolean(SettingsRepository.KEY_AMBIENT_MUSIC_GLANCE_RANDOM_SHAPES, value)
    }

    fun setAlbumArtMode(value: String) {
        albumArtMode.value = value
        repository().setAmbientMusicGlanceAlbumArtMode(value)
    }

    fun setClockSize(value: Int) {
        clockSize.intValue = value
        repository().setAmbientMusicGlanceClockSize(value)
    }

    fun setClockWeight(value: Int) {
        clockWeight.intValue = value
        repository().setAmbientMusicGlanceClockWeight(value)
    }

    fun setClockWidth(value: Int) {
        clockWidth.intValue = value
        repository().setAmbientMusicGlanceClockWidth(value)
    }

    fun setClockRoundness(value: Int) {
        clockRoundness.intValue = value
        repository().setAmbientMusicGlanceClockRoundness(value)
    }

    fun setForceFillWhileCharging(value: Boolean) {
        forceFillWhileCharging.value = value
        repository().setAmbientMusicGlanceForceFillWhileChargingEnabled(value)
    }

    fun setRespectNotifications(value: Boolean) {
        respectNotifications.value = value
        repository().setAmbientMusicGlanceRespectNotificationsEnabled(value)
    }
}
