package com.padhai.mode

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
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

/** Settings ke folders: folder par tap karo to uske andar ki cheezein khulti hain. Har feature ka ON/OFF yahin hai. */
@Composable
fun SettingsFolders(pomodoro: Int, tab: Int, openPomo: () -> Unit = {}, slot: @Composable () -> Unit = {}) {
    val ctx = LocalContext.current
    val blocking = listOf(
        Prefs.blockNewInstalls(ctx), Prefs.feature(ctx, "web", false),
        Prefs.feature(ctx, "shorts", false), Prefs.feature(ctx, "reels", false), UninstallGuard.isOn(ctx), AdultSwitch.isOn(ctx)
    ).count { it }
    val focus = listOf(Prefs.feature(ctx, "dnd", false), Prefs.feature(ctx, "clock", true), Prefs.feature(ctx, "presets", true)).count { it }
    val goal = Prefs.goalMinutes(ctx)

    if (tab == 1) {

    FolderCard("Blocking", "$blocking of 6 on") {
        slot()
        FeatureRow("Block newly installed apps", "Apps installed after the session starts won't open, even in breaks.",
            { Prefs.blockNewInstalls(ctx) }, { Prefs.setBlockNewInstalls(ctx, it) })
        UninstallRow()
        AdultRow()
        WebsiteRow()
        FeatureRow("Block YouTube Shorts", "Best-effort: pressing Back when the Shorts screen opens in YouTube. May stop working after app updates.",
            { Prefs.feature(ctx, "shorts", false) }, { Prefs.setFeature(ctx, "shorts", it) })
        FeatureRow("Block Instagram Reels", "Best-effort: pressing Back when the Reels screen opens in Instagram. May stop working after app updates.",
            { Prefs.feature(ctx, "reels", false) }, { Prefs.setFeature(ctx, "reels", it) })
    }
    if (Design.isNew) Box(Modifier.clickable(onClick = openPomo)) {
        FolderCard("Pomodoro", if (pomodoro == 0) "Off" else pomoLabel(pomodoro)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Ic.Clock)
                Text("Alerts, long break and custom times", Modifier.weight(1f).padding(horizontal = 12.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                NIcon(Ic.Next, 18.dp, Ds.Muted)
            }
        }
    } else FolderCard("Pomodoro", if (pomodoro == 0) "Off" else pomoLabel(pomodoro)) {
        FeatureRow("Alert when focus / break changes", "A notification with sound and vibration at every Pomodoro change.",
            { Prefs.feature(ctx, "chime", true) }, { Prefs.setFeature(ctx, "chime", it) })
        FeatureRow("Break tips", "Eyes rest, water, stretch ideas in the break alert.",
            { Prefs.feature(ctx, "tips", true) }, { Prefs.setFeature(ctx, "tips", it) })
        FeatureRow("Long break every 4 rounds", "After 4 focus rounds the break is longer (15 min or more).",
            { Prefs.feature(ctx, "longbreak", false) }, { Prefs.setFeature(ctx, "longbreak", it) })
    }
    FolderCard("Focus & alerts", "$focus of 3 on") {
        DndRow()
        FeatureRow("Clock-change warning", "Notify if the phone clock is changed during a session.",
            { Prefs.feature(ctx, "clock", true) }, { Prefs.setFeature(ctx, "clock", it) })
        FeatureRow("Quick presets", "Study, Exam, Revision, Sprint buttons on the start screen.",
            { Prefs.feature(ctx, "presets", true) }, { Prefs.setFeature(ctx, "presets", it) })
    }
    }
    if (tab == 2) {
        AutoTimerCard()
        BedtimeCard()
    }
    if (tab == 3) {
        val extra: @Composable () -> Unit = {
            if (Prefs.feature(ctx, "history", true)) HistoryCard()
            if (Prefs.feature(ctx, "tempt", true)) TemptationCard()
            slot()
        }
        if (!Design.isNew) extra()
    FolderCard("Display", if (goal == 0) "Goal off" else "Goal " + (if (goal % 60 == 0) "${goal / 60} h" else "$goal min")) {
        if (!Design.isNew) FeatureRow("New design", "Turn off to go back to the old look.",
            { Design.isNew }, { Design.set(ctx, it) })
        FeatureRow("Show 7-day history", "Bar chart of your last 7 days.",
            { Prefs.feature(ctx, "history", true) }, { Prefs.setFeature(ctx, "history", it) })
        FeatureRow("Most tried apps", "Counts which blocked apps you tried to open.",
            { Prefs.feature(ctx, "tempt", true) }, { Prefs.setFeature(ctx, "tempt", it) })
        GoalRow()
    }
    if (Design.isNew) extra()
    }
}

@Composable
private fun GoalRow() {
    val ctx = LocalContext.current
    var g by remember { mutableStateOf(Prefs.goalMinutes(ctx)) }
    val steps = listOf(0, 60, 120, 180, 240, 300)
    Row(Modifier.fillMaxWidth().nexoTile(), verticalAlignment = Alignment.CenterVertically) {
        if (Design.isNew) {
            IconBadge(Ic.Target)
            Spacer(Modifier.width(12.dp))
        }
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

/** Har feature ka apna matlab wala icon. */
private fun featureIcon(title: String): Ic = when (title) {
    "Block newly installed apps" -> Ic.Grid
    "Block YouTube Shorts" -> Ic.Video
    "Block Instagram Reels" -> Ic.Camera
    "Clock-change warning" -> Ic.Clock
    "Quick presets" -> Ic.Bolt
    "Show 7-day history" -> Ic.Bars
    "New design" -> Ic.Palette
    else -> Ic.Shield
}

@Composable
fun FeatureRow(title: String, desc: String, get: () -> Boolean, set: (Boolean) -> Unit, icon: Boolean = true) {
    var on by remember { mutableStateOf(get()) }
    Row(Modifier.fillMaxWidth().nexoTile(), verticalAlignment = Alignment.CenterVertically) {
        if (Design.isNew && icon) {
            IconBadge(featureIcon(title))
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.Medium)
            if (desc.isNotEmpty()) Text(desc, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        NexoSwitch(checked = on, onChange = { on = it; set(it) })
    }
}

/** Zaroori permissions ki sthiti; jo band hai uske saamne Fix button. */
@Composable
fun SetupCheck() {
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
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    SetupRow("Accessibility", accOk) { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    SetupRow("Notifications", notifOk) {
        open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
    }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    SetupRow("Battery: Unrestricted", batOk) { open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
    SetupRow("Exact alarm", alarmOk) {
        open(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName)))
    }
    }
}

@Composable
private fun RowScope.SetupRow(label: String, ok: Boolean, fix: () -> Unit) {
    Text(
        (if (ok) "\u2713 " else "\u2717 ") + label,
        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Color(0x14FFFFFF)).clickable(enabled = !ok, onClick = fix).padding(12.dp),
        fontSize = 13.sp, color = if (ok) Color(0xFF4ADE80) else MaterialTheme.colorScheme.error
    )
}

@Composable
private fun DndRow() {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(Prefs.feature(ctx, "dnd", false)) }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(2000); tick++ } }
    tick.let { }
    val granted = ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
    Row(Modifier.fillMaxWidth().nexoTile(), verticalAlignment = Alignment.CenterVertically) {
        if (Design.isNew) {
            IconBadge(Ic.BellOff)
            Spacer(Modifier.width(12.dp))
        }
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
private fun WebsiteRow() {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(Prefs.feature(ctx, "web", false)) }
    var allowOnly by remember { mutableStateOf(Prefs.feature(ctx, "web_allow", false)) }
    var editing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    val vpnLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { }
    Column(Modifier.fillMaxWidth().nexoTile(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (Design.isNew) {
                IconBadge(Ic.Globe)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text("Website block", fontWeight = FontWeight.Medium)
                Text(
                    "Reads the address bar in Chrome, Brave, Edge, Samsung Internet, Firefox, Opera, DuckDuckGo and the phone Browser during a session. Adult sites stay blocked in breaks too.",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            NexoSwitch(checked = on, onChange = { on = it; Prefs.setFeature(ctx, "web", it) })
        }
        WebSwitch("Block adult (porn) sites", "web_adult")
        VpnRow()
        if (on) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProfileChip("Block listed sites", !allowOnly) { allowOnly = false; Prefs.setFeature(ctx, "web_allow", false) }
                ProfileChip("Only listed sites", allowOnly) {
                    allowOnly = true
                    Prefs.setFeature(ctx, "web_allow", true)
                    // Har browser me chalne ke liye VPN ki (ek baar) permission chahiye.
                    android.net.VpnService.prepare(ctx)?.let { vpnLauncher.launch(it) }
                }
            }
            val count = webListText(ctx, allowOnly).split('\n', ',', ' ').count { it.isNotBlank() }
            TextButton(onClick = { text = webListText(ctx, allowOnly); editing = true }) {
                Text((if (allowOnly) "Edit allowed sites" else "Edit blocked sites") + " ($count)", fontSize = 13.sp)
            }
            if (allowOnly) {
                Text(
                    if (count == 0) "The list is empty, so every website will be blocked."
                    else "Only these sites open. Browser traffic goes through the Nexo filter (needs VPN permission). Use Chrome.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                WebSwitch("Also block YouTube, Instagram, Facebook and other social sites", "web_social", false)
            }
        }
    }
    if (editing) {
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(if (allowOnly) "Allowed sites" else "Blocked sites") },
            text = {
                Column {
                    Text("One site per line, like youtube.com", fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp))
                }
            },
            confirmButton = { TextButton(onClick = { setWebList(ctx, allowOnly, text); editing = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun WebSwitch(label: String, key: String, byDefault: Boolean = true) {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(Prefs.feature(ctx, key, byDefault)) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).padding(end = 12.dp), fontSize = 14.sp)
        NexoSwitch(checked = on, onChange = { on = it; Prefs.setFeature(ctx, key, it) })
    }
}

/** Website block ki list save/load (block aur allow ki list alag-alag). */
private fun webPrefs(c: Context) =
    c.applicationContext.getSharedPreferences("padhai_prefs", Context.MODE_PRIVATE)

private fun webKey(allowOnly: Boolean) = if (allowOnly) "web_allow_list" else "web_block_list"

private fun webListText(c: Context, allowOnly: Boolean): String =
    webPrefs(c).getString(webKey(allowOnly), "") ?: ""

private fun setWebList(c: Context, allowOnly: Boolean, text: String) {
    webPrefs(c).edit().putString(webKey(allowOnly), text.trim()).apply()
}

@Composable
private fun VpnRow() {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(Prefs.feature(ctx, "web_vpn", false)) }
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { r ->
        if (r.resultCode != android.app.Activity.RESULT_OK) {
            on = false
            Prefs.setFeature(ctx, "web_vpn", false)
        }
    }
    val inner = if (Design.isNew) Modifier.fillMaxWidth().padding(vertical = 8.dp) else Modifier.fillMaxWidth().nexoTile()
    Row(inner, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("Strong block (VPN)", fontWeight = FontWeight.Medium)
            Text(
                "Blocks the sites at network level in every browser, even Realme Browser or a page that is already open and logged in. One-time VPN permission. Allowed apps like YouTube app are not affected.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        NexoSwitch(checked = on, onChange = { v ->
            on = v
            Prefs.setFeature(ctx, "web_vpn", v)
            if (v) {
                val i = android.net.VpnService.prepare(ctx)
                if (i != null) launcher.launch(i)
            }
        })
    }
    var browserOnly by remember { mutableStateOf(Prefs.feature(ctx, "web_vpn_browser", true)) }
    Row(inner, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("VPN only while a browser is open", fontWeight = FontWeight.Medium)
            Text(
                if (on) "In a session the VPN starts when you open Chrome or any browser, and turns off as soon as you leave it."
                else "Turn on Strong block (VPN) first.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        NexoSwitch(checked = browserOnly, enabled = on, onChange = {
            browserOnly = it
            Prefs.setFeature(ctx, "web_vpn_browser", it)
        })
    }
}
