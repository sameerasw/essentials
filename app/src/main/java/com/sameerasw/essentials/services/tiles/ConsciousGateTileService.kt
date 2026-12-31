/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Background Services & Receivers
 * File: ConsciousGateTileService.kt
 * Description: Quick Settings tile that turns the conscious gate on and off.
 */

package com.sameerasw.essentials.services.tiles

import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.utils.PermissionUtils
import com.sameerasw.essentials.utils.ServiceUtils

class ConsciousGateTileService : BaseTileService() {
    override fun onTileClick() {
        SettingsRepository(this).putBoolean(SettingsRepository.KEY_CONSCIOUS_GATE_ENABLED, !isEnabled())
        ServiceUtils.startRequiredServices(this)
    }

    override fun getTileLabel(): String = getString(R.string.feat_conscious_gate_title)

    override fun getTileSubtitle(): String = getString(if (isEnabled()) R.string.label_enabled else R.string.label_disabled)

    override fun hasFeaturePermission(): Boolean =
        if (SettingsRepository(this).getBoolean(SettingsRepository.KEY_USE_USAGE_ACCESS)) {
            PermissionUtils.hasUsageStatsPermission(this)
        } else {
            PermissionUtils.isAccessibilityServiceEnabled(this)
        }

    override fun getTileIcon(): Icon = Icon.createWithResource(this, R.drawable.rounded_pause_24)

    override fun getTileState(): Int = if (isEnabled()) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE

    private fun isEnabled(): Boolean = SettingsRepository(this).getBoolean(SettingsRepository.KEY_CONSCIOUS_GATE_ENABLED)
}
