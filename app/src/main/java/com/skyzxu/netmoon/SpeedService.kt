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

    private fun speedIcon(speed: Long): Icon {
        val (number, unit) = formatSpeed(this, speed).split(" ")
        val short = if (number.length > 3) number.substringBefore(".") else number
        val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        val canvas = Canvas(bmp)
        paint.textSize = if (short.length > 3) 44f else 56f
        canvas.drawText(short, 48f, 52f, paint)
        paint.textSize = 34f
        canvas.drawText(unit, 48f, 92f, paint)
        return Icon.createWithBitmap(bmp)
    }

    private fun build(title: String, speed: Long = 0, idle: Boolean = false): Notification {
        val p = prefs(this)
        val b = Notification.Builder(this, if (idle) "idle" else "speed")
            .setContentTitle(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(PendingIntent.getActivity(this, 0,
                Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        if (!idle && p.getBoolean("statusNumber", true)) b.setSmallIcon(speedIcon(speed))
        else b.setSmallIcon(R.drawable.ic_moon)
        if (p.getBoolean("showUsage", true) && usage.isNotEmpty()) b.setContentText(usage)
        return b.build()
    }

    private fun checkUsage() {
        if (!hasUsageAccess(this)) return
        val today = queryUsage(this, startOfDay())
        usage = "Hari ini: Seluler ${formatBytes(today.mobile)} · Wi-Fi ${formatBytes(today.wifi)}"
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
            .setContentTitle("Kuota seluler sudah $level%")
            .setContentText("Cek pemakaian di NetMoon")
            .build())
    }

    private val tick = object : Runnable {
        override fun run() {
            val r = TrafficStats.getTotalRxBytes()
            val t = TrafficStats.getTotalTxBytes()
            if (count++ % 10 == 0) checkUsage()
            val p = prefs(this@SpeedService)
            val note = if (p.getBoolean("hideOffline", false) && !online())
                build("Tidak ada internet", idle = true)
            else {
                var title = "↓ ${formatSpeed(this@SpeedService, r - rx)}"
                if (p.getBoolean("showUpload", true)) title += "   ↑ ${formatSpeed(this@SpeedService, t - tx)}"
                build(title, r - rx)
            }
            manager.notify(1, note)
            rx = r; tx = t
            handler.postDelayed(this, 1000)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        listOf(
            NotificationChannel("speed", "Kecepatan", NotificationManager.IMPORTANCE_LOW),
            NotificationChannel("idle", "Saat offline", NotificationManager.IMPORTANCE_MIN),
            NotificationChannel("quota", "Peringatan kuota", NotificationManager.IMPORTANCE_HIGH)
        ).forEach { manager.createNotificationChannel(it) }
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, build("Mengukur..."), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else startForeground(1, build("Mengukur..."))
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
