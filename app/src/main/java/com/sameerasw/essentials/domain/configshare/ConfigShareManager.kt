package com.sameerasw.essentials.domain.configshare

import com.sameerasw.essentials.BuildConfig
import com.sameerasw.essentials.domain.registry.FeatureRegistry
import android.content.Context
import android.os.Build
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.sameerasw.essentials.BuildConfig
import com.sameerasw.essentials.data.repository.SettingsRepository
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object ConfigShareManager {
    const val FORMAT = "essentials-config"
    const val SCHEMA = 1
    const val MAX_BYTES = 256 * 1024
    private const val MAX_KEYS = 600

    private val gson = Gson()

    fun fileName(descriptor: ConfigShareDescriptor): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date())
        val slug = descriptor.featureId.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_')
        return "${slug}_$stamp.essentials.json"
    }

    fun versionRelation(config: ParsedConfig): ConfigVersionRelation =
        when {
            config.appVersionCode < BuildConfig.VERSION_CODE -> ConfigVersionRelation.OLDER
            config.appVersionCode > BuildConfig.VERSION_CODE -> ConfigVersionRelation.NEWER
            else -> ConfigVersionRelation.SAME
        }

    fun export(
        context: Context,
        descriptor: ConfigShareDescriptor,
        selectedSections: Set<String>,
        includeDevice: Boolean = false,
    ): String {
        val prefs = context.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
        val data = linkedMapOf<String, Map<String, Any>>()
        val included = linkedSetOf<String>()
        prefs.all.toSortedMap().forEach { (key, value) ->
            val section = descriptor.sectionOf(key) ?: return@forEach
            if (section !in selectedSections || value == null) return@forEach
            val clean = sanitize(key, gson.toJsonTree(value), value) ?: return@forEach
            data[key] = mapOf("type" to (typeName(clean) ?: return@forEach), "value" to clean)
            included += section
        }
        val root =
            linkedMapOf<String, Any>(
                "format" to FORMAT,
                "schema" to SCHEMA,
                "feature" to descriptor.featureId,
                "appVersionName" to BuildConfig.VERSION_NAME,
                "appVersionCode" to BuildConfig.VERSION_CODE,
                "createdAt" to isoNow(),
                "sections" to descriptor.sections.map { it.id }.filter { it in included },
                "data" to data,
            )
        if (includeDevice) root["device"] = deviceDetails(context)
        return gson.newBuilder().setPrettyPrinting().create().toJson(root)
    }

    fun availableSections(
        context: Context,
        descriptor: ConfigShareDescriptor,
    ): Set<String> =
        context
            .getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .all.keys
            .mapNotNull { descriptor.sectionOf(it) }
            .toSet()

    fun readLimited(stream: InputStream): String? {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        stream.use { input ->
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
                if (out.size() > MAX_BYTES) return null
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }

    fun parse(
        context: Context,
        text: String,
    ): ConfigParseResult {
        val featureId =
            try {
                (JsonParser.parseString(text) as? JsonObject)?.optString("feature")
            } catch (e: Exception) {
                null
            } ?: return ConfigParseResult.Failure(ConfigParseError.INVALID)
        if (!BuildConfig.BUILT_IN_ISLAND && FeatureRegistry.isIslandPage(featureId)) return ConfigParseResult.Failure(ConfigParseError.INVALID)
        val descriptor =
            ConfigShareRegistry.descriptorFor(featureId)
                ?: return ConfigParseResult.Failure(ConfigParseError.NEWER_SCHEMA)
        return parse(context, descriptor, text)
    }

    fun parse(
        context: Context,
        descriptor: ConfigShareDescriptor,
        text: String?,
    ): ConfigParseResult {
        if (text == null) return ConfigParseResult.Failure(ConfigParseError.TOO_LARGE)
        val root =
            try {
                JsonParser.parseString(text) as? JsonObject
            } catch (e: Exception) {
                null
            } ?: return ConfigParseResult.Failure(ConfigParseError.INVALID)

        if (root.optString("format") != FORMAT) return ConfigParseResult.Failure(ConfigParseError.INVALID)
        val schema = root.optInt("schema") ?: return ConfigParseResult.Failure(ConfigParseError.INVALID)
        if (schema > SCHEMA) return ConfigParseResult.Failure(ConfigParseError.NEWER_SCHEMA)
        if (root.optString("feature") != descriptor.featureId) return ConfigParseResult.Failure(ConfigParseError.WRONG_FEATURE)
        val data = root.get("data") as? JsonObject ?: return ConfigParseResult.Failure(ConfigParseError.INVALID)
        if (data.size() > MAX_KEYS) return ConfigParseResult.Failure(ConfigParseError.TOO_LARGE)

        val prefs = context.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
        val local = prefs.all
        val bySection = linkedMapOf<String, MutableMap<String, Any>>()
        data.entrySet().forEach { (key, element) ->
            if (descriptor.prefixes.none { key.startsWith(it) }) return@forEach
            val section = descriptor.sectionOf(key) ?: return@forEach
            val obj = element as? JsonObject ?: return@forEach
            val value = obj.get("value") ?: return@forEach
            val clean = sanitize(key, value, local[key]) ?: return@forEach
            bySection.getOrPut(section) { linkedMapOf() }[key] = clean
        }
        if (bySection.isEmpty()) return ConfigParseResult.Failure(ConfigParseError.EMPTY)

        val ordered = linkedMapOf<String, Map<String, Any>>()
        descriptor.sections.forEach { s -> bySection[s.id]?.let { ordered[s.id] = it } }
        return ConfigParseResult.Success(
            ParsedConfig(
                featureId = descriptor.featureId,
                appVersionName = root.optString("appVersionName")?.take(32) ?: "?",
                appVersionCode = root.optInt("appVersionCode") ?: 0,
                createdAt = root.optString("createdAt")?.take(40) ?: "",
                deviceName =
                    (root.get("device") as? JsonObject)
                        ?.let { listOfNotNull(it.optString("brand"), it.optString("model")) }
                        ?.joinToString(" ")
                        ?.take(80)
                        ?.ifBlank { null },
                entriesBySection = ordered,
            ),
        )
    }

    fun apply(
        context: Context,
        config: ParsedConfig,
        selectedSections: Set<String>,
    ): Int {
        val editor = context.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE).edit()
        var count = 0
        config.entriesBySection.forEach { (section, entries) ->
            if (section !in selectedSections) return@forEach
            entries.forEach { (key, value) ->
                @Suppress("UNCHECKED_CAST")
                when (value) {
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Float -> editor.putFloat(key, value)
                    is String -> editor.putString(key, value)
                    is Set<*> -> editor.putStringSet(key, value as Set<String>)
                    else -> return@forEach
                }
                count++
            }
        }
        editor.apply()
        return count
    }

    private fun deviceDetails(context: Context): Map<String, String> =
        mapOf(
            "brand" to Build.MANUFACTURER.replaceFirstChar { it.titlecase(Locale.US) },
            "model" to Build.MODEL,
            "android" to Build.VERSION.RELEASE,
            "screen" to SettingsRepository(context).getDisplayProfileId(),
        )

    private fun sanitize(
        key: String,
        value: JsonElement,
        localValue: Any?,
    ): Any? {
        val clean = SharedSettingSchema.clean(key, value) ?: return null
        // Another feature can own the same key with a different type, so never change a stored type
        return clean.takeIf { localValue == null || typeName(localValue) == typeName(clean) }
    }

    private fun typeName(value: Any): String? =
        when (value) {
            is Boolean -> "Boolean"
            is Int -> "Int"
            is Long -> "Long"
            is Float -> "Float"
            is String -> "String"
            is Set<*> -> "StringSet"
            else -> null
        }

    private fun JsonObject.optInt(name: String): Int? =
        get(name)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asDouble?.toInt()

    private fun JsonObject.optString(name: String): String? =
        get(name)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

    private fun isoNow(): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date())
}
