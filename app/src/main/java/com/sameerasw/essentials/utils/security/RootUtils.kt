/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Security Utilities
 * File: RootUtils.kt
 * Description: Helper methods for executing root shell actions and verifying superuser access.
 */

package com.sameerasw.essentials.utils

import android.os.Looper
import java.io.DataOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

object RootUtils {
    private const val MAIN_THREAD_TIMEOUT_MS = 2000L
    private const val GRANTED_TTL_MS = 60_000L
    private const val DENIED_TTL_MS = 10_000L

    private class Cached(
        val value: Boolean,
        val at: Long,
    )

    @Volatile private var availableCache: Cached? = null

    @Volatile private var grantedCache: Cached? = null

    private fun onMainThread() = Looper.myLooper() == Looper.getMainLooper()

    private fun fresh(
        cache: Cached?,
        now: Long,
    ) = cache != null && now - cache.at < (if (cache.value) GRANTED_TTL_MS else DENIED_TTL_MS)

    private fun probe(
        args: Array<String>,
        bounded: Boolean,
    ): Boolean =
        try {
            val process = Runtime.getRuntime().exec(args)
            try {
                if (bounded) {
                    process.waitFor(MAIN_THREAD_TIMEOUT_MS, TimeUnit.MILLISECONDS) && process.exitValue() == 0
                } else {
                    process.waitFor() == 0
                }
            } finally {
                process.destroy()
            }
        } catch (e: Exception) {
            false
        }

    fun isRootAvailable(): Boolean {
        val now = System.currentTimeMillis()
        availableCache?.let { if (fresh(it, now)) return it.value }
        val result = probe(arrayOf("sh", "-c", "which su"), onMainThread())
        availableCache = Cached(result, System.currentTimeMillis())
        return result
    }

    fun isRootPermissionGranted(): Boolean {
        val now = System.currentTimeMillis()
        grantedCache?.let { if (fresh(it, now)) return it.value }
        val result = probe(arrayOf("su", "-c", "id"), onMainThread())
        grantedCache = Cached(result, System.currentTimeMillis())
        return result
    }

    fun requestRootPermission(): Boolean {
        val result = probe(arrayOf("su", "-c", "id"), false)
        grantedCache = Cached(result, System.currentTimeMillis())
        return result
    }

    fun runCommand(command: String): Boolean {
        var process: Process? = null
        var os: DataOutputStream? = null
        return try {
            process = Runtime.getRuntime().exec("su")
            os = DataOutputStream(process.outputStream)
            os.writeBytes("$command\n")
            os.writeBytes("exit\n")
            os.flush()
            process.waitFor() == 0
        } catch (
            @Suppress("UNUSED_PARAMETER") e: IOException,
        ) {
            false
        } catch (
            @Suppress("UNUSED_PARAMETER") e: InterruptedException,
        ) {
            false
        } finally {
            try {
                os?.close()
            } catch (e: Exception) {
            }
            try {
                process?.destroy()
            } catch (e: Exception) {
            }
        }
    }

    fun newProcess(cmd: Array<String>): Process? =
        try {
            Runtime.getRuntime().exec(arrayOf("su", "-c", cmd.joinToString(" ") { ShellUtils.quoteArg(it) }))
        } catch (e: Exception) {
            null
        }
}
