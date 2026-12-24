package com.sameerasw.essentials.bridge

import com.sameerasw.essentials.BuildConfig
import com.sameerasw.essentials.data.repository.SettingsRepository

// Switches the island or Duo wherever it runs, here or in the Island app
enum class OverlaySwitch {
    ISLAND,
    DUO,
    ;

    fun isOn(settings: SettingsRepository): Boolean = isBuiltInOn(settings) || isExternalOn()

    fun set(settings: SettingsRepository, enabled: Boolean) {
        if (isOn(settings) == enabled) return
        val external = ExternalIsland.canSwitch(this)
        if (enabled) {
            if (external && !(BuildConfig.BUILT_IN_ISLAND && ExternalIsland.wasBuiltIn(this))) ExternalIsland.switch(this, true) else setBuiltIn(settings, true)
            return
        }
        if (external) ExternalIsland.rememberBuiltIn(this, !ExternalIsland.isOn(this))
        // Otherwise the built-in one would take over
        if (isBuiltInOn(settings)) setBuiltIn(settings, false)
        if (external) ExternalIsland.switch(this, false)
    }

    fun toggle(settings: SettingsRepository) = set(settings, !isOn(settings))

    private fun isExternalOn(): Boolean = ExternalIsland.canSwitch(this) && ExternalIsland.isOn(this)

    private fun isBuiltInOn(settings: SettingsRepository): Boolean = when (this) {
        ISLAND -> settings.isIslandEnabled()
        DUO -> settings.isDuoEnabled()
    }

    private fun setBuiltIn(settings: SettingsRepository, enabled: Boolean) {
        if (!BuildConfig.BUILT_IN_ISLAND) return
        when (this) {
            ISLAND -> settings.setIslandEnabled(enabled)
            DUO -> settings.setDuoEnabled(enabled)
        }
    }
}
