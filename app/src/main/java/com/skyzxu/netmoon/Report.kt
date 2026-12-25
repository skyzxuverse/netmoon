package com.skyzxu.netmoon

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun AccessCard() {
    val c = LocalContext.current
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Butuh Akses Penggunaan", "Usage Access needed"), style = MaterialTheme.typography.titleMedium)
            Text(tr("Kalau sakelarnya abu-abu (APK dipasang manual): buka Info aplikasi, menu ⋮, pilih Izinkan setelan terbatas.", "If the switch is greyed out (sideloaded APK): open App info, tap ⋮, choose Allow restricted settings."))
            OutlinedButton(onClick = {
                c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${c.packageName}")))
            }) { Text(tr("Buka Info aplikasi", "Open App info")) }
            Button(onClick = { c.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) {
                Text(tr("Buka Akses Penggunaan", "Open Usage Access"))
            }
        }
    }
}

@Composable
private fun Line(label: String, wifi: String, mobile: String, total: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        listOf(label, wifi, mobile, total).forEachIndexed { i, t ->
            Text(t, Modifier.weight(1f), textAlign = if (i == 0) TextAlign.Start else TextAlign.End)
        }
    }
}

@Composable
fun ReportScreen() {
    val c = LocalContext.current
    var offset by remember { mutableIntStateOf(0) }
    val first = Calendar.getInstance().apply {
        timeInMillis = startOfDay()
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, offset)
    }
    val days by produceState(emptyList<Pair<String, Usage>>(), offset, english) {
        value = emptyList()
        value = withContext(Dispatchers.IO) {
            val cal = first.clone() as Calendar
            val month = cal.get(Calendar.MONTH)
            val format = SimpleDateFormat("d MMM", Locale(if (english) "en" else "id"))
            val list = mutableListOf<Pair<String, Usage>>()
            while (cal.get(Calendar.MONTH) == month && cal.timeInMillis <= System.currentTimeMillis()) {
                val start = cal.timeInMillis
                val label = format.format(cal.time)
                cal.add(Calendar.DAY_OF_MONTH, 1)
                list.add(label to queryUsage(c, start, cal.timeInMillis))
            }
            list.reversed()
        }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton({ offset-- }) { Text("‹", style = MaterialTheme.typography.headlineMedium) }
            Text(SimpleDateFormat("MMMM yyyy", Locale(if (english) "en" else "id")).format(first.time),
                Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge)
            TextButton({ offset++ }, enabled = offset < 0) { Text("›", style = MaterialTheme.typography.headlineMedium) }
        }
        if (!hasUsageAccess(c)) AccessCard() else {
            val wifi = days.sumOf { it.second.wifi }
            val mobile = days.sumOf { it.second.mobile }
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(tr("Total ${formatBytes(wifi + mobile)}", "Total ${formatBytes(wifi + mobile)}"), style = MaterialTheme.typography.headlineSmall)
                    Text(tr("Wi-Fi ${formatBytes(wifi)} · Seluler ${formatBytes(mobile)}", "Wi-Fi ${formatBytes(wifi)} · Mobile ${formatBytes(mobile)}"))
                }
            }
            Line(tr("Tanggal", "Date"), "Wi-Fi", tr("Seluler", "Mobile"), "Total")
            HorizontalDivider()
            LazyColumn {
                items(days) { (date, u) ->
                    Line(date, formatBytes(u.wifi), formatBytes(u.mobile), formatBytes(u.wifi + u.mobile))
                }
            }
        }
    }
}
