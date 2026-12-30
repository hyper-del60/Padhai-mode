package com.padhai.mode

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

/** Sirf Nexo ko hataane / band karne wali screen band karta hai. Doosri apps par koi asar nahi. */
class SelfGuard(private val s: AccessibilityService) {
    private val handler = Handler(Looper.getMainLooper())
    private var lastActAt = 0L

    private val installers = setOf(
        "com.google.android.packageinstaller", "com.android.packageinstaller",
        "com.samsung.android.packageinstaller", "com.miui.packageinstaller"
    )
    private val managers = setOf(
        "com.android.settings", "com.oplus.appdetail", "com.coloros.safecenter", "com.coloros.phonemanager",
        "com.oplus.phonemanager", "com.oplus.battery", "com.miui.securitycenter", "com.samsung.android.lool", "com.iqoo.secure",
        "com.android.vending", "com.heytap.market", "com.oppo.market", "com.sec.android.app.samsungapps",
        "com.xiaomi.market", "com.vivo.appstore"
    )
    private val launchers: Set<String> by lazy {
        s.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }.toSet() - "com.android.settings"
    }
    private val label by lazy { s.applicationInfo.loadLabel(s.packageManager).toString().lowercase() }
    private val named by lazy { Regex("\\b${Regex.escape(label)}\\b") }
    private val description by lazy { s.getString(R.string.service_description).take(40).lowercase() }
    private val uninstall = Regex("uninstall|अनइंस्टॉल|अनइंस्टाल")
    private val danger = Regex("uninstall|force.?stop|clear (all )?(data|storage)|disable|अनइंस्टॉल|अनइंस्टाल|ज़बरदस्ती रोकें|स्टोरेज साफ़|डेटा साफ़|बंद करें")

    private class Screen(val texts: List<String>, val boxes: Boolean, val checkedSelf: Boolean)

    private val poll = object : Runnable {
        override fun run() {
            if (!UninstallGuard.isOn(s) || !s.getSystemService(PowerManager::class.java).isInteractive) return
            check()
            val pkg = try { s.rootInActiveWindow?.packageName?.toString() } catch (e: Exception) { null }
            if (pkg != null && (pkg in installers || pkg in managers)) handler.postDelayed(this, 300L)
        }
    }
    private val late = Runnable { check() }

    fun onEvent(e: AccessibilityEvent) {
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && e.eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED) return
        if (!UninstallGuard.isOn(s)) return
        handler.removeCallbacks(poll)
        handler.post(poll)
        handler.removeCallbacks(late) // dialog der se bharta hai
        handler.postDelayed(late, 600L)
    }

    private fun check() {
        if (!UninstallGuard.isOn(s) || SystemClock.elapsedRealtime() - lastActAt < 800L) return
        val windows = try { s.windows } catch (e: Exception) { return }
        for (w in windows) {
            val root = try { w.root } catch (e: Exception) { null } ?: continue
            val pkg = root.packageName?.toString() ?: continue
            if (pkg !in installers && pkg !in managers && pkg !in launchers) continue
            if (!threat(pkg, read(root))) continue
            lastActAt = SystemClock.elapsedRealtime()
            s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            handler.postDelayed({ s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) }, 150L)
            GuardLog.add("BLOCK", pkg, "uninstall protection")
            Toast.makeText(s, "Uninstall protection is on. Turn it off in Nexo > Blocking.", Toast.LENGTH_SHORT).show()
            return
        }
    }

    private fun threat(pkg: String, r: Screen): Boolean {
        val asks = r.texts.any { named.containsMatchIn(it) && uninstall.containsMatchIn(it) }
        if (pkg in installers) return r.texts.any { named.containsMatchIn(it) } && r.texts.any { uninstall.containsMatchIn(it) }
        if (pkg in launchers) return asks
        if (asks || r.texts.any { it.contains(description) }) return true
        // Checkbox wali list: sirf tab jab Nexo tick ho. Warna Nexo ka app-info page.
        return if (r.boxes) r.checkedSelf else r.texts.any { it == label } && r.texts.any { danger.containsMatchIn(it) }
    }

    private fun read(root: AccessibilityNodeInfo): Screen {
        val queue = arrayListOf(root)
        val texts = ArrayList<String>()
        var boxes = false
        var checkedSelf = false
        var i = 0
        while (i < queue.size && i < 600) {
            val n = queue[i++]
            val t = (n.text ?: n.contentDescription)?.toString()?.trim()?.lowercase()
            if (!t.isNullOrEmpty() && n.isVisibleToUser) texts.add(t)
            if (n.className?.contains("CheckBox") == true) {
                boxes = true
                if (n.isChecked && hasLabel(n.parent, 0)) checkedSelf = true
            }
            for (c in 0 until n.childCount) n.getChild(c)?.let { queue.add(it) }
        }
        return Screen(texts, boxes, checkedSelf)
    }

    private fun hasLabel(n: AccessibilityNodeInfo?, depth: Int): Boolean =
        n != null && depth < 3 && (n.text?.toString()?.equals(label, true) == true ||
            (0 until n.childCount).any { hasLabel(n.getChild(it), depth + 1) })
}
