package com.padhai.mode

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restart, app update ya time badalne par auto timer ke alarm dobara lagata hai. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        Schedule.runDue(context)
        Schedule.setAlarms(context)
        if (Prefs.isActive(context)) KeepAliveService.start(context)
    }
}
