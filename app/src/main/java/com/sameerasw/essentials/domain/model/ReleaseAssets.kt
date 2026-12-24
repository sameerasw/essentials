package com.sameerasw.essentials.domain.model

object ReleaseAssets {
    const val DEFAULT = "app-release.apk"
    private const val LITE_MARK = "-lite"

    // Null rather than the other flavor's APK, which would add or remove the island in an update
    fun pick(names: List<String>, wanted: String): String? {
        names.firstOrNull { it == wanted }?.let { return it }
        val lite = LITE_MARK in wanted
        return names.firstOrNull { it.endsWith(".apk") && (LITE_MARK in it) == lite }
    }
}
