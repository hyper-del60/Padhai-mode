package com.padhai.mode

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restart, app update ya time badalne par auto timer ke alarm dobara lagata hai; session me ghadi badli to warning deta hai. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val a = intent?.action
        if ((a == Intent.ACTION_TIME_CHANGED || a == Intent.ACTION_TIMEZONE_CHANGED) &&
            Prefs.isActive(context) && Prefs.feature(context, "clock", true)
        ) warnClock(context)
        Schedule.runDue(context)
        Schedule.setAlarms(context)
        if (Prefs.isActive(context)) KeepAliveService.start(context)
    }

    private fun warnClock(c: Context) {
        GuardLog.add("CLOCK", "-", "phone ki ghadi/timezone session me badli")
        try {
            val nm = c.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("padhai_auto", "Nexo auto timer", NotificationManager.IMPORTANCE_HIGH))
            nm.notify(
                5,
                Notification.Builder(c, "padhai_auto")
                    .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                    .setContentTitle("Phone clock was changed")
                    .setContentText("The clock or timezone changed during your study session.")
                    .setAutoCancel(true)
                    .build()
            )
        } catch (_: Exception) {
        }
    }
}
