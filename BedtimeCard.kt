package com.padhai.mode

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

private val BedViolet get() = tc(0xFF8B5CF6)
private val BedLilac get() = tc(0xFFB9A2FF)
private val BedDim get() = themed(tc(0xFFB4B1C8), tc(0xFF9A98A8))

/** Bedtime mode: raat ko phone sirf Phone / Clock / launcher tak lock; subah apne aap khulta hai. */
@Composable
fun BedtimeCard() {
    val ctx = LocalContext.current
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var s by remember { mutableStateOf(Schedule.get(ctx, Schedule.BED)) }
    var editing by remember { mutableStateOf(false) }
    fun update(n: Slot) {
        s = n
        Schedule.save(ctx, Schedule.BED, n)
    }
    fun clock(min: Int): String = DateFormat.getTimeFormat(ctx).format(
        Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, min / 60); set(Calendar.MINUTE, min % 60) }.time
    )
    val startMin = s.hour * 60 + s.minute
    val endMin = (startMin + s.duration) % 1440
    val shape = RoundedCornerShape(22.dp)

    Row(
        Modifier.fillMaxWidth().clip(shape).background(themed(tc(0xCC141026), tc(0xFF1A1A20)))
            .border(1.dp, if (s.on) BedViolet.copy(alpha = 0.55f) else themed(tc(0x558B5CF6), Color(0x22FFFFFF)), shape)
            .clickable { editing = true }
            .padding(start = themed(16, 20).dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Bedtime mode", fontSize = themed(16, 18).sp, fontWeight = FontWeight.SemiBold)
            Text(clock(startMin) + " \u2192 " + clock(endMin), fontSize = 15.sp, color = BedLilac)
            Text(
                "Only Phone, Clock and your launcher stay open" + (if (s.strict) " \u2022 Strict" else ""),
                fontSize = 13.sp, color = BedDim
            )
        }
        val toggle: (Boolean) -> Unit = { on ->
                if (on && Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS)
                update(s.copy(on = on))
        }
        if (Design.isNew) NexoSwitch(checked = s.on, onChange = toggle)
        else Switch(
            checked = s.on,
            onCheckedChange = toggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White, checkedTrackColor = BedViolet, checkedBorderColor = BedViolet,
                uncheckedThumbColor = BedDim, uncheckedTrackColor = themed(tc(0xFF2A2350), tc(0xFF26262F)), uncheckedBorderColor = themed(tc(0xFF2A2350), tc(0xFF26262F))
            )
        )
    }

    if (editing) {
        val skipped = s.on && s.skipDay >= Schedule.startOfDay(System.currentTimeMillis())
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Bedtime mode") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Starts", Modifier.weight(1f))
                        TextButton(onClick = {
                            TimePickerDialog(
                                ctx,
                                { _, h, m ->
                                    // End time wahi rehta hai, sirf shuru ka time badalta hai.
                                    val end = endMin
                                    val dur = (((end - (h * 60 + m)) % 1440 + 1440) % 1440).coerceIn(30, 720)
                                    update(s.copy(hour = h, minute = m, duration = dur))
                                },
                                s.hour, s.minute, DateFormat.is24HourFormat(ctx)
                            ).show()
                        }) { Text(clock(startMin), fontSize = 20.sp, color = BedLilac) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Ends", Modifier.weight(1f))
                        TextButton(onClick = {
                            TimePickerDialog(
                                ctx,
                                { _, h, m ->
                                    val dur = (((h * 60 + m) - startMin) % 1440 + 1440) % 1440
                                    update(s.copy(duration = dur.coerceIn(30, 720)))
                                },
                                endMin / 60, endMin % 60, DateFormat.is24HourFormat(ctx)
                            ).show()
                        }) { Text(clock(endMin), fontSize = 20.sp, color = BedLilac) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Strict (can't stop early)", Modifier.weight(1f))
                        Switch(checked = s.strict, onCheckedChange = { update(s.copy(strict = it)) })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        "MTWTFSS".forEachIndexed { b, ch ->
                            val on = (s.days and (1 shl b)) != 0
                            Box(
                                Modifier.size(32.dp).clip(CircleShape)
                                    .background(if (on) BedViolet else themed(tc(0xFF2A2350), tc(0xFF26262F)))
                                    .clickable {
                                        val nd = s.days xor (1 shl b)
                                        if (nd != 0) update(s.copy(days = nd))
                                    },
                                contentAlignment = Alignment.Center
                            ) { Text(ch.toString(), fontSize = 13.sp, color = if (on) Color.White else BedDim) }
                        }
                    }
                    if (s.on) {
                        TextButton(onClick = {
                            update(s.copy(skipDay = if (skipped) 0L else Schedule.startOfDay(Schedule.nextStart(s, System.currentTimeMillis()))))
                        }) { Text(if (skipped) "Undo skip" else "Skip next night") }
                    }
                    Text(
                        "Study apps are locked too. Turning it on after the start time begins from the next night.",
                        fontSize = 12.sp, color = BedDim
                    )
                }
            },
            confirmButton = { TextButton(onClick = { editing = false }) { Text("Done") } }
        )
    }
}
