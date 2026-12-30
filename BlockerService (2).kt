package com.padhai.mode

import android.accessibilityservice.GestureDescription
import android.app.ActivityManager
import android.graphics.Path
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.accessibility.AccessibilityWindowInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.graphics.Rect
import android.os.PowerManager
import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast

/**
 * Session chalu hone par har naye khule app ko check karta hai.
 * Agar app allowed list mein nahi hai, to seedha Home screen par bhej deta hai.
 */
class BlockerService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastToastAt = 0L
    private var lastCountAt = 0L
    private var lastRebuildAt = 0L
    private var alwaysAllowed: Set<String> = emptySet()
    private var lastRealPkg = ""
    private var wasBreak = false
    private val selfGuard by lazy { SelfGuard(this) }
    private var noFilterSince = 0L
    private var lastGateToast = 0L

    /** "Only listed sites": filter (VPN) chalu na ho to browser bhi nahi. */
    private fun allowListGate(pkg: String, inBreak: Boolean): Boolean {
        val need = !inBreak && Prefs.feature(this, "web", false) && Prefs.feature(this, "web_allow", false)
        val ready = DnsBlockService.running && DnsBlockService.lockdown == DnsBlockService.allowListWanted(this)
        if (!need || ready) { noFilterSince = 0L; return false }
        if (!isBrowser(pkg)) return false
        val now = SystemClock.elapsedRealtime()
        if (noFilterSince == 0L) noFilterSince = now
        if (now - noFilterSince < 2000L) return false
        performGlobalAction(GLOBAL_ACTION_HOME)
        if (now - lastGateToast > 3000L) {
            lastGateToast = now
            GuardLog.add("BLOCK", pkg, "allow-list: VPN chalu nahi")
            Toast.makeText(this, "Allow VPN: Nexo > Website block > Only listed sites", Toast.LENGTH_LONG).show()
        }
        return true
    }

    // Alarm late ho ya phone band kar de, to ye har 15 second me timer check karta hai.
    private val ticker = object : Runnable {
        override fun run() {
            Schedule.runDue(this@BlockerService)
            checkBreakEnd()
            KeepAliveService.refresh(this@BlockerService)
            handler.postDelayed(this, 5_000L)
        }
    }

    companion object {
        private var instance: BlockerService? = null
        val alive: Boolean get() = instance != null
        fun isEscape(pkg: String): Boolean = instance?.escapeApps?.contains(pkg) == true

        /** 1 minute baad emergency wale app ko Home par bhej do (agar abhi bhi wahi khula hai). */
        fun startEmergencyTimer(pkg: String) {
            val s = instance ?: return
            s.handler.postDelayed({
                if (Prefs.isActive(s) && s.lastRealPkg == pkg) {
                    s.performGlobalAction(GLOBAL_ACTION_HOME)
                    Toast.makeText(s, "Emergency time is over.", Toast.LENGTH_SHORT).show()
                }
            }, 60_500L)
        }

        /** Jaane-pehchane browsers (VPN me ye hamesha andar rehte hain). */
        val knownBrowsers = setOf(
            "com.android.chrome", "com.chrome.beta", "com.brave.browser", "com.microsoft.emmx", "com.sec.android.app.sbrowser",
            "org.mozilla.firefox", "org.mozilla.fenix", "com.opera.browser", "com.duckduckgo.mobile.android",
            "com.heytap.browser", "com.coloros.browser", "com.nearme.browser", "com.oppo.browser"
        )

        /** DNS VPN ke liye: kya ye site abhi block honi chahiye? */
        private val dnsCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Boolean, Long>>()

        fun hostBlocked(host: String): Boolean {
            val h = host.removePrefix("www.")
            val now = SystemClock.elapsedRealtime()
            dnsCache[h]?.let { if (now < it.second) return it.first }
            val r = instance?.hostBlockedNow(h) ?: false
            if (dnsCache.size > 800) dnsCache.clear()
            dnsCache[h] = r to (now + 4000L)
            return r
        }

        /** VPN ne ek blocked site pakdi: wo app abhi samne browser hai to Home bhejo aur use band karo. */
        fun onDnsBlocked(host: String, pkg: String?) {
            instance?.dnsHit(host, pkg)
        }

        fun goHome() {
            instance?.performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }

    override fun onDestroy() {
        instance = null
        handler.removeCallbacks(ticker)
        handler.removeCallbacks(fastTicker)
        stopNoise()
        super.onDestroy()
    }

    /**
     * Strict session me ye apps hamesha band: inse accessibility OFF, force stop ya uninstall ho sakta hai.
     * Play Store aur App Market bhi yahan hain, kyunki wahan se bhi app uninstall ho jata hai.
     */
    private val escapeApps = setOf(
        "com.android.settings",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.oplus.appdetail",
        "com.coloros.safecenter",
        "com.oplus.battery",
        "com.coloros.phonemanager",
        "com.oplus.phonemanager",
        "com.android.vending",
        "com.heytap.market",
        "com.oppo.market",
        "com.samsung.android.packageinstaller",
        "com.samsung.android.lool",
        "com.sec.android.app.samsungapps",
        "com.miui.securitycenter",
        "com.miui.packageinstaller",
        "com.xiaomi.market",
        "com.iqoo.secure",
        "com.vivo.appstore"
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        // tap bhi sunna hai, taaki "New Incognito tab" dabate hi pakda jaye
        serviceInfo?.let { info -> info.eventTypes = info.eventTypes or AccessibilityEvent.TYPE_VIEW_CLICKED; serviceInfo = info }
        handler.removeCallbacks(ticker)
        handler.post(ticker)
        handler.removeCallbacks(fastTicker)
        handler.post(fastTicker)
        Schedule.setAlarms(this)
        rebuildAlwaysAllowed()
        if (Prefs.isActive(this)) KeepAliveService.start(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        selfGuard.onEvent(event)
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            // Browser me page badalte hi address turant jaancho, 250ms wale check ka intezaar nahi.
            val p = event.packageName?.toString() ?: return
            if (p != packageName && ((Prefs.feature(this, "web", false) && Prefs.isActive(this)) || AdultSwitch.active(this)) && isBrowser(p)) {
                checkWebsite(p, Prefs.breakLeftMs(this) > 0L, quick = true)
            }
            return
        }
        if (event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            syncVpn()
            guardWindows()
            if (!Prefs.isActive(this) && AdultSwitch.active(this)) adultOnly()
            return
        }
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            browserTapped(event)
            if (!blockSiteTap(event)) blockPrivateClick(event)
            return
        }
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val reactMs = SystemClock.uptimeMillis() - event.eventTime
        Schedule.runDue(this)
        if (!Prefs.isActive(this)) {
            if (AdultSwitch.active(this)) {
                vpnOnBrowserEvent(event)
                adultOnly()
            }
            return
        }
        vpnOnBrowserEvent(event)
        guardWindows()

        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        // Sidebar ko sirf windows ki asli list se pakadte hain (guardWindows). Event se pakadne par rotate par galat block hota tha.
        if (isSidebar(pkg)) return
        if (!isCurrentKeyboard(pkg) && hasLauncherIcon(pkg)) lastRealPkg = pkg
        val (block, why) = verdict(pkg)
        if (block) enforce(pkg, why, reactMs) else GuardLog.add("ALLOW", pkg, why)
    }

    /** Ek app ka faisla: (block karna hai?, wajah). Event aur windows-poll dono yahi use karte hain. */
    private fun verdict(pkg: String): Pair<Boolean, String> {
        if (pkg == packageName) return false to "Nexo khud"
        // Bedtime: sirf zaroori apps (phone, clock, launcher, keyboard); study apps bhi band.
        if (Prefs.isBedtime(this)) {
            if (Prefs.isStrict(this) && pkg in escapeApps) return true to "bedtime strict: Settings/Store jaisa app"
            if (pkg == Prefs.emergencyPkg(this)) return false to "emergency app"
            if (pkg !in alwaysAllowed && SystemClock.elapsedRealtime() - lastRebuildAt > 3000L) rebuildAlwaysAllowed()
            if (pkg in alwaysAllowed || pkg in clockPkgs || isCurrentKeyboard(pkg)) return false to "bedtime: zaroori app (phone/clock/launcher)"
            if (!hasLauncherIcon(pkg)) return false to "helper window (launcher icon nahi)"
            return true to "bedtime: sirf zaroori apps"
        }
        if (Prefs.isStrict(this) && pkg in escapeApps) return true to "strict: Settings/Store jaisa app"
        // Session shuru hone ke baad install hua naya app (break me bhi) nahi chalega.
        if (Prefs.blockNewInstalls(this) && pkg !in alwaysAllowed && hasLauncherIcon(pkg) && isNewInstall(pkg)) {
            return true to "session ke baad install hua"
        }
        if (Prefs.breakLeftMs(this) > 0L) return false to "Pomodoro break"
        if (pkg == Prefs.emergencyPkg(this)) return false to "emergency app"
        if (pkg in alwaysAllowed) return false to "system/launcher/dialer"
        if (pkg in Prefs.getAllowed(this)) return false to "allowed list me hai"
        if (isCurrentKeyboard(pkg)) return false to "keyboard"
        // Keyboard ya launcher badla ho sakta hai: list (3 second me ek baar) dobara bana ke dekho.
        if (SystemClock.elapsedRealtime() - lastRebuildAt > 3000L) {
            rebuildAlwaysAllowed()
            if (pkg in alwaysAllowed) return false to "system/launcher (list refresh ke baad)"
        }
        // Share sheet, file/photo picker, Google popup jaisi helper windows ka launcher icon nahi hota; inhe nahi kaatte.
        if (!hasLauncherIcon(pkg)) return false to "helper window (launcher icon nahi)"
        return true to "allowed list me nahi"
    }

    /** Break khatam hote hi jo app khula hai (aur allowed nahi hai) use Home bhej do. */
    private fun checkBreakEnd() {
        val active = Prefs.isActive(this)
        val inBreak = active && Prefs.breakLeftMs(this) > 0L
        if (wasBreak && !inBreak && active) {
            val p = lastRealPkg
            if (p.isNotEmpty() && p !in alwaysAllowed && p !in Prefs.getAllowed(this) &&
                p != Prefs.emergencyPkg(this) && !isCurrentKeyboard(p)
            ) enforce(p, "pomodoro break khatam", null)
        }
        wasBreak = inBreak
    }

    /** Alarm/Clock app ke package (bedtime me bhi khule rehne chahiye). */
    private val clockPkgs: Set<String> by lazy {
        val set = mutableSetOf(
            "com.android.deskclock", "com.google.android.deskclock", "com.coloros.alarmclock", "com.oplus.alarmclock",
            "com.oneplus.deskclock", "com.sec.android.app.clockpackage", "com.realme.alarmclock", "com.oppo.alarmclock"
        )
        try {
            for (a in listOf(android.provider.AlarmClock.ACTION_SHOW_ALARMS, android.provider.AlarmClock.ACTION_SET_ALARM)) {
                packageManager.queryIntentActivities(android.content.Intent(a), 0).forEach { set += it.activityInfo.packageName }
            }
        } catch (_: Exception) {
        }
        set
    }

    // Browser ka secure DNS (DoH): inhe band rakhte hain, warna browser VPN ko chhodkar seedha nikal jata hai.
    private val dohHosts = listOf(
        "dns.google", "dns.google.com", "cloudflare-dns.com", "one.one.one.one", "dns.quad9.net", "doh.opendns.com",
        "dns.nextdns.io", "doh.dns.sb", "dns.adguard.com", "doh.cleanbrowsing.org"
    )

    private fun hostBlockedNow(host: String): Boolean {
        if (!Prefs.isActive(this)) return AdultSwitch.active(this) && (inList(host, dohHosts) || isAdult(host))
        if (inList(host, dohHosts)) return true
        val webOn = Prefs.feature(this, "web", false)
        val adultOn = adultNow()
        val allowOnly = webOn && Prefs.feature(this, "web_allow", false)
        if (adultOn && isAdult(host)) return true
        if (!webOn || Prefs.breakLeftMs(this) > 0L) return false
        if (allowOnly) return !AllowList.network(host, webSites(true))
        val sites = webSites(false) + (if (Prefs.feature(this, "web_social", false)) distractingSites else emptyList()) + proxySites
        return inList(host, sites)
    }

    private var lastDnsKickAt = 0L
    private var lastDnsLogAt = 0L

    private fun dnsHit(host: String, pkg: String?) {
        if (inList(host, dohHosts)) return
        val now = SystemClock.elapsedRealtime()
        // "Sirf allowed" mode me background ke ads/trackers bahut aate hain: browser ko kick nahi karte, log bhi 5 sec me ek baar.
        if (Prefs.feature(this, "web", false) && Prefs.feature(this, "web_allow", false) && !isAdult(host)) {
            if (loggedHosts.size > 200) loggedHosts.clear()
            if (loggedHosts.add(host)) GuardLog.add("DNS", host, "allowed list me nahi, band")
            return
        }
        GuardLog.add("DNS", host, "VPN ne block kiya" + (if (pkg != null) " ($pkg)" else ""))
        if (pkg == null || pkg == packageName || now - lastDnsKickAt < 3000L) return
        if (!isBrowser(pkg) || pkg != lastRealPkg) return
        lastDnsKickAt = now
        handler.post {
            performGlobalAction(GLOBAL_ACTION_HOME)
            Toast.makeText(this, "Website blocked: $host", Toast.LENGTH_SHORT).show()
            handler.postDelayed({
                try { getSystemService(ActivityManager::class.java).killBackgroundProcesses(pkg) } catch (_: Exception) { }
            }, 900L)
        }
    }

    // ---- DNS VPN: session ke saath, ya (switch ON ho to) sirf tab jab browser screen par ho ----
    private var lastVpnStartAt = 0L
    private var lastBrowserScanAt = 0L
    private var browserSeenAt = 0L

    private fun syncVpn() {
        val now = SystemClock.elapsedRealtime()
        val session = Prefs.isActive(this) &&
            (Prefs.feature(this, "web_vpn", false) || (Prefs.feature(this, "web", false) && Prefs.feature(this, "web_allow", false))) &&
            (Prefs.feature(this, "web", false) || adultNow())
        var want = session || AdultSwitch.active(this)
        val lock = DnsBlockService.allowListWanted(this)
        // Adult block me hamesha, session me switch ke hisaab se: VPN sirf tab jab browser screen par ho.
        if (want && (!session || Prefs.feature(this, "web_vpn_browser", true))) {
            if (now - lastBrowserScanAt >= 50L) {
                lastBrowserScanAt = now
                val seen = browserOnScreen()
                if (seen == true || (seen == null && DnsBlockService.running)) browserSeenAt = maxOf(browserSeenAt, now)
            }
            want = browserSeenAt != 0L && now - browserSeenAt < 400L
            handler.removeCallbacks(vpnRecheck)
            if (want) handler.postDelayed(vpnRecheck, 200L)
        }
        if (!want) noFilterSince = 0L
        if (want == DnsBlockService.running && (!want || DnsBlockService.lockdown == lock)) return
        try {
            if (want) {
                if (now - lastVpnStartAt < 300L) return
                lastVpnStartAt = now
                if (android.net.VpnService.prepare(this) == null) startService(Intent(this, DnsBlockService::class.java))
                else GuardLog.add("DNS", "vpn", "VPN ki permission nahi mili: Features me switch dobara chalao")
            } else {
                startService(Intent(this, DnsBlockService::class.java).setAction(DnsBlockService.ACTION_STOP))
            }
        } catch (e: Exception) {
            GuardLog.add("DNS", "vpn", "VPN start/stop fail: " + e.javaClass.simpleName)
        }
    }

    private val vpnRecheck = Runnable { syncVpn() }

    private fun adultNow(): Boolean = Prefs.feature(this, "web_adult", true) || AdultSwitch.active(this)

    /** Session ke bahar: sirf browser par adult jaanch. */
    private fun adultOnly() {
        val pkg = foreground(snapshot()) ?: return
        if (pkg == packageName || !isBrowser(pkg)) return
        lastRealPkg = pkg
        if (!checkScreen(pkg)) checkWebsite(pkg, false)
    }

    private val browserLabels: Set<String> by lazy {
        (urlBarIds.keys + phoneBrowsers).mapNotNull { p ->
            try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(p, 0)).toString().lowercase() } catch (_: Exception) { null }
        }.toSet()
    }

    /** Browser ke icon par tap hote hi VPN chalu, window khulne ka intezaar nahi. */
    private fun browserTapped(event: AccessibilityEvent) {
        if (!Prefs.isActive(this) && !AdultSwitch.active(this)) return
        val name = (event.text.firstOrNull() ?: event.contentDescription)?.toString()?.trim()?.lowercase() ?: return
        if (name !in browserLabels) return
        browserSeenAt = SystemClock.elapsedRealtime() + 1200L
        syncVpn()
    }

    private fun vpnOnBrowserEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || !isBrowser(pkg) || (Prefs.isActive(this) && verdict(pkg).first)) return
        browserSeenAt = maxOf(browserSeenAt, SystemClock.elapsedRealtime())
        syncVpn()
    }

    /** null = abhi koi app window nahi (notification shade jaisa): pichhli haalat rakho. */
    private fun browserOnScreen(): Boolean? {
        if (!getSystemService(PowerManager::class.java).isInteractive) return false
        val apps = snapshot().filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.pkg.isNotEmpty() }
        if (apps.isEmpty()) return null
        return apps.any { it.pkg != packageName && isBrowser(it.pkg) && (!Prefs.isActive(this) || !verdict(it.pkg).first) }
    }

    private fun isNewInstall(pkg: String): Boolean {
        val start = Prefs.sessionStartMs(this)
        if (start <= 0L) return false
        return try {
            packageManager.getPackageInfo(pkg, 0).firstInstallTime >= start
        } catch (e: Exception) {
            false
        }
    }

    // ---- Windows ki asli list: sidebar panel aur asli foreground app (event ke bharose nahi) ----
    private class Win(val pkg: String, val r: Rect, val active: Boolean, val focused: Boolean, val type: Int)

    private var lastGuardAt = 0L
    private var lastRot = -1
    private var rotateUntil = 0L
    private var sidebarSeenAt = 0L
    private var guardHits = 0
    private var lastHitAt = 0L
    private var guardPauseUntil = 0L
    private var lastEnforceAt = 0L
    private var lastEnforcePkg = ""

    /** Screen rotate hui to 3 second tak sidebar-guard ruka rahe (galat pehchaan se app band na ho). */
    private fun noteRotation() {
        val r = try {
            getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).rotation
        } catch (e: Exception) {
            return
        }
        if (lastRot != -1 && r != lastRot) rotateUntil = SystemClock.elapsedRealtime() + 3000L
        lastRot = r
    }

    // Session chalte waqt screen on ho to har 0.25 second me windows check karo (events ke upar safety net).
    private val fastTicker = object : Runnable {
        override fun run() {
            val active = Prefs.isActive(this@BlockerService)
            syncDnd()
            syncVpn()
            syncNoise()
            syncContentEvents((active && Prefs.feature(this@BlockerService, "web", false)) || AdultSwitch.active(this@BlockerService))
            if (active) {
                val br = Prefs.breakLeftMs(this@BlockerService) > 0L
                val prev = chimeState
                if (prev != null && prev != br && Prefs.feature(this@BlockerService, "chime", true)) { phaseAlert(br); strongAlert() }
                chimeState = br
                val alerts = Prefs.feature(this@BlockerService, "chime", true)
                keepAwake(alerts)
                if (alerts) endWarning()
            } else {
                // session abhi khatm hua (1 min wali beep chal rahi thi) to zor se alert
                if (chimeState != null && SystemClock.elapsedRealtime() - lastWarnAt < 4000L) strongAlert()
                keepAwake(false)
                chimeState = null
            }
            val screen = getSystemService(PowerManager::class.java).isInteractive
            val adult = !active && screen && AdultSwitch.active(this@BlockerService)
            if (active && screen) guardWindows() else if (adult) adultOnly()
            handler.postDelayed(this, if (active || adult) 250L else 2000L)
        }
    }

    private var chimeState: Boolean? = null

    private var contentEvents = false

    /** Page ke andar ke badlav ki khabar sirf session + website block me mangwate hain (battery bachti hai). */
    private fun syncContentEvents(want: Boolean) {
        if (want == contentEvents) return
        val info = serviceInfo ?: return
        val flag = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        info.eventTypes = if (want) info.eventTypes or flag else info.eventTypes and flag.inv()
        serviceInfo = info
        contentEvents = want
    }

    /** Focus <-> break badalte hi notification (awaaz + vibration), break me ek chhota tip bhi. */
    private var lastWarnAt = 0L
    private var wake: PowerManager.WakeLock? = null

    /** Screen band ho tab bhi alert time par baje, isliye session me CPU jagta rakho. */
    private fun keepAwake(on: Boolean) {
        try {
            val l = wake ?: getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nexo:alerts")
                .apply { setReferenceCounted(false) }.also { wake = it }
            if (on) { if (!l.isHeld) l.acquire(10 * 60_000L) } else if (l.isHeld) l.release()
        } catch (_: Exception) {
        }
    }

    /** Focus/break badalne aur session khatm hone wala lamba, zor ka alert. */
    private fun strongAlert() {
        LoudAlert.play(this, 5, 350, 150)
        try {
            getSystemService(android.os.Vibrator::class.java).vibrate(
                android.os.VibrationEffect.createWaveform(longArrayOf(0, 800, 200, 800, 200, 800), intArrayOf(0, 255, 0, 255, 0, 255), -1),
                android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ALARM).build()
            )
        } catch (_: Exception) {
        }
    }

    /** Focus, break ya session khatm hone se 1 minute pehle har 3 second zor ki do beep. */
    private fun endWarning() {
        val rem = Prefs.remainingMs(this)
        val left = minOf(Prefs.pomodoroPhase(this)?.second ?: rem, rem)
        val now = SystemClock.elapsedRealtime()
        if (left !in 1L..60_000L || now - lastWarnAt < 3000L) return
        lastWarnAt = now
        LoudAlert.play(this, 2, 180, 120)
    }

    private fun phaseAlert(isBreak: Boolean) {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            val ch = NotificationChannel("padhai_phase", "Pomodoro phase", NotificationManager.IMPORTANCE_HIGH)
            ch.enableVibration(true)
            ch.vibrationPattern = longArrayOf(0, 250, 120, 250)
            nm.createNotificationChannel(ch)
            val next = Prefs.pomodoroPhase(this)?.second ?: 0L
            val at = android.text.format.DateFormat.getTimeFormat(this).format(java.util.Date(System.currentTimeMillis() + next))
            val tips = listOf("Look far away for 20 seconds.", "Drink some water.", "Stretch your neck and shoulders.", "Stand up and walk a little.")
            val tip = if (isBreak && Prefs.feature(this, "tips", true)) " \u2022 " + tips[((System.currentTimeMillis() / 60_000L) % 4).toInt()] else ""
            nm.notify(
                4,
                Notification.Builder(this, "padhai_phase")
                    .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                    .setContentTitle(if (isBreak) "Break time" else "Focus time")
                    .setContentText((if (isBreak) "Focus starts at " else "Break starts at ") + at + tip)
                    .setAutoCancel(true)
                    .setTimeoutAfter(120_000L)
                    .build()
            )
        } catch (_: Exception) {
        }
    }

    // ---- Focus me Do Not Disturb (permission mile to), break/session khatam hote hi pehle jaisa ----
    private fun syncDnd() {
        if (!Prefs.feature(this, "dnd", false) && !Prefs.dndSet(this)) return
        try {
            val nm = getSystemService(NotificationManager::class.java)
            if (!nm.isNotificationPolicyAccessGranted) return
            val want = Prefs.feature(this, "dnd", false) && Prefs.isActive(this) && Prefs.breakLeftMs(this) == 0L
            val set = Prefs.dndSet(this)
            if (want && !set) {
                Prefs.setDnd(this, true, nm.currentInterruptionFilter)
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            } else if (!want && set) {
                nm.setInterruptionFilter(Prefs.dndPrev(this))
                Prefs.setDnd(this, false, 1)
            }
        } catch (_: Exception) {
        }
    }

    // ---- Focus sound: sirf focus time me (screen band ho tab bhi), phone call ke dauran band ----
    private var noiseTrack: AudioTrack? = null
    private var noisePcm: ShortArray? = null
    private var noisePcmMode = 0
    private var noiseBuilding = false

    private fun syncNoise() {
        val mode = Prefs.noiseMode(this)
        if (mode == 0 && noiseTrack == null) return
        try {
            val want = (mode == 3 || mode == 4) && Prefs.isActive(this) && Prefs.breakLeftMs(this) == 0L &&
                getSystemService(AudioManager::class.java).mode == AudioManager.MODE_NORMAL
            if (!want || mode != noisePcmMode) stopNoise()
            if (!want) return
            if (mode != noisePcmMode) {
                // Awaaz banane me thoda time lagta hai, isliye alag thread par.
                if (noiseBuilding) return
                noiseBuilding = true
                Thread {
                    val pcm = try { makeFocusSound(mode) } catch (e: Throwable) { null }
                    handler.post {
                        noisePcm = pcm
                        noisePcmMode = if (pcm != null) mode else 0
                        noiseBuilding = false
                    }
                }.start()
                return
            }
            val pcm = noisePcm ?: return
            if (noiseTrack == null) noiseTrack = startLoop(pcm)
        } catch (_: Exception) {
        }
    }

    /** Poori awaaz ek baar memory me daal kar bina gap ke loop chalati hai. */
    private fun startLoop(pcm: ShortArray): AudioTrack {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
            )
            .setAudioFormat(
                AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(FOCUS_RATE).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
        try {
            track.write(pcm, 0, pcm.size)
            track.setLoopPoints(0, pcm.size / 2, -1)
            track.setVolume(0.5f)
            track.play()
        } catch (e: Exception) {
            track.release()
            throw e
        }
        return track
    }

    private fun stopNoise() {
        val track = noiseTrack ?: return
        noiseTrack = null
        try {
            track.stop()
        } catch (_: Exception) {
        }
        track.release()
    }

    // ---- Allowed YouTube/Instagram ke andar Shorts/Reels screen pakadna (best-effort: app ke view id par nirbhar) ----
    private var lastShortAt = 0L

    // ---- Website block: browser ke address bar se site padhna (focus time me) ----
    private var lastWebCheckAt = 0L
    private var lastWebBlockAt = 0L
    private var lastWebHost = ""

    /** "YouTube and social media" switch in sites ko band karta hai. */
    private val distractingSites = listOf(
        "youtube.com", "youtu.be", "instagram.com", "facebook.com", "snapchat.com", "x.com", "twitter.com",
        "reddit.com", "netflix.com", "hotstar.com", "jiohotstar.com", "primevideo.com", "mxplayer.in"
    )

    /** Pehle se add ki hui adult sites (user ko kuch likhna nahi padta). */
    private val adultSites = listOf(
        "redtube.com", "youporn.com", "spankbang.com", "brazzers.com", "chaturbate.com", "stripchat.com",
        "onlyfans.com", "eporner.com", "beeg.com", "youjizz.com", "tube8.com", "bangbros.com", "tnaflix.com",
        "livejasmin.com", "bongacams.com", "cam4.com", "camsoda.com", "myfreecams.com", "hclips.com",
        "drtuber.com", "nuvid.com", "motherless.com", "erome.com", "fapello.com", "fansly.com",
        "manyvids.com", "clips4sale.com", "realitykings.com", "naughtyamerica.com", "digitalplayground.com",
        "adultfriendfinder.com", "xtube.com", "thumbzilla.com", "keezmovies.com", "extremetube.com",
        "spankwire.com", "sxyprn.com", "daftsex.com", "fuq.com", "tubegalore.com", "lobstertube.com",
        "anysex.com", "hdzog.com", "vjav.com", "jable.tv", "supjav.com", "hanime.tv"
    )
    /** Site ke naam me ye shabd ho to bhi adult (nayi ya copy sites ke liye). */
    private val adultWords = listOf(
        "porn", "xxx", "xvideo", "xnxx", "xhamster", "hentai", "sexvideo", "desisex", "indiansex", "freesex",
        "sextube", "sexstor", "antarvasna", "kamababa", "fsiblog", "missav", "javhd"
    )
    private val adultTitle = Regex(
        "\\b(pornhub|xvideos|xnxx|xhamster|redtube|youporn|spankbang|brazzers|chaturbate|stripchat|hentai|xxx|porn videos?|sex videos?)\\b",
        RegexOption.IGNORE_CASE
    )

    private fun isAdult(host: String): Boolean =
        inList(host, adultSites) || adultWords.any { it in host } ||
            host.substringAfterLast('.') in listOf("xxx", "porn", "sex", "adult")

    /** Browser package -> uske address bar ke view id. */
    private val urlBarIds: Map<String, List<String>> = mapOf(
        "com.android.chrome" to listOf("url_bar"),
        "com.chrome.beta" to listOf("url_bar"),
        "com.brave.browser" to listOf("url_bar"),
        "com.microsoft.emmx" to listOf("url_bar"),
        "com.sec.android.app.sbrowser" to listOf("location_bar_edit_text"),
        "org.mozilla.firefox" to listOf("mozac_browser_toolbar_url_view", "url_bar_title"),
        "com.opera.browser" to listOf("url_field"),
        "com.duckduckgo.mobile.android" to listOf("omnibarTextInput")
    )

    /** Realme/Oppo ke apne "Browser" app: inke address bar ka id pakka pata nahi, isliye scan karte hain. */
    private val phoneBrowsers = setOf("com.heytap.browser", "com.coloros.browser", "com.nearme.browser", "com.oppo.browser")
    private var browsers: Set<String> = emptySet()
    private var browsersAt = 0L
    private var lastWebDebugAt = 0L

    private fun isBrowser(pkg: String): Boolean {
        if (pkg in urlBarIds || pkg in phoneBrowsers) return true
        val now = SystemClock.elapsedRealtime()
        if (browsersAt == 0L || now - browsersAt > 60_000L) {
            browsersAt = now
            browsers = try {
                packageManager.queryIntentActivities(
                    Intent(Intent.ACTION_VIEW, android.net.Uri.parse("http://example.com"))
                        .addCategory(Intent.CATEGORY_BROWSABLE),
                    PackageManager.MATCH_ALL
                ).map { it.activityInfo.packageName }.toSet()
            } catch (_: Exception) {
                emptySet()
            }
        }
        return pkg in browsers
    }

    /** Toolbar wale address node, webpage ka title, aur log ke liye dikhe hue text. */
    private class Page(val bars: List<AccessibilityNodeInfo>, val title: String, val seen: List<String>)

    private fun scanPage(root: AccessibilityNodeInfo): Page {
        val height = resources.displayMetrics.heightPixels
        val hints = listOf("url", "address", "addr", "omni", "location", "search")
        val bars = ArrayList<AccessibilityNodeInfo>()
        val seen = ArrayList<String>()
        var title = ""
        val queue = ArrayList<AccessibilityNodeInfo>()
        queue.add(root)
        val r = Rect()
        var i = 0
        while (i < queue.size && i < 400) {
            val n = queue[i++]
            // Webpage ke andar nahi jaate: wahan likhe site ke naam se block na ho.
            if (n.className?.toString()?.contains("WebView") == true) {
                if (title.isEmpty()) title = (n.text ?: n.contentDescription)?.toString() ?: ""
                continue
            }
            val text = n.text?.toString() ?: ""
            n.getBoundsInScreen(r)
            // Address bar screen ke sabse upar ya sabse neeche hota hai.
            if (text.isNotEmpty() && n.isVisibleToUser && (r.centerY() < height * 0.18 || r.centerY() > height * 0.85)) {
                val id = n.viewIdResourceName?.substringAfter('/') ?: ""
                seen.add("$id=${text.take(30)}")
                if (hints.any { id.contains(it, true) }) bars.add(n)
            }
            for (c in 0 until n.childCount) n.getChild(c)?.let { queue.add(it) }
        }
        return Page(bars, title, seen)
    }

    /** Address ki jagah sirf page ka naam dikhe to: "... - YouTube" me "youtube.com" pakdo. */
    /** Address bar chhupa ho (scroll kiya, ya login wala page pehle se khula) to page ke title se site pehchano. */
    private fun siteInTitle(title: String, sites: List<String>): String? {
        val t = title.trim().lowercase()
        if (t.isEmpty() || "search" in t || "खोज" in t) return null // search results page site nahi hai
        return sites.firstOrNull {
            val brand = it.substringBefore('.')
            val b = Regex.escape(brand)
            // Naam title ke shuru me ("Instagram", "(3) Facebook – ...") ya aakhir me ("video - YouTube")
            brand.length >= 4 && Regex("^(\\(\\d+\\+?\\) )?$b($| ?[-|•·–—:(])|[-|•·–—/:] *$b$").containsMatchIn(t)
        }
    }

    private fun siteHost(text: String): String? {
        val t = text.replace(Regex("\\p{Cf}"), "").trim().lowercase()
        if (t.isEmpty() || t.any { it.isWhitespace() }) return null
        val host = t.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#')
            .substringAfterLast('@').substringBefore(':').removePrefix("www.").trimEnd('.')
        // Google Translate proxy: www-youtube-com.translate.goog = www.youtube.com
        val real = if (!host.endsWith(".translate.goog")) host
        else host.removeSuffix(".translate.goog").replace("--", "|").replace('-', '.').replace('|', '-').removePrefix("www.")
        return if ('.' in real) real else null
    }

    /** Settings me likhi list (block ya allow). Sirf "youtube" likha ho to "youtube.com" maante hain. */
    private fun webSites(allowOnly: Boolean): List<String> =
        (getSharedPreferences("padhai_prefs", MODE_PRIVATE)
            .getString(if (allowOnly) "web_allow_list" else "web_block_list", "") ?: "")
            .split('\n', ',', ' ')
            .filter { it.isNotBlank() }
            .mapNotNull { siteHost(if ('.' in it) it else "$it.com") }
            .flatMap { listOf(it) + (siteAliases[it] ?: emptyList()) }

    private fun inList(host: String, sites: List<String>): Boolean =
        sites.any { host == it || host.endsWith(".$it") }

    private var lastQuickWebAt = 0L

    private fun checkWebsite(pkg: String, inBreak: Boolean, quick: Boolean = false) {
        val webOn = Prefs.feature(this, "web", false) && Prefs.isActive(this)
        val adultOn = adultNow()
        if (!webOn && !adultOn) return
        val now = SystemClock.elapsedRealtime()
        // Block karne ke baad page badalne ka thoda time do.
        if (now - (if (quick) lastQuickWebAt else lastWebCheckAt) < (if (quick) 60L else 200L) || now - lastWebBlockAt < 1500L) return
        if (!isBrowser(pkg) && pkg !in inAppBrowsers) return
        if (quick) lastQuickWebAt = now else lastWebCheckAt = now
        val root = try { rootInActiveWindow } catch (e: Exception) { null } ?: return
        if (root.packageName?.toString() != pkg) return
        val bar = urlBarIds[pkg]?.firstNotNullOfOrNull { root.findAccessibilityNodeInfosByViewId("$pkg:id/$it").firstOrNull() }
        if (bar?.isFocused == true) return // abhi type ho raha hai
        var found = bar?.text?.toString()?.let { siteHost(it) }
        var title = ""
        var barText = ""
        var shown = "" // realme Browser page ka naam alag node me rakhta hai
        // Tez check sirf address bar dekhta hai; poora page wala check 250ms wale chakkar me hota hai.
        if (found == null && quick) return
        if (found == null) {
            val page = scanPage(root)
            if (page.bars.any { it.isFocused }) return
            found = page.bars.firstNotNullOfOrNull { n -> siteHost(n.text?.toString() ?: "") }
            if (found == null) {
                title = page.title
                if (pkg in phoneBrowsers) shown = root.findAccessibilityNodeInfosByViewId("$pkg:id/web_title").firstOrNull()?.text?.toString()?.lowercase() ?: ""
                barText = page.bars.joinToString(" ") { it.text?.toString() ?: "" }
                if (now - lastWebDebugAt > 15_000L) {
                    lastWebDebugAt = now
                    GuardLog.add("WEB", pkg, "address nahi mila; title=" + title.take(40) + "; " + page.seen.take(8).joinToString(", "))
                }
            }
        }
        val allowOnly = webOn && Prefs.feature(this, "web_allow", false)
        val userSites = if (webOn) webSites(allowOnly) else emptyList()
        val blockSites = if (!webOn || allowOnly) emptyList()
        else userSites + (if (Prefs.feature(this, "web_social", false)) distractingSites else emptyList()) + proxySites
        // realme Browser address bar me URL ki jagah page ka naam dikhata hai, to naam se pehchano
        if (found == null && pkg in phoneBrowsers && !inBreak) {
            val seen = "$barText $title".lowercase()
            if ("search" !in seen) found = blockSites.firstOrNull {
                val brand = it.substringBefore('.')
                brand.length >= 4 && Regex("\\b${Regex.escape(brand)}\\b").containsMatchIn(seen)
            }
        }
        // Break me sirf adult sites band; baaki sites khul sakti hain.
        val host: String = if (found != null) {
            val normalBad = !inBreak && (if (allowOnly) !AllowList.page(found, userSites) else inList(found, blockSites))
            if (!normalBad && !(adultOn && isAdult(found))) {
                if (now - lastWebDebugAt > 10_000L) {
                    lastWebDebugAt = now
                    GuardLog.add("WEB", pkg, "address=$found, block nahi (website switch=$webOn, break=$inBreak, list=${userSites.size})")
                }
                return
            }
            found
        } else {
            // Sirf naam se "allow" tay nahi ho sakta, isliye allow mode me yahan sirf adult.
            (if (!inBreak && !allowOnly) siteInTitle(title, blockSites) else null)
                ?: (if (adultOn && (adultTitle.containsMatchIn(title) || adultTitle.containsMatchIn(shown))) "adult site" else null)
                ?: return
        }

        // Usi site par turant wapas aa gaye (redirect nahi chala) to Home.
        val again = host == lastWebHost && now - lastWebBlockAt < 4000L
        lastWebHost = host
        lastWebBlockAt = now
        val safe = if (allowOnly && !inBreak) userSites.firstOrNull { !isAdult(it) }
        else listOf("google.com", "duckduckgo.com", "bing.com").firstOrNull { !inList(it, blockSites) }
        var moved = false
        if (!again && safe != null) {
            try {
                startActivity(
                    Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://$safe"))
                        .setPackage(pkg)
                        // Har baar naya tab na bane.
                        .putExtra(android.provider.Browser.EXTRA_APPLICATION_ID, packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                moved = true
            } catch (_: Exception) {
            }
        }
        if (!moved) performGlobalAction(GLOBAL_ACTION_HOME)
        GuardLog.add("BLOCK", pkg, "website: $host")
        Prefs.addBlocked(this)
        Toast.makeText(this, "Website blocked: $host", Toast.LENGTH_SHORT).show()
    }

    /** Block ke baad browser ko kahan bhejein. Allow-list me google.com band ho sakta hai, isliye pehli allowed site. */
    private fun safeSite(): String? =
        if (Prefs.isActive(this) && Prefs.feature(this, "web", false) && Prefs.feature(this, "web_allow", false) && Prefs.breakLeftMs(this) == 0L)
            webSites(true).firstOrNull { !isAdult(it) }
        else "google.com"

    private val loggedHosts = HashSet<String>()

    private val privateClickRe = Regex("(incognito|inprivate|private) (tab|window)|in incognito|secret mode|गुप्त", RegexOption.IGNORE_CASE)
    private val inAppBrowsers = setOf("com.google.android.googlequicksearchbox", "org.telegram.messenger", "com.facebook.katana", "com.instagram.android")
    private val proxySites = listOf("croxyproxy.com", "proxysite.com", "kproxy.com", "4everproxy.com", "proxyium.com")
    private val siteAliases = mapOf(
        "youtube.com" to listOf("youtu.be", "youtube-nocookie.com"),
        "facebook.com" to listOf("fb.com", "fb.watch", "messenger.com"),
        "instagram.com" to listOf("instagr.am"),
        "twitter.com" to listOf("x.com"),
        "x.com" to listOf("twitter.com")
    )

    /** realme Browser ke home wale shortcut (Instagram, YT Shorts...) par tap karte hi wapas. */
    private fun blockSiteTap(event: AccessibilityEvent): Boolean {
        val pkg = event.packageName?.toString() ?: return false
        if (pkg !in phoneBrowsers || !Prefs.isActive(this) || Prefs.breakLeftMs(this) > 0L) return false
        if (!Prefs.feature(this, "web", false) || Prefs.feature(this, "web_allow", false)) return false
        val t = (event.text.joinToString(" ") + " " + (event.contentDescription ?: "")).trim().lowercase()
        if (t.isEmpty() || t.length > 60) return false
        GuardLog.add("WEB", pkg, "tap: $t")
        val sites = webSites(false) + (if (Prefs.feature(this, "web_social", false)) distractingSites else emptyList())
        val site = sites.firstOrNull {
            val brand = it.substringBefore('.')
            brand.length >= 4 && (Regex("^${Regex.escape(brand)}\\b").containsMatchIn(t) || (brand == "youtube" && t.startsWith("yt ")))
        }
        val privateMode = "incognito" in t || "private" in t
        if (site == null && !privateMode) return false
        // shortcut se khula page Back se band; private mode me Home
        handler.postDelayed({ performGlobalAction(if (privateMode) GLOBAL_ACTION_HOME else GLOBAL_ACTION_BACK) }, 400L)
        GuardLog.add("BLOCK", pkg, "tap block: " + (site ?: "private mode"))
        Prefs.addBlocked(this)
        Toast.makeText(this, "Blocked: " + (site ?: "private mode"), Toast.LENGTH_SHORT).show()
        return true
    }

    private fun blockPrivateClick(event: AccessibilityEvent) {
        if (!Prefs.isActive(this)) return
        if (!Prefs.feature(this, "web", false) && !adultNow()) return
        val pkg = event.packageName?.toString() ?: return
        if (!isBrowser(pkg)) return
        val t = (event.text.joinToString(" ") + " " + (event.contentDescription ?: "")).trim().lowercase()
        if (t.length > 60 || !privateClickRe.containsMatchIn(t) || listOf("close", "lock", "बंद").any { it in t }) return
        handler.postDelayed({
            try {
                startActivity(
                    Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://" + (safeSite() ?: "google.com"))).setPackage(pkg)
                        .putExtra(android.provider.Browser.EXTRA_APPLICATION_ID, packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
        }, 250L)
        GuardLog.add("BLOCK", pkg, "private tab par tap: $t")
        Prefs.addBlocked(this)
        Toast.makeText(this, "Private / incognito blocked", Toast.LENGTH_SHORT).show()
    }

    private val adultSearchRe = Regex("\\b(porn\\w*|xxx|hentai|xnxx|xvideos?|sex ?videos?|nude videos?|blue film)\\b", RegexOption.IGNORE_CASE)
    private var lastSplitScanAt = 0L

    private fun pauseMedia() {
        val audio = getSystemService(AUDIO_SERVICE) as android.media.AudioManager
        for (a in intArrayOf(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP)) {
            audio.dispatchMediaKeyEvent(android.view.KeyEvent(a, android.view.KeyEvent.KEYCODE_MEDIA_PAUSE))
        }
    }

    /** Split screen / floating ke dusre hisse me adult site khuli ho to pakdo (break me bhi). */
    private fun adultOnScreen(root: AccessibilityNodeInfo): Boolean {
        val queue = arrayListOf(root)
        var hits = 0
        var i = 0
        while (i < queue.size && i < 800) {
            val n = queue[i++]
            if (n.isVisibleToUser) {
                val t = (n.text ?: n.contentDescription)?.toString() ?: ""
                if (siteHost(t)?.let { isAdult(it) } == true) return true
                if (!n.isEditable) hits += adultTitle.findAll(t).count()
                if (hits >= 2) return true
            }
            for (c in 0 until n.childCount) n.getChild(c)?.let { queue.add(it) }
        }
        return false
    }

    private var lastScanAt = 0L
    private var lastFullScanAt = 0L
    private val privateRe = Regex(
        "gone incognito|(you['’]?re|you are) (now )?(incognito|inprivate)|you['’]?re in an? (in)?private (window|tab|mode)|" +
            "browsing inprivate|private browsing (mode )?is on|switch or close (incognito|inprivate|private) tabs?|" +
            "secret mode is (turned )?on|आप गुप्त",
        RegexOption.IGNORE_CASE
    )

    /** Lagbhag har 250ms me kisi bhi app ki poori screen padhta hai: private/incognito tab ya adult content ho to hata deta hai. */
    private fun checkScreen(pkg: String): Boolean {
        if (!Prefs.feature(this, "web", false) && !adultNow()) return false
        val now = SystemClock.elapsedRealtime()
        if (now - lastScanAt < 200L || now - lastWebBlockAt < 1500L) return false
        lastScanAt = now
        val browser = isBrowser(pkg)
        val full = now - lastFullScanAt >= 1000L // poora page (adult words) 1 sec me ek baar
        if (!browser && !full) return false
        if (full) lastFullScanAt = now
        val root = try { rootInActiveWindow } catch (e: Exception) { null } ?: return false
        if (root.packageName?.toString() != pkg) return false
        val queue = arrayListOf(root to false)
        var adultHits = 0
        var why: String? = null
        var proof = ""
        var i = 0
        while (i < queue.size && i < 1500 && why == null) {
            val (n, inPage) = queue[i++]
            val web = inPage || n.className?.toString()?.contains("WebView") == true
            if (n.isVisibleToUser) {
                val t = (n.text?.toString()?.ifBlank { null } ?: n.contentDescription?.toString() ?: "").trim().lowercase()
                // Sirf wahi nishaan jo private mode KHULA hone par dikhte hain, normal mode ke menu/button nahi
                val id = n.viewIdResourceName?.substringAfter('/') ?: ""
                if (browser && !web && !n.isEditable && Prefs.isActive(this) && (privateRe.containsMatchIn(t) || id.contains("incognito_badge"))) {
                    why = "private/incognito tab"
                    proof = " [" + id + ": " + t.take(50) + "]"
                }
                val isBar = listOf("url", "address", "omnibox", "location").any { id.contains(it) }
                if (browser && !web && isBar && !n.isFocused && adultNow() && adultSearchRe.containsMatchIn(t)) why = "adult search"
                // chat me akela "xxx" (kisses) na gine
                if (full && !n.isEditable && (web || !browser)) adultHits += adultTitle.findAll(t).count { browser || !it.value.equals("xxx", true) }
                if (why == null && adultHits >= 2) why = "adult content"
            }
            if (full || !web) for (c in 0 until n.childCount) n.getChild(c)?.let { queue.add(it to web) }
        }
        val reason = why ?: return false
        val again = now - lastWebBlockAt < 6000L
        lastWebBlockAt = now
        var moved = false
        val safe = safeSite()
        if (browser && !again && safe != null) {
            try {
                startActivity(
                    Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://$safe"))
                        .setPackage(pkg)
                        .putExtra(android.provider.Browser.EXTRA_APPLICATION_ID, packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                moved = true
            } catch (_: Exception) {
            }
        }
        if (!moved) performGlobalAction(GLOBAL_ACTION_HOME)
        GuardLog.add("BLOCK", pkg, reason + proof)
        Prefs.addBlocked(this)
        Toast.makeText(this, "Blocked: $reason", Toast.LENGTH_SHORT).show()
        return true
    }

    private fun checkShortVideo(pkg: String) {
        val yt = pkg == "com.google.android.youtube" && Prefs.feature(this, "shorts", false)
        val ig = pkg == "com.instagram.android" && Prefs.feature(this, "reels", false)
        if (!yt && !ig) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastShortAt < 1500L) return
        val ids = if (yt) listOf("reel_player_page_container", "reel_recycler") else listOf("clips_viewer_view_pager")
        @Suppress("DEPRECATION")
        val root = try { rootInActiveWindow } catch (e: Exception) { null } ?: return
        try {
            if (root.packageName?.toString() != pkg) return
            for (id in ids) {
                val found = root.findAccessibilityNodeInfosByViewId("$pkg:id/$id")
                if (!found.isNullOrEmpty()) {
                    lastShortAt = now
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    GuardLog.add("SHORTS", pkg, "Shorts/Reels screen mili ($id): Back dabaya")
                    handler.post { Toast.makeText(this, "Shorts/Reels blocked", Toast.LENGTH_SHORT).show() }
                    return
                }
            }
        } finally {
            @Suppress("DEPRECATION")
            root.recycle()
        }
    }

    @Suppress("DEPRECATION")
    private fun snapshot(): List<Win> {
        val out = ArrayList<Win>()
        val list = try { windows } catch (e: Exception) { return out }
        for (w in list) {
            val root = try { w.root } catch (e: Exception) { null }
            val p = root?.packageName?.toString() ?: ""
            root?.recycle()
            val r = Rect()
            w.getBoundsInScreen(r)
            out += Win(p, r, w.isActive, w.isFocused, w.type)
        }
        return out
    }

    private fun foreground(snap: List<Win>): String? =
        snap.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && (it.active || it.focused) && it.pkg.isNotEmpty() }?.pkg

    private var lastSweepAt = 0L

    private fun guardWindows() {
        if (!Prefs.isActive(this)) return
        noteRotation()
        val now = SystemClock.elapsedRealtime()
        if (now - lastGuardAt < 100L) return
        lastGuardAt = now
        val snap = snapshot()
        if (snap.isEmpty()) return

        // 1) Sidebar panel: focus me ho to turant, sirf bada dikhe to 120 ms ruk kar dobara dekhkar (galat pehchaan se bachne ke liye).
        val minPanelPx = (56 * resources.displayMetrics.density).toInt()
        val panel = snap.firstOrNull { isSidebar(it.pkg) && (it.active || it.focused) }
        if (panel == null) {
            sidebarSeenAt = 0L
            guardHits = 0
        } else if (now < rotateUntil) {
            GuardLog.add("IGNORE", panel.pkg, "screen rotate hui, 3 sec ruka")
        } else if (now >= guardPauseUntil) {
            val sure = panel.active || panel.focused
            if (!sure && sidebarSeenAt == 0L) sidebarSeenAt = now
            if (sure || now - sidebarSeenAt >= 120L) {
                if (now - lastHitAt > 3000L) guardHits = 0
                lastHitAt = now
                if (++guardHits > 8) {
                    guardHits = 0
                    guardPauseUntil = now + 8_000L
                    GuardLog.add("PAUSE", panel.pkg, "3 sec me 8 baar band karna pada (loop jaisa): 8 sec ruk gaya")
                } else {
                    sidebarSeenAt = 0L
                    enforce(panel.pkg, "sidebar panel khula", null, snap, false)
                    return
                }
            }
        }

        // 2) Asli foreground app: event chhoot jaye to bhi pakad lo.
        // Floating / split-screen bhi: screen par jo app allowed nahi, use har aadhe sec me pakdo.
        if (now - lastSweepAt >= 500L) {
            lastSweepAt = now
            val pip = if (android.os.Build.VERSION.SDK_INT < 26) null else try {
                windows.firstOrNull { it.isInPictureInPictureMode }?.root?.packageName?.toString()
            } catch (e: Exception) { null }
            // PiP video Home/Back se band nahi hota, isliye blocked app ka video pause karo
            if (pip != null && verdict(pip).first) pauseMedia()
            if (now - lastSplitScanAt >= 1000L && adultNow()) {
                lastSplitScanAt = now
                val bad = try {
                    windows.firstOrNull { w ->
                        w.type == AccessibilityWindowInfo.TYPE_APPLICATION && !w.isActive && !w.isFocused &&
                            w.root?.let { adultOnScreen(it) } == true
                    }
                } catch (e: Exception) { null }
                if (bad != null) {
                    pauseMedia()
                    // PiP Home se band nahi hota, waha sirf pause
                    if (android.os.Build.VERSION.SDK_INT < 26 || !bad.isInPictureInPictureMode) {
                        performGlobalAction(GLOBAL_ACTION_HOME)
                        GuardLog.add("BLOCK", bad.root?.packageName?.toString() ?: "", "split/floating me adult content")
                        Prefs.addBlocked(this)
                        Toast.makeText(this, "Adult content blocked", Toast.LENGTH_SHORT).show()
                        return
                    }
                }
            }
            for (w in snap) {
                if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION || w.active || w.focused) continue
                if (w.pkg.isEmpty() || w.pkg == packageName || w.pkg == pip) continue
                val (bad, reason) = verdict(w.pkg)
                if (bad) {
                    enforce(w.pkg, reason, null, snap)
                    return
                }
            }
        }

        val fg = foreground(snap) ?: return
        if (fg == packageName) return
        if (!isCurrentKeyboard(fg) && hasLauncherIcon(fg)) lastRealPkg = fg
        val (block, why) = verdict(fg)
        if (block) {
            enforce(fg, why, null, snap)
        } else {
            GuardLog.add("ALLOW", fg, why)
            val inBreak = Prefs.breakLeftMs(this) > 0L
            if (allowListGate(fg, inBreak)) return
            if (!inBreak) checkShortVideo(fg)
            if (!checkScreen(fg)) checkWebsite(fg, inBreak)
        }
    }

    /** Sidebar se khuli floating window par focus nahi hota (Back launcher ko jata hai): pehle uspar tap karke focus lo, phir Back + Home. */
    private fun tapThenBack(w: Win) {
        val x = ((w.r.left + w.r.right) / 2).toFloat()
        val y = w.r.top + 12 * resources.displayMetrics.density
        val done = Runnable {
            performGlobalAction(GLOBAL_ACTION_BACK)
            handler.postDelayed({ performGlobalAction(GLOBAL_ACTION_HOME) }, 150L)
        }
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(Path().apply { moveTo(x, y) }, 0L, 40L)).build()
        val ok = try {
            dispatchGesture(g, object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) { handler.postDelayed(done, 80L) }
                override fun onCancelled(gestureDescription: GestureDescription?) { handler.post(done) }
            }, null)
        } catch (e: Exception) {
            false
        }
        if (!ok) done.run()
    }

    private fun isSidebar(pkg: String): Boolean =
        pkg.contains("sidebar", ignoreCase = true) &&
            (pkg.startsWith("com.coloros.") || pkg.startsWith("com.oplus.") ||
                pkg.startsWith("com.oppo.") || pkg.startsWith("com.realme."))

    /**
     * Block karo. Pehle asli foreground dekho: agar sach me koi allowed app (ya Nexo) samne hai to kuch nahi kaatna.
     * Phir turant Home (chhoti floating window ho to pehle Back se use band karo).
     */
    private fun enforce(pkg: String, why: String, reactMs: Long?, snapIn: List<Win>? = null, verify: Boolean = true) {
        val t0 = SystemClock.elapsedRealtime()
        val snap = snapIn ?: snapshot()
        val win = snap.firstOrNull { it.pkg == pkg && it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        // Is app ki window screen par hai hi nahi (purani event): kuch nahi kaatna.
        // Window dikh rahi ho to floating ho tab bhi band karo, chahe focus kisi allowed app (launcher) par ho.
        if (verify && snap.isNotEmpty() && win == null) {
            GuardLog.add("SKIP", pkg, why + " - is app ki window screen par nahi hai")
            return
        }
        if (pkg == lastEnforcePkg && t0 - lastEnforceAt < 700L) return
        lastEnforcePkg = pkg
        lastEnforceAt = t0

        val dm = resources.displayMetrics
        val floating = win != null &&
            (win.r.width() < dm.widthPixels * 0.85 || win.r.height() < dm.heightPixels * 0.85)
        if (floating && win != null && !(win.active || win.focused)) {
            tapThenBack(win)
        } else {
            if (floating) performGlobalAction(GLOBAL_ACTION_BACK)
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
        // Background me jaate hi app ko poori tarah band kar do, taaki floating me wapas na aaye.
        if (verify) {
            handler.postDelayed({
                try { getSystemService(ActivityManager::class.java).killBackgroundProcesses(pkg) } catch (_: Exception) { }
            }, 900L)
        }
        GuardLog.add(
            "BLOCK", pkg, why + (if (floating) " (floating: back+home)" else ""),
            (reactMs ?: 0L) + (SystemClock.elapsedRealtime() - t0)
        )

        val now = System.currentTimeMillis()
        if (now - lastCountAt > 1500) {
            lastCountAt = now
            Prefs.addBlocked(this)
            Prefs.addTempt(this, pkg)
        }
        if (now - lastToastAt > 2000) {
            lastToastAt = now
            val mins = Prefs.remainingMs(this) / 60_000L + 1
            handler.post {
                val ph = Prefs.pomodoroPhase(this)
                val extra = if (ph != null) "\n" + (if (ph.first) "Focus in " else "Break in ") + (ph.second / 60_000L + 1) + " min" else ""
                Toast.makeText(this, "Study time! $mins min left.$extra\n($pkg)", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** Ye package abhi ka default keyboard hai ya nahi (list ke purane hone par bhi sahi jawab deta hai). */
    private fun isCurrentKeyboard(pkg: String): Boolean = try {
        val current = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        ComponentName.unflattenFromString(current ?: "")?.packageName == pkg
    } catch (_: Exception) {
        false
    }

    /**
     * Jis package ka launcher icon hota hai wahi asli app hai (wahi allowed list me chuna ja sakta hai).
     * Bina icon wale package helper hain (share sheet, file/photo picker, Google popup, phone ke overlay).
     * Shak ho (error aaye) to true, yani block wali taraf.
     */
    private fun hasLauncherIcon(pkg: String): Boolean = try {
        packageManager.getLaunchIntentForPackage(pkg) != null
    } catch (_: Exception) {
        true
    }

    private fun isSystemApp(info: ApplicationInfo?): Boolean =
        info != null && (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0

    /**
     * Wo apps jinhe hamesha chalne dena hai: system UI, launcher, keyboard, dialer.
     * Sirf default launcher/keyboard aur system wale allow hote hain. Koi bhi baad me install hua
     * app khud ko "launcher" ya "keyboard" bata kar block se bach nahi sakta.
     */
    private fun rebuildAlwaysAllowed() {
        val set = HashSet<String>()
        set += packageName
        set += listOf(
            "android",
            "com.android.systemui",
            "com.google.android.permissioncontroller",
            "com.android.permissioncontroller",
            // Calls aur emergency: incoming call screen, telecom aur emergency dialer kabhi block nahi hone chahiye.
            "com.android.incallui",
            "com.android.server.telecom",
            "com.android.phone",
            "com.android.emergency",
            "com.samsung.android.incallui"
        )
        try {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName?.let { set += it }
            packageManager.queryIntentActivities(home, 0).forEach {
                // Settings ke andar ek "FallbackHome" hota hai; use launcher maan kar allow nahi karna.
                val p = it.activityInfo.packageName
                if (p != "com.android.settings" && isSystemApp(it.activityInfo.applicationInfo)) set += p
            }
        } catch (_: Exception) {
        }
        try {
            val current = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            val currentPkg = ComponentName.unflattenFromString(current ?: "")?.packageName
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.enabledInputMethodList.forEach {
                val isCurrent = currentPkg != null && it.packageName == currentPkg
                if (isCurrent || currentPkg == null || isSystemApp(it.serviceInfo.applicationInfo)) {
                    set += it.packageName
                }
            }
        } catch (_: Exception) {
        }
        try {
            val telecom = getSystemService(TELECOM_SERVICE) as TelecomManager
            telecom.defaultDialerPackage?.let { set += it }
        } catch (_: Exception) {
        }
        alwaysAllowed = set
        lastRebuildAt = SystemClock.elapsedRealtime()
    }

    override fun onInterrupt() {}
}

// ---- Focus sound ki awaazein. Sab code se banti hain, koi audio file nahi chahiye. ----
private const val FOCUS_RATE = 22050

/** Stereo 16-bit awaaz jo bina jhatke ke loop hoti hai. 3 = singing bowl, 4 = alpha binaural. */
fun makeFocusSound(mode: Int): ShortArray = when (mode) {
    3 -> toStereo(bowlLoop())
    // Bayen kaan me 200 Hz, dayen me 210 Hz: farq 10 Hz (alpha). Earphones zaroori hain.
    else -> toStereo(toneLoop(200.0), toneLoop(210.0))
}

private fun toStereo(left: DoubleArray, right: DoubleArray = left): ShortArray {
    val out = ShortArray(left.size * 2)
    for (i in left.indices) {
        out[2 * i] = (left[i] * 32767).toInt().coerceIn(-32767, 32767).toShort()
        out[2 * i + 1] = (right[i] * 32767).toInt().coerceIn(-32767, 32767).toShort()
    }
    return out
}

/** Sabse unchi value ko [peak] par le aata hai, taaki awaaz kabhi clip (kharkhar) na ho. */
private fun level(f: DoubleArray, peak: Double): DoubleArray {
    var top = 0.0
    for (v in f) top = maxOf(top, Math.abs(v))
    if (top > 0.0) for (i in f.indices) f[i] *= peak / top
    return f
}

/** Tibetan singing bowl jaisi goonj: har 10 second me ek chot, thodi alag frequency se "wah-wah" lehar. */
private fun bowlLoop(): DoubleArray {
    val secs = 10
    val out = DoubleArray(FOCUS_RATE * secs)
    // frequency (Hz), taakat, goonj kitni der (second)
    val partials = arrayOf(
        doubleArrayOf(220.0, 1.0, 5.0), doubleArrayOf(220.5, 0.8, 5.0),
        doubleArrayOf(601.0, 0.45, 3.5), doubleArrayOf(602.0, 0.3, 3.5),
        doubleArrayOf(1141.0, 0.2, 2.0), doubleArrayOf(1810.0, 0.08, 1.2)
    )
    for ((hz, amp, decay) in partials) {
        // Pichhli choton ki bachi goonj bhi jodi hai, isliye loop ka jod pata nahi chalta.
        val tail = 1.0 / (1.0 - Math.exp(-secs / decay))
        for (i in out.indices) {
            val t = i / FOCUS_RATE.toDouble()
            val env = Math.exp(-t / decay) * (tail - Math.exp(-t / 0.015))
            out[i] += amp * env * Math.sin(2 * Math.PI * hz * t)
        }
    }
    return level(out, 0.9)
}

/** 2 second ki seedhi tone (poore chakkar, isliye loop me "tak" nahi). */
private fun toneLoop(hz: Double): DoubleArray =
    DoubleArray(FOCUS_RATE * 2) { 0.3 * Math.sin(2 * Math.PI * hz * it / FOCUS_RATE) }

/**
 * Zor wala alert. ToneGenerator ka BEEP2 bas 35ms ki do "tik" tha, isliye awaaz dheemi lagti thi.
 * Ab awaaz yahin banti hai, aur bajte waqt alarm volume poora karke baad me pehle jaisa kar dete hain.
 * Earphone lage hon to volume nahi badhate (kaan ke liye).
 */
object LoudAlert {
    private const val RATE = 44100
    private val main by lazy { Handler(Looper.getMainLooper()) }
    private var track: AudioTrack? = null
    private var oldVolume = -1
    private var finish: Runnable? = null

    fun samples(pulses: Int, onMs: Int, gapMs: Int): ShortArray {
        val on = RATE * onMs / 1000
        val gap = RATE * gapMs / 1000
        val fade = RATE / 200 // 5ms, taaki "khat" na ho
        val out = ShortArray(pulses * (on + gap))
        for (p in 0 until pulses) {
            for (i in 0 until on) {
                // 2000 aur 2600 Hz baari baari: phone speaker aur kaan dono ke liye tez
                val f = if ((i / (RATE * 90 / 1000)) % 2 == 0) 2000.0 else 2600.0
                val env = minOf(1.0, i / fade.toDouble(), (on - i) / fade.toDouble())
                val s = kotlin.math.tanh(3.0 * kotlin.math.sin(2.0 * kotlin.math.PI * f * i / RATE))
                out[p * (on + gap) + i] = (s * env * 32000).toInt().toShort()
            }
        }
        return out
    }

    @Synchronized
    fun play(c: Context, pulses: Int, onMs: Int, gapMs: Int) {
        val app = c.applicationContext
        stop(app)
        try {
            val am = app.getSystemService(AudioManager::class.java)
            val pcm = samples(pulses, onMs, gapMs)
            val ms = pcm.size * 1000L / RATE
            // 3 wired headset, 4 wired headphone, 8 bluetooth, 22 USB headset, 26 BLE headset
            val earphones = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in intArrayOf(3, 4, 8, 22, 26) }
            if (!earphones) {
                try {
                    oldVolume = am.getStreamVolume(AudioManager.STREAM_ALARM)
                    am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
                } catch (_: Exception) {
                }
            }
            val t = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                )
                .setAudioFormat(
                    AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track = t
            t.write(pcm, 0, pcm.size)
            t.play()
            // Screen band ho tab bhi awaaz ke baad volume wapas ho sake.
            app.getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nexo:alert").acquire(ms + 2000L)
            val done = Runnable { stop(app) }
            finish = done
            main.postDelayed(done, ms + 300L)
        } catch (_: Exception) {
            stop(app)
        }
    }

    @Synchronized
    private fun stop(c: Context) {
        finish?.let { main.removeCallbacks(it) }
        finish = null
        try {
            track?.release()
        } catch (_: Exception) {
        }
        track = null
        if (oldVolume >= 0) {
            try {
                c.getSystemService(AudioManager::class.java).setStreamVolume(AudioManager.STREAM_ALARM, oldVolume, 0)
            } catch (_: Exception) {
            }
            oldVolume = -1
        }
    }
}
