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

private val Lilac = Color(0xFFB7A6FF)
private val Violet = Color(0xFF8F78FF)
private val Night = Color(0xFF07070C)
private val Dim = Color(0xFF9C9AB0)
private val Edge = Color(0x22FFFFFF)

val TabTitles = listOf("Nexo", "Blocking & Rules", "Auto Timers", "Progress & Setup")
val TabSubs = listOf("Only allowed apps open while you focus", "Strict shields, Pomodoro and alerts", "Scheduled focus routines", "Analytics and system health")

/** Silk background: gehra kaala, upar halki purple roshni, neeche lehrein. */
@Composable
fun NexoBackground(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF12102A), Night, Night)))) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            for (i in 0..6) {
                val y = h * 0.70f + i * h * 0.018f
                val p = Path().apply {
                    moveTo(0f, y)
                    cubicTo(w * 0.3f, y - h * 0.08f, w * 0.55f, y + h * (0.13f - i * 0.012f), w, y - h * 0.09f)
                }
                drawPath(p, Brush.horizontalGradient(listOf(Violet.copy(alpha = 0.22f), Color(0x22C8C8FF), Color(0x186080A0))), style = Stroke(1.5.dp.toPx()))
            }
        }
        content()
    }
}

@Composable
fun NexoHeader(title: String, sub: String, action: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(20.dp, 16.dp, 20.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(Color(0xFFC9BCFF), Violet))))
                Spacer(Modifier.width(10.dp))
                Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            Text(sub, fontSize = 13.sp, color = Dim, modifier = Modifier.padding(top = 4.dp))
        }
        action()
    }
}

@Composable
fun DialRing(fraction: Float, value: String, label: String, below: @Composable () -> Unit) {
    Box(Modifier.size(210.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = 13.dp.toPx()
            val at = Offset(s / 2, s / 2)
            val area = Size(size.width - s, size.height - s)
            drawArc(Color(0xFF23222E), 0f, 360f, false, at, area, style = Stroke(s))
            drawArc(Violet, -90f, 360f * fraction.coerceIn(0f, 1f), false, at, area, style = Stroke(s, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontSize = 13.sp, color = Dim)
            Text(value, fontSize = 40.sp, fontWeight = FontWeight.Bold)
            below()
        }
    }
}

@Composable
fun NexoTabBar(selected: Int, onSelect: (Int) -> Unit) {
    val shape = RoundedCornerShape(30.dp)
    Row(Modifier.navigationBarsPadding().padding(16.dp, 8.dp, 16.dp, 12.dp).fillMaxWidth().clip(shape)
        .background(Color(0xEE161522)).border(1.dp, Edge, shape).padding(6.dp)) {
        listOf("Focus", "Rules", "Timers", "Stats").forEachIndexed { i, name ->
            val on = i == selected
            val tint = if (on) Color.White else Dim
            Column(Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(if (on) Lilac.copy(alpha = 0.2f) else Color.Transparent)
                .clickable { onSelect(i) }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(20.dp)) {
                    val u = size.width / 20f
                    val st = Stroke(1.7f * u, cap = StrokeCap.Round)
                    fun line(a: Float, b: Float, c: Float, d: Float) = drawLine(tint, Offset(a * u, b * u), Offset(c * u, d * u), 1.7f * u, StrokeCap.Round)
                    when (i) {
                        0 -> { drawCircle(tint, 8f * u, style = st); line(10f, 5.5f, 10f, 10f); line(10f, 10f, 13f, 12f) }
                        1 -> drawPath(Path().apply { moveTo(10 * u, 2 * u); lineTo(17 * u, 5 * u); quadraticBezierTo(17 * u, 15 * u, 10 * u, 18 * u); quadraticBezierTo(3 * u, 15 * u, 3 * u, 5 * u); close() }, tint, style = st)
                        2 -> { drawRoundRect(tint, Offset(3 * u, 4 * u), Size(14 * u, 13 * u), CornerRadius(3 * u), style = st); line(3f, 8.5f, 17f, 8.5f); line(7f, 2f, 7f, 5f); line(13f, 2f, 13f, 5f) }
                        else -> { line(5f, 16f, 5f, 10f); line(10f, 16f, 10f, 4f); line(15f, 16f, 15f, 8f) }
                    }
                }
                Text(name, fontSize = 12.sp, color = tint)
            }
        }
    }
}
