package com.padhai.mode

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
fun AppearanceButton(modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(
        modifier.bento(0).clickable { open = true }.padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SlidersIcon(Color.White)
        Text("Appearance", Modifier.padding(start = 8.dp), fontSize = 14.sp, color = Color.White)
    }
    if (open) AppearanceDialog { open = false }
}

@Composable
fun AppearanceDialog(onClose: () -> Unit) {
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
                        Text("Appearance", Modifier.weight(1f), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        TextButton(onClick = onClose) { Text("Close", color = Color.White) }
                    }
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
