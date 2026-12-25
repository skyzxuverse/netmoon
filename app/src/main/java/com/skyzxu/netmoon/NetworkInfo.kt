package com.skyzxu.netmoon

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class IpInfo(val ip: String, val type: String, val location: String, val provider: String)

// disimpan di sini supaya tidak hilang saat pindah tab
private var lastInfo by mutableStateOf<IpInfo?>(null)

private fun fetchIpInfo(): IpInfo {
    val con = URL("https://ipwho.is/").openConnection() as HttpURLConnection
    con.connectTimeout = 10000
    con.readTimeout = 10000
    con.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) NetMoon")
    con.setRequestProperty("Accept", "application/json")
    check(con.responseCode == 200) { "HTTP ${con.responseCode}" }
    val json = JSONObject(con.inputStream.bufferedReader().use { it.readText() })
    check(json.optBoolean("success")) { json.optString("message", "ditolak server") }
    val net = json.getJSONObject("connection")
    val location = listOf("city", "region", "country")
        .map { json.optString(it) }.filter { it.isNotBlank() }.joinToString(", ")
    return IpInfo(
        json.getString("ip"), json.optString("type"), location,
        "${net.optString("isp")} (${net.optString("asn")}) ${net.optString("domain")}"
    )
}

@Composable
fun NetworkInfoCard() {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    fun load() {
        busy = true
        error = ""
        scope.launch {
            try {
                lastInfo = withContext(Dispatchers.IO) { fetchIpInfo() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: e.javaClass.simpleName
            }
            busy = false
        }
    }
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Info jaringan", "Network info"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (busy) CircularProgressIndicator(Modifier.size(24.dp))
                else if (lastInfo != null) IconButton(onClick = { load() }) {
                    Icon(Icons.Filled.Refresh, "Refresh")
                }
            }
            val info = lastInfo
            if (info != null) {
                Text("IP address: ${info.ip} (${info.type})")
                Text(tr("Lokasi: ${info.location}", "Location: ${info.location}"))
                Text("Provider: ${info.provider}")
            } else if (!busy) {
                Button(onClick = { load() }) { Text(tr("Cek", "Check")) }
            }
            if (error.isNotEmpty()) Text(tr("Gagal cek: $error", "Check failed: $error"), color = MaterialTheme.colorScheme.error)
        }
    }
}
