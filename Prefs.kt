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
    private const val KEY_BLOCK_NEW = "block_new_installs"
    private const val KEY_BED = "bedtime_session"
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

    fun startSession(c: Context, minutes: Int, strict: Boolean, pomodoro: Int = 0, minMinutes: Int = 10) {
        val now = System.currentTimeMillis()
        val duration = minutes.coerceIn(minMinutes, MAX_MINUTES) * 60_000L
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
            .putBoolean(KEY_BED, false)
            .putInt(KEY_POMO, pomodoro)
            .putLong(KEY_START_ELAPSED, SystemClock.elapsedRealtime())
            .putString(KEY_LOG, encodeLog(log))
            .apply()
    }

    /** Auto timer: session ko end tak chalao; chal raha ho to sirf aage badhao. true = naya session. */
    fun startUntil(c: Context, end: Long, strict: Boolean, pomodoro: Int = 0, bedtime: Boolean = false): Boolean {
        val now = System.currentTimeMillis()
        val left = remainingMs(c)
        val fresh = left == 0L
        val duration = maxOf(end - now, left)
        val log = readLog(c)
        // Bedtime padhai ka time nahi hai: log/stats/streak me nahi ginte.
        if (!bedtime) {
            if (fresh) log.add(longArrayOf(now, now + duration))
            else if (log.isNotEmpty()) log[log.size - 1][1] = now + duration
        }
        val edit = sp(c).edit()
            .putLong(KEY_END, now + duration)
            .putLong(KEY_END_ELAPSED, SystemClock.elapsedRealtime() + duration)
            .putInt(KEY_BOOT, bootCount(c))
            .putBoolean(KEY_STRICT, strict || (!fresh && isStrict(c)))
            .putString(KEY_LOG, encodeLog(log))
        if (fresh) edit.putInt(KEY_BLOCKED, 0).putBoolean(KEY_EM_USED, false).putInt(KEY_POMO, pomodoro).putLong(KEY_START_ELAPSED, SystemClock.elapsedRealtime()).putBoolean(KEY_BED, bedtime)
        else if (bedtime) edit.putBoolean(KEY_BED, true)
        edit.apply()
        return fresh
    }

    /** Abhi Bedtime mode ka session chal raha hai? */
    fun isBedtime(c: Context): Boolean = isActive(c) && sp(c).getBoolean(KEY_BED, false)

    /** Current session kab shuru hua (wall clock ms); 0 = pata nahi. */
    fun sessionStartMs(c: Context): Long = readLog(c).lastOrNull()?.get(0) ?: 0L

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
        return phaseAt(c, e)
    }

    /** e ms (session shuru se) par Pomodoro kahan hai: (break hai?, is phase me bacha ms). "Long break" ON ho to har 4th break lamba. */
    private fun phaseAt(c: Context, e: Long): Pair<Boolean, Long>? {
        val (fm, bm) = spec(c, sp(c).getInt(KEY_POMO, 0)) ?: return null
        val focus = fm * 60_000L
        val brk = bm * 60_000L
        val long = feature(c, "longbreak", false)
        val lbrk = (if (sp(c).getInt(KEY_POMO, 0) == 6) pomoMin(c, "l").toLong() else maxOf(15L, bm * 2)) * 60_000L
        val rounds = if (long) 4 else 1
        val total = rounds * (focus + brk) + (if (long) lbrk - brk else 0L)
        var pos = e % total
        for (r in 1..rounds) {
            if (pos < focus) return false to (focus - pos)
            pos -= focus
            val b = if (long && r == 4) lbrk else brk
            if (pos < b) return true to (b - pos)
            pos -= b
        }
        return false to focus
    }

    fun noiseMode(c: Context): Int = sp(c).getInt("noise_mode", 0).let { if (it == 3 || it == 4) it else 0 }

    fun setNoiseMode(c: Context, m: Int) {
        sp(c).edit().putInt("noise_mode", m).apply()
    }

    /** Do Not Disturb: humne laga rakha hai ya nahi, aur pehle ka filter (wapas karne ke liye). */
    fun dndSet(c: Context): Boolean = sp(c).getBoolean("dnd_set", false)

    fun dndPrev(c: Context): Int = sp(c).getInt("dnd_prev", 1).coerceAtLeast(1)

    fun setDnd(c: Context, on: Boolean, prev: Int) {
        sp(c).edit().putBoolean("dnd_set", on).putInt("dnd_prev", prev).apply()
    }

    fun preset(c: Context): Triple<Int, Boolean, Int>? =
        if (sp(c).contains("preset_m")) Triple(sp(c).getInt("preset_m", 60), sp(c).getBoolean("preset_s", false), sp(c).getInt("preset_p", 0)) else null

    fun setPreset(c: Context, m: Int, s: Boolean, p: Int) {
        sp(c).edit().putInt("preset_m", m).putBoolean("preset_s", s).putInt("preset_p", p).apply()
    }

    /** Roz ka padhai goal (minute); 0 = band. */
    fun goalMinutes(c: Context): Int = sp(c).getInt("goal_min", 120)

    fun setGoalMinutes(c: Context, m: Int) {
        sp(c).edit().putInt("goal_min", m).apply()
    }

    /** Temptation report: kaun sa app kitni baar kholne ki koshish hui. */
    fun addTempt(c: Context, pkg: String) {
        if (!feature(c, "tempt", true)) return
        val k = "tempt_" + pkg
        sp(c).edit().putInt(k, sp(c).getInt(k, 0) + 1).apply()
    }

    fun temptTop(c: Context, n: Int): List<Pair<String, Int>> =
        sp(c).all.filterKeys { it.startsWith("tempt_") }
            .map { it.key.removePrefix("tempt_") to ((it.value as? Int) ?: 0) }
            .sortedByDescending { it.second }.take(n)

    fun clearTempt(c: Context) {
        val e = sp(c).edit()
        sp(c).all.keys.filter { it.startsWith("tempt_") }.forEach { e.remove(it) }
        e.apply()
    }

    /** Har feature ka ON/OFF (Features section). */
    fun feature(c: Context, key: String, def: Boolean): Boolean = sp(c).getBoolean("feat_" + key, def)

    fun setFeature(c: Context, key: String, v: Boolean) {
        sp(c).edit().putBoolean("feat_" + key, v).apply()
    }

    /** Pomodoro ke (focus, break) minute: 1 = 25+5, 3 = 25+2, 4 = 50+10, 5 = 45+15. */
    fun pomoMin(c: Context, key: String): Int =
        sp(c).getInt("pomo_$key", if (key == "f") 25 else if (key == "b") 5 else 15)

    fun setPomoMin(c: Context, key: String, m: Int) {
        sp(c).edit().putInt("pomo_$key", m).apply()
    }

    private fun spec(c: Context, mode: Int): Pair<Long, Long>? = when (mode) {
        6 -> pomoMin(c, "f").toLong() to pomoMin(c, "b").toLong()
        1 -> 25L to 5L
        3 -> 25L to 2L
        4 -> 50L to 10L
        5 -> 45L to 15L
        else -> null
    }

    fun isPomodoro(c: Context): Boolean = spec(c, sp(c).getInt(KEY_POMO, 0)) != null

    /** Pomodoro: 25 min focus + 5 min break, repeat. Break ka bacha hua time (ms); 0 = focus chal raha hai. */
    fun breakLeftMs(c: Context): Long {
        if (!isPomodoro(c) || !isActive(c)) return 0L
        val e = SystemClock.elapsedRealtime() - sp(c).getLong(KEY_START_ELAPSED, 0L)
        if (e < 0L) return 0L
        val ph = phaseAt(c, e) ?: return 0L
        return if (ph.first) ph.second else 0L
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
        return left.coerceIn(0L, 12 * 3_600_000L) // Bedtime 12 ghante tak ho sakta hai
    }
}
