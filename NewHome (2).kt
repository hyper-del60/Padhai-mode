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

private val Accent = Color(0xFFA78BFA)
private val Ink = Color(0xFFF4F3FF)
private val Muted = Color(0xFF9A98B3)
private val StudyProfiles = listOf("Exam Mode", "Lecture", "Deep Work", "Coding")

@Composable
fun NewHomeScreen(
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
        SideEffect { wallScreen = 4 }
        SessionScreen(
            left = left,
            allowed = allowed,
            serviceOn = serviceOn,
            onStopRequest = { confirmStop = true }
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
        var showOpts by rememberSaveable { mutableStateOf(false) }
        var alerts by remember { mutableStateOf(Prefs.feature(ctx, "chime", true)) }
        val begin: () -> Unit = {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            if (isServiceEnabled(ctx)) {
                Prefs.setProfile(ctx, profile)
                Prefs.startSession(ctx, minutes.toInt(), strict, pomodoro)
                KeepAliveService.start(ctx)
            }
            refresh()
        }
        var focusMode by rememberSaveable { mutableStateOf(false) }
        var setup by rememberSaveable { mutableStateOf(false) }
        var pomoScreen by rememberSaveable { mutableStateOf(false) }
        BackHandler(focusMode || setup || pomoScreen) { focusMode = false; setup = false; pomoScreen = false }
        SideEffect { wallScreen = if (focusMode) 4 else tab }
        if (focusMode) {
            FocusModeScreen(minutes, onMinutes, serviceOn, begin) { focusMode = false }
        } else Column(Modifier.fillMaxSize()) {
            if (tab == 0) HomeHeader(onMenu = { openAppInfo(ctx) }, onCrown = { tab = 3 })
            else if ((tab != 3 || setup) && !(tab == 1 && pomoScreen)) NewHeader(TabTitles[tab], TabSubs[tab], { if (setup) setup = false else tab = 0 }) {
                Box(Modifier.size(44.dp).clip(CircleShape).clickable { if (tab == 3) setup = false else openAppInfo(ctx) }, contentAlignment = Alignment.Center) { GearIcon(Ink, 24.dp) }
            }
            key(tab) {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (tab) {
                        0 -> {
            HomeHero(
                minutes = minutes.toInt(),
                goal = "Stay Focused",
                onGoal = { tab = 3 },
                onOptions = { showOpts = !showOpts },
                onPlay = { focusMode = true },
                alertsOn = alerts,
                onBell = { alerts = !alerts; Prefs.setFeature(ctx, "chime", alerts) }
            )
            if (!serviceOn) SetupCard()
            if (showOpts) {
            StatsCard(
                todayMs = todayMs,
                monthMs = monthMs,
                streak = streak,
                goalFraction = Prefs.goalMinutes(ctx).let { g -> if (g > 0) todayMs.toFloat() / (g * 60_000L).toFloat() else 0f }
            )

            NexoCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    TextButton(onClick = { onPomodoro(nextPomo(pomodoro)) }) { Text("Pomo: " + pomoLabel(pomodoro)) }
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
                        }
                        1 -> {
                            if (pomoScreen) PomodoroScreen(pomodoro, onPomodoro) { pomoScreen = false }
                            else {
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

            SettingsFolders(pomodoro, 1, { pomoScreen = true })
                        }
                        }
                        2 -> {
                            SettingsFolders(pomodoro, 2)
                        }
                        else -> {
                            if (!setup) StatsScreen(onBack = { tab = 0 }, onSetup = { setup = true })
                            else {
                            ProgressCards()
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
            }
            NexoTabBar(tab, tab != 0) { tab = it; setup = false; pomoScreen = false }
            if (tab == 0) Box(Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) { QuoteCard() }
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
