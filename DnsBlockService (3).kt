package com.padhai.mode

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ProxyInfo
import android.net.Uri
import android.os.SystemClock
import android.net.ConnectivityManager
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.Executors

/**
 * Website block ki mazboot parat. Sirf DNS is VPN se guzarta hai (baaki internet seedha chalta hai).
 * Blocked site ka naam resolve hi nahi hota, isliye har browser me (Realme Browser samet) band, address bar padhe bina.
 */
class DnsBlockService : VpnService() {
    companion object {
        @Volatile var running = false
        /** true = chalti tunnel "Only listed sites" wali hai. */
        @Volatile var lockdown = false
        fun allowListWanted(c: Context): Boolean =
            Prefs.isActive(c) && Prefs.feature(c, "web", false) && Prefs.feature(c, "web_allow", false)
        const val ACTION_STOP = "com.padhai.mode.VPN_STOP"
        private const val DNS_IP = "10.77.0.1"
        private const val TUN_IP = "10.77.0.2"
    }

    @Volatile private var tun: ParcelFileDescriptor? = null
    @Volatile private var relay: TcpRelay? = null

    private fun blockedForProxy(host: String): Boolean =
        if (BlockerService.alive) BlockerService.hostBlocked(host) else Prefs.isActive(this)

    private fun httpHandlers(): List<String> = packageManager.queryIntentActivities(
        Intent(Intent.ACTION_VIEW, Uri.parse("http://example.com")).addCategory(Intent.CATEGORY_BROWSABLE), PackageManager.MATCH_ALL
    ).map { it.activityInfo.packageName }.filter { it != packageName }
    // Browser ek page par bahut saare naam ek saath poochta hai; kam thread hon to line lag jati hai.
    private val pool = Executors.newFixedThreadPool(16)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTunnel()
            stopSelf(startId) // turant dobara chalu karne ka sandesh peeche ho to wo na khoye
            return START_NOT_STICKY
        }
        if (tun != null && lockdown != allowListWanted(this)) stopTunnel()
        if (tun == null) startTunnel()
        return START_STICKY
    }

    /** VPN tabhi band hoti hai jab tunnel band ho. */
    private fun stopTunnel() {
        running = false
        relay?.stop()
        relay = null
        val t = tun ?: return
        tun = null
        try { t.close() } catch (_: Exception) { }
        GuardLog.add("DNS", "vpn", "website block VPN band")
    }

    private fun startTunnel() {
        val b = Builder().setSession("Nexo website block").addAddress(TUN_IP, 32).addDnsServer(DNS_IP).addRoute(DNS_IP, 32).setMtu(1500)
        // Sirf browsers is VPN se guzarte hain; baaki sab apps (allowed ya system) ko ye chhuta bhi nahi.
        val lock = allowListWanted(this)
        val browsers = if (lock) (installedBrowsers() + httpHandlers()).distinct() else installedBrowsers()
        if (browsers.isEmpty()) {
            GuardLog.add("DNS", "vpn", "koi browser nahi mila: VPN shuru nahi kiya")
            stopSelf()
            return
        }
        for (p in browsers) try { b.addAllowedApplication(p) } catch (_: Exception) { }
        // Zaroori: VPN me sirf IPv4 likha ho to Android in browsers ka IPv6 internet band kar deta hai,
        // aur Jio jaise IPv6 network par net atakta hai. IPv6 ko seedha jane do.
        if (lock) {
            // Allow-list: browser ka poora IPv4 VPN se (IPv6 band, to browser IPv4 par aata hai). Proxy ki zaroorat nahi.
            b.addRoute("0.0.0.0", 0)
            relay = TcpRelay { blockedForProxy(it) }
        } else {
            try { b.allowFamily(OsConstants.AF_INET6) } catch (_: Exception) { }
        }
        val t = try { b.establish() } catch (e: Exception) { null }
        if (t == null) {
            relay?.stop()
            relay = null
            GuardLog.add("DNS", "vpn", "VPN shuru nahi hua (permission ya dusra VPN)")
            stopSelf()
            return
        }
        tun = t
        lockdown = lock
        running = true
        GuardLog.add("DNS", "vpn", "website block VPN chalu")
        Thread { loop(t) }.start()
    }

    private fun installedBrowsers(): List<String> {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val extra = setOf("com.UCMobile.intl", "mark.via.gp", "com.kiwibrowser.browser", "com.vivaldi.browser", "org.torproject.torbrowser")
        return packageManager.queryIntentActivities(i, 0).map { it.activityInfo.packageName }.distinct()
            .filter { it != packageName && (it in BlockerService.knownBrowsers || it in extra || it.contains("browser", true)) }
    }

    private fun loop(t: ParcelFileDescriptor) {
        val input = FileInputStream(t.fileDescriptor)
        val output = FileOutputStream(t.fileDescriptor)
        val buf = ByteArray(32767)
        val wait = StructPollfd().apply { fd = t.fileDescriptor; events = OsConstants.POLLIN.toShort() }
        val fds = arrayOf(wait)
        val broken = OsConstants.POLLERR or OsConstants.POLLHUP or OsConstants.POLLNVAL
        var sweptAt = 0L
        while (tun === t) {
            if (SystemClock.elapsedRealtime() - sweptAt > 1000L) {
                sweptAt = SystemClock.elapsedRealtime()
                relay?.dropBlocked()
            }
            // Packet aane tak ruko; bina iske loop lagataar ghoomta aur battery khata hai.
            val n = try {
                if (Os.poll(fds, 500) <= 0) continue
                if (wait.revents.toInt() and broken != 0) break
                input.read(buf)
            } catch (e: Exception) {
                break
            }
            if (n > 0) try { handle(buf.copyOf(n), output) } catch (_: Exception) { }
        }
        // Tunnel khud toot gayi: saaf band karo, BlockerService zaroorat ho to dobara chalayega.
        if (tun === t) {
            stopTunnel()
            stopSelf()
        }
    }

    private fun handle(pkt: ByteArray, out: FileOutputStream) {
        if (pkt.size < 28 || (pkt[0].toInt() shr 4) != 4) return
        val ihl = (pkt[0].toInt() and 0x0F) * 4
        if (pkt[9].toInt() == 6) {
            relay?.onPacket(pkt, out)
            return
        }
        if (pkt[9].toInt() != 17 || pkt.size < ihl + 8) return
        val sport = ((pkt[ihl].toInt() and 0xFF) shl 8) or (pkt[ihl + 1].toInt() and 0xFF)
        val dport = ((pkt[ihl + 2].toInt() and 0xFF) shl 8) or (pkt[ihl + 3].toInt() and 0xFF)
        if (dport != 53) {
            relay?.reject(pkt, out)
            return
        }
        val dns = pkt.copyOfRange(ihl + 8, pkt.size)
        val name = qname(dns) ?: return
        val srcIp = pkt.copyOfRange(12, 16)
        val dstIp = pkt.copyOfRange(16, 20)
        var q = 12
        while (q + 2 < dns.size && dns[q].toInt() != 0) q += (dns[q].toInt() and 0xFF) + 1
        val type = if (q + 2 < dns.size) ((dns[q + 1].toInt() and 0xFF) shl 8) or (dns[q + 2].toInt() and 0xFF) else 0
        // Allow-list me IPv6 (28) aur HTTPS (65, ECH) record khali, taaki site ka naam dikhta rahe.
        if (lockdown && (type == 28 || type == 65)) {
            val empty = nxdomain(dns).also { it[3] = 0x80.toByte() }
            synchronized(out) { out.write(reply(srcIp, dstIp, sport, empty)) }
            return
        }
        if (BlockerService.hostBlocked(name)) {
            BlockerService.onDnsBlocked(name, ownerPkg(sport))
            synchronized(out) { out.write(reply(srcIp, dstIp, sport, nxdomain(dns))) }
        } else {
            pool.execute { forward(dns, srcIp, dstIp, sport, out) }
        }
    }

    /** Kis app ne ye DNS sawal poocha (Android 10+). */
    private fun ownerPkg(sport: Int): String? {
        if (Build.VERSION.SDK_INT < 29) return null
        return try {
            val cm = getSystemService(ConnectivityManager::class.java)
            val uid = cm.getConnectionOwnerUid(OsConstants.IPPROTO_UDP, InetSocketAddress(TUN_IP, sport), InetSocketAddress(DNS_IP, 53))
            packageManager.getPackagesForUid(uid)?.firstOrNull()
        } catch (e: Exception) {
            null
        }
    }

    private fun forward(dns: ByteArray, srcIp: ByteArray, dstIp: ByteArray, sport: Int, out: FileOutputStream) {
        val own = networkDns()
        val public = listOf("8.8.8.8", "1.1.1.1").map { InetAddress.getByName(it) }
        val servers = (own.take(1) + public.take(1) + own.drop(1) + public.drop(1)).distinct().map { InetSocketAddress(it, 53) }
        // Adult block me Cloudflare family DNS. Wo na mile to purana raasta, taaki net na ruke.
        val family = listOf("1.1.1.3", "1.0.0.3").map { InetSocketAddress(InetAddress.getByName(it), 53) }
        val answer = (if (AdultSwitch.active(this)) DnsUpstream.ask(dns, family) { protect(it) } else null)
            ?: DnsUpstream.ask(dns, servers) { protect(it) } ?: return
        synchronized(out) { out.write(reply(srcIp, dstIp, sport, answer)) }
    }

    /** Wi-Fi/SIM ke apne DNS server. Nexo khud VPN me nahi hai, isliye activeNetwork asli network hi hai. */
    private fun networkDns(): List<InetAddress> = try {
        val cm = getSystemService(ConnectivityManager::class.java)
        val net = cm.activeNetwork
        val found = if (net == null) null else cm.getLinkProperties(net)?.dnsServers
        found?.filter { it.hostAddress != DNS_IP }?.take(2) ?: emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    private fun qname(d: ByteArray): String? {
        if (d.size < 17) return null
        var i = 12
        val sb = StringBuilder()
        while (i < d.size) {
            val l = d[i].toInt() and 0xFF
            if (l == 0) break
            if (l >= 0xC0 || i + 1 + l > d.size) return null
            if (sb.isNotEmpty()) sb.append('.')
            sb.append(String(d, i + 1, l, Charsets.US_ASCII).lowercase())
            i += 1 + l
        }
        return if (sb.isEmpty()) null else sb.toString()
    }

    /** Sawal ko wapas bhejo, "ye naam hai hi nahi" (NXDOMAIN) ke jawab ke saath. */
    private fun nxdomain(d: ByteArray): ByteArray {
        var i = 12
        while (i < d.size && d[i].toInt() != 0) i += (d[i].toInt() and 0xFF) + 1
        val r = d.copyOf(minOf(d.size, i + 5))
        r[2] = 0x81.toByte()
        r[3] = 0x83.toByte()
        for (k in 6..11) r[k] = 0
        return r
    }

    private fun reply(srcIp: ByteArray, dstIp: ByteArray, sport: Int, payload: ByteArray): ByteArray {
        val len = 28 + payload.size
        val p = ByteArray(len)
        p[0] = 0x45
        p[2] = (len shr 8).toByte()
        p[3] = len.toByte()
        p[8] = 64
        p[9] = 17
        System.arraycopy(dstIp, 0, p, 12, 4)
        System.arraycopy(srcIp, 0, p, 16, 4)
        val ck = checksum(p, 20)
        p[10] = (ck shr 8).toByte()
        p[11] = ck.toByte()
        p[21] = 53
        p[22] = (sport shr 8).toByte()
        p[23] = sport.toByte()
        val ul = 8 + payload.size
        p[24] = (ul shr 8).toByte()
        p[25] = ul.toByte()
        System.arraycopy(payload, 0, p, 28, payload.size)
        return p
    }

    private fun checksum(b: ByteArray, len: Int): Int {
        var sum = 0L
        var i = 0
        while (i < len - 1) {
            sum += ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)
            i += 2
        }
        while (sum shr 16 != 0L) sum = (sum and 0xFFFF) + (sum shr 16)
        return sum.inv().toInt() and 0xFFFF
    }

    override fun onDestroy() {
        stopTunnel()
        pool.shutdownNow()
        super.onDestroy()
    }

    override fun onRevoke() {
        stopTunnel()
        super.onRevoke()
    }
}


/** Asli DNS server se jawab lana. Do se ek saath poochte hain, jo pehle sahi bole wahi; isse net nahi atakta. */
internal object DnsUpstream {
    fun ask(query: ByteArray, servers: List<InetSocketAddress>, protect: (DatagramSocket) -> Unit): ByteArray? {
        if (query.size < 12 || servers.isEmpty()) return null
        return try {
            DatagramSocket().use { s ->
                protect(s)
                var weak: ByteArray? = null // "server fail" jaisa jawab: koi aur na bole to yahi
                val rb = ByteArray(4096)
                // Pehle chakkar me do server, jawab na aaye to sab.
                for ((count, waitMs) in listOf(2 to 1200L, servers.size to 2500L)) {
                    for (server in servers.take(count)) {
                        try { s.send(DatagramPacket(query, query.size, server)) } catch (_: Exception) { }
                    }
                    val until = System.nanoTime() + waitMs * 1_000_000L
                    while (true) {
                        val left = (until - System.nanoTime()) / 1_000_000L
                        if (left <= 0L) break
                        s.soTimeout = left.toInt()
                        val rp = DatagramPacket(rb, rb.size)
                        try { s.receive(rp) } catch (_: java.net.SocketTimeoutException) { break }
                        val from = InetSocketAddress(rp.address, rp.port)
                        // Sirf apne hi sawal ka, apne hi server se aaya jawab.
                        if (rp.length < 12 || rb[0] != query[0] || rb[1] != query[1] || from !in servers) continue
                        val got = rb.copyOf(rp.length)
                        val code = got[3].toInt() and 0x0F
                        if (code == 2 || code == 5) { weak = got; continue }
                        // Jawab kata hua (bahut lamba) ho to poora TCP se lao.
                        return@use if (got[2].toInt() and 0x02 != 0) overTcp(query, from) ?: got else got
                    }
                }
                weak
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun overTcp(query: ByteArray, server: InetSocketAddress): ByteArray? = try {
        java.net.Socket().use { t ->
            t.connect(server, 2000)
            t.soTimeout = 2500
            val frame = ByteArray(query.size + 2)
            frame[0] = (query.size shr 8).toByte()
            frame[1] = query.size.toByte()
            System.arraycopy(query, 0, frame, 2, query.size)
            t.getOutputStream().write(frame)
            val input = java.io.DataInputStream(t.getInputStream())
            val full = ByteArray(input.readUnsignedShort())
            input.readFully(full)
            full
        }
    } catch (_: Exception) {
        null
    }
}
