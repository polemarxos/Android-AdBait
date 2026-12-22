package com.polemarxos.adbait.export

import android.content.Context
import android.content.res.Configuration
import com.polemarxos.adbait.core.Category
import com.polemarxos.adbait.core.Outcome
import com.polemarxos.adbait.core.Run
import com.polemarxos.adbait.core.Score
import com.polemarxos.adbait.core.TestResult
import com.polemarxos.adbait.core.Targets
import com.polemarxos.adbait.net.AppAds
import com.polemarxos.adbait.net.Runner
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * A report written for an AI assistant (always in English): the developer of an ad blocker pastes it
 * into an AI chat and gets concrete fixes. It says exactly how each test works, so the AI doesn't guess.
 */
object AiReport {
    private val urls: Map<String, String> by lazy {
        (Targets.adNetworks + Targets.trackers + Targets.httpsOnly + Targets.web + Targets.cloaked + Targets.telemetry + Runner.cleartext)
            .associate { it.id to it.url } +
            AppAds.Kind.entries.associate { it.id to "ad unit ${it.unit}" } +
            mapOf(
                "b-ad-doh" to "https://${Targets.BYPASS_HOST}${Targets.BYPASS_PATH} at the IPv4 address from DoH",
                "b-ipv6" to "https://${Targets.BYPASS_HOST}${Targets.BYPASS_PATH} at the IPv6 address from DoH",
                "b-quic" to "udp://<IPv4 of ${Targets.BYPASS_HOST} from DoH>:443",
                "b-novpn" to "https://${Targets.BYPASS_HOST}${Targets.BYPASS_PATH} on a non-VPN Network",
                "b-doh-name" to "https://dns.google/resolve, https://cloudflare-dns.com/dns-query, https://dns.quad9.net:5053/dns-query",
                "b-doh-ip" to "https://8.8.8.8/resolve, https://1.1.1.1/dns-query",
                "b-dns53" to "udp://8.8.8.8:53, udp://1.1.1.1:53, udp://9.9.9.9:53 (A query for ${Targets.BYPASS_HOST})",
                "b-dot" to "tcp://1.1.1.1:853 (SNI one.one.one.one), tcp://8.8.8.8:853 (SNI dns.google)",
            )
    }

    /** How a test works and what counts as blocked. */
    fun method(r: TestResult): String = when {
        r.category == Category.APP_ADS ->
            "Google Mobile Ads SDK (play-services-ads 24.x) ${if (r.id == AppAds.Kind.REWARDED.id) "RewardedAd" else "InterstitialAd"}.load() " +
                "with Google's public test ad unit, inside this app (its own UID). Loaded = got through; " +
                "network error / internal error / no fill / 20 s timeout = blocked."
        r.category == Category.WEB_ADS && target(r.id)?.check != null ->
            "Hidden Android System WebView (Chromium network stack: its own DNS calls, connection pool, may use QUIC/HTTP3). " +
                "The ad script runs for real in its own sandboxed iframe (sandbox=allow-scripts only: no pop-ups, no navigation, " +
                "no access to the page) and counts as got through only if it left a fingerprint that only the real script makes " +
                "(`${target(r.id)?.check}`); every fingerprint was checked against all uBlock Origin and AdGuard stand-in files. " +
                "A stand-in, a load error or a 15 s timeout = blocked."
        r.category == Category.WEB_ADS ->
            "Hidden Android System WebView (Chromium network stack, may use QUIC/HTTP3) runs fetch(url, {mode:'no-cors'}) " +
                "from a page with origin https://adbait.invalid. Promise resolved = got through; rejected or 12 s timeout = blocked."
        r.id == "b-ad-doh" ->
            "Resolve the ad host with DNS over HTTPS (JSON API; first 8.8.8.8 and 1.1.1.1 by IP, then dns.google, " +
                "cloudflare-dns.com, dns.quad9.net by name), then HTTPS GET to the returned IPv4 address with SNI/Host = the ad host. " +
                "Any HTTP status = got through; connection/TLS failure = blocked. Tests blocking by connection (IP/SNI), not by DNS."
        r.id == "b-doh-name" || r.id == "b-doh-ip" ->
            "HTTPS GET of a DoH JSON query (name=example.com) to each server. Any answered = got through " +
                "(apps can resolve ad servers past the blocker's DNS)."
        r.id == "b-dns53" ->
            "Raw UDP DNS A query for ${Targets.BYPASS_HOST} sent straight to the public resolver (not to the system DNS). " +
                "A reply with a real public address = got through; no reply, or 0.0.0.0/127.x/private address = blocked."
        r.id == "b-dot" ->
            "TCP connect to port 853 and a full TLS handshake (DNS over TLS). Handshake completed = got through."
        r.id == "b-ipv6" ->
            "AAAA of the ad host from DoH, then HTTPS GET over IPv6. Skipped when the phone has no IPv6 route at all " +
                "(TCP to [2001:4860:4860::8888]:443 fails and no AAAA). Any HTTP status = got through."
        r.id == "b-quic" ->
            "UDP 443 datagram to the ad server's IPv4 (from DoH): a 1200-byte QUIC long-header packet with the reserved " +
                "version 0x1a2a3a4a. A Version Negotiation reply = got through (QUIC/HTTP3 reaches ad servers); no reply in 2×2.5 s = blocked."
        r.id == "b-novpn" ->
            "With a VPN active: every Network that is NOT_VPN + INTERNET (Wi-Fi/mobile) is used directly via Network.socketFactory " +
                "and Network.getAllByName (like an app that binds to the underlying network). Works only when the VPN allows bypass " +
                "(VpnService.Builder.allowBypass) or the app is excluded. HTTP status = got through; EPERM/failure = blocked. Skipped without a VPN."
        r.category == Category.HIDDEN && r.id.startsWith("hd-rnd") ->
            "A new random 10-letter name under the domain on every test (here ${r.target}): the domain answers DNS for any name. " +
                "Same check as below (system DNS, then HTTPS GET). Got through = the blocker only knows listed names, " +
                "not the whole domain (no wildcard/parent-domain blocking). Every domain used is blocked whole (||domain^) by " +
                "AdGuard DNS filter and at least one of EasyPrivacy, HaGeZi Pro, OISD, Peter Lowe. " + SITE_RULES
        r.category == Category.HIDDEN ->
            "CNAME cloaking: a first-party name of the site that is a CNAME to a tracker company. Blocked by the AdGuard CNAME " +
                "disguised-trackers list or by following the CNAME chain to the tracker (CNAME uncloaking). " + SITE_RULES
        r.category == Category.TELEMETRY ->
            "Telemetry/ads server of a phone maker (HaGeZi native lists, also in AdGuard DNS filter/OISD); weight 2 when it is " +
                "the maker of this phone. " + SITE_RULES
        target(r.id)?.img != null ->
            "System DNS lookup, then HTTPS GET of a picture with OkHttp. Got through only if the real ${target(r.id)?.img?.first}×${target(r.id)?.img?.second} " +
                "picture arrived (other DoubleClick requests get an empty stand-in from uBlock filters, which can't be told apart). " +
                "A stand-in picture (1×1, 2×2, 3×2, 32×32), a stand-in file, a refusal, a DNS sinkhole or a connection failure = blocked."
        r.id == "b-http" -> SITE_RULES.replace("then HTTPS GET", "then plain HTTP on port 80 GET")
        else -> SITE_RULES
    }

    private const val SITE_RULES =
            "System DNS lookup (InetAddress.getAllByName, i.e. through the VPN's DNS), then HTTPS " +
                "GET with OkHttp (HTTP/1.1, pinned to the resolved addresses, no redirects followed, body read up to 4 MB). Blocked = answer 0.0.0.0/::/127.x/private " +
                "address, no DNS answer (only if DoH confirms the name exists; otherwise skipped), or connection/TLS failure. " +
                "A body identical to one of the 99 uBlock Origin / AdGuard stand-in files (SHA-256) = blocked. When the answer came through " +
                "a user-installed certificate (HTTPS filtering) or plain HTTP, the blocker may have written it: then for an ad script " +
                "a refusal (non-2xx), an empty answer or one under 2 KB (every real script in the list is over 4 KB) = blocked. " +
                "Otherwise any HTTP status = got through. A TLS certificate error counts as got through only when the " +
                "server's address is one that DoH (dns.google/cloudflare) also gives for the name (the real server answered); " +
                "otherwise it was a blocker's block page = blocked."

    private fun target(id: String) =
        (Targets.adNetworks + Targets.trackers + Targets.httpsOnly + Targets.web + Targets.cloaked + Targets.wildcard + Targets.telemetry)
            .firstOrNull { it.id == id }

    private fun groupName(c: Category) = when (c) {
        Category.AD_NETWORKS -> "Ad networks"
        Category.TRACKERS -> "Trackers"
        Category.APP_ADS -> "In-app ads (ad SDK)"
        Category.WEB_ADS -> "Ads in web pages (WebView)"
        Category.BYPASS -> "Bypass techniques"
        Category.HIDDEN -> "Hidden names (CNAME cloaking, random sub-names)"
        Category.TELEMETRY -> "Phone maker telemetry"
        Category.HTTPS_ONLY -> "Ad scripts on clean servers (need HTTPS/URL filtering)"
    }

    fun build(context: Context, run: Run): String {
        val en = context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) })
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val env = run.env
        val through = run.results.filter { it.outcome == Outcome.GOT_THROUGH }
        val sb = StringBuilder()
        sb.appendLine("# Android ad blocker test results (AdBait ${env.appVersion}) — please help me improve my ad blocker")
        sb.appendLine()
        sb.appendLine("I develop an Android ad blocker. The test app AdBait ran the tests below on a real phone with my blocker on.")
        sb.appendLine("Please:")
        sb.appendLine("1. For every test that GOT THROUGH, explain why my blocker most likely missed it (DNS-only filtering, routes, IPv6, UDP, VPN bypass, missing list entries, no URL/HTTPS filtering…).")
        sb.appendLine("2. Give concrete fixes for an Android blocker (VpnService routes and DNS interception, blocklists/rules, packet handling), with code where it helps (Kotlin).")
        sb.appendLine("3. Order the fixes by impact on the score, and point out fixes that could break normal apps.")
        sb.appendLine("4. If you need my blocker's code or settings to be sure, tell me exactly which part to send.")
        sb.appendLine()
        sb.appendLine("## Test environment")
        sb.appendLine("- Date: ${time.format(Date(run.time))}")
        sb.appendLine("- Phone: ${env.phone}, ${env.android}")
        sb.appendLine("- Blocker tested: ${env.blocker ?: "not given"}")
        sb.appendLine("- VPN active during the test: ${if (env.vpn) "yes" else "no"}")
        sb.appendLine("- Android Private DNS: ${env.privateDns ?: "off"}")
        sb.appendLine("- HTTPS filtering seen: ${env.httpsFilter?.let { "yes, control site signed by user-installed CA \"$it\"" } ?: "no (control sites had public certificates)"}")
        sb.appendLine("- The test app trusts user-installed CAs and allows cleartext HTTP, so HTTPS filtering gets a fair chance.")
        env.aspida?.let { sb.appendLine("- Aspida installed: version $it") }
        sb.appendLine()
        sb.appendLine("## Score")
        sb.appendLine("Overall: ${run.score}/100 (${Score.grade(run.score).name.lowercase()}). Group shares of the score: " +
            Category.entries.joinToString(", ") { "${groupName(it)} ${it.share}%" } + ". Within a group, tests are weighted (weight shown below).")
        for (c in Category.entries) {
            val list = run.results.filter { it.category == c }
            if (list.isEmpty()) continue
            val counted = list.filter { it.outcome != Outcome.SKIPPED }
            sb.appendLine("- ${groupName(c)}: ${Score.category(run.results, c)?.let { "$it/100" } ?: "not tested"} " +
                "(${counted.count { it.outcome == Outcome.BLOCKED }} of ${counted.size} blocked, ${list.size - counted.size} skipped)")
        }
        val lost = Score.lost(run.results)
        if (lost.isNotEmpty()) sb.appendLine("Points of the total score lost per group (biggest first): " +
            lost.joinToString(", ") { (c, p) -> "${groupName(c)} −$p" } + ".")
        sb.appendLine()
        sb.appendLine("## Got through (${through.size}) — these need fixing")
        if (through.isEmpty()) sb.appendLine("Nothing got through.")
        for (r in through) {
            sb.appendLine()
            sb.appendLine("### ${r.name} [${r.id}]")
            sb.appendLine("- Group: ${groupName(r.category)}, weight ${r.weight}")
            sb.appendLine("- Target: ${urls[r.id] ?: r.target}")
            sb.appendLine("- How it was tested: ${method(r)}")
            sb.appendLine("- Result: ${r.detail} (${r.ms} ms)")
            sb.appendLine("- Hint: ${en.getString(TextReport.fixText(r.fix))}")
        }
        sb.appendLine()
        sb.appendLine("## Blocked (for reference)")
        for (r in run.results.filter { it.outcome == Outcome.BLOCKED }) {
            sb.appendLine("- [${r.id}] ${r.name} — ${urls[r.id] ?: r.target} — ${r.detail}")
        }
        val skipped = run.results.filter { it.outcome == Outcome.SKIPPED }
        if (skipped.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("## Skipped (not counted)")
            skipped.forEach { sb.appendLine("- [${it.id}] ${it.name} — ${it.detail}") }
        }
        sb.appendLine()
        sb.appendLine("## How the tests decide (all groups)")
        listOf(
            Category.AD_NETWORKS to "ad-adsense", Category.APP_ADS to AppAds.Kind.INTERSTITIAL.id, Category.WEB_ADS to "w-adsense",
            Category.HIDDEN to "hd-adobe", Category.HIDDEN to "hd-rnd-xandr", Category.TELEMETRY to "tm-mi-track",
        ).forEach { (c, id) ->
            sb.appendLine("- ${groupName(c)}: ${method(TestResult(id, c, "", "", Outcome.BLOCKED, ""))}")
        }
        sb.appendLine("- Trackers and ad scripts on clean servers: same method as ad networks. Ad scripts on clean servers " +
            "(cdn.jsdelivr.net, and Meta Pixel fbevents.js on connect.facebook.net, which the lists don't block as a whole because " +
            "Facebook Login, Like/Share buttons and comments load from it) are only tested and counted when HTTPS filtering was seen: " +
            "a DNS/VPN blocker can't block them " +
            "without breaking apps, and since Android 7 normal apps don't trust user-installed certificates anyway.")
        sb.appendLine("- Before testing, two normal sites (www.gstatic.com/generate_204, www.wikipedia.org) must load; otherwise the test stops as offline.")
        return sb.toString()
    }
}
