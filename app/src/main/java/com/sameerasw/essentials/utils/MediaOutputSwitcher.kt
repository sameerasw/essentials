package com.sameerasw.essentials.utils

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

object MediaOutputSwitcher {
    private const val ACTION_APP = "com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG"
    private const val ACTION_SYSTEM = "com.android.systemui.action.LAUNCH_SYSTEM_MEDIA_OUTPUT_DIALOG"
    private const val SYSTEMUI = "com.android.systemui"
    private val PACKAGE_NAME = Regex("^[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+$")

    fun open(context: Context, packageName: String?) {
        val usable = packageName?.takeIf { it.length <= 255 && PACKAGE_NAME.matches(it) }
        val intent =
            Intent(if (usable != null) ACTION_APP else ACTION_SYSTEM).setPackage(SYSTEMUI).apply {
                if (usable != null) putExtra("package_name", usable)
            }
        val visible =
            runCatching { context.packageManager.queryBroadcastReceivers(intent, 0).isNotEmpty() }.getOrDefault(false)
        if (visible && runCatching { context.sendBroadcast(intent) }.isSuccess) return

        if (ShellUtils.isAvailable(context) && ShellUtils.hasPermission(context)) {
            val command =
                if (usable != null) {
                    "am broadcast -a $ACTION_APP -p $SYSTEMUI --es package_name $usable 2>&1"
                } else {
                    "am broadcast -a $ACTION_SYSTEM -p $SYSTEMUI 2>&1"
                }
            val out = ShellUtils.runCommandWithOutput(context, command, notifyOnError = false)
            if (out != null && out.contains("Broadcast completed", true) && !out.contains("Exception", true)) return
        }

        val panel = Intent(Settings.Panel.ACTION_VOLUME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val bluetooth = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || runCatching { context.startActivity(panel) }.isFailure) {
            runCatching { context.startActivity(bluetooth) }
        }
    }
}
