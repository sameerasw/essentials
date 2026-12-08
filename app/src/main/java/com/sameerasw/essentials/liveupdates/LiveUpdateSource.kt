package com.sameerasw.essentials.liveupdates

import android.content.Context
import android.os.Handler
import com.sameerasw.essentials.data.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class LiveSourceContext(
    val context: Context,
    val settings: SettingsRepository,
    val handler: Handler,
    val scope: CoroutineScope,
    val isVisible: () -> Boolean,
)

abstract class LiveUpdateSource(val id: String) {
    private val _update = MutableStateFlow<LiveUpdate?>(null)
    val update: StateFlow<LiveUpdate?> = _update.asStateFlow()

    open val settingKeys: Set<String> get() = emptySet()

    protected var host: LiveSourceContext? = null
        private set

    protected val context: Context get() = host!!.context
    protected val settings: SettingsRepository get() = host!!.settings

    fun start(context: LiveSourceContext) {
        host = context
        onStart()
        refresh()
    }

    fun stop() {
        onStop()
        host = null
        _update.value = null
    }

    protected open fun onStart() {}
    protected open fun onStop() {}
    open fun refresh() {}
    open fun onVisibilityChanged(visible: Boolean) = refresh()
    open fun onAction(action: String) {}

    protected fun publish(update: LiveUpdate?) {
        if (host == null) return
        _update.value = update
    }
}
