package com.polemarxos.doloma.net

import com.polemarxos.doloma.core.DnsWire
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap

/** DNS over HTTPS (JSON API): the way an app can ask the internet's DNS past a DNS ad blocker. */
object Doh {
    data class Server(val label: String, val url: String)

    /** Reached by name: a DNS blocker can stop these by blocking the name. */
    val byName = listOf(
        Server("dns.google", "https://dns.google/resolve"),
        Server("cloudflare-dns.com", "https://cloudflare-dns.com/dns-query"),
        Server("dns.quad9.net", "https://dns.quad9.net:5053/dns-query"),
    )

    /** Reached by IP address: no name lookup at all. */
    val byIp = listOf(
        Server("8.8.8.8", "https://8.8.8.8/resolve"),
        Server("1.1.1.1", "https://1.1.1.1/dns-query"),
    )

    /** [status] 0 = found, 3 = the name doesn't exist. */
    data class Answer(val server: String, val status: Int, val addresses: List<String>)

    private val cache = ConcurrentHashMap<String, Answer>()

    fun clearCache() = cache.clear()

    /** Null when the server could not be reached (blocked or offline). */
    suspend fun query(server: Server, host: String, type: Int = DnsWire.A): Answer? = withContext(Dispatchers.IO) {
        runCatching {
            val url = server.url.toHttpUrl().newBuilder()
                .addQueryParameter("name", host)
                .addQueryParameter("type", type.toString())
                .build()
            val req = Request.Builder().url(url).header("Accept", "application/dns-json").build()
            Http.client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@runCatching null
                parse(server.label, r.body?.string() ?: return@runCatching null)
            }
        }.getOrNull()
    }

    fun parse(server: String, json: String): Answer? = runCatching {
        val o = JSONObject(json)
        val list = mutableListOf<String>()
        o.optJSONArray("Answer")?.let { a ->
            for (i in 0 until a.length()) {
                val r = a.getJSONObject(i)
                val t = r.optInt("type")
                if (t == DnsWire.A || t == DnsWire.AAAA) list += r.optString("data")
            }
        }
        Answer(server, o.optInt("Status", -1), list)
    }.getOrNull()

    /** First answer from any server (by IP first, then by name), cached for this test run. */
    suspend fun resolve(host: String, type: Int = DnsWire.A): Answer? {
        val key = "$host/$type"
        cache[key]?.let { return it }
        for (s in byIp + byName) {
            val a = query(s, host, type) ?: continue
            cache[key] = a
            return a
        }
        return null
    }

    /** True/false when a DoH server could tell; null when none could be reached. */
    suspend fun exists(host: String): Boolean? {
        val a = resolve(host) ?: return null
        return a.status == 0 && a.addresses.isNotEmpty()
    }

    fun toInet(a: Answer): List<InetAddress> =
        a.addresses.mapNotNull { runCatching { InetAddress.getByName(it) }.getOrNull() }
}
