package com.sameerasw.essentials.ui

import com.sameerasw.essentials.BuildConfig
import com.sameerasw.essentials.domain.deeplink.DeepLinkTarget
import com.sameerasw.essentials.domain.deeplink.DeepLinks
import com.sameerasw.essentials.ui.features.display.IslandSettingLinks
import com.sameerasw.island.ui.features.display.ISLAND_NOTIFICATIONS_FEATURE_ID
import com.sameerasw.island.ui.features.display.ISLAND_PLACEMENT_FEATURE_ID
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class IslandSettingLinksTest {
    @Test
    fun oldKeysLeadToRowsAndSheets() {
        assertEquals(emptyList<String>(), IslandSettingLinks.path("Island", null))
        assertEquals(listOf("time"), IslandSettingLinks.path("Island", "island_show_time_battery"))
        assertEquals(listOf("sound_mode"), IslandSettingLinks.path("Island", "island_show_sound_mode"))
        assertEquals(listOf("sound_mode", "lock_mode"), IslandSettingLinks.path("Island", "island_visibility_sound_mode_lock"))
        assertEquals(listOf("time", "time_leading_zero"), IslandSettingLinks.path("Island", "island_time_options_island_time_leading_zero_title"))
        assertEquals(listOf("max_width"), IslandSettingLinks.path(ISLAND_PLACEMENT_FEATURE_ID, "island_max_width"))
        assertEquals(listOf("tap_action"), IslandSettingLinks.path("Duo", "duo_tap_action"))
    }

    @Test
    fun copiedLinksLeadBack() {
        assumeTrue(BuildConfig.BUILT_IN_ISLAND)
        listOf(
            "Island" to listOf("plugins", "time", "time_leading_zero"),
            ISLAND_PLACEMENT_FEATURE_ID to listOf("placement", "max_width"),
            ISLAND_NOTIFICATIONS_FEATURE_ID to listOf("notifications", "otp_enabled"),
            "Duo" to listOf("duo", "shadow"),
        ).forEach { (featureId, path) ->
            val segments = IslandSettingLinks.url(path).removePrefix("https://").split('/')
            val target = DeepLinks.parseSegments(segments) as DeepLinkTarget.Feature
            assertEquals(featureId, target.featureId)
            assertEquals(path.drop(1), IslandSettingLinks.path(target.featureId, target.settingKey))
        }
    }
}
