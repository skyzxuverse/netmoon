package com.skyzxu.netmoon

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.TrafficStats
import android.os.*

class SpeedService : Service() {
    companion object { var running = false }
    private val handler = Handler(Looper.getMainLooper())
    private var rx = 0L
    private var tx = 0L

    private fun build(text: String) = Notification.Builder(this, "speed")
        .setSmallIcon(R.drawable.ic_moon)
        .setContentTitle(text)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setContentIntent(PendingIntent.getActivity(this, 0,
            Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        .build()

    private val tick = object : Runnable {
        override fun run() {
            val r = TrafficStats.getTotalRxBytes()
            val t = TrafficStats.getTotalTxBytes()
            getSystemService(NotificationManager::class.java).notify(1,
                build("↓ ${formatBytes(r - rx)}/s   ↑ ${formatBytes(t - tx)}/s"))
            rx = r; tx = t
            handler.postDelayed(this, 1000)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("speed", "Kecepatan", NotificationManager.IMPORTANCE_LOW))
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
