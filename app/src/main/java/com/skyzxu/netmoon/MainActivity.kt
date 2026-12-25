package com.skyzxu.netmoon

import android.content.Context
import android.content.Intent
import android.net.TrafficStats
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val sessionStart = TrafficStats.getTotalRxBytes() to TrafficStats.getTotalTxBytes()

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sessionStart
        enableEdgeToEdge()
        themeMode = prefs(this).getInt("theme", 0)
        setContent {
            val dark = when (themeMode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
            SideEffect {
                val bars = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                bars.isAppearanceLightStatusBars = !dark
                bars.isAppearanceLightNavigationBars = !dark
            }
            val colors = when {
                Build.VERSION.SDK_INT >= 31 ->
                    if (dark) dynamicDarkColorScheme(this) else dynamicLightColorScheme(this)
                dark -> darkColorScheme()
                else -> lightColorScheme()
            }
            MaterialTheme(colorScheme = colors) { Root() }
        }
    }
}

@Composable
fun App() {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val prefs = remember { context.getSharedPreferences("app", Context.MODE_PRIVATE) }
    var down by remember { mutableLongStateOf(0L) }
    var up by remember { mutableLongStateOf(0L) }
    var history by remember { mutableStateOf(List(60) { 0L }) }
    var upHistory by remember { mutableStateOf(List(60) { 0L }) }
    var sessionDown by remember { mutableLongStateOf(0L) }
    var sessionUp by remember { mutableLongStateOf(0L) }
    var allowed by remember { mutableStateOf(false) }
    var today by remember { mutableStateOf(Usage()) }
    var month by remember { mutableStateOf(Usage()) }
    var quota by rememberSaveable { mutableStateOf(prefs.getString("quota", "") ?: "") }

    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var rx = TrafficStats.getTotalRxBytes()
            var tx = TrafficStats.getTotalTxBytes()
            var time = SystemClock.elapsedRealtime()
            var tick = 0
            while (true) {
                if (tick++ % 5 == 0) {
                    allowed = hasUsageAccess(context)
                    if (allowed) withContext(Dispatchers.IO) {
                        queryUsage(context, startOfDay()) to queryUsage(context, startOfMonth(context))
                    }.let { today = it.first; month = it.second }
                }
                delay(1000)
                val newRx = TrafficStats.getTotalRxBytes()
                val newTx = TrafficStats.getTotalTxBytes()
                val now = SystemClock.elapsedRealtime()
                val ms = (now - time).coerceAtLeast(1)
                down = (newRx - rx).coerceAtLeast(0) * 1000 / ms
                up = (newTx - tx).coerceAtLeast(0) * 1000 / ms
                history = history.drop(1) + down
                upHistory = upHistory.drop(1) + up
                sessionDown = newRx - sessionStart.first
                sessionUp = newTx - sessionStart.second
                rx = newRx; tx = newTx; time = now
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        val downColor = MaterialTheme.colorScheme.primary
        val upColor = MaterialTheme.colorScheme.tertiary
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Row {
                    listOf(Triple("↓ Unduh", down, downColor), Triple("↑ Unggah", up, upColor)).forEach {
                        Column(Modifier.weight(1f)) {
                            Text(it.first, color = it.third)
                            Text(formatSpeed(context, it.second), style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Box {
                    SpeedGraph(history, downColor)
                    SpeedGraph(upHistory, upColor)
                }
                Text("Tiap garis punya skala sendiri, 60 detik terakhir", style = MaterialTheme.typography.bodySmall)
            }
        }
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val total = sessionDown + sessionUp
                Text("Sesi ini", style = MaterialTheme.typography.titleMedium)
                Text(formatBytes(total), style = MaterialTheme.typography.headlineLarge)
                LinearProgressIndicator(
                    progress = { if (total > 0) sessionDown.toFloat() / total else 0f },
                    modifier = Modifier.fillMaxWidth().height(10.dp),
                    color = downColor, trackColor = upColor
                )
                Text("↓ ${formatBytes(sessionDown)}   ↑ ${formatBytes(sessionUp)}")
            }
        }
        NetworkInfoCard()
        if (!allowed) AccessCard() else {
                UsageCard("Hari ini", today)
                UsageCard("Periode ini", month)
                OutlinedTextField(
                    value = quota,
                    onValueChange = {
                        quota = it
                        prefs.edit().putString("quota", it).apply()
                    },
                    label = { Text("Batas kuota seluler per bulan (GB)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val limit = ((quota.replace(',', '.').toDoubleOrNull() ?: 0.0) * 1024 * 1024 * 1024).toLong()
                if (limit > 0) {
                    LinearProgressIndicator(
                        progress = { (month.mobile.toFloat() / limit).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                    )
                    Text(
                        if (month.mobile <= limit) "Sisa ${formatBytes(limit - month.mobile)}"
                        else "Lewat batas ${formatBytes(month.mobile - limit)}"
                    )
                }
        }
    }
}

@Composable
fun SpeedGraph(values: List<Long>, color: androidx.compose.ui.graphics.Color) {
    Canvas(Modifier.fillMaxWidth().height(100.dp)) {
        val max = values.max().coerceAtLeast(1024).toFloat()
        val step = size.width / (values.size - 1)
        fun point(i: Int) = Offset(i * step, size.height * (1 - values[i] / max))
        for (i in 1 until values.size) {
            drawLine(color, point(i - 1), point(i), 3.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
fun UsageCard(title: String, usage: Usage) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(formatBytes(usage.mobile + usage.wifi), style = MaterialTheme.typography.headlineLarge)
            Text("Seluler ${formatBytes(usage.mobile)}")
            Text("Wi-Fi ${formatBytes(usage.wifi)}")
        }
    }
}
