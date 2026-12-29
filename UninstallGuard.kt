package com.padhai.mode

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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

/** Phone ka "Device admin": jab tak ye ON hai, Android Nexo ko uninstall hone nahi deta. */
class NexoAdminReceiver : DeviceAdminReceiver() {
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence =
        "If you turn this off, Nexo can be uninstalled."
}

object UninstallGuard {
    private fun admin(c: Context) = ComponentName(c, NexoAdminReceiver::class.java)
    private fun manager(c: Context) = c.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

    fun isOn(c: Context): Boolean = manager(c).isAdminActive(admin(c))

    /** Android ki "Activate device admin app" wali screen. */
    fun askIntent(c: Context): Intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin(c))
        .putExtra(
            DevicePolicyManager.EXTRA_ADD_EXPLANATION,
            "Stops Nexo from being uninstalled while this is on. Nexo does not lock or erase your phone."
        )

    fun turnOff(c: Context) {
        manager(c).removeActiveAdmin(admin(c))
    }
}

@Composable
fun UninstallRow() {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(UninstallGuard.isOn(ctx)) }
    // Phone ki screen se wapas aane par ya OFF karne ke baad asli haalat dikhe.
    LaunchedEffect(Unit) { while (true) { delay(1000); on = UninstallGuard.isOn(ctx) } }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        on = UninstallGuard.isOn(ctx)
    }
    // Strict session me na OFF ho sakta hai, na phone ki Settings wali screen khulti hai.
    val locked = Prefs.isActive(ctx) && Prefs.isStrict(ctx)
    Row(Modifier.fillMaxWidth().nexoTile(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("Stop uninstall", fontWeight = FontWeight.Medium)
            Text(
                if (locked) "Locked during a strict session."
                else "Android will not let Nexo be uninstalled while this is on. To uninstall later, turn it off first.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        NexoSwitch(checked = on, enabled = !locked, onChange = { v ->
            if (v) launcher.launch(UninstallGuard.askIntent(ctx))
            else {
                UninstallGuard.turnOff(ctx)
                on = false
            }
        })
    }
}
