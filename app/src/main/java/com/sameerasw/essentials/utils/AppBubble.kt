/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Utilities
 * File: AppBubble.kt
 * Description: Opens apps as bubbles through the system UI shell command.
 */

package com.sameerasw.essentials.utils

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AppBubble {
    fun isAvailable(context: Context): Boolean = ShellUtils.hasPermission(context)

    suspend fun open(
        context: Context,
        packageName: String,
    ): Boolean =
        withContext(Dispatchers.IO) {
            if (!isAvailable(context)) return@withContext false
            val output =
                ShellUtils.runCommandWithOutput(
                    context,
                    "cmd statusbar wmshell-passthrough bubbles addBubble ${ShellUtils.quoteArg(packageName)}",
                    notifyOnError = false,
                ) ?: return@withContext false
            output.isBlank()
        }

    suspend fun openForeground(context: Context): Boolean {
        val packageName =
            withContext(Dispatchers.IO) {
                ShellUtils
                    .runCommandWithOutput(context, "dumpsys activity activities | grep -m1 topResumedActivity", notifyOnError = false)
                    ?.let { TOP_PACKAGE.find(it)?.groupValues?.get(1) }
            } ?: return false
        if (packageName == LauncherUtils.currentLauncher(context)) return false
        return open(context, packageName)
    }

    private val TOP_PACKAGE = Regex("""\s([\w.]+)/\S+\s+t\d+""")
}
