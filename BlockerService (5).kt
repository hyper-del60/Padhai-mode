package com.padhai.mode

import android.media.AudioAttributes
import android.media.SoundPool
import android.graphics.Rect
import android.os.PowerManager
import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityEvent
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

        fun goHome() {
            instance?.performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }

    override fun onDestroy() {
        instance = null
        handler.removeCallbacks(ticker)
        handler.removeCallbacks(fastTicker)
        handler.removeCallbacks(tickTicker)
        pool?.release()
        pool = null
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
        handler.removeCallbacks(ticker)
        handler.post(ticker)
        handler.removeCallbacks(fastTicker)
        handler.post(fastTicker)
        handler.removeCallbacks(tickTicker)
        handler.post(tickTicker)
        Schedule.setAlarms(this)
        rebuildAlwaysAllowed()
        if (Prefs.isActive(this)) KeepAliveService.start(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            guardWindows()
            return
        }
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        guardWindows()
        Schedule.runDue(this)
        if (!Prefs.isActive(this)) return

        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        // Realme/OPPO/OnePlus Smart Sidebar: yahan se apps nikalte hain, session me ise khulne nahi dena.
        if (isSidebar(pkg)) {
            blockNow(pkg)
            return
        }
        if (!isCurrentKeyboard(pkg) && hasLauncherIcon(pkg)) lastRealPkg = pkg
        if (Prefs.isStrict(this) && pkg in escapeApps) {
            blockNow(pkg)
            return
        }
        // Session shuru hone ke baad install hua naya app (break me bhi) nahi chalega.
        if (Prefs.blockNewInstalls(this) && pkg !in alwaysAllowed && hasLauncherIcon(pkg) && isNewInstall(pkg)) {
            blockNow(pkg)
            return
        }
        // Pomodoro break: escape apps ko chhodkar baaki sab khula hai.
        if (Prefs.breakLeftMs(this) > 0L) return
        // Emergency: ye ek app 1 minute ke liye allow hai.
        if (pkg == Prefs.emergencyPkg(this)) return
        if (pkg in alwaysAllowed) return
        if (pkg in Prefs.getAllowed(this)) return

        // Abhi ka keyboard turant allow (bina 3 second ruke), warna typing ke beech app kat jata tha.
        if (isCurrentKeyboard(pkg)) return

        // Keyboard ya launcher badla ho sakta hai: list (3 second me ek baar se zyada nahi) dobara bana ke check karo.
        if (SystemClock.elapsedRealtime() - lastRebuildAt > 3000L) {
            rebuildAlwaysAllowed()
            if (pkg in alwaysAllowed) return
        }

        // Allowed app ke andar click/typing par share sheet, file/photo picker, Google ke popup jaisi
        // helper windows khulti hain. Inka launcher icon nahi hota, ye koi app nahi hain, isliye inhe
        // block nahi karte. Warna allowed app aur keyboard dono kat jate the.
        if (!hasLauncherIcon(pkg)) return

        blockNow(pkg)
    }

    /** Break khatam hote hi jo app khula hai (aur allowed nahi hai) use Home bhej do. */
    private fun checkBreakEnd() {
        val active = Prefs.isActive(this)
        val inBreak = active && Prefs.breakLeftMs(this) > 0L
        if (wasBreak && !inBreak && active) {
            val p = lastRealPkg
            if (p.isNotEmpty() && p !in alwaysAllowed && p !in Prefs.getAllowed(this) &&
                p != Prefs.emergencyPkg(this) && !isCurrentKeyboard(p)
            ) blockNow(p)
        }
        wasBreak = inBreak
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

    // ---- Sidebar guard: windows ki list dekhkar panel turant pakadta hai (event ka intezaar nahi) ----
    private var lastGuardAt = 0L
    private var guardHits = 0
    private var guardPauseUntil = 0L

    // Session chalte waqt screen on ho to har 0.4 second me windows check karo.
    private val fastTicker = object : Runnable {
        override fun run() {
            val active = Prefs.isActive(this@BlockerService)
            if (active && getSystemService(PowerManager::class.java).isInteractive) guardWindows()
            handler.postDelayed(this, if (active) 400L else 2000L)
        }
    }

    @Suppress("DEPRECATION")
    private fun guardWindows() {
        if (!Prefs.isActive(this)) return
        val now = SystemClock.elapsedRealtime()
        if (now < guardPauseUntil || now - lastGuardAt < 250L) return
        lastGuardAt = now
        val list = try { windows } catch (e: Exception) { return }
        val minPanelPx = (56 * resources.displayMetrics.density).toInt()
        val r = Rect()
        for (w in list) {
            val root = try { w.root } catch (e: Exception) { null } ?: continue
            val pkg = root.packageName?.toString() ?: ""
            root.recycle()
            if (!isSidebar(pkg)) continue
            w.getBoundsInScreen(r)
            // Panel bada hota hai ya focus me hota hai; patli handle patti ko nahi chhedte.
            if (r.width() < minPanelPx && !w.isFocused && !w.isActive) continue
            // Agar band karne ke baad bhi lagatar dikhe to ye galat pehchaan hai: 20 second ruk jao.
            if (++guardHits > 6) {
                guardHits = 0
                guardPauseUntil = now + 20_000L
                return
            }
            blockNow(pkg)
            return
        }
        guardHits = 0
    }

    // ---- Pomodoro break me tik-tik (option on ho to, aur screen on ho tab) ----
    private var pool: SoundPool? = null
    private var tickId = 0
    private var tickReady = false

    private val tickTicker = object : Runnable {
        override fun run() {
            val on = Prefs.tickSound(this@BlockerService) && Prefs.breakLeftMs(this@BlockerService) > 0L &&
                getSystemService(PowerManager::class.java).isInteractive
            if (on) playTick()
            handler.postDelayed(this, if (on) 1000L else 3000L)
        }
    }

    private fun playTick() {
        try {
            if (pool == null) {
                val f = java.io.File(cacheDir, "tick.wav")
                if (!f.exists()) f.writeBytes(makeTickWav())
                val sp = SoundPool.Builder().setMaxStreams(2)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    ).build()
                sp.setOnLoadCompleteListener { _, _, status -> tickReady = status == 0 }
                tickId = sp.load(f.absolutePath, 1)
                pool = sp
            }
            if (tickReady) pool?.play(tickId, 1f, 1f, 1, 0, 1f)
        } catch (_: Exception) {
        }
    }

    /** 60 ms ki chhoti "tik" awaaz khud banata hai (koi audio file nahi chahiye). */
    private fun makeTickWav(): ByteArray {
        val rate = 22050
        val n = rate * 60 / 1000
        val pcm = ByteArray(n * 2)
        val rnd = java.util.Random(1)
        for (i in 0 until n) {
            val t = i / rate.toDouble()
            val v = (Math.sin(2 * Math.PI * 2200 * t) * 0.7 + (rnd.nextDouble() - 0.5) * 0.6) * Math.exp(-t / 0.006)
            val s = (v * 28000).toInt().coerceIn(-32768, 32767)
            pcm[2 * i] = (s and 0xff).toByte()
            pcm[2 * i + 1] = ((s shr 8) and 0xff).toByte()
        }
        val h = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()); h.putInt(36 + pcm.size); h.put("WAVE".toByteArray())
        h.put("fmt ".toByteArray()); h.putInt(16); h.putShort(1); h.putShort(1)
        h.putInt(rate); h.putInt(rate * 2); h.putShort(2); h.putShort(16)
        h.put("data".toByteArray()); h.putInt(pcm.size)
        return h.array() + pcm
    }

    private fun isSidebar(pkg: String): Boolean =
        pkg.contains("sidebar", ignoreCase = true) &&
            (pkg.startsWith("com.coloros.") || pkg.startsWith("com.oplus.") ||
                pkg.startsWith("com.oppo.") || pkg.startsWith("com.realme."))

    private fun blockNow(pkg: String) {
        // Pehle BACK: Realme sidebar/floating window me khula app ya panel band ho, phir HOME.
        performGlobalAction(GLOBAL_ACTION_BACK)
        handler.postDelayed({ performGlobalAction(GLOBAL_ACTION_HOME) }, 150L)

        val now = System.currentTimeMillis()
        if (now - lastCountAt > 1500) {
            lastCountAt = now
            Prefs.addBlocked(this)
        }
        if (now - lastToastAt > 2000) {
            lastToastAt = now
            val mins = Prefs.remainingMs(this) / 60_000L + 1
            handler.post {
                Toast.makeText(
                    this,
                    "Study time! $mins min left.\n($pkg)",
                    Toast.LENGTH_SHORT
                ).show()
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
