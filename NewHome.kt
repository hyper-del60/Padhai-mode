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
            onStopRequest = { confirmStop = true },
            onEdit = onPick
        )
    } else {
        var tab by rememberSaveable { mutableStateOf(0) }
        val strictRow: @Composable () -> Unit = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Strict mode", fontWeight = FontWeight.Medium)
                    Text("Can't stop early; settings and uninstall blocked.", fontSize = 13.sp, color = Ds.Muted)
                }
                NexoSwitch(checked = strict, onChange = onStrict)
            }
        }
        var showOpts by rememberSaveable { mutableStateOf(false) }
        var alerts by remember(tab) { mutableStateOf(Prefs.feature(ctx, "chime", true)) }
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
        // Setup kahin se bhi khule, Back usi screen par le jata hai.
        var setupFrom by rememberSaveable { mutableStateOf(0) }
        val openSetup: () -> Unit = { if (!setup) setupFrom = tab; setup = true; tab = 3 }
        val closeSetup: () -> Unit = { setup = false; tab = setupFrom }
        var pomoScreen by rememberSaveable { mutableStateOf(false) }
        BackHandler(focusMode || setup || pomoScreen) { focusMode = false; pomoScreen = false; if (setup) closeSetup() }
        SideEffect { wallScreen = if (focusMode) 3 else tab }
        if (focusMode) {
            FocusModeScreen(minutes, onMinutes, serviceOn, begin) { focusMode = false }
        } else Column(Modifier.fillMaxSize()) {
            val gear: @Composable () -> Unit = { HeaderButton(Ic.Gear, openSetup, Modifier.offset(x = 12.dp)) }
            when {
                tab == 0 -> HomeHeader(streak, openSetup)
                tab == 1 && pomoScreen -> NewHeader("Pomodoro", { pomoScreen = false }) {
                    NChip(if (pomodoro == 0) "Off" else "On", pomodoro != 0) { onPomodoro(if (pomodoro == 0) 6 else 0) }
                }
                tab == 3 && !setup -> NewHeader("Stats", { tab = 0 }, gear)
                tab == 3 -> NewHeader(TabTitles[3], closeSetup)
                else -> NewHeader(TabTitles[tab], { tab = 0 }, gear)
            }
            key(tab) {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Ds.Margin, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(Ds.Gap)
                ) {
                    when (tab) {
                        0 -> {
            HomeHero(
                minutes = minutes.toInt(),
                todayMs = todayMs,
                goalMin = Prefs.goalMinutes(ctx),
                onGoal = openSetup,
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

            Column(Modifier.fillMaxWidth().dsCard().padding(Ds.Margin), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Session length", Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.Ink)
                    Text("${minutes.toInt()} min", fontSize = 16.sp, color = Ds.Soft)
                }
                StudySlider(minutes, onMinutes)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(25, 45, 60, 90).forEach { m ->
                        NChip("$m min", minutes.toInt() == m, Modifier.weight(1f)) { onMinutes(m.toFloat()) }
                    }
                }
                Row(Modifier.fillMaxWidth().clickable { onPomodoro(nextPomo(pomodoro)) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Pomodoro", Modifier.weight(1f))
                    Text(pomoLabel(pomodoro), Modifier.padding(end = 8.dp), fontSize = 14.sp, color = Ds.Soft)
                    NIcon(Ic.Next, 18.dp, Ds.Muted)
                }
                if (allowedCount == 0) Text("No apps allowed, so only the phone dialer will stay open.", fontSize = 13.sp, color = Ds.Muted)
                if (!serviceOn) Text("Finish the setup above before you start.", fontSize = 13.sp, color = Ds.Muted)
            }
            Column(Modifier.fillMaxWidth().dsCard().padding(Ds.Margin), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Study profile", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.Ink)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudyProfiles.forEach { p -> NChip(p, p == profile) { onProfile(p) } }
                }
            }
            if (Prefs.feature(ctx, "presets", true)) {
                Box(Modifier.fillMaxWidth().dsCard().padding(Ds.Margin)) {
                    PresetsRow(minutes.toInt(), strict, pomodoro) { m, s, p ->
                        onMinutes(m.toFloat())
                        onStrict(s)
                        onPomodoro(p)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().dsCard().padding(Ds.Margin)) { strictRow() }
                        }
                        }
                        1 -> {
                            if (pomoScreen) PomodoroScreen(pomodoro, onPomodoro)
                            else {
            FolderCard("Essentials", if (strict) "Strict on" else "Strict off") {
                Row(Modifier.fillMaxWidth().nexoTile(), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Ic.Lock)
                    Box(Modifier.weight(1f).padding(start = 12.dp)) { strictRow() }
                }
                Row(Modifier.fillMaxWidth().nexoTile(), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Ic.Grid)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("Allowed apps", fontWeight = FontWeight.Medium)
                        Text(
                            if (allowedCount == 0) "None chosen yet" else if (allowedCount == 1) "1 app stays open" else "$allowedCount apps stay open",
                            fontSize = 13.sp, color = Ds.Muted
                        )
                    }
                    Button(
                        onClick = onPick,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = Ds.Fill, contentColor = Ds.OnFill)
                    ) { Text("Choose") }
                }
            }

            SettingsFolders(pomodoro, 1, { pomoScreen = true })
                        }
                        }
                        2 -> {
                            SettingsFolders(pomodoro, 2)
                        }
                        else -> {
                            if (!setup) StatsScreen()
                            else {
                            FolderCard("Appearance") {
                                Text("Theme", fontSize = 13.sp, color = Ds.Muted)
                                WallpaperChips()
                                FeatureRow("New design", "Turn off to go back to the old look.", { Design.isNew }, { Design.set(ctx, it) })
                            }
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
            NexoTabBar(tab) { tab = it; setup = false; pomoScreen = false }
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
