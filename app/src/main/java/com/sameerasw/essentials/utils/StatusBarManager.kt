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
import android.os.Looper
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
    const val FLAG_NOTIFICATION_PEEK = "notification-alerts"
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
    private var lastAppliedFlags: Set<String>? = null
    private var activeTransport: Transport? = null
    private var shellTokenClearedThisProcess: Boolean = false
    private var reconcilePending: Boolean = false
    private var hasDispatchedNonEmpty: Boolean = false
    private var dispatchScheduled: Boolean = false
    private var reassertJob: Job? = null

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
        if (prefs.getBoolean(SettingsRepository.KEY_HIDE_NOTIFICATION_ALERTS, false)) flags.add(FLAG_NOTIFICATION_PEEK)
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

    /**
     * Aggregate all active disable requests along with persistent settings and apply the final status bar state.
     * Never executes Binder/shell IPC synchronously on the main thread.
     */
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

    private fun applySynchronized(
        context: Context,
        force: Boolean,
    ) {
        synchronized(ipcLock) {
            val allFlags: MutableSet<String>
            val shouldReconcile: Boolean
            val prevFlags: Set<String>?
            val prevTransport: Transport?
            synchronized(stateLock) {
                // The scheduled runnable is now running its snapshot; allow the next one.
                dispatchScheduled = false
                allFlags = mutableSetOf()
                disableRequests.values.forEach { allFlags.addAll(it) }
                addPersistentFlags(context, includeSystemIcons = true, flags = allFlags)
                shouldReconcile = reconcilePending
                prevFlags = lastAppliedFlags
                prevTransport = activeTransport
            }

            if (allFlags.isEmpty() && !force && !shouldReconcile && (prevFlags == null || prevFlags == allFlags)) {
                return
            }

            if (!ShellUtils.hasPermission(context)) {
                return
            }

            val canUseBinder =
                !ShellUtils.isRootEnabled(context) &&
                    ShellUtils.usesShizukuBinder(context) &&
                    ShizukuUtils.hasPermission()
            val preferredTransport = if (canUseBinder) Transport.BINDER else Transport.SHELL

            // Compare flags only; no command string is built for the Binder fast path.
            if (!force && !shouldReconcile && allFlags == prevFlags && prevTransport == preferredTransport) return

            val usedTransport = dispatchFlags(context, allFlags, prevTransport, force = force || shouldReconcile)
            synchronized(stateLock) {
                activeTransport = usedTransport
                lastAppliedFlags = allFlags.toSet()
                reconcilePending = false
                hasDispatchedNonEmpty = allFlags.isNotEmpty()
            }
        }
    }

    /**
     * Send the flags over the Shizuku binder proxy when usable, and fall back to
     * `cmd statusbar` for root users or ROMs that reject the direct call.
     * When switching transports, clear the previous token so old flags do not stick.
     * Callers hold [ipcLock] off the main thread.
     */
    private fun dispatchFlags(
        context: Context,
        flags: Set<String>,
        prevTransport: Transport?,
        force: Boolean,
    ): Transport {
        val useShizukuBinder =
            !ShellUtils.isRootEnabled(context) &&
                ShellUtils.usesShizukuBinder(context) &&
                ShizukuUtils.hasPermission()
        if (useShizukuBinder &&
            StatusBarServiceController.applyMasks(
                primaryMask = toPrimaryMask(flags),
                secondaryMask = toSecondaryMask(flags),
                force = force,
            )
        ) {
            if (prevTransport == Transport.SHELL || !shellTokenClearedThisProcess) {
                // Clear any stale `cmd statusbar` shell token from an earlier transport or process (e.g. app upgrade).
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

    /**
     * Drop the cached status bar service proxy after the Shizuku binder died.
     */
    fun onShizukuBinderDead() {
        StatusBarServiceController.invalidate()
        synchronized(stateLock) {
            if (hasDispatchedNonEmpty || activeTransport != null) {
                reconcilePending = true
            }
            lastAppliedFlags = null
        }
    }

    /**
     * Rebuild the status bar service proxy after a new Shizuku binder arrived, then re-apply flags.
     */
    fun onShizukuBinderReceived(context: Context) {
        StatusBarServiceController.invalidate()
        synchronized(stateLock) {
            if (hasDispatchedNonEmpty || activeTransport != null) {
                reconcilePending = true
            }
            lastAppliedFlags = null
        }
        val appContext = context.applicationContext ?: context
        if (ShellUtils.hasPermission(appContext)) {
            update(appContext)
        }
    }

    /**
     * Re-assert status bar disable flags after keyguard unlock or transition.
     * System UI can drop disable flags across keyguard transitions, so the last state is re-sent even when unchanged.
     * When system icons are hidden, a delta without them is sent first so the disable event is dispatched to SystemUI.
     * Bursts of keyguard/trust events cancel the previous run instead of stacking concurrent delay bursts.
     */
    fun reassertFlags(context: Context) {
        val appContext = context.applicationContext ?: context
        if (!ShellUtils.hasPermission(appContext)) return

        synchronized(stateLock) {
            reassertJob?.cancel()
            reassertJob =
                reassertScope.launch {
                    val persistentFlags = mutableSetOf<String>()
                    val hidesSystemIcons =
                        synchronized(stateLock) {
                            persistentFlags.clear()
                            addPersistentFlags(appContext, includeSystemIcons = true, flags = persistentFlags)
                            FLAG_SYSTEM_ICONS in persistentFlags
                        }

                    if (hidesSystemIcons) {
                        delay(250)
                        synchronized(ipcLock) {
                            val tempFlags = mutableSetOf<String>()
                            val prevTransport: Transport?
                            synchronized(stateLock) {
                                disableRequests.values.forEach { tempFlags.addAll(it) }
                                addPersistentFlags(appContext, includeSystemIcons = false, flags = tempFlags)
                                prevTransport = activeTransport
                            }
                            val usedTransport = dispatchFlags(appContext, tempFlags, prevTransport, force = false)
                            synchronized(stateLock) {
                                activeTransport = usedTransport
                                lastAppliedFlags = tempFlags.toSet()
                            }
                        }
                        delay(50)
                    }
                    applySynchronized(appContext, force = true)
                }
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
