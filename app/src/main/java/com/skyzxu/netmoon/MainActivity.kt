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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
            MaterialTheme(colorScheme = colors, typography = appTypography(this)) { Root() }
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
                rx = newRx; tx = newTx; time = now
            }
        }
    }

    Scaffold { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("NetMoon", style = MaterialTheme.typography.headlineMedium)
            ElevatedCard(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text("Download")
                    Text("${formatSpeed(context, down)}", style = MaterialTheme.typography.displayMedium)
                    Text("Upload ${formatSpeed(context, up)}", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(16.dp))
                    SpeedGraph(history)
                }
            }
            NetworkInfoCard()
            if (!allowed) {
                Text("Untuk melihat pemakaian kuota, aktifkan Akses Penggunaan buat NetMoon.")
                Button(onClick = {
                    context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                }) { Text("Buka pengaturan") }
            } else {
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
}

@Composable
fun SpeedGraph(values: List<Long>) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(80.dp)) {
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
