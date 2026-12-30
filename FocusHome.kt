package com.padhai.mode

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val V get() = tc(0xFF8B5CF6)
private val Soft get() = tc(0xFFB9A2FF)

@Composable
fun HomeHeader(streak: Int, onSetup: () -> Unit) {
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    val greet = if (hour < 12) "Good morning" else if (hour < 17) "Good afternoon" else "Good evening"
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Ds.Margin, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.End) {
            Row(
                Modifier.height(40.dp).clip(CircleShape).background(Ds.Card).border(1.dp, Ds.Edge, CircleShape)
                    .clickable(onClick = onSetup).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NIcon(Ic.Gear, 18.dp)
                Text("Progress & Setup", Modifier.padding(start = 8.dp), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Ds.Ink)
            }
        }
        Text(greet, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Ds.Ink)
        if (streak > 0) Text("$streak-day streak", Modifier.padding(top = 4.dp), fontSize = 13.sp, color = Ds.Muted)
    }
}

@Composable
private fun RoundAction(ic: Ic, label: String, onClick: () -> Unit, main: Boolean = false) {
    Column(Modifier.width(80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.height(64.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(if (main) 64.dp else 52.dp).clip(CircleShape)
                    .background(if (main) Ds.Fill else Ds.Primary.copy(alpha = 0.2f)).clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) { NIcon(ic, if (main) 28.dp else 22.dp, if (main) Ds.OnFill else Ds.Soft) }
        }
        Text(label, Modifier.padding(top = 6.dp), fontSize = 12.sp, color = Ds.Muted, maxLines = 1)
    }
}

@Composable
fun HomeHero(minutes: Int, todayMs: Long, goalMin: Int, onGoal: () -> Unit, onOptions: () -> Unit, onPlay: () -> Unit, alertsOn: Boolean, onBell: () -> Unit) {
    val goalMs = goalMin * 60_000L
    val goalText = if (goalMin <= 0) (if (todayMs >= 60_000L) nice(todayMs) + " today • set a goal" else "Tap to set a daily goal")
        else if (todayMs >= goalMs) "Goal reached: " + nice(todayMs)
        else nice(todayMs) + " of " + nice(goalMs)
    Row(Modifier.fillMaxWidth().dsCard().clickable(onClick = onGoal).padding(Ds.Margin), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(Ic.Target)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text("Today's goal", fontSize = 13.sp, color = Ds.Muted)
            Text(goalText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.Ink)
            if (goalMin > 0) Box(Modifier.padding(top = 8.dp)) { ThinProgress(todayMs.toFloat() / goalMs) }
        }
        NIcon(Ic.Next, 20.dp, Ds.Muted)
    }
    Column(Modifier.fillMaxWidth().dsCard().padding(Ds.Margin), horizontalAlignment = Alignment.CenterHorizontally) {
        DialRing(minutes / 180f, "%02d:00".format(minutes), "Focus time") {}
        Row(Modifier.fillMaxWidth().padding(top = Ds.Margin), Arrangement.SpaceBetween) {
            RoundAction(Ic.Sliders, "Options", onOptions)
            RoundAction(Ic.Play, "Start", onPlay, main = true)
            RoundAction(if (alertsOn) Ic.Bell else Ic.BellOff, if (alertsOn) "Alerts on" else "Alerts off", onBell)
        }
    }
}

@Composable
fun SplashScreen() {
    androidx.compose.runtime.SideEffect { wallScreen = 4 }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Art(ART_LOGO, Modifier.width(120.dp))
            Text("Nexo", Modifier.padding(top = 18.dp), fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Color.White)
            val p = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0.05f) }
            androidx.compose.runtime.LaunchedEffect(Unit) { p.animateTo(1f, androidx.compose.animation.core.tween(1200)) }
            Box(Modifier.padding(top = 80.dp).width(140.dp).height(4.dp).clip(CircleShape).background(tc(0xFF241D3D))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(p.value).background(V))
            }
        }
    }
}
