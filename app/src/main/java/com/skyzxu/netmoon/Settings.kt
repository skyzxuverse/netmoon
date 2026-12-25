package com.skyzxu.netmoon

import android.content.Context
import androidx.compose.foundation.clickable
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
        var theme by remember { mutableIntStateOf(themeMode) }
        ChoiceSetting(tr("Tema", "Theme"),
            listOf(tr("Ikuti sistem", "Follow system"), tr("Terang", "Light"), tr("Gelap", "Dark")), theme) {
            theme = it
            themeMode = it
            prefs(c).edit().putInt("theme", it).apply()
        }
        var lang by remember { mutableIntStateOf(prefs(c).getInt("lang", 0)) }
        ChoiceSetting(tr("Bahasa", "Language"),
            listOf(tr("Ikuti sistem", "Follow system"), "Indonesia", "English"), lang) {
            lang = it
            prefs(c).edit().putInt("lang", it).apply()
            loadLang(c)
        }
        Text(tr("Notifikasi", "Notifications"), style = MaterialTheme.typography.titleMedium)
        NotificationSwitch()
        PrefSwitch(tr("Angka kecepatan di status bar", "Speed number in status bar"), "statusNumber")
        StatusModeItem()
        PrefSwitch(tr("Tampilkan upload di panel", "Show upload in panel"), "showUpload")
        PrefSwitch(tr("Pemakaian data hari ini", "Today's data usage"), "showUsage")
        PrefSwitch(tr("Ringkas saat offline", "Compact when offline"), "hideOffline", false)
        PrefSwitch(tr("Nyala otomatis setelah restart", "Start after reboot"), "autoStart", false)
        PrefSwitch(tr("Satuan Mbps (bukan MB/s)", "Use Mbps instead of MB/s"), "mbps", false)
        Text(tr("Kuota", "Data limit"), style = MaterialTheme.typography.titleMedium)
        PrefSwitch(tr("Peringatan di 80% dan 100%", "Warn at 80% and 100%"), "quotaAlert")
        var day by remember { mutableStateOf(prefs(c).getInt("resetDay", 1).toString()) }
        OutlinedTextField(day, {
            day = it.filter(Char::isDigit).take(2)
            day.toIntOrNull()?.takeIf { d -> d in 1..31 }?.let { d ->
                prefs(c).edit().putInt("resetDay", d).apply()
            }
        }, label = { Text(tr("Tanggal reset kuota (1-31)", "Limit reset day (1-31)")) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        Text(tr("Peringatan kuota jalan kalau notifikasi kecepatan aktif.", "Warnings need the speed notification on."),
            style = MaterialTheme.typography.bodySmall)
        Text(tr("Pemakaian data butuh Akses Penggunaan (aktifkan di tab Monitor).", "Data usage needs Usage Access."),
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
    val options = listOf(tr("Download saja", "Download only"), tr("Upload saja", "Upload only"), tr("Upload dan Download", "Upload and download"))
    var mode by remember { mutableIntStateOf(prefs(c).getInt("statusMode", 0)) }
    var open by remember { mutableStateOf(false) }
    OutlinedButton({ open = true }, Modifier.fillMaxWidth()) { Text(tr("Status bar: ${options[mode]}", "Status bar: ${options[mode]}")) }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        confirmButton = { TextButton({ open = false }) { Text(tr("Batal", "Cancel")) } },
        title = { Text(tr("Kecepatan di status bar", "Status bar speed")) },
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

@Composable
private fun ChoiceSetting(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ElevatedCard(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(options[selected], color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        confirmButton = { TextButton({ open = false }) { Text(tr("Batal", "Cancel")) } },
        title = { Text(title) },
        text = {
            Column {
                options.forEachIndexed { i, name ->
                    Row(Modifier.fillMaxWidth().clickable { onSelect(i); open = false },
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected == i, { onSelect(i); open = false })
                        Text(name)
                    }
                }
            }
        })
}
