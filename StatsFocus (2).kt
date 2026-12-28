package com.padhai.mode

import android.content.Context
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

private val V = Color(0xFF8B5CF6)
private val Soft = Color(0xFFB9A2FF)
private val Gray = Color(0xFFB4B1C8)

private fun Modifier.card() = clip(RoundedCornerShape(18.dp)).background(Color(0xFF120F22))
    .border(1.dp, V.copy(alpha = 0.3f), RoundedCornerShape(18.dp))

@Composable
private fun TopBar(title: String, onBack: () -> Unit, onGear: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("←", Modifier.clip(CircleShape).clickable(onClick = onBack).padding(12.dp), fontSize = 22.sp, color = Color.White)
        Text(title, Modifier.weight(1f).padding(start = 6.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
        if (onGear != null) Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onGear), contentAlignment = Alignment.Center) {
            GearIcon(Color.White, 22.dp)
        }
    }
}

fun sessions(c: Context): List<Pair<Long, Long>> =
    (c.getSharedPreferences("padhai_prefs", Context.MODE_PRIVATE).getString("session_log", "") ?: "")
        .split(';').mapNotNull {
            val a = it.substringBefore(':').toLongOrNull()
            val b = it.substringAfter(':').toLongOrNull()
            if (a != null && b != null) a to b else null
        }

private fun longestStreak(log: List<Pair<Long, Long>>): Int {
    val zone = java.util.TimeZone.getDefault()
    var best = 0
    var run = 0
    var prev = -10L
    log.map { (it.first + zone.getOffset(it.first)) / 86_400_000L }.distinct().sorted().forEach {
        run = if (it == prev + 1) run + 1 else 1
        prev = it
        best = maxOf(best, run)
    }
    return best
}

fun hm(ms: Long): String = "${ms / 3_600_000}h ${ms / 60_000 % 60}m"

@Composable
fun StatsScreen(onBack: () -> Unit, onSetup: () -> Unit) {
    val ctx = LocalContext.current
    var range by remember { mutableStateOf(0) }
    TopBar("Stats", onBack, onSetup)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("This Week", "This Month", "All Time").forEachIndexed { i, name ->
                Text(
                    name,
                    Modifier.clip(CircleShape).background(if (range == i) V else Color(0xFF1A1630))
                        .clickable { range = i }.padding(horizontal = 16.dp, vertical = 9.dp),
                    fontSize = 13.sp, color = Color.White
                )
            }
        }
        val now = System.currentTimeMillis()
        fun day() = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val start = day().apply {
            if (range == 0) add(Calendar.DAY_OF_YEAR, -((get(Calendar.DAY_OF_WEEK) + 5) % 7))
            else { set(Calendar.DAY_OF_MONTH, 1); if (range == 2) add(Calendar.MONTH, -5) }
        }
        val bars = List(if (range == 0) 7 else if (range == 1) 5 else 6) { i ->
            val a = start.clone() as Calendar
            val field = if (range == 2) Calendar.MONTH else Calendar.DAY_OF_YEAR
            val step = if (range == 1) 7 else 1
            a.add(field, i * step)
            val b = a.clone() as Calendar
            b.add(field, step)
            var end = b.timeInMillis
            if (range == 1) end = minOf(end, (start.clone() as Calendar).apply { add(Calendar.MONTH, 1) }.timeInMillis)
            val label = when (range) {
                0 -> listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")[i]
                1 -> "W${i + 1}"
                else -> a.getDisplayName(Calendar.MONTH, Calendar.SHORT, java.util.Locale.US) ?: ""
            }
            label to Prefs.studiedMs(ctx, a.timeInMillis, minOf(end, now))
        }
        val log = sessions(ctx)
        val from = if (range == 2) 0L else start.timeInMillis
        val total = Prefs.studiedMs(ctx, from, now)
        val count = log.count { it.first in from..now }
        val prevStart = (start.clone() as Calendar).apply {
            add(if (range == 1) Calendar.MONTH else Calendar.WEEK_OF_YEAR, -1)
        }.timeInMillis
        val before = if (range == 2) 0L else Prefs.studiedMs(ctx, prevStart, minOf(prevStart + (now - from), from))

        Column(Modifier.fillMaxWidth().card().padding(14.dp)) {
            Text("Focus Time", fontSize = 13.sp, color = Gray)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(hm(total), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White)
                if (before > 0) {
                    val change = (total - before) * 100 / before
                    Text((if (change >= 0) "↑ +" else "↓ ") + "$change%", color = if (change >= 0) Color(0xFF34D399) else Color(0xFFF87171))
                }
            }
            val top = bars.maxOf { it.second }.coerceAtLeast(1L)
            Row(Modifier.fillMaxWidth().height(140.dp).padding(top = 10.dp), Arrangement.SpaceBetween, Alignment.Bottom) {
                bars.forEach { (label, ms) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.width(20.dp).height((4 + 96 * ms / top).toInt().dp).clip(RoundedCornerShape(6.dp))
                                .background(Brush.verticalGradient(listOf(Soft, V)))
                        )
                        Text(label, fontSize = 11.sp, color = Gray)
                    }
                }
            }
        }
        val days = if (range == 2) 0L else (now - from) / 86_400_000L + 1
        val goal = Prefs.goalMinutes(ctx) * 60_000L * days
        listOf(
            "Sessions" to "$count",
            "Avg Session" to "${if (count > 0) total / count / 60_000 else 0} min",
            "Productivity" to if (goal > 0) "${minOf(100L, total * 100 / goal)}%" else "—",
            "Longest Streak" to "${longestStreak(log)} days"
        ).chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { (name, value) ->
                    Row(Modifier.weight(1f).card().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconTile(if (name == "Sessions") "✓" else if (name == "Avg Session") "◷" else if (name == "Productivity") "↗" else "★")
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(name, fontSize = 11.sp, color = Gray)
                            Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().card().padding(14.dp)) {
            Text("Top Apps Blocked", fontWeight = FontWeight.SemiBold, color = Color.White)
            val apps = Prefs.temptTop(ctx, 4)
            if (apps.isEmpty()) Text("Nothing blocked yet.", fontSize = 13.sp, color = Gray)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.SpaceAround) {
                apps.forEach { (pkg, n) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AppIcon(pkg, 36.dp)
                        Text("×$n", fontSize = 12.sp, color = Gray)
                    }
                }
            }
        }
    }
}

@Composable
fun FocusModeScreen(minutes: Float, onMinutes: (Float) -> Unit, serviceOn: Boolean, onStart: () -> Unit, onBack: () -> Unit) {
    var custom by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TopBar("", onBack) { custom = !custom }
        Canvas(Modifier.size(150.dp)) {
            val u = size.width / 100
            listOf(48f, 36f).forEach { drawCircle(V.copy(alpha = 0.25f), it * u, style = Stroke(u)) }
            listOf(20f, 9f).forEach { drawCircle(Soft, it * u, style = Stroke(3 * u)) }
            listOf(Offset(0f, 1f), Offset(0f, -1f), Offset(1f, 0f), Offset(-1f, 0f)).forEach {
                drawLine(Soft, center + it * (15 * u), center + it * (27 * u), 3 * u, StrokeCap.Round)
            }
        }
        Text("Focus Mode", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text("Stay away from distractions\nand achieve more.", fontSize = 13.sp, color = Gray, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(
            "%02d:00".format(minutes.toInt()),
            Modifier.padding(top = 18.dp).card().padding(horizontal = 28.dp, vertical = 10.dp),
            fontSize = 34.sp, color = Color.White
        )
        Text(
            "▶  Start Focus",
            Modifier.padding(top = 14.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(V, Soft)))
                .clickable(onClick = onStart).padding(horizontal = 40.dp, vertical = 14.dp),
            fontWeight = FontWeight.SemiBold, color = Color.White
        )
        if (!serviceOn) Text("Turn on Accessibility in setup first.", fontSize = 12.sp, color = Gray)
        Canvas(Modifier.fillMaxWidth().height(150.dp)) {
            fun hill(c: Color, vararg p: Float) = drawPath(Path().apply {
                moveTo(0f, size.height)
                for (i in p.indices step 2) lineTo(p[i] * size.width, p[i + 1] * size.height)
                lineTo(size.width, size.height)
                close()
            }, c)
            hill(V.copy(alpha = 0.3f), 0f, 0.7f, 0.25f, 0.4f, 0.5f, 0.75f, 0.75f, 0.5f, 1f, 0.6f)
            hill(Color(0xFF1B1238), 0f, 0.9f, 0.35f, 0.72f, 0.6f, 0.92f, 0.8f, 0.62f, 1f, 0.8f)
            // pahaad par baitha insaan
            val x = size.width * 0.8f
            val y = size.height * 0.62f
            val dark = Color(0xFF07050F)
            drawCircle(dark, 7.dp.toPx(), Offset(x, y - 30.dp.toPx()))
            drawLine(dark, Offset(x, y - 22.dp.toPx()), Offset(x + 4.dp.toPx(), y), 11.dp.toPx(), StrokeCap.Round)
            drawLine(dark, Offset(x + 4.dp.toPx(), y), Offset(x - 14.dp.toPx(), y - 8.dp.toPx()), 6.dp.toPx(), StrokeCap.Round)
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.SpaceEvenly) {
            listOf("+1 min" to 1f, "+5 min" to 5f, "Custom" to 0f).forEach { (name, add) ->
                Box(
                    Modifier.size(78.dp).card().clickable {
                        if (add == 0f) custom = !custom else onMinutes((minutes + add).coerceAtMost(180f))
                    },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text((if (add == 1f) "⌛" else if (add == 5f) "⊕" else "⚙") + "\uFE0E", fontSize = 20.sp, color = Soft)
                        Text(name, fontSize = 13.sp, color = Color.White)
                    }
                }
            }
        }
        if (custom) Box(Modifier.padding(horizontal = 24.dp)) { StudySlider(minutes, onMinutes) }
    }
}
