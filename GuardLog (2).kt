package com.padhai.mode

import android.os.SystemClock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Blocker ke faislon ka chhota record (sirf phone ki memory me): kya allow hua, kya block hua, kitne ms me. */
object GuardLog {
    private val lines = ArrayDeque<String>()
    private val fmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private var lastKey = ""
    private var lastAt = 0L
    private var lastAllow = ""

    @Synchronized
    fun add(kind: String, pkg: String, why: String, ms: Long = -1L) {
        val key = "$kind|$pkg|$why"
        val now = SystemClock.elapsedRealtime()
        if (kind == "ALLOW") {
            if (key == lastAllow) return // wahi app wahi wajah: baar-baar nahi likhna
            lastAllow = key
        } else {
            if (key == lastKey && now - lastAt < 1500L) return
            lastKey = key
            lastAt = now
        }
        lines.addFirst(fmt.format(Date()) + "  " + kind + "  " + pkg + "  - " + why + (if (ms >= 0) "  (" + ms + " ms)" else ""))
        while (lines.size > 120) lines.removeLast()
    }

    @Synchronized
    fun all(): List<String> = lines.toList()

    @Synchronized
    fun clear() {
        lines.clear()
        lastAllow = ""
    }
}
