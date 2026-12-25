package com.skyzxu.netmoon

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun TodayRing(usage: Usage) {
    val total = usage.mobile + usage.wifi
    val wifiColor = MaterialTheme.colorScheme.primary
    val mobileColor = MaterialTheme.colorScheme.tertiary
    val empty = MaterialTheme.colorScheme.outlineVariant
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(tr("Penggunaan hari ini", "Today's usage"), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))
            Box(Modifier.size(180.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                    val stroke = Stroke(18.dp.toPx())
                    val wifi = if (total > 0) 360f * usage.wifi / total else 0f
                    drawArc(if (total > 0) mobileColor else empty, 0f, 360f, false, style = stroke)
                    drawArc(wifiColor, -90f, wifi, false, style = stroke)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Total")
                    Text(formatBytes(total), style = MaterialTheme.typography.headlineSmall)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("\u25CF Wi-Fi ${formatBytes(usage.wifi)}", color = wifiColor)
            Text("\u25CF " + tr("Seluler", "Mobile") + " ${formatBytes(usage.mobile)}", color = mobileColor)
        }
    }
}
