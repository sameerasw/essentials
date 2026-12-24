/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Background Services & Receivers
 * File: IslandTileService.kt
 * Description: Quick Settings tile service component for the Island feature.
 */

package com.sameerasw.essentials.services.tiles

import com.sameerasw.essentials.BuildConfig
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import androidx.annotation.RequiresApi
import com.sameerasw.essentials.R
import com.sameerasw.essentials.bridge.ExternalIsland
import com.sameerasw.essentials.bridge.OverlaySwitch
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.utils.PermissionUtils

@RequiresApi(Build.VERSION_CODES.N)
class IslandTileService : BaseTileService() {
    private val settings by lazy { SettingsRepository(this) }

    override fun getTileLabel(): String = getString(R.string.island_title)

    override fun getTileSubtitle(): String = getString(if (OverlaySwitch.ISLAND.isOn(settings)) R.string.on else R.string.off)

    override fun hasFeaturePermission(): Boolean =
        ExternalIsland.canSwitch(OverlaySwitch.ISLAND) || BuildConfig.BUILT_IN_ISLAND && PermissionUtils.isAccessibilityServiceEnabled(this) &&
            PermissionUtils.hasNotificationListenerPermission(this)

    override fun getTileIcon(): Icon = Icon.createWithResource(this, R.drawable.rounded_upcoming_24)

    override fun getTileState(): Int = if (OverlaySwitch.ISLAND.isOn(settings)) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE

    override fun onTileClick() {
        OverlaySwitch.ISLAND.toggle(settings)
    }
}
