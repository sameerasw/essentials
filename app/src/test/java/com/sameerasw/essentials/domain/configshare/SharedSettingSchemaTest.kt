package com.sameerasw.essentials.domain.configshare

import com.google.gson.JsonParser
import com.sameerasw.essentials.data.repository.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedSettingSchemaTest {
    private val notShared =
        setOf(
            "duo_enabled",
            "duo_known_display_profiles",
            "island_enabled",
            "island_expanded_dark_notice_dismissed",
            "island_calendar_hidden_events",
            "island_calendar_icons",
            "island_devices_battery_order",
            "island_media_excluded_apps",
            "island_timers_selected_apps",
            "island_live_updates_filter_apps",
            "island_live_updates_selected_apps",
            "island_notif_filter_apps_list",
            "island_notif_filter_mode",
            "island_notif_filter_categories",
            "island_notif_expand_apps_list",
            "island_notif_skip_chat_picture_apps_list",
            "link_shortener_default_package",
            "island_providers",
            "island_providers_hidden",
            "island_providers_launcher_only",
            "island_providers_hide_locked",
            "island_providers_chip",
            "island_providers_attachments_blocked",
            "island_providers_on_update",
            "island_launcher_mode_",
            "island_rotation_mode_",
            "island_lock_mode_",
            "island_chip_",
            "island_brief_only_",
            "island_brief_recent_apps",
            "island_brief_card_shapes",
            "island_brief_carousel_last_hidden",
            "island_provider_card_shapes_",
            "island_devices_alerts_muted",
            "island_devices_alerts_known",
            "island_devices_alerts_new",
            "island_apps_expanded",
            "island_apps_seen",
            "island_bubble_",
        )

    private fun clean(
        key: String,
        json: String,
    ) = SharedSettingSchema.clean(key, JsonParser.parseString(json))

    @Test
    fun everySettingIsSharedOrExcluded() {
        val keys =
            SettingsRepository::class.java.declaredFields
                .filter { it.name.startsWith("KEY_ISLAND_") || it.name.startsWith("KEY_DUO_") }
                .map {
                    it.isAccessible = true
                    it.get(null) as String
                }
        assertTrue(keys.isNotEmpty())
        val unlisted = keys.filter { SharedSettingSchema.specOf(it) == null && it !in notShared }
        assertTrue("Add to SharedSettingSchema or notShared: $unlisted", unlisted.isEmpty())
        val leaked = notShared.filter { SharedSettingSchema.specOf(it) != null }
        assertTrue("Should not be shared: $leaked", leaked.isEmpty())
    }

    @Test
    fun clampsNumbers() {
        assertEquals(2f, clean("island_camera_size", "1000000"))
        assertEquals(2f, clean("island_camera_size@1080x2400@portrait", "1e300"))
        assertEquals(0f, clean("island_peek_width", "0"))
        assertEquals(150f, clean("island_peek_width", "5"))
        assertEquals(6, clean("island_max_items", "99"))
        assertEquals(60_000L, clean("island_timeout_ms", "999999"))
    }

    @Test
    fun rejectsWrongTypes() {
        assertNull(clean("island_show_media", "\"true\""))
        assertNull(clean("island_camera_size", "true"))
        assertNull(clean("island_time_format", "\"nope\""))
        assertNull(clean("island_glow_color", "\"red\""))
        assertNull(clean("selected_network_types", "\"NETWORK_5G\""))
    }

    @Test
    fun rejectsUnknownKeys() {
        listOf("island_made_up", "island_camera_size@evil", "hide_clock@1080x2400", "icon_x", "app_lock_enabled")
            .forEach { assertNull(clean(it, "true")) }
    }

    @Test
    fun dropsPackageNamesAndUnknownNames() {
        assertEquals("media,time", clean("island_priority_order", "\"media,provider:com.example,time\""))
        assertEquals(setOf("NETWORK_5G"), clean("selected_network_types", "[\"NETWORK_5G\",\"BOGUS\"]"))
    }
}
