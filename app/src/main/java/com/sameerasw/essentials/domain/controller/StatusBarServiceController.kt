/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Controllers
 * File: StatusBarServiceController.kt
 * Description: Applies status bar disable masks directly to the hidden IStatusBarService Binder
 * over Shizuku on builds where `cmd statusbar` ignores icon flags.
 */

package com.sameerasw.essentials.domain.controller

import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.Process
import android.util.Log
import com.sameerasw.essentials.utils.ShizukuUtils
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.lang.reflect.InvocationTargetException

internal object StatusBarServiceController {
    private const val TAG = "StatusBarServiceCtrl"
    private const val SERVICE = "statusbar"
    private const val SERVICE_STUB = "com.android.internal.statusbar.IStatusBarService\$Stub"
    private const val SERVICE_CLASS = "com.android.internal.statusbar.IStatusBarService"
    private const val CALLER_ROOT = "root"
    private const val CALLER_SHELL = "com.android.shell"
    private const val SHELL_UID = 2000
    private const val PER_USER_RANGE = 100_000

    const val DISABLE_NONE = 0x00000000
    const val DISABLE_EXPAND = 0x00010000
    const val DISABLE_NOTIFICATION_ICONS = 0x00020000
    const val DISABLE_NOTIFICATION_ALERTS = 0x00040000
    const val DISABLE_SYSTEM_INFO = 0x00100000
    const val DISABLE_HOME = 0x00200000
    const val DISABLE_CLOCK = 0x00800000
    const val DISABLE_RECENT = 0x01000000
    const val DISABLE_SEARCH = 0x02000000
    const val DISABLE2_NONE = 0x00000000
    const val DISABLE2_QUICK_SETTINGS = 0x00000001

    private val lock = Any()
    private val disableToken: IBinder by lazy { Binder() }
    private val userId: Int by lazy { Process.myUid() / PER_USER_RANGE }
    private val disableParams = arrayOf(Int::class.javaPrimitiveType, IBinder::class.java, String::class.java)
    private val disableUserParams =
        arrayOf(Int::class.javaPrimitiveType, IBinder::class.java, String::class.java, Int::class.javaPrimitiveType)

    private var cachedRawBinder: IBinder? = null
    private var cachedService: Any? = null
    private var cachedServiceClass: Class<*>? = null
    private var cachedCallerPackage: String? = null
    private var lastAppliedPrimaryMask: Int = DISABLE_NONE
    private var lastAppliedSecondaryMask: Int = DISABLE2_NONE
    private var reconcilePending: Boolean = false

    @Volatile
    private var hiddenApiExempted = false

    fun hasActiveMasks(): Boolean =
        synchronized(lock) {
            lastAppliedPrimaryMask != DISABLE_NONE ||
                lastAppliedSecondaryMask != DISABLE2_NONE ||
                reconcilePending
        }

    fun invalidate() {
        synchronized(lock) { invalidateLocked() }
    }

    private fun invalidateLocked() {
        cachedRawBinder = null
        cachedService = null
        cachedServiceClass = null
        cachedCallerPackage = null
        if (lastAppliedPrimaryMask != DISABLE_NONE || lastAppliedSecondaryMask != DISABLE2_NONE) {
            reconcilePending = true
        }
    }

    private fun ensureHiddenApiExemptions() {
        if (hiddenApiExempted) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { HiddenApiBypass.addHiddenApiExemptions("Lcom/android/internal/statusbar/") }
        }
        hiddenApiExempted = true
    }

    private fun callerPackage(): String =
        cachedCallerPackage
            ?: (if (runCatching { Shizuku.getUid() }.getOrDefault(SHELL_UID) == 0) CALLER_ROOT else CALLER_SHELL)
                .also { cachedCallerPackage = it }

    private fun resolveService(): Pair<Any, Class<*>>? {
        if (!ShizukuUtils.hasPermission()) return null
        if (!runCatching { Shizuku.pingBinder() }.getOrDefault(false)) return null

        val service = cachedService
        val serviceClass = cachedServiceClass
        if (service != null && serviceClass != null && cachedRawBinder?.isBinderAlive == true) {
            return service to serviceClass
        }

        ensureHiddenApiExemptions()
        val rawBinder = runCatching { SystemServiceHelper.getSystemService(SERVICE) }.getOrNull() ?: return null
        val proxy =
            runCatching {
                Class.forName(SERVICE_STUB)
                    .getMethod("asInterface", IBinder::class.java)
                    .invoke(null, ShizukuBinderWrapper(rawBinder))!!
            }.getOrNull() ?: return null
        val proxyClass = runCatching { Class.forName(SERVICE_CLASS) }.getOrNull() ?: return null

        cachedRawBinder = rawBinder
        cachedService = proxy
        cachedServiceClass = proxyClass
        cachedCallerPackage = null
        return proxy to proxyClass
    }

    private fun invokeDisable(
        service: Any,
        serviceClass: Class<*>,
        methodName: String,
        forUserMethodName: String,
        mask: Int,
    ): Boolean {
        val pkg = callerPackage()
        return runCatching {
            try {
                serviceClass
                    .getMethod(methodName, *disableParams)
                    .invoke(service, mask, disableToken, pkg)
            } catch (_: NoSuchMethodException) {
                serviceClass
                    .getMethod(forUserMethodName, *disableUserParams)
                    .invoke(service, mask, disableToken, pkg, userId)
            } catch (e: InvocationTargetException) {
                val cause = e.cause
                if (cause is NoSuchMethodError || cause is UnsupportedOperationException) {
                    serviceClass
                        .getMethod(forUserMethodName, *disableUserParams)
                        .invoke(service, mask, disableToken, pkg, userId)
                } else {
                    throw (cause as? Exception ?: e)
                }
            }
            true
        }.getOrElse { e ->
            Log.w(TAG, "$methodName failed: ${e.message}")
            invalidateLocked()
            false
        }
    }

    fun applyMasks(
        primaryMask: Int,
        secondaryMask: Int,
        force: Boolean = false,
    ): Boolean {
        synchronized(lock) {
            val (service, serviceClass) = resolveService() ?: return false

            if (primaryMask != lastAppliedPrimaryMask || reconcilePending || force) {
                if (!invokeDisable(service, serviceClass, "disable", "disableForUser", primaryMask)) {
                    return false
                }
                lastAppliedPrimaryMask = primaryMask
            }

            if (secondaryMask != DISABLE2_NONE || lastAppliedSecondaryMask != DISABLE2_NONE || reconcilePending) {
                if (!invokeDisable(service, serviceClass, "disable2", "disable2ForUser", secondaryMask)) {
                    return false
                }
                lastAppliedSecondaryMask = secondaryMask
            }

            reconcilePending = false
            return true
        }
    }
}
