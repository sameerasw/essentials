package com.sameerasw.essentials.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class QsTileBackupTest {
    private val release = "com.sameerasw.essentials"
    private val debug = "com.sameerasw.essentials.debug"
    private val nfc = "com.sameerasw.essentials.services.tiles.NfcTileService"
    private val duo = "com.sameerasw.essentials.services.tiles.DuoTileService"
    private val releaseNfc = "custom($release/.services.tiles.NfcTileService)"
    private val releaseDuo = "custom($release/.services.tiles.DuoTileService)"

    @Test
    fun onlyOwnPackageTilesAreRead() {
        val tiles = listOf("wifi", releaseNfc, "custom($debug/$duo)", "custom(com.other/.Tile)")
        assertEquals(mapOf(nfc to 1), QsTileBackup.ownTilePositions(tiles, release))
        assertEquals(mapOf(duo to 2), QsTileBackup.ownTilePositions(tiles, debug))
    }

    @Test
    fun removedTilesReturnToTheirPositions() {
        val original = listOf("wifi", releaseNfc, "bt", releaseDuo, "dnd")
        val positions = QsTileBackup.ownTilePositions(original, release).mapValues { QsTileBackup.Placement(it.value) }
        assertEquals(original, QsTileBackup.insertTiles(listOf("wifi", "bt", "dnd"), positions, release))
    }

    @Test
    fun existingTilesAreNotDuplicatedAndUnknownPositionsGoLast() {
        val tiles = mapOf(duo to QsTileBackup.Placement(), nfc to QsTileBackup.Placement(0))
        assertEquals(
            listOf("wifi", releaseNfc, releaseDuo),
            QsTileBackup.insertTiles(listOf("wifi", releaseNfc), tiles, release),
        )
        assertEquals(
            listOf("wifi", "custom($debug/$nfc)"),
            QsTileBackup.insertTiles(listOf("wifi"), mapOf(nfc to QsTileBackup.Placement(40)), debug),
        )
    }

    @Test
    fun sectionWinsOverLegacyAddedFlags() {
        val prefs =
            mapOf(
                "${nfc}_is_added" to mapOf<String, Any>("type" to "Boolean", "value" to true),
                "${duo}_is_added" to mapOf<String, Any>("type" to "Boolean", "value" to false),
            )
        assertEquals(mapOf(nfc to QsTileBackup.Placement()), QsTileBackup.fromConfigs(mapOf("essentials_prefs" to prefs)))
        assertEquals(
            mapOf(duo to QsTileBackup.Placement(3, large = true)),
            QsTileBackup.fromConfigs(
                mapOf("essentials_prefs" to prefs, "qs_tiles" to mapOf(duo to mapOf<String, Any>("position" to 3.0, "large" to true))),
            ),
        )
    }

    @Test
    fun largeTilesAreParsedFromTheSystemUiLog() {
        val line = "12-20 19:08:35.901 D LargeTilesSpecsChange: Large tiles change: [P(wifi), C($release/.services.tiles.NfcTileService)]"
        assertEquals(setOf("wifi", releaseNfc), QsTileBackup.parseLargeTiles(line))
        assertEquals(emptySet<String>(), QsTileBackup.parseLargeTiles("Large tiles change: []"))
    }

    @Test
    fun unreadableLargeTilesAreUnknownRatherThanEmpty() {
        assertEquals(null, QsTileBackup.parseLargeTiles(""))
        assertEquals(null, QsTileBackup.parseLargeTiles("Large tiles change: [P(wifi), C(com.exam"))
        assertEquals(null, QsTileBackup.parseLargeTiles("Large tiles change: [P(wifi), X(what)]"))
    }

    @Test
    fun sectionRoundTripKeepsPositionAndSize() {
        val tiles = mapOf(nfc to QsTileBackup.Placement(2, large = true), duo to QsTileBackup.Placement(5))
        assertEquals(tiles, QsTileBackup.fromSection(QsTileBackup.toSection(tiles)))
    }
}
