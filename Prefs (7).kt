package com.padhai.mode

import android.content.Context
import android.os.SystemClock
import android.provider.Settings

/** Allowed apps aur session ka time phone mein save karta hai. */
object Prefs {
    private const val FILE = "padhai_prefs"
    private const val KEY_ALLOWED = "allowed"
    private const val KEY_END = "end_time"
    private const val KEY_STRICT = "strict"
    private const val KEY_LOG = "session_log"
    private const val KEY_END_ELAPSED = "end_elapsed"
    private const val KEY_BOOT = "boot_count"
    private const val KEY_BLOCKED = "blocked_count"
    private const val KEY_PROFILE = "profile"
    private const val KEY_EM_PKG = "emergency_pkg"
    private const val KEY_EM_UNTIL = "emergency_until"
    private const val KEY_EM_USED = "emergency_used"
    private const val KEY_TICK = "tick_sound"
    private const val KEY_BLOCK_NEW = "block_new_installs"
    private const val KEY_POMO = "pomo_mode" // 0 = off, 1 = 25+5, 3 = 25+2 min
    private const val KEY_START_ELAPSED = "start_elapsed"
    private const val MAX_MINUTES = 180
    private var cachedBoot = -1

    private fun bootCount(c: Context): Int {
        if (cachedBoot < 0) {
            cachedBoot = Settings.Global.getInt(c.contentResolver, Settings.Global.BOOT_COUNT, -1)
        }
        return cachedBoot
    }

    private fun sp(c: Context) =
        c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun getAllowed(c: Context): Set<String> =
        sp(c).getStringSet(KEY_ALLOWED, emptySet())?.toSet() ?: emptySet()

    fun setAllowed(c: Context, apps: Set<String>) {
        sp(c).edit().putStringSet(KEY_ALLOWED, HashSet(apps)).apply()
    }

    fun getEnd(c: Context): Long = sp(c).getLong(KEY_END, 0L)

    fun isStrict(c: Context): Boolean = sp(c).getBoolean(KEY_STRICT, false)

    fun startSession(c: Context, minutes: Int, strict: Boolean, pomodoro: Int = 0) {
        val now = System.currentTimeMillis()
        val duration = minutes.coerceIn(10, MAX_MINUTES) * 60_000L
        val end = now + duration
        val log = readLog(c)
        log.add(longArrayOf(now, end))
        sp(c).edit()
            .putLong(KEY_END, end)
            .putLong(KEY_END_ELAPSED, SystemClock.elapsedRealtime() + duration)
            .putInt(KEY_BOOT, bootCount(c))
            .putBoolean(KEY_STRICT, strict)
            .putInt(KEY_BLOCKED, 0)
            .putBoolean(KEY_EM_USED, false)
            .putInt(KEY_POMO, pomodoro)
            .putLong(KEY_START_ELAPSED, SystemClock.elapsedRealtime())
            .putString(KEY_LOG, encodeLog(log))
            .apply()
    }

    /** Auto timer: session ko end tak chalao; chal raha ho to sirf aage badhao. true = naya session. */
    fun startUntil(c: Context, end: Long, strict: Boolean, pomodoro: Int = 0): Boolean {
        val now = System.currentTimeMillis()
        val left = remainingMs(c)
        val fresh = left == 0L
        val duration = maxOf(end - now, left)
        val log = readLog(c)
        if (fresh) log.add(longArrayOf(now, now + duration))
        else if (log.isNotEmpty()) log[log.size - 1][1] = now + duration
        val edit = sp(c).edit()
            .putLong(KEY_END, now + duration)
            .putLong(KEY_END_ELAPSED, SystemClock.elapsedRealtime() + duration)
            .putInt(KEY_BOOT, bootCount(c))
            .putBoolean(KEY_STRICT, strict || (!fresh && isStrict(c)))
            .putString(KEY_LOG, encodeLog(log))
        if (fresh) edit.putInt(KEY_BLOCKED, 0).putBoolean(KEY_EM_USED, false).putInt(KEY_POMO, pomodoro).putLong(KEY_START_ELAPSED, SystemClock.elapsedRealtime())
        edit.apply()
        return fresh
    }

    /** Current session kab shuru hua (wall clock ms); 0 = pata nahi. */
    fun sessionStartMs(c: Context): Long = readLog(c).lastOrNull()?.get(0) ?: 0L

    /** Pomodoro break me tik-tik awaaz (default: band). */
    fun tickSound(c: Context): Boolean = sp(c).getBoolean(KEY_TICK, false)

    fun setTickSound(c: Context, v: Boolean) {
        sp(c).edit().putBoolean(KEY_TICK, v).apply()
    }

    /** Session ke baad install hue naye apps block karne hain ya nahi (default: haan). */
    fun blockNewInstalls(c: Context): Boolean = sp(c).getBoolean(KEY_BLOCK_NEW, true)

    fun setBlockNewInstalls(c: Context, v: Boolean) {
        sp(c).edit().putBoolean(KEY_BLOCK_NEW, v).apply()
    }

    /** Pomodoro ka abhi ka phase: (break hai?, is phase ke khatam hone me bacha ms). null = Pomodoro off. */
    fun pomodoroPhase(c: Context): Pair<Boolean, Long>? {
        if (!isPomodoro(c) || !isActive(c)) return null
        val e = SystemClock.elapsedRealtime() - sp(c).getLong(KEY_START_ELAPSED, 0L)
        if (e < 0L) return null
        val focus = 25 * 60_000L
        val brk = (if (sp(c).getInt(KEY_POMO, 0) == 1) 5 else 2) * 60_000L
        val pos = e % (focus + brk)
        return if (pos >= focus) true to (focus + brk - pos) else false to (focus - pos)
    }

    fun isPomodoro(c: Context): Boolean = sp(c).getInt(KEY_POMO, 0).let { it == 1 || it == 3 }

    /** Pomodoro: 25 min focus + 5 min break, repeat. Break ka bacha hua time (ms); 0 = focus chal raha hai. */
    fun breakLeftMs(c: Context): Long {
        if (!isPomodoro(c) || !isActive(c)) return 0L
        val e = SystemClock.elapsedRealtime() - sp(c).getLong(KEY_START_ELAPSED, 0L)
        if (e < 0L) return 0L
        val mode = sp(c).getInt(KEY_POMO, 0)
        val focus = 25 * 60_000L
        val cycle = focus + (if (mode == 1) 5 else 2) * 60_000L
        val pos = e % cycle
        return if (pos >= focus) cycle - pos else 0L
    }

    /** Emergency: bacha hua time (ms). 0 = koi emergency app khula nahi. */
    fun emergencyLeftMs(c: Context): Long {
        val left = sp(c).getLong(KEY_EM_UNTIL, 0L) - SystemClock.elapsedRealtime()
        return if (left in 1..60_000L) left else 0L
    }

    fun emergencyPkg(c: Context): String =
        if (emergencyLeftMs(c) > 0L) sp(c).getString(KEY_EM_PKG, "") ?: "" else ""

    /** Is session me emergency pehle hi li ja chuki hai ya nahi (ek session me sirf ek baar). */
    fun emergencyUsed(c: Context): Boolean = sp(c).getBoolean(KEY_EM_USED, false)

    /** Ek session me sirf ek baar: ek app, 1 minute ke liye. false = emergency pehle hi use ho chuki hai. */
    fun startEmergency(c: Context, pkg: String): Boolean {
        if (emergencyUsed(c)) return false
        sp(c).edit().putBoolean(KEY_EM_USED, true).putString(KEY_EM_PKG, pkg)
            .putLong(KEY_EM_UNTIL, SystemClock.elapsedRealtime() + 60_000L).apply()
        return true
    }

    fun stopSession(c: Context) {
        val now = System.currentTimeMillis()
        val log = readLog(c)
        if (log.isNotEmpty()) {
            val last = log[log.size - 1]
            // Session beech me roki gayi to padhne ka time wahin tak ginte hain.
            if (last[1] > now) last[1] = maxOf(now, last[0] + 1)
        }
        sp(c).edit()
            .putLong(KEY_END, 0L)
            .putString(KEY_LOG, encodeLog(log))
            .apply()
    }

    /** Session log: har session ka (start, end). Padhne ka time isi se nikalte hain. */
    private fun readLog(c: Context): MutableList<LongArray> {
        val raw = sp(c).getString(KEY_LOG, "") ?: ""
        val out = mutableListOf<LongArray>()
        for (part in raw.split(';')) {
            val ab = part.split(':')
            if (ab.size != 2) continue
            val a = ab[0].toLongOrNull() ?: continue
            val b = ab[1].toLongOrNull() ?: continue
            if (b > a) out.add(longArrayOf(a, b))
        }
        return out
    }

    private fun encodeLog(list: List<LongArray>): String =
        list.takeLast(600).joinToString(";") { "${it[0]}:${it[1]}" }

    /** [from, to] ke beech kitna time padhai me gaya (chalte session ka abhi tak ka hissa bhi gina jata hai). */
    fun studiedMs(c: Context, from: Long, to: Long): Long {
        var total = 0L
        for (s in readLog(c)) {
            val a = maxOf(s[0], from)
            val b = minOf(s[1], to)
            if (b > a) total += b - a
        }
        return total
    }

    /** Chalte session me ab tak kitni baar kisi app ko Home par bheja gaya. */
    fun addBlocked(c: Context) {
        val s = sp(c)
        s.edit().putInt(KEY_BLOCKED, s.getInt(KEY_BLOCKED, 0) + 1).apply()
    }

    fun blockedCount(c: Context): Int = sp(c).getInt(KEY_BLOCKED, 0)

    /** Study profile ka naam (sirf label, blocking par koi asar nahi). */
    fun getProfile(c: Context): String = sp(c).getString(KEY_PROFILE, "") ?: ""

    fun setProfile(c: Context, name: String) {
        sp(c).edit().putString(KEY_PROFILE, name).apply()
    }

    /** Chalte session ki poori lambai (ring timer ke liye). */
    fun sessionTotalMs(c: Context): Long {
        val log = readLog(c)
        if (log.isEmpty()) return 0L
        val last = log[log.size - 1]
        return last[1] - last[0]
    }

    /** Lagatar kitne din padhai hui (aaj abhi na hui ho to kal se gina jata hai). */
    fun streakDays(c: Context, now: Long): Int {
        val log = readLog(c)
        if (log.isEmpty()) return 0
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = now
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        var start = cal.timeInMillis
        var end = now
        var streak = 0
        for (i in 0 until 400) {
            var ms = 0L
            for (s in log) {
                val a = maxOf(s[0], start)
                val b = minOf(s[1], end)
                if (b > a) ms += b - a
            }
            if (ms >= 60_000L) {
                streak++
            } else if (i > 0) {
                break
            }
            end = start
            cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
            start = cal.timeInMillis
        }
        return streak
    }

    fun isActive(c: Context): Boolean = remainingMs(c) > 0L

    /**
     * Restart na hua ho to bacha time phone ke uptime se nikalta hai, isliye ghadi aage karne se
     * session khatam nahi hota. Restart ke baad ghadi ka time use hota hai.
     */
    fun remainingMs(c: Context): Long {
        val end = getEnd(c)
        if (end == 0L) return 0L
        val boot = bootCount(c)
        val left = if (boot >= 0 && boot == sp(c).getInt(KEY_BOOT, -2)) {
            sp(c).getLong(KEY_END_ELAPSED, 0L) - SystemClock.elapsedRealtime()
        } else {
            end - System.currentTimeMillis()
        }
        return left.coerceIn(0L, MAX_MINUTES * 60_000L)
    }
}
