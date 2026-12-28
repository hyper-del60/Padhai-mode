package com.padhai.mode

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val V = Color(0xFF8B5CF6)
private val Soft = Color(0xFFB9A2FF)
private val Gray = Color(0xFFB4B1C8)

private fun Modifier.glowCard() = clip(RoundedCornerShape(22.dp))
    .background(Brush.verticalGradient(listOf(Color(0xFF17122B), Color(0xFF0D0B18))))
    .border(1.dp, V.copy(alpha = 0.35f), RoundedCornerShape(22.dp))

private fun DrawScope.line(x1: Float, y1: Float, x2: Float, y2: Float, c: Color) =
    drawLine(c, Offset(x1 * size.width, y1 * size.height), Offset(x2 * size.width, y2 * size.height), 2.dp.toPx(), StrokeCap.Round)

private fun DrawScope.shape(c: Color, vararg p: Float) {
    val path = Path().apply {
        moveTo(p[0] * size.width, p[1] * size.height)
        for (i in 2 until p.size step 2) lineTo(p[i] * size.width, p[i + 1] * size.height)
        close()
    }
    drawPath(path, c)
}

@Composable
private fun IconButtonBox(onClick: () -> Unit, size: Int = 44, bg: Color = Color.Transparent, draw: DrawScope.() -> Unit) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(bg).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(22.dp), draw)
    }
}

@Composable
fun HomeHeader(onMenu: () -> Unit, onCrown: () -> Unit) {
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    val greet = if (hour < 12) "Good Morning," else if (hour < 17) "Good Afternoon," else "Good Evening,"
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            IconButtonBox(onMenu) { listOf(0.2f, 0.5f, 0.8f).forEach { line(0.05f, it, 0.95f, it, Color.White) } }
            IconButtonBox(onCrown) { shape(Color(0xFFFFC83D), 0f, 0.2f, 0.28f, 0.5f, 0.5f, 0.1f, 0.72f, 0.5f, 1f, 0.2f, 0.85f, 0.85f, 0.15f, 0.85f) }
        }
        Text(greet, fontSize = 18.sp, color = Soft)
        Text("Focus On Your Goals ✨", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text("Small steps. Big changes.", fontSize = 13.sp, color = Gray)
    }
}

@Composable
fun HomeHero(minutes: Int, goal: String, onGoal: () -> Unit, onOptions: () -> Unit, onPlay: () -> Unit, alertsOn: Boolean, onBell: () -> Unit) {
    Row(Modifier.fillMaxWidth().glowCard().clickable(onClick = onGoal).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(36.dp)) {
            listOf(0.5f, 0.3f).forEach { drawCircle(Soft, size.width * it, style = Stroke(3.dp.toPx())) }
            drawCircle(Soft, size.width * 0.1f)
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text("Today's Goal", fontSize = 12.sp, color = Gray)
            Text(goal, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        }
        Text("›", fontSize = 26.sp, color = Color.White)
    }
    Column(Modifier.fillMaxWidth().glowCard().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        DialRing(minutes / 180f, "%02d:00".format(minutes), "Focus Time") {}
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            IconButtonBox(onOptions, bg = Color(0xFF1D1834)) {
                listOf(0.2f to 0.7f, 0.5f to 0.3f, 0.8f to 0.6f).forEach { (y, x) ->
                    line(0f, y, 1f, y, Soft); drawCircle(Soft, 3.dp.toPx(), Offset(x * size.width, y * size.height))
                }
            }
            IconButtonBox(onPlay, 60, V) { shape(Color.White, 0.25f, 0.1f, 0.9f, 0.5f, 0.25f, 0.9f) }
            IconButtonBox(onBell, bg = Color(0xFF1D1834)) {
                val c = if (alertsOn) Soft else Color(0xFF5E5A73)
                shape(c, 0.1f, 0.75f, 0.25f, 0.6f, 0.28f, 0.25f, 0.5f, 0.08f, 0.72f, 0.25f, 0.75f, 0.6f, 0.9f, 0.75f)
                drawCircle(c, 2.5.dp.toPx(), Offset(size.width / 2, size.height * 0.9f))
            }
        }
    }
}

@Composable
fun QuoteCard() {
    Box(Modifier.fillMaxWidth().height(130.dp).glowCard()) {
        Canvas(Modifier.fillMaxSize()) {
            shape(V.copy(alpha = 0.35f), 0f, 1f, 0f, 0.8f, 0.25f, 0.55f, 0.42f, 0.75f, 0.68f, 0.45f, 1f, 0.78f, 1f, 1f)
            shape(Color(0xFF2A1B55), 0f, 1f, 0.15f, 0.82f, 0.38f, 0.93f, 0.6f, 0.68f, 0.85f, 0.92f, 1f, 0.85f, 1f, 1f)
        }
        Text("“ Discipline is the bridge\n   between goals and success.", Modifier.padding(18.dp), fontSize = 14.sp, color = Color.White)
    }
}

@Composable
fun SplashScreen() {
    Box(Modifier.fillMaxSize().background(Color(0xFF07050F)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            for (i in 0..9) {
                val y = size.height * (0.68f + i * 0.008f)
                val wave = Path().apply {
                    moveTo(0f, y + size.height * 0.1f)
                    cubicTo(size.width * 0.35f, y - size.height * 0.08f, size.width * 0.6f, y + size.height * 0.06f, size.width, y - size.height * 0.16f)
                }
                drawPath(wave, V.copy(alpha = 0.25f), style = Stroke(1.5.dp.toPx()))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(96.dp)) {
                shape(V.copy(alpha = 0.45f), 0.5f, 0.5f, 1f, 0.72f, 0.5f, 0.96f, 0f, 0.72f)
                shape(V.copy(alpha = 0.75f), 0.5f, 0.27f, 1f, 0.5f, 0.5f, 0.73f, 0f, 0.5f)
                shape(Soft, 0.5f, 0.02f, 1f, 0.27f, 0.5f, 0.52f, 0f, 0.27f)
            }
            Text("Focus", Modifier.padding(top = 18.dp), fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text("Plan • Focus • Achieve", fontSize = 15.sp, color = Soft)
            val p = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0.05f) }
            androidx.compose.runtime.LaunchedEffect(Unit) { p.animateTo(1f, androidx.compose.animation.core.tween(1200)) }
            Box(Modifier.padding(top = 80.dp).width(140.dp).height(4.dp).clip(CircleShape).background(Color(0xFF241D3D))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(p.value).background(V))
            }
        }
    }
}
