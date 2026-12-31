/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Background Services & Receivers
 * File: AppBootReceiver.kt
 * Description: Background service component for AppBootReceiver.kt.
 */

package com.sameerasw.essentials.services.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.utils.ServiceUtils
import com.sameerasw.essentials.utils.StatusBarInsetsUtils
import kotlinx.coroutines.CoroutineScope
import com.sameerasw.essentials.domain.controller.CaffeinateScreenTimeout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AppBootReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.d("AppBootReceiver", "Device rebooted, starting essential services")
            CaffeinateScreenTimeout.restore(context)
            ServiceUtils.startRequiredServices(context)
            if (SettingsRepository(context).isIslandHideStatusBarInsetsEnabled()) {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        StatusBarInsetsUtils.reapplyIfNeeded(context)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }
}
