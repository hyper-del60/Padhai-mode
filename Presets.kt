package com.padhai.mode

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Ek tap me duration + strict + Pomodoro set karo. "Mine" me apni current setting save hoti hai. */
@Composable
fun PresetsRow(minutes: Int, strict: Boolean, pomo: Int, apply: (Int, Boolean, Int) -> Unit) {
    val ctx = LocalContext.current
    var mine by remember { mutableStateOf(Prefs.preset(ctx)) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Quick presets", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { apply(60, false, 1) }) { Text("Study") }
            OutlinedButton(onClick = { apply(120, true, 4) }) { Text("Exam") }
            OutlinedButton(onClick = { apply(45, false, 1) }) { Text("Revision") }
            OutlinedButton(onClick = { apply(25, true, 0) }) { Text("Sprint") }
            mine?.let { (m, s, p) -> OutlinedButton(onClick = { apply(m, s, p) }) { Text("Mine") } }
            TextButton(onClick = {
                Prefs.setPreset(ctx, minutes, strict, pomo)
                mine = Triple(minutes, strict, pomo)
                Toast.makeText(ctx, "Saved as Mine", Toast.LENGTH_SHORT).show()
            }) { Text("Save as Mine") }
        }
    }
}
