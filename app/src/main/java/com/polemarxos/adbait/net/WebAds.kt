package com.polemarxos.adbait.net

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.polemarxos.adbait.core.Category
import com.polemarxos.adbait.core.Fix
import com.polemarxos.adbait.core.Outcome
import com.polemarxos.adbait.core.Target
import com.polemarxos.adbait.core.TestResult
import com.polemarxos.adbait.core.Targets
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Ads in web pages, loaded by the WebView (Chromium's own network stack, which may also use QUIC).
 * The page only fetches the ad files, it never runs them: fetch() with mode "no-cors".
 */
object WebAds {
    const val BASE = "https://adbait.invalid/"

    /** Texts for the visible ad wall. */
    data class Labels(
        val loading: String,
        val gotThrough: String,
        val blocked: String,
        val sponsored: String,
        val dontTrust: String,
        val dark: Boolean,
    )

    /** Targets as the page script (assets/webads.js) reads them. */
    fun targetsJson(targets: List<Target>): String = JSONArray().apply {
        targets.forEach { t ->
            val o = JSONObject().put("id", t.id).put("name", t.name).put("url", t.url).put("host", t.host)
            t.check?.let { o.put("check", it) }
            t.setup?.let { o.put("setup", it) }
            t.img?.let { o.put("img", JSONArray().put(it.first).put(it.second)) }
            put(o)
        }
    }.toString()

    fun page(context: Context, targets: List<Target>, labels: Labels?): String =
        page(targets, labels, context.assets.open("webads.js").bufferedReader().readText())

    fun page(targets: List<Target>, labels: Labels?, script: String): String {
        val l = labels
        val css = if (l == null) "" else """
            body{margin:0;padding:8px;font-family:sans-serif;background:${if (l.dark) "#16131C" else "#FFF8F5"};color:${if (l.dark) "#EEE" else "#222"}}
            .grid{display:grid;grid-template-columns:1fr 1fr;gap:8px}
            .slot{border-radius:12px;padding:10px;min-height:96px;box-sizing:border-box;font-size:13px;border:2px dashed #888}
            .slot b{display:block;margin-bottom:4px}
            .host{opacity:.7;font-size:11px;word-break:break-all}
            .loaded{border:3px solid #E5383B;background:linear-gradient(135deg,#FFB020,#E5383B);color:#fff;animation:blink 1s infinite alternate}
            .loaded .tag{display:inline-block;background:#fff;color:#E5383B;font-weight:bold;font-size:10px;padding:1px 6px;border-radius:6px}
            .loaded .warn{font-size:11px;margin-top:6px;font-weight:bold}
            .blocked{border:2px solid #2E9D5B;color:#2E9D5B}
            @keyframes blink{from{filter:brightness(1)}to{filter:brightness(1.25)}}
        """.trimIndent()
        val texts = if (l == null) "null" else JSONObject()
            .put("loading", l.loading).put("through", l.gotThrough).put("blocked", l.blocked)
            .put("sponsored", l.sponsored).put("trust", l.dontTrust).toString()
        val vars = "var T=" + targetsJson(targets) + ",L=" + texts + ",visual=" + (l != null) + ";"
        return "<!DOCTYPE html><html><head><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">" +
            "<style>" + css + "</style></head><body><div class=\"grid\" id=\"g\"></div>" +
            "<script>" + vars.replace("</", "<\\/") + "</script><script>" + script.replace("</script", "<\\/script") + "</script></body></html>"
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun setUp(view: WebView, bridge: Bridge?) {
        view.settings.javaScriptEnabled = true
        view.settings.cacheMode = WebSettings.LOAD_NO_CACHE
        view.settings.domStorageEnabled = false
        view.settings.setSupportMultipleWindows(true)
        view.settings.javaScriptCanOpenWindowsAutomatically = false
        // Ads never open anything: no links, no pop-ups, no new windows.
        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = true
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(v: WebView?, dialog: Boolean, user: Boolean, msg: android.os.Message?) = false
        }
        if (bridge != null) view.addJavascriptInterface(bridge, "AdBait")
    }

    class Bridge(private val expected: Int) {
        val results = ConcurrentHashMap<String, Pair<Boolean, String>>()
        val ms = ConcurrentHashMap<String, Long>()
        val done = CompletableDeferred<Unit>()

        @JavascriptInterface
        fun report(id: String, loaded: Int, time: Long, error: String) {
            results[id] = (loaded == 1) to error
            ms[id] = time
            if (results.size >= expected) done.complete(Unit)
        }
    }

    /** Runs the web ads in a hidden WebView and returns one result per ad. */
    suspend fun probe(context: Context, targets: List<Target> = Targets.web): List<TestResult> {
        val bridge = Bridge(targets.size)
        val view = withContext(Dispatchers.Main) {
            WebView(context.applicationContext).also { v ->
                setUp(v, bridge)
                v.loadDataWithBaseURL(BASE, page(context, targets, null), "text/html", "utf-8", null)
            }
        }
        withTimeoutOrNull(20_000) { bridge.done.await() }
        withContext(Dispatchers.Main) { runCatching { view.stopLoading(); view.destroy() } }
        return targets.map { t ->
            val r = bridge.results[t.id]
            TestResult(t.id, Category.WEB_ADS, t.name, t.host,
                when {
                    r == null -> Outcome.BLOCKED
                    r.first -> Outcome.GOT_THROUGH
                    else -> Outcome.BLOCKED
                },
                when {
                    r == null -> "no answer"
                    else -> r.second.ifBlank { if (r.first) "loaded in WebView" else "blocked in WebView" }
                },
                bridge.ms[t.id] ?: 0, 1, Fix.WEBVIEW)
        }
    }
}
