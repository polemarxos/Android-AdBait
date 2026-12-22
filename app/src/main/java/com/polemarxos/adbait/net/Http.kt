package com.polemarxos.adbait.net

import android.net.Network
import com.polemarxos.adbait.core.DnsWire
import com.polemarxos.adbait.core.StandIns
import com.polemarxos.adbait.data.DebugLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Dns
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NoRouteToHostException
import java.net.Proxy
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/** One HTTP request and what happened to it. [body] is cut at [Http.MAX_BODY] ([complete] = false then). */
data class Fetch(
    val code: Int?, val ip: String?, val error: String?, val ms: Long, val rootIssuer: String? = null,
    val body: ByteArray = ByteArray(0), val complete: Boolean = true,
)

/** Name lookup through the phone's own DNS (= through the VPN, when one is on). */
sealed interface Lookup {
    data class Ok(val addresses: List<InetAddress>) : Lookup
    data object NoAnswer : Lookup
    data object Timeout : Lookup
    data class Failed(val error: String) : Lookup
}

object Http {
    const val MAX_BODY = 4L * 1024 * 1024

    /** Stand-in files of uBlock Origin and AdGuard (assets/standins.txt), loaded by [init]. */
    @Volatile var standIns: StandIns = StandIns(emptyMap())
        private set
    /** Subjects of the user-installed certificates: an answer signed by one came through HTTPS filtering. */
    @Volatile var userCas: Set<String> = emptySet()
        private set

    fun init(context: android.content.Context) {
        if (!loaded) {
            standIns = runCatching { StandIns.parse(context.assets.open("standins.txt").bufferedReader().readText()) }
                .getOrElse { DebugLog.error("standins.txt", it); StandIns(emptyMap()) }
            loaded = true
        }
        userCas = runCatching {
            val ks = java.security.KeyStore.getInstance("AndroidCAStore").apply { load(null) }
            ks.aliases().toList().filter { it.startsWith("user:") }
                .mapNotNull { (ks.getCertificate(it) as? X509Certificate)?.subjectX500Principal?.name }.toSet()
        }.getOrDefault(emptySet())
    }

    @Volatile private var loaded = false

    /** True when the answer came through the blocker (its own certificate) rather than from the real server. */
    fun viaBlocker(url: String, rootIssuer: String?): Boolean =
        url.startsWith("http://") || (rootIssuer != null && rootIssuer in userCas)
    const val USER_AGENT = "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .proxy(Proxy.NO_PROXY)
        // HTTP/1.1 only: every test opens its own connection, nothing is shared between tests.
        .protocols(listOf(Protocol.HTTP_1_1))
        .build()

    suspend fun lookup(host: String, network: Network? = null, timeoutMs: Long = 6000): Lookup = withContext(Dispatchers.IO) {
        withTimeoutOrNull(timeoutMs) {
            try {
                val a = runInterruptible { network?.getAllByName(host) ?: InetAddress.getAllByName(host) }
                if (a.isEmpty()) Lookup.NoAnswer else Lookup.Ok(a.toList())
            } catch (_: UnknownHostException) {
                Lookup.NoAnswer
            } catch (e: Exception) {
                Lookup.Failed(describe(e))
            }
        } ?: Lookup.Timeout
    }

    /**
     * GET [url], reading at most a few KB. [addresses] pins the server addresses (so the test knows exactly
     * where it went); [network] sends the request on that network instead of the default one.
     */
    suspend fun fetch(url: String, addresses: List<InetAddress>? = null, network: Network? = null): Fetch =
        withContext(Dispatchers.IO) {
            var ip: String? = null
            val builder = client.newBuilder().eventListener(object : EventListener() {
                override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
                    ip = inetSocketAddress.address?.hostAddress
                }
            })
            if (addresses != null) builder.dns(object : Dns {
                override fun lookup(hostname: String) = addresses
            })
            if (network != null) {
                builder.socketFactory(network.socketFactory)
                if (addresses == null) builder.dns(object : Dns {
                    override fun lookup(hostname: String) = network.getAllByName(hostname).toList()
                })
            }
            val start = System.currentTimeMillis()
            try {
                val req = Request.Builder().url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Cache-Control", "no-cache")
                    .build()
                builder.build().newCall(req).execute().use { r ->
                    var complete = true
                    val bytes = r.body?.source()?.let { src ->
                        val more = try { src.request(MAX_BODY + 1) } catch (_: IOException) { complete = false; false }
                        if (more) complete = false
                        src.buffer.readByteArray(minOf(src.buffer.size, MAX_BODY))
                    } ?: ByteArray(0)
                    val root = (r.handshake?.peerCertificates?.lastOrNull() as? X509Certificate)?.issuerX500Principal?.name
                    Fetch(r.code, ip, null, System.currentTimeMillis() - start, root, bytes, complete)
                }
            } catch (e: Exception) {
                Fetch(null, ip, describe(e), System.currentTimeMillis() - start)
            }
        }

    /** Short, technical, language-neutral description of a network error. */
    fun describe(e: Throwable): String = when (e) {
        is UnknownHostException -> "no DNS answer"
        is SocketTimeoutException -> "timeout"
        is InterruptedIOException -> "timeout"
        is ConnectException -> if (e.message?.contains("EPERM") == true) "not allowed (EPERM)" else "connection refused"
        is NoRouteToHostException -> "no route"
        is SSLException -> if (certificateProblem(e)) CERT_ERROR else "TLS failed"
        is SocketException -> when {
            e.message?.contains("EPERM") == true -> "not allowed (EPERM)"
            e.message?.contains("reset", true) == true -> "connection reset"
            else -> "socket error"
        }
        is IOException -> e.message?.take(60)?.let { "I/O: $it" } ?: "I/O error"
        else -> e.javaClass.simpleName
    }

    /** The server answered TLS, but its certificate isn't valid for this name (or isn't trusted). */
    const val CERT_ERROR = "TLS certificate not valid"

    private fun certificateProblem(e: Throwable): Boolean {
        var c: Throwable? = e
        while (c != null) {
            if (c is javax.net.ssl.SSLPeerUnverifiedException || c is java.security.cert.CertificateException ||
                c is java.security.cert.CertPathValidatorException) return true
            c = c.cause
        }
        return false
    }

    fun isBlockedAnswer(addresses: List<InetAddress>): Boolean =
        addresses.all { val ip = it.hostAddress ?: ""; DnsWire.isSinkhole(ip) || DnsWire.isLocal(ip) }
}
