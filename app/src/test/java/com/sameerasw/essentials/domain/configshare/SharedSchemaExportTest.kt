package com.sameerasw.essentials.domain.configshare

import com.google.gson.GsonBuilder
import com.sameerasw.essentials.domain.StatusBarIconRegistry
import com.sameerasw.essentials.domain.diy.ActionGsonAdapter
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

// Writes app/build/shared-settings.json, which the essentials-configs repo uses as schema/settings.json
class SharedSchemaExportTest {
    @Test
    fun export() {
        val specs = SharedSettingSchema.specs + StatusBarIconRegistry.ALL_ICONS.associate { it.preferencesKey to SharedSettingSpec.Bool }
        val features =
            listOf("Island", "Duo", "Statusbar icons").associateWith { id ->
                val descriptor = checkNotNull(ConfigShareRegistry.descriptorFor(id))
                specs
                    .filterKeys { key -> descriptor.prefixes.any { key.startsWith(it) } }
                    .toSortedMap()
                    .mapNotNull { (key, spec) -> descriptor.sectionOf(key)?.let { key to describe(spec) + ("section" to it) } }
                    .toMap()
            }
        features.forEach { (id, settings) -> assertTrue("No settings for $id", settings.isNotEmpty()) }

        val root =
            mapOf(
                "format" to ConfigShareManager.FORMAT,
                "schema" to ConfigShareManager.SCHEMA,
                "maxBytes" to ConfigShareManager.MAX_BYTES,
                "displaySuffix" to SharedSettingSchema.displaySuffix.pattern,
                "actions" to SharedActionPolicy.allowed.associate { it::class.simpleName to ActionGsonAdapter.toJson(it) }.toSortedMap(compareBy { it }),
                "features" to features,
            )
        File("build").mkdirs()
        File("build/shared-settings.json").writeText(GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(root) + "\n")
    }

    private fun describe(spec: SharedSettingSpec): Map<String, Any> =
        when (spec) {
            SharedSettingSpec.Bool -> mapOf("type" to "Boolean")
            SharedSettingSpec.GestureAction -> mapOf("type" to "String", "kind" to "action")
            is SharedSettingSpec.IntRange -> mapOf("type" to "Int", "min" to spec.min, "max" to spec.max)
            is SharedSettingSpec.LongRange -> mapOf("type" to "Long", "min" to spec.min, "max" to spec.max)
            is SharedSettingSpec.FloatRange -> mapOf("type" to "Float", "min" to spec.min, "max" to spec.max, "zeroIsAuto" to spec.zeroIsAuto)
            is SharedSettingSpec.Choice -> mapOf("type" to "String", "kind" to "choice", "options" to spec.options.sorted())
            is SharedSettingSpec.HexColor -> mapOf("type" to "String", "kind" to "color", "allowAuto" to spec.allowAuto)
            is SharedSettingSpec.CsvList -> mapOf("type" to "String", "kind" to "list", "options" to spec.options.sorted())
            is SharedSettingSpec.NameSet -> mapOf("type" to "StringSet", "options" to spec.options.sorted())
        }
}
