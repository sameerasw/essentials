package com.sameerasw.essentials.utils

import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import com.sameerasw.essentials.services.receivers.SecurityDeviceAdminReceiver

object AppResetHelper {
    fun resetAll(context: Context) {
        removeDeviceAdmin(context)
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        am.clearApplicationUserData()
    }

    @Suppress("DEPRECATION")
    fun removeDeviceAdmin(context: Context) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = ComponentName(context, SecurityDeviceAdminReceiver::class.java)
        val pkg = context.packageName
        runCatching { if (dpm.isDeviceOwnerApp(pkg)) dpm.clearDeviceOwnerApp(pkg) }
        runCatching { if (dpm.isProfileOwnerApp(pkg)) dpm.clearProfileOwner(admin) }
        runCatching { if (dpm.isAdminActive(admin)) dpm.removeActiveAdmin(admin) }
    }
}
