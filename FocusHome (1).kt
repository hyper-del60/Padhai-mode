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
fun HomeHeader(streak: Int) {
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    val greet = if (hour < 12) "Good morning" else if (hour < 17) "Good afternoon" else "Good evening"
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = Ds.Margin, end = Ds.Margin, top = 28.dp, bottom = 12.dp)) {
        Row(
            Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.1f)).border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White))
            Text(
                (if (streak > 0) "$greet · $streak-day streak" else greet).uppercase(), Modifier.padding(start = 8.dp),
                fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.8f)
            )
        }
        Text("Focus", Modifier.padding(top = 10.dp), fontSize = 40.sp, fontWeight = FontWeight.Bold, color = Ds.Ink)
    }
}

/** Screenshot jaisa pill: chuna hua safed, baaki kaanch. */
@Composable
private fun GlassPill(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(50.dp).lift(CircleShape, if (selected) 10.dp else 0.dp).clip(CircleShape)
            .background(if (selected) Color.White else Color.White.copy(alpha = 0.07f))
            .border(1.dp, Color.White.copy(alpha = if (selected) 0f else 0.18f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (selected) Color(0xFF14121F) else Color.White, maxLines = 1)
    }
}

@Composable
fun ThemePicker() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(Modifier.fillMaxWidth().dsCard().padding(Ds.Margin)) {
        Text("THEME", fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, color = Ds.Muted)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.spacedBy(6.dp)) {
            themeNames.forEachIndexed { i, name -> GlassPill(name, themeId == i, Modifier.weight(1f)) { pickTheme(ctx, i) } }
        }
    }
}

@Composable
fun HomeHero(minutes: Int, todayMs: Long, goalMin: Int, onGoal: () -> Unit, onOptions: () -> Unit, onPlay: () -> Unit, alertsOn: Boolean, onBell: () -> Unit) {
    val goalMs = goalMin * 60_000L
    val goalText = if (goalMin <= 0) (if (todayMs >= 60_000L) nice(todayMs) + " today • set a goal" else "Tap to set a daily goal")
        else if (todayMs >= goalMs) "Goal reached: " + nice(todayMs)
        else nice(todayMs) + " of " + nice(goalMs)
    Column(Modifier.fillMaxWidth().dsCard().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        DialRing(minutes / 180f, "%02d:00".format(minutes), "Focus time") {}
        GlassPill("Start focus", true, Modifier.fillMaxWidth().padding(top = 20.dp), onPlay)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.spacedBy(10.dp)) {
            GlassPill("Options", false, Modifier.weight(1f), onOptions)
            GlassPill(if (alertsOn) "Alerts on" else "Alerts off", false, Modifier.weight(1f), onBell)
        }
    }
    Row(Modifier.fillMaxWidth().dsCard().clickable(onClick = onGoal).padding(Ds.Margin), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(Ic.Target)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text("Today's goal", fontSize = 13.sp, color = Ds.Muted)
            Text(goalText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.Ink)
            if (goalMin > 0) Box(Modifier.padding(top = 8.dp)) { ThinProgress(todayMs.toFloat() / goalMs) }
        }
        NIcon(Ic.Next, 20.dp, Ds.Muted)
    }
    ThemePicker()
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
