package com.skyzxu.netmoon

import android.Manifest
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.net.HttpURLConnection
import java.net.URL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Root() {
    var tab by remember { mutableIntStateOf(0) }
    var settings by remember { mutableStateOf(false) }
    BackHandler(settings) { settings = false }
    val tabs = listOf(tr("Kecepatan", "Speed") to Icons.Filled.Home, "Speed test" to Icons.Filled.PlayArrow,
        tr("Aplikasi", "Apps") to Icons.Filled.List, tr("Laporan", "Report") to Icons.Filled.DateRange)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (settings) tr("Pengaturan", "Settings") else "NetMoon") },
                navigationIcon = {
                    if (settings) IconButton({ settings = false }) { Icon(Icons.Filled.ArrowBack, tr("Kembali", "Back")) }
                },
                actions = {
                    if (!settings) IconButton({ settings = true }) { Icon(Icons.Filled.Settings, tr("Pengaturan", "Settings")) }
                })
        },
        bottomBar = {
            if (!settings) NavigationBar {
                tabs.forEachIndexed { i, (name, icon) ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i },
                        icon = { Icon(icon, null) }, label = { Text(name) })
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).consumeWindowInsets(pad)) {
            if (settings) SettingsScreen() else when (tab) {
                0 -> App()
                1 -> SpeedTest()
                2 -> TopApps()
                else -> ReportScreen()
            }
        }
    }
}

@Composable
fun NotificationSwitch() {
    val c = LocalContext.current
    var on by remember { mutableStateOf(SpeedService.running) }
    fun start() {
        c.startForegroundService(Intent(c, SpeedService::class.java))
        on = true
        prefs(c).edit().putBoolean("notifOn", true).apply()
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) start()
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(tr("Notifikasi kecepatan", "Speed notification"), Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = {
            if (!it) { c.stopService(Intent(c, SpeedService::class.java)); on = false; prefs(c).edit().putBoolean("notifOn", false).apply() }
            else if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            else start()
        })
    }
}

private fun open(path: String) =
    (URL("https://speed.cloudflare.com/$path").openConnection() as HttpURLConnection).apply {
        connectTimeout = 10000; readTimeout = 10000
    }

private fun mbps(bytes: Long, ms: Long) = "%.1f Mbps".format(bytes * 8.0 / ms.coerceAtLeast(1) / 1000)

private fun ping(): String {
    fun once(): Long {
        val t = SystemClock.elapsedRealtime()
        open("__down?bytes=0").inputStream.use { it.readBytes() }
        return SystemClock.elapsedRealtime() - t
    }
    once()
    return "${List(3) { once() }.min()} ms"
}

private fun download(): String {
    val buf = ByteArray(65536)
    var total = 0L
    val t = SystemClock.elapsedRealtime()
    open("__down?bytes=25000000").inputStream.use {
        while (SystemClock.elapsedRealtime() - t < 10000) {
            val n = it.read(buf)
            if (n < 0) break
            total += n
        }
    }
    return mbps(total, SystemClock.elapsedRealtime() - t)
}

private fun upload(): String {
    val data = ByteArray(5_000_000)
    val con = open("__up")
    con.requestMethod = "POST"
    con.doOutput = true
    con.setFixedLengthStreamingMode(data.size)
    val t = SystemClock.elapsedRealtime()
    con.outputStream.use { it.write(data) }
    check(con.responseCode == 200)
    return mbps(data.size.toLong(), SystemClock.elapsedRealtime() - t)
}

@Composable
fun SpeedTest() {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf(listOf("-", "-", "-")) }
    var error by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        listOf("Ping", "Download", "Upload").forEachIndexed { i, name ->
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Text(name)
                    Text(results[i], style = MaterialTheme.typography.headlineLarge)
                }
            }
        }
        Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
            busy = true; error = ""; results = listOf("-", "-", "-")
            scope.launch {
                try {
                    listOf(::ping, ::download, ::upload).forEachIndexed { i, test ->
                        val value = withContext(Dispatchers.IO) { test() }
                        results = results.toMutableList().also { it[i] = value }
                    }
                } catch (e: CancellationException) { throw e
                } catch (e: Exception) { error = tr("Tes gagal, cek koneksi lalu coba lagi", "Test failed, check your connection and retry") }
                busy = false
            }
        }) { Text(if (busy) tr("Sedang mengetes...", "Testing...") else tr("Mulai tes", "Start test")) }
        Text(tr("Satu kali tes memakai sampai sekitar 30 MB kuota.", "One test uses up to about 30 MB of data."))
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
    }
}

private fun appUsage(c: Context, type: Int, start: Long): List<Pair<String, Long>> {
    val totals = mutableMapOf<Int, Long>()
    val stats = c.getSystemService(NetworkStatsManager::class.java)
        .querySummary(type, null, start, System.currentTimeMillis())
    val b = NetworkStats.Bucket()
    while (stats.hasNextBucket()) {
        stats.getNextBucket(b)
        totals[b.uid] = (totals[b.uid] ?: 0L) + b.rxBytes + b.txBytes
    }
    stats.close()
    val pm = c.packageManager
    return totals.entries.sortedByDescending { it.value }.take(20).map { (uid, bytes) ->
        val name = when (uid) {
            NetworkStats.Bucket.UID_TETHERING -> "Tethering"
            NetworkStats.Bucket.UID_REMOVED -> "Aplikasi terhapus"
            1000 -> "Sistem Android"
            else -> pm.getPackagesForUid(uid)?.firstOrNull()?.let {
                pm.getApplicationLabel(pm.getApplicationInfo(it, 0)).toString()
            } ?: "UID $uid"
        }
        name to bytes
    }
}

@Suppress("DEPRECATION")
@Composable
fun TopApps() {
    val c = LocalContext.current
    var mobile by remember { mutableStateOf(true) }
    var monthly by remember { mutableStateOf(false) }
    var list by remember { mutableStateOf<List<Pair<String, Long>>?>(null) }
    LaunchedEffect(mobile, monthly) {
        list = null
        list = withContext(Dispatchers.IO) {
            try {
                appUsage(c, if (mobile) ConnectivityManager.TYPE_MOBILE else ConnectivityManager.TYPE_WIFI,
                    if (monthly) startOfMonth(c) else startOfDay())
            } catch (e: Exception) { emptyList() }
        }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
        Text(tr("Boros kuota", "Top data users"), style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(mobile, { mobile = true }, { Text(tr("Seluler", "Mobile")) })
            FilterChip(!mobile, { mobile = false }, { Text("Wi-Fi") })
            FilterChip(monthly, { monthly = !monthly }, { Text(tr("Bulan ini", "This month")) })
        }
        val data = list
        if (data == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        else if (data.isEmpty()) Text(tr("Belum ada data. Pastikan Akses Penggunaan sudah aktif di tab Monitor.", "No data yet. Make sure Usage Access is on."))
        else LazyColumn {
            items(data) { (name, bytes) ->
                ListItem(headlineContent = { Text(name) }, trailingContent = { Text(formatBytes(bytes)) })
            }
        }
    }
}
