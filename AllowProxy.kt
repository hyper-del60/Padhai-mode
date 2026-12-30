package com.padhai.mode

import java.io.*
import java.net.*
import java.util.concurrent.*

/** "Only listed sites" ka ek hi niyam: address bar aur network dono yahin se poochte hain. */
object AllowList {
    private val companions = mapOf(
        "wikipedia.org" to listOf("wikimedia.org", "wikidata.org"),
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

/** Phone ke andar (127.0.0.1) chalne wala darwaza: browser ki har connection yahan naam se jaanchi jaati hai. */
class AllowProxy(private val blocked: (String) -> Boolean) {
    private val listener = ServerSocket(0, 128, InetAddress.getByName("127.0.0.1"))
    private val pool = Executors.newCachedThreadPool()
    private val live = ConcurrentHashMap<Socket, String>()
    private val logged = ConcurrentHashMap<String, Boolean>()
    val port: Int get() = listener.localPort

    init {
        pool.execute {
            while (!listener.isClosed) try {
                val c = listener.accept()
                pool.execute { serve(c) }
            } catch (_: Exception) {
            }
        }
    }

    /** Break khatam ya list badli: pehle se khuli connection bhi kaato. */
    fun dropBlocked() {
        try {
            for ((socket, host) in live) if (blocked(host)) close(socket)
        } catch (_: Exception) {
        }
    }

    fun stop() {
        close(listener)
        for ((socket, _) in live) close(socket)
        pool.shutdown()
    }

    private fun close(c: Closeable?) {
        try { c?.close() } catch (_: Exception) { }
    }

    private fun serve(client: Socket) {
        var up: Socket? = null
        try {
            client.soTimeout = 30_000
            val input = BufferedInputStream(client.getInputStream())
            val out = client.getOutputStream()
            val lines = (readHead(input) ?: return).split("\r\n")
            val first = lines[0].split(' ')
            if (first.size != 3) return
            val connect = first[0] == "CONNECT"
            if (!connect && !first[1].startsWith("http://", true)) return
            val authority = (if (connect) first[1] else first[1].substringAfter("://").substringBefore('/')).substringAfterLast('@')
            val host = (if (authority.startsWith("[")) authority.substringAfter('[').substringBefore(']')
            else authority.substringBeforeLast(':')).lowercase().trimEnd('.')
            val target = authority.substringAfterLast(':', "").toIntOrNull() ?: if (connect) 443 else 80
            if (host.isEmpty() || blocked(host)) {
                if (logged.put(host, true) == null) GuardLog.add("ALLOWLIST", host, "band (zaroorat ho to allowed sites me jodo)")
                out.write("HTTP/1.1 403 Forbidden\r\nConnection: close\r\n\r\n".toByteArray())
                return
            }
            val remote = dial(host, target) ?: run {
                out.write("HTTP/1.1 502 Bad Gateway\r\nConnection: close\r\n\r\n".toByteArray())
                return
            }
            up = remote
            client.soTimeout = 0
            live[client] = host
            if (connect) out.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray())
            else {
                val path = "/" + first[1].substringAfter("://").substringAfter('/', "")
                val kept = lines.drop(1).filter { l -> l.isNotEmpty() && listOf("host:", "connection:", "proxy-connection:").none { l.startsWith(it, true) } }
                val request = "${first[0]} $path ${first[2]}\r\nHost: $authority\r\nConnection: close\r\n" + kept.joinToString("") { "$it\r\n" } + "\r\n"
                remote.getOutputStream().write(request.toByteArray(Charsets.ISO_8859_1))
            }
            pool.execute {
                try { pipe(input, remote.getOutputStream()) } catch (_: Exception) { } finally { close(remote) }
            }
            pipe(remote.getInputStream(), out)
        } catch (_: Exception) {
        } finally {
            close(up)
            close(client)
            live.remove(client)
        }
    }

    private fun dial(host: String, port: Int): Socket? {
        val addresses = try { InetAddress.getAllByName(host) } catch (_: Exception) { return null }
        for (a in addresses.take(4)) {
            val s = Socket(Proxy.NO_PROXY)
            try {
                s.connect(InetSocketAddress(a, port), 6000)
                return s
            } catch (_: Exception) {
                close(s)
            }
        }
        return null
    }

    private fun readHead(input: InputStream): String? {
        val b = ByteArrayOutputStream()
        var last = 0
        while (b.size() < 65536) {
            val c = input.read()
            if (c < 0) return null
            b.write(c)
            last = (last shl 8) or c
            if (last == 0x0D0A0D0A) return b.toString("ISO-8859-1")
        }
        return null
    }

    private fun pipe(from: InputStream, to: OutputStream) {
        val buf = ByteArray(16384)
        try {
            while (true) {
                val n = from.read(buf)
                if (n < 0) break
                to.write(buf, 0, n)
                to.flush()
            }
        } catch (_: Exception) {
        }
    }
}
