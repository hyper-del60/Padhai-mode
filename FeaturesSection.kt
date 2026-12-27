package com.padhai.mode

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Ek jagah sab features ka ON/OFF. Session shuru karne se pehle yahin se badlo; auto timer par bhi yahi chalte hain. */
@Composable
fun FeaturesSection() {
    val ctx = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Features", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text("Turn each one on or off before you start.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FeatureRow("Block newly installed apps", "Apps installed after the session starts won't open, even in breaks.",
            { Prefs.blockNewInstalls(ctx) }, { Prefs.setBlockNewInstalls(ctx, it) })
        FeatureRow("Tick sound in breaks", "A soft tick every second while a Pomodoro break runs (media volume).",
            { Prefs.tickSound(ctx) }, { Prefs.setTickSound(ctx, it) })
        FeatureRow("Alert when focus / break changes", "A notification with sound and vibration at every Pomodoro change.",
            { Prefs.feature(ctx, "chime", true) }, { Prefs.setFeature(ctx, "chime", it) })
        FeatureRow("Break tips", "Eyes rest, water, stretch ideas in the break alert.",
            { Prefs.feature(ctx, "tips", true) }, { Prefs.setFeature(ctx, "tips", it) })
        FeatureRow("Clock-change warning", "Notify if the phone clock is changed during a session.",
            { Prefs.feature(ctx, "clock", true) }, { Prefs.setFeature(ctx, "clock", it) })
        FeatureRow("Show 7-day history", "Bar chart of your last 7 days on this page.",
            { Prefs.feature(ctx, "history", true) }, { Prefs.setFeature(ctx, "history", it) })
        FeatureRow("Most tried apps", "Counts which blocked apps you tried to open (also shown on this page).",
            { Prefs.feature(ctx, "tempt", true) }, { Prefs.setFeature(ctx, "tempt", it) })
        FeatureRow("Quick presets", "Study, Exam, Revision, Sprint buttons above (one tap sets everything).",
            { Prefs.feature(ctx, "presets", true) }, { Prefs.setFeature(ctx, "presets", it) })
        FeatureRow("Long break every 4 rounds", "After 4 focus rounds the break is longer (15 min or more).",
            { Prefs.feature(ctx, "longbreak", false) }, { Prefs.setFeature(ctx, "longbreak", it) })
        DndRow()
        NoiseRow()
        FeatureRow("Block YouTube Shorts", "Best-effort: pressing Back when the Shorts screen opens in YouTube. May stop working after app updates.",
            { Prefs.feature(ctx, "shorts", false) }, { Prefs.setFeature(ctx, "shorts", it) })
        FeatureRow("Block Instagram Reels", "Best-effort: pressing Back when the Reels screen opens in Instagram. May stop working after app updates.",
            { Prefs.feature(ctx, "reels", false) }, { Prefs.setFeature(ctx, "reels", it) })
        GoalRow()
        SetupCheck()
    }
}

@Composable
private fun GoalRow() {
    val ctx = LocalContext.current
    var g by remember { mutableStateOf(Prefs.goalMinutes(ctx)) }
    val steps = listOf(0, 60, 120, 180, 240, 300)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("Daily goal", fontWeight = FontWeight.Medium)
            Text("Tap to change. Sets the daily progress bar.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = {
            g = steps[(steps.indexOf(g) + 1) % steps.size]
            Prefs.setGoalMinutes(ctx, g)
        }) { Text(if (g == 0) "Off" else if (g % 60 == 0) "${g / 60} h" else "$g min") }
    }
}

@Composable
private fun FeatureRow(title: String, desc: String, get: () -> Boolean, set: (Boolean) -> Unit) {
    var on by remember { mutableStateOf(get()) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(desc, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        NexoSwitch(checked = on, onChange = { on = it; set(it) })
    }
}

/** Zaroori permissions ki sthiti; jo band hai uske saamne Fix button. */
@Composable
private fun SetupCheck() {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(2000); tick++ } }
    tick.let { }

    val cn = ComponentName(ctx, BlockerService::class.java)
    val enabled = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
    val accOk = enabled.contains(cn.flattenToString()) || enabled.contains(cn.flattenToShortString())
    val notifOk = ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
    val batOk = ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)
    val alarmOk = Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun open(i: Intent) { try { ctx.startActivity(i) } catch (_: Exception) { } }

    Text("Setup check", fontWeight = FontWeight.Medium)
    SetupRow("Accessibility (blocker)", accOk) { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    SetupRow("Notifications", notifOk) {
        open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
    }
    SetupRow("Battery: Unrestricted", batOk) { open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
    SetupRow("Exact alarm (auto timers)", alarmOk) {
        open(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName)))
    }
}

@Composable
private fun SetupRow(label: String, ok: Boolean, fix: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            (if (ok) "\u2713 " else "\u2717 ") + label, Modifier.weight(1f),
            color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
        )
        if (!ok) TextButton(onClick = fix) { Text("Fix") }
    }
}

@Composable
private fun DndRow() {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(Prefs.feature(ctx, "dnd", false)) }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(2000); tick++ } }
    tick.let { }
    val granted = ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("Mute notifications in focus", fontWeight = FontWeight.Medium)
            Text("Do Not Disturb during focus time only; alarms and priority calls still ring.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (on && !granted) {
                TextButton(onClick = {
                    try { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) } catch (_: Exception) { }
                }) { Text("Grant Do Not Disturb access") }
            }
        }
        NexoSwitch(checked = on, onChange = { on = it; Prefs.setFeature(ctx, "dnd", it) })
    }
}

@Composable
private fun NoiseRow() {
    val ctx = LocalContext.current
    var m by remember { mutableStateOf(Prefs.noiseMode(ctx)) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("Focus sound", fontWeight = FontWeight.Medium)
            Text("Plays during focus time only (media volume). Tap to change.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = { m = (m + 1) % 3; Prefs.setNoiseMode(ctx, m) }) {
            Text(listOf("Off", "Brown noise", "White noise")[m])
        }
    }
}
