package com.padhai.mode

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Self-contained Bento Grid redesign for Padhai-mode's OLD 4-tab design (`Design.isNew == false`).
 *
 * Fixes applied:
 * - Light/dark-safe `bentoGlassFill()` (never blends text/field — zero silver/grey banding).
 * - OLED ambient glow backdrop with teal + lavender fallback when accent is monochrome.
 * - Sticky header with solid-fade backing covering status bar + optional back arrow.
 * - Opaque 4-tab floating pill bottom bar with icons matching the preview.
 * - Uses `quadraticBezierTo()` everywhere (zero `quadraticTo()` calls).
 * - Private icons avoid any collision with `SettingsGlyphs.kt` and allow standalone upload.
 */

private val BentoRadius = 28.dp
private val BentoTileRadius = 22.dp
private val BentoBorderWidth = 1.4.dp

data class BentoOldState(
    val selectedTab: Int = 0, // 0 = Focus, 1 = Rules, 2 = Timers, 3 = Stats
    val todayMinutes: Int = 0,
    val goalMinutes: Int = 120,
    val streakDays: Int = 0,
    val allowedAppsCount: Int = 0,
    val strictMode: Boolean = false,
    val pomodoroOn: Boolean = false,
    val blockNewApps: Boolean = false,
    val stopUninstall: Boolean = false,
    val websiteBlock: Boolean = false,
    val blockAdultSites: Boolean = true,
    val strongVpnBlock: Boolean = false,
    val blockYtShorts: Boolean = false,
    val blockIgReels: Boolean = false,
    val dndEnabled: Boolean = false,
    val accessibilityOk: Boolean = false,
    val notificationsOk: Boolean = false,
    val batteryOk: Boolean = false,
    val exactAlarmOk: Boolean = false,
    val focusActive: Boolean = false
)

private fun bentoIsMonochrome(color: Color): Boolean {
    val argb = color.toArgb()
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val saturation = if (max == 0f) 0f else (max - min) / max
    return saturation < 0.16f
}

private fun bentoGlassFill(isDark: Boolean, elevated: Boolean): Brush {
    return if (isDark) {
        if (elevated) {
            Brush.verticalGradient(listOf(Color(0xEB18132B), Color(0xE2120F22), Color(0xDC0F0C1C)))
        } else {
            Brush.verticalGradient(listOf(Color(0xDE131024), Color(0xD40F0C1C), Color(0xCE0C0A17)))
        }
    } else {
        if (elevated) {
            Brush.verticalGradient(listOf(Color(0xF6FFFFFF), Color(0xECF4F6FC)))
        } else {
            Brush.verticalGradient(listOf(Color(0xF0FFFFFF), Color(0xE6EEF1F8)))
        }
    }
}

@Composable
fun BentoOldScreen(
    state: BentoOldState,
    onSelectTab: (Int) -> Unit,
    onStartFocus: () -> Unit,
    onChooseAllowedApps: () -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onSetupClick: (String) -> Unit,
    onSwitchToNewDesign: () -> Unit,
    onBack: () -> Unit = { onSelectTab(0) },
    isDark: Boolean = true,
    modifier: Modifier = Modifier
) {
    val bg = if (isDark) Color(0xFF06050B) else Color(0xFFF4F6FB)
    val textColor = if (isDark) Ds.Ink else Color(0xFF11131A)
    val mutedColor = if (isDark) Ds.Muted else Color(0xFF5A6072)
    val rawAccent = if (greenOn) Color(0xFF10B981) else Ds.Primary
    val isMono = bentoIsMonochrome(rawAccent)
    val accent = if (isMono) Color(0xFF14B8A6) else rawAccent
    val accentFill = when {
        greenOn -> Color(0xFF34D399)
        isMono -> Color(0xFF14B8A6)
        else -> Ds.Fill
    }
    val secondaryGlow = when {
        greenOn -> Color(0xFF14B8A6)
        isMono -> Color(0xFF8B5CF6)
        else -> Ds.Fill
    }
    val softAccent = if (greenOn) Color(0xFF34D399) else if (isMono) Color(0xFF2DD4BF) else Ds.Soft
    val onAccent = if (isDark) Color(0xFF14102B) else Color.White

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
    ) {
        // OLED ambient radial glow (teal/lavender fallback on monochrome themes)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = if (isDark) 0.22f else 0.12f), Color.Transparent),
                    center = Offset(w * 0.18f, h * 0.10f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.18f, h * 0.10f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryGlow.copy(alpha = if (isDark) 0.18f else 0.10f), Color.Transparent),
                    center = Offset(w * 0.86f, h * 0.34f),
                    radius = w * 0.76f
                ),
                radius = w * 0.76f,
                center = Offset(w * 0.86f, h * 0.34f)
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                top = 80.dp,
                bottom = 102.dp,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (state.selectedTab) {
                0 -> {
                    item {
                        BentoTile(isDark = isDark, accent = accent, radius = BentoRadius, elevated = true) {
                            Text(
                                text = "FOCUS TODAY",
                                color = softAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.1.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "${state.todayMinutes} min",
                                        color = textColor,
                                        fontSize = 34.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val goalText = if (state.goalMinutes <= 0) "Daily goal off" else "Goal: ${state.goalMinutes} min"
                                    Text(goalText, color = mutedColor, fontSize = 13.sp)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(if (state.focusActive) Ds.Bad else accentFill)
                                        .clickable(onClick = onStartFocus)
                                        .padding(horizontal = 22.dp, vertical = 12.dp)
                                ) {
                                    Text(
                                        text = if (state.focusActive) "Stop" else "Start",
                                        color = onAccent,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (state.goalMinutes > 0) {
                                Spacer(Modifier.height(14.dp))
                                val frac = (state.todayMinutes.toFloat() / state.goalMinutes.toFloat()).coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(frac)
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(accentFill)
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BentoStatCard(
                                title = "STREAK",
                                value = "${state.streakDays} d",
                                subtitle = "Keep going",
                                accent = accentFill,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                isDark = isDark,
                                modifier = Modifier.weight(1f)
                            )
                            BentoStatCard(
                                title = "STRICT MODE",
                                value = if (state.strictMode) "Strict on" else "Off",
                                subtitle = if (state.strictMode) "Locked in" else "Tap in Rules",
                                accent = if (state.strictMode) Ds.Good else mutedColor,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                isDark = isDark,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BentoToggleTile(
                                title = "Pomodoro",
                                subtitle = if (state.pomodoroOn) "Active" else "Off",
                                checked = state.pomodoroOn,
                                accent = accentFill,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                isDark = isDark,
                                icon = { tint -> BentoIconClock(tint, Modifier.size(18.dp)) },
                                onToggle = { onToggle("pomodoro", it) },
                                modifier = Modifier.weight(1f)
                            )
                            BentoToggleTile(
                                title = "Mute DND",
                                subtitle = if (state.dndEnabled) "Muted" else "Allowed",
                                checked = state.dndEnabled,
                                accent = accentFill,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                isDark = isDark,
                                icon = { tint -> BentoIconShield(tint, Modifier.size(18.dp)) },
                                onToggle = { onToggle("dnd_focus", it) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    item {
                        BentoTile(isDark = isDark, accent = accent, radius = BentoRadius) {
                            Text(
                                text = "SYSTEM HEALTH",
                                color = softAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.1.sp
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                BentoStatusPill("Accessibility", state.accessibilityOk, textColor, { onSetupClick("accessibility") }, Modifier.weight(1f))
                                BentoStatusPill("Notifications", state.notificationsOk, textColor, { onSetupClick("notifications") }, Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                BentoStatusPill("Battery", state.batteryOk, textColor, { onSetupClick("battery") }, Modifier.weight(1f))
                                BentoStatusPill("Exact alarm", state.exactAlarmOk, textColor, { onSetupClick("alarm") }, Modifier.weight(1f))
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BentoToggleTile(
                                title = "Strict mode",
                                subtitle = "Can't stop early; settings and uninstall blocked.",
                                checked = state.strictMode,
                                accent = accentFill,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                isDark = isDark,
                                icon = { tint -> BentoIconLock(tint, Modifier.size(18.dp)) },
                                onToggle = { onToggle("strict_mode", it) },
                                modifier = Modifier.weight(1f)
                            )
                            BentoTile(
                                isDark = isDark,
                                accent = accent,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(onClick = onChooseAllowedApps)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BentoIconGrid(softAccent, Modifier.size(18.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(accentFill)
                                            .padding(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Text("Choose", color = onAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text("Allowed apps", color = textColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(4.dp))
                                val sub = if (state.allowedAppsCount <= 0) "None chosen yet" else "${state.allowedAppsCount} chosen"
                                Text(sub, color = mutedColor, fontSize = 12.sp)
                            }
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BentoToggleTile(
                                title = "Block newly installed apps",
                                subtitle = "Apps installed after the session starts won't open, even in breaks.",
                                checked = state.blockNewApps,
                                accent = accentFill,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                isDark = isDark,
                                icon = { tint -> BentoIconGrid(tint, Modifier.size(18.dp)) },
                                onToggle = { onToggle("block_new_apps", it) },
                                modifier = Modifier.weight(1f)
                            )
                            BentoToggleTile(
                                title = "Stop uninstall",
                                subtitle = "Closes Nexo's uninstall, force stop and clear data screens. Turn this off to uninstall.",
                                checked = state.stopUninstall,
                                accent = accentFill,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                isDark = isDark,
                                icon = { tint -> BentoIconShield(tint, Modifier.size(18.dp)) },
                                onToggle = { onToggle("stop_uninstall", it) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    item {
                        BentoTile(isDark = isDark, accent = accent, radius = BentoRadius) {
                            BentoInlineSwitchRow(
                                title = "Website block",
                                subtitle = "Reads the address bar in Chrome, Brave, Edge, Samsung Internet, Firefox, Opera, DuckDuckGo and the phone Browser during a session. Adult sites stay blocked in breaks too.",
                                checked = state.websiteBlock,
                                accentFill = accentFill,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                isDark = isDark,
                                icon = { tint -> BentoIconGlobe(tint, Modifier.size(18.dp)) },
                                onToggle = { onToggle("website_block", it) }
                            )
                            Spacer(Modifier.height(12.dp))
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f))
                            )
                            Spacer(Modifier.height(12.dp))
                            BentoInlineSwitchRow(
                                title = "Block adult (porn) sites",
                                subtitle = null,
                                checked = state.blockAdultSites,
                                accentFill = accentFill,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                isDark = isDark,
                                icon = { tint -> BentoIconShield(tint, Modifier.size(16.dp)) },
                                onToggle = { onToggle("web_adult", it) }
                            )
                            Spacer(Modifier.height(12.dp))
                            BentoInlineSwitchRow(
                                title = "Strong block (VPN)",
                                subtitle = "Blocks the sites at network level in every browser, even Realme Browser or a page that is already open and logged in.",
                                checked = state.strongVpnBlock,
                                accentFill = accentFill,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                isDark = isDark,
                                icon = { tint -> BentoIconLock(tint, Modifier.size(16.dp)) },
                                onToggle = { onToggle("strong_vpn", it) }
                            )
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BentoToggleTile(
                                title = "YT Shorts",
                                subtitle = "Best-effort Back when Shorts opens.",
                                checked = state.blockYtShorts,
                                accent = accentFill,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                isDark = isDark,
                                icon = { tint -> BentoIconFocus(tint, Modifier.size(18.dp)) },
                                onToggle = { onToggle("block_yt_shorts", it) },
                                modifier = Modifier.weight(1f)
                            )
                            BentoToggleTile(
                                title = "IG Reels",
                                subtitle = "Best-effort Back when Reels opens.",
                                checked = state.blockIgReels,
                                accent = accentFill,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                isDark = isDark,
                                icon = { tint -> BentoIconFocus(tint, Modifier.size(18.dp)) },
                                onToggle = { onToggle("block_ig_reels", it) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                2 -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BentoStatCard(
                                title = "AUTO TIMERS",
                                value = "Daily",
                                subtitle = "Scheduled focus routines",
                                accent = accentFill,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                isDark = isDark,
                                modifier = Modifier.weight(1f)
                            )
                            BentoStatCard(
                                title = "BEDTIME",
                                value = "Night",
                                subtitle = "Wind-down lock",
                                accent = softAccent,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                isDark = isDark,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        BentoToggleTile(
                            title = "Pomodoro cycles",
                            subtitle = "Alert when focus / break changes",
                            checked = state.pomodoroOn,
                            accent = accentFill,
                            textColor = textColor,
                            mutedColor = mutedColor,
                            isDark = isDark,
                            icon = { tint -> BentoIconClock(tint, Modifier.size(18.dp)) },
                            onToggle = { onToggle("pomodoro", it) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                else -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BentoStatCard(
                                title = "TODAY",
                                value = "${state.todayMinutes}m",
                                subtitle = "Focused time",
                                accent = accentFill,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                isDark = isDark,
                                modifier = Modifier.weight(1f)
                            )
                            BentoStatCard(
                                title = "STREAK",
                                value = "${state.streakDays}d",
                                subtitle = "Daily consistency",
                                accent = Ds.Good,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                isDark = isDark,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        BentoTile(isDark = isDark, accent = accent, radius = BentoRadius) {
                            BentoInlineSwitchRow(
                                title = "New design (Spatial UI)",
                                subtitle = "Turn on to switch from Bento Grid back to the Spatial UI look.",
                                checked = false,
                                accentFill = accentFill,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                isDark = isDark,
                                icon = { tint -> BentoIconFocus(tint, Modifier.size(18.dp)) },
                                onToggle = { if (it) onSwitchToNewDesign() }
                            )
                        }
                    }
                }
            }
        }

        // Solid-fade sticky header covering status bar area with back arrow
        val headerTitles = listOf("Nexo", "Blocking & Rules", "Auto Timers", "Progress & Setup")
        val headerSubs = listOf(
            "Only allowed apps open while you focus",
            "Strict shields, Pomodoro and alerts",
            "Scheduled focus routines",
            "Analytics and system health"
        )
        val idx = state.selectedTab.coerceIn(0, 3)

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to bg.copy(alpha = 0.99f),
                            0.72f to bg.copy(alpha = 0.94f),
                            1.00f to Color.Transparent
                        )
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    BentoIconBack(textColor, Modifier.size(20.dp))
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(headerTitles[idx], color = textColor, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(headerSubs[idx], color = mutedColor, fontSize = 12.sp)
                }
            }
        }

        // Opaque 4-tab floating pill bottom bar with icons matching preview
        BentoOldTabBar(
            selected = idx,
            accentFill = accentFill,
            accentBorder = accent,
            onAccent = onAccent,
            mutedColor = mutedColor,
            bg = bg,
            isDark = isDark,
            onSelect = onSelectTab,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun BentoTile(
    isDark: Boolean,
    accent: Color,
    radius: Dp = BentoTileRadius,
    elevated: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(radius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bentoGlassFill(isDark = isDark, elevated = elevated))
            .border(BentoBorderWidth, accent.copy(alpha = if (elevated) 0.45f else 0.25f), shape)
            .padding(16.dp),
        content = content
    )
}

@Composable
private fun BentoStatCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    textColor: Color,
    mutedColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    BentoTile(isDark = isDark, accent = accent, modifier = modifier) {
        Text(title, color = mutedColor, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.0.sp)
        Spacer(Modifier.height(6.dp))
        Text(value, color = textColor, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, color = accent, fontSize = 12.sp)
    }
}

@Composable
private fun BentoToggleTile(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    textColor: Color,
    mutedColor: Color,
    isDark: Boolean,
    icon: @Composable (Color) -> Unit,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val iconTint = if (checked) accent else mutedColor
    BentoTile(isDark = isDark, accent = accent, modifier = modifier.clickable { onToggle(!checked) }) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            icon(iconTint)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (checked) accent else mutedColor.copy(alpha = 0.40f))
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (checked) "ON" else "OFF",
                    color = if (checked) accent else mutedColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(title, color = textColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = mutedColor, fontSize = 12.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun BentoInlineSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    accentFill: Color,
    textColor: Color,
    mutedColor: Color,
    isDark: Boolean,
    icon: @Composable (Color) -> Unit,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon(if (checked) accentFill else mutedColor)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = textColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = mutedColor, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        val trackOff = if (isDark) Color(0xFF282438) else Color(0xFFE2E6F0)
        val borderOff = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f)
        val thumbOff = if (isDark) Color(0xFFABA6BE) else Color(0xFF6B7280)
        Box(
            modifier = Modifier
                .width(50.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(if (checked) accentFill else trackOff)
                .border(1.dp, if (checked) Color.Transparent else borderOff, RoundedCornerShape(99.dp))
                .padding(horizontal = 4.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .size(if (checked) 20.dp else 15.dp)
                    .clip(CircleShape)
                    .background(if (checked) Color(0xFF141024) else thumbOff)
            )
        }
    }
}

@Composable
private fun BentoStatusPill(
    label: String,
    ok: Boolean,
    textColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = if (ok) Ds.Good else Ds.Bad
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = textColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Text(if (ok) "OK" else "Fix", color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BentoOldTabBar(
    selected: Int,
    accentFill: Color,
    accentBorder: Color,
    onAccent: Color,
    mutedColor: Color,
    bg: Color,
    isDark: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = listOf("Focus", "Rules", "Timers", "Stats")
    val barShape = RoundedCornerShape(30.dp)
    val barFill = if (isDark) Color(0xF8120E20) else Color(0xFAFFFFFF)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Transparent,
                        0.32f to bg.copy(alpha = 0.90f),
                        1.00f to bg.copy(alpha = 0.99f)
                    )
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(barShape)
                .background(barFill)
                .border(BentoBorderWidth, accentBorder.copy(alpha = 0.30f), barShape)
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { i, title ->
                val isSelected = i == selected
                val contentTint = if (isSelected) onAccent else mutedColor
                val pillBg = if (isSelected) accentFill else Color.Transparent
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(pillBg)
                        .clickable { onSelect(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    when (i) {
                        0 -> BentoIconFocus(contentTint, Modifier.size(17.dp))
                        1 -> BentoIconShield(contentTint, Modifier.size(17.dp))
                        2 -> BentoIconClock(contentTint, Modifier.size(17.dp))
                        else -> BentoIconBars(contentTint, Modifier.size(17.dp))
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = title,
                        color = contentTint,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

// --- Private Compose-compatible Canvas icons (uses quadraticBezierTo only) ---

@Composable
private fun BentoIconBack(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.10f
        drawLine(tint, Offset(w * 0.80f, h * 0.50f), Offset(w * 0.22f, h * 0.50f), sw, StrokeCap.Round)
        val p = Path().apply {
            moveTo(w * 0.48f, h * 0.24f)
            lineTo(w * 0.20f, h * 0.50f)
            lineTo(w * 0.48f, h * 0.76f)
        }
        drawPath(p, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun BentoIconFocus(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = Stroke(width = w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(tint, radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.5f), style = s)
        drawCircle(tint, radius = w * 0.10f, center = Offset(w * 0.5f, h * 0.5f))
    }
}

@Composable
private fun BentoIconShield(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = Stroke(width = w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path().apply {
            moveTo(w * 0.50f, h * 0.12f)
            lineTo(w * 0.82f, h * 0.24f)
            quadraticBezierTo(w * 0.82f, h * 0.62f, w * 0.50f, h * 0.88f)
            quadraticBezierTo(w * 0.18f, h * 0.62f, w * 0.18f, h * 0.24f)
            close()
        }
        drawPath(p, color = tint, style = s)
    }
}

@Composable
private fun BentoIconLock(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val shackle = Path().apply {
            moveTo(w * 0.32f, h * 0.46f)
            lineTo(w * 0.32f, h * 0.32f)
            quadraticBezierTo(w * 0.32f, h * 0.16f, w * 0.50f, h * 0.16f)
            quadraticBezierTo(w * 0.68f, h * 0.16f, w * 0.68f, h * 0.32f)
            lineTo(w * 0.68f, h * 0.46f)
        }
        drawPath(shackle, color = tint, style = s)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.22f, h * 0.46f),
            size = Size(w * 0.56f, h * 0.38f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
            style = s
        )
    }
}

@Composable
private fun BentoIconGrid(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val side = w * 0.28f
        val r = CornerRadius(w * 0.06f, w * 0.06f)
        drawRoundRect(tint, Offset(w * 0.18f, h * 0.18f), Size(side, side), r, style = s)
        drawRoundRect(tint, Offset(w * 0.54f, h * 0.18f), Size(side, side), r, style = s)
        drawRoundRect(tint, Offset(w * 0.18f, h * 0.54f), Size(side, side), r, style = s)
        drawRoundRect(tint, Offset(w * 0.54f, h * 0.54f), Size(side, side), r, style = s)
    }
}

@Composable
private fun BentoIconGlobe(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = Stroke(width = w * 0.085f, cap = StrokeCap.Round)
        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = w * 0.35f
        drawCircle(tint, radius = r, center = Offset(cx, cy), style = s)
        val meridian = Path().apply {
            moveTo(cx, cy - r)
            quadraticBezierTo(cx + r * 0.68f, cy, cx, cy + r)
            quadraticBezierTo(cx - r * 0.68f, cy, cx, cy - r)
        }
        drawPath(meridian, color = tint, style = s)
        drawLine(tint, Offset(cx - r, cy), Offset(cx + r, cy), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
    }
}

@Composable
private fun BentoIconClock(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(tint, radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.5f), style = s)
        drawLine(tint, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.5f, h * 0.30f), w * 0.09f, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.66f, h * 0.58f), w * 0.09f, StrokeCap.Round)
    }
}

@Composable
private fun BentoIconBars(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val bw = w * 0.14f
        drawRoundRect(tint, Offset(w * 0.18f, h * 0.44f), Size(bw, h * 0.40f), CornerRadius(w * 0.04f, w * 0.04f))
        drawRoundRect(tint, Offset(w * 0.43f, h * 0.20f), Size(bw, h * 0.64f), CornerRadius(w * 0.04f, w * 0.04f))
        drawRoundRect(tint, Offset(w * 0.68f, h * 0.54f), Size(bw, h * 0.30f), CornerRadius(w * 0.04f, w * 0.04f))
    }
}
