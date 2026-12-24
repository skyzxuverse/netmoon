package com.skyzxu.netmoon

import android.app.AppOpsManager
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.Process
import java.util.Calendar
import java.util.Locale

data class Usage(val mobile: Long = 0, val wifi: Long = 0)

fun hasUsageAccess(c: Context): Boolean {
    val ops = c.getSystemService(AppOpsManager::class.java)
    @Suppress("DEPRECATION")
    val mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
    return mode == AppOpsManager.MODE_ALLOWED
}

fun startOfDay(): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

fun startOfMonth(): Long = Calendar.getInstance().apply {
    timeInMillis = startOfDay(); set(Calendar.DAY_OF_MONTH, 1)
}.timeInMillis

@Suppress("DEPRECATION")
fun queryUsage(c: Context, start: Long): Usage {
    val stats = c.getSystemService(NetworkStatsManager::class.java)
    fun total(type: Int): Long = try {
        val b = stats.querySummaryForDevice(type, null, start, System.currentTimeMillis())
        b.rxBytes + b.txBytes
    } catch (e: Exception) { 0L }
    return Usage(total(ConnectivityManager.TYPE_MOBILE), total(ConnectivityManager.TYPE_WIFI))
}

fun formatBytes(bytes: Long): String {
    val units = listOf("B", "KB", "MB", "GB", "TB")
    var v = bytes.toDouble()
    var i = 0
    while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
    return if (i == 0) "$bytes B" else String.format(Locale.US, "%.1f %s", v, units[i])
}
