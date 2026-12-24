package com.sameerasw.essentials.island

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import com.sameerasw.essentials.BuildConfig
import com.sameerasw.essentials.MainActivity
import com.sameerasw.essentials.bridge.LocalBridge
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.services.NotificationListener
import com.sameerasw.essentials.services.tiles.DuoTileService
import com.sameerasw.essentials.services.tiles.IslandTileService
import com.sameerasw.island.IslandHost
import com.sameerasw.island.ui.state.AppAppearance
import com.sameerasw.island.ui.state.MarqueeSpeed
import com.sameerasw.island.ui.theme.SystemFontState
import com.sameerasw.island.utils.CarConnectionMonitor
import com.sameerasw.island.utils.HapticUtil
import com.sameerasw.island.utils.OwnAppForeground

object IslandSetup {
    private const val HAPTICS_PREFIX = "haptic"
    private lateinit var hapticsListener: SharedPreferences.OnSharedPreferenceChangeListener

    fun init(app: Application) {
        SettingsRepository(app).run { setFullFlavorChosen(isFullFlavorChosen()) }
        IslandHost.current = IslandHost(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            mainActivity = MainActivity::class.java,
            notificationListener = NotificationListener::class.java,
            islandTile = IslandTileService::class.java,
            duoTile = DuoTileService::class.java,
            preferencesName = SettingsRepository.PREFS_NAME,
            isEssentials = true,
            hasOverlay = BuildConfig.BUILT_IN_ISLAND,
            extras = EssentialsExtras(app),
        )
        LocalBridge.init(app)
        LiteHandover.run(app)
        OwnAppForeground.register(app)
        SystemFontState.init(app)
        MarqueeSpeed.init(app)
        AppAppearance.init(app)
        HapticUtil.initialize(app)
        CarConnectionMonitor.initialize(app)
        hapticsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key.startsWith(HAPTICS_PREFIX)) HapticUtil.initialize(app)
        }
        app.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(hapticsListener)
    }
}
