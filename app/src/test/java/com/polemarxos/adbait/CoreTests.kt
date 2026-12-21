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

    @Test fun webPageListsEveryAd() {
        val html = WebAds.page(Targets.web, null)
        Targets.web.forEach { assertTrue(it.url, html.contains(it.url) || html.contains(it.url.replace("/", "\\/"))) }
        assertFalse(html.contains("<script src"))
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
        assertTrue(text.contains("## Got through (10)"))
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
}
