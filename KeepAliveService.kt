package com.padhai.mode

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.text.format.DateFormat
import java.util.Date
import androidx.core.content.ContextCompat

/**
 * Session chalte waqt ek chhota foreground service chalata hai (notification ke saath).
 * Isse phone ka battery manager app ko aasani se kill nahi karta, aur accessibility
 * service zinda rehti hai. Session khatam hote hi ye khud band ho jata hai.
 */
class KeepAliveService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var alertShown = false

    private val checker = object : Runnable {
        override fun run() {
            if (!Prefs.isActive(this@KeepAliveService)) {
                cancelAlert()
                this@KeepAliveService.stopForeground(Service.STOP_FOREGROUND_REMOVE)
                this@KeepAliveService.stopSelf()
            } else {
                checkAccessibility()
                refresh(this@KeepAliveService)
                handler.postDelayed(this, 5000L)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForegroundService ke turant baad startForeground zaroori hai, warna app crash hota hai.
        val notification = build(this)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
        handler.removeCallbacks(checker)
        if (Prefs.isActive(this)) {
            handler.postDelayed(checker, 5000L)
            return START_STICKY
        }
        stopForeground(Service.STOP_FOREGROUND_REMOVE)
        stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(checker)
        super.onDestroy()
    }

    /** Session ke beech accessibility OFF mile to turant alert dikhao, taaki blocking band na rahe. */
    private fun checkAccessibility() {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (isServiceEnabled(this)) {
                if (alertShown) {
                    nm.cancel(ALERT_ID)
                    alertShown = false
                }
                return
            }
            // Alert ek hi baar dikhao; har 5 second me dobara bajne se pareshani hoti hai.
            if (alertShown) return
            nm.createNotificationChannel(
                NotificationChannel(ALERT_CHANNEL, "Nexo alert", NotificationManager.IMPORTANCE_HIGH)
            )
            val open = PendingIntent.getActivity(
                this,
                1,
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            nm.notify(
                ALERT_ID,
                Notification.Builder(this, ALERT_CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_dialog_alert)
                    .setContentTitle("Nexo accessibility is off")
                    .setContentText("Tap to turn it on again, or apps won't be blocked.")
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(true)
                    .build()
            )
            alertShown = true
        } catch (_: Exception) {
        }
    }

    private fun cancelAlert() {
        alertShown = false
        try {
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(ALERT_ID)
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val CHANNEL = "padhai_session"
        private const val NOTIF_ID = 1
        private const val ALERT_CHANNEL = "padhai_alert"
        private const val ALERT_ID = 2

        @Volatile private var lastKey = ""
        @Volatile private var cleaned = false

        private fun clock(ctx: Context, ms: Long): String = DateFormat.getTimeFormat(ctx).format(Date(ms))

        /** Notification me session ka end time, aur Pomodoro me kab break / kab focus shuru hoga (live countdown ke saath). */
        fun build(ctx: Context): Notification {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Nexo session", NotificationManager.IMPORTANCE_LOW))
            val open = PendingIntent.getActivity(
                ctx, 0, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val now = System.currentTimeMillis()
            val remaining = Prefs.remainingMs(ctx)
            val phase = Prefs.pomodoroPhase(ctx)
            val b = Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                .setContentIntent(open)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
            if (phase != null && phase.second < remaining) {
                val (isBreak, left) = phase
                b.setContentTitle(if (isBreak) "Break time" else "Focus time")
                    .setContentText(
                        (if (isBreak) "Focus starts at " else "Break starts at ") + clock(ctx, now + left) +
                            " \u2022 session ends at " + clock(ctx, now + remaining)
                    )
                    .setWhen(now + left)
            } else {
                b.setContentTitle(if (phase != null && phase.first) "Break time" else if (phase != null) "Focus time" else if (Prefs.isBedtime(ctx)) "Bedtime mode" else "Nexo is running")
                    .setContentText((if (Prefs.isBedtime(ctx)) "Phone locked until " else "Session ends at ") + clock(ctx, now + remaining))
                    .setWhen(now + remaining)
            }
            return b.build()
        }

        /** Session chalte waqt notification taaza rakho (FGS na chale tab bhi), khatam hone par hata do. */
        fun refresh(ctx: Context) {
            try {
                val nm = ctx.getSystemService(NotificationManager::class.java)
                if (!Prefs.isActive(ctx)) {
                    if (!cleaned || lastKey.isNotEmpty()) nm.cancel(NOTIF_ID)
                    cleaned = true
                    lastKey = ""
                    return
                }
                val phase = Prefs.pomodoroPhase(ctx)
                val hasNext = phase != null && phase.second < Prefs.remainingMs(ctx)
                val key = "${Prefs.sessionStartMs(ctx)}|${phase?.first}|$hasNext"
                if (key == lastKey) return
                nm.notify(NOTIF_ID, build(ctx))
                lastKey = key
            } catch (_: Exception) {
            }
        }

        fun start(ctx: Context) {
            try {
                ContextCompat.startForegroundService(ctx, Intent(ctx, KeepAliveService::class.java))
            } catch (_: Exception) {
            }
        }

        fun stop(ctx: Context) {
            try {
                ctx.stopService(Intent(ctx, KeepAliveService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
