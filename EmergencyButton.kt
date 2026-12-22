package com.padhai.mode

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Strict mode me emergency: koi ek app sirf 1 minute ke liye khulta hai, ek baar me ek hi app. */
@Composable
fun EmergencyButton() {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    var used by remember { mutableStateOf(Prefs.emergencyUsed(ctx)) }
    val apps by produceState<List<AppItem>>(emptyList(), open) {
        if (open) value = loadApps(ctx).filter { !BlockerService.isEscape(it.pkg) }
    }

    OutlinedButton(onClick = { open = true }, enabled = !used, modifier = Modifier.fillMaxWidth()) {
        Text(if (used) "Emergency already used" else "Emergency: open an app for 1 min", fontSize = 13.sp)
    }

    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Emergency (1 minute)") },
            text = {
                Column {
                    Text("Pick one app. It opens for 1 minute, then Strict Mode is back. You can do this only once per session.", fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(apps) { app ->
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    if (!Prefs.startEmergency(ctx, app.pkg)) {
                                        Toast.makeText(ctx, "Emergency already used in this session.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        used = true
                                        BlockerService.startEmergencyTimer(app.pkg)
                                        ctx.packageManager.getLaunchIntentForPackage(app.pkg)?.let { tryStart(ctx, it) }
                                    }
                                    open = false
                                }.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIcon(app.pkg, 32.dp)
                                Spacer(Modifier.width(12.dp))
                                Text(app.label)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Cancel") } }
        )
    }
}
