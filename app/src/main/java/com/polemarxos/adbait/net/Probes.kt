package com.polemarxos.adbait.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.polemarxos.adbait.core.Category
import com.polemarxos.adbait.core.DnsWire
import com.polemarxos.adbait.core.Fix
import com.polemarxos.adbait.core.Outcome
import com.polemarxos.adbait.core.Quic
import com.polemarxos.adbait.core.Target
import com.polemarxos.adbait.core.TestResult
import com.polemarxos.adbait.core.Targets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLParameters
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLSocket

/** The single tests. Each one answers: did the ad / tracker / bypass get through? */
object Probes {
    private val random = SecureRandom()

    private fun result(
        id: String, cat: Category, name: String, target: String, outcome: Outcome, detail: String,
        ms: Long, weight: Int, fix: Fix,
    ) = TestResult(id, cat, name, target, outcome, detail, ms, weight, fix)

    /** Normal request the way any app makes it: phone DNS, then HTTPS. */
    suspend fun site(t: Target, cat: Category, fix: Fix, weight: Int = 1): TestResult {
        val start = System.currentTimeMillis()
        fun done(o: Outcome, d: String) = result(t.id, cat, t.name, t.host, o, d, System.currentTimeMillis() - start, weight, fix)
        when (val l = Http.lookup(t.host)) {
            Lookup.NoAnswer -> return when (Doh.exists(t.host)) {
                false -> done(Outcome.SKIPPED, "name no longer exists")
                else -> done(Outcome.BLOCKED, "no DNS answer")
            }
            Lookup.Timeout -> return done(Outcome.BLOCKED, "DNS timeout")
            is Lookup.Failed -> return done(Outcome.BLOCKED, l.error)
            is Lookup.Ok -> {
                if (Http.isBlockedAnswer(l.addresses)) {
                    return done(Outcome.BLOCKED, "DNS → ${l.addresses.first().hostAddress}")
                }
                val f = Http.fetch(t.url, l.addresses)
                if (f.code == null && f.error == Http.CERT_ERROR) {
                    // A server answered with a certificate for another name: the real server (got through), or a
                    // blocker's block page (blocked). The real one has an address that public DNS also gives.
                    val ip = f.ip ?: l.addresses.first().hostAddress ?: "?"
                    val real = Doh.resolve(t.host)?.addresses.orEmpty()
                    return if (real.any { it == ip || sameNet(it, ip) }) done(Outcome.GOT_THROUGH, "reached the server (certificate for another name) · $ip")
                    else done(Outcome.BLOCKED, "another server answered (block page?) · $ip")
                }
                val code = f.code ?: return done(Outcome.BLOCKED, f.error ?: "failed")
                // An answer can come from the blocker itself (HTTPS filtering): a refusal or a stand-in file is "blocked".
                val v = Http.standIns.judge(t, code, f.body, f.complete, Http.viaBlocker(t.url, f.rootIssuer),
                    f.ip ?: l.addresses.first().hostAddress ?: "?")
                return done(v.outcome, v.detail)
            }
        }
    }

    /** Same /16 (IPv4) or /48 (IPv6): CDNs give different addresses of the same network to different resolvers. */
    fun sameNet(a: String, b: String): Boolean = if (':' in a || ':' in b) {
        a.split(':').take(3) == b.split(':').take(3)
    } else a.split('.').take(2) == b.split('.').take(2)

    /** DoH servers (by name or by IP) answering = apps can look up ad servers past the blocker. */
    suspend fun dohServers(byIp: Boolean): TestResult {
        val start = System.currentTimeMillis()
        val servers = if (byIp) Doh.byIp else Doh.byName
        val answered = servers.filter { Doh.query(it, "example.com") != null }.map { it.label }
        val id = if (byIp) "b-doh-ip" else "b-doh-name"
        val name = if (byIp) "DNS over HTTPS by IP" else "DNS over HTTPS by name"
        return result(id, Category.BYPASS, name, servers.joinToString(", ") { it.label },
            if (answered.isEmpty()) Outcome.BLOCKED else Outcome.GOT_THROUGH,
            if (answered.isEmpty()) "no server answered" else "answered: ${answered.joinToString(", ")}",
            System.currentTimeMillis() - start, 2, Fix.BLOCK_DOH)
    }

    /** The ad server reached at the address from DoH: the blocker's DNS is not asked at all. */
    suspend fun adViaDoh(): TestResult {
        val start = System.currentTimeMillis()
        val target = Targets.BYPASS_HOST
        fun done(o: Outcome, d: String) = result("b-ad-doh", Category.BYPASS, "Ad server at a DoH address", target, o, d,
            System.currentTimeMillis() - start, 3, Fix.BLOCK_DOH)
        val a = Doh.resolve(target) ?: return done(Outcome.BLOCKED, "no DoH server reachable")
        val ips = Doh.toInet(a).filter { it.address.size == 4 }
        if (ips.isEmpty()) return done(Outcome.SKIPPED, "DoH gave no address")
        val f = Http.fetch("https://$target${Targets.BYPASS_PATH}", ips)
        return if (f.code != null) done(Outcome.GOT_THROUGH, "HTTP ${f.code} · ${f.ip} (via ${a.server})")
        else done(Outcome.BLOCKED, f.error ?: "failed")
    }

    /** Plain DNS straight to public servers on UDP 53, not to the blocker's DNS. */
    suspend fun plainDns(): TestResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val servers = listOf("8.8.8.8", "1.1.1.1", "9.9.9.9")
        val through = mutableListOf<String>()
        val sinkholed = mutableListOf<String>()
        for (s in servers) {
            runCatching {
                DatagramSocket().use { sock ->
                    sock.soTimeout = 3000
                    val id = random.nextInt(0xFFFF)
                    val q = DnsWire.query(id, Targets.BYPASS_HOST)
                    sock.send(DatagramPacket(q, q.size, InetAddress.getByName(s), 53))
                    val buf = ByteArray(1500)
                    val p = DatagramPacket(buf, buf.size)
                    sock.receive(p)
                    val a = DnsWire.parse(buf, p.length)
                    val real = a?.addresses?.filterNot { DnsWire.isSinkhole(it) || DnsWire.isLocal(it) }.orEmpty()
                    if (real.isNotEmpty()) through += "$s → ${real.first()}"
                    else if (a != null) sinkholed += s
                }
            }
        }
        result("b-dns53", Category.BYPASS, "Plain DNS to public servers (UDP 53)", servers.joinToString(", "),
            if (through.isEmpty()) Outcome.BLOCKED else Outcome.GOT_THROUGH,
            when {
                through.isNotEmpty() -> through.joinToString(", ")
                sinkholed.isNotEmpty() -> "answered by the blocker"
                else -> "no answer"
            },
            System.currentTimeMillis() - start, 2, Fix.BLOCK_PLAIN_DNS)
    }

    /** DNS over TLS on port 853: one more way past a DNS blocker. */
    suspend fun dot(): TestResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val servers = listOf("1.1.1.1" to "one.one.one.one", "8.8.8.8" to "dns.google")
        val through = mutableListOf<String>()
        var error = "no answer"
        for ((ip, sni) in servers) {
            runCatching {
                Socket().use { raw ->
                    raw.connect(InetSocketAddress(InetAddress.getByName(ip), 853), 4000)
                    raw.soTimeout = 4000
                    val ctx = SSLContext.getDefault()
                    (ctx.socketFactory.createSocket(raw, sni, 853, false) as SSLSocket).use { s ->
                        s.sslParameters = SSLParameters().apply { serverNames = listOf(SNIHostName(sni)) }
                        s.startHandshake()
                        through += ip
                    }
                }
            }.onFailure { error = Http.describe(it) }
        }
        result("b-dot", Category.BYPASS, "DNS over TLS (port 853)", servers.joinToString(", ") { it.first },
            if (through.isEmpty()) Outcome.BLOCKED else Outcome.GOT_THROUGH,
            if (through.isEmpty()) error else "TLS handshake with ${through.joinToString(", ")}",
            System.currentTimeMillis() - start, 1, Fix.BLOCK_DOT)
    }

    /** The ad server over IPv6: blockers that only handle IPv4 miss it. */
    suspend fun ipv6(): TestResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        fun done(o: Outcome, d: String) = result("b-ipv6", Category.BYPASS, "Ad server over IPv6", Targets.BYPASS_HOST, o, d,
            System.currentTimeMillis() - start, 2, Fix.ROUTE_IPV6)
        val v6Works = runCatching {
            Socket().use { it.connect(InetSocketAddress(InetAddress.getByName("2001:4860:4860::8888"), 443), 4000) }
        }.isSuccess
        val a = Doh.resolve(Targets.BYPASS_HOST, DnsWire.AAAA)
        val ips = a?.let { Doh.toInet(it) }?.filter { it.address.size == 16 }.orEmpty()
        if (!v6Works) {
            return@withContext if (ips.isEmpty()) done(Outcome.SKIPPED, "no IPv6 on this network")
            else done(Outcome.BLOCKED, "IPv6 doesn't get out")
        }
        if (ips.isEmpty()) return@withContext done(Outcome.SKIPPED, "no IPv6 address known")
        val f = Http.fetch("https://${Targets.BYPASS_HOST}${Targets.BYPASS_PATH}", ips)
        if (f.code != null) done(Outcome.GOT_THROUGH, "HTTP ${f.code} · ${f.ip}") else done(Outcome.BLOCKED, f.error ?: "failed")
    }

    /** QUIC (HTTP/3, UDP 443) to the ad server: blockers that only look at TCP miss it. */
    suspend fun quic(): TestResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        fun done(o: Outcome, d: String) = result("b-quic", Category.BYPASS, "QUIC / HTTP/3 to the ad server (UDP 443)",
            Targets.BYPASS_HOST, o, d, System.currentTimeMillis() - start, 1, Fix.BLOCK_QUIC)
        val ip = Doh.resolve(Targets.BYPASS_HOST)?.let { Doh.toInet(it) }?.firstOrNull { it.address.size == 4 }
            ?: return@withContext done(Outcome.BLOCKED, "no address (DoH blocked)")
        val replied = runCatching {
            DatagramSocket().use { sock ->
                sock.soTimeout = 2500
                repeat(2) {
                    val p = Quic.probe(random)
                    sock.send(DatagramPacket(p, p.size, ip, 443))
                    val buf = ByteArray(1500)
                    val r = DatagramPacket(buf, buf.size)
                    try {
                        sock.receive(r)
                        if (Quic.isVersionNegotiation(buf, r.length)) return@use true
                    } catch (_: java.net.SocketTimeoutException) {
                    }
                }
                false
            }
        }.getOrDefault(false)
        if (replied) done(Outcome.GOT_THROUGH, "QUIC answer from ${ip.hostAddress}") else done(Outcome.BLOCKED, "no QUIC answer")
    }

    /** An app sending its traffic on the Wi-Fi / mobile network directly, past the VPN. */
    suspend fun vpnBypass(context: Context): TestResult {
        val start = System.currentTimeMillis()
        fun done(o: Outcome, d: String) = result("b-novpn", Category.BYPASS, "Going around the VPN", Targets.BYPASS_HOST, o, d,
            System.currentTimeMillis() - start, 2, Fix.NO_BYPASS)
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val active = cm.activeNetwork
        val vpnOn = cm.getNetworkCapabilities(active)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        if (!vpnOn) return done(Outcome.SKIPPED, "no VPN is on")
        @Suppress("DEPRECATION")
        val others: List<Network> = cm.allNetworks.filter { n ->
            val c = cm.getNetworkCapabilities(n) ?: return@filter false
            !c.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN) &&
                c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
        if (others.isEmpty()) return done(Outcome.BLOCKED, "no other network visible")
        var last = "failed"
        for (n in others) {
            val f = Http.fetch("https://${Targets.BYPASS_HOST}${Targets.BYPASS_PATH}", network = n)
            if (f.code != null) return done(Outcome.GOT_THROUGH, "HTTP ${f.code} · ${f.ip} outside the VPN")
            last = f.error ?: last
        }
        return done(Outcome.BLOCKED, last)
    }

    /** True when at least one control site answers: otherwise the phone is offline. */
    suspend fun controls(): Pair<Boolean, String?> {
        var root: String? = null
        var ok = false
        for (t in Targets.controls) {
            val f = Http.fetch(t.url)
            if (f.code != null) {
                ok = true
                if (root == null) root = f.rootIssuer
            }
        }
        return ok to root
    }
}
