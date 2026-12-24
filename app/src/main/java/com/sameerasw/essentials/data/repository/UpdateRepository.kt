/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Data & Repository Layer
 * File: UpdateRepository.kt
 * Description: Data repository and storage component for UpdateRepository.kt.
 */

package com.sameerasw.essentials.data.repository

import com.sameerasw.essentials.BuildConfig
import android.content.Context
import com.sameerasw.essentials.domain.model.ReleaseAssets
import com.sameerasw.essentials.domain.model.UpdateInfo
import com.sameerasw.essentials.utils.AppVersion
import com.sameerasw.essentials.utils.AutoUpdateManagerHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class UpdateRepository {
    suspend fun checkForUpdates(
        context: Context,
        isPreReleaseCheckEnabled: Boolean,
        currentVersion: String,
    ): UpdateInfo? =
        withContext(Dispatchers.IO) {
            val full = SettingsRepository(context).isFullFlavorChosen()
            val latest = latestOf(context, full, isPreReleaseCheckEnabled, currentVersion)
            if (full == BuildConfig.BUILT_IN_ISLAND) return@withContext latest
            // Android can't install an older version, so switching needs the same or a newer one
            val installable = latest?.takeIf { it.downloadUrl.isNotEmpty() && !AppVersion.isNewer(it.versionName, currentVersion) }
                ?: releaseOf(currentVersion, ReleaseAssets.forFlavor(full))?.takeIf { it.downloadUrl.isNotEmpty() }
            installable?.copy(isUpdateAvailable = true) ?: latest?.copy(isUpdateAvailable = false)
        }

    private suspend fun latestOf(
        context: Context,
        full: Boolean,
        isPreReleaseCheckEnabled: Boolean,
        currentVersion: String,
    ): UpdateInfo? =
        withContext(Dispatchers.IO) {
            if (full) {
                val fromWebsite = if (isPreReleaseCheckEnabled) null else fetchFromWebsite("full", currentVersion, inherit = true)
                return@withContext fromWebsite ?: checkForUpdatesFromGitHub(APP_REPO, isPreReleaseCheckEnabled, currentVersion, ReleaseAssets.FULL)
            }
            if (!isPreReleaseCheckEnabled) {
                try {
                    val autoUpdateHelper = AutoUpdateManagerHelper(context)
                    val updateFeatures =
                        autoUpdateHelper.checkForUpdate(UPDATE_JSON_URL)

                    if (updateFeatures != null && updateFeatures.latestversion.isNotEmpty()) {
                        val latestVersion = updateFeatures.latestversion
                        val hasUpdate = AppVersion.isNewer(currentVersion, latestVersion)
                        return@withContext UpdateInfo(
                            versionName = latestVersion,
                            releaseNotes = updateFeatures.changelog,
                            downloadUrl = updateFeatures.apk_url,
                            releaseUrl =
                                if (updateFeatures.changelog.startsWith(
                                        "http",
                                    )
                                ) {
                                    updateFeatures.changelog
                                } else {
                                    "https://github.com/sameerasw/essentials/releases"
                                },
                            isUpdateAvailable = hasUpdate,
                        )
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            checkForUpdatesFromGitHub(APP_REPO, isPreReleaseCheckEnabled, currentVersion)
        }

    suspend fun checkForWearUpdate(
        isPreReleaseCheckEnabled: Boolean,
        currentVersion: String,
    ): UpdateInfo? =
        withContext(Dispatchers.IO) {
            val fromWebsite = if (isPreReleaseCheckEnabled) null else fetchFromWebsite("wear", currentVersion)
            fromWebsite ?: checkForUpdatesFromGitHub(WEAR_REPO, isPreReleaseCheckEnabled, currentVersion)
        }

    private fun fetchFromWebsite(section: String, currentVersion: String, inherit: Boolean = false): UpdateInfo? =
        try {
            fetchText(UPDATE_JSON_URL)?.let { text ->
                val root = JSONObject(text)
                root.optJSONObject(section)?.let { entry ->
                    fun value(key: String) = entry.optString(key).ifEmpty { if (inherit) root.optString(key) else "" }
                    val latestVersion = value("latest_version")
                    val downloadUrl = entry.optString("apk_url")
                    if (latestVersion.isEmpty() || downloadUrl.isEmpty()) {
                        null
                    } else {
                        UpdateInfo(
                            versionName = latestVersion,
                            releaseNotes = value("changelog"),
                            downloadUrl = downloadUrl,
                            releaseUrl = value("changelog"),
                            isUpdateAvailable = AppVersion.isNewer(currentVersion, latestVersion),
                            sha256 = entry.optString("sha256").ifEmpty { null },
                        )
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }

    private fun fetchText(url: String): String? {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        return try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                null
            } else {
                connection.inputStream.bufferedReader().use { it.readText() }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun checkForUpdatesFromGitHub(
        repository: String,
        isPreReleaseCheckEnabled: Boolean,
        currentVersion: String,
        assetName: String = ReleaseAssets.DEFAULT,
    ): UpdateInfo? =
        try {
            val suffix = if (isPreReleaseCheckEnabled) "releases" else "releases/latest"
            fetchText("https://api.github.com/repos/$repository/$suffix")?.let { data ->
                val release =
                    if (isPreReleaseCheckEnabled) {
                        val releases = JSONArray(data)
                        (0 until releases.length())
                            .map { releases.getJSONObject(it) }
                            .filterNot { it.optBoolean("draft") }
                            .maxByOrNull { AppVersion.parse(it.optString("tag_name")) }
                    } else {
                        JSONObject(data)
                    }
                release?.let { toUpdateInfo(it, repository, currentVersion, assetName) }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }

    private fun releaseOf(version: String, assetName: String): UpdateInfo? =
        listOf("v$version", version).firstNotNullOfOrNull { tag ->
            try {
                fetchText("https://api.github.com/repos/$APP_REPO/releases/tags/$tag")
                    ?.let { toUpdateInfo(JSONObject(it), APP_REPO, version, assetName) }
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }

    private fun toUpdateInfo(
        release: JSONObject,
        repository: String,
        currentVersion: String,
        assetName: String,
    ): UpdateInfo {
        val latestVersion = release.optString("tag_name").removePrefix("v")
        val assetArray = release.optJSONArray("assets") ?: JSONArray()
        val assets = (0 until assetArray.length()).map { assetArray.getJSONObject(it) }
        val picked = ReleaseAssets.pick(assets.map { it.optString("name") }, assetName)
        val apk = picked?.let { name -> assets.firstOrNull { it.optString("name") == name } }

        return UpdateInfo(
            versionName = latestVersion,
            releaseNotes = release.optString("body"),
            downloadUrl = apk?.optString("browser_download_url").orEmpty(),
            releaseUrl = release.optString("html_url").ifEmpty { "https://github.com/$repository/releases" },
            isUpdateAvailable = AppVersion.isNewer(currentVersion, latestVersion) && (apk != null || assetName == ReleaseAssets.DEFAULT),
            sha256 = apk?.optString("digest")?.removePrefix("sha256:")?.takeIf { it.length == SHA256_LENGTH },
        )
    }

    private companion object {
        const val UPDATE_JSON_URL = "https://sameerasw.com/essentials-update.json"
        const val APP_REPO = "sameerasw/essentials"
        const val WEAR_REPO = "sameerasw/essentials-wear"
        const val TIMEOUT_MS = 15_000
        const val SHA256_LENGTH = 64
    }
}
