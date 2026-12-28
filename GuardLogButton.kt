package com.padhai.mode

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Blocker ne kya kiya uski list: ALLOW / BLOCK / SKIP aur kitne millisecond me. Copy karke bhej sakte ho. */
@Composable
fun GuardLogButton(label: String = "Guard log") {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    var lines by remember { mutableStateOf(emptyList<String>()) }
    TextButton(onClick = { lines = GuardLog.all(); open = true }) { Text(label, fontSize = 13.sp) }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Guard log (newest first)") },
            text = {
                if (lines.isEmpty()) {
                    Text("Abhi kuch nahi. Session chalao, phir yahan dekho.", fontSize = 13.sp)
                } else {
                    LazyColumn(Modifier.heightIn(max = 420.dp)) {
                        items(lines) { Text(it, fontSize = 11.sp, fontFamily = FontFamily.Monospace) }
                    }
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = { GuardLog.clear(); lines = emptyList() }) { Text("Clear") }
                    TextButton(onClick = {
                        val cm = ctx.getSystemService(ClipboardManager::class.java)
                        cm.setPrimaryClip(ClipData.newPlainText("guard log", lines.joinToString("\n")))
                        Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
                    }) { Text("Copy") }
                    TextButton(onClick = { open = false }) { Text("Close") }
                }
            }
        )
    }
}
