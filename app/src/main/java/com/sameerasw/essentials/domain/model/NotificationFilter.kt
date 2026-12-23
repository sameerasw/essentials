package com.sameerasw.essentials.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class NotificationCategory(val id: String, val name: String)

// Categories follow their app unless they are listed in categories
data class NotificationFilter(
    val skipSelected: Boolean,
    val apps: Set<String>,
    val categories: Map<String, Map<String, Boolean>> = emptyMap(),
) {
    fun isSelected(packageName: String, categoryId: String?): Boolean =
        categoryId?.let { categories[packageName]?.get(it) } ?: (packageName in apps)

    fun allows(packageName: String, categoryId: String?): Boolean = isSelected(packageName, categoryId) != skipSelected
}

fun Map<String, Map<String, Boolean>>.withCategory(
    packageName: String,
    categoryId: String,
    selected: Boolean,
    appSelected: Boolean,
): Map<String, Map<String, Boolean>> {
    val current = this[packageName].orEmpty()
    val next = if (selected == appSelected) current - categoryId else current + (categoryId to selected)
    return if (next.isEmpty()) this - packageName else this + (packageName to next)
}
