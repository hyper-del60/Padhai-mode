package com.padhai.mode

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

@Composable
private fun ToolRow(label: String, value: String, onClick: (() -> Unit)? = null) {
    val base = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0x14FFFFFF))
    Row(
        (if (onClick != null) base.clickable(onClick = onClick) else base).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), fontSize = 16.sp, color = if (onClick != null) Ds.Ink else Ds.Muted)
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (onClick != null) Ds.Soft else Ds.Ink)
    }
}

@Composable
fun ToolsCard(refresh: () -> Unit) {
    val ctx = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                val root = JSONObject()
                listOf("padhai_prefs", "padhai_schedule").forEach { name ->
                    val o = JSONObject()
                    ctx.getSharedPreferences(name, 0).all.forEach { (k, v) ->
                        o.put(k, if (v is Set<*>) JSONArray(v.toList()) else v)
                    }
                    root.put(name, o)
                }
                ctx.contentResolver.openOutputStream(uri)!!.use { it.write(root.toString(2).toByteArray()) }
            }.isSuccess
            toast(if (ok) "Backup saved" else "Backup failed")
        }
    }
    val version = remember { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }

    val card = if (Design.isNew) Modifier.fillMaxWidth().dsCard() else Modifier.fillMaxWidth().bento(0)
    Column(card.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("TOOLS", fontSize = 13.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold, color = Ds.Muted)
        ToolRow("Export Backup", "JSON ›") { save.launch("nexo-backup.json") }
        ToolRow("Test Strict Block", "Run ›") {
            if (isServiceEnabled(ctx)) confirm = true else toast("Turn on the accessibility service first")
        }
        ToolRow("App Version", "Nexo v$version")
    }

    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Test strict block?") },
        text = { Text("A real strict session starts for 1 minute. You can't stop it early. Open a blocked app to check it.") },
        confirmButton = {
            TextButton(onClick = {
                confirm = false
                Prefs.startSession(ctx, 1, true, 0, minMinutes = 1)
                KeepAliveService.start(ctx)
                refresh()
            }) { Text("Start test") }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
    )
}
