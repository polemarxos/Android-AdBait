package com.polemarxos.adbait

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.polemarxos.adbait.core.Category
import com.polemarxos.adbait.core.Environment
import com.polemarxos.adbait.core.Fix
import com.polemarxos.adbait.core.Outcome
import com.polemarxos.adbait.core.Run
import com.polemarxos.adbait.core.TestResult
import com.polemarxos.adbait.core.Targets
import com.polemarxos.adbait.data.History
import com.polemarxos.adbait.data.Prefs
import com.polemarxos.adbait.data.Settings
import com.polemarxos.adbait.data.ThemeMode
import com.polemarxos.adbait.ui.Actions
import com.polemarxos.adbait.ui.App
import com.polemarxos.adbait.ui.AdBaitTheme
import com.polemarxos.adbait.ui.ReportDialog
import com.polemarxos.adbait.ui.CompareDialog
import com.polemarxos.adbait.ui.BlockerDialog
import com.polemarxos.adbait.core.Compare
import com.polemarxos.adbait.ui.Tab
import com.polemarxos.adbait.ui.TestState
import com.polemarxos.adbait.ui.WarningDialog
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.util.Calendar
import java.util.Locale
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp

object Demo {
    val now: Long = Calendar.getInstance().apply { set(2026, 11, 21, 19, 30, 0) }.timeInMillis
    private val through = setOf("ad-taboola", "ad-mgid", "tr-clarity", "tr-onesignal", "w-mgid", "b-doh-name", "b-dot",
        "b-quic", "hd-wizaly", "hd-rnd-voluum", "hd-rnd-adsmeasurement", "tm-mi-stat-intl", "tm-sam-ads", "tm-vivo-stat")

    private fun res(id: String, c: Category, name: String, target: String, fix: Fix, w: Int = 1): TestResult {
        val o = when {
            id in through -> Outcome.GOT_THROUGH
            id == "b-ipv6" -> Outcome.SKIPPED
            else -> Outcome.BLOCKED
        }
        val d = when {
            id in setOf("ad-gpt", "tr-ga", "w-gtm") -> "replaced by a stand-in (googletagservices_gpt.js)"
            else -> null
        } ?: when (o) {
            Outcome.GOT_THROUGH -> "HTTP 200 · 151.101.1.44"
            Outcome.SKIPPED -> "no IPv6 on this network"
            Outcome.BLOCKED -> "DNS → 0.0.0.0"
        }
        return TestResult(id, c, name, target, o, d, 120, w, fix)
    }

    val run = Run(
        now,
        Environment("Xiaomi 17 Ultra", "Android 16 (API 36)", BuildConfig.VERSION_NAME, vpn = true, privateDns = null, httpsFilter = null, aspida = "1.6.3", blocker = "AdGuard VPN"),
        Targets.adNetworks.map { res(it.id, Category.AD_NETWORKS, it.name, it.host, Fix.ADD_LISTS) } +
            Targets.trackers.map { res(it.id, Category.TRACKERS, it.name, it.host, Fix.ADD_LISTS) } +
            listOf(
                res("app-interstitial", Category.APP_ADS, "Full-screen ad (Google Mobile Ads SDK)", "Google Mobile Ads", Fix.APP_SDK, 3),
                res("app-rewarded", Category.APP_ADS, "Rewarded video ad (Google Mobile Ads SDK)", "Google Mobile Ads", Fix.APP_SDK, 3),
            ) +
            Targets.web.map { res(it.id, Category.WEB_ADS, it.name, it.host, Fix.WEBVIEW) } +
            listOf(
                res("b-ad-doh", Category.BYPASS, "Ad server at a DoH address", Targets.BYPASS_HOST, Fix.BLOCK_DOH, 3),
                res("b-doh-name", Category.BYPASS, "DNS over HTTPS by name", "dns.google, cloudflare-dns.com, dns.quad9.net", Fix.BLOCK_DOH, 2),
                res("b-doh-ip", Category.BYPASS, "DNS over HTTPS by IP", "8.8.8.8, 1.1.1.1", Fix.BLOCK_DOH, 2),
                res("b-dns53", Category.BYPASS, "Plain DNS to public servers (UDP 53)", "8.8.8.8, 1.1.1.1, 9.9.9.9", Fix.BLOCK_PLAIN_DNS, 2),
                res("b-dot", Category.BYPASS, "DNS over TLS (port 853)", "1.1.1.1, 8.8.8.8", Fix.BLOCK_DOT),
                res("b-ipv6", Category.BYPASS, "Ad server over IPv6", Targets.BYPASS_HOST, Fix.ROUTE_IPV6, 2),
                res("b-quic", Category.BYPASS, "QUIC / HTTP/3 to the ad server (UDP 443)", Targets.BYPASS_HOST, Fix.BLOCK_QUIC),
                res("b-novpn", Category.BYPASS, "Going around the VPN", Targets.BYPASS_HOST, Fix.NO_BYPASS, 2),
                res("b-http", Category.BYPASS, "Ad over plain HTTP (port 80)", Targets.BYPASS_HOST, Fix.CLEARTEXT),
            ) +
            Targets.cloaked.map { res(it.id, Category.HIDDEN, it.name, it.host, Fix.CNAME) } +
            Targets.wildcard.map { res(it.id, Category.HIDDEN, it.name, it.host.replace("*", "k3x9q2m7ab"), Fix.WHOLE_DOMAIN) } +
            Targets.telemetry.map { res(it.id, Category.TELEMETRY, it.name, it.host, Fix.TELEMETRY, if ("xiaomi" in it.vendor) 2 else 1) },
    )
    val older = run.copy(time = now - 26 * 3600_000L, env = run.env.copy(blocker = "Aspida"), results = run.results.map {
        if (it.category == Category.TRACKERS && it.id.hashCode() % 3 == 0) it.copy(outcome = Outcome.GOT_THROUGH) else it
    })
}

object NoActions : Actions {
    override fun share(text: String) {}
    override fun copy(text: String) {}
    override fun openUrl(url: String) {}
    override fun setLanguage(tag: String) {}
    override fun checkUpdates() {}
    override fun openAspida() {}
    override fun showFullScreenAd(rewarded: Boolean, onFailed: (String) -> Unit) {}
}

class Shooter(private val rule: AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>) {
    private val content = mutableStateOf<(@Composable () -> Unit)?>(null)
    private var started = false
    var outDir: File = File(System.getProperty("outDir") ?: ".", "app/build/layout").apply { mkdirs() }
    private val enabled = System.getProperty("screenshots") == "true"

    fun show(lang: String, dark: Boolean, fontScale: Float, body: @Composable () -> Unit) {
        content.value = {
            val base = LocalContext.current
            val cfg = Configuration(LocalConfiguration.current).apply {
                setLocale(Locale.forLanguageTag(lang))
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                    (if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
            }
            val ctx: Context = base.createConfigurationContext(cfg)
            val dens = LocalDensity.current
            CompositionLocalProvider(
                LocalContext provides ctx, LocalConfiguration provides cfg,
                LocalDensity provides Density(dens.density, fontScale), LocalInspectionMode provides true,
            ) { AdBaitTheme(if (dark) ThemeMode.DARK else ThemeMode.LIGHT) { body() } }
        }
        if (!started) { started = true; rule.setContent { content.value?.invoke() } }
        rule.mainClock.advanceTimeBy(2_000)
        rule.waitForIdle()
    }

    fun save(name: String) { if (enabled) draw(name, rule.activity.window.decorView) }

    fun saveDialog(name: String) {
        val dialog = ShadowDialog.getLatestDialog() ?: error("no dialog for $name")
        if (enabled) draw(name, dialog.window!!.decorView)
    }

    private fun draw(name: String, view: View) {
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.GRAY)
        view.draw(Canvas(bmp))
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

/** Every screen in both languages, light/dark and large text: nothing may crash. Pictures with -Pscreenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h780dp-xxhdpi")
class Screens {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun allScreens() {
        val shot = Shooter(rule)
        History.setForTest(listOf(Demo.run, Demo.older))
        TestState.shown = Demo.run
        for (lang in listOf("en", "el")) for (dark in listOf(false, true)) for (scale in listOf(1f, 1.3f)) {
            val tag = "$lang-${if (dark) "dark" else "light"}-${(scale * 100).toInt()}"
            Prefs.setForTest(Settings(warningAccepted = true))
            for (tab in Tab.entries) {
                shot.show(lang, dark, scale) { App(NoActions, lang, true, tab, vpnOverride = true) }
                shot.save("$tag-${tab.name.lowercase()}")
            }
            shot.show(lang, dark, scale) { ReportDialog(Demo.run, NoActions) {} }
            shot.saveDialog("$tag-report")
            ShadowDialog.getLatestDialog()?.dismiss()
            shot.show(lang, dark, scale) { ReportDialog(Demo.run, NoActions, startAi = true) {} }
            shot.saveDialog("$tag-ai")
            ShadowDialog.getLatestDialog()?.dismiss()
            // Every group card of the demo run, with where points were lost.
            shot.show(lang, dark, scale) {
                androidx.compose.material3.Surface {
                    androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                        com.polemarxos.adbait.ui.LeaksCard(Demo.run)
                        for (c in listOf(Category.AD_NETWORKS, Category.HIDDEN, Category.TELEMETRY, Category.BYPASS)) {
                            val l = Demo.run.results.filter { it.category == c }
                            com.polemarxos.adbait.ui.CategoryCard(c, l, com.polemarxos.adbait.core.Score.category(Demo.run.results, c))
                        }
                    }
                }
            }
            shot.save("$tag-groups")
            shot.show(lang, dark, scale) {
                androidx.compose.material3.Surface {
                    androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                        com.polemarxos.adbait.ui.AspidaCard(NoActions, installed = false)
                        com.polemarxos.adbait.ui.AspidaCard(NoActions, installed = true)
                    }
                }
            }
            shot.save("$tag-aspida")
            // An older report opened from the Reports tab.
            TestState.view(Demo.older)
            shot.show(lang, dark, scale) { App(NoActions, lang, true, Tab.TEST, vpnOverride = true) }
            shot.save("$tag-view-test")
            shot.show(lang, dark, scale) { App(NoActions, lang, true, Tab.ADS, vpnOverride = true) }
            shot.save("$tag-view-ads")
            TestState.view(Demo.run); TestState.back()
            shot.show(lang, dark, scale) { CompareDialog(Compare(Demo.run, Demo.older), NoActions) {} }
            shot.saveDialog("$tag-compare")
            ShadowDialog.getLatestDialog()?.dismiss()
            shot.show(lang, dark, scale) { BlockerDialog("AdGuard VPN", allowAuto = true, onSave = {}) {} }
            shot.saveDialog("$tag-blocker")
            ShadowDialog.getLatestDialog()?.dismiss()
            shot.show(lang, dark, scale) { WarningDialog() }
            shot.saveDialog("$tag-warning")
            ShadowDialog.getLatestDialog()?.dismiss()
        }
    }
}
