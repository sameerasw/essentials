/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Application Activities
 * File: ShutUpShortcutActivity.kt
 * Description: Activity component for ShutUpShortcutActivity.kt.
 */

package com.sameerasw.essentials

import com.sameerasw.essentials.R
import com.sameerasw.essentials.utils.ShellUtils
import android.content.ContentResolver
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.lifecycle.lifecycleScope
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.model.ShutUpAppConfig
import com.sameerasw.essentials.ui.theme.EssentialsTheme
import com.sameerasw.essentials.utils.PermissionUtils
import com.sameerasw.essentials.utils.ShizukuUtils.toggleShizuku
import com.sameerasw.essentials.utils.ShutUpRestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

class ShutUpShortcutActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val packageName = intent.getStringExtra("package_name")
        val settingsRepository = SettingsRepository(this)
        val config = packageName?.let { requested -> settingsRepository.loadShutUpConfigs().find { it.packageName == requested } }
        if (packageName == null || config == null) {
            finish()
            return
        }

        setContent {
            val viewModel: com.sameerasw.essentials.viewmodels.MainViewModel =
                androidx.lifecycle.viewmodel.compose
                    .viewModel()
            val context = androidx.compose.ui.platform.LocalContext.current
            androidx.compose.runtime.LaunchedEffect(Unit) {
                viewModel.check(context)
            }
            val isPitchBlackThemeEnabled by viewModel.isPitchBlackThemeEnabled
            EssentialsTheme(pitchBlackTheme = isPitchBlackThemeEnabled) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingIndicator(modifier = Modifier.scale(5f))
                }
            }
        }

        lifecycleScope.launch {
            // Unfreeze first while Shizuku/Root is still  functional
            if (com.sameerasw.essentials.utils.FreezeManager.isAppFrozen(
                    this@ShutUpShortcutActivity,
                    packageName,
                )
            ) {
                com.sameerasw.essentials.utils.FreezeManager.unfreezeApp(
                    this@ShutUpShortcutActivity,
                    packageName,
                )
                delay(200.milliseconds) // Small extra delay for system to register unfreeze
            }

            if (config.isEnabled) {
                if (PermissionUtils.canWriteSecureSettings(this@ShutUpShortcutActivity)) {
                    applyShutUpSettings(config, settingsRepository)
                    withContext(Dispatchers.Main) {
                        Toast
                            .makeText(
                                this@ShutUpShortcutActivity,
                                getString(R.string.shut_up_toast_active),
                                Toast.LENGTH_SHORT,
                            ).show()
                    }
                }
            }

            // Delay to ensure system registers the settings changes
            delay(800.milliseconds)

            launchApp(packageName)
            finish()
        }
    }

    private suspend fun applyShutUpSettings(
        requestedConfig: ShutUpAppConfig,
        repository: SettingsRepository,
    ) {
        val hiddenDebugging = repository.getBoolean(SettingsRepository.KEY_HIDDEN_DEBUGGING_SUPPORT, false)
        val config =
            if (hiddenDebugging) {
                requestedConfig.copy(disableDevOptions = false, disableUsbDebugging = false)
            } else {
                requestedConfig
            }
        withContext(Dispatchers.IO) {
            val originalSettings = mutableMapOf<String, String>()

            if (config.disableDevOptions) {
                // Backup all relevant dev settings because disabling the main toggle might reset them
                val secureSettings =
                    listOf(
                        "anr_show_background",
                        "bugreport_in_power_menu",
                        "display_density_forced",
                        "mock_location",
                        "secure_overlay_settings",
                        "usb_audio_automatic_routing_disabled",
                    )
                val systemSettings = listOf("show_touches", "show_key_presses")
                val globalSettings =
                    listOf(
                        "adb_allowed_connection_time",
                        "adb_enabled",
                        "adb_wifi_enabled",
                        "always_finish_activities",
                        "animator_duration_scale",
                        "app_standby_enabled",
                        "cached_apps_freezer",
                        "default_install_location",
                        "development_settings_enabled",
                        "disable_window_blurs",
                        "enable_freeform_support",
                        "enable_non_resizable_multi_window",
                        "force_allow_on_external",
                        "force_desktop_mode_on_external_displays",
                        "force_resizable_activities",
                        "mobile_data_always_on",
                        "stay_on_while_plugged_in",
                        "usb_mass_storage_enabled",
                        "wait_for_debugger",
                        "wifi_display_certification_on",
                        "wifi_display_on",
                        "wifi_scan_always_enabled",
                        "window_animation_scale",
                    )

                secureSettings.forEach { key ->
                    safeReadSetting(contentResolver, SettingsTable.SECURE, key)
                        ?.let { originalSettings["secure:$key"] = it }
                }
                systemSettings.forEach { key ->
                    safeReadSetting(contentResolver, SettingsTable.SYSTEM, key)
                        ?.let { originalSettings["system:$key"] = it }
                }
                globalSettings.forEach { key ->
                    safeReadSetting(contentResolver, SettingsTable.GLOBAL, key)
                        ?.let { originalSettings["global:$key"] = it }
                }

                // Disable dev options
                ShellUtils.putGlobalSetting(this@ShutUpShortcutActivity, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, "0")
            }

            if (config.disableUsbDebugging || config.disableWirelessDebugging) {
                toggleShizuku(this@ShutUpShortcutActivity, false)
            }

            // Always explicitly disable USB debugging if requested, even if dev options were already disabled
            // as some apps check this specific setting directly.
            if (config.disableUsbDebugging) {
                val current =
                    safeReadSetting(
                        contentResolver,
                        SettingsTable.GLOBAL,
                        Settings.Global.ADB_ENABLED,
                    )
                        ?: "0"
                if (current == "1") {
                    if (!originalSettings.containsKey("global:${Settings.Global.ADB_ENABLED}")) {
                        originalSettings["global:${Settings.Global.ADB_ENABLED}"] = "1"
                    }
                    ShellUtils.putGlobalSetting(this@ShutUpShortcutActivity, Settings.Global.ADB_ENABLED, "0")
                }
            }

            if (config.disableWirelessDebugging) {
                val current =
                    safeReadSetting(contentResolver, SettingsTable.GLOBAL, "adb_wifi_enabled")
                        ?: "0"
                if (current == "1") {
                    if (!originalSettings.containsKey("global:adb_wifi_enabled")) {
                        originalSettings["global:adb_wifi_enabled"] = "1"
                    }
                    ShellUtils.putGlobalSetting(this@ShutUpShortcutActivity, "adb_wifi_enabled", "0")
                }
            }

            val targetKeyboard = repository.getShutUpKeyboard()
            if (config.restoreKeyboard && targetKeyboard.isNotBlank()) {
                val currentKeyboard =
                    safeReadSetting(contentResolver, SettingsTable.SECURE, Settings.Secure.DEFAULT_INPUT_METHOD)
                if (currentKeyboard != targetKeyboard) {
                    if (!currentKeyboard.isNullOrBlank()) {
                        originalSettings["secure:${Settings.Secure.DEFAULT_INPUT_METHOD}"] = currentKeyboard
                    }
                    Settings.Secure.putString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD, targetKeyboard)
                }
            }

            if (config.disableAccessibility) {
                val accessibilityKeys =
                    listOf(
                        "accessibility_button_target_component",
                        "accessibility_button_targets",
                        "accessibility_gesture_targets",
                        "accessibility_shortcut_target_service",
                        "accessibility_qs_targets",
                        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                    )

                val accessibilityWasEnabled =
                    safeReadSetting(contentResolver, SettingsTable.SECURE, Settings.Secure.ACCESSIBILITY_ENABLED) == "1"
                for (key in accessibilityKeys) {
                    val current =
                        safeReadSetting(
                            contentResolver,
                            SettingsTable.SECURE,
                            key,
                        )
                    if (!current.isNullOrEmpty()) {
                        originalSettings["secure:$key"] = current
                        Settings.Secure.putString(contentResolver, key, null)
                    }
                }
                if (accessibilityWasEnabled) {
                    originalSettings["secure:${Settings.Secure.ACCESSIBILITY_ENABLED}"] = "1"
                    Settings.Secure.putString(contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, "0")
                }
            }

            config.activeCustomSettings.forEach { setting ->
                val table =
                    when (setting.table) {
                        Action.SettingsTable.SYSTEM -> SettingsTable.SYSTEM
                        Action.SettingsTable.SECURE -> SettingsTable.SECURE
                        Action.SettingsTable.GLOBAL -> SettingsTable.GLOBAL
                    }
                val prefixedKey = "${table.name.lowercase()}:${setting.key}"
                val current = safeReadSetting(contentResolver, table, setting.key)
                when {
                    setting.valueOnRestore.isNotBlank() -> originalSettings[prefixedKey] = setting.valueOnRestore
                    current != null && !originalSettings.containsKey(prefixedKey) -> originalSettings[prefixedKey] = current
                }
                safeWriteSetting(contentResolver, table, setting.key, setting.valueOnLaunch)
            }

            if (originalSettings.isNotEmpty()) {
                // Unrestored values from an earlier launch are the real originals
                repository.saveShutUpOriginalSettings(originalSettings + repository.getShutUpOriginalSettings())
            }

            // The service that normally restores may be the one just switched off
            if ("secure:${Settings.Secure.ACCESSIBILITY_ENABLED}" in repository.getShutUpOriginalSettings()) {
                ShutUpRestore.showNotification(
                    this@ShutUpShortcutActivity,
                    config.packageName,
                    config.packageName.takeIf { config.autoArchive },
                )
            }
        }
    }

    private enum class SettingsTable { SYSTEM, SECURE, GLOBAL }

    // Android 12+ throws SecurityException reading @hide settings that aren't
    // @Readable (e.g. show_key_presses). WRITE_SECURE_SETTINGS doesn't cover reads.
    private fun safeReadSetting(
        resolver: ContentResolver,
        table: SettingsTable,
        key: String,
    ): String? =
        try {
            when (table) {
                SettingsTable.SYSTEM -> Settings.System.getString(resolver, key)
                SettingsTable.SECURE -> Settings.Secure.getString(resolver, key)
                SettingsTable.GLOBAL -> Settings.Global.getString(resolver, key)
            }
        } catch (e: SecurityException) {
            Log.w("ShutUpShortcut", "Skipping unreadable setting $table:$key", e)
            null
        }

    private fun safeWriteSetting(
        resolver: ContentResolver,
        table: SettingsTable,
        key: String,
        value: String,
    ) {
        try {
            when (table) {
                SettingsTable.SYSTEM -> Settings.System.putString(resolver, key, value)
                SettingsTable.SECURE -> Settings.Secure.putString(resolver, key, value)
                SettingsTable.GLOBAL -> Settings.Global.putString(resolver, key, value)
            }
        } catch (e: Exception) {
            Log.w("ShutUpShortcut", "Failed to write custom setting $table:$key", e)
        }
    }

    private fun launchApp(packageName: String) {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } else {
            Toast.makeText(this, getString(R.string.shut_up_could_not_launch, packageName), Toast.LENGTH_SHORT).show()
        }
    }
}
