/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Models & Registries
 * File: UpdateInfo.kt
 * Description: Domain model and business logic entry for UpdateInfo.kt.
 */

package com.sameerasw.essentials.domain.model

import androidx.annotation.Keep
import com.google.gson.annotations.SerializedName
import com.sameerasw.essentials.utils.AppVersion

@Keep
data class UpdateInfo(
    @SerializedName("versionName") val versionName: String,
    @SerializedName("releaseNotes") val releaseNotes: String,
    @SerializedName("downloadUrl") val downloadUrl: String,
    @SerializedName("releaseUrl") val releaseUrl: String = "",
    @SerializedName("isUpdateAvailable") val isUpdateAvailable: Boolean = false,
    @SerializedName("sha256") val sha256: String? = null,
    @SerializedName("isFlavorSwitch") val isFlavorSwitch: Boolean = false,
) {
    val action: UpdateAction?
        get() = when {
            downloadUrl.isEmpty() -> null
            isUpdateAvailable -> UpdateAction.INSTALL
            isFlavorSwitch -> UpdateAction.CHANGE_FLAVOR
            else -> UpdateAction.REINSTALL
        }

    companion object {
        // Android can't install an older version, so anything older than the installed one falls back to its own release
        fun offer(latest: UpdateInfo?, currentVersion: String, isFlavorSwitch: Boolean, currentRelease: () -> UpdateInfo?): UpdateInfo? {
            if (!isFlavorSwitch && (latest == null || latest.isUpdateAvailable)) return latest
            val installable = latest?.takeIf { it.downloadUrl.isNotEmpty() && !AppVersion.isNewer(it.versionName, currentVersion) }
                ?: currentRelease()?.takeIf { it.downloadUrl.isNotEmpty() }
            return installable?.copy(isFlavorSwitch = isFlavorSwitch) ?: latest?.copy(isUpdateAvailable = false, downloadUrl = "")
        }
    }
}

enum class UpdateAction { INSTALL, CHANGE_FLAVOR, REINSTALL }
