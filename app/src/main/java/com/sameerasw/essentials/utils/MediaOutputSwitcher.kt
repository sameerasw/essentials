package com.sameerasw.essentials.utils

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

object MediaOutputSwitcher {
    private const val ACTION_VOLUME_PANEL = "com.android.systemui.action.LAUNCH_VOLUME_PANEL_DIALOG"
    private const val SYSTEMUI = "com.android.systemui"

    fun open(context: Context) {
        if (sendDirect(context, Intent(ACTION_VOLUME_PANEL).setPackage(SYSTEMUI))) return
        if (sendShell(context, "am broadcast -a $ACTION_VOLUME_PANEL -p $SYSTEMUI 2>&1")) return

        val panel = Intent(Settings.Panel.ACTION_VOLUME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val bluetooth = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || runCatching { context.startActivity(panel) }.isFailure) {
            runCatching { context.startActivity(bluetooth) }
        }
    }

    private fun sendDirect(context: Context, intent: Intent): Boolean {
        val visible =
            runCatching { context.packageManager.queryBroadcastReceivers(intent, 0).isNotEmpty() }.getOrDefault(false)
        return visible && runCatching { context.sendBroadcast(intent) }.isSuccess
    }

    private fun sendShell(context: Context, command: String): Boolean {
        if (!ShellUtils.isAvailable(context) || !ShellUtils.hasPermission(context)) return false
        val out = ShellUtils.runCommandWithOutput(context, command, notifyOnError = false) ?: return false
        return out.contains("Broadcast completed", true) && !out.contains("Exception", true)
    }
}
