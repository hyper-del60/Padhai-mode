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
        val reactMs = SystemClock.uptimeMillis() - event.eventTime
        Schedule.runDue(this)
        if (!Prefs.isActive(this)) return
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
            syncNoise()
            if (active) {
                val br = Prefs.breakLeftMs(this@BlockerService) > 0L
                val prev = chimeState
                if (prev != null && prev != br && Prefs.feature(this@BlockerService, "chime", true)) phaseAlert(br)
                chimeState = br
            } else {
                chimeState = null
            }
            if (active && getSystemService(PowerManager::class.java).isInteractive) guardWindows()
            handler.postDelayed(this, if (active) 250L else 2000L)
        }
    }

    private var chimeState: Boolean? = null

    /** Focus <-> break badalte hi notification (awaaz + vibration), break me ek chhota tip bhi. */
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
            val want = mode > 0 && mode < FocusSoundNames.size && Prefs.isActive(this) && Prefs.breakLeftMs(this) == 0L &&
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
        val fg = foreground(snap) ?: return
        if (fg == packageName) return
        if (!isCurrentKeyboard(fg) && hasLauncherIcon(fg)) lastRealPkg = fg
        val (block, why) = verdict(fg)
        if (block) {
            enforce(fg, why, null, snap)
        } else {
            GuardLog.add("ALLOW", fg, why)
            if (Prefs.breakLeftMs(this) == 0L) checkShortVideo(fg)
        }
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

/** Stereo 16-bit awaaz jo bina jhatke ke loop hoti hai. 1 = brown, 2 = white, 3 = singing bowl, 4 = alpha binaural. */
fun makeFocusSound(mode: Int): ShortArray = when (mode) {
    1 -> toStereo(noiseLoop(brown = true))
    2 -> toStereo(noiseLoop(brown = false))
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

/** 8 second ka noise; end ko shuru me barabar power se milaya hai, taaki loop par awaaz na dabe. */
private fun noiseLoop(brown: Boolean): DoubleArray {
    val len = FOCUS_RATE * 8
    val fade = FOCUS_RATE / 2
    val rnd = java.util.Random(7)
    val f = DoubleArray(len + fade)
    var low = 0.0
    var prevLow = 0.0
    var high = 0.0
    for (i in f.indices) {
        val w = rnd.nextDouble() * 2 - 1
        if (brown) {
            low = (low + 0.035 * w) / 1.035
            // Bahut neeche wali (sunai na dene wali) frequency hatao.
            high = 0.99 * (high + low - prevLow)
            prevLow = low
            f[i] = high
        } else {
            f[i] = w
        }
    }
    for (i in 0 until fade) {
        val a = i / fade.toDouble() * Math.PI / 2
        f[i] = f[i] * Math.sin(a) + f[len + i] * Math.cos(a)
    }
    return level(f.copyOf(len), if (brown) 0.95 else 0.35)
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
