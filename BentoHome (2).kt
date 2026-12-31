package com.padhai.mode

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val BInk = Color(0xFFFFFFFF)
private val BSoft = Color(0xFF9AA0A8)

/** Photo jaisa background: kaala base, upar-left teal, right me indigo. */
@Composable
fun BentoBackground() {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Color(0xFF0F1014))
        fun glow(c: Long, x: Float, y: Float, r: Float) {
            val o = Offset(size.width * x, size.height * y)
            drawCircle(Brush.radialGradient(listOf(Color(c), Color.Transparent), o, size.width * r), size.width * r, o)
        }
        glow(0xFF173A40, 0.1f, 0.12f, 1.1f)
        glow(0xAA251F42, 1f, 0.46f, 0.9f)
        glow(0x88102B2C, 0.45f, 0.85f, 0.9f)
    }
}

/** Glass tile. */
fun Modifier.bento(pad: Int = 18): Modifier {
    val s = RoundedCornerShape(28.dp)
    return clip(s)
        .background(Brush.verticalGradient(listOf(Color(0xD91D232D), Color(0xD914171F))))
        .border(1.dp, Brush.linearGradient(listOf(Color(0x40FFFFFF), Color(0x10FFFFFF))), s)
        .padding(pad.dp)
}

@Composable
fun BentoStat(label: String, value: String, modifier: Modifier, extra: @Composable ColumnScope.() -> Unit = {}) {
    Column(modifier.bento(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, fontSize = 13.sp, color = BSoft)
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = BInk)
        extra()
    }
}

private fun bentoTime(ms: Long): String {
    val m = ms / 60_000L
    return if (m < 60) "${m}m" else "${m / 60}h ${m % 60}m"
}

@Composable
fun BentoHome(
    todayMs: Long, monthMs: Long, streak: Int, goalMin: Int, serviceOn: Boolean,
    minutes: Float, onMinutes: (Float) -> Unit,
    pomodoro: Int, onPomodoro: (Int) -> Unit,
    profile: String, onProfile: (String) -> Unit,
    onStart: () -> Unit,
    strictRow: @Composable () -> Unit
) {
    val gap = Arrangement.spacedBy(12.dp)
    val full = Modifier.fillMaxWidth()
    Column(full, verticalArrangement = gap) {
        Column(full.bento(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = gap) {
            DialRing(minutes / 180f, "${minutes.toInt()} min", profile) {}
            Row(full, gap, Alignment.CenterVertically) {
            Button(
                onClick = onStart,
                enabled = serviceOn,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF12141A)),
                modifier = Modifier.weight(1f).height(56.dp)
            ) { Text("Start studying", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                AppearanceButton()
            }
            if (!serviceOn) Text("Finish the setup above before you start.", fontSize = 13.sp, color = BSoft)
        }
        Row(full.height(IntrinsicSize.Min), horizontalArrangement = gap) {
            BentoStat("Today", bentoTime(todayMs), Modifier.weight(1f).fillMaxHeight()) {
                val f = if (goalMin > 0) (todayMs / (goalMin * 60_000f)).coerceIn(0f, 1f) else 0f
                Spacer(Modifier.weight(1f))
                Box(full.height(6.dp).clip(RoundedCornerShape(50)).background(Color(0x22FFFFFF))) {
                    Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(Color.White))
                }
                Text("Goal ${bentoTime(goalMin * 60_000L)}", fontSize = 12.sp, color = BSoft)
            }
            Column(Modifier.weight(1f), verticalArrangement = gap) {
                BentoStat("Streak", "$streak days", full)
                BentoStat("This month", bentoTime(monthMs), full)
            }
        }
        Column(full.bento(), verticalArrangement = gap) {
            Text("Session length", fontWeight = FontWeight.SemiBold, color = BInk)
            StudySlider(minutes, onMinutes)
            Row(full, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(25, 45, 60, 90).forEach { m ->
                    ProfileChip("$m", minutes.toInt() == m) { onMinutes(m.toFloat()) }
                }
            }
        }
        Row(full.height(IntrinsicSize.Min), horizontalArrangement = gap) {
            BentoStat("Pomodoro", pomoLabel(pomodoro), Modifier.weight(1f).fillMaxHeight().clickable { onPomodoro(nextPomo(pomodoro)) })
            BentoStat("Profile", profile, Modifier.weight(1f).fillMaxHeight().clickable {
                val all = listOf("Exam Mode", "Lecture", "Deep Work", "Coding")
                onProfile(all[(all.indexOf(profile) + 1) % all.size])
            }) { Text("Tap to change", fontSize = 12.sp, color = BSoft) }
        }
        Box(full.bento()) { strictRow() }
    }
}
