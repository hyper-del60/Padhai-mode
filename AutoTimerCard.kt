package com.padhai.mode

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Date

/** Off -> 25 + 5 -> 25 + 2 -> 50 + 10 -> 45 + 15 -> Off */
fun nextPomo(mode: Int): Int = when (mode) { 0 -> 1; 1 -> 3; 3 -> 4; 4 -> 5; else -> 0 }

fun pomoLabel(mode: Int): String = when (mode) {
    1 -> "25 + 5 min"
    3 -> "25 + 2 min"
    4 -> "50 + 10 min"
    5 -> "45 + 15 min"
    else -> "Off"
}

@Composable
fun AutoTimerCard() {
    val ctx = LocalContext.current
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val slots = remember {
        mutableStateListOf<Slot>().apply { repeat(Schedule.COUNT) { add(Schedule.get(ctx, it)) } }
    }
    fun update(i: Int, s: Slot) {
        slots[i] = s
        Schedule.save(ctx, i, s)
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            NexoCard(Modifier.fillMaxWidth()) { Box(Modifier.padding(12.dp).fillMaxWidth().nexoTile()) { Text("Starts by itself on the days you choose. Tap a time to change it.", fontSize = 13.sp, color = muted) } }
            slots.forEachIndexed { i, s ->
                NexoCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val next = Schedule.nextStart(s, System.currentTimeMillis())
                val time = DateFormat.getTimeFormat(ctx).format(Date(next))
                Row(Modifier.fillMaxWidth().nexoTile(), verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        Modifier.weight(1f).clickable {
                            TimePickerDialog(
                                ctx,
                                { _, h, m -> update(i, slots[i].copy(hour = h, minute = m)) },
                                s.hour, s.minute, DateFormat.is24HourFormat(ctx)
                            ).show()
                        }
                    ) {
                        Text(when (s.hour) { in 4..11 -> "Morning study"; in 12..16 -> "Afternoon study"; in 17..21 -> "Evening study"; else -> "Night study" }, fontSize = 13.sp, color = muted)
                        Text(time, fontSize = 40.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    NexoSwitch(checked = s.on, onChange = { on ->
                        if (on && Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS)
                        update(i, s.copy(on = on))
                    })
                }
                Row(Modifier.fillMaxWidth().nexoTile(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { update(i, s.copy(duration = (s.duration - 15).coerceAtLeast(15))) }) { Text("\u2212", fontSize = 20.sp) }
                    Text("${s.duration} min")
                    TextButton(onClick = { update(i, s.copy(duration = (s.duration + 15).coerceAtMost(180))) }) { Text("+", fontSize = 20.sp) }
                    Spacer(Modifier.weight(1f))
                    Text("Strict", fontSize = 13.sp, color = muted)
                    Spacer(Modifier.width(8.dp))
                    NexoSwitch(checked = s.strict, onChange = { update(i, s.copy(strict = it)) })
                }
                Row(Modifier.fillMaxWidth().nexoTile(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    "MTWTFSS".forEachIndexed { b, ch ->
                        val on = (s.days and (1 shl b)) != 0
                        Box(
                            Modifier.size(32.dp).clip(CircleShape)
                                .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    val nd = s.days xor (1 shl b)
                                    if (nd != 0) update(i, s.copy(days = nd))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(ch.toString(), fontSize = 13.sp, color = if (on) MaterialTheme.colorScheme.onPrimary else muted)
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().nexoTile(4.dp)) {
                if (s.on) {
                    val skipActive = s.skipDay >= Schedule.startOfDay(System.currentTimeMillis())
                    TextButton(onClick = { update(i, s.copy(skipDay = if (skipActive) 0L else Schedule.startOfDay(next))) }) {
                        Text(if (skipActive) "Undo skip" else "Skip next run", fontSize = 13.sp)
                    }
                }
                TextButton(onClick = { update(i, s.copy(pomo = nextPomo(s.pomo))) }) {
                    Text("Pomodoro: " + pomoLabel(s.pomo), fontSize = 13.sp)
                }
                if (s.on) {
                    val day = if (DateUtils.isToday(next)) "today" else android.text.format.DateFormat.format("EEE", next).toString()
                    Text("Next start: $day, $time", fontSize = 13.sp, color = muted)
                }
                }
                } }
            }
    }
}
