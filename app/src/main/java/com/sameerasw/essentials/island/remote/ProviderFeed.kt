package com.sameerasw.essentials.island.remote

import com.sameerasw.island.sdk.DecodedPayload
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

// A provider only talks to one host stub at a time, so other features read its payloads from here
object ProviderFeed {
    private val _payloads = MutableStateFlow<Map<String, DecodedPayload>>(emptyMap())
    val payloads: StateFlow<Map<String, DecodedPayload>> = _payloads

    private val _heldByIsland = MutableStateFlow<Set<String>>(emptySet())
    val heldByIsland: StateFlow<Set<String>> = _heldByIsland

    fun publish(packageName: String, payload: DecodedPayload) = _payloads.update { it + (packageName to payload) }

    fun hold(packageName: String) = _heldByIsland.update { it + packageName }

    fun release(packageName: String) {
        if (packageName !in _heldByIsland.value) return
        _payloads.update { it - packageName }
        _heldByIsland.update { it - packageName }
    }

    fun drop(packageName: String) {
        if (packageName in _heldByIsland.value) return
        _payloads.update { it - packageName }
    }
}
