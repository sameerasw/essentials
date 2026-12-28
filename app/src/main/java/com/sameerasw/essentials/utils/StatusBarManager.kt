/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: System UI & Status Bar Controls
 * File: StatusBarManager.kt
 * Description: Manages System UI status bar disable flags, quick settings panel expansion,
 * and lock screen security restrictions via IStatusBarService over Shizuku with shell fallback.
 */

package com.sameerasw.essentials.utils

import android.content.Context
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.controller.StatusBarServiceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

object StatusBarManager {
    // Disable request flags (Official flags from AOSP StatusBarShellCommand)
    const val FLAG_NONE = "none"
    const val FLAG_SEARCH = "search"
    const val FLAG_HOME = "home"
    const val FLAG_RECENTS = "recents"
    const val FLAG_NOTIFICATION_PEEK = "notification-peek"
    const val FLAG_STATUSBAR_EXPANSION = "statusbar-expansion"
    const val FLAG_SYSTEM_ICONS = "system-icons"
    const val FLAG_CLOCK = "clock"
    const val FLAG_NOTIFICATION_ICONS = "notification-icons"
    const val FLAG_QUICK_SETTINGS = "quick-settings"
    const val REQUESTER_CLOCK_ON_LAUNCHER = "ClockOnLauncher"

    private enum class Transport {
        BINDER,
        SHELL,
    }

    private val disableRequests = mutableMapOf<String, Set<String>>()
    private val stateLock = Any()
    private val ipcLock = Any()
    private val dispatchExecutor =
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "statusbar-disable").apply { isDaemon = true }
        }
    private val reassertScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private const val TAG = "StatusBarManager"
    internal const val UNLOCK_SETTLE_MS = 250L
    internal const val SHADE_SETTLE_MS = 120L
    internal const val DELTA_PULSE_MS = 50L
    internal const val MIN_REASSERT_INTERVAL_MS = 400L
    private var lastAppliedFlags: Set<String>? = null
    private var activeTransport: Transport? = null
    private var shellTokenClearedThisProcess: Boolean = false
    private var reconcilePending: Boolean = false
    private var hasDispatchedNonEmpty: Boolean = false
    private var dispatchScheduled: Boolean = false
    private var stateEpoch: Int = 0
    private var lastReassertAtMs: Long = 0L
    private var reassertJob: Job? = null

    /** System UI transition that may cause cached disable flags to be visually reset. */
    enum class ReassertTrigger {
        /** Keyguard dismissal; waits for unlock animation and pulses active clock/system icons. */
        UNLOCK,

        /** Notification shade collapse; pulses only [FLAG_CLOCK] with a cooldown guard. */
        SHADE_COLLAPSE,
    }

    /**
     * Request disabling specific status bar features.
     * @param context [Context] Context to run privileged status bar updates
     * @param requesterId [String] Unique ID of the module (e.g., "ScreenLockedSecurity")
     * @param flags [Set<String>] Set of flags to disable
     */
    fun requestDisable(
        context: Context,
        requesterId: String,
        flags: Set<String>,
    ) {
        synchronized(stateLock) { disableRequests[requesterId] = flags }
        update(context)
    }

    /**
     * Restore status bar features for a specific module.
     * @param context [Context] Context to run privileged status bar updates
     * @param requesterId [String] Unique ID of the module
     */
    fun requestRestore(
        context: Context,
        requesterId: String,
    ) {
        val removed = synchronized(stateLock) { disableRequests.remove(requesterId) != null }
        if (removed) update(context)
    }

    private fun addPersistentFlags(
        context: Context,
        includeSystemIcons: Boolean,
        flags: MutableSet<String>,
    ) {
        val prefs = context.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
        val isHideSystemIcons = prefs.getBoolean(SettingsRepository.KEY_HIDE_SYSTEM_ICONS, false)
        val isHideSystemIconsLockedOnly = prefs.getBoolean(SettingsRepository.KEY_HIDE_SYSTEM_ICONS_LOCKED_ONLY, false)
        if (includeSystemIcons && isHideSystemIcons && !isHideSystemIconsLockedOnly) flags.add(FLAG_SYSTEM_ICONS)
        if (prefs.getBoolean(SettingsRepository.KEY_HIDE_CLOCK, false)) flags.add(FLAG_CLOCK)
        if (prefs.getBoolean(SettingsRepository.KEY_HIDE_NOTIFICATION_ICONS, false)) flags.add(FLAG_NOTIFICATION_ICONS)
        if (prefs.getBoolean(SettingsRepository.KEY_HIDE_GESTURE_BAR_ENABLED, false)) flags.add(FLAG_HOME)
    }

    internal fun commandFor(flags: Set<String>): String =
        if (flags.isEmpty()) {
            "cmd statusbar send-disable-flag none"
        } else {
            "cmd statusbar send-disable-flag ${flags.joinToString(" ")}"
        }

    internal fun toPrimaryMask(flags: Set<String>): Int =
        flags.fold(StatusBarServiceController.DISABLE_NONE) { mask, flag ->
            mask or
                when (flag) {
                    FLAG_STATUSBAR_EXPANSION -> StatusBarServiceController.DISABLE_EXPAND
                    FLAG_NOTIFICATION_ICONS -> StatusBarServiceController.DISABLE_NOTIFICATION_ICONS
                    FLAG_NOTIFICATION_PEEK -> StatusBarServiceController.DISABLE_NOTIFICATION_ALERTS
                    FLAG_SYSTEM_ICONS -> StatusBarServiceController.DISABLE_SYSTEM_INFO
                    FLAG_HOME -> StatusBarServiceController.DISABLE_HOME
                    FLAG_CLOCK -> StatusBarServiceController.DISABLE_CLOCK
                    FLAG_RECENTS -> StatusBarServiceController.DISABLE_RECENT
                    FLAG_SEARCH -> StatusBarServiceController.DISABLE_SEARCH
                    else -> StatusBarServiceController.DISABLE_NONE
                }
        }

    internal fun toSecondaryMask(flags: Set<String>): Int =
        flags.fold(StatusBarServiceController.DISABLE2_NONE) { mask, flag ->
            mask or
                if (flag == FLAG_QUICK_SETTINGS) {
                    StatusBarServiceController.DISABLE2_QUICK_SETTINGS
                } else {
                    StatusBarServiceController.DISABLE2_NONE
                }
        }

    fun update(context: Context) {
        val appContext = context.applicationContext ?: context
        val isMainThread = runCatching { Looper.myLooper() == Looper.getMainLooper() }.getOrDefault(false)
        if (isMainThread) {
            val schedule =
                synchronized(stateLock) {
                    if (dispatchScheduled) {
                        false
                    } else {
                        dispatchScheduled = true
                        true
                    }
                }
            if (!schedule) return
            dispatchExecutor.execute { applySynchronized(appContext, force = false) }
        } else {
            applySynchronized(appContext, force = false)
        }
    }

    private fun currentFlagsLocked(context: Context): Set<String> {
        val flags = mutableSetOf<String>()
        disableRequests.values.forEach { flags.addAll(it) }
        addPersistentFlags(context, includeSystemIcons = true, flags = flags)
        return flags
    }

    private fun applySynchronized(
        context: Context,
        force: Boolean,
    ) {
        synchronized(ipcLock) {
            val allFlags: Set<String>
            val shouldReconcile: Boolean
            val prevFlags: Set<String>?
            val prevTransport: Transport?
            val dispatchEpoch: Int
            synchronized(stateLock) {
                dispatchScheduled = false
                allFlags = currentFlagsLocked(context)
                shouldReconcile = reconcilePending
                prevFlags = lastAppliedFlags
                prevTransport = activeTransport
                dispatchEpoch = stateEpoch
            }

            if (allFlags.isEmpty() && !force && !shouldReconcile && (prevFlags == null || prevFlags == allFlags)) {
                return
            }

            if (!ShellUtils.hasPermission(context)) {
                return
            }

            val canUseBinder = canUseShizukuBinder(context)
            val preferredTransport = if (canUseBinder) Transport.BINDER else Transport.SHELL

            if (!force && !shouldReconcile && allFlags == prevFlags && prevTransport == preferredTransport) return

            val usedTransport = dispatchFlags(context, allFlags, prevTransport, canUseBinder, force = force || shouldReconcile)
            synchronized(stateLock) {
                if (dispatchEpoch == stateEpoch) {
                    activeTransport = usedTransport
                    lastAppliedFlags = allFlags.toSet()
                    reconcilePending = false
                    hasDispatchedNonEmpty = allFlags.isNotEmpty()
                }
            }
        }
    }

    private fun canUseShizukuBinder(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.R &&
            !ShellUtils.isRootEnabled(context) &&
            ShellUtils.usesShizukuBinder(context) &&
            ShizukuUtils.hasPermission()

    private fun dispatchFlags(
        context: Context,
        flags: Set<String>,
        prevTransport: Transport?,
        useShizukuBinder: Boolean,
        force: Boolean,
    ): Transport {
        if (useShizukuBinder &&
            StatusBarServiceController.applyMasks(
                primaryMask = toPrimaryMask(flags),
                secondaryMask = toSecondaryMask(flags),
                force = force,
            )
        ) {
            if (prevTransport == Transport.SHELL || !shellTokenClearedThisProcess) {
                shellTokenClearedThisProcess = true
                ShellUtils.runCommand(
                    context,
                    commandFor(emptySet()),
                    featureName = context.getString(R.string.feat_statusbar_icons_title),
                    notifyOnError = false,
                )
            }
            return Transport.BINDER
        }

        if (prevTransport == Transport.BINDER || StatusBarServiceController.hasActiveMasks()) {
            val cleared =
                StatusBarServiceController.applyMasks(
                    StatusBarServiceController.DISABLE_NONE,
                    StatusBarServiceController.DISABLE2_NONE,
                    force = true,
                )
            if (!cleared) {
                Log.w(TAG, "Unable to clear Shizuku binder disable token before shell fallback; will reconcile on reconnect")
            }
        }

        ShellUtils.runCommand(
            context,
            commandFor(flags),
            featureName = context.getString(R.string.feat_statusbar_icons_title),
            notifyOnError = false,
        )
        return Transport.SHELL
    }

    private fun markReconcileNeeded() {
        StatusBarServiceController.invalidate()
        synchronized(stateLock) {
            stateEpoch++
            if (hasDispatchedNonEmpty || activeTransport != null) {
                reconcilePending = true
            }
            lastAppliedFlags = null
        }
    }

    fun onShizukuBinderDead() {
        markReconcileNeeded()
    }

    fun onShizukuBinderReceived(context: Context) {
        markReconcileNeeded()
        val appContext = context.applicationContext ?: context
        if (ShellUtils.hasPermission(appContext)) {
            update(appContext)
        }
    }

    /**
     * Execution plan returned by [planReassert].
     *
     * @property shouldReassert Whether any IPC call should run at all.
     * @property settleDelayMs Delay before pulsing so SystemUI finishes its transition animation.
     * @property deltaFlags Intermediate flags sent to force a `system_server` state delta, or
     * `null` when re-applying the current flag set directly is sufficient.
     */
    internal data class ReassertPlan(
        val shouldReassert: Boolean,
        val settleDelayMs: Long,
        val deltaFlags: Set<String>?,
    )

    /**
     * Computes the minimal reassert plan for [trigger].
     *
     * `system_server` suppresses duplicate `send-disable-flag` requests, so ROMs that locally
     * reset view visibility (e.g. clock on shade collapse or system icons on unlock) need a brief
     * state delta removing only the affected flag(s) before restoring the full active set.
     *
     * When idle with no prior non-empty dispatch and no pending reconciliation, returns a no-op
     * plan so external disable flags are preserved.
     */
    internal fun planReassert(
        activeFlags: Set<String>,
        hasDispatchedNonEmpty: Boolean,
        reconcilePending: Boolean,
        trigger: ReassertTrigger = ReassertTrigger.UNLOCK,
        elapsedSinceLastReassertMs: Long = Long.MAX_VALUE,
    ): ReassertPlan {
        val needsWork = activeFlags.isNotEmpty() || hasDispatchedNonEmpty || reconcilePending
        if (!needsWork) {
            return ReassertPlan(shouldReassert = false, settleDelayMs = 0L, deltaFlags = null)
        }
        if (trigger == ReassertTrigger.SHADE_COLLAPSE) {
            if (FLAG_CLOCK !in activeFlags) {
                return ReassertPlan(shouldReassert = false, settleDelayMs = 0L, deltaFlags = null)
            }
            if (elapsedSinceLastReassertMs in 0 until MIN_REASSERT_INTERVAL_MS) {
                return ReassertPlan(shouldReassert = false, settleDelayMs = 0L, deltaFlags = null)
            }
            // Only pulse FLAG_CLOCK on shade collapse so system/notification icons never flicker.
            return ReassertPlan(
                shouldReassert = true,
                settleDelayMs = SHADE_SETTLE_MS,
                deltaFlags = activeFlags - FLAG_CLOCK,
            )
        }

        val pulseTargets =
            buildSet {
                if (FLAG_SYSTEM_ICONS in activeFlags) add(FLAG_SYSTEM_ICONS)
                if (FLAG_CLOCK in activeFlags) add(FLAG_CLOCK)
            }
        return ReassertPlan(
            shouldReassert = true,
            settleDelayMs = UNLOCK_SETTLE_MS,
            deltaFlags = if (pulseTargets.isEmpty()) null else activeFlags - pulseTargets,
        )
    }

    /**
     * Re-assert active disable flags after the notification shade collapses, using a minimal
     * `FLAG_CLOCK`-only state delta so `system_server` re-dispatches the hide flag without
     * flickering unrelated icons.
     */
    fun reassertOnShadeCollapse(context: Context) {
        reassertFlags(context, ReassertTrigger.SHADE_COLLAPSE)
    }

    /**
     * Re-assert active disable flags after a [trigger] transition.
     *
     * Jobs are coalesced per transition and guarded by [stateEpoch] so any concurrent
     * [requestDisable] / [requestRestore] call supersedes an in-flight pulse cleanly.
     */
    fun reassertFlags(
        context: Context,
        trigger: ReassertTrigger = ReassertTrigger.UNLOCK,
    ) {
        val appContext = context.applicationContext ?: context
        if (!ShellUtils.hasPermission(appContext)) return

        synchronized(stateLock) {
            val nowMs = SystemClock.elapsedRealtime()
            val elapsed = if (lastReassertAtMs == 0L) Long.MAX_VALUE else nowMs - lastReassertAtMs
            val plan =
                planReassert(
                    activeFlags = currentFlagsLocked(appContext),
                    hasDispatchedNonEmpty = hasDispatchedNonEmpty,
                    reconcilePending = reconcilePending,
                    trigger = trigger,
                    elapsedSinceLastReassertMs = elapsed,
                )
            if (!plan.shouldReassert) return

            reassertJob?.cancel()
            val expectedEpoch = stateEpoch
            reassertJob =
                reassertScope.launch {
                    if (plan.settleDelayMs > 0L) delay(plan.settleDelayMs)

                    val deltaFlags = plan.deltaFlags
                    if (deltaFlags != null && dispatchDeltaIfCurrent(appContext, deltaFlags, expectedEpoch)) {
                        delay(DELTA_PULSE_MS)
                    }

                    val stillCurrent = synchronized(stateLock) { stateEpoch == expectedEpoch }
                    if (stillCurrent) {
                        applySynchronized(appContext, force = true)
                        synchronized(stateLock) {
                            if (stateEpoch == expectedEpoch) {
                                lastReassertAtMs = SystemClock.elapsedRealtime()
                            }
                        }
                    }
                }
        }
    }

    /**
     * Dispatches [deltaFlags] only if [expectedEpoch] is still current, preventing a stale
     * reassert job from overwriting newer disable/restore requests.
     */
    private fun dispatchDeltaIfCurrent(
        context: Context,
        deltaFlags: Set<String>,
        expectedEpoch: Int,
    ): Boolean {
        synchronized(ipcLock) {
            val prevTransport =
                synchronized(stateLock) {
                    if (stateEpoch != expectedEpoch) return false
                    activeTransport
                }
            val usedTransport =
                dispatchFlags(
                    context,
                    deltaFlags,
                    prevTransport,
                    canUseShizukuBinder(context),
                    force = false,
                )
            synchronized(stateLock) {
                if (stateEpoch == expectedEpoch) {
                    activeTransport = usedTransport
                    lastAppliedFlags = deltaFlags
                }
            }
            return true
        }
    }

    // --- Action Commands ---

    /**
     * Open the notifications panel.
     */
    fun expandNotifications(context: Context) {
        ShellUtils.runCommand(
            context,
            "cmd statusbar expand-notifications",
            featureName = context.getString(R.string.action_expand_notifications),
        )
    }

    /**
     * Open the notifications panel and expand quick settings if present.
     */
    fun expandSettings(context: Context) {
        ShellUtils.runCommand(
            context,
            "cmd statusbar expand-settings",
            featureName = context.getString(R.string.action_expand_settings),
        )
    }

    /**
     * Collapse the notifications and settings panel.
     */
    fun collapse(context: Context) {
        ShellUtils.runCommand(
            context,
            "cmd statusbar collapse",
            featureName = context.getString(R.string.action_collapse_status_bar),
        )
    }
}
