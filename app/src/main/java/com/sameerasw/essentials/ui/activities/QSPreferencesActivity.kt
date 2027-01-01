/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Application Activities
 * File: QSPreferencesActivity.kt
 * Description: Activity component for QSPreferencesActivity.kt.
 */

package com.sameerasw.essentials.ui.activities

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import com.sameerasw.essentials.FeatureSettingsActivity
import com.sameerasw.essentials.utils.DeviceLockUtils

class QSPreferencesActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val componentName =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_COMPONENT_NAME, ComponentName::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_COMPONENT_NAME)
            }

        Log.d("QSPreferences", "Received long-press for: ${componentName?.className}")

        if (componentName != null) {
            if (componentName.className == "com.sameerasw.essentials.services.tiles.LockdownTileService") {
                DeviceLockUtils.performLockdownTileAction(this, isLongPress = true)
                finish()
                return
            }
            // Special case for Sound Mode to open the system volume panel
            if (componentName.className == "com.sameerasw.essentials.services.tiles.SoundModeTileService") {
                val volumeIntent =
                    Intent("android.settings.panel.action.VOLUME").apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                startActivity(volumeIntent)
                finish()
                return
            }

            if (componentName.className == "com.sameerasw.essentials.services.tiles.NfcTileService") {
                val nfcIntent =
                    Intent(android.provider.Settings.ACTION_NFC_SETTINGS).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                try {
                    startActivity(nfcIntent)
                } catch (_: Exception) {
                    startActivity(
                        Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                finish()
                return
            }

            if (componentName.className == "com.sameerasw.essentials.services.tiles.FlashlightTileService") {
                val intent =
                    Intent(this, FlashlightIntensityActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                startActivity(intent)
                finish()
                return
            }

            if (componentName.className == "com.sameerasw.essentials.services.tiles.SmartPixelsTileService") {
                val intent =
                    Intent(this, SmartPixelsIntensityActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                startActivity(intent)
                finish()
                return
            }

            if (componentName.className == "com.sameerasw.essentials.services.tiles.EssentialsOnDisplayTileService") {
                val intent =
                    Intent(this, com.sameerasw.essentials.FeatureSettingsActivity::class.java).apply {
                        putExtra("feature", "Essentials On Display")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                startActivity(intent)
                finish()
                return
            }

            if (componentName.className == "com.sameerasw.essentials.services.tiles.PrivateDnsTileService") {
                val intent =
                    Intent(this, PrivateDnsSettingsActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                startActivity(intent)
                finish()
                return
            }

            if (componentName.className == com.sameerasw.essentials.services.tiles.DataSimTileService::class.java.name) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    openSystemSettings(Settings.ACTION_MANAGE_ALL_SIM_PROFILES_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS)
                } else {
                    openSystemSettings(Settings.ACTION_WIRELESS_SETTINGS)
                }
                finish()
                return
            }

            if (componentName.className == com.sameerasw.essentials.services.tiles.HapticsTileService::class.java.name) {
                openHapticsSettings()
                finish()
                return
            }

            if (componentName.className == "com.sameerasw.essentials.services.tiles.AdaptiveBrightnessTileService") {
                val displayIntent =
                    Intent(Settings.ACTION_DISPLAY_SETTINGS).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                startActivity(displayIntent)
                finish()
                return
            }

            if (componentName.className == "com.sameerasw.essentials.services.tiles.UsbDebuggingTileService") {
                val intent =
                    Intent(this, DebuggingSettingsActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                startActivity(intent)
                finish()
                return
            }

            if (componentName.className == "com.sameerasw.essentials.services.tiles.DefaultLauncherTileService") {
                startActivity(Intent(this, DefaultLauncherSettingsActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
                finish()
                return
            }

            if (componentName.className == "com.sameerasw.essentials.services.tiles.DeveloperOptionsTileService") {
                val devIntent =
                    Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                startActivity(devIntent)
                finish()
                return
            }

            if (componentName.className == "com.sameerasw.essentials.services.tiles.ChargeQuickTileService" ||
                componentName.className == "com.sameerasw.essentials.services.tiles.BatteryNotificationTileService"
            ) {
                val intent =
                    Intent(this, BatteryDetailsActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                startActivity(intent)
                finish()
                return
            }

            val feature =
                when (componentName.className) {
                    "com.sameerasw.essentials.services.tiles.CaffeinateTileService" -> "Caffeinate"
                    "com.sameerasw.essentials.services.tiles.NotificationLightingTileService" -> "Notification lighting"
                    "com.sameerasw.essentials.services.tiles.DynamicNightLightTileService" -> "Dynamic night light"
                    "com.sameerasw.essentials.services.tiles.AppLockTileService" -> "App lock"
                    "com.sameerasw.essentials.services.tiles.ConsciousGateTileService" -> "Conscious gate"
                    "com.sameerasw.essentials.services.tiles.ScreenLockedSecurityTileService" -> "Screen locked security"
                    "com.sameerasw.essentials.services.tiles.AppFreezingTileService" -> "Freeze"
                    "com.sameerasw.essentials.services.tiles.FlashlightPulseTileService" -> "Notification lighting"
                    "com.sameerasw.essentials.services.tiles.StayAwakeTileService" -> "Quick settings tiles"
                    "com.sameerasw.essentials.services.tiles.AdaptiveBrightnessTileService" -> "Quick settings tiles"
                    "com.sameerasw.essentials.services.tiles.RefreshRateTileService" -> "Screen refresh rate"
                    "com.sameerasw.essentials.services.tiles.MapsPowerSavingTileService" -> "Maps power saving mode"
                    "com.sameerasw.essentials.services.tiles.UsbDebuggingTileService" -> "Quick settings tiles"
                    "com.sameerasw.essentials.services.tiles.BatteryNotificationTileService" -> "Batteries"
                    "com.sameerasw.essentials.services.tiles.ChargeQuickTileService" -> "Batteries"
                    "com.sameerasw.essentials.services.tiles.AlwaysOnDisplayTileService" -> "Always on Display"
                    "com.sameerasw.essentials.services.tiles.LocationReachedTileService" -> "Location reached"
                    else -> null
                }

            Log.d("QSPreferences", "Mapping to feature: $feature")

            if (feature != null) {
                // Check if authentication is required
                if (feature == "App lock" || feature == "Screen locked security") {
                    val authIntent =
                        Intent(this, TileAuthActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra("target_feature", feature)
                            putExtra("auth_title", "$feature Settings")
                            putExtra("auth_subtitle", "Confirm identity to open settings")
                        }
                    startActivity(authIntent)
                } else {
                    val settingsIntent =
                        Intent(this, FeatureSettingsActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra("feature", feature)
                        }
                    startActivity(settingsIntent)
                }
            }
        }

        finish()
    }

    private fun openHapticsSettings() {
        val vibrationSettings =
            Intent(Intent.ACTION_MAIN).apply {
                setClassName("com.android.settings", "com.android.settings.Settings\$VibrationIntensitySettingsActivity")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }

        try {
            startActivity(vibrationSettings)
        } catch (_: ActivityNotFoundException) {
            openSystemSettings(Settings.ACTION_SOUND_SETTINGS)
        } catch (_: SecurityException) {
            openSystemSettings(Settings.ACTION_SOUND_SETTINGS)
        }
    }

    private fun openSystemSettings(vararg actions: String) {
        for (action in actions.toList() + Settings.ACTION_SETTINGS) {
            try {
                startActivity(
                    Intent(action).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                )
                return
            } catch (_: ActivityNotFoundException) {
            }
        }
    }
}
