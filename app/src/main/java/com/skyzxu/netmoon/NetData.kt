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

fun startOfMonth(c: Context): Long {
    val day = prefs(c).getInt("resetDay", 1)
    val cal = Calendar.getInstance().apply { timeInMillis = startOfDay() }
    fun clamp() = minOf(day, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
    if (cal.get(Calendar.DAY_OF_MONTH) < clamp()) {
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, -1)
    }
    cal.set(Calendar.DAY_OF_MONTH, clamp())
    return cal.timeInMillis
}

@Suppress("DEPRECATION")
fun queryUsage(c: Context, start: Long, end: Long = System.currentTimeMillis()): Usage {
    val stats = c.getSystemService(NetworkStatsManager::class.java)
    fun total(type: Int): Long = try {
        val b = stats.querySummaryForDevice(type, null, start, end)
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

fun formatSpeed(c: Context, bytes: Long): String {
    if (!prefs(c).getBoolean("mbps", false)) return "${formatBytes(bytes)}/s"
    val bits = bytes * 8.0
    return if (bits >= 1_000_000) String.format(Locale.US, "%.1f Mbps", bits / 1_000_000)
    else String.format(Locale.US, "%.0f Kbps", bits / 1000)
}
