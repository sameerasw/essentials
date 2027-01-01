/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Core Application Entrypoint
 * File: EssentialsApp.kt
 * Description: Main application entrypoint for EssentialsApp.kt.
 */

package com.sameerasw.essentials

import com.sameerasw.essentials.bridge.ExternalIsland
import com.sameerasw.essentials.ui.state.MarqueeSpeed
import com.sameerasw.essentials.ui.theme.UiDesignState
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.modes.ModesController
import com.sameerasw.essentials.domain.modes.ModesRepository
import com.sameerasw.essentials.services.DailyWallpaperPending
import com.sameerasw.essentials.services.receivers.DailyWallpaperScreenOffReceiver
import com.sameerasw.essentials.services.receivers.SecurityReceiver
import com.sameerasw.essentials.services.widgets.BatteriesWidgetReceiver
import com.sameerasw.essentials.utils.ShizukuUtils
import eu.darken.porter.bridge.PorterShizukuBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import io.sentry.android.core.SentryAndroid
import org.lsposed.hiddenapibypass.HiddenApiBypass

class EssentialsApp : Application() {
    companion object {
        lateinit var context: Context
            private set
    }

    private val securityReceiver = SecurityReceiver()
    private val dailyWallpaperReceiver = DailyWallpaperScreenOffReceiver()
    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            context.sendBroadcast(Intent(context, BatteriesWidgetReceiver::class.java).setAction(BatteriesWidgetReceiver.ACTION_POWER_STATE_CHANGED))
        }
    }

    override fun onCreate() {
        super.onCreate()
        com.sameerasw.essentials.utils.OwnAppForeground.register(this)
        com.sameerasw.essentials.data.repository.SettingsRepository(this).syncTorchRestriction()
        context = applicationContext
        UiDesignState.applyFirstRunDefaults(this)
        com.sameerasw.essentials.ui.theme.SystemFontState.init(this)
        MarqueeSpeed.init(this)
        com.sameerasw.essentials.ui.state.WhatsNewState.init(this)
        com.sameerasw.essentials.utils.HapticUtil.initialize(this)

        try {
            resources?.configuration
        } catch (e: Exception) {
        }

        try {
            HiddenApiBypass.addHiddenApiExemptions("")
        } catch (_: Throwable) {
        }

        ExternalIsland.init(this)
        com.sameerasw.essentials.island.IslandSetup.init(this)
        PorterShizukuBridge.start(CoroutineScope(SupervisorJob() + Dispatchers.Default))
        ShizukuUtils.initialize()
        com.sameerasw.essentials.utils.CarConnectionMonitor
            .initialize(this)
        com.sameerasw.essentials.utils.LogManager
            .init(this)

        // Init Automation
        com.sameerasw.essentials.domain.diy.DIYRepository
            .init(this)
        ModesRepository.init(this)
        com.sameerasw.essentials.services.automation.AutomationManager
            .init(this)
        CoroutineScope(Dispatchers.IO).launch {
            ModesController.startWatching(this@EssentialsApp)
            com.sameerasw.essentials.utils.network.WeakWifiKeeper
                .init(this@EssentialsApp)
            com.sameerasw.essentials.services.CalendarSyncManager
                .init(this@EssentialsApp)
        }
        CoroutineScope(Dispatchers.IO).launch { ModesController.sync(this@EssentialsApp) }
        CoroutineScope(Dispatchers.IO).launch {
            com.sameerasw.essentials.services.DeviceInfoSyncManager
                .init(this@EssentialsApp)
        }
        com.sameerasw.essentials.utils.ServiceUtils
            .startRequiredServices(this)

        com.sameerasw.essentials.appfunctions.AppFunctionAvailabilityManager
            .updateAvailability(this)

        Thread({ initSentry() }, "essentials-sentry-init").start()
        CoroutineScope(Dispatchers.IO).launch {
            if (com.sameerasw.essentials.utils.ShellUtils.isRootEnabled(this@EssentialsApp)) {
                com.sameerasw.essentials.utils.RootUtils
                    .isRootPermissionGranted()
            }
        }

        val intentFilter =
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }

        ContextCompat.registerReceiver(this, securityReceiver, intentFilter, ContextCompat.RECEIVER_EXPORTED)
        ContextCompat.registerReceiver(
            this,
            dailyWallpaperReceiver,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        CoroutineScope(Dispatchers.IO).launch {
            if (DailyWallpaperPending.get(SettingsRepository(this@EssentialsApp)) != null) {
                DailyWallpaperPending.scheduleFallback(this@EssentialsApp)
                DailyWallpaperPending.applyIfScreenOff(this@EssentialsApp, allowDownload = true)
            }
        }

        ContextCompat.registerReceiver(
            this,
            powerReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onTerminate() {
        super.onTerminate()
        unregisterReceiver(securityReceiver)
        unregisterReceiver(dailyWallpaperReceiver)
        unregisterReceiver(powerReceiver)
    }

    private fun initSentry() {
        val repository = SettingsRepository(this)
        val mode = repository.getString(SettingsRepository.KEY_SENTRY_REPORT_MODE, "auto")

        if (mode == "off") return

        SentryAndroid.init(this) { options ->
            options.dsn =
                "https://QZqCXF2RBsEL1ti5vV3cgKKp@s2978356.ap-sng-8.betterstackdata.com/2978356"
            options.isEnabled = true

            options.setBeforeSend { event, hint ->
                try {
                    val throwable = event.throwable
                    val threadName = event.threads?.firstOrNull()?.name ?: Thread.currentThread().name
                    val anrStack =
                        if (throwable == null) {
                            event.exceptions
                                ?.firstOrNull()
                                ?.stacktrace
                                ?.frames
                                ?.joinToString("\n") { "    at ${it.module ?: ""}.${it.function ?: ""}(${it.filename ?: ""}:${it.lineno ?: 0})" }
                        } else {
                            null
                        }
                    val message =
                        listOfNotNull(event.message?.formatted ?: event.exceptions?.firstOrNull()?.value, anrStack)
                            .joinToString("\n")
                    com.sameerasw.essentials.utils.LogManager.saveCrashReport(
                        context = this@EssentialsApp,
                        threadName = threadName,
                        throwable = throwable,
                        customMessage = message,
                    )
                } catch (e: Exception) {
                    android.util.Log.e("EssentialsApp", "Failed to save crash report locally in Sentry callback", e)
                }

                Handler(Looper.getMainLooper()).post {
                    Toast
                        .makeText(
                            this@EssentialsApp,
                            R.string.sentry_crash_toast,
                            Toast.LENGTH_LONG,
                        ).show()
                }
                event
            }
        }
    }
}
