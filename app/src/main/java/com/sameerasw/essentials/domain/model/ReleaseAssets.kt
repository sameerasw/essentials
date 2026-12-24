package com.sameerasw.essentials.domain.model

object ReleaseAssets {
    const val DEFAULT = "app-release.apk"
    const val FULL = "app-release-full.apk"
    private const val FULL_MARK = "-full"

    fun forFlavor(full: Boolean) = if (full) FULL else DEFAULT

    // Null rather than the other flavor's APK, which would add or remove the island in an update
    fun pick(names: List<String>, wanted: String): String? {
        names.firstOrNull { it == wanted }?.let { return it }
        val full = FULL_MARK in wanted
        return names.firstOrNull { it.endsWith(".apk") && (FULL_MARK in it) == full }
    }

    // Both flavors of a version would otherwise download to the same file
    fun downloadName(version: String, url: String): String =
        "Essentials_" + version.replace(Regex("[^a-zA-Z0-9]"), "_") + if (FULL_MARK in url.substringAfterLast('/')) "_full" else ""
}
