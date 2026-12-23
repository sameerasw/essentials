package com.sameerasw.essentials.data.repository

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.sameerasw.essentials.domain.model.NotificationCategory

// Android only tells most listeners about a category once it is used, so they are remembered as they show up
object NotificationCategoryStore {
    private const val PREFS_NAME = "notification_categories"
    private const val MAX_PER_APP = 60

    private val gson = Gson()
    private val type = object : TypeToken<LinkedHashMap<String, String>>() {}.type
    private val cache = HashMap<String, LinkedHashMap<String, String>>()

    @Synchronized
    fun remember(context: Context, packageName: String, category: NotificationCategory, rename: Boolean) {
        val known = read(context, packageName)
        val name = known[category.id]
        if (name == category.name || (name != null && !rename)) return
        known[category.id] = category.name
        while (known.size > MAX_PER_APP) known.remove(known.keys.first())
        prefs(context).edit().putString(packageName, gson.toJson(known)).apply()
    }

    @Synchronized
    fun of(context: Context, packageName: String): List<NotificationCategory> =
        read(context, packageName).map { NotificationCategory(it.key, it.value) }

    private fun read(context: Context, packageName: String) = cache.getOrPut(packageName) {
        prefs(context).getString(packageName, null)
            ?.let { runCatching { gson.fromJson<LinkedHashMap<String, String>>(it, type) }.getOrNull() }
            ?: LinkedHashMap()
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
