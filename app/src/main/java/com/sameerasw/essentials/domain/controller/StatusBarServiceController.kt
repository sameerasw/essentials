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

    // Standard StatusBarManager disable bitmask constants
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

    // Process-lifetime token: StatusBarManagerService tracks flags per token and auto-clears on process death
    private val disableToken: IBinder by lazy { Binder() }

    private val PARAM_TYPES: Array<Class<*>> =
        arrayOf(Int::class.javaPrimitiveType!!, IBinder::class.java, String::class.java)
    private val USER_PARAM_TYPES: Array<Class<*>> =
        arrayOf(Int::class.javaPrimitiveType!!, IBinder::class.java, String::class.java, Int::class.javaPrimitiveType!!)

    // Reused under `lock`; refilled on every call so the hot path allocates no arg arrays.
    private val disableArgs: Array<Any?> = arrayOfNulls<Any?>(3)
    private val disableUserArgs: Array<Any?> = arrayOfNulls<Any?>(4)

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

    /**
     * Returns true if our process-lifetime token may currently hold non-zero disable masks
     * in system_server (including across a Shizuku restart).
     */
    fun hasActiveMasks(): Boolean =
        synchronized(lock) {
            lastAppliedPrimaryMask != DISABLE_NONE ||
                lastAppliedSecondaryMask != DISABLE2_NONE ||
                primaryReconcilePending ||
                secondaryReconcilePending
        }

    /**
     * Drop the cached binder proxy after Shizuku disconnects or reconnects.
     * Preserves awareness of any active masks so a subsequent call still sends them (or `0` to clear).
     */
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

    // Shell and root both hold STATUS_BAR; matching the caller package to the Shizuku UID avoids OEM rejections.
    // Cached per proxy lifetime, cleared in invalidateLocked() when the Shizuku identity may change.
    private fun callerPackage(): String {
        val cached = cachedCallerPackage
        if (cached != null) return cached
        val resolved =
            if (runCatching { Shizuku.getUid() }.getOrDefault(SHELL_UID) == 0) CALLER_ROOT else CALLER_SHELL
        cachedCallerPackage = resolved
        return resolved
    }

    /**
     * Reuse the cached proxy while its binder is alive, otherwise build a fresh one.
     * Callers hold [lock].
     */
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
        // A fresh proxy starts a new lifetime for the cached endpoints and caller identity.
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

    private fun invokeResolved(service: Any, method: Method, mask: Int, forUser: Boolean): Any? {
        return if (forUser) {
            disableUserArgs[0] = mask
            disableUserArgs[1] = disableToken
            disableUserArgs[2] = callerPackage()
            disableUserArgs[3] = userId
            method.invoke(service, *disableUserArgs)
        } else {
            disableArgs[0] = mask
            disableArgs[1] = disableToken
            disableArgs[2] = callerPackage()
            method.invoke(service, *disableArgs)
        }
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

    /**
     * Invoke `disable`/`disable2` and fall back to the per-user overload when the running
     * Android build only exposes or permits that signature.
     * The resolved endpoint is cached for the proxy lifetime; failures invalidate that cache.
     * Callers hold [lock].
     */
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
            if (cached != null) {
                val forUser = cachedMethodIsForUser(isPrimary)
                try {
                    invokeResolved(service, cached, mask, forUser)
                    true
                } catch (e: InvocationTargetException) {
                    val cause = e.cause
                    if (!forUser && (cause is NoSuchMethodError || cause is UnsupportedOperationException)) {
                        invokeForUserAndCache(service, serviceClass, forUserMethodName, mask, isPrimary)
                    } else {
                        throw (cause as? Exception ?: e)
                    }
                }
            } else {
                try {
                    val method = serviceClass.getMethod(methodName, *PARAM_TYPES)
                    invokeResolved(service, method, mask, false)
                    cacheDisableMethod(isPrimary, method, false)
                    true
                } catch (_: NoSuchMethodException) {
                    invokeForUserAndCache(service, serviceClass, forUserMethodName, mask, isPrimary)
                } catch (e: InvocationTargetException) {
                    val cause = e.cause
                    if (cause is NoSuchMethodError || cause is UnsupportedOperationException) {
                        invokeForUserAndCache(service, serviceClass, forUserMethodName, mask, isPrimary)
                    } else {
                        throw (cause as? Exception ?: e)
                    }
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

    /**
     * Apply combined primary and secondary disable bitmasks over Shizuku.
     *
     * @return true when the service accepted the masks, false when the proxy is unavailable or
     *         the call failed so the caller can fall back to `cmd statusbar`.
     */
    fun applyMasks(
        primaryMask: Int,
        secondaryMask: Int,
        force: Boolean = false,
    ): Boolean {
        synchronized(lock) {
            val (service, serviceClass) = resolveService() ?: return false

            // Skip redundant IPC when the mask is already applied. A pending reconcile (after
            // invalidation) or a change of mask still sends, including 0 to clear prior flags.
            if (primaryMask != lastAppliedPrimaryMask || primaryReconcilePending || force) {
                if (!invokeDisableMethod(service, serviceClass, "disable", "disableForUser", primaryMask, true)) {
                    return false
                }
                lastAppliedPrimaryMask = primaryMask
                primaryReconcilePending = false
            }

            // Only send disable2 when secondary flags are active or a prior secondary mask needs clearing/reconciling.
            // Never force-call disable2(0) on builds where disable2 is unused or unsupported.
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
