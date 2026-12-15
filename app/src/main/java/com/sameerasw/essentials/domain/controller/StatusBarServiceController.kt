/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Controllers
 * File: StatusBarServiceController.kt
 * Description: Applies status bar disable masks directly to the hidden IStatusBarService Binder
 * over Shizuku so status bar hiding works reliably across OEM ROMs.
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
import java.lang.reflect.Method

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

    private val PARAM_TYPES: Array<Class<*>> =
        arrayOf(Int::class.javaPrimitiveType!!, IBinder::class.java, String::class.java)
    private val USER_PARAM_TYPES: Array<Class<*>> =
        arrayOf(Int::class.javaPrimitiveType!!, IBinder::class.java, String::class.java, Int::class.javaPrimitiveType!!)

    private val userId: Int by lazy { Process.myUid() / PER_USER_RANGE }

    private var cachedRawBinder: IBinder? = null
    private var cachedService: Any? = null
    private var cachedServiceClass: Class<*>? = null
    private var cachedPrimaryMethod: Method? = null
    private var cachedSecondaryMethod: Method? = null
    private var primaryMethodIsForUser: Boolean = false
    private var secondaryMethodIsForUser: Boolean = false
    private var cachedCallerPackage: String? = null
    private var secondaryUnsupportedForProxy: Boolean = false
    private var lastAppliedPrimaryMask: Int = DISABLE_NONE
    private var lastAppliedSecondaryMask: Int = DISABLE2_NONE
    private var primaryReconcilePending: Boolean = false
    private var secondaryReconcilePending: Boolean = false

    @Volatile
    private var hiddenApiExempted = false

    fun hasActiveMasks(): Boolean =
        synchronized(lock) {
            lastAppliedPrimaryMask != DISABLE_NONE ||
                lastAppliedSecondaryMask != DISABLE2_NONE ||
                primaryReconcilePending ||
                secondaryReconcilePending
        }

    fun invalidate() {
        synchronized(lock) { invalidateLocked() }
    }

    private fun invalidateLocked() {
        cachedRawBinder = null
        cachedService = null
        cachedServiceClass = null
        cachedPrimaryMethod = null
        cachedSecondaryMethod = null
        primaryMethodIsForUser = false
        secondaryMethodIsForUser = false
        cachedCallerPackage = null
        secondaryUnsupportedForProxy = false
        if (lastAppliedPrimaryMask != DISABLE_NONE) {
            primaryReconcilePending = true
        }
        if (lastAppliedSecondaryMask != DISABLE2_NONE) {
            secondaryReconcilePending = true
        }
    }

    private fun ensureHiddenApiExemptions() {
        if (hiddenApiExempted) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { HiddenApiBypass.addHiddenApiExemptions("Lcom/android/internal/statusbar/") }
        }
        hiddenApiExempted = true
    }

    private fun callerPackage(): String {
        val cached = cachedCallerPackage
        if (cached != null) return cached
        val resolved =
            if (runCatching { Shizuku.getUid() }.getOrDefault(SHELL_UID) == 0) CALLER_ROOT else CALLER_SHELL
        cachedCallerPackage = resolved
        return resolved
    }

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
        cachedPrimaryMethod = null
        cachedSecondaryMethod = null
        primaryMethodIsForUser = false
        secondaryMethodIsForUser = false
        cachedCallerPackage = null
        secondaryUnsupportedForProxy = false
        return proxy to proxyClass
    }

    private fun cachedDisableMethod(isPrimary: Boolean): Method? =
        if (isPrimary) cachedPrimaryMethod else cachedSecondaryMethod

    private fun cachedMethodIsForUser(isPrimary: Boolean): Boolean =
        if (isPrimary) primaryMethodIsForUser else secondaryMethodIsForUser

    private fun cacheDisableMethod(isPrimary: Boolean, method: Method, forUser: Boolean) {
        if (isPrimary) {
            cachedPrimaryMethod = method
            primaryMethodIsForUser = forUser
        } else {
            cachedSecondaryMethod = method
            secondaryMethodIsForUser = forUser
        }
    }

    private fun invokeResolved(service: Any, method: Method, mask: Int, forUser: Boolean): Any? =
        if (forUser) {
            method.invoke(service, mask, disableToken, callerPackage(), userId)
        } else {
            method.invoke(service, mask, disableToken, callerPackage())
        }

    private fun invokeForUserAndCache(
        service: Any,
        serviceClass: Class<*>,
        forUserMethodName: String,
        mask: Int,
        isPrimary: Boolean,
    ): Boolean {
        val method = serviceClass.getMethod(forUserMethodName, *USER_PARAM_TYPES)
        invokeResolved(service, method, mask, true)
        cacheDisableMethod(isPrimary, method, true)
        return true
    }

    private fun invokeDisableMethod(
        service: Any,
        serviceClass: Class<*>,
        methodName: String,
        forUserMethodName: String,
        mask: Int,
        isPrimary: Boolean,
    ): Boolean {
        return runCatching {
            val cached = cachedDisableMethod(isPrimary)
            val forUser = cached != null && cachedMethodIsForUser(isPrimary)
            val method =
                cached ?: try {
                    serviceClass.getMethod(methodName, *PARAM_TYPES)
                } catch (_: NoSuchMethodException) {
                    return@runCatching invokeForUserAndCache(service, serviceClass, forUserMethodName, mask, isPrimary)
                }
            try {
                invokeResolved(service, method, mask, forUser)
                if (cached == null) cacheDisableMethod(isPrimary, method, false)
                true
            } catch (e: InvocationTargetException) {
                val cause = e.cause
                if (!forUser && (cause is NoSuchMethodError || cause is UnsupportedOperationException)) {
                    invokeForUserAndCache(service, serviceClass, forUserMethodName, mask, isPrimary)
                } else {
                    throw (cause as? Exception ?: e)
                }
            }
        }.getOrElse { e ->
            Log.w(TAG, "$methodName failed: ${e.message}")
            if (!isPrimary && isMissingMethodError(e)) {
                secondaryUnsupportedForProxy = true
            } else {
                invalidateLocked()
            }
            false
        }
    }

    private fun isMissingMethodError(error: Throwable): Boolean {
        val root = (error as? InvocationTargetException)?.cause ?: error
        return root is NoSuchMethodException ||
            root is NoSuchMethodError ||
            root is UnsupportedOperationException
    }

    fun applyMasks(
        primaryMask: Int,
        secondaryMask: Int,
        force: Boolean = false,
    ): Boolean {
        synchronized(lock) {
            val (service, serviceClass) = resolveService() ?: return false

            if (primaryMask != lastAppliedPrimaryMask || primaryReconcilePending || force) {
                if (!invokeDisableMethod(service, serviceClass, "disable", "disableForUser", primaryMask, true)) {
                    return false
                }
                lastAppliedPrimaryMask = primaryMask
                primaryReconcilePending = false
            }

            if (secondaryMask != DISABLE2_NONE ||
                lastAppliedSecondaryMask != DISABLE2_NONE ||
                secondaryReconcilePending
            ) {
                if (secondaryUnsupportedForProxy) {
                    if (secondaryMask != DISABLE2_NONE) return false
                    lastAppliedSecondaryMask = DISABLE2_NONE
                    secondaryReconcilePending = false
                    return true
                }
                if (!invokeDisableMethod(service, serviceClass, "disable2", "disable2ForUser", secondaryMask, false)) {
                    if (secondaryUnsupportedForProxy && secondaryMask == DISABLE2_NONE) {
                        lastAppliedSecondaryMask = DISABLE2_NONE
                        secondaryReconcilePending = false
                        return true
                    }
                    return false
                }
                lastAppliedSecondaryMask = secondaryMask
                secondaryReconcilePending = false
            }
            return true
        }
    }
}
