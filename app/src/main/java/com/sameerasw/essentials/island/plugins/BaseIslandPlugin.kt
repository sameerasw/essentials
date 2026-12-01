package com.sameerasw.essentials.island.plugins

import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.IslandPlugin
import com.sameerasw.essentials.island.model.IslandPluginContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

abstract class BaseIslandPlugin : IslandPlugin {
    private val _items = MutableStateFlow<List<IslandItem>>(emptyList())
    override val items: StateFlow<List<IslandItem>> = _items.asStateFlow()

    protected var ctx: IslandPluginContext? = null
        private set

    private lateinit var lastCtx: IslandPluginContext

    protected val context get() = (ctx ?: lastCtx).service
    protected val settings get() = (ctx ?: lastCtx).settings

    final override fun start(context: IslandPluginContext) {
        lastCtx = context
        ctx = context
        onStart()
        refresh()
    }

    final override fun stop() {
        onStop()
        ctx = null
        _items.value = emptyList()
    }

    protected open fun onStart() {}
    protected open fun onStop() {}

    protected fun publish(items: List<IslandItem>) {
        if (ctx == null) return
        _items.value = items
    }

    protected fun publish(item: IslandItem?) = publish(listOfNotNull(item))
}
