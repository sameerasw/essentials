/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Data & Repository Layer
 * File: UpdateRepository.kt
 * Description: Data repository and storage component for UpdateRepository.kt.
 */

package com.sameerasw.essentials.data.repository

import android.content.Context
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
            val fromWebsite = if (isPreReleaseCheckEnabled) null else fetchWearFromWebsite(currentVersion)
            fromWebsite ?: checkForUpdatesFromGitHub(WEAR_REPO, isPreReleaseCheckEnabled, currentVersion)
        }

    private fun fetchWearFromWebsite(currentVersion: String): UpdateInfo? =
        try {
            fetchText(UPDATE_JSON_URL)?.let { text ->
                JSONObject(text).optJSONObject("wear")?.let { wear ->
                    val latestVersion = wear.optString("latest_version")
                    val downloadUrl = wear.optString("apk_url")
                    if (latestVersion.isEmpty() || downloadUrl.isEmpty()) {
                        null
                    } else {
                        UpdateInfo(
                            versionName = latestVersion,
                            releaseNotes = wear.optString("changelog"),
                            downloadUrl = downloadUrl,
                            releaseUrl = wear.optString("changelog"),
                            isUpdateAvailable = AppVersion.isNewer(currentVersion, latestVersion),
                            sha256 = wear.optString("sha256").ifEmpty { null },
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
                release?.let { toUpdateInfo(it, repository, currentVersion) }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }

    private fun toUpdateInfo(
        release: JSONObject,
        repository: String,
        currentVersion: String,
    ): UpdateInfo {
        val latestVersion = release.optString("tag_name").removePrefix("v")
        val assetArray = release.optJSONArray("assets") ?: JSONArray()
        val assets = (0 until assetArray.length()).map { assetArray.getJSONObject(it) }
        val apk =
            assets.firstOrNull { it.optString("name") == "app-release.apk" }
                ?: assets.firstOrNull { it.optString("name").endsWith(".apk") }

        return UpdateInfo(
            versionName = latestVersion,
            releaseNotes = release.optString("body"),
            downloadUrl = apk?.optString("browser_download_url").orEmpty(),
            releaseUrl = release.optString("html_url").ifEmpty { "https://github.com/$repository/releases" },
            isUpdateAvailable = AppVersion.isNewer(currentVersion, latestVersion),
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
