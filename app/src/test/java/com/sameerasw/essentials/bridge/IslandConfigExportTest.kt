package com.sameerasw.essentials.bridge

import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.island.bridge.api.IslandBridgeContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IslandConfigExportTest {
    @Test
    fun onlyIslandSettingsLeaveEssentials() {
        val exported = IslandConfigExport.entries(
            mapOf(
                SettingsRepository.KEY_ISLAND_ENABLED to true,
                "island_max_width@1080x2400" to 320f,
                SettingsRepository.KEY_GITHUB_ACCESS_TOKEN to "secret",
                SettingsRepository.KEY_SHIZUKU_AUTH_TOKEN to "secret",
                SettingsRepository.KEY_EXTERNAL_CONTROL_TOKEN to "secret",
                SettingsRepository.KEY_UNSPLASH_ACCESS_KEY to "secret",
            ),
        )
        assertEquals(setOf(SettingsRepository.KEY_ISLAND_ENABLED, "island_max_width@1080x2400"), exported.keys)
    }

    @Test
    fun entriesMatchTheBackupFormat() {
        val key = IslandBridgeContract.SHARED_SETTING_KEYS.first()
        assertEquals(
            mapOf(key to mapOf("type" to "Boolean", "value" to true)),
            IslandConfigExport.entries(mapOf(key to true)),
        )
    }

    @Test
    fun sharedKeysHoldNoSecrets() {
        assertTrue(IslandBridgeContract.SHARED_SETTING_KEYS.none { "token" in it || "api_key" in it || "access_key" in it })
    }
}
