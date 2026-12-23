/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Core Utilities
 * File: QsTileBackup.kt
 * Description: Reads, serializes and restores the app's own Quick Settings tiles, their positions and sizes.
 */

package com.sameerasw.essentials.utils

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresApi
import com.sameerasw.essentials.data.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

object QsTileBackup {
    const val SECTION = "qs_tiles"
    const val ADDED_SUFFIX = "_is_added"
    private const val POSITION = "position"
    private const val LARGE = "large"
    private const val UNKNOWN_POSITION = -1
    private const val LARGE_TILES_LOG =
        "dumpsys activity service com.android.systemui/.SystemUIService PanelsLog | grep 'Large tiles change: ' | tail -n 1"
    private const val SYSUI_SETTLE_MS = 1000L

    data class Placement(
        val position: Int = UNKNOWN_POSITION,
        val large: Boolean = false,
    )

    data class Tile(
        val component: ComponentName,
        val label: String,
        @DrawableRes val iconRes: Int,
    )

    fun readSystemTiles(context: Context): List<String> {
        var tiles =
            try {
                Settings.Secure.getString(context.contentResolver, "sysui_qs_tiles").orEmpty()
            } catch (e: Exception) {
                ""
            }
        if (tiles.isBlank() && ShellUtils.hasPermission(context)) {
            tiles = ShellUtils.runCommandWithOutput(context, "settings get secure sysui_qs_tiles", notifyOnError = false).orEmpty()
        }
        if (tiles == "null") return emptyList()
        return tiles.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun readLargeTiles(context: Context): Set<String>? {
        if (!ShellUtils.hasPermission(context)) return null
        return parseLargeTiles(ShellUtils.runCommandWithOutput(context, LARGE_TILES_LOG, notifyOnError = false).orEmpty())
    }

    fun parseLargeTiles(logLine: String): Set<String>? {
        val list = logLine.trim().substringAfter("Large tiles change: [", "")
        if (!list.endsWith("]")) return null
        return list
            .dropLast(1)
            .split(", ")
            .filter { it.isNotEmpty() }
            .map { tile ->
                val spec = tile.drop(2).dropLast(1)
                when {
                    !tile.endsWith(")") || spec.isEmpty() -> return null
                    tile.startsWith("P(") -> spec
                    tile.startsWith("C(") -> "custom($spec)"
                    else -> return null
                }
            }.toSet()
    }

    fun ownTilePositions(
        systemTiles: List<String>,
        packageName: String,
    ): Map<String, Int> =
        systemTiles
            .mapIndexedNotNull { index, spec ->
                val component = spec.removeSurrounding("custom(", ")")
                if (component == spec || component.substringBefore('/') != packageName) return@mapIndexedNotNull null
                val className = component.substringAfter('/')
                (if (className.startsWith('.')) packageName + className else className) to index
            }.toMap()

    fun tileSpec(
        className: String,
        packageName: String,
    ): String {
        val shortName = if (className.startsWith("$packageName.")) className.removePrefix(packageName) else className
        return "custom($packageName/$shortName)"
    }

    fun insertTiles(
        systemTiles: List<String>,
        tiles: Map<String, Placement>,
        packageName: String,
    ): List<String> {
        val result = systemTiles.toMutableList()
        val present = ownTilePositions(systemTiles, packageName).keys
        inOrder(tiles).filter { it !in present }.forEach { className ->
            val position = tiles.getValue(className).position
            val index = if (position in 0..result.size) position else result.size
            result.add(index, tileSpec(className, packageName))
        }
        return result
    }

    fun inOrder(tiles: Map<String, Placement>): List<String> =
        tiles.entries.sortedBy { (_, tile) -> if (tile.position < 0) Int.MAX_VALUE else tile.position }.map { it.key }

    fun exportSection(context: Context): Map<String, Map<String, Any>> {
        val systemTiles = readSystemTiles(context)
        val tiles =
            if (systemTiles.isNotEmpty()) {
                val large = ownTilePositions(readLargeTiles(context).orEmpty().toList(), context.packageName).keys
                ownTilePositions(systemTiles, context.packageName)
                    .mapValues { (className, position) -> Placement(position, className in large) }
            } else {
                context
                    .getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
                    .all
                    .filter { (key, value) -> key.endsWith(ADDED_SUFFIX) && value == true }
                    .keys
                    .associate { it.removeSuffix(ADDED_SUFFIX) to Placement() }
            }
        return toSection(tiles)
    }

    fun toSection(tiles: Map<String, Placement>): Map<String, Map<String, Any>> =
        tiles.mapValues { (_, tile) -> mapOf(POSITION to tile.position, LARGE to tile.large) }

    fun fromSection(section: Map<String, Map<String, Any>>): Map<String, Placement> =
        section.mapValues { (_, tile) ->
            Placement((tile[POSITION] as? Number)?.toInt() ?: UNKNOWN_POSITION, tile[LARGE] == true)
        }

    fun fromConfigs(configs: Map<String, Map<String, Map<String, Any>>>): Map<String, Placement> =
        configs[SECTION]?.let(::fromSection)
            ?: configs[SettingsRepository.PREFS_NAME]
                .orEmpty()
                .filter { (key, item) -> key.endsWith(ADDED_SUFFIX) && item["value"] == true }
                .keys
                .associate { it.removeSuffix(ADDED_SUFFIX) to Placement() }

    fun resolve(
        context: Context,
        className: String,
    ): Tile? =
        try {
            val component = ComponentName(context.packageName, className)
            val info = context.packageManager.getServiceInfo(component, 0)
            if (info.permission == android.Manifest.permission.BIND_QUICK_SETTINGS_TILE) {
                Tile(component, context.getString(info.labelRes), info.icon)
            } else {
                null
            }
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }

    suspend fun restoreWithShell(
        context: Context,
        tiles: Map<String, Placement>,
    ) = withContext(Dispatchers.IO + NonCancellable) {
        if (!ShellUtils.hasPermission(context)) return@withContext
        val current = readSystemTiles(context)
        if (current.isEmpty()) return@withContext
        val merged = insertTiles(current, tiles, context.packageName)
        if (merged != current) setSystemTiles(context, merged)
        restoreLargeTiles(context, tiles.filterValues { it.large }.keys)
    }

    private suspend fun setSystemTiles(
        context: Context,
        tiles: List<String>,
    ) {
        val value = ShellUtils.quoteArg(tiles.joinToString(","))
        ShellUtils.runCommandWithOutput(
            context,
            "if cmd statusbar help 2>&1 | grep -q set-tiles; then cmd statusbar set-tiles $value; " +
                "else settings put secure sysui_qs_tiles $value; fi",
            notifyOnError = false,
        )
        delay(SYSUI_SETTLE_MS)
    }

    private fun restoreLargeTiles(
        context: Context,
        classNames: Set<String>,
    ) {
        if (classNames.isEmpty()) return
        val present = ownTilePositions(readSystemTiles(context), context.packageName).keys
        val current = readLargeTiles(context) ?: return
        val merged = current + classNames.filter { it in present }.map { tileSpec(it, context.packageName) }
        if (merged == current) return
        ShellUtils.runCommandWithOutput(
            context,
            "cmd statusbar set-large-tiles ${ShellUtils.quoteArg(merged.joinToString(","))}",
            notifyOnError = false,
        )
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    suspend fun requestAdd(
        context: Context,
        tile: Tile,
    ): Int =
        suspendCancellableCoroutine { continuation ->
            context.getSystemService(StatusBarManager::class.java).requestAddTileService(
                tile.component,
                tile.label,
                Icon.createWithResource(context, tile.iconRes),
                context.mainExecutor,
            ) { result -> if (continuation.isActive) continuation.resume(result) }
        }
}
