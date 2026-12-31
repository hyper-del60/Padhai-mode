package com.padhai.mode

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Focus ke upar wale gear se khulne wali screen: saari settings yahin se.
 * goTo: tab number (1 Rules, 2 Timers, 3 Stats, 4 Setup). session: naye design ke session options.
 */
@Composable
fun SettingsDialog(onClose: () -> Unit, goTo: (Int) -> Unit, session: (@Composable () -> Unit)? = null) {
    val ctx = LocalContext.current
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF0F1014), contentColor = Color.White) {
            Box {
                BentoBackground()
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Settings", Modifier.weight(1f), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        TextButton(onClick = onClose) { Text("Close", color = Color.White) }
                    }
                    Column(Modifier.fillMaxWidth().bento()) {
                        SettingsLink("Blocking & rules") { goTo(1) }
                        SettingsLink("Auto timers") { goTo(2) }
                        SettingsLink("Stats & daily goal") { goTo(3) }
                        SettingsLink("Setup & tools") { goTo(4) }
                    }
                    if (session != null) {
                        SettingsHeading("SESSION")
                        session()
                    }
                    SettingsHeading("APPEARANCE")
                    Column(Modifier.fillMaxWidth().bento(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Wallpaper", fontSize = 13.sp, color = Color(0xFF9AA0A8))
                        WallpaperChips()
                    }
                    ThemePicker()
                    Column(Modifier.fillMaxWidth().bento()) {
                        FeatureRow("New design", "Turn off to go back to the old look.",
                            { Design.isNew }, { Design.set(ctx, it) })
                    }
                    if (!Design.isNew) TextButton(onClick = { openAppInfo(ctx) }) { Text("App info", color = Color.White) }
                }
            }
        }
    }
}

@Composable
private fun SettingsHeading(text: String) {
    Text(text, Modifier.padding(top = 8.dp, start = 4.dp), fontSize = 13.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9AA0A8))
}

@Composable
private fun SettingsLink(label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 16.sp)
        Text("\u203a", fontSize = 20.sp, color = Color(0xFF9AA0A8))
    }
}
