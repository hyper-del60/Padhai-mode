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
fun StatsScreen() {
    val ctx = LocalContext.current
    var range by remember { mutableStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(Ds.Gap)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("This week", "This month", "All time").forEachIndexed { i, name ->
                NChip(name, range == i, Modifier.weight(1f)) { range = i }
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

        Column(Modifier.fillMaxWidth().dsCard().padding(16.dp)) {
            Text("Focus time", fontSize = 13.sp, color = Ds.Muted)
            Row(Modifier.fillMaxWidth()) {
                Text(nice(total), Modifier.weight(1f).alignByBaseline(), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Ds.Ink)
                if (before > 0) {
                    val change = (total - before) * 100 / before
                    Text(
                        (if (change >= 0) "↑ +" else "↓ ") + "$change% vs last " + (if (range == 0) "week" else "month"),
                        Modifier.alignByBaseline(), fontSize = 13.sp, color = if (change >= 0) Ds.Good else Ds.Bad
                    )
                }
            }
            val top = bars.maxOf { it.second }.coerceAtLeast(1L)
            val today = Calendar.getInstance()
            val cur = when (range) { 0 -> (today.get(Calendar.DAY_OF_WEEK) + 5) % 7; 1 -> (today.get(Calendar.DAY_OF_MONTH) - 1) / 7; else -> 5 }
            Row(Modifier.fillMaxWidth().height(172.dp).padding(top = 12.dp).drawBehind {
                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                for (k in 1..3) drawLine(Color(0x1FFFFFFF), Offset(0f, size.height * k / 4), Offset(size.width, size.height * k / 4), 1.dp.toPx(), pathEffect = dash)
            }, verticalAlignment = Alignment.Bottom) {
                bars.forEachIndexed { i, (label, ms) ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (ms >= 60_000L) Text(nice(ms), fontSize = 10.sp, color = Ds.Muted, maxLines = 1, softWrap = false)
                        Box(
                            Modifier.width(24.dp).height((4 + 96 * ms / top).toInt().dp)
                                .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                                .background(if (ms < 60_000L) Ds.Primary.copy(alpha = 0.3f) else if (i == cur) Ds.Fill else Ds.Primary)
                        )
                        Text(
                            label, Modifier.padding(top = 6.dp), fontSize = 12.sp,
                            color = if (i == cur) Ds.Ink else Ds.Muted, fontWeight = if (i == cur) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
            if (total < 60_000L) Text("No focus sessions in this period yet.", Modifier.padding(top = 8.dp), fontSize = 13.sp, color = Ds.Muted)
        }
        val days = if (range == 2) 0L else (now - from) / 86_400_000L + 1
        val goal = Prefs.goalMinutes(ctx) * 60_000L * days
        val best = longestStreak(log)
        Row(horizontalArrangement = Arrangement.spacedBy(Ds.Gap)) {
            StatTile(Ic.Check, "Sessions", "$count", Modifier.weight(1f))
            StatTile(Ic.Clock, "Avg session", nice(if (count > 0) total / count else 0L), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Ds.Gap)) {
            StatTile(Ic.Target, "Goal progress", if (goal > 0) "${minOf(100L, total * 100 / goal)}%" else "No goal", Modifier.weight(1f))
            StatTile(Ic.Flame, "Best streak", if (best == 1) "1 day" else "$best days", Modifier.weight(1f))
        }
        Column(Modifier.fillMaxWidth().dsCard().padding(16.dp)) {
            var all by remember { mutableStateOf(false) }
            val list = Prefs.temptTop(ctx, 30).mapNotNull { (pkg, n) ->
                runCatching { ctx.packageManager.getApplicationInfo(pkg, 0).loadLabel(ctx.packageManager).toString() }.getOrNull()?.let { Triple(pkg, it, n) }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Most tried apps", Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.Ink)
                if (list.size > 4) Text(if (all) "Show less" else "See all", Modifier.clickable { all = !all }, fontSize = 13.sp, color = Ds.Soft)
            }
            if (list.isEmpty()) Text("Nothing blocked yet. Apps you try to open during focus show up here.", Modifier.padding(top = 4.dp), fontSize = 13.sp, color = Ds.Muted)
            list.take(if (all) 12 else 4).chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    row.forEach { (pkg, name, n) ->
                        Column(Modifier.weight(1f).padding(horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            AppIcon(pkg, 40.dp)
                            Text(name, fontSize = 12.sp, color = Ds.Ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Text(if (n == 1) "1 try" else "$n tries", fontSize = 12.sp, color = Ds.Muted)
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
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 8.dp), Arrangement.SpaceBetween) {
            HeaderButton(Ic.Back, onBack)
            HeaderButton(Ic.Reset, { onMinutes(25f) })
        }
        Text("Focus Mode", Modifier.padding(top = 16.dp), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Ds.Ink)
        Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.TopCenter) {
            Art(ART_FOCUS, Modifier.fillMaxWidth().padding(top = 70.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("%02d:00".format(minutes.toInt()), Modifier.clip(CircleShape).background(Ds.Card).padding(horizontal = 28.dp, vertical = 8.dp), fontSize = 46.sp, color = Ds.Ink)
                Row(
                    Modifier.padding(top = 16.dp).width(220.dp).height(56.dp).clip(CircleShape)
                        .background(if (serviceOn) Ds.Fill else Ds.Fill.copy(alpha = 0.45f)).clickable(onClick = onStart),
                    Arrangement.Center, Alignment.CenterVertically
                ) {
                    NIcon(Ic.Play, 18.dp, Ds.OnFill)
                    Text("Start focus", Modifier.padding(start = 10.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.OnFill)
                }
            }
        }
        if (!serviceOn) Text("Turn on Accessibility in setup first.", Modifier.padding(top = 8.dp), fontSize = 13.sp, color = Ds.Muted)
        Row(Modifier.fillMaxWidth().padding(Ds.Margin), Arrangement.spacedBy(Ds.Gap)) {
            listOf(Triple("+1 min", Ic.Hourglass, 1), Triple("+5 min", Ic.Plus, 5), Triple("Custom", Ic.Sliders, 0)).forEach { (name, ic, add) ->
                Column(
                    Modifier.weight(1f).height(68.dp).dsCard()
                        .clickable { if (add == 0) custom = !custom else onMinutes((minutes + add).coerceAtMost(180f)) },
                    Arrangement.Center, Alignment.CenterHorizontally
                ) {
                    NIcon(ic, 22.dp)
                    Text(name, Modifier.padding(top = 4.dp), fontSize = 13.sp, color = Ds.Soft)
                }
            }
        }
        if (custom) Box(Modifier.padding(horizontal = 24.dp)) { StudySlider(minutes, onMinutes) }
    }
}
