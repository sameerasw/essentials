package com.sameerasw.essentials.utils

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.sameerasw.essentials.data.repository.SettingsRepository
import kotlinx.coroutines.delay

object LauncherUtils {
    const val KEY_CYCLE_LAUNCHERS = "default_launcher_cycle_packages"

    private const val KEY_SHORTCUTS_ENABLED = "default_launcher_shortcuts_enabled"

    private fun homeIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)

    fun installedLaunchers(context: Context): List<String> =
        context.packageManager
            .queryIntentActivities(homeIntent(), PackageManager.MATCH_ALL)
            .filter { !it.activityInfo.name.contains("FallbackHome", ignoreCase = true) }
            .map { it.activityInfo.packageName }
            .filter { it != context.packageName && it != "android" && it != "com.android.settings" }
            .distinct()
            .sorted()

    fun currentLauncher(context: Context): String? =
        context.packageManager
            .resolveActivity(homeIntent(), PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo
            ?.packageName
            ?.takeIf { it != "android" && it != "com.android.settings" }

    fun label(context: Context, pkg: String): String =
        try {
            context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) {
            pkg
        }

    fun areShortcutsEnabled(context: Context): Boolean =
        SettingsRepository(context).getBoolean(KEY_SHORTCUTS_ENABLED, false)

    fun setShortcutsEnabled(
        context: Context,
        enabled: Boolean,
    ) {
        SettingsRepository(context).putBoolean(KEY_SHORTCUTS_ENABLED, enabled)
    }

    fun canSwitchDirectly(context: Context): Boolean = ShellUtils.isAvailable(context) && ShellUtils.hasPermission(context)

    suspend fun switchTo(
        context: Context,
        pkg: String,
    ) {
        ShellUtils.runCommand(context, "cmd role add-role-holder --user 0 android.app.role.HOME $pkg")
        delay(300)
        ShellUtils.runCommand(context, "input keyevent KEYCODE_HOME")
    }

    fun cycleLaunchers(context: Context): List<String> {
        val installed = installedLaunchers(context)
        val saved =
            SettingsRepository(context)
                .getString(KEY_CYCLE_LAUNCHERS, null)
                ?.split(",")
                ?.filter { it.isNotBlank() && it in installed }
        return if (saved.isNullOrEmpty()) installed else saved
    }

    fun saveCycleLaunchers(context: Context, packages: List<String>) {
        SettingsRepository(context).putString(KEY_CYCLE_LAUNCHERS, packages.joinToString(","))
    }
}
