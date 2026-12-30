package com.padhai.mode

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Drop-in Bento Grid UI for `MainActivity.kt`'s OLD 4-tab design (`Design.isNew == false`).
 *
 * UI-ONLY: Reuses the exact existing composables (`NexoHeader`, `NexoTabBar`, `DialRing`,
 * `StudySlider`, `ProfileChip`, `PresetsRow`, `SetupCard`, `SettingsFolders`, `FolderCard`,
 * `SetupCheck`, `BackgroundRow`, `GuardLogButton`, `NexoSwitch`) and exact callbacks
 * from `MainActivity.kt` — zero app logic or permissions are touched.
 */
private val BentoStudyProfiles = listOf("Exam Mode", "Lecture", "Deep Work", "Coding")

@Composable
fun BentoOldHome(
    tab: Int,
    onTab: (Int) -> Unit,
    todayMs: Long,
    monthMs: Long,
    streak: Int,
    goalFraction: Float,
    serviceOn: Boolean,
    batteryOk: Boolean,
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
    onStartClick: () -> Unit,
    onGearClick: () -> Unit,
    isDark: Boolean = true
) {
    val ctx = LocalContext.current
    val safeTab = tab.coerceIn(0, (TabTitles.size - 1).coerceAtLeast(0))
    val accent = if (greenOn) Color(0xFF10B981) else Ds.Primary
    val accentFill = if (greenOn) Color(0xFF34D399) else Ds.Fill
    val bgBase = if (isDark) Color(0xFF06050B) else Color(0xFFF4F6FB)
    val ink = if (isDark) Ds.Ink else Color(0xFF11131A)
    val muted = if (isDark) Ds.Muted else Color(0xFF5A6072)

    Column(modifier = Modifier.fillMaxSize()) {
        // Sticky header with solid-fade backing so scrolling Bento cards never clash behind text
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to bgBase.copy(alpha = 0.98f),
                            0.78f to bgBase.copy(alpha = 0.92f),
                            1.00f to Color.Transparent
                        )
                    )
                )
        ) {
            NexoHeader(TabTitles[safeTab], TabSubs[safeTab]) {
                IconButton(onClick = onGearClick) {
                    if (safeTab == 2) SlidersIcon(muted) else GearIcon(ink, 24.dp)
                }
            }
        }

        // Scrollable 4-tab Bento Grid content
        key(safeTab) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (safeTab) {
                    0 -> {
                        // Row 1: 2-column Bento stats (Studied today | This month & Streak)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BentoBox(isDark = isDark, accent = accent, modifier = Modifier.weight(1f)) {
                                Text("STUDIED TODAY", color = muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                                Spacer(Modifier.height(4.dp))
                                Text("${todayMs / 60_000L} min", color = accentFill, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(goalFraction.coerceIn(0f, 1f))
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(accentFill)
                                    )
                                }
                            }
                            BentoBox(isDark = isDark, accent = accent, modifier = Modifier.weight(1f)) {
                                Text("THIS MONTH", color = muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                                Spacer(Modifier.height(4.dp))
                                Text("${monthMs / 60_000L} min", color = ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(6.dp))
                                Text("$streak-day streak", color = accentFill, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }

                        // SetupCard already renders its own card styling — no double border wrap
                        if (!serviceOn) {
                            SetupCard()
                        }

                        // Hero Bento card: DialRing + Slider + Quick minutes + Start studying
                        BentoBox(isDark = isDark, accent = accent, radius = 26.dp, elevated = true) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                DialRing(minutes / 180f, "${minutes.toInt()} min", profile) {
                                    TextButton(onClick = { onPomodoro(nextPomo(pomodoro)) }) {
                                        Text("Pomo: " + pomoLabel(pomodoro), color = accentFill)
                                    }
                                }
                                StudySlider(minutes, onMinutes)
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(25, 45, 60, 90).forEach { m ->
                                        val selected = minutes.toInt() == m
                                        val chipBg = if (selected) {
                                            accentFill.copy(alpha = 0.22f)
                                        } else if (isDark) {
                                            Color.White.copy(alpha = 0.05f)
                                        } else {
                                            Color.Black.copy(alpha = 0.04f)
                                        }
                                        val chipBorder = if (selected) {
                                            accentFill
                                        } else if (isDark) {
                                            Color.White.copy(alpha = 0.12f)
                                        } else {
                                            Color.Black.copy(alpha = 0.10f)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(chipBg)
                                                .border(1.dp, chipBorder, RoundedCornerShape(14.dp))
                                                .clickable { onMinutes(m.toFloat()) }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$m min",
                                                color = if (selected) accentFill else ink,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                                if (allowedCount == 0) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        "No apps allowed, so only the phone dialer will stay open.",
                                        color = muted,
                                        fontSize = 12.sp
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = onStartClick,
                                    enabled = serviceOn,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Start studying")
                                }
                                if (!serviceOn) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "Finish the setup above before you start.",
                                        color = muted,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        // Row 2: 2-column Bento row (Strict mode | Allowed apps)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BentoBox(isDark = isDark, accent = accent, modifier = Modifier.weight(1f)) {
                                Text("STRICT MODE", color = muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(if (strict) "On" else "Off", color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    NexoSwitch(checked = strict, onChange = onStrict)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("Blocks early stop", color = muted, fontSize = 11.sp)
                            }
                            BentoBox(isDark = isDark, accent = accent, modifier = Modifier.weight(1f).clickable(onClick = onPick)) {
                                Text("ALLOWED APPS", color = muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    if (allowedCount == 0) "None" else "$allowedCount",
                                    color = ink,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text("Tap to choose", color = accentFill, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                        }

                        // Study Profile Bento tile
                        BentoBox(isDark = isDark, accent = accent) {
                            Text("Study Profile", color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                BentoStudyProfiles.forEach { p ->
                                    ProfileChip(p, p == profile) { onProfile(p) }
                                }
                            }
                        }

                        if (Prefs.feature(ctx, "presets", true)) {
                            BentoBox(isDark = isDark, accent = accent) {
                                PresetsRow(minutes.toInt(), strict, pomodoro) { m, s, p ->
                                    onMinutes(m.toFloat())
                                    onStrict(s)
                                    onPomodoro(p)
                                }
                            }
                        }
                    }

                    1 -> {
                        // Blocking & Rules tab: 2-column Bento row + SettingsFolders
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BentoBox(isDark = isDark, accent = accent, modifier = Modifier.weight(1f)) {
                                Text("STRICT MODE", color = muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                                Spacer(Modifier.height(6.dp))
                                Text(if (strict) "Strict on" else "Off", color = ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text("Can't stop early; settings and uninstall blocked.", color = muted, fontSize = 11.sp, lineHeight = 14.sp)
                                Spacer(Modifier.height(8.dp))
                                NexoSwitch(checked = strict, onChange = onStrict)
                            }
                            BentoBox(isDark = isDark, accent = accent, modifier = Modifier.weight(1f)) {
                                Text("ALLOWED APPS", color = muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    if (allowedCount == 0) "None yet" else "$allowedCount chosen",
                                    color = ink,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = onPick, modifier = Modifier.fillMaxWidth()) {
                                    Text("Choose")
                                }
                            }
                        }
                        SettingsFolders(pomodoro, 1)
                    }

                    2 -> {
                        SettingsFolders(pomodoro, 2)
                    }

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

        // Opaque backing under bottom bar so scrolling cards never clash behind tab icons
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.25f to bgBase.copy(alpha = 0.92f),
                            1.00f to bgBase.copy(alpha = 0.99f)
                        )
                    )
                )
        ) {
            NexoTabBar(safeTab) { onTab(it) }
        }
    }
}

@Composable
private fun BentoBox(
    isDark: Boolean,
    accent: Color,
    radius: Dp = 22.dp,
    elevated: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(radius)
    val fill = if (isDark) {
        if (elevated) {
            Brush.verticalGradient(listOf(Color(0xE818132B), Color(0xE0110D20)))
        } else {
            Brush.verticalGradient(listOf(Color(0xD8130F23), Color(0xCE0F0C1C)))
        }
    } else {
        if (elevated) {
            Brush.verticalGradient(listOf(Color(0xF6FFFFFF), Color(0xECF3F5FC)))
        } else {
            Brush.verticalGradient(listOf(Color(0xF0FFFFFF), Color(0xE6EEF1F8)))
        }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fill)
            .border(1.4.dp, accent.copy(alpha = if (elevated) 0.42f else 0.24f), shape)
            .padding(14.dp),
        content = content
    )
}
