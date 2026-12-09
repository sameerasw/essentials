package com.sameerasw.essentials.liveupdates

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import com.sameerasw.essentials.data.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

object LiveUpdatesEngine {
    private const val MIN_POST_GAP_MS = 750L
    private const val LIVE_PREFIX = "live_updates_"

    private val handler = Handler(Looper.getMainLooper())
    private var context: Context? = null
    private var settings: SettingsRepository? = null
    private var scope: CoroutineScope? = null
    private val running = LinkedHashMap<String, LiveUpdateSource>()
    private var order: List<String> = LiveUpdatesPlugins.defaultOrder
    private var collectJob: Job? = null
    private var visible = false
    private var posted: LiveUpdate? = null
    private var lastPostAt = 0L
    private val deferredRender = Runnable { render() }
    private val marquee = ChipMarquee(handler) { render() }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> handler.post { onSettingChanged(key) } }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            setVisible(
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> false
                    Intent.ACTION_USER_PRESENT -> true
                    else -> computeVisible()
                },
            )
        }
    }

    fun attach(service: Context) {
        if (context != null) return
        context = service
        val repo = SettingsRepository(service)
        settings = repo
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        repo.registerOnSharedPreferenceChangeListener(prefListener)
        service.registerReceiver(
            screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            },
        )
        LiveUpdatesNotifier.cancel(service)
        visible = computeVisible()
        order = LiveUpdatesPlugins.order(repo)
        sync()
    }

    fun detach() {
        val ctx = context ?: return
        handler.removeCallbacks(deferredRender)
        marquee.reset()
        running.values.forEach { it.stop() }
        running.clear()
        collectJob = null
        scope?.cancel()
        scope = null
        settings?.unregisterOnSharedPreferenceChangeListener(prefListener)
        try {
            ctx.unregisterReceiver(screenReceiver)
        } catch (_: Exception) {
        }
        LiveUpdatesNotifier.cancel(ctx)
        posted = null
        settings = null
        context = null
    }

    fun onAction(sourceId: String, action: String) {
        running[sourceId]?.onAction(action)
    }

    private fun computeVisible(): Boolean {
        val ctx = context ?: return false
        val interactive = ctx.getSystemService(PowerManager::class.java)?.isInteractive ?: false
        val locked = ctx.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked ?: true
        return interactive && !locked
    }

    private fun setVisible(value: Boolean) {
        if (value == visible) return
        visible = value
        running.values.forEach { it.onVisibilityChanged(value) }
        render()
    }

    private fun onSettingChanged(key: String?) {
        val repo = settings ?: return
        when {
            key == null -> {
                order = LiveUpdatesPlugins.order(repo)
                sync()
            }
            key == SettingsRepository.KEY_LIVE_UPDATES_ENABLED || key.startsWith(SettingsRepository.KEY_LIVE_UPDATES_PLUGIN_PREFIX) -> sync()
            key == SettingsRepository.KEY_LIVE_UPDATES_PRIORITY_ORDER -> {
                order = LiveUpdatesPlugins.order(repo)
                render()
            }
            key == SettingsRepository.KEY_LIVE_UPDATES_MARQUEE -> render()
            else -> running.values
                .filter { key.startsWith(LIVE_PREFIX + it.id) || key in it.settingKeys }
                .forEach { it.refresh() }
        }
    }

    private fun sync() {
        val ctx = context ?: return
        val repo = settings ?: return
        val active = repo.isLiveUpdatesEnabled() && LiveUpdatesNotifier.isSupported()
        val wanted = if (active) LiveUpdatesPlugins.all.map { it.id }.filter { LiveUpdatesPlugins.isEnabled(repo, it) }.toSet() else emptySet()
        val removed = running.keys - wanted
        val added = wanted - running.keys
        if (removed.isEmpty() && added.isEmpty()) {
            render()
            return
        }
        removed.forEach { running.remove(it)?.stop() }
        val sourceContext = LiveSourceContext(ctx, repo, handler, scope ?: return, isVisible = { visible })
        added.forEach { id ->
            val source = LiveUpdatesPlugins.entry(id)?.create?.invoke() ?: return@forEach
            running[id] = source
            source.start(sourceContext)
        }
        restartCollect()
        render()
    }

    private fun restartCollect() {
        collectJob?.cancel()
        collectJob = null
        val flows = running.values.map { it.update }
        if (flows.isEmpty()) return
        collectJob = scope?.launch { combine(flows) { it.toList() }.collect { render() } }
    }

    private fun render() {
        val ctx = context ?: return
        handler.removeCallbacks(deferredRender)
        val top = if (visible) order.firstNotNullOfOrNull { running[it]?.update?.value } else null
        if (top == null) {
            marquee.reset()
            if (posted != null) LiveUpdatesNotifier.cancel(ctx)
            posted = null
            return
        }
        val shown = if (settings?.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_MARQUEE, false) == true) {
            marquee.frame(top)
        } else {
            marquee.reset()
            top
        }
        if (shown == posted) {
            marquee.scheduleNext()
            return
        }
        val wait = lastPostAt + MIN_POST_GAP_MS - SystemClock.elapsedRealtime()
        if (wait > 0) {
            handler.postDelayed(deferredRender, wait)
            return
        }
        if (!LiveUpdatesNotifier.post(ctx, shown)) return
        posted = shown
        lastPostAt = SystemClock.elapsedRealtime()
        marquee.scheduleNext()
    }
}
