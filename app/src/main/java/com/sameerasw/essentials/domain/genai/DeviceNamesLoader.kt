/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Models & Registries
 * File: DeviceNamesLoader.kt
 * Description: Collects the names the AI builder can match against.
 */

package com.sameerasw.essentials.domain.genai

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.view.inputmethod.InputMethodManager
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.controller.ZenModeController
import com.sameerasw.essentials.utils.BluetoothPairedDevicesUtil

object DeviceNamesLoader {
    fun load(context: Context): DeviceNames =
        DeviceNames(
            apps = apps(context),
            bluetooth = BluetoothPairedDevicesUtil.getPairedDevices(context).map { Named(it.address, it.name) },
            freezeTags = SettingsRepository(context).getFreezeTags().map { Named(it.id, it.name) },
            keyboards = keyboards(context),
            modes = modes(),
        )

    // Disabled components are included so that frozen apps can still be named
    private fun apps(context: Context): List<Named> {
        val manager = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return manager
            .queryIntentActivities(launcher, PackageManager.MATCH_DISABLED_COMPONENTS)
            .map { Named(it.activityInfo.packageName, it.loadLabel(manager).toString()) }
            .distinctBy { it.id }
    }

    private fun keyboards(context: Context): List<Named> {
        val manager = context.getSystemService(InputMethodManager::class.java) ?: return emptyList()
        return manager.enabledInputMethodList.map { Named(it.id, it.loadLabel(context.packageManager).toString()) }
    }

    private fun modes(): List<Named> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return emptyList()
        return runCatching { ZenModeController.getModes().map { Named(it.id, it.name) } }.getOrDefault(emptyList())
    }
}
