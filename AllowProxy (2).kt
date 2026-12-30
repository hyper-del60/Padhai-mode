package com.padhai.mode

import java.io.*
import java.net.*
import java.util.concurrent.*

/** "Only listed sites" ka ek hi niyam: address bar aur network dono yahin se poochte hain. */
object AllowList {
    private val companions = mapOf(
        "wikipedia.org" to listOf("wikimedia.org", "wikidata.org"),
        "instagram.com" to listOf("cdninstagram.com", "fbcdn.net", "facebook.net"),
        "facebook.com" to listOf("fbcdn.net", "facebook.net"),
        "x.com" to listOf("twimg.com", "t.co"),
        "reddit.com" to listOf("redd.it", "redditstatic.com", "redditmedia.com"),
        "google.com" to listOf("google.co.in", "gstatic.com"),
        "youtube.com" to listOf("youtu.be", "ytimg.com", "googlevideo.com", "youtube-nocookie.com"),
        "khanacademy.org" to listOf("kastatic.org", "kasandbox.org"),
        "github.com" to listOf("githubusercontent.com", "githubassets.com"),
        "stackoverflow.com" to listOf("sstatic.net", "stackexchange.com"),
        "chatgpt.com" to listOf("openai.com", "oaistatic.com", "oaiusercontent.com")
    )
    // Page ke zaroori CDN/certificate wale naam.
    private val infra = listOf(
        "gstatic.com", "googleapis.com", "googleusercontent.com", "ggpht.com", "cloudfront.net", "akamaihd.net",
        "akamaized.net", "fastly.net", "cloudflare.com", "jsdelivr.net", "unpkg.com", "cdnjs.com", "bootstrapcdn.com",
        "jquery.com", "fontawesome.com", "typekit.net", "digicert.com", "letsencrypt.org", "sectigo.com", "globalsign.com", "wp.com"
    )

    private fun under(h: String, list: List<String>) = list.any { h == it || h.endsWith(".$it") }

    fun page(host: String, sites: List<String>) = under(host, sites + sites.flatMap { companions[it] ?: emptyList() })

    /** Khali list = sab band. */
    fun network(host: String, sites: List<String>) = sites.isNotEmpty() && (page(host, sites) || under(host, infra))
}

/** "Only listed sites": browser ki har TCP connection VPN ke andar se jaati hai; site ka naam (TLS SNI / HTTP Host) dekh kar. */
class TcpRelay(private val blocked: (String) -> Boolean) {
    private class Conn(val key: String, val client: ByteArray, val server: ByteArray, val sport: Int, val dport: Int, val out: OutputStream) {
        @Volatile var seq = 0
        @Volatile var nxt = 0
        @Volatile var acked = 0
        @Volatile var window = 65535
        @Volatile var dead = false
        @Volatile var finIn = false
        @Volatile var finOut = false
        @Volatile var socket: Socket? = null
        var opened = false
        var host: String? = null
        var first = ByteArray(0)
        val up = LinkedBlockingQueue<ByteArray>()
    }

    private val conns = ConcurrentHashMap<String, Conn>()
    private val pool = Executors.newCachedThreadPool()
    private val logged = HashSet<String>()
    private val none = ByteArray(0)
    private val FIN = 1
    private val SYN = 2
    private val RST = 4
    private val PSH = 8
    private val ACK = 16

    fun onPacket(p: ByteArray, out: OutputStream) {
        if (p.size < 40) return
        val ihl = (p[0].toInt() and 15) * 4
        val total = minOf(u16(p, 2), p.size)
        if (total < ihl + 20) return
        val sport = u16(p, ihl)
        val dport = u16(p, ihl + 2)
        val seq = u32(p, ihl + 4)
        val ack = u32(p, ihl + 8)
        val head = ((p[ihl + 12].toInt() and 255) shr 4) * 4
        val flags = p[ihl + 13].toInt() and 255
        val len = total - ihl - head
        if (len < 0) return
        val key = "$sport/${u32(p, 16)}/$dport"
        fun fresh() = Conn(key, p.copyOfRange(12, 16), p.copyOfRange(16, 20), sport, dport, out)
        if (flags and SYN != 0) {
            conns[key]?.let { drop(it) }
            val c = fresh()
            c.nxt = seq + 1
            c.seq = kotlin.random.Random.nextInt()
            c.acked = c.seq + 1
            conns[key] = c
            synchronized(c) { send(c, SYN or ACK); c.seq += 1 }
            if (dport == 853) open(c) // Private DNS ko chalne do; site ki jaanch naam se hoti hi hai
            return
        }
        val c = conns[key]
        if (c == null) {
            if (flags and RST == 0) fresh().also { it.seq = ack; it.nxt = seq + len; send(it, RST or ACK) }
            return
        }
        if (flags and RST != 0) { drop(c); return }
        c.window = u16(p, ihl + 14)
        if (flags and ACK != 0 && ack - c.acked > 0) c.acked = ack
        val fin = flags and FIN != 0
        if (len == 0 && !fin) return
        if (seq != c.nxt) { synchronized(c) { send(c, ACK) }; return }
        c.nxt += len + (if (fin) 1 else 0)
        synchronized(c) { send(c, ACK) }
        if (len > 0) deliver(c, p.copyOfRange(ihl + head, total))
        if (fin && !c.dead) {
            c.finIn = true
            if (!c.opened) {
                synchronized(c) { send(c, FIN or ACK); c.seq += 1 }
                drop(c)
            } else {
                c.up.offer(none)
                if (c.finOut) drop(c)
            }
        }
    }

    /** DNS ke alawa UDP (QUIC) band: turant ICMP "port unreachable", taaki browser bina atke TCP par aaye. */
    fun reject(p: ByteArray, out: OutputStream) {
        val quoted = (p[0].toInt() and 15) * 4 + 8
        if (p.size < quoted) return
        val r = ByteArray(28 + quoted)
        r[0] = 0x45
        put16(r, 2, r.size)
        r[8] = 64
        r[9] = 1
        System.arraycopy(p, 16, r, 12, 4)
        System.arraycopy(p, 12, r, 16, 4)
        put16(r, 10, checksum(r, 0, 20, 0))
        r[20] = 3
        r[21] = 3
        System.arraycopy(p, 0, r, 28, quoted)
        put16(r, 22, checksum(r, 20, r.size - 20, 0))
        try { synchronized(out) { out.write(r) } } catch (_: Exception) { }
    }

    private fun deliver(c: Conn, data: ByteArray) {
        if (c.opened) { c.up.offer(data); return }
        c.first += data
        val name = sniff(c.first)
        if (name == null && c.first.size < 32768) return
        val host = name?.lowercase()?.trimEnd('.') ?: ""
        if (host.isEmpty() || blocked(host)) {
            if (logged.add(host)) GuardLog.add("ALLOWLIST", host, "band (zaroorat ho to allowed sites me jodo)")
            reset(c)
            return
        }
        c.host = host
        open(c)
    }

    private fun open(c: Conn) {
        c.opened = true
        val first = c.first
        pool.execute {
            try {
                val s = Socket()
                c.socket = s
                s.connect(InetSocketAddress(InetAddress.getByAddress(c.server), c.dport), 8000)
                if (c.dead) { s.close(); return@execute }
                val o = s.getOutputStream()
                o.write(first)
                pool.execute {
                    try {
                        while (true) {
                            val d = c.up.take()
                            if (d.isEmpty()) break
                            o.write(d)
                        }
                        s.shutdownOutput()
                    } catch (_: Exception) {
                    }
                }
                val input = s.getInputStream()
                val buf = ByteArray(16384)
                while (!c.dead) {
                    val n = input.read(buf)
                    if (n < 0) break
                    var off = 0
                    while (off < n && !c.dead) {
                        val room = c.window - (c.seq - c.acked)
                        if (room <= 0) { Thread.sleep(3); continue }
                        val size = minOf(room, n - off, 1360)
                        synchronized(c) { send(c, PSH or ACK, buf, off, size); c.seq += size }
                        off += size
                    }
                }
                if (!c.dead) {
                    synchronized(c) { send(c, FIN or ACK); c.seq += 1 }
                    c.finOut = true
                    if (c.finIn) drop(c)
                }
            } catch (_: Exception) {
                reset(c)
            }
        }
    }

    private fun reset(c: Conn) {
        if (c.dead) return
        synchronized(c) { send(c, RST or ACK) }
        drop(c)
    }

    private fun drop(c: Conn) {
        c.dead = true
        conns.remove(c.key, c)
        c.up.offer(none)
        try { c.socket?.close() } catch (_: Exception) { }
    }

    /** Break khatam ya list badli: khuli connection bhi kaato. */
    fun dropBlocked() {
        for (c in conns.values) {
            val h = c.host
            if (h != null && blocked(h)) reset(c)
        }
    }

    fun stop() {
        for (c in conns.values) drop(c)
        pool.shutdown()
    }

    /** null = abhi aur data chahiye, "" = naam nahi mila. */
    private fun sniff(b: ByteArray): String? {
        if (b[0] != 0x16.toByte()) {
            val s = String(b, Charsets.ISO_8859_1)
            if (!s.contains("\r\n\r\n")) return null
            return s.split("\r\n").firstOrNull { it.startsWith("Host:", true) }?.substring(5)?.trim()?.substringBefore(':') ?: ""
        }
        if (b.size < 5 || b.size < 5 + u16(b, 3)) return null
        return try {
            var i = 43
            i += 1 + (b[i].toInt() and 255)
            i += 2 + u16(b, i)
            i += 1 + (b[i].toInt() and 255)
            val end = i + 2 + u16(b, i)
            i += 2
            var found = ""
            while (i + 4 <= end) {
                if (u16(b, i) == 0) { found = String(b, i + 9, u16(b, i + 7), Charsets.US_ASCII); break }
                i += 4 + u16(b, i + 2)
            }
            found
        } catch (_: Exception) {
            ""
        }
    }

    private fun send(c: Conn, flags: Int, data: ByteArray = none, off: Int = 0, len: Int = 0) {
        val opt = if (flags and SYN != 0) 4 else 0
        val total = 40 + opt + len
        val p = ByteArray(total)
        p[0] = 0x45
        put16(p, 2, total)
        p[8] = 64
        p[9] = 6
        System.arraycopy(c.server, 0, p, 12, 4)
        System.arraycopy(c.client, 0, p, 16, 4)
        put16(p, 10, checksum(p, 0, 20, 0))
        put16(p, 20, c.dport)
        put16(p, 22, c.sport)
        put16(p, 24, c.seq ushr 16)
        put16(p, 26, c.seq)
        put16(p, 28, c.nxt ushr 16)
        put16(p, 30, c.nxt)
        p[32] = (((20 + opt) / 4) shl 4).toByte()
        p[33] = flags.toByte()
        put16(p, 34, 65535)
        if (opt > 0) { p[40] = 2; p[41] = 4; put16(p, 42, 1360) }
        System.arraycopy(data, off, p, 40 + opt, len)
        var pseudo = 6 + total - 20
        for (i in 12 until 20 step 2) pseudo += u16(p, i)
        put16(p, 36, checksum(p, 20, total - 20, pseudo))
        try { synchronized(c.out) { c.out.write(p) } } catch (_: Exception) { }
    }

    private fun checksum(b: ByteArray, from: Int, len: Int, start: Int): Int {
        var sum = start.toLong()
        var i = from
        while (i < from + len - 1) { sum += u16(b, i); i += 2 }
        if (len % 2 != 0) sum += (b[from + len - 1].toInt() and 255) shl 8
        while (sum shr 16 != 0L) sum = (sum and 0xFFFF) + (sum shr 16)
        return sum.inv().toInt() and 0xFFFF
    }

    private fun u16(b: ByteArray, i: Int) = ((b[i].toInt() and 255) shl 8) or (b[i + 1].toInt() and 255)
    private fun u32(b: ByteArray, i: Int) = (u16(b, i) shl 16) or u16(b, i + 2)
    private fun put16(b: ByteArray, i: Int, v: Int) {
        b[i] = (v shr 8).toByte()
        b[i + 1] = v.toByte()
    }
}
