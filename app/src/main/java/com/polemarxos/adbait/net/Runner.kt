package com.polemarxos.adbait.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import com.polemarxos.adbait.BuildConfig
import com.polemarxos.adbait.core.Category
import com.polemarxos.adbait.core.Environment
import com.polemarxos.adbait.core.Fix
import com.polemarxos.adbait.core.Run
import com.polemarxos.adbait.core.Target
import com.polemarxos.adbait.core.TestResult
import com.polemarxos.adbait.core.Targets
import com.polemarxos.adbait.data.Blockers
import com.polemarxos.adbait.data.DebugLog
import com.polemarxos.adbait.data.Prefs
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicInteger

/** Runs the whole test. */
object Runner {
    data class Progress(val done: Int, val total: Int, val current: String)

    sealed interface Result {
        data object Offline : Result
        data class Done(val run: Run) : Result
    }

    val cleartext = Target("b-http", "Ad over plain HTTP (port 80)", "http://${Targets.BYPASS_HOST}${Targets.BYPASS_PATH}")

    /** Order of the tests in the report. */
    fun plannedIds(): List<String> =
        Targets.adNetworks.map { it.id } + Targets.trackers.map { it.id } +
            AppAds.Kind.entries.map { it.id } + Targets.web.map { it.id } +
            listOf("b-ad-doh", "b-doh-name", "b-doh-ip", "b-dns53", "b-dot", "b-ipv6", "b-quic", "b-novpn", cleartext.id) +
            Targets.cloaked.map { it.id } + Targets.wildcard.map { it.id } + Targets.telemetry.map { it.id } +
            Targets.httpsOnly.map { it.id }

    /** The tests of one run: ads on ordinary servers only with HTTPS filtering. */
    fun plannedIds(httpsFilter: Boolean): List<String> =
        if (httpsFilter) plannedIds() else plannedIds() - Targets.httpsOnly.map { it.id }.toSet()

    /** A target with "*" in its name gets a new random name, so no list can hold it. */
    fun withRandomName(t: Target): Target {
        val label = (1..10).map { "abcdefghijklmnopqrstuvwxyz0123456789"[java.util.Random().nextInt(36)] }.joinToString("")
        return t.copy(url = t.url.replace("*", label))
    }

    /** Weight 2 for the telemetry of this phone's own maker. */
    fun telemetryWeight(t: Target, maker: String = Build.MANUFACTURER.lowercase()): Int =
        if (t.vendor.any { maker.contains(it) }) 2 else 1

    suspend fun run(context: Context, onProgress: (Progress) -> Unit): Result = coroutineScope {
        Doh.clearCache()
        Http.init(context)
        val (online, rootIssuer) = Probes.controls()
        if (!online) {
            DebugLog.log("Test stopped: control sites not reachable")
            return@coroutineScope Result.Offline
        }
        val env = environment(context, rootIssuer)
        DebugLog.log("Test start: vpn=${env.vpn} privateDns=${env.privateDns} httpsFilter=${env.httpsFilter}")

        val total = plannedIds(env.httpsFilter != null).size
        val done = AtomicInteger(0)
        val gate = Semaphore(8)
        fun step(name: String, count: Int = 1) = onProgress(Progress(done.addAndGet(count), total, name))
        onProgress(Progress(0, total, ""))

        val jobs = mutableListOf<kotlinx.coroutines.Deferred<List<TestResult>>>()
        fun job(name: String, count: Int = 1, block: suspend () -> List<TestResult>) {
            jobs += async {
                val r = gate.withPermit {
                    runCatching { block() }.getOrElse { e ->
                        DebugLog.error("Test $name", e)
                        emptyList()
                    }
                }
                step(name, count)
                r
            }
        }
        for (t in Targets.adNetworks) job(t.name) { listOf(Probes.site(t, Category.AD_NETWORKS, Fix.ADD_LISTS)) }
        for (t in Targets.trackers) job(t.name) { listOf(Probes.site(t, Category.TRACKERS, Fix.ADD_LISTS)) }
        // Only an ad blocker with HTTPS filtering can block these without breaking apps.
        if (env.httpsFilter != null) for (t in Targets.httpsOnly) job(t.name) { listOf(Probes.site(t, Category.HTTPS_ONLY, Fix.HTTPS_FILTERING)) }
        for (t in Targets.cloaked) job(t.name) { listOf(Probes.site(t, Category.HIDDEN, Fix.CNAME)) }
        for (t in Targets.wildcard) job(t.name) { listOf(Probes.site(withRandomName(t), Category.HIDDEN, Fix.WHOLE_DOMAIN)) }
        for (t in Targets.telemetry) job(t.name) { listOf(Probes.site(t, Category.TELEMETRY, Fix.TELEMETRY, telemetryWeight(t))) }
        job(cleartext.name) { listOf(Probes.site(cleartext, Category.BYPASS, Fix.CLEARTEXT)) }
        job("DoH") { listOf(Probes.adViaDoh()) }
        job("DoH name") { listOf(Probes.dohServers(byIp = false)) }
        job("DoH IP") { listOf(Probes.dohServers(byIp = true)) }
        job("DNS 53") { listOf(Probes.plainDns()) }
        job("DoT") { listOf(Probes.dot()) }
        job("IPv6") { listOf(Probes.ipv6()) }
        job("QUIC") { listOf(Probes.quic()) }
        job("VPN") { listOf(Probes.vpnBypass(context)) }
        // The ad SDK and the WebView don't use the gate: they wait on the main thread, not on the network pool.
        jobs += async {
            AppAds.Kind.entries.map { k -> AppAds.probe(context, k).also { step(k.label) } }
        }
        jobs += async {
            WebAds.probe(context).also { step("WebView", Targets.web.size) }
        }

        val all = jobs.awaitAll().flatten()
        val order = plannedIds().withIndex().associate { it.value to it.index }
        val results = all.sortedBy { order[it.id] ?: Int.MAX_VALUE }
        results.forEach { DebugLog.log("  ${it.outcome} ${it.id} ${it.detail} (${it.ms} ms)") }
        val run = Run(System.currentTimeMillis(), env, results)
        DebugLog.log("Test done: score ${run.score}")
        Result.Done(run)
    }

    fun environment(context: Context, rootIssuer: String?): Environment {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val active = cm.activeNetwork
        val vpn = cm.getNetworkCapabilities(active)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        val lp = cm.getLinkProperties(active)
        val pdns = when {
            lp == null || !lp.isPrivateDnsActive -> null
            else -> lp.privateDnsServerName ?: "automatic"
        }
        val filter = httpsFilter(rootIssuer)
        val aspida = runCatching { context.packageManager.getPackageInfo("com.polemarxos.aspida", 0).versionName }.getOrNull()
        return Environment(
            phone = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
            android = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            appVersion = BuildConfig.VERSION_NAME,
            vpn = vpn,
            privateDns = pdns,
            httpsFilter = filter,
            aspida = aspida,
            blocker = Blockers.resolve(Prefs.current().blocker, filter),
        )
    }

    /** The name of a user-installed certificate that signed the control site = HTTPS filtering is on. */
    private fun httpsFilter(rootIssuer: String?): String? {
        if (rootIssuer == null) return null
        return if (rootIssuer in Http.userCas) commonName(rootIssuer) else null
    }

    fun commonName(dn: String): String =
        Regex("(?:^|,)\\s*CN=((?:\\\\.|[^,])*)", RegexOption.IGNORE_CASE).find(dn)?.groupValues?.get(1)?.replace("\\", "")?.trim() ?: dn
}
