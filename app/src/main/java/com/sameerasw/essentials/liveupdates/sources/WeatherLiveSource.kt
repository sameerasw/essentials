package com.sameerasw.essentials.liveupdates.sources

import android.content.Intent
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.remote.OvercastLink
import com.sameerasw.essentials.island.remote.ProviderFeed
import com.sameerasw.essentials.island.remote.ProviderTrustStore
import com.sameerasw.essentials.liveupdates.LiveUpdate
import com.sameerasw.essentials.liveupdates.LiveUpdateProgress
import com.sameerasw.essentials.liveupdates.LiveUpdateSource
import com.sameerasw.essentials.liveupdates.LiveUpdatesNotifier
import com.sameerasw.essentials.liveupdates.LiveUpdatesPlugins
import com.sameerasw.essentials.liveupdates.ProviderTap
import com.sameerasw.island.sdk.IslandTone
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class WeatherLiveSource : LiveUpdateSource(LiveUpdatesPlugins.WEATHER) {
    override val settingKeys = setOf(SettingsRepository.KEY_ISLAND_PROVIDERS)

    private var tap: ProviderTap? = null
    private var feed: Job? = null

    override fun onStart() {
        feed = host?.scope?.launch {
            ProviderFeed.payloads.map { it[OvercastLink.PACKAGE] }.collect { render() }
        }
    }

    override fun onStop() {
        feed?.cancel()
        feed = null
        tap?.stop()
        tap = null
    }

    override fun refresh() {
        val h = host ?: return
        if (trusted()) {
            if (tap == null) tap = ProviderTap(context, settings, h.scope, OvercastLink.PACKAGE).also { it.start() }
        } else {
            tap?.stop()
            tap = null
        }
        render()
    }

    override fun onVisibilityChanged(visible: Boolean) = render()

    private fun trusted(): Boolean = ProviderTrustStore(settings).isVerified(context, OvercastLink.PACKAGE)

    private fun render() {
        if (host == null) return
        val decoded = ProviderFeed.payloads.value[OvercastLink.PACKAGE]
        val item = decoded?.payload?.items?.firstOrNull()
        val line = item?.line
        if (decoded == null || item == null || line == null || !trusted()) {
            publish(null)
            return
        }
        // Overcast puts the alert first on the line, and the location first otherwise
        val alert = line.tone == IslandTone.ALERT
        val iconCell = item.compact.firstOrNull { it.iconId != null }
        val icon = iconCell?.iconId?.let(decoded.assets::get)
        val rain = decoded.payload.briefCards.firstOrNull()
            ?.takeIf { it.trailingTone != IslandTone.ALERT }
            ?.trailingText?.removeSuffix("%")?.toIntOrNull()
        publish(
            LiveUpdate(
                sourceId = id,
                iconRes = R.drawable.rounded_partly_cloudy_day_24,
                title = if (alert) line.start else line.end,
                chipText = item.compact.firstNotNullOfOrNull { it.text },
                text = listOfNotNull(
                    (if (alert) line.end else line.start).takeIf { it.isNotBlank() },
                    rain?.let { "$SYMBOL_RAIN $it%" },
                ).joinToString(" · "),
                iconBitmap = icon,
                largeIcon = icon?.takeIf { iconCell?.tone == IslandTone.NONE },
                progress = rain?.let { LiveUpdateProgress(it.coerceIn(0, 100), 100) },
                contentIntent = context.packageManager.getLaunchIntentForPackage(OvercastLink.PACKAGE)?.let {
                    LiveUpdatesNotifier.activityIntent(context, REQUEST_CODE, Intent(it))
                },
            ),
        )
    }

    private companion object {
        const val REQUEST_CODE = 7700
        const val SYMBOL_RAIN = "☂︎"
    }
}
