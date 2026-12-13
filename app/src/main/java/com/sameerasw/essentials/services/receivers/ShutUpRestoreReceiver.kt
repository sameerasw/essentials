package com.sameerasw.essentials.services.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.services.handlers.AppFlowHandler
import com.sameerasw.essentials.utils.ShutUpRestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class ShutUpRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != ShutUpRestore.ACTION_RESTORE_NOW) return
        val appContext = context.applicationContext
        val packageName = intent.getStringExtra(ShutUpRestore.EXTRA_PACKAGE_NAME)
        val autoArchivePackage = intent.getStringExtra(ShutUpRestore.EXTRA_AUTO_ARCHIVE_PACKAGE)
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.Main).launch {
            try {
                val config = SettingsRepository(appContext).loadShutUpConfigs().find { it.packageName == packageName }
                ShutUpRestore.restore(appContext, config)
                if (autoArchivePackage != null) {
                    // Give a just re-enabled accessibility service time to register its receiver
                    delay(2000.milliseconds)
                    appContext.sendBroadcast(
                        Intent(AppFlowHandler.ACTION_AUTO_ARCHIVE)
                            .setPackage(appContext.packageName)
                            .putExtra(ShutUpRestore.EXTRA_PACKAGE_NAME, autoArchivePackage),
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
