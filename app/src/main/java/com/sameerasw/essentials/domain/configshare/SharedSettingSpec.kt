package com.sameerasw.essentials.domain.configshare

import com.google.gson.JsonArray
import com.google.gson.JsonElement

sealed interface SharedSettingSpec {
    fun clean(value: JsonElement): Any?

    data object Bool : SharedSettingSpec {
        override fun clean(value: JsonElement): Any? =
            value.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean
    }

    data class IntRange(val min: Int, val max: Int) : SharedSettingSpec {
        override fun clean(value: JsonElement): Any? = value.finiteNumber()?.coerceIn(min.toDouble(), max.toDouble())?.toInt()
    }

    data class LongRange(val min: Long, val max: Long) : SharedSettingSpec {
        override fun clean(value: JsonElement): Any? = value.finiteNumber()?.coerceIn(min.toDouble(), max.toDouble())?.toLong()
    }

    // zeroIsAuto keeps 0 as is, for settings where it means auto rather than a size
    data class FloatRange(val min: Float, val max: Float, val zeroIsAuto: Boolean = false) : SharedSettingSpec {
        override fun clean(value: JsonElement): Any? {
            val number = value.finiteNumber()?.toFloat() ?: return null
            return if (zeroIsAuto && number == 0f) 0f else number.coerceIn(min, max)
        }
    }

    data class Choice(val options: Set<String>) : SharedSettingSpec {
        override fun clean(value: JsonElement): Any? = value.text()?.takeIf { it in options }
    }

    data class HexColor(val allowAuto: Boolean = false) : SharedSettingSpec {
        override fun clean(value: JsonElement): Any? =
            value.text()?.takeIf { hexRegex.matches(it) || (allowAuto && it == "auto") }
    }

    data class CsvList(val options: Set<String>) : SharedSettingSpec {
        override fun clean(value: JsonElement): Any? =
            value.text()?.split(',')?.filter { it in options }?.distinct()?.joinToString(",")
    }

    data class NameSet(val options: Set<String>) : SharedSettingSpec {
        override fun clean(value: JsonElement): Any? =
            (value as? JsonArray)?.mapNotNull { it.text() }?.filter { it in options }?.toSet()
    }

    data object GestureAction : SharedSettingSpec {
        override fun clean(value: JsonElement): Any? = value.text()?.let(SharedActionPolicy::sanitize)
    }
}

private val hexRegex = Regex("^#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$")

private fun JsonElement.finiteNumber(): Double? =
    takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asDouble?.takeIf { it.isFinite() }

private fun JsonElement.text(): String? = takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString
