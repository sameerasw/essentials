package com.sameerasw.essentials.bridge

import com.sameerasw.island.bridge.api.IslandBridgeContract

object IslandConfigExport {
    fun entries(values: Map<String, *>): Map<String, Map<String, Any>> =
        values.filterKeys(IslandBridgeContract::isIslandSetting).mapNotNull { (key, value) ->
            if (value == null) return@mapNotNull null
            val type = when (value) {
                is Boolean -> "Boolean"
                is Int -> "Int"
                is Long -> "Long"
                is Float -> "Float"
                is String -> "String"
                is Set<*> -> "StringSet"
                else -> return@mapNotNull null
            }
            key to mapOf("type" to type, "value" to value)
        }.toMap()
}
