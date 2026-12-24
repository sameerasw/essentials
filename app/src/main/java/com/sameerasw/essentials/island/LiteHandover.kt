package com.sameerasw.essentials.island

import android.content.Context
import android.provider.Settings
import androidx.core.content.edit
import com.sameerasw.essentials.BuildConfig
import com.sameerasw.essentials.bridge.ExternalIsland
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.utils.ShellUtils
import com.sameerasw.essentials.utils.StatusBarManager
import java.util.concurrent.Executors

// Brings back what the built-in island had hidden, after switching to the version without it
object LiteHandover {
    private const val PREFS_NAME = "lite_handover"
    private const val KEY_DONE = "done"
    private val worker by lazy { Executors.newSingleThreadExecutor() }

    // Runs again once Shizuku or root is ready, since restoring may need it
    fun run(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val done = prefs.getBoolean(KEY_DONE, false)
        if (BuildConfig.BUILT_IN_ISLAND) {
            if (done) prefs.edit { remove(KEY_DONE) }
            return
        }
        if (!done) worker.execute { if (restore(app)) prefs.edit { putBoolean(KEY_DONE, true) } }
    }

    private fun restore(app: Context): Boolean {
        val settings = SettingsRepository(app)
        val shell = ShellUtils.isAvailable(app) && ShellUtils.hasPermission(app)
        val blockedHeadsUp = settings.isIslandSuppressSystemHeadsUpEnabled() && !ExternalIsland.headsUpSuppressed
        if (blockedHeadsUp) settings.applyHeadsUpSuppression(false)
        val headsUpBack = !blockedHeadsUp || Settings.Global.getInt(app.contentResolver, "heads_up_notifications_enabled", 1) == 1
        val hidIcons = settings.getIslandHideIcons().isNotEmpty() ||
            settings.getBoolean(SettingsRepository.KEY_ISLAND_DYNAMIC_HIDE_STATUS_BAR, false)
        if (hidIcons && shell) StatusBarManager.reassertFlags(app)
        return headsUpBack && (!hidIcons || shell)
    }
}
