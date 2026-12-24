package com.skyzxu.netmoon

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.Icon
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private fun pinShortcut(c: Context, uri: Uri) {
    try {
        val src = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver, uri)) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = 432f / minOf(info.size.width, info.size.height)
            d.setTargetSize(
                (info.size.width * scale).toInt().coerceAtLeast(432),
                (info.size.height * scale).toInt().coerceAtLeast(432)
            )
        }
        val square = Bitmap.createBitmap(src, (src.width - 432) / 2, (src.height - 432) / 2, 432, 432)
        val manager = c.getSystemService(ShortcutManager::class.java)
        val shortcut = ShortcutInfo.Builder(c, "custom-${System.currentTimeMillis()}")
            .setShortLabel("NetMoon")
            .setIcon(Icon.createWithAdaptiveBitmap(square))
            .setIntent(Intent(c, MainActivity::class.java).setAction(Intent.ACTION_MAIN))
            .build()
        if (!manager.isRequestPinShortcutSupported || !manager.requestPinShortcut(shortcut, null)) {
            Toast.makeText(c, "Launcher ini tidak mendukung pin shortcut", Toast.LENGTH_LONG).show()
        }
    } catch (e: Exception) {
        Toast.makeText(c, "Gambar gagal dibuka", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun IconButtonCustom() {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) pinShortcut(context, uri)
    }
    OutlinedButton(onClick = {
        picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
    }) { Text("Pasang ikon custom di layar utama") }
}
