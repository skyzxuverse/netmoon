package com.skyzxu.netmoon

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

fun prefs(c: Context) = c.getSharedPreferences("app", Context.MODE_PRIVATE)
var themeMode by mutableIntStateOf(0)

@Composable
fun SettingsScreen() {
    val c = LocalContext.current
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Tema", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Sistem", "Terang", "Gelap").forEachIndexed { i, name ->
                FilterChip(themeMode == i, {
                    themeMode = i
                    prefs(c).edit().putInt("theme", i).apply()
                }, { Text(name) })
            }
        }
        Text("Notifikasi", style = MaterialTheme.typography.titleMedium)
        NotificationSwitch()
        PrefSwitch("Angka kecepatan di status bar", "statusNumber")
        StatusModeItem()
        PrefSwitch("Tampilkan upload di panel", "showUpload")
        PrefSwitch("Pemakaian data hari ini", "showUsage")
        PrefSwitch("Ringkas saat offline", "hideOffline", false)
        PrefSwitch("Nyala otomatis setelah restart", "autoStart", false)
        PrefSwitch("Satuan Mbps (bukan MB/s)", "mbps", false)
        Text("Kuota", style = MaterialTheme.typography.titleMedium)
        PrefSwitch("Peringatan di 80% dan 100%", "quotaAlert")
        var day by remember { mutableStateOf(prefs(c).getInt("resetDay", 1).toString()) }
        OutlinedTextField(day, {
            day = it.filter(Char::isDigit).take(2)
            day.toIntOrNull()?.takeIf { d -> d in 1..31 }?.let { d ->
                prefs(c).edit().putInt("resetDay", d).apply()
            }
        }, label = { Text("Tanggal reset kuota (1-31)") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        Text("Peringatan kuota jalan kalau notifikasi kecepatan aktif.",
            style = MaterialTheme.typography.bodySmall)
        Text("Pemakaian data butuh Akses Penggunaan (aktifkan di tab Monitor).",
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun PrefSwitch(label: String, key: String, initial: Boolean = true) {
    val c = LocalContext.current
    var on by remember { mutableStateOf(prefs(c).getBoolean(key, initial)) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(on, { on = it; prefs(c).edit().putBoolean(key, it).apply() })
    }
}

@Composable
private fun StatusModeItem() {
    val c = LocalContext.current
    val options = listOf("Download saja", "Upload saja", "Upload dan Download")
    var mode by remember { mutableIntStateOf(prefs(c).getInt("statusMode", 0)) }
    var open by remember { mutableStateOf(false) }
    OutlinedButton({ open = true }, Modifier.fillMaxWidth()) { Text("Status bar: ${options[mode]}") }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        confirmButton = { TextButton({ open = false }) { Text("Batal") } },
        title = { Text("Kecepatan di status bar") },
        text = {
            Column {
                options.forEachIndexed { i, name ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(mode == i, {
                            mode = i
                            prefs(c).edit().putInt("statusMode", i).apply()
                            open = false
                        })
                        Text(name)
                    }
                }
            }
        })
}
