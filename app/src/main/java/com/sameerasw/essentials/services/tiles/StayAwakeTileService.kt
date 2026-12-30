/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Background Services & Receivers
 * File: StayAwakeTileService.kt
 * Description: Background service component for StayAwakeTileService.kt.
 */

package com.sameerasw.essentials.services.tiles

import android.graphics.drawable.Icon
import android.provider.Settings
import android.service.quicksettings.Tile
import com.sameerasw.essentials.R

class StayAwakeTileService : BaseTileService() {
    override fun onTileClick() {
        val isActive = getTileState() == Tile.STATE_ACTIVE
        val newValue = if (isActive) 0 else 7 // 7 = AC (1) | USB (2) | Wireless (4)

        putGlobalInt(Settings.Global.STAY_ON_WHILE_PLUGGED_IN, newValue)
        updateTile()
    }

    override fun getTileLabel(): String = getString(R.string.tile_stay_awake)

    override fun getTileSubtitle(): String =
        if (getTileState() == Tile.STATE_ACTIVE) {
            getString(R.string.tile_active)
        } else {
            getString(R.string.tile_inactive)
        }

    override fun hasFeaturePermission(): Boolean =
        com.sameerasw.essentials.utils.PermissionUtils
            .canWriteSecureSettings(this)

    override fun getTileState(): Int {
        val stayAwakeValue = getGlobalInt(Settings.Global.STAY_ON_WHILE_PLUGGED_IN, 0)
        return if (stayAwakeValue > 0) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
    }

    override fun getTileIcon(): Icon = Icon.createWithResource(this, R.drawable.rounded_av_timer_24)
}
