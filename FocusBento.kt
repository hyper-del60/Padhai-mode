package com.padhai.mode

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun clock(ms: Long): String {
    val m = ms / 60_000L
    return if (m < 60) "${m}m" else if (m < 600) "${m / 60}h ${m % 60}m" else "${m / 60}h"
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier, sub: String? = null, onClick: () -> Unit) {
    Column(modifier.dsCard().clickable(onClick = onClick).padding(4.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Text(label, fontSize = 12.sp, color = Ds.Muted, maxLines = 1)
        Text(value, Modifier.padding(top = 4.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ds.Ink, maxLines = 1)
        if (sub != null) Text(sub, fontSize = 12.sp, color = Ds.Muted)
    }
}

@Composable
private fun PresetItem(name: String, onClick: () -> Unit) {
    Text(
        "• $name", Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ds.Ink, textAlign = TextAlign.Center, maxLines = 1
    )
}

/** Focus page ka bento grid. */
@Composable
fun FocusBento(
    profile: String, minutes: Int, todayMs: Long, monthMs: Long, streak: Int, pomodoro: Int, strict: Boolean, showPresets: Boolean,
    onStart: () -> Unit, onSession: () -> Unit, onStats: () -> Unit, onPomodoro: () -> Unit, onStrict: () -> Unit,
    onPreset: (Int, Boolean, Int) -> Unit
) {
    val gap = Arrangement.spacedBy(12.dp)
    val full = Modifier.fillMaxWidth()
    Column(full, gap) {
        Row(full.height(200.dp), gap) {
            val shape = RoundedCornerShape(24.dp)
            Column(
                Modifier.weight(1f).fillMaxHeight().tilt().lift(shape, 18.dp).clip(shape)
                    .background(Brush.linearGradient(listOf(tc(0xFF8B3DF5), tc(0xFF4C1D95))))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), shape).clickable(onClick = onStart).padding(6.dp),
                Arrangement.Center, Alignment.CenterHorizontally
            ) {
                Text(profile, fontSize = 13.sp, color = Color.White.copy(alpha = 0.8f), maxLines = 1)
                Text("$minutes min", Modifier.padding(vertical = 12.dp), fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                Text(
                    "Start studying  ›", Modifier.clip(CircleShape).background(Color.White).padding(horizontal = 12.dp, vertical = 8.dp),
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = tc(0xFF4C1D95), maxLines = 1
                )
            }
            Column(Modifier.weight(1f).fillMaxHeight(), gap) {
                Tile("Today", clock(todayMs), full.weight(1f), onClick = onStats)
                Row(full.weight(1f), gap) {
                    Tile("Streak", "$streak days", Modifier.weight(1f).fillMaxHeight(), onClick = onStats)
                    Tile("This month", clock(monthMs), Modifier.weight(1f).fillMaxHeight(), onClick = onStats)
                }
            }
        }
        Row(full.height(200.dp), gap) {
            Tile(
                "Pomodoro", pomoLabel(pomodoro).removeSuffix(" min").replace(" ", ""), Modifier.weight(0.8f).fillMaxHeight(),
                if (pomoLabel(pomodoro).endsWith("min")) "min" else null, onPomodoro
            )
            Column(Modifier.weight(1.6f).fillMaxHeight(), gap) {
                Tile("Session", "$minutes min", full.weight(1f), onClick = onSession)
                Tile("Strict mode", if (strict) "ON  •" else "OFF", full.weight(1f), onClick = onStrict)
            }
            if (showPresets) Column(Modifier.weight(0.8f).fillMaxHeight().dsCard().padding(4.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                Text("Presets", fontSize = 12.sp, color = Ds.Muted)
                PresetItem("Study") { onPreset(60, false, 1) }
                PresetItem("Exam") { onPreset(120, true, 4) }
                PresetItem("Sprint") { onPreset(25, true, 0) }
            }
        }
    }
}
