package com.skyzxu.netmoon

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.*
import android.graphics.drawable.Icon
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.*

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        val p = prefs(c)
        if (intent.action == Intent.ACTION_BOOT_COMPLETED &&
            p.getBoolean("autoStart", false) && p.getBoolean("notifOn", false)
        ) c.startForegroundService(Intent(c, SpeedService::class.java))
    }
}

class SpeedService : Service() {
    companion object { var running = false }
    private val handler = Handler(Looper.getMainLooper())
    private var rx = 0L
    private var tx = 0L
    private var usage = ""
    private var count = 0
    private val manager get() = getSystemService(NotificationManager::class.java)

    private fun online(): Boolean {
        val cm = getSystemService(ConnectivityManager::class.java)
        return cm.getNetworkCapabilities(cm.activeNetwork)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }

    private fun speedIcon(down: Long, up: Long): Icon {
        fun split(v: Long): Pair<String, String> {
            val (n, unit) = formatSpeed(this, v).split(" ")
            return (if (n.length > 3) n.substringBefore(".") else n) to unit
        }
        val mode = prefs(this).getInt("statusMode", 0)
        val lines = if (mode == 2) listOf(up, down).mapIndexed { i, v ->
            val (n, unit) = split(v)
            (if (i == 0) "↑" else "↓") + n + unit.take(1)
        } else split(if (mode == 1) up else down).toList()
        val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        val canvas = Canvas(bmp)
        lines.forEachIndexed { i, line ->
            paint.textSize = if (i == 0 && mode != 2) 56f else 40f
            paint.textScaleX = minOf(1f, 96f / paint.measureText(line))
            canvas.drawText(line, 48f, if (i == 0) 48f else 90f, paint)
        }
        return Icon.createWithBitmap(bmp)
    }

    private fun build(title: String, speed: Long = 0, upload: Long = 0, idle: Boolean = false): Notification {
        val p = prefs(this)
        val b = Notification.Builder(this, if (idle) "idle" else "priority")
            .setContentTitle(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(PendingIntent.getActivity(this, 0,
                Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        if (!idle && p.getBoolean("statusNumber", true)) b.setSmallIcon(speedIcon(speed, upload))
        else b.setSmallIcon(R.drawable.ic_moon)
        if (p.getBoolean("showUsage", true) && usage.isNotEmpty()) b.setContentText(usage)
        return b.build()
    }

    private fun checkUsage() {
        if (!hasUsageAccess(this)) return
        val today = queryUsage(this, startOfDay())
        usage = tr("Hari ini: Seluler ${formatBytes(today.mobile)} · Wi-Fi ${formatBytes(today.wifi)}", "Today: Mobile ${formatBytes(today.mobile)} · Wi-Fi ${formatBytes(today.wifi)}")
        val p = prefs(this)
        val gb = p.getString("quota", "")?.replace(',', '.')?.toDoubleOrNull() ?: return
        if (gb <= 0 || !p.getBoolean("quotaAlert", true)) return
        val start = startOfMonth(this)
        val percent = queryUsage(this, start).mobile * 100 / (gb * 1024 * 1024 * 1024)
        val level = if (percent >= 100) 100 else if (percent >= 80) 80 else return
        val key = "$start:$gb:$level"
        if (p.getString("warned", "") == key) return
        p.edit().putString("warned", key).apply()
        manager.notify(2, Notification.Builder(this, "quota")
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle(tr("Kuota seluler sudah $level%", "Mobile data at $level%"))
            .setContentText(tr("Cek pemakaian di NetMoon", "Check your usage in NetMoon"))
            .build())
    }

    private val tick = object : Runnable {
        override fun run() {
            val r = TrafficStats.getTotalRxBytes()
            val t = TrafficStats.getTotalTxBytes()
            if (count++ % 10 == 0) checkUsage()
            val p = prefs(this@SpeedService)
            val note = if (p.getBoolean("hideOffline", false) && !online())
                build(tr("Tidak ada internet", "No internet"), idle = true)
            else {
                var title = "↓ ${formatSpeed(this@SpeedService, r - rx)}"
                if (p.getBoolean("showUpload", true)) title += "   ↑ ${formatSpeed(this@SpeedService, t - tx)}"
                build(title, r - rx, t - tx)
            }
            manager.notify(1, note)
            rx = r; tx = t
            handler.postDelayed(this, 1000)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        loadLang(this)
        listOf(
            NotificationChannel("priority", "Kecepatan (prioritas)", NotificationManager.IMPORTANCE_HIGH)
                .apply { setSound(null, null); enableVibration(false) },
            NotificationChannel("idle", "Saat offline", NotificationManager.IMPORTANCE_MIN),
            NotificationChannel("quota", "Peringatan kuota", NotificationManager.IMPORTANCE_HIGH)
        ).forEach { manager.createNotificationChannel(it) }
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, build(tr("Mengukur...", "Measuring...")), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else startForeground(1, build(tr("Mengukur...", "Measuring...")))
        rx = TrafficStats.getTotalRxBytes()
        tx = TrafficStats.getTotalTxBytes()
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, 1000)
        running = true
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        running = false
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
