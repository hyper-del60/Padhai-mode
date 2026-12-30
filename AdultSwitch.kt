package com.padhai.mode

import android.content.Context
import android.provider.Settings
import java.util.Calendar

/** Roz 5 AM se 2 AM tak adult block, session ho ya na ho. Band sirf 2 AM - 5 AM me hoga. */
object AdultSwitch {
    fun isOn(c: Context): Boolean = Prefs.feature(c, "adult_always", false)

    /** Automatic date/time band ho to kabhi khula nahi: ghadi badal kar nahi bach sakte. */
    fun freeHours(c: Context): Boolean =
        Settings.Global.getInt(c.contentResolver, Settings.Global.AUTO_TIME, 1) == 1 &&
            Settings.Global.getInt(c.contentResolver, Settings.Global.AUTO_TIME_ZONE, 1) == 1 &&
            Calendar.getInstance().get(Calendar.HOUR_OF_DAY) in 2..4

    fun active(c: Context): Boolean = isOn(c) && !freeHours(c)

    fun set(c: Context, v: Boolean) {
        if (v || freeHours(c)) Prefs.setFeature(c, "adult_always", v)
    }
}
