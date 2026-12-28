package com.padhai.mode

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

object Design {
    var isNew by mutableStateOf(false)
    fun load(c: android.content.Context) { isNew = Prefs.feature(c, "new_design_v2", true) }
    fun set(c: android.content.Context, on: Boolean) {
        Prefs.setFeature(c, "new_design_v2", on)
        isNew = on
    }
}

private val V = Color(0xFF8B5CF6)
private val Soft = Color(0xFFB9A2FF)
private val Gray = Color(0xFFB4B1C8)

@Composable
fun IconTile(glyph: String) {
    Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(V.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
        if (glyph == "◎") Canvas(Modifier.size(24.dp)) {
            drawCircle(Soft, size.width * 0.45f, style = Stroke(2.5.dp.toPx()))
            drawCircle(Soft, size.width * 0.22f, style = Stroke(2.5.dp.toPx()))
            drawCircle(Soft, size.width * 0.07f)
        } else Text(glyph + "\uFE0E", fontSize = 22.sp, color = Soft)
    }
}

@Composable
fun Waves(modifier: Modifier) {
    Canvas(modifier) {
        for (i in 0..9) {
            val y = size.height * (0.55f + i * 0.04f)
            val p = Path().apply {
                moveTo(0f, y + size.height * 0.2f)
                cubicTo(size.width * 0.35f, y - size.height * 0.5f, size.width * 0.6f, y + size.height * 0.3f, size.width, y - size.height * 0.5f)
            }
            drawPath(p, V.copy(alpha = 0.22f), style = Stroke(1.5.dp.toPx()))
        }
    }
}

@Composable
fun ProgressCards() {
    val ctx = LocalContext.current
    val now = System.currentTimeMillis()
    val monday = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_YEAR, -((get(Calendar.DAY_OF_WEEK) + 5) % 7))
    }.timeInMillis
    val day = 86_400_000L
    val goal = Prefs.goalMinutes(ctx).takeIf { it > 0 } ?: 120
    val today = ((now - monday) / day).toInt().coerceIn(0, 6)
    fun pct(from: Long) = minOf(100L, Prefs.studiedMs(ctx, from, minOf(from + day, now)) * 100 / (goal * 60_000L)).toInt()
    val week = List(7) { pct(monday + it * day) }
    val avg = week.take(today + 1).average().toInt()
    val change = avg - List(today + 1) { pct(monday - 7 * day + it * day) }.average().toInt()

    NexoCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Your Productivity This Week", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$avg%", fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text(
                    (if (change >= 0) "  ↑ +" else "  ↓ ") + "$change%",
                    fontSize = 13.sp, color = if (change >= 0) Color(0xFF34D399) else Color(0xFFF87171)
                )
            }
            Canvas(Modifier.fillMaxWidth().height(90.dp)) {
                val pts = week.mapIndexed { i, v -> Offset(size.width * (i + 0.5f) / 7, size.height * (0.9f - 0.8f * v / 100f)) }
                val path = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    for (i in 1..6) {
                        val a = pts[i - 1]
                        val b = pts[i]
                        val mid = (a.x + b.x) / 2
                        cubicTo(mid, a.y, mid, b.y, b.x, b.y)
                    }
                }
                val fill = Path().apply { addPath(path); lineTo(pts[6].x, size.height); lineTo(pts[0].x, size.height); close() }
                drawPath(fill, Brush.verticalGradient(listOf(V.copy(alpha = 0.35f), Color.Transparent)))
                drawPath(path, V, style = Stroke(3.dp.toPx()))
                pts.forEach { drawCircle(Soft, 4.dp.toPx(), it) }
            }
            Row {
                listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach {
                    Text(it, Modifier.weight(1f), fontSize = 11.sp, color = Gray, textAlign = TextAlign.Center)
                }
            }
        }
    }
    val count = sessions(ctx).count { it.first in monday..now }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(
            Triple("✓", "Focus Sessions", "$count"),
            Triple("◷", "Total Focus Time", hm(Prefs.studiedMs(ctx, monday, now)))
        ).forEach { (glyph, name, value) ->
            NexoCard(Modifier.weight(1f)) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconTile(glyph)
                    Column(Modifier.padding(start = 8.dp)) {
                        Text(name, fontSize = 11.sp, color = Gray)
                        Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun PomodoroScreen(pomodoro: Int, onPomodoro: (Int) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth().statusBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
        Text("←", Modifier.clip(CircleShape).clickable(onClick = onBack).padding(10.dp), fontSize = 22.sp)
        Text("Pomodoro", Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(
            if (pomodoro == 0) "Off" else pomoLabel(pomodoro),
            Modifier.clip(CircleShape).clickable { onPomodoro(if (pomodoro == 0) 6 else 0) }.padding(10.dp),
            color = Soft
        )
    }
    Text("A notification with sound and vibration at every Pomodoro change.", fontSize = 13.sp, color = Gray)
    FeatureRow("Alert when focus / break changes", "", { Prefs.feature(ctx, "chime", true) }, { Prefs.setFeature(ctx, "chime", it) })
    FeatureRow("Break tips", "", { Prefs.feature(ctx, "tips", true) }, { Prefs.setFeature(ctx, "tips", it) })
    FeatureRow("Long break every 4 rounds", "(15 min or more).", { Prefs.feature(ctx, "longbreak", false) }, { Prefs.setFeature(ctx, "longbreak", it) })
    NexoCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Customize", fontWeight = FontWeight.SemiBold)
            listOf(
                Triple("Focus time", "f", listOf(15, 25, 30, 45, 50, 60, 90)),
                Triple("Break time", "b", listOf(2, 5, 10, 15)),
                Triple("Long break", "l", listOf(15, 20, 30))
            ).forEach { (name, key, steps) ->
                var v by remember { mutableStateOf(Prefs.pomoMin(ctx, key)) }
                Row(Modifier.fillMaxWidth().clickable {
                    v = steps[(steps.indexOf(v) + 1) % steps.size]
                    Prefs.setPomoMin(ctx, key, v)
                    onPomodoro(6)
                }.padding(vertical = 13.dp)) {
                    Text(name, Modifier.weight(1f))
                    Text("$v min  ›", color = Soft)
                }
            }
        }
    }
}

@Composable
fun NewHeader(title: String, sub: String, onBack: () -> Unit, action: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp, 8.dp, 12.dp, 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("←", Modifier.clip(CircleShape).clickable(onClick = onBack).padding(10.dp), fontSize = 22.sp)
            Text(title, Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            action()
        }
        if (title != TabTitles[2]) Box(Modifier.padding(start = 8.dp)) { WallpaperChips() }
    }
}
