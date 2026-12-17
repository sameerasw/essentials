/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Background Services & Receivers
 * File: ShutUpTileService.kt
 * Description: Quick Settings tile that toggles Shut-Up! settings without a target app.
 */

package com.sameerasw.essentials.services.tiles

import android.content.SharedPreferences
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.model.ShutUpAppConfig
import com.sameerasw.essentials.utils.PermissionUtils
import com.sameerasw.essentials.utils.ShutUpApply
import com.sameerasw.essentials.utils.ShutUpRestore
import kotlinx.coroutines.launch

class ShutUpTileService : BaseTileService() {
    private val settings by lazy { SettingsRepository(this) }

    private val prefsListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == SettingsRepository.KEY_SHUT_UP_ORIGINAL_SETTINGS) updateTile()
        }

    override val isSensitiveTile: Boolean = true

    override fun getTileLabel(): String = getString(R.string.feat_shut_up_title)

    override fun getTileSubtitle(): String = getString(if (isShutUpActive()) R.string.on else R.string.off)

    override fun hasFeaturePermission(): Boolean = PermissionUtils.canWriteSecureSettings(this)

    override fun getTileIcon(): Icon =
        Icon.createWithResource(this, if (isShutUpActive()) R.drawable.rounded_gpp_bad_24 else R.drawable.rounded_health_and_safety_24)

    override fun getTileState(): Int = if (isShutUpActive()) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE

    override fun onStartListening() {
        super.onStartListening()
        getSharedPreferences(SettingsRepository.PREFS_NAME, MODE_PRIVATE).registerOnSharedPreferenceChangeListener(prefsListener)
    }

    override fun onStopListening() {
        getSharedPreferences(SettingsRepository.PREFS_NAME, MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(prefsListener)
        super.onStopListening()
    }

    override fun onTileClick() {
        val config = tileConfig()
        val active = isShutUpActive()
        serviceScope.launch {
            if (active) {
                ShutUpRestore.restore(this@ShutUpTileService, config)
            } else {
                ShutUpApply.apply(this@ShutUpTileService, config, settings, notifyIfNeeded = false)
            }
            updateTile()
        }
    }

    private fun isShutUpActive(): Boolean = settings.getShutUpOriginalSettings().isNotEmpty()

    private fun tileConfig(): ShutUpAppConfig =
        settings.loadShutUpConfigs().firstOrNull { it.isTile } ?: ShutUpAppConfig(ShutUpAppConfig.TILE_PACKAGE)
}
