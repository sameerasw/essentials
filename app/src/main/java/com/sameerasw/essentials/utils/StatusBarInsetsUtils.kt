package com.sameerasw.essentials.utils

import android.content.Context
import android.provider.Settings
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository

object StatusBarInsetsUtils {
    private const val HIDDEN_MARGIN = 100
    private const val SHOWN_MARGIN = -1
    private const val KEY_LAST_APPLIED_BOOT_COUNT = "island_hide_status_bar_insets_boot_count"

    private fun bootCount(context: Context): Int =
        runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        }.getOrDefault(-1)

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)

    fun apply(
        context: Context,
        hidden: Boolean,
    ) {
        val margin = if (hidden) HIDDEN_MARGIN else SHOWN_MARGIN
        // The density bump forces SystemUI to relayout so the inset applies without a rotation
        val command =
            "o=\$(wm density); " +
                "b=\$(echo \"\$o\" | grep Override | grep -o '[0-9]*'); " +
                "p=\$(echo \"\$o\" | grep Physical | grep -o '[0-9]*'); " +
                "d=\${b:-\$p}; " +
                "cmd statusbar status-bar-insets bottom-margin -r 0 -m $margin; " +
                "wm density \$((d+5)); " +
                "if [ -n \"\$b\" ]; then wm density \$b; else wm density reset; fi"
        ShellUtils.runCommand(context, command, context.getString(R.string.island_hide_status_bar_title))
        if (hidden) {
            if (ShellUtils.hasPermission(context)) {
                val count = bootCount(context)
                if (count >= 0) {
                    prefs(context).edit().putInt(KEY_LAST_APPLIED_BOOT_COUNT, count).apply()
                }
            }
        } else {
            prefs(context).edit().remove(KEY_LAST_APPLIED_BOOT_COUNT).apply()
        }
    }

    fun reapplyIfNeeded(context: Context) {
        val appContext = context.applicationContext ?: context
        if (!SettingsRepository(appContext).isIslandHideStatusBarInsetsEnabled()) return
        if (!ShellUtils.hasPermission(appContext)) return
        val currentBoot = bootCount(appContext)
        val lastApplied = prefs(appContext).getInt(KEY_LAST_APPLIED_BOOT_COUNT, -1)
        if (currentBoot >= 0 && lastApplied == currentBoot) return
        apply(appContext, true)
    }
}
