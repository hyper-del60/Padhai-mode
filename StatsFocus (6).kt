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
import androidx.compose.ui.draw.drawBehind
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

private fun Modifier.card() = clip(RoundedCornerShape(18.dp)).background(Color(0xCC120F22))
    .border(1.dp, V.copy(alpha = 0.3f), RoundedCornerShape(18.dp))

@Composable
private fun TopBar(title: String, onBack: () -> Unit, onGear: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("←", Modifier.clip(CircleShape).clickable(onClick = onBack).padding(12.dp), fontSize = 24.sp, color = Soft)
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
                    Modifier.clip(CircleShape).background(if (range == i) Soft else Color.Transparent).border(1.dp, Color(0x40B9A2FF), CircleShape)
                        .clickable { range = i }.padding(horizontal = 16.dp, vertical = 9.dp),
                    fontSize = 13.sp, color = if (range == i) Color(0xFF14102B) else Gray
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
            val today = Calendar.getInstance()
            val cur = when (range) { 0 -> (today.get(Calendar.DAY_OF_WEEK) + 5) % 7; 1 -> (today.get(Calendar.DAY_OF_MONTH) - 1) / 7; else -> 5 }
            Row(Modifier.fillMaxWidth().height(165.dp).padding(top = 10.dp).drawBehind {
                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                for (k in 1..3) drawLine(Color(0x26FFFFFF), Offset(0f, size.height * k / 4), Offset(size.width, size.height * k / 4), 1.dp.toPx(), pathEffect = dash)
            }, Arrangement.SpaceBetween, Alignment.Bottom) {
                bars.forEachIndexed { i, (label, ms) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(contentAlignment = Alignment.TopCenter) {
                            Box(Modifier.width(24.dp).height((4 + 112 * ms / top).toInt().dp).clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                                .background(Brush.verticalGradient(if (i == cur) listOf(Color(0xFFC4A8FF), Soft) else listOf(V, Color(0xFF5B34B8)))))
                            if (i == cur) Box(Modifier.size(18.dp).clip(CircleShape).background(Color(0x66FFFFFF)).padding(5.dp).clip(CircleShape).background(Color.White))
                        }
                        Text(label, fontSize = 12.sp, color = if (i == cur) Soft else Gray)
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
                        CircleIcon(if (name == "Sessions") 2 else if (name == "Avg Session") 3 else if (name == "Productivity") 4 else 5)
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(name, fontSize = 11.sp, color = Gray)
                            Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().card().padding(14.dp)) {
            var all by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text("Top Apps Blocked", fontWeight = FontWeight.SemiBold, color = Color.White)
                Text(if (all) "Show less" else "See all  ›", Modifier.clickable { all = !all }, fontSize = 14.sp, color = Soft)
            }
            val apps = Prefs.temptTop(ctx, 30).mapNotNull { (pkg, n) ->
                runCatching { ctx.packageManager.getApplicationInfo(pkg, 0).loadLabel(ctx.packageManager).toString() }.getOrNull()?.let { Triple(pkg, it, n) }
            }.take(if (all) 12 else 4)
            if (apps.isEmpty()) Text("Nothing blocked yet.", fontSize = 13.sp, color = Gray)
            apps.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    row.forEach { (pkg, name, n) ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            AppIcon(pkg, 38.dp)
                            Text(name, fontSize = 12.sp, color = Color.White, maxLines = 1)
                            Text("×$n", fontSize = 12.sp, color = Gray)
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
fun FocusModeScreen(minutes: Float, onMinutes: (Float) -> Unit, serviceOn: Boolean, onStart: () -> Unit, onBack: () -> Unit) {
    var custom by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), Arrangement.SpaceBetween) {
            Text("←", Modifier.clip(CircleShape).clickable(onClick = onBack).padding(12.dp), fontSize = 24.sp, color = Soft)
            Box(Modifier.clip(CircleShape).clickable { onMinutes(25f) }.padding(14.dp)) { NewIcon(8) }
        }
        Canvas(Modifier.size(240.dp)) {
            val u = size.width / 100
            listOf(49f, 39f).forEach { drawCircle(V.copy(alpha = 0.22f), it * u, style = Stroke(u)) }
            listOf(16f, 8f).forEach { drawCircle(V, it * u, style = Stroke(2.5f * u)) }
            drawCircle(V, 2.5f * u)
            listOf(Offset(0f, 1f), Offset(0f, -1f), Offset(1f, 0f), Offset(-1f, 0f)).forEach { drawLine(V, center + it * (4 * u), center + it * (19 * u), 2.2f * u, StrokeCap.Round) }
        }
        Text("Focus Mode", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text("Stay away from distractions\nand achieve more.", fontSize = 16.sp, color = Gray, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.TopCenter) {
            Art(ART_FOCUS, Modifier.fillMaxWidth().padding(top = 70.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("%02d:00".format(minutes.toInt()), Modifier.clip(CircleShape).background(Color(0xCC120F22)).padding(28.dp, 8.dp), fontSize = 46.sp, color = Color(0xFFE9E2FF))
                Text("▶\uFE0E   Start Focus", Modifier.padding(top = 18.dp).clip(CircleShape).background(Color(0xFFA470FF)).clickable(onClick = onStart).padding(52.dp, 17.dp),
                    fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF14102B))
            }
        }
        if (!serviceOn) Text("Turn on Accessibility in setup first.", fontSize = 12.sp, color = Gray)
        Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.SpaceEvenly) {
            listOf("+1 min" to 6, "+5 min" to 7, "Custom" to -1).forEach { (name, kind) ->
                Column(Modifier.size(92.dp, 66.dp).clip(RoundedCornerShape(32.dp)).background(Color(0xCC120F22))
                    .clickable { if (kind < 0) custom = !custom else onMinutes((minutes + if (kind == 6) 1 else 5).coerceAtMost(180f)) },
                    Arrangement.Center, Alignment.CenterHorizontally) {
                    if (kind < 0) GearIcon(Soft, 22.dp) else NewIcon(kind, 22.dp)
                    Text(name, fontSize = 13.sp, color = Soft)
                }
            }
        }
        if (custom) Box(Modifier.padding(horizontal = 24.dp)) { StudySlider(minutes, onMinutes) }
    }
}
