package com.padhai.mode

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.text.format.DateFormat
import java.util.Date
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar

data class Slot(val on: Boolean, val hour: Int, val minute: Int, val duration: Int, val strict: Boolean, val pomo: Int = 0, val days: Int = 127, val skipDay: Long = 0L)

/** Do auto timer: tay time par session roz khud shuru hota hai. */
object Schedule {
    const val COUNT = 8 // slot 0..7: 4 number bedtime ka, baaki 7 timer
    /** Bedtime mode ka alag slot (index 4): padhai wale timers ke saath nahi dikhta. */
    const val BED = 4

    private fun sp(c: Context) =
        c.applicationContext.getSharedPreferences("padhai_schedule", Context.MODE_PRIVATE)

    fun get(c: Context, i: Int): Slot {
        val s = sp(c)
        return Slot(
            s.getBoolean("on$i", false), s.getInt("h$i", (if (i == BED) 23 else listOf(6, 18, 12, 21, 23, 8, 15, 22)[i % 8])),
            s.getInt("m$i", 0), s.getInt("d$i", if (i == BED) 480 else 60), s.getBoolean("s$i", i == BED), s.getInt("p$i", 0), s.getInt("dy$i", 127), s.getLong("sk$i", 0L)
        )
    }

    fun save(c: Context, i: Int, slot: Slot) {
        // Save karte waqt jo window chal rahi ho use chhod do, taaki session achanak shuru na ho.
        sp(c).edit()
            .putBoolean("on$i", slot.on).putInt("h$i", slot.hour).putInt("m$i", slot.minute)
            .putInt("d$i", slot.duration).putBoolean("s$i", slot.strict).putInt("p$i", slot.pomo).putInt("dy$i", slot.days).putLong("sk$i", slot.skipDay)
            .putLong("last$i", current(slot, System.currentTimeMillis()) ?: 0L)
            .apply()
        setAlarms(c)
    }

    private fun startAt(slot: Slot, now: Long, day: Int): Long = Calendar.getInstance().run {
        timeInMillis = now
        add(Calendar.DAY_OF_YEAR, day)
        set(Calendar.HOUR_OF_DAY, slot.hour)
        set(Calendar.MINUTE, slot.minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        timeInMillis
    }

    /** Abhi jis window me hain uska start time (raat 12 baje ke paar wali bhi). */
    private fun current(slot: Slot, now: Long): Long? =
        listOf(0, -1).map { startAt(slot, now, it) }
            .firstOrNull { now >= it && now < it + slot.duration * 60_000L && dayOk(slot, it) }

    fun startOfDay(ms: Long): Long = Calendar.getInstance().run {
        timeInMillis = ms
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        timeInMillis
    }

    /** Is din chalna hai? (hafte ke chune hue din, aur "skip next run" wala din nahi) */
    private fun dayOk(slot: Slot, startMs: Long): Boolean {
        val dow = Calendar.getInstance().apply { timeInMillis = startMs }.get(Calendar.DAY_OF_WEEK) // Sun=1..Sat=7
        val bit = (dow + 5) % 7 // Mon=0 .. Sun=6
        return (slot.days and (1 shl bit)) != 0 && slot.skipDay != startOfDay(startMs)
    }

    fun nextStart(slot: Slot, now: Long): Long {
        for (d in 0..14) {
            val t = startAt(slot, now, d)
            if (t > now && dayOk(slot, t)) return t
        }
        return startAt(slot, now, 1)
    }

    @Synchronized
    fun runDue(c: Context) {
        val now = System.currentTimeMillis()
        for (i in 0 until COUNT) {
            val slot = get(c, i)
            if (!slot.on) continue
            val start = current(slot, now) ?: continue
            if (sp(c).getLong("last$i", 0L) == start) continue
            sp(c).edit().putLong("last$i", start).apply()
            val end = start + slot.duration * 60_000L
            if (end - now < 60_000L) continue
            val fresh = Prefs.startUntil(c, end, slot.strict, slot.pomo, i == BED)
            KeepAliveService.start(c)
            KeepAliveService.refresh(c)
            if (fresh) {
                announce(c, i, slot, end)
                // Auto timer shuru: zor wala alert (bedtime par nahi, raat ko chaunka dega).
                if (i != BED && Prefs.feature(c, "chime", true)) LoudAlert.play(c, 3, 350, 150)
                BlockerService.goHome()
            }
        }
    }

    /** Auto timer shuru hote hi notification: kaunsa timer, kab tak, Pomodoro kaunsa. */
    private fun announce(c: Context, i: Int, slot: Slot, end: Long) {
        try {
            val nm = c.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel("padhai_auto", "Nexo auto timer", NotificationManager.IMPORTANCE_HIGH)
            )
            val open = PendingIntent.getActivity(
                c, 0, Intent(c, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val until = DateFormat.getTimeFormat(c).format(Date(end))
            val pomo = if (slot.pomo != 0) " \u2022 Pomodoro " + pomoLabel(slot.pomo) else ""
            val strict = if (slot.strict) " \u2022 Strict" else ""
            nm.notify(
                3,
                Notification.Builder(c, "padhai_auto")
                    .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                    .setContentTitle(if (i == BED) "Bedtime mode started" else "Timer ${if (i > BED) i else i + 1} started")
                    .setContentText((if (i == BED) "Phone locked until " else "Study mode until ") + until + pomo + strict)
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .build()
            )
        } catch (_: Exception) {
        }
    }

    fun setAlarms(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val show = PendingIntent.getActivity(c, 9, Intent(c, MainActivity::class.java), flags)
        for (i in 0 until COUNT) {
            val pi = PendingIntent.getBroadcast(c, 10 + i, Intent(c, ScheduleReceiver::class.java), flags)
            am.cancel(pi)
            val slot = get(c, i)
            if (!slot.on) continue
            val at = nextStart(slot, System.currentTimeMillis())
            try {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
            } catch (_: SecurityException) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        }
    }
}

class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        Schedule.runDue(context)
        Schedule.setAlarms(context)
    }
}
