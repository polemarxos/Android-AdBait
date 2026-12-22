package com.polemarxos.adbait

import androidx.test.core.app.ApplicationProvider
import com.polemarxos.adbait.core.Category
import com.polemarxos.adbait.core.DnsWire
import com.polemarxos.adbait.core.Fix
import com.polemarxos.adbait.core.Outcome
import com.polemarxos.adbait.core.Quic
import com.polemarxos.adbait.core.Run
import com.polemarxos.adbait.core.Score
import com.polemarxos.adbait.core.TestResult
import com.polemarxos.adbait.core.Targets
import com.polemarxos.adbait.export.TextReport
import com.polemarxos.adbait.net.AppAds
import com.polemarxos.adbait.net.Doh
import com.polemarxos.adbait.net.Runner
import com.polemarxos.adbait.net.WebAds
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoreTests {
    private fun r(id: String, c: Category, o: Outcome, w: Int = 1) = TestResult(id, c, id, "host", o, "d", 1, w, Fix.ADD_LISTS)

    @Test fun dnsQueryAndAnswer() {
        val q = DnsWire.query(0x1234, "pagead2.googlesyndication.com")
        assertEquals(0x12, q[0].toInt()); assertEquals(0x34, q[1].toInt())
        // Build an answer: the question + one A record pointing back to the name (0xC00C).
        val ans = q.copyOf().also { it[2] = 0x81.toByte(); it[3] = 0x80.toByte(); it[7] = 1 } +
            byteArrayOf(0xC0.toByte(), 0x0C, 0, 1, 0, 1, 0, 0, 0, 60, 0, 4, 142.toByte(), 250.toByte(), 1, 2)
        val a = DnsWire.parse(ans)!!
        assertEquals(0x1234, a.id)
        assertEquals(0, a.rcode)
        assertEquals(listOf("142.250.1.2"), a.addresses)
        assertNull(DnsWire.parse(byteArrayOf(1, 2, 3)))
    }

    @Test fun sinkholeAndLocal() {
        assertTrue(DnsWire.isSinkhole("0.0.0.0")); assertTrue(DnsWire.isSinkhole("::")); assertTrue(DnsWire.isSinkhole("127.0.0.1"))
        assertFalse(DnsWire.isSinkhole("142.250.1.2"))
        assertTrue(DnsWire.isLocal("10.111.222.1")); assertTrue(DnsWire.isLocal("172.20.0.1")); assertTrue(DnsWire.isLocal("fd00::1"))
        assertFalse(DnsWire.isLocal("172.217.1.1")); assertFalse(DnsWire.isLocal("8.8.8.8"))
    }

    @Test fun quicProbe() {
        val p = Quic.probe(Random(1))
        assertEquals(1200, p.size)
        assertTrue(p[0].toInt() and 0x80 != 0)
        val vn = byteArrayOf(0x80.toByte(), 0, 0, 0, 0, 8, 1, 2, 3, 4, 5, 6, 7, 8)
        assertTrue(Quic.isVersionNegotiation(vn, vn.size))
        assertFalse(Quic.isVersionNegotiation(p, p.size))
    }

    @Test fun scoring() {
        val list = listOf(
            r("a", Category.AD_NETWORKS, Outcome.BLOCKED), r("b", Category.AD_NETWORKS, Outcome.GOT_THROUGH),
            r("c", Category.BYPASS, Outcome.BLOCKED, 3), r("d", Category.BYPASS, Outcome.GOT_THROUGH, 1),
            r("e", Category.BYPASS, Outcome.SKIPPED, 5),
        )
        assertEquals(50, Score.category(list, Category.AD_NETWORKS))
        assertEquals(75, Score.category(list, Category.BYPASS))
        assertNull(Score.category(list, Category.TRACKERS))
        // (50·25 + 75·25) / 50
        assertEquals(63, Score.total(list))
        assertEquals(100, Score.total(listOf(r("x", Category.WEB_ADS, Outcome.BLOCKED))))
        assertEquals(Score.Grade.EXCELLENT, Score.grade(90)); assertEquals(Score.Grade.POOR, Score.grade(49))
    }

    @Test fun runJsonRoundTrip() {
        val run = Demo.run
        val back = Run.fromJson(JSONObject(run.toJson().toString()))
        assertEquals(run, back)
    }

    @Test fun dohJson() {
        val a = Doh.parse("x", """{"Status":0,"Answer":[{"type":5,"data":"cname."},{"type":1,"data":"1.2.3.4"},{"type":28,"data":"2a00::1"}]}""")!!
        assertEquals(listOf("1.2.3.4", "2a00::1"), a.addresses)
        assertEquals(3, Doh.parse("x", """{"Status":3}""")!!.status)
        assertNull(Doh.parse("x", "not json"))
    }

    @Test fun adSdkVerdicts() {
        assertEquals(Outcome.BLOCKED, AppAds.verdict(2, "").first)
        assertEquals(Outcome.BLOCKED, AppAds.verdict(3, "").first)
        assertEquals(Outcome.SKIPPED, AppAds.verdict(1, "").first)
    }

    @Test fun certificateName() {
        assertEquals("Aspida CA", Runner.commonName("CN=Aspida CA,O=polemarxos"))
        assertEquals("A, B", Runner.commonName("O=x,CN=A\\, B"))
    }

    @Test fun targetsAreValid() {
        val all = Targets.adNetworks + Targets.trackers + Targets.httpsOnly + Targets.web + Targets.controls
        assertEquals("ids must be unique", all.size, all.map { it.id }.toSet().size)
        all.forEach { assertTrue(it.url, it.url.startsWith("https://")); assertTrue(it.host.contains('.')) }
        assertEquals(Runner.plannedIds().size, Runner.plannedIds().toSet().size)
    }


    @Test fun reportInBothLanguages() {
        for (lang in listOf("en", "el")) {
            val base = ApplicationProvider.getApplicationContext<android.content.Context>()
            val cfg = android.content.res.Configuration(base.resources.configuration).apply { setLocale(java.util.Locale(lang)) }
            val text = TextReport.build(base.createConfigurationContext(cfg), Demo.run)
            assertTrue(text.contains("${Demo.run.score}/100"))
            assertTrue(text.contains("✘ Taboola"))
            assertTrue(text.contains("→ "))
            assertNotNull(text)
            if (lang == "el") assertTrue(text.contains("ΒΑΘΜΟΣ")) else assertTrue(text.contains("SCORE"))
        }
    }

    @Test fun aiReport() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val text = com.polemarxos.adbait.export.AiReport.build(ctx, Demo.run)
        assertTrue(text.contains("## Got through (14)"))
        assertTrue(text.contains("CNAME cloaking") && text.contains("random 10-letter name") && text.contains("weight 2 when it is"))
        assertTrue(text.contains("k3x9q2m7ab.trackvoluum.com"))
        assertTrue(text.contains("https://cdn.taboola.com/"))
        assertTrue(text.contains("Version Negotiation"))
        assertTrue(text.contains("[b-ipv6]"))
        assertFalse(text.contains("Αναφορά"))
        // Every test has a method description and a target.
        Demo.run.results.forEach { assertTrue(it.id, com.polemarxos.adbait.export.AiReport.method(it).length > 40) }
    }

    /** targets.json must match the app's lists; when it doesn't, the test writes the new file and fails once. */
    @Test fun targetsJsonUpToDate() {
        val file = java.io.File(System.getProperty("outDir") ?: "..", "targets.json")
        val now = com.polemarxos.adbait.core.TargetsJson.build(BuildConfig.VERSION_NAME)
        val old = if (file.exists()) file.readText() else ""
        if (old != now) {
            file.writeText(now)
            org.junit.Assert.fail("targets.json was out of date and has been rewritten: commit it")
        }
    }

    private val gpt = Targets.adNetworks.first { it.id == "ad-gpt" }
    private val dclk = Targets.adNetworks.first { it.id == "ad-dclk" }
    private val root = Targets.adNetworks.first { it.id == "ad-taboola" }

    private fun standIns(): com.polemarxos.adbait.core.StandIns {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        return com.polemarxos.adbait.core.StandIns.parse(ctx.assets.open("standins.txt").bufferedReader().readText())
    }

    @Test fun standInFilesAreRecognised() {
        val s = standIns()
        val noopJs = "(function() {\n    'use strict';\n})();\n".toByteArray()
        // Whatever the transport, a byte-for-byte stand-in is never the real thing.
        val v = s.judge(gpt, 200, ByteArray(0), true, false, "1.2.3.4")
        assertEquals(Outcome.GOT_THROUGH, v.outcome) // empty body straight from the real server (no HTTPS filtering)
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val lines = ctx.assets.open("standins.txt").bufferedReader().readLines().filter { !it.startsWith("#") }
        assertTrue("about 99 stand-ins", lines.size in 80..200)
        assertTrue(lines.any { it.endsWith("ubo/googletagservices_gpt.js") })
        assertTrue(lines.any { it.endsWith("adguard/googletagservices-gpt.js") })
        assertNotNull(noopJs)
    }

    @Test fun blockerAnswersCountAsBlocked() {
        val s = com.polemarxos.adbait.core.StandIns(mapOf(com.polemarxos.adbait.core.StandIns.sha256("stand-in body".toByteArray()) to "ubo/x.js"))
        val big = ByteArray(200_000) { 'a'.code.toByte() }
        // A known stand-in file: blocked, through the blocker or not.
        assertEquals(Outcome.BLOCKED, s.judge(gpt, 200, "stand-in body".toByteArray(), true, false, "ip").outcome)
        // Through the blocker's certificate: refusal, empty or tiny script = blocked; the real big script = got through.
        assertEquals(Outcome.BLOCKED, s.judge(gpt, 403, ByteArray(0), true, true, "ip").outcome)
        assertEquals(Outcome.BLOCKED, s.judge(gpt, 200, ByteArray(0), true, true, "ip").outcome)
        assertEquals(Outcome.BLOCKED, s.judge(gpt, 200, "/* noop */".toByteArray(), true, true, "ip").outcome)
        assertEquals(Outcome.GOT_THROUGH, s.judge(gpt, 200, big, true, true, "ip").outcome)
        // Straight from the real server, a refusal is still the real server answering.
        assertEquals(Outcome.GOT_THROUGH, s.judge(gpt, 403, ByteArray(0), true, false, "ip").outcome)
        // Non-script addresses keep the old rule.
        assertEquals(Outcome.GOT_THROUGH, s.judge(root, 404, ByteArray(0), true, true, "ip").outcome)
    }

    @Test fun pictureMustBeTheRealOne() {
        val s = com.polemarxos.adbait.core.StandIns(emptyMap())
        fun ico(w: Int, h: Int) = ByteArray(22).also { it[2] = 1; it[4] = 1; it[6] = w.toByte(); it[7] = h.toByte() }
        fun gif(w: Int, h: Int) = "GIF89a".toByteArray() + byteArrayOf(w.toByte(), 0, h.toByte(), 0)
        fun png(w: Int, h: Int) = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10, 0, 0, 0, 13,
            'I'.code.toByte(), 'H'.code.toByte(), 'D'.code.toByte(), 'R'.code.toByte(), 0, 0, 0, w.toByte(), 0, 0, 0, h.toByte())
        assertEquals(16 to 16, com.polemarxos.adbait.core.StandIns.imageSize(ico(16, 16)))
        assertEquals(Outcome.GOT_THROUGH, s.judge(dclk, 200, ico(16, 16), true, false, "ip").outcome)
        for (b in listOf(gif(1, 1), png(2, 2), png(3, 2), png(32, 32), ico(32, 32), "".toByteArray(), "\n".toByteArray())) {
            assertEquals(Outcome.BLOCKED, s.judge(dclk, 200, b, true, false, "ip").outcome)
        }
        assertEquals(Outcome.BLOCKED, s.judge(dclk, 403, ByteArray(0), true, true, "ip").outcome)
    }

    @Test fun scriptTargetsCarryFingerprints() {
        val all = Targets.adNetworks + Targets.trackers + Targets.httpsOnly + Targets.web
        val scripts = all.filter { it.url.contains(Regex("""\.js($|\?)|/gtag/js""")) }
        // integrator.js answers with an error when loaded as a script (it needs a site's parameters), so it is fetched;
        // no list has a stand-in for it.
        scripts.filter { it.id != "ad-adservice" }.forEach { assertNotNull("${it.id} needs a fingerprint", it.check) }
        assertTrue(all.none { it.url.contains("ad_status.js") })
        assertEquals(16 to 16, all.first { it.id == "ad-dclk" }.img)
        val json = org.json.JSONObject(com.polemarxos.adbait.core.TargetsJson.build("x"))
        val web = json.getJSONObject("groups").getJSONArray("WEB_ADS")
        assertTrue((0 until web.length()).all { web.getJSONObject(it).has("check") || !web.getJSONObject(it).getString("url").endsWith(".js") })
    }

    /** Writes the WebView page (app/build/webads-test.html) so it can be tried in a real browser engine. */
    @Test fun webViewPage() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val html = WebAds.page(ctx, Targets.web, null)
        assertTrue(html.contains("runScript") && html.contains("sandbox"))
        Targets.web.forEach { assertTrue(it.id, html.contains(it.id)) }
        val out = java.io.File(System.getProperty("outDir") ?: "..", "app/build").apply { mkdirs() }
        java.io.File(out, "webads-test.html").writeText(html)
    }

    @Test fun pointsLostPerGroup() {
        val res = listOf(r("a1", Category.AD_NETWORKS, Outcome.GOT_THROUGH), r("a2", Category.AD_NETWORKS, Outcome.BLOCKED),
            r("b1", Category.BYPASS, Outcome.BLOCKED), r("h1", Category.HTTPS_ONLY, Outcome.GOT_THROUGH))
        val lost = Score.lost(res)
        // Groups tested: ad networks 20, bypass 20, https 5 = 45 shares. Ad networks lose 50·20/45, HTTPS 100·5/45.
        assertEquals(listOf(Category.AD_NETWORKS to 22, Category.HTTPS_ONLY to 11), lost)
        val sum = lost.sumOf { it.second }
        assertTrue(Math.abs(100 - Score.total(res) - sum) <= 1)
        assertTrue(Score.lost(listOf(r("x", Category.TRACKERS, Outcome.BLOCKED))).isEmpty())
    }

    @Test fun compareTwoRuns() {
        val env = com.polemarxos.adbait.core.Environment(blocker = "AdGuard VPN")
        val old = Run(1000, env, listOf(r("a", Category.AD_NETWORKS, Outcome.BLOCKED), r("b", Category.TRACKERS, Outcome.GOT_THROUGH),
            r("gone", Category.TRACKERS, Outcome.BLOCKED), r("same", Category.BYPASS, Outcome.SKIPPED)))
        val new = Run(2000, env.copy(blocker = "Aspida"), listOf(r("a", Category.AD_NETWORKS, Outcome.GOT_THROUGH),
            r("b", Category.TRACKERS, Outcome.BLOCKED), r("same", Category.BYPASS, Outcome.SKIPPED), r("added", Category.WEB_ADS, Outcome.BLOCKED)))
        val c = com.polemarxos.adbait.core.Compare(new, old) // order of the arguments doesn't matter
        assertEquals(1000L, c.old.time)
        assertEquals(listOf("a", "b", "gone", "added"), c.changes.map { it.id })
        val gone = c.changes.first { it.id == "gone" }
        assertEquals(Outcome.BLOCKED, gone.before); assertNull(gone.after)
        assertEquals(new.score - old.score, c.scoreChange)
        val text = com.polemarxos.adbait.export.CompareReport.build(ApplicationProvider.getApplicationContext(), c)
        assertTrue(text.contains("AdGuard VPN") && text.contains("Aspida") && text.contains("✔ → ✘"))
    }

    @Test fun blockerName() {
        val b = com.polemarxos.adbait.data.Blockers
        assertEquals("AdGuard", b.fromCertificate("AdGuard Personal CA 1A2B"))
        assertEquals("Aspida", b.fromCertificate("Aspida HTTPS filter"))
        assertNull(b.fromCertificate("ISRG Root X1"))
        assertEquals("AdGuard VPN", b.resolve("AdGuard VPN", "AdGuard Personal CA"))
        assertEquals("AdGuard", b.resolve("", "AdGuard Personal CA"))
        assertNull(b.resolve(b.NONE, "AdGuard Personal CA"))
        assertNull(b.resolve("", null))
        val env = com.polemarxos.adbait.core.Environment(aspida = "1.6.5", blocker = "AdGuard VPN")
        assertEquals(env, com.polemarxos.adbait.core.Environment.fromJson(env.toJson()))
        assertNull(com.polemarxos.adbait.core.Environment.fromJson(JSONObject("{\"aspida\":\"1.6.5\"}")).blocker)
    }

    @Test fun everyKnownBlockerIsVisible() {
        // Android 11+ hides other apps unless the manifest names them in <queries>.
        val manifest = java.io.File("src/main/AndroidManifest.xml").takeIf { it.exists() }
            ?: java.io.File("app/src/main/AndroidManifest.xml")
        val text = manifest.readText()
        for (p in com.polemarxos.adbait.data.Blockers.packages) assertTrue(p, text.contains("android:name=\"$p\""))
    }

    @Test fun newGroups() {
        assertEquals(100, Category.entries.sumOf { it.share })
        val all = Targets.adNetworks + Targets.trackers + Targets.web + Targets.httpsOnly + Targets.cloaked + Targets.wildcard + Targets.telemetry
        assertEquals("ids are unique", all.size, all.map { it.id }.toSet().size)
        assertEquals(50, Targets.adNetworks.size)
        assertEquals(13, Targets.cloaked.size + Targets.wildcard.size)
        assertEquals(18, Targets.telemetry.size)
        // A new random name each time, never the "*".
        val a = Runner.withRandomName(Targets.wildcard[0]); val b = Runner.withRandomName(Targets.wildcard[0])
        assertFalse(a.url.contains("*")); assertTrue(a.host != b.host); assertTrue(a.host.endsWith(".safeframe.googlesyndication.com"))
        assertTrue(Regex("^[a-z0-9]{10}$").matches(a.host.substringBefore('.')))
        // The phone's own maker counts double.
        val mi = Targets.telemetry.first { it.id == "tm-mi-track" }
        assertEquals(2, Runner.telemetryWeight(mi, "xiaomi")); assertEquals(2, Runner.telemetryWeight(mi, "redmi"))
        assertEquals(1, Runner.telemetryWeight(mi, "samsung"))
        // HTTPS-only tests only with HTTPS filtering.
        assertFalse(Runner.plannedIds(false).any { it.startsWith("h-") })
        assertEquals(4, Runner.plannedIds(true).count { it.startsWith("h-") })
        assertTrue(com.polemarxos.adbait.net.Probes.sameNet("34.120.23.240", "34.120.88.80"))
        assertFalse(com.polemarxos.adbait.net.Probes.sameNet("34.120.23.240", "45.90.28.1"))
    }
}
