package com.padhai.mode

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import android.text.format.DateFormat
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
import java.util.Calendar
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay

/** Off -> 25 + 5 -> 25 + 2 -> 50 + 10 -> 45 + 15 -> Off */
fun nextPomo(mode: Int): Int = when (mode) { 0 -> 1; 1 -> 3; 3 -> 4; 4 -> 5; else -> 0 }

fun pomoLabel(mode: Int): String = when (mode) {
    1 -> "25 + 5 min"
    3 -> "25 + 2 min"
    4 -> "50 + 10 min"
    5 -> "45 + 15 min"
    6 -> "Custom"
    else -> "Off"
}

private val Violet get() = tc(0xFF8B5CF6)
private val Lilac get() = tc(0xFFB9A2FF)
private val Dim get() = themed(tc(0xFFB4B1C8), tc(0xFF9A98A8))

private fun durationLabel(m: Int): String =
    if (m < 60) "${m}m" else if (m % 60 == 0) "${m / 60}h" else "${m / 60}h ${m % 60}m"

private fun slotName(hour: Int): String = when (hour) {
    in 4..11 -> "Morning study"
    in 12..16 -> "Afternoon study"
    in 17..21 -> "Evening study"
    else -> "Night study"
}

private fun daysLabel(days: Int): String =
    if (days == 127) "Daily"
    else listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").filterIndexed { b, _ -> days and (1 shl b) != 0 }.joinToString(", ")

private fun pomoShort(mode: Int): String = when (mode) { 1 -> "25/5"; 3 -> "25/2"; 4 -> "50/10"; 5 -> "45/15"; else -> "" }

@Composable
private fun Pill(text: String, onClick: (() -> Unit)? = null) {
    val base = Modifier.clip(CircleShape).background(Violet.copy(alpha = 0.16f)).border(1.dp, Violet.copy(alpha = 0.3f), CircleShape)
    Text(
        text,
        (if (onClick != null) base.clickable(onClick = onClick) else base).padding(horizontal = 10.dp, vertical = 3.dp),
        fontSize = 12.sp, color = Lilac, fontWeight = FontWeight.Medium, maxLines = 1
    )
}

@Composable
private fun TimerSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    if (Design.isNew) NexoSwitch(checked = checked, onChange = onChange)
    else Switch(
        checked = checked,
        onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White, checkedTrackColor = Violet, checkedBorderColor = Violet,
            uncheckedThumbColor = Dim, uncheckedTrackColor = tc(0xFF26262F), uncheckedBorderColor = tc(0xFF26262F)
        )
    )
}

@OptIn(ExperimentalLayoutApi::class)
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
    var editing by remember { mutableStateOf(-1) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(15_000L); now = System.currentTimeMillis() } }

    fun timeText(ms: Long): String = DateFormat.getTimeFormat(ctx).format(Date(ms))
    val nextUp = slots.indices.filter { it != Schedule.BED && slots[it].on }.minByOrNull { Schedule.nextStart(slots[it], now) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val bannerShape = RoundedCornerShape(18.dp)
        Row(
            Modifier.fillMaxWidth().clip(bannerShape).background(themed(tc(0xCC141026), tc(0xFF1A1A20)))
                .border(1.dp, themed(tc(0x558B5CF6), Color(0x22FFFFFF)), bannerShape).padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (Design.isNew) IconBadge(Ic.Clock) else Box(Modifier.size(8.dp).clip(CircleShape).background(Violet))
            Spacer(Modifier.width(themed(12, 10).dp))
            Text(
                if (nextUp == null) "No timer is on"
                else "Next up: ${slotName(slots[nextUp].hour)} \u2022 ${timeText(Schedule.nextStart(slots[nextUp], now))}",
                Modifier.weight(1f).padding(end = 8.dp), fontSize = 14.sp, fontWeight = FontWeight.Medium
            )
            Pill("${slots.indices.count { it != Schedule.BED && slots[it].on }} active")
        }
        if (Design.isNew) Text("Study timers", Modifier.padding(top = 4.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        else Spacer(Modifier.height(2.dp))

        slots.indices.filter { it != Schedule.BED }.sortedBy { slots[it].hour * 60 + slots[it].minute }.forEach { i ->
            val s = slots[i]
            val highlight = i == nextUp
            val skipped = s.on && s.skipDay >= Schedule.startOfDay(now)
            val shape = RoundedCornerShape(22.dp)
            val clock = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, s.hour); set(Calendar.MINUTE, s.minute) }.timeInMillis
            val parts = timeText(clock).split(' ', '\u202F', '\u00A0', limit = 2)
            Row(
                Modifier.fillMaxWidth().clip(shape)
                    .background(if (highlight) themed(tc(0xDD241A45), tc(0xFF221D33)) else themed(tc(0xCC141026), tc(0xFF1A1A20)))
                    .border(1.dp, if (highlight) Violet.copy(alpha = 0.55f) else themed(tc(0x558B5CF6), Color(0x22FFFFFF)), shape)
                    .clickable { editing = i }
                    .padding(start = themed(16, 20).dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(parts[0], Modifier.alignByBaseline(), fontSize = 32.sp, fontWeight = FontWeight.Bold)
                        if (parts.size > 1) {
                            Text(" " + parts[1], Modifier.alignByBaseline(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.width(10.dp))
                        Pill(durationLabel(s.duration))
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            listOf(slotName(s.hour), daysLabel(s.days), if (s.strict) "Strict" else "", pomoShort(s.pomo))
                                .filter { it.isNotEmpty() }.joinToString(" \u2022 "),
                            fontSize = 13.sp, color = Dim
                        )
                        if (highlight || skipped) {
                            Pill(if (skipped) "Undo skip" else "Skip") {
                                val day = if (skipped) 0L else Schedule.startOfDay(Schedule.nextStart(s, now))
                                update(i, s.copy(skipDay = day))
                            }
                        }
                    }
                }
                TimerSwitch(s.on) { on ->
                    if (on && Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS)
                    update(i, s.copy(on = on))
                }
            }
        }
    }

    if (editing >= 0) {
        val i = editing
        val s = slots[i]
        AlertDialog(
            onDismissRequest = { editing = -1 },
            title = { Text("Edit timer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick = {
                        TimePickerDialog(
                            ctx,
                            { _, h, m -> update(i, slots[i].copy(hour = h, minute = m)) },
                            s.hour, s.minute, DateFormat.is24HourFormat(ctx)
                        ).show()
                    }) {
                        val clock = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, s.hour); set(Calendar.MINUTE, s.minute) }.timeInMillis
                        Text(timeText(clock), fontSize = 32.sp, color = Lilac)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Duration", Modifier.weight(1f))
                        TextButton(onClick = { update(i, s.copy(duration = (s.duration - 15).coerceAtLeast(15))) }) { Text("\u2212", fontSize = 20.sp) }
                        Text(durationLabel(s.duration))
                        TextButton(onClick = { update(i, s.copy(duration = (s.duration + 15).coerceAtMost(180))) }) { Text("+", fontSize = 20.sp) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Strict", Modifier.weight(1f))
                        TimerSwitch(s.strict) { update(i, s.copy(strict = it)) }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        "MTWTFSS".forEachIndexed { b, ch ->
                            val on = (s.days and (1 shl b)) != 0
                            Box(
                                Modifier.size(32.dp).clip(CircleShape)
                                    .background(if (on) Violet else tc(0xFF26262F))
                                    .clickable {
                                        val nd = s.days xor (1 shl b)
                                        if (nd != 0) update(i, s.copy(days = nd))
                                    },
                                contentAlignment = Alignment.Center
                            ) { Text(ch.toString(), fontSize = 13.sp, color = if (on) Color.White else Dim) }
                        }
                    }
                    TextButton(onClick = { update(i, s.copy(pomo = nextPomo(s.pomo))) }) { Text("Pomodoro: " + pomoLabel(s.pomo)) }
                }
            },
            confirmButton = { TextButton(onClick = { editing = -1 }) { Text("Done") } }
        )
    }
}
