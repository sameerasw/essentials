package com.sameerasw.essentials.utils

import android.content.Context
import android.provider.Settings

object VpnOwner {
    private val OWNER_REGEX = Regex("""Transports: VPN[^\n]*?OwnerUid: (\d+)""")

    fun lookup(context: Context): String? {
        Settings.Secure.getString(context.contentResolver, "always_on_vpn_app")?.takeIf { it.isNotBlank() }?.let { return it }
        if (!ShellUtils.isAvailable(context) || !ShellUtils.hasPermission(context)) return null
        return ShellUtils.runCommandWithOutput(context, "dumpsys connectivity", notifyOnError = false)
            ?.let { OWNER_REGEX.find(it)?.groupValues?.get(1)?.toIntOrNull() }
            ?.takeIf { it > 0 }
            ?.let { context.packageManager.getPackagesForUid(it)?.firstOrNull() }
    }
}
