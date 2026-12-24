package com.sameerasw.essentials.utils

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.util.Log
import org.lsposed.hiddenapibypass.HiddenApiBypass

object HotspotReader {
    private const val TAG = "HotspotReader"

    fun isEnabled(context: Context): Boolean = try {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        HiddenApiBypass.invoke(WifiManager::class.java, wifi, "isWifiApEnabled") as? Boolean ?: false
    } catch (_: Exception) {
        false
    }

    fun clientCount(context: Context): Int? {
        if (!ShellUtils.isAvailable(context) || !ShellUtils.hasPermission(context)) return null
        val dump = ShellUtils.runCommandWithOutput(context, "dumpsys tethering", notifyOnError = false) ?: return null
        return TetheringDump.clientCount(dump)
    }

    fun tetheredBytes(context: Context, since: Long): Long? {
        if (!PermissionUtils.hasUsageStatsPermission(context)) return null
        return try {
            val stats = context.getSystemService(NetworkStatsManager::class.java)
            val now = System.currentTimeMillis()
            // Mobile covers the usual case; Wi-Fi covers Pixels sharing a Wi-Fi connection.
            listOf(ConnectivityManager.TYPE_MOBILE, ConnectivityManager.TYPE_WIFI).sumOf { type ->
                stats.queryDetailsForUid(type, null, since, now, NetworkStats.Bucket.UID_TETHERING).use { s ->
                    val bucket = NetworkStats.Bucket()
                    var total = 0L
                    while (s.hasNextBucket()) {
                        s.getNextBucket(bucket)
                        total += bucket.rxBytes + bucket.txBytes
                    }
                    total
                }
            }
        } catch (e: Exception) {
            Log.d(TAG, "Tethered bytes query failed", e)
            null
        }
    }
}

object TetheringDump {
    fun clientCount(dump: String): Int? {
        val lines = dump.lineSequence().toList()
        val header = lines.indexOfFirst { it.trim() == "Client Information:" }
        if (header < 0) return null
        val body = lines.drop(header + 1).takeWhile { it.trim().startsWith("{") || it.trim() == "<empty>" }
        return body.sumOf { Regex("client: /").findAll(it).count() }
    }
}
