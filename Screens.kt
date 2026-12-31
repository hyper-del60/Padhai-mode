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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextOverflow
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

/** Naye design me new, purane me old. */
fun <X> themed(new: X, old: X): X = if (Design.isNew) new else old

/** Naye design ka ek hi colour, spacing aur shape system. Green theme tc() se apne aap banti hai. */
object Ds {
    val Primary get() = tc(0xFF8B5CF6)   // ring, chart, border
    val Fill get() = tc(0xFFA78BFA)      // bhare hue button, chip, switch
    val OnFill get() = tc(0xFF14102B)    // Fill ke upar text/icon
    val Soft get() = tc(0xFFB9A2FF)      // icon, link
    val Ink get() = tc(0xFFF4F3FF)       // heading, value
    val Muted get() = tc(0xFFB4B1C8)     // caption
    val Card get() = tc(0xCC141026)
    val Edge get() = tc(0x4D8B5CF6)
    val Good = Color(0xFF34D399)
    val Bad = Color(0xFFF87171)

    val Margin = 16.dp
    val Gap = 12.dp
    val Radius = 22.dp
    val TileRadius = 16.dp
}

fun Modifier.dsCard(): Modifier {
    if (Design.isNew) return spatial(Ds.Radius, 12.dp)
    val shape = RoundedCornerShape(Ds.Radius)
    return clip(shape).background(Ds.Card).border(1.dp, Ds.Edge, shape)
}

/** 45 min / 2h / 1h 20m */
fun nice(ms: Long): String {
    val m = ms / 60_000L
    return if (m < 60) "$m min" else if (m % 60 == 0L) "${m / 60}h" else "${m / 60}h ${m % 60}m"
}

enum class Ic { Back, Next, Menu, Gear, Sliders, Play, Bell, BellOff, Check, Clock, Target, Flame, Hourglass, Plus, Reset, Bars, Shield, Lock, Grid, Video, Camera, Bolt, Globe, Palette }

/** Saare icons ek hi 24-unit grid aur ek hi line-motai par. */
@Composable
fun NIcon(ic: Ic, size: Dp = 22.dp, tint: Color = Ds.Soft) {
    Canvas(Modifier.size(size)) {
        val u = this.size.width / 24f
        val st = Stroke(2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun l(a: Float, b: Float, c: Float, d: Float) = drawLine(tint, Offset(a * u, b * u), Offset(c * u, d * u), 2f * u, StrokeCap.Round)
        fun ring(r: Float, x: Float = 12f, y: Float = 12f) = drawCircle(tint, r * u, Offset(x * u, y * u), style = st)
        fun dot(r: Float, x: Float = 12f, y: Float = 12f) = drawCircle(tint, r * u, Offset(x * u, y * u))
        fun box(x: Float, y: Float, w: Float, h: Float, r: Float = 2f) =
            drawRoundRect(tint, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(r * u), style = st)
        fun path(vararg p: Float, close: Boolean = false, fill: Boolean = false) {
            val path = Path().apply {
                moveTo(p[0] * u, p[1] * u)
                for (i in 2 until p.size step 2) lineTo(p[i] * u, p[i + 1] * u)
                if (close) close()
            }
            if (fill) drawPath(path, tint)
            drawPath(path, tint, style = st)
        }
        fun bell() {
            path(4f, 17f, 6f, 15f, 6f, 10f, 7.5f, 6.5f, 12f, 4f, 16.5f, 6.5f, 18f, 10f, 18f, 15f, 20f, 17f, close = true)
            l(10f, 20.5f, 14f, 20.5f)
        }
        when (ic) {
            Ic.Back -> { l(4f, 12f, 20f, 12f); path(10f, 6f, 4f, 12f, 10f, 18f) }
            Ic.Next -> path(9f, 6f, 15f, 12f, 9f, 18f)
            Ic.Menu -> { l(4f, 7f, 20f, 7f); l(4f, 12f, 20f, 12f); l(4f, 17f, 20f, 17f) }
            Ic.Gear -> {
                ring(6.5f); ring(2.2f)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    val x = Math.cos(a).toFloat()
                    val y = Math.sin(a).toFloat()
                    l(12f + x * 7f, 12f + y * 7f, 12f + x * 9.5f, 12f + y * 9.5f)
                }
            }
            Ic.Sliders -> listOf(6f to 15f, 12f to 8f, 18f to 14f).forEach { (y, x) ->
                l(3f, y, x - 2.5f, y); l(x + 2.5f, y, 21f, y); ring(2.5f, x, y)
            }
            Ic.Play -> path(8f, 5f, 19f, 12f, 8f, 19f, close = true, fill = true)
            Ic.Bell -> bell()
            Ic.BellOff -> { bell(); l(3f, 3f, 21f, 21f) }
            Ic.Check -> { ring(9f); path(8f, 12f, 11f, 15f, 16f, 9f) }
            Ic.Clock -> { ring(9f); path(12f, 7f, 12f, 12f, 15.5f, 14f) }
            Ic.Target -> { ring(9f); ring(5f); dot(1.5f) }
            Ic.Flame -> path(12f, 3f, 17f, 9f, 18.5f, 14f, 16f, 19f, 12f, 21f, 8f, 19f, 5.5f, 14f, 7.5f, 10f, 10f, 12f, close = true)
            Ic.Hourglass -> { l(6f, 3f, 18f, 3f); l(6f, 21f, 18f, 21f); l(8f, 3f, 16f, 21f); l(16f, 3f, 8f, 21f) }
            Ic.Plus -> { ring(9f); l(8f, 12f, 16f, 12f); l(12f, 8f, 12f, 16f) }
            Ic.Reset -> {
                drawArc(tint, -60f, 300f, false, Offset(4 * u, 4 * u), Size(16 * u, 16 * u), style = st)
                path(17f, 1.5f, 16f, 5f, 19.5f, 6.5f)
            }
            Ic.Bars -> { box(3f, 12f, 4f, 9f, 1f); box(10f, 3f, 4f, 18f, 1f); box(17f, 8f, 4f, 13f, 1f) }
            Ic.Shield -> path(12f, 3f, 20f, 6f, 20f, 12f, 17f, 18f, 12f, 21f, 7f, 18f, 4f, 12f, 4f, 6f, close = true)
            Ic.Lock -> {
                box(5f, 10f, 14f, 11f, 2.5f)
                drawArc(tint, 180f, 180f, false, Offset(8 * u, 3 * u), Size(8 * u, 8 * u), style = st)
                l(8f, 7f, 8f, 10f); l(16f, 7f, 16f, 10f)
            }
            Ic.Grid -> { box(3f, 3f, 7f, 7f); box(14f, 3f, 7f, 7f); box(3f, 14f, 7f, 7f); box(14f, 14f, 7f, 7f) }
            Ic.Video -> { box(3f, 5f, 18f, 14f, 3f); path(10f, 9f, 15f, 12f, 10f, 15f, close = true) }
            Ic.Camera -> { box(3f, 3f, 18f, 18f, 5f); ring(4f); dot(1f, 17f, 7f) }
            Ic.Bolt -> path(13f, 3f, 5f, 13.5f, 11f, 13.5f, 10f, 21f, 19f, 10f, 13f, 10f, close = true)
            Ic.Globe -> {
                ring(9f); l(3f, 12f, 21f, 12f)
                drawOval(tint, Offset(8 * u, 3 * u), Size(8 * u, 18 * u), style = st)
            }
            Ic.Palette -> { ring(9f); dot(1.4f, 8f, 10f); dot(1.4f, 12f, 8f); dot(1.4f, 16f, 10f); dot(1.4f, 9f, 15f) }
        }
    }
}

/** Har row/tile ke aage wala ek jaisa icon-box. */
@Composable
fun IconBadge(ic: Ic) {
    Box(Modifier.size(36.dp).lift(RoundedCornerShape(12.dp), 8.dp).clip(RoundedCornerShape(12.dp))
        .background(Brush.linearGradient(listOf(tc(0xFF4C3A8C), tc(0xFF221A45)))), contentAlignment = Alignment.Center) {
        NIcon(ic, 20.dp)
    }
}

@Composable
fun HeaderButton(ic: Ic, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        NIcon(ic, 22.dp, Ds.Ink)
    }
}

/** Ek hi style ka chip: theme, time range aur on/off sab me. */
@Composable
fun NChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(40.dp).clip(CircleShape).background(if (selected) Ds.Fill else Ds.Card)
            .border(1.dp, if (selected) Color.Transparent else Ds.Edge, CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = if (selected) Ds.OnFill else Ds.Muted, maxLines = 1)
    }
}

@Composable
fun StatTile(ic: Ic, name: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.dsCard().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(ic)
        Column(Modifier.padding(start = 10.dp)) {
            Text(name, fontSize = 12.sp, color = Ds.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ds.Ink, maxLines = 1)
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
    val before = List(today + 1) { pct(monday - 7 * day + it * day) }.average().toInt()
    val change = avg - before

    Column(Modifier.fillMaxWidth().dsCard().padding(16.dp)) {
        Text("Goal progress this week", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.Ink)
        Text("Daily average against your ${nice(goal * 60_000L)} goal", fontSize = 13.sp, color = Ds.Muted)
        Row(Modifier.padding(top = 8.dp)) {
            Text("$avg%", Modifier.alignByBaseline(), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Ds.Ink)
            if (before > 0) Text(
                (if (change >= 0) "↑ +" else "↓ ") + "$change% vs last week",
                Modifier.alignByBaseline().padding(start = 10.dp),
                fontSize = 13.sp, color = if (change >= 0) Ds.Good else Ds.Bad
            )
        }
        Canvas(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(90.dp)) {
            // Line sirf aaj tak: aane wale dino ko zero dikhana galat lagta hai.
            val pts = week.take(today + 1).mapIndexed { i, v -> Offset(size.width * (i + 0.5f) / 7, size.height * (0.92f - 0.84f * v / 100f)) }
            val path = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 1 until pts.size) {
                    val a = pts[i - 1]
                    val b = pts[i]
                    val mid = (a.x + b.x) / 2
                    cubicTo(mid, a.y, mid, b.y, b.x, b.y)
                }
            }
            val fill = Path().apply { addPath(path); lineTo(pts.last().x, size.height); lineTo(pts[0].x, size.height); close() }
            drawPath(fill, Brush.verticalGradient(listOf(Ds.Primary.copy(alpha = 0.35f), Color.Transparent)))
            drawPath(path, Ds.Primary, style = Stroke(3.dp.toPx()))
            pts.forEach { drawCircle(Ds.Soft, 4.dp.toPx(), it) }
        }
        Row {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEachIndexed { i, name ->
                Text(
                    name, Modifier.weight(1f), fontSize = 12.sp, textAlign = TextAlign.Center,
                    color = if (i == today) Ds.Ink else Ds.Muted, fontWeight = if (i == today) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Ds.Gap)) {
        StatTile(Ic.Check, "Focus sessions", "${sessions(ctx).count { it.first in monday..now }}", Modifier.weight(1f))
        StatTile(Ic.Clock, "Focus time", nice(Prefs.studiedMs(ctx, monday, now)), Modifier.weight(1f))
    }
}

@Composable
fun PomodoroScreen(pomodoro: Int, onPomodoro: (Int) -> Unit) {
    val ctx = LocalContext.current
    FeatureRow("Alert when focus / break changes", "Sound and vibration at every change.", { Prefs.feature(ctx, "chime", true) }, { Prefs.setFeature(ctx, "chime", it) }, false)
    FeatureRow("Break tips", "Eye rest, water and stretch ideas.", { Prefs.feature(ctx, "tips", true) }, { Prefs.setFeature(ctx, "tips", it) }, false)
    FeatureRow("Long break every 4 rounds", "The 4th break is 15 minutes or longer.", { Prefs.feature(ctx, "longbreak", false) }, { Prefs.setFeature(ctx, "longbreak", it) }, false)
    Column(Modifier.fillMaxWidth().dsCard().padding(16.dp)) {
        Text("Custom timings", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.Ink)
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
            }.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f))
                Text("$v min", Modifier.padding(end = 8.dp), fontSize = 14.sp, color = Ds.Soft)
                NIcon(Ic.Next, 18.dp, Ds.Muted)
            }
            if (key != "l") Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x1FFFFFFF)))
        }
    }
}

/** Har andar wali screen ka ek hi header: back, beech me title, daayin taraf action. */
@Composable
fun NewHeader(title: String, onBack: () -> Unit, action: @Composable () -> Unit = {}) {
    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Ds.Margin, vertical = 8.dp)) {
        Box(Modifier.fillMaxWidth().height(48.dp)) {
            HeaderButton(Ic.Back, onBack, Modifier.align(Alignment.CenterStart).offset(x = (-12).dp))
            Text(
                title, Modifier.align(Alignment.Center).padding(horizontal = 48.dp), fontSize = 20.sp,
                fontWeight = FontWeight.Bold, color = Ds.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Box(Modifier.align(Alignment.CenterEnd)) { action() }
        }
    }
}
