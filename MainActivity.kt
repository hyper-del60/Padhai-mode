package com.padhai.mode

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow

class MainActivity : ComponentActivity() {
    private var resumed by mutableStateOf(false)

    override fun onResume() {
        super.onResume()
        resumed = true
    }

    override fun onPause() {
        resumed = false
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Design.load(this)
        setContent {
            MaterialTheme(colorScheme = NexoColors, shapes = NexoShapes, typography = themed(androidx.compose.material3.Typography(bodyLarge = androidx.compose.ui.text.TextStyle(fontSize = 15.sp)), androidx.compose.material3.Typography())) {
                NexoBackground { Surface(Modifier.fillMaxSize(), color = Color.Transparent, contentColor = Ink) { App(resumed) } }
            }
        }
    }
}

private val Accent get() = themed(tc(0xFFA78BFA), tc(0xFFB4A5FF))
private val Ink get() = tc(0xFFF4F3FF)
private val Muted get() = themed(tc(0xFFB4B1C8), tc(0xFF9A98B3))
private val Panel get() = themed(tc(0xFF110E22), tc(0xFF0F0F13))
private val PanelHigh get() = themed(tc(0xFF191430), tc(0xFF18181F))
private val Line get() = themed(tc(0xFF2A2350), tc(0xFF26262F))

private val NexoColors get() = darkColorScheme(
    primary = Accent,
    onPrimary = if (greenOn) Color(0xFF07130E) else tc(0xFF14102B),
    primaryContainer = tc(0xFF2A2350),
    onPrimaryContainer = Ink,
    secondaryContainer = PanelHigh,
    onSecondaryContainer = Ink,
    background = Color.Black,
    onBackground = Ink,
    surface = Color.Black,
    onSurface = Ink,
    surfaceVariant = PanelHigh,
    onSurfaceVariant = Muted,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Panel,
    surfaceContainer = Panel,
    surfaceContainerHigh = PanelHigh,
    surfaceContainerHighest = PanelHigh,
    errorContainer = Color(0xFF241014),
    onErrorContainer = Color(0xFFFFD9DE),
    outline = tc(0xFF3A3A46),
    outlineVariant = Line
)

private val NexoShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/** Black screen par halka panel + patli border wala card. */
@Composable
fun NexoCard(
    modifier: Modifier = Modifier,
    color: Color = themed(tc(0xEB1A1433), tc(0xC01F1E2E)),
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = if (Design.isNew) modifier.lift(RoundedCornerShape(22.dp), 12.dp) else modifier,
        shape = RoundedCornerShape(themed(22, 28).dp),
        colors = CardDefaults.cardColors(containerColor = color, contentColor = Ink),
        border = BorderStroke(themed(1f, 1.4f).dp, NexoEdge),
        content = content
    )
}

data class AppItem(val pkg: String, val label: String)

fun isServiceEnabled(ctx: Context): Boolean {
    val enabled = Settings.Secure.getString(
        ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    val cn = ComponentName(ctx, BlockerService::class.java)
    return enabled.split(':').any {
        it.equals(cn.flattenToString(), true) || it.equals(cn.flattenToShortString(), true)
    }
}

suspend fun loadApps(ctx: Context): List<AppItem> = withContext(Dispatchers.IO) {
    val pm = ctx.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    pm.queryIntentActivities(intent, 0)
        .map { AppItem(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
        .filter { it.pkg != ctx.packageName }
        .distinctBy { it.pkg }
        .sortedBy { it.label.lowercase() }
}

fun startOfDay(): Long {
    val c = java.util.Calendar.getInstance()
    c.set(java.util.Calendar.HOUR_OF_DAY, 0)
    c.set(java.util.Calendar.MINUTE, 0)
    c.set(java.util.Calendar.SECOND, 0)
    c.set(java.util.Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

fun startOfMonth(): Long {
    val c = java.util.Calendar.getInstance()
    c.set(java.util.Calendar.DAY_OF_MONTH, 1)
    c.set(java.util.Calendar.HOUR_OF_DAY, 0)
    c.set(java.util.Calendar.MINUTE, 0)
    c.set(java.util.Calendar.SECOND, 0)
    c.set(java.util.Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

fun fmtStudy(ms: Long): String {
    val totalMin = ms / 60_000L
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        h == 0L -> "$m min"
        h == 1L -> "1 hr $m min"
        else -> "$h hrs $m min"
    }
}

fun fmt(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

fun isIgnoringBattery(ctx: Context): Boolean {
    val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(ctx.packageName)
}

fun tryStart(ctx: Context, intent: Intent): Boolean =
    try {
        ctx.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }

fun openAppInfo(ctx: Context) {
    tryStart(
        ctx,
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
    )
}

fun openBatterySettings(ctx: Context) {
    val direct = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:${ctx.packageName}")
    )
    if (tryStart(ctx, direct)) return
    if (tryStart(ctx, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))) return
    openAppInfo(ctx)
}

private const val DAILY_GOAL_MIN = 120
private val StudyProfiles = listOf("Exam Mode", "Lecture", "Deep Work", "Coding")

fun fmtHms(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d:%02d", total / 3600, (total % 3600) / 60, total % 60)
}

@Composable
fun App(resumed: Boolean) {
    var splash by rememberSaveable { mutableStateOf(Design.isNew) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(1200L); splash = false }
    if (splash) {
        SplashScreen()
        return
    }
    val ctx = LocalContext.current
    var screen by remember { mutableStateOf("home") }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var allowed by remember { mutableStateOf(Prefs.getAllowed(ctx)) }
    var session by remember { mutableStateOf(0) }
    var minutes by rememberSaveable { mutableStateOf(60f) }
    var strict by rememberSaveable { mutableStateOf(true) }
    var profile by rememberSaveable { mutableStateOf(Prefs.getProfile(ctx).ifEmpty { StudyProfiles[0] }) }
    var pomodoro by rememberSaveable { mutableStateOf(ctx.getSharedPreferences("padhai_prefs", 0).getInt("ui_pomo", 0)) }

    // Timer sirf tab chalta hai jab app saamne ho aur session chal raha ho (battery bachti hai).
    LaunchedEffect(resumed, session) {
        now = System.currentTimeMillis()
        if (!resumed) return@LaunchedEffect
        Schedule.setAlarms(ctx)
        if (Prefs.isActive(ctx)) KeepAliveService.start(ctx)
        while (true) {
            Schedule.runDue(ctx)
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    // Ye system se poochne wale check har second nahi, sirf app par wapas aane par hote hain.
    val serviceOn = remember(resumed, session) { isServiceEnabled(ctx) }
    val batteryOk = remember(resumed, session) { isIgnoringBattery(ctx) }

    Crossfade(targetState = screen, label = "screen") { current ->
        if (current == "pick") {
            PickScreen(initial = allowed) { chosen ->
                // Strict session me list nahi badalti; bina strict ke "Edit" se badal sakte hain.
                if (!Prefs.isActive(ctx) || !Prefs.isStrict(ctx)) {
                    allowed = chosen
                    Prefs.setAllowed(ctx, chosen)
                }
                screen = "home"
            }
        } else {
            HomeScreen(
                now = now,
                serviceOn = serviceOn,
                batteryOk = batteryOk,
                allowed = allowed,
                allowedCount = allowed.size,
                minutes = minutes,
                onMinutes = { minutes = it },
                strict = strict,
                onStrict = { strict = it },
                profile = profile,
                onProfile = { profile = it },
                pomodoro = pomodoro,
                onPomodoro = { pomodoro = it; ctx.getSharedPreferences("padhai_prefs", 0).edit().putInt("ui_pomo", it).apply() },
                onPick = { screen = "pick" },
                refresh = {
                    now = System.currentTimeMillis()
                    session++
                }
            )
        }
    }
}

@Composable
fun HomeScreen(
    now: Long,
    serviceOn: Boolean,
    batteryOk: Boolean,
    allowed: Set<String>,
    allowedCount: Int,
    minutes: Float,
    onMinutes: (Float) -> Unit,
    strict: Boolean,
    onStrict: (Boolean) -> Unit,
    profile: String,
    onProfile: (String) -> Unit,
    pomodoro: Int,
    onPomodoro: (Int) -> Unit,
    onPick: () -> Unit,
    refresh: () -> Unit
) {
    if (Design.isNew) {
        NewHomeScreen(now, serviceOn, batteryOk, allowed, allowedCount, minutes, onMinutes, strict, onStrict, profile, onProfile, pomodoro, onPomodoro, onPick, refresh)
        return
    }
    val ctx = LocalContext.current
    val left = remember(now) { Prefs.remainingMs(ctx) }
    val active = left > 0L
    // Session log har second nahi, minute me ek baar padhte hain.
    val minuteKey = now / 60_000L
    val todayMs = remember(minuteKey, active) { Prefs.studiedMs(ctx, startOfDay(), now) }
    val monthMs = remember(minuteKey, active) { Prefs.studiedMs(ctx, startOfMonth(), now) }
    val streak = remember(minuteKey, active) { Prefs.streakDays(ctx, now) }
    var confirmStop by remember { mutableStateOf(false) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    if (active) {
        SessionScreen(
            left = left,
            allowed = allowed,
            serviceOn = serviceOn,
            onStopRequest = { confirmStop = true },
            onEdit = onPick
        )
    } else {
        var tab by rememberSaveable { mutableStateOf(0) }
        val strictRow: @Composable () -> Unit = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Strict mode", fontWeight = FontWeight.Medium)
                    Text("Can't stop early; settings and uninstall blocked.", fontSize = 13.sp, color = Muted)
                }
                NexoSwitch(checked = strict, onChange = onStrict)
            }
        }
        Column(Modifier.fillMaxSize()) {
            NexoHeader(TabTitles[tab], TabSubs[tab]) {
                Box(Modifier.size(44.dp).clip(CircleShape).clickable { openAppInfo(ctx) }, contentAlignment = Alignment.Center) { if (tab == 2) SlidersIcon(Muted) else GearIcon(Ink, 24.dp) }
            }
            key(tab) {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (tab) {
                        0 -> {
            StatsCard(
                todayMs = todayMs,
                monthMs = monthMs,
                streak = streak,
                goalFraction = Prefs.goalMinutes(ctx).let { g -> if (g > 0) todayMs.toFloat() / (g * 60_000L).toFloat() else 0f }
            )

            if (!serviceOn) SetupCard()
            NexoCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    DialRing(minutes / 180f, "${minutes.toInt()} min", profile) {
                        TextButton(onClick = { onPomodoro(nextPomo(pomodoro)) }) { Text("Pomo: " + pomoLabel(pomodoro)) }
                    }
            Column(Modifier.fillMaxWidth().nexoTile(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StudySlider(minutes, onMinutes)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(25, 45, 60, 90).forEach { m ->
                    OutlinedButton(
                        onClick = { onMinutes(m.toFloat()) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.dp,
                            if (minutes.toInt() == m) Accent else MaterialTheme.colorScheme.outline
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink),
                        contentPadding = PaddingValues(0.dp)
                    ) { Text("$m min", fontSize = 14.sp) }
                }
            }

            }
            if (allowedCount == 0) {
                Text(
                    "No apps allowed, so only the phone dialer will stay open.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    // Button dabate waqt dobara check: accessibility band ho to session shuru nahi.
                    if (isServiceEnabled(ctx)) {
                        Prefs.setProfile(ctx, profile)
                        Prefs.startSession(ctx, minutes.toInt(), strict, pomodoro)
                        KeepAliveService.start(ctx)
                    }
                    refresh()
                },
                enabled = serviceOn,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Accent,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
            ) { Text("Start studying", fontSize = 17.sp, fontWeight = FontWeight.Medium) }

            if (!serviceOn) {
                Text(
                    "Finish the setup above before you start.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

                }
            }
            NexoCard(Modifier.fillMaxWidth()) { Box(Modifier.padding(12.dp).fillMaxWidth().nexoTile()) { 
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Study Profile",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudyProfiles.forEach { p -> ProfileChip(p, p == profile) { onProfile(p) } }
                }
            }

            } }
            if (Prefs.feature(ctx, "presets", true)) {
                NexoCard(Modifier.fillMaxWidth()) { Box(Modifier.padding(12.dp).fillMaxWidth().nexoTile()) { PresetsRow(minutes.toInt(), strict, pomodoro) { m, s, p ->
                    onMinutes(m.toFloat())
                    onStrict(s)
                    onPomodoro(p)
                }
            } }
            }
            NexoCard(Modifier.fillMaxWidth()) { Box(Modifier.padding(12.dp).fillMaxWidth().nexoTile()) { strictRow() } }
                        }
                        1 -> {
            NexoCard(Modifier.fillMaxWidth()) { Box(Modifier.padding(12.dp).fillMaxWidth().nexoTile()) { strictRow() } }
            NexoCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth().nexoTile(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Allowed apps", fontWeight = FontWeight.Medium)
                            Text(
                                if (allowedCount == 0) "No apps chosen yet" else "$allowedCount chosen",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onPick,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Accent,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) { Text("Choose") }
                    }
                }
            }

            SettingsFolders(pomodoro, 1)
                        }
                        2 -> SettingsFolders(pomodoro, 2)
                        else -> {
                            SettingsFolders(pomodoro, 3) {
                            FolderCard("Setup & tools", if (serviceOn && batteryOk) "All good" else "Needs attention") {
                                SetupCheck()
                                BackgroundRow(batteryOk)
                                GuardLogButton()
                            }
                            }
                        }
                    }
                }
            }
            NexoTabBar(tab) { tab = it }
        }
    }

    if (confirmStop) {
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            title = { Text("Stop the session?") },
            text = { Text("${fmt(left)} left. If you stop, all apps will open again.") },
            confirmButton = {
                TextButton(onClick = {
                    Prefs.stopSession(ctx)
                    KeepAliveService.stop(ctx)
                    confirmStop = false
                    refresh()
                }) { Text("Yes, stop") }
            },
            dismissButton = {
                TextButton(onClick = { confirmStop = false }) { Text("No, keep studying") }
            }
        )
    }
}

/** Chalta hua session: ring timer, blocked count, allowed apps ka grid aur neeche action bar. */
@Composable
fun SessionScreen(
    left: Long,
    allowed: Set<String>,
    serviceOn: Boolean,
    onStopRequest: () -> Unit,
    onEdit: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val strictOn = Prefs.isStrict(ctx)
    val profile = Prefs.getProfile(ctx)
    val blocked = Prefs.blockedCount(ctx)
    val total = Prefs.sessionTotalMs(ctx)
    val fraction = if (total > 0L) left.toFloat() / total.toFloat() else 1f
    val apps by produceState<List<AppItem>>(emptyList(), allowed) {
        value = loadApps(ctx).filter { it.pkg in allowed }
    }
    val status = (if (strictOn) "Strict Mode Active" else "Session Active") +
        (if (profile.isNotEmpty()) " \u2022 $profile" else "") +
        (if (!Prefs.isPomodoro(ctx)) "" else if (Prefs.breakLeftMs(ctx) > 0L)
            " \u2022 Break ${Prefs.breakLeftMs(ctx) / 60_000L + 1}m" else " \u2022 Focus")

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = themed(16, 12).dp, vertical = themed(12, 10).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(themed(12, 10).dp)
        ) {
            if (!serviceOn) SetupCard()

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                InfoChip {
                    Dot(Accent, 8.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(status, fontSize = 12.sp, maxLines = 1)
                }
                InfoChip {
                    ShieldIcon(Muted, 14.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("$blocked blocked", fontSize = 12.sp, color = Muted, maxLines = 1)
                }
            }

            Prefs.pomodoroPhase(ctx)?.let { (isBreak, phaseLeft) ->
                if (phaseLeft < left) {
                    val at = android.text.format.DateFormat.getTimeFormat(ctx)
                        .format(java.util.Date(System.currentTimeMillis() + phaseLeft))
                    Text(
                        (if (isBreak) "Break \u2022 focus starts at " else "Focus \u2022 break starts at ") +
                            at + " (in " + fmtHms(phaseLeft) + ")",
                        fontSize = 14.sp,
                        color = Muted
                    )
                }
            }

            TimerRing(fraction = fraction, timeText = fmtHms(left))

            Text(
                "Focusing until " + android.text.format.DateFormat.getTimeFormat(ctx)
                    .format(java.util.Date(System.currentTimeMillis() + left)),
                fontSize = 13.sp,
                color = Muted
            )

            SessionSoundCard()

            NexoCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(themed("Allowed apps", "Allowed Apps"), fontSize = themed(16, 14).sp, fontWeight = themed(FontWeight.SemiBold, FontWeight.Medium))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${apps.size}",
                            Modifier.clip(CircleShape).background(PanelHigh).border(1.dp, Line, CircleShape).padding(horizontal = 9.dp, vertical = 2.dp),
                            fontSize = 11.sp, color = Muted
                        )
                        Spacer(Modifier.weight(1f))
                        if (!strictOn) {
                            Text("Edit", Modifier.clip(CircleShape).clickable(onClick = onEdit).padding(horizontal = 8.dp, vertical = 4.dp), fontSize = 13.sp, color = Accent)
                        }
                    }
                    if (allowed.isEmpty()) {
                        Text(
                            "No apps allowed, so only the phone dialer will stay open.",
                            fontSize = 12.sp,
                            color = Muted
                        )
                    }
                    apps.chunked(4).forEach { rowApps ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowApps.forEach { app -> AllowedAppTile(app, Modifier.weight(1f)) }
                            repeat(4 - rowApps.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            if (strictOn) EmergencyButton()
            GuardLogButton("View guard log \u2192")
            Spacer(Modifier.height(4.dp))
        }

        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Line)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .background(Panel)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = {
                    if (strictOn) {
                        Toast.makeText(
                            ctx,
                            "Strict mode is on. You can't stop until the time is up.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        onStopRequest()
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                if (strictOn) {
                    if (Design.isNew) NIcon(Ic.Shield, 16.dp, Ink) else PauseIcon(Ink, 14.dp)
                    Spacer(Modifier.width(6.dp))
                }
                // Strict me pause hota hi nahi, isliye naya label sach batata hai.
                Text(if (strictOn) themed("Strict mode on", "Pause (Strict Mode)") else "Stop session", fontSize = 13.sp, maxLines = 1)
            }
            Button(
                onClick = { (ctx as? Activity)?.moveTaskToBack(true) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (greenOn) Color(0xFF2F8F68) else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (greenOn) Color(0xFF07130E) else Accent
                ),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                LockIcon(if (greenOn) Color(0xFF07130E) else Accent, 15.dp)
                Spacer(Modifier.width(6.dp))
                Text("Keep focused", fontSize = 13.sp, maxLines = 1)
            }
        }
    }
}

/** Session ke beech me awaaz badlo. BlockerService ye settings khud padhta rehta hai, isliye turant lagti hain. */
@Composable
fun SessionSoundCard() {
    val ctx = LocalContext.current
    var sound by remember { mutableStateOf(Prefs.noiseMode(ctx)) }
    var alert by remember { mutableStateOf(Prefs.feature(ctx, "chime", true)) }
    NexoCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Soundscape", fontSize = themed(16, 14).sp, fontWeight = themed(FontWeight.SemiBold, FontWeight.Medium))
            Row(Modifier.fillMaxWidth().clip(CircleShape).background(PanelHigh).border(1.dp, Line, CircleShape).padding(3.dp)) {
                listOf(0 to "Off", 4 to "Alpha binaural", 3 to "Singing bowl").forEach { (mode, label) ->
                    val on = sound == mode
                    Text(
                        label,
                        Modifier.weight(if (mode == 0) 0.6f else 1.2f).clip(CircleShape)
                            .background(if (on) Accent else Color.Transparent)
                            .clickable {
                                sound = mode
                                Prefs.setNoiseMode(ctx, mode)
                            }
                            .padding(vertical = 8.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        fontSize = 12.sp,
                        maxLines = 1,
                        color = if (on) tc(0xFF14102B) else Muted
                    )
                }
            }
            if (sound == 4) Text("Alpha binaural needs earphones.", fontSize = 12.sp, color = Muted)
            Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
            SessionSoundSwitch("Alerts: Beep & vibrate 1 min before", alert) {
                alert = it
                Prefs.setFeature(ctx, "chime", it)
            }
        }
    }
}

@Composable
private fun SessionSoundSwitch(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).padding(end = 12.dp), fontSize = 14.sp)
        NexoSwitch(checked = on, onChange = onChange)
    }
}

@Composable
fun TimerRing(fraction: Float, timeText: String) {
    // Akshar ka size dp se: phone ki font-size setting badi ho tab bhi time ghere ke bahar nahi jata.
    val density = androidx.compose.ui.platform.LocalDensity.current
    val timeSize = with(density) { 22.dp.toSp() }
    val labelSize = with(density) { 11.dp.toSp() }
    Box(Modifier.size(154.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 8.dp.toPx()
            val pad = 8.dp.toPx() + stroke / 2f
            val arcSize = Size(this.size.width - pad * 2f, this.size.height - pad * 2f)
            val topLeft = Offset(pad, pad)
            drawArc(
                color = Line,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke)
            )
            val sweep = 360f * fraction.coerceIn(0f, 1f)
            if (sweep > 0f) {
                drawArc(
                    color = Accent.copy(alpha = 0.14f),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke + 12.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = Accent,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(timeText, fontSize = timeSize, fontWeight = FontWeight.Bold, color = Ink, maxLines = 1, softWrap = false)
            Text("Remaining", fontSize = labelSize, color = Muted, maxLines = 1)
        }
    }
}

@Composable
fun AllowedAppTile(app: AppItem, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(PanelHigh)
            .border(1.dp, Line, RoundedCornerShape(14.dp))
            .clickable {
                val launch = ctx.packageManager.getLaunchIntentForPackage(app.pkg)
                if (launch != null) tryStart(ctx, launch)
            }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { AppIcon(app.pkg, 34.dp) }
        Text(app.label, fontSize = 11.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun InfoChip(content: @Composable RowScope.() -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .clip(shape)
            .background(Panel)
            .border(1.dp, Line, shape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
fun Dot(color: Color, boxSize: Dp = 8.dp) {
    Box(
        Modifier
            .size(boxSize)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun ProfileChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .clip(shape)
            .background(if (selected) PanelHigh else Color.Transparent)
            .border(1.dp, if (selected) Accent else Line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Dot(if (selected) Accent else Muted, 7.dp)
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 13.sp, color = if (selected) Ink else Muted)
    }
}

@Composable
fun NexoSwitch(checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = tc(0xFF14102B),
            checkedTrackColor = Accent,
            checkedBorderColor = Accent,
            uncheckedThumbColor = Muted,
            uncheckedTrackColor = PanelHigh,
            uncheckedBorderColor = Line
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudySlider(value: Float, onValue: (Float) -> Unit) {
    Slider(
        value = value,
        onValueChange = onValue,
        valueRange = 10f..180f,
        steps = 33,
        colors = SliderDefaults.colors(
            thumbColor = Accent,
            activeTrackColor = Accent,
            inactiveTrackColor = Line
        ),
        thumb = { _: SliderState ->
            Box(
                Modifier
                    .width(8.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(tc(0xFFD9D0FF))
            )
        },
        track = { state: SliderState ->
            val range = state.valueRange
            val frac = ((state.value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Line)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(frac)
                        .fillMaxHeight()
                        .background(Brush.horizontalGradient(listOf(tc(0xFF8E7BEA), Accent)))
                )
            }
        }
    )
}

@Composable
fun StatsCard(todayMs: Long, monthMs: Long, streak: Int, goalFraction: Float) {
    NexoCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                StatItem("Studied today", fmtStudy(todayMs))
                Spacer(Modifier.width(20.dp))
                StatItem("This month", fmtStudy(monthMs))
                Spacer(Modifier.weight(1f))
                if (streak > 0) StreakBadge(streak)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Daily progress",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ThinProgress(goalFraction)
            }
        }
    }
}

@Composable
fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            fontSize = 20.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1
        )
    }
}

@Composable
fun StreakBadge(days: Int) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Accent)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            "$days-day streak",
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onPrimary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun ThinProgress(fraction: Float) {
    val f = fraction.coerceIn(0f, 1f)
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Line)
    ) {
        if (f > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(Accent)
            )
        }
    }
}

/** Background setup ki lambi list ab ek chhoti row hai; tap karne par poori list khulti hai. */
@Composable
fun BackgroundRow(batteryOk: Boolean) {
    var open by rememberSaveable { mutableStateOf(false) }
    val shape = RoundedCornerShape(22.dp)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Panel)
                .border(1.dp, Line, shape)
                .clickable { open = !open }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Dot(Accent, 10.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                if (batteryOk) "Background setup \u2022 Battery is OK, tap to check the rest"
                else "Background setup needed \u2022 Tap to finish",
                modifier = Modifier.weight(1f),
                fontSize = 15.sp
            )
            ChevronIcon(Muted, 18.dp, if (open) 90f else 0f)
        }
        if (open) BackgroundCard(batteryOk)
    }
}

@Composable
fun GearIcon(color: Color, boxSize: Dp = 24.dp) {
    Canvas(Modifier.size(boxSize)) {
        val c = center
        val r = this.size.minDimension / 2f
        val sw = r * themed(0.3f, 0.16f)
        drawCircle(color = color, radius = r * 0.5f, center = c, style = Stroke(width = sw))
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0)
            val dx = Math.cos(a).toFloat()
            val dy = Math.sin(a).toFloat()
            drawLine(
                color = color,
                start = Offset(c.x + dx * r * 0.64f, c.y + dy * r * 0.64f),
                end = Offset(c.x + dx * r * 0.9f, c.y + dy * r * 0.9f),
                strokeWidth = sw * themed(1.1f, 1.3f),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun ShieldIcon(color: Color, boxSize: Dp = 16.dp) {
    Canvas(Modifier.size(boxSize)) {
        val w = this.size.width
        val h = this.size.height
        val p = Path().apply {
            moveTo(w * 0.5f, h * 0.06f)
            lineTo(w * 0.88f, h * 0.2f)
            lineTo(w * 0.88f, h * 0.5f)
            cubicTo(w * 0.88f, h * 0.75f, w * 0.7f, h * 0.9f, w * 0.5f, h * 0.97f)
            cubicTo(w * 0.3f, h * 0.9f, w * 0.12f, h * 0.75f, w * 0.12f, h * 0.5f)
            lineTo(w * 0.12f, h * 0.2f)
            close()
        }
        drawPath(p, color, style = Stroke(width = w * 0.1f, join = StrokeJoin.Round))
    }
}

@Composable
fun LockIcon(color: Color, boxSize: Dp = 16.dp) {
    Canvas(Modifier.size(boxSize)) {
        val w = this.size.width
        val h = this.size.height
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.28f, h * 0.08f),
            size = Size(w * 0.44f, h * 0.5f),
            style = Stroke(width = w * 0.1f)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.16f, h * 0.42f),
            size = Size(w * 0.68f, h * 0.5f),
            cornerRadius = CornerRadius(w * 0.1f, w * 0.1f)
        )
    }
}

@Composable
fun PauseIcon(color: Color, boxSize: Dp = 16.dp) {
    Canvas(Modifier.size(boxSize)) {
        val w = this.size.width
        val h = this.size.height
        val bw = w * 0.22f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.2f, h * 0.15f),
            size = Size(bw, h * 0.7f),
            cornerRadius = CornerRadius(bw / 2f, bw / 2f)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.58f, h * 0.15f),
            size = Size(bw, h * 0.7f),
            cornerRadius = CornerRadius(bw / 2f, bw / 2f)
        )
    }
}

@Composable
fun ChevronIcon(color: Color, boxSize: Dp = 18.dp, rotation: Float = 0f) {
    Canvas(Modifier.size(boxSize).rotate(rotation)) {
        val w = this.size.width
        val h = this.size.height
        val p = Path().apply {
            moveTo(w * 0.35f, h * 0.2f)
            lineTo(w * 0.65f, h * 0.5f)
            lineTo(w * 0.35f, h * 0.8f)
        }
        drawPath(p, color, style = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun SetupCard() {
    val ctx = LocalContext.current
    NexoCard(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.errorContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("One setup first", fontWeight = FontWeight.Bold)
            Text(
                "Find 'Nexo' in Accessibility settings and turn it on. " +
                    "It only checks which app is open and reads nothing else."
            )
            Text(
                "If it won't turn on or you see 'Restricted setting': open App info, tap the three dots at the top, " +
                    "choose 'Allow restricted settings', then try again."
            )
            Button(onClick = {
                tryStart(ctx, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }) { Text("Open Accessibility settings") }
            OutlinedButton(onClick = { openAppInfo(ctx) }) { Text("Open App info") }
        }
    }
}

@Composable
fun BackgroundCard(batteryOk: Boolean) {
    val ctx = LocalContext.current
    NexoCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Let it run in the background (required)", fontWeight = FontWeight.Bold)
            Text(
                "Phones like Realme, Oppo and Xiaomi kill apps once you close them, " +
                    "and accessibility turns itself off. To prevent this:"
            )
            Text("1. Remove battery restriction", fontWeight = FontWeight.Medium)
            if (batteryOk) {
                Text(
                    "Done, battery is unrestricted.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Button(onClick = { openBatterySettings(ctx) }) { Text("Open battery setting") }
            }
            Text("2. Turn on all three in App info", fontWeight = FontWeight.Medium)
            Text(
                "Open Battery usage, then turn on Allow foreground activity, Allow background activity " +
                    "and Allow auto-launch.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = { openAppInfo(ctx) }) { Text("Open App info") }
            Text("3. Lock it in Recents", fontWeight = FontWeight.Medium)
            Text(
                "Open recent apps, tap the three dots (or lock icon) above the Nexo card and choose Lock. " +
                    "Don't swipe the app away; leave with the Home button.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text("4. Keep power saving off", fontWeight = FontWeight.Medium)
            Text(
                "If Power saving or Super power saving is on in Settings > Battery, the phone closes background apps.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private val iconCache = android.util.LruCache<String, ImageBitmap>(200)

@Composable
fun AppIcon(pkg: String, size: Dp = 40.dp) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(initialValue = iconCache.get(pkg), pkg) {
        value = iconCache.get(pkg) ?: withContext(Dispatchers.IO) {
            try {
                ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap()
                    .also { iconCache.put(pkg, it) }
            } catch (e: Exception) {
                null
            }
        }
    }
    val b = bmp
    if (b != null) {
        Image(bitmap = b, contentDescription = null, modifier = Modifier.size(size))
    } else {
        Spacer(Modifier.size(size))
    }
}

@Composable
fun PickScreen(initial: Set<String>, onDone: (Set<String>) -> Unit) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<AppItem>?>(null) }
    var selected by remember { mutableStateOf(initial) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { apps = loadApps(ctx) }
    BackHandler { onDone(selected) }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        if (Design.isNew) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                HeaderButton(Ic.Back, { onDone(selected) }, Modifier.offset(x = (-12).dp))
                Text("Allowed Apps", Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Spacer(Modifier.width(44.dp))
            }
        } else Text(
            "Choose allowed apps",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 20.dp)
        )
        Text(
            "These apps stay open while you study. Everything else is blocked.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp)
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search apps") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        val list = apps
        if (list == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val shown = remember(list, query) { list.filter { it.label.contains(query, ignoreCase = true) } }
            LazyColumn(Modifier.weight(1f)) {
                items(shown, key = { it.pkg }) { app ->
                    val on = app.pkg in selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                selected = if (on) selected - app.pkg else selected + app.pkg
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIcon(app.pkg)
                        Spacer(Modifier.width(12.dp))
                        Text(app.label, Modifier.weight(1f))
                        Checkbox(checked = on, onCheckedChange = null)
                    }
                }
            }
        }

        Button(
            onClick = { onDone(selected) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        ) { Text("Done (${selected.size} selected)") }
    }
}
