package com.padhai.mode

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

private val Lilac get() = themed(tc(0xFFA78BFA), tc(0xFFB4A5FF))
private val Violet get() = themed(tc(0xFF8B5CF6), tc(0xFF9F8CFF))
private val Night get() = tc(0xFF06060C)
private val Dim get() = themed(tc(0xFFB4B1C8), tc(0xFF9A98B3))
private val Edge get() = themed(tc(0x408B5CF6), Color(0x22FFFFFF))

val TabTitles = listOf("Nexo", "Blocking & Rules", "Auto Timers", "Progress & Setup")
val TabSubs = listOf("Only allowed apps open while you focus", "Strict shields, Pomodoro and alerts", "Scheduled focus routines", "Analytics and system health")

private val Wall = mutableStateOf(0)
private fun wallStore(c: android.content.Context) = c.getSharedPreferences("padhai_prefs", 0)

/** Green theme: wallpaper chips me chautha. */
val greenOn: Boolean get() = Wall.value == 3

/** Theme ke rang yahin se guzarte hain: Green chuna ho to jamuni-neele rang hare ban jate hain. */
fun tc(argb: Long): Color {
    val t = themeId
    if (t == 0 || !Design.isNew) return Color(if (greenOn) toGreen(argb) else argb)
    // Theme: sirf jamuni-neele rang badalte hain; laal, hara, peela waise hi.
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(argb.toInt(), hsv)
    if (hsv[0] in 180f..320f) {
        hsv[0] = floatArrayOf(0f, 188f, 18f, 152f)[t]
        hsv[1] *= floatArrayOf(1f, 0.6f, 0.95f, 0.8f)[t]
    }
    return Color(android.graphics.Color.HSVToColor((argb shr 24).toInt() and 0xFF, hsv))
}

var themeId by mutableStateOf(0)
val themeNames = listOf("Violet", "Mist", "Sunrise", "Mint")
fun pickTheme(c: android.content.Context, i: Int) {
    wallStore(c).edit().putInt("theme", i).apply()
    themeId = i
}

/** Jamuni/neela -> hara. Laal, peele, hare, safed aur kaale rang waise hi rehte hain. */
fun toGreen(argb: Long): Long {
    val r = (argb shr 16 and 0xFF).toInt()
    val g = (argb shr 8 and 0xFF).toInt()
    val b = (argb and 0xFF).toInt()
    if (b <= r || b < g) return argb
    val nr: Double
    val ng: Double
    val nb: Double
    if (b < 100) { // gehre rang: background, card, border
        nr = b * 0.55; ng = b * 1.05; nb = b * 0.9
    } else if (b - minOf(r, g) < 60 && b >= 225) { // lagbhag safed text
        nr = b * 0.94; ng = b * 0.962; nb = b * 0.95
    } else if (b - minOf(r, g) < 60) { // feeka text
        nr = b * 0.80; ng = b * 0.94; nb = b * 0.885
    } else if (g < 120) { // gehra jamuni (button, ring): beech wala hara
        nr = 47.0; ng = 166.0; nb = 106.0
    } else { // halka jamuni: mint
        nr = 1.7 * g - 0.7 * b; ng = 0.25 * g + 0.75 * b; nb = 0.88 * g + 0.12 * b
    }
    fun c(x: Double) = x.toInt().coerceIn(0, 255).toLong()
    return (argb and 0xFF000000) or (c(nr) shl 16) or (c(ng) shl 8) or c(nb)
}

/** Green theme ka saada gehra hara background. */
@Composable
private fun GreenBackground() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        drawRect(Color(0xFF0A1512))
        fun glow(y: Float) = drawCircle(Brush.radialGradient(listOf(Color(0x262F8F68), Color.Transparent), Offset(w / 2f, y), w), w, Offset(w / 2f, y))
        glow(size.height * 0.2f)
        glow(size.height)
    }
}

/** Wallpaper: 0 Silk, 1 Aurora, 2 Grid, 3 Green. */
@Composable
fun NexoBackground(content: @Composable () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Design.isNew) { Wall.value = wallStore(ctx).getInt(themed("wall2", "wall"), 0); themeId = wallStore(ctx).getInt("theme", 0).coerceIn(0, 3) }
    Box(Modifier.fillMaxSize().background(Night)) {
        if (themeId != 0 && Design.isNew) {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(tc(0xFF221C4A), tc(0xFF0B0A14)))))
            SpatialGlow()
        } else if (greenOn) GreenBackground()
        else if (Design.isNew) {
            Wallpaper(Wall.value)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = floatArrayOf(0.45f, 0.7f, 0.5f, 0.7f, 0f)[wallScreen.coerceIn(0, 4)])))
            SpatialGlow()
        } else Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            fun glow(c: Color, x: Float, y: Float) = drawCircle(Brush.radialGradient(listOf(c, Color.Transparent), Offset(x, y), w * 0.9f), w * 0.9f, Offset(x, y))
            glow(Violet.copy(alpha = 0.22f), 0f, h * 0.86f)
            glow(tc(0x335A64C8), w, h * 0.74f)
            when (Wall.value) {
                1 -> { glow(Color(0x3340E0C0), w * 0.6f, h); glow(tc(0x339F6CFF), w * 0.3f, h * 0.95f) }
                2 -> {
                    val step = 36.dp.toPx()
                    var x = 0f
                    while (x < w) { drawLine(tc(0x12B4A5FF), Offset(x, h * 0.55f), Offset(x, h), 1f); x += step }
                    var y = h * 0.55f
                    while (y < h) { drawLine(tc(0x12B4A5FF), Offset(0f, y), Offset(w, y), 1f); y += step }
                }
                else -> { for (i in 0..6) {
                    val y = h * 0.72f + i * h * 0.018f
                    val p = Path().apply {
                        moveTo(0f, y)
                        cubicTo(w * 0.3f, y - h * 0.08f, w * 0.55f, y + h * (0.13f - i * 0.012f), w, y - h * 0.09f)
                    }
                    drawPath(p, Brush.horizontalGradient(listOf(Violet.copy(alpha = 0.3f), tc(0x33C8C8FF), tc(0x226080A0))), style = Stroke(1.5.dp.toPx()))
                } }
            }
        }
        content()
    }
}

@Composable
fun WallpaperChips() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    if (Design.isNew) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Silk", "Aurora", "Grid", "Green").forEachIndexed { i, name ->
                NChip(name, Wall.value == i, Modifier.weight(1f)) { Wall.value = i; wallStore(ctx).edit().putInt("wall2", i).apply() }
            }
        }
        return
    }
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Silk", "Aurora", "Grid", "Green").forEachIndexed { i, name ->
            Text(name, Modifier.clip(CircleShape).background(if (Wall.value == i) themed(Violet, Lilac.copy(alpha = 0.25f)) else themed(tc(0xFF1A1630), Color(0x14FFFFFF)))
                .border(1.dp, themed(tc(0x40B9A2FF), Color.Transparent), CircleShape).clickable { Wall.value = i; wallStore(ctx).edit().putInt(themed("wall2", "wall"), i).apply() }
                .padding(horizontal = themed(15, 12).dp, vertical = themed(9, 6).dp), fontSize = themed(13, 12).sp, color = if (Design.isNew && Wall.value == i) tc(0xFF14102B) else Color.Unspecified)
        }
    }
}

@Composable
fun NexoHeader(title: String, sub: String, action: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(20.dp, 16.dp, 20.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (title != TabTitles[2]) {
                    NexoLogo()
                    Spacer(Modifier.width(10.dp))
                }
                Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            if (title != TabTitles[2]) {
                Text(sub, fontSize = 13.sp, color = Dim, modifier = Modifier.padding(top = 4.dp))
                WallpaperChips()
            }
        }
        action()
    }
}

@Composable
fun DialRing(fraction: Float, value: String, label: String, below: @Composable () -> Unit) {
    Box(Modifier.size(themed(240, 210).dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = themed(10, 13).dp.toPx()
            val at = Offset(s / 2, s / 2)
            val area = Size(size.width - s, size.height - s)
            drawArc(themed(tc(0xFF2A2350), tc(0xFF23222E)), 0f, 360f, false, at, area, style = Stroke(s))
            drawArc(Violet.copy(alpha = 0.2f), -90f, 360f * fraction.coerceIn(0f, 1f), false, at, area, style = Stroke(s * 2.2f, cap = StrokeCap.Round))
            drawArc(Violet, -90f, 360f * fraction.coerceIn(0f, 1f), false, at, area, style = Stroke(s, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (!Design.isNew) Text(label, fontSize = 13.sp, color = Dim)
            Text(value, fontSize = 40.sp, fontWeight = FontWeight.Bold)
            if (Design.isNew) Text(label, fontSize = 13.sp, color = Dim)
            below()
        }
    }
}

@Composable
fun NexoTabBar(selected: Int, inset: Boolean = true, onSelect: (Int) -> Unit) {
    val shape = RoundedCornerShape(30.dp)
    Row((if (inset) Modifier.navigationBarsPadding() else Modifier).padding(16.dp, 8.dp, 16.dp, 12.dp).fillMaxWidth().clip(shape)
        .background(themed(tc(0xE6100C1F), tc(0xEE161522))).border(1.dp, Edge, shape).padding(6.dp)) {
        // Naye design me paanchva tab Setup (Progress & Setup), sabse aakhri.
        themed(listOf("Focus", "Rules", "Timers", "Stats", "Setup"), listOf("Focus", "Rules", "Timers", "Stats")).forEachIndexed { i, name ->
            val on = i == selected
            val tint = if (on) themed(Color.White, Lilac) else Dim
            Column(Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(if (on) themed(tc(0xFF32205F), Lilac.copy(alpha = 0.2f)) else Color.Transparent)
                .clickable { onSelect(i) }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(20.dp)) {
                    val u = size.width / 20f
                    val st = Stroke(1.7f * u, cap = StrokeCap.Round)
                    fun line(a: Float, b: Float, c: Float, d: Float) = drawLine(tint, Offset(a * u, b * u), Offset(c * u, d * u), 1.7f * u, StrokeCap.Round)
                    when (i) {
                        // Stopwatch
                        0 -> if (Design.isNew) { drawCircle(tint, 8f * u, style = st); drawCircle(tint, 4f * u, style = st); drawCircle(tint, 1.5f * u) } else { drawArc(tint, -60f, 330f, false, Offset(2 * u, 2 * u), Size(16 * u, 16 * u), style = st); line(10f, 10f, 7f, 7f) }
                        // Checklist
                        1 -> { drawCircle(tint, 3f * u, Offset(5 * u, 5 * u), style = st); drawCircle(tint, 3f * u, Offset(5 * u, 15 * u), style = st); line(11f, 5f, 18f, 5f); line(11f, 15f, 18f, 15f) }
                        // Ghadi: chune hue tab par bhari hui
                        2 -> {
                            val hand = if (on && !Design.isNew) tc(0xFF221D33) else tint
                            if (on && !Design.isNew) drawCircle(tint, 9f * u) else drawCircle(tint, 8f * u, style = st)
                            drawLine(hand, Offset(10 * u, 5 * u), Offset(10 * u, 10 * u), 1.7f * u, StrokeCap.Round)
                            drawLine(hand, Offset(10 * u, 10 * u), Offset(6.5f * u, 10 * u), 1.7f * u, StrokeCap.Round)
                        }
                        // Bar chart
                        3 -> listOf(1.5f to 9f, 8f to 3f, 14.5f to 6f).forEach { (x, y) ->
                            drawRoundRect(tint, Offset(x * u, y * u), Size(4 * u, (18f - y) * u), CornerRadius(u), style = st)
                        }
                        // Gear (Setup)
                        else -> {
                            drawCircle(tint, 5.5f * u, style = st)
                            drawCircle(tint, 1.8f * u, style = st)
                            for (k in 0 until 8) {
                                val a = Math.toRadians(k * 45.0)
                                val x = Math.cos(a).toFloat()
                                val y = Math.sin(a).toFloat()
                                line(10f + x * 6f, 10f + y * 6f, 10f + x * 8.5f, 10f + y * 8.5f)
                            }
                        }
                    }
                }
                Text(name, fontSize = 12.sp, color = tint, maxLines = 1)
            }
        }
    }
}

/** Nexo ka logo: lilac box me teen parton wala nishaan. */
@Composable
private fun NexoLogo() {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(Brush.linearGradient(listOf(tc(0xFFC9BCFF), Violet))), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(22.dp)) {
            val u = size.width / 24f
            val st = Stroke(2.2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val ink = tc(0xFF14102B)
            drawPath(Path().apply { moveTo(12 * u, 3 * u); lineTo(21 * u, 8 * u); lineTo(12 * u, 13 * u); lineTo(3 * u, 8 * u); close() }, ink, style = st)
            listOf(12f, 16f).forEach { y ->
                drawPath(Path().apply { moveTo(3 * u, y * u); lineTo(12 * u, (y + 5) * u); lineTo(21 * u, y * u) }, ink, style = st)
            }
        }
    }
}

/** Box ke border ki chamak: upar lilac, beech me halki, neeche violet. */
val NexoEdge get() = Brush.linearGradient(themed(listOf(tc(0x4D8B5CF6), tc(0x4D8B5CF6)), listOf(tc(0xCCC9BCFF), Color(0x26FFFFFF), tc(0x999F8CFF))))

/** Box ke andar har cheez ka apna chhota box. */
fun Modifier.nexoTile(pad: Dp = 12.dp): Modifier {
    if (Design.isNew) return spatial(16.dp, 6.dp).padding(pad)
    val shape = RoundedCornerShape(themed(16, 18).dp)
    return clip(shape).background(themed(tc(0x99191330), Color(0x14FFFFFF)))
        .border(1.dp, themed(SolidColor(tc(0x2E8B5CF6)), Brush.linearGradient(listOf(tc(0x80B4A5FF), Color(0x1AFFFFFF), tc(0x4D9F8CFF)))), shape)
        .padding(pad)
}

/** Timers screen ke upar wala sliders icon. */
@Composable
fun SlidersIcon(tint: Color) {
    Canvas(Modifier.size(22.dp)) {
        val u = size.width / 20f
        listOf(4f to 13f, 10f to 6f, 16f to 12f).forEach { (y, x) ->
            drawLine(tint, Offset(2 * u, y * u), Offset(18 * u, y * u), 1.6f * u, StrokeCap.Round)
            drawCircle(tc(0xFF06060C), 2.4f * u, Offset(x * u, y * u))
            drawCircle(tint, 2.4f * u, Offset(x * u, y * u), style = Stroke(1.6f * u))
        }
    }
}
