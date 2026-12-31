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

    data class Foreground(
        val packageName: String,
        val taskId: Int,
        val isBubbled: Boolean,
    )

    // Looks the task up by package, since a navigation swipe can already have put the launcher on top
    suspend fun foreground(
        context: Context,
        packageName: String? = null,
    ): Foreground? =
        withContext(Dispatchers.IO) {
            val name =
                packageName
                    ?: ShellUtils
                        .runCommandWithOutput(context, "dumpsys activity activities | grep -m1 topResumedActivity", notifyOnError = false)
                        ?.let { TOP_PACKAGE.find(it)?.groupValues?.get(1) }
                    ?: return@withContext null
            val output = ShellUtils.runCommandWithOutput(context, taskScript(name), notifyOnError = false).orEmpty()
            val task = TASK_ID.find(output) ?: return@withContext null
            Foreground(
                packageName = name,
                taskId = task.groupValues[1].toInt(),
                // A bubble is a multi-window task while split screen is not showing
                isBubbled = "mode=multi-window" in output && "isSplitVisible=true" !in output,
            )
        }

    private fun taskScript(packageName: String) =
        "dumpsys activity activities | grep -m1 -E ${ShellUtils.quoteArg("\\* Task\\{[0-9a-f]+ #[0-9]+ .*:$packageName ")}; " +
            "dumpsys activity service SystemUIService WMShell | grep -m1 isSplitVisible"

    suspend fun toggle(
        context: Context,
        foreground: Foreground,
    ): Boolean {
        if (foreground.isBubbled) return expand(context, foreground.taskId)
        if (foreground.packageName == SYSTEM_UI || foreground.packageName == LauncherUtils.currentLauncher(context)) return false
        return open(context, foreground.packageName)
    }

    suspend fun toggleForeground(context: Context): Boolean = foreground(context)?.let { toggle(context, it) } ?: false

    private suspend fun expand(
        context: Context,
        taskId: Int,
    ): Boolean =
        withContext(Dispatchers.IO) {
            ShellUtils.runCommandWithOutput(
                context,
                "cmd statusbar wmshell-passthrough desktopmode moveTaskOutOfDesk $taskId",
                notifyOnError = false,
            ) != null
        }

    private const val SYSTEM_UI = "com.android.systemui"
    private val TOP_PACKAGE = Regex("""\s([\w.]+)/\S+\s+t\d+""")
    private val TASK_ID = Regex("""Task\{[0-9a-f]+ #(\d+) """)
}
