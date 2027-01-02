package com.sameerasw.essentials.utils

import com.sameerasw.essentials.BuildConfig

data class AppVersion(
    val numbers: List<Int>,
    val preRelease: List<String>,
) : Comparable<AppVersion> {
    override fun compareTo(other: AppVersion): Int {
        for (index in 0 until maxOf(numbers.size, other.numbers.size)) {
            val result = numbers.getOrElse(index) { 0 }.compareTo(other.numbers.getOrElse(index) { 0 })
            if (result != 0) return result
        }
        if (preRelease.isEmpty() || other.preRelease.isEmpty()) {
            return other.preRelease.size.coerceAtMost(1) - preRelease.size.coerceAtMost(1)
        }
        for (index in 0 until minOf(preRelease.size, other.preRelease.size)) {
            val result = compareIdentifier(preRelease[index], other.preRelease[index])
            if (result != 0) return result
        }
        return preRelease.size.compareTo(other.preRelease.size)
    }

    private fun compareIdentifier(
        first: String,
        second: String,
    ): Int {
        val a = first.toIntOrNull()
        val b = second.toIntOrNull()
        return if (a != null && b != null) a.compareTo(b) else first.compareTo(second)
    }

    companion object {
        private val TAG_NUMBERS = Regex("\\d+(?:\\.\\d+)*")
        private val TAG_PRE_RELEASE =
            Regex("(?<![a-z])(alpha|beta|rc|preview|pre|dev|nightly)(?![a-z])[._-]?(\\d*)", RegexOption.IGNORE_CASE)

        val alwaysOfferDownload: Boolean
            get() = BuildConfig.DEBUG || parse(BuildConfig.VERSION_NAME).preRelease.isNotEmpty()

        fun parse(value: String): AppVersion {
            val parts = value.trim().removePrefix("v").split("-", limit = 2)
            return AppVersion(
                numbers = parts[0].split(".").map { it.toIntOrNull() ?: 0 },
                preRelease = parts.getOrNull(1)?.split(".").orEmpty(),
            )
        }

        fun parseTag(value: String): AppVersion {
            val numbers = TAG_NUMBERS.findAll(value).map { it.value }.toList()
            val core = numbers.firstOrNull { "." in it } ?: numbers.firstOrNull().orEmpty()
            val preRelease = TAG_PRE_RELEASE.find(value)?.destructured?.let { (name, number) ->
                listOf(name.lowercase(), number.ifEmpty { "0" })
            }
            return AppVersion(
                numbers = core.split(".").map { it.toIntOrNull() ?: 0 },
                preRelease = preRelease.orEmpty(),
            )
        }

        fun isNewerTag(
            installed: String,
            tag: String,
        ): Boolean = parseTag(tag) > parseTag(installed)

        fun isNewer(
            current: String,
            latest: String,
        ): Boolean = parse(latest) > parse(current)
    }
}
