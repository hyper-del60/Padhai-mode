package com.padhai.mode

import android.content.Context
import android.content.Intent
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

/** "Stop uninstall" switch. Device admin nahi chahiye: SelfGuard (accessibility) rokta hai. */
object UninstallGuard {
    fun isOn(c: Context): Boolean = Prefs.feature(c, "self_guard", false)
    fun locked(c: Context): Boolean = (Prefs.isActive(c) && Prefs.isStrict(c))
    fun set(c: Context, v: Boolean) {
        if (v || !locked(c)) Prefs.setFeature(c, "self_guard", v)
    }
}

@Composable
fun UninstallRow() {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(UninstallGuard.isOn(ctx)) }
    var service by remember { mutableStateOf(isServiceEnabled(ctx)) }
    var locked by remember { mutableStateOf(UninstallGuard.locked(ctx)) }
    LaunchedEffect(Unit) { while (true) { delay(1000); service = isServiceEnabled(ctx); locked = UninstallGuard.locked(ctx) } }
    Row(Modifier.fillMaxWidth().nexoTile(), verticalAlignment = Alignment.CenterVertically) {
        if (Design.isNew) {
            IconBadge(Ic.Lock)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("Stop uninstall", fontWeight = FontWeight.Medium)
            Text(
                if (on && !service) "Accessibility is off, so this is not protecting yet."
                else if (locked) "Locked during a strict session."
                else "Closes Nexo's uninstall, force stop and clear data screens. Turn this off to uninstall.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        NexoSwitch(checked = on, enabled = !(locked && on), onChange = { v ->
            UninstallGuard.set(ctx, v)
            on = UninstallGuard.isOn(ctx)
            if (v && !service) try { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } catch (_: Exception) { }
        })
    }
}
