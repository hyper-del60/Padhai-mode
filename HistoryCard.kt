package com.padhai.mode

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

private fun fmtMin(ms: Long): String {
    val m = ms / 60_000L
    return if (m < 60) "${m}m" else "${m / 60}h ${m % 60}m"
}

/** Pichhle 7 din ka padhai time (bar chart), hafte ka total aur sabse achha din. */
@Composable
fun HistoryCard() {
    val ctx = LocalContext.current
    val labels = listOf("S", "M", "T", "W", "T", "F", "S")
    val days = remember {
        (6 downTo 0).map { d ->
            val from = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -d)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val to = (from.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
            Triple(labels[from.get(Calendar.DAY_OF_WEEK) - 1], Prefs.studiedMs(ctx, from.timeInMillis, to.timeInMillis), d)
        }
    }
    val max = days.maxOf { it.second }
    val best = days.maxByOrNull { it.second }
    NexoCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Last 7 days", fontSize = themed(16, 18).sp, fontWeight = FontWeight.SemiBold)
            Row((if (Design.isNew) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().nexoTile(10.dp)).height(140.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                days.forEach { (label, ms, d) ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Text(if (ms == 0L) "" else fmtMin(ms), fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        Spacer(Modifier.height(2.dp))
                        val h = if (max == 0L) 4f else 4f + 64f * ms / max
                        Box(
                            Modifier.fillMaxWidth().height(h.dp).clip(RoundedCornerShape(10.dp))
                                .background(if (d == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Text(
                "This week: " + fmtMin(days.sumOf { it.second }) + (if (best != null && best.second > 0L) "  \u2022  Best day: " + fmtMin(best.second) else ""),
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Kaun se apps sabse zyada kholne ki koshish hui (block hue). */
@Composable
fun TemptationCard() {
    val ctx = LocalContext.current
    var top by remember { mutableStateOf(Prefs.temptTop(ctx, 5)) }
    NexoCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Most tried apps", fontSize = themed(16, 18).sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (top.isNotEmpty()) TextButton(onClick = { Prefs.clearTempt(ctx); top = emptyList() }) { Text("Clear") }
            }
            if (top.isEmpty()) {
                Text("Nothing blocked yet.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            top.forEach { (pkg, n) ->
                val name = try {
                    ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString()
                } catch (e: Exception) { pkg }
                Row(Modifier.fillMaxWidth().nexoTile(), verticalAlignment = Alignment.CenterVertically) {
                    if (Design.isNew) {
                        AppIcon(pkg, 32.dp)
                        Spacer(Modifier.width(12.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(if (pkg == "com.coloros.smartsidebar") "Smart Sidebar" else name)
                        // Package ka naam (com.xyz) user ke kaam ka nahi.
                        if (!Design.isNew) Text(pkg, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(if (!Design.isNew) "\u00d7$n" else if (n == 1) "1 try" else "$n tries", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
