package com.polemarxos.doloma.net

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.polemarxos.doloma.core.Category
import com.polemarxos.doloma.core.Fix
import com.polemarxos.doloma.core.Outcome
import com.polemarxos.doloma.core.Target
import com.polemarxos.doloma.core.TestResult
import com.polemarxos.doloma.core.Targets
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
    const val BASE = "https://doloma.invalid/"

    /** Texts for the visible ad wall. */
    data class Labels(
        val loading: String,
        val gotThrough: String,
        val blocked: String,
        val sponsored: String,
        val dontTrust: String,
        val dark: Boolean,
    )

    fun page(targets: List<Target>, labels: Labels?): String {
        val list = JSONArray().apply {
            targets.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("url", it.url).put("host", it.host)) }
        }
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
        val texts = if (l == null) "{}" else JSONObject()
            .put("loading", l.loading).put("through", l.gotThrough).put("blocked", l.blocked)
            .put("sponsored", l.sponsored).put("trust", l.dontTrust).toString()
        return """
            <!DOCTYPE html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
            <style>$css</style></head><body><div class="grid" id="g"></div><script>
            const T=$list, L=$texts, visual=${l != null};
            function esc(s){return String(s).replace(/[&<>"]/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c]))}
            function show(t,state){ if(!visual) return; const e=document.getElementById('s_'+t.id);
              if(state==='loaded'){ e.className='slot loaded'; e.innerHTML='<span class="tag">'+esc(L.sponsored)+'</span><b>'+esc(t.name)+'</b>'+esc(L.through)+'<div class="warn">⚠ '+esc(L.trust)+'</div>'; }
              else if(state==='blocked'){ e.className='slot blocked'; e.innerHTML='<b>✓ '+esc(t.name)+'</b>'+esc(L.blocked)+'<div class="host">'+esc(t.host)+'</div>'; } }
            T.forEach(t=>{
              if(visual){ const d=document.createElement('div'); d.className='slot'; d.id='s_'+t.id;
                d.innerHTML='<b>'+esc(t.name)+'</b>'+esc(L.loading)+'<div class="host">'+esc(t.host)+'</div>'; document.getElementById('g').appendChild(d); }
              const s=Date.now(), c=new AbortController(), timer=setTimeout(()=>c.abort(),12000);
              fetch(t.url+(t.url.indexOf('?')<0?'?':'&')+'_='+s,{mode:'no-cors',cache:'no-store',credentials:'omit',signal:c.signal})
                .then(()=>{clearTimeout(timer);show(t,'loaded');try{Doloma.report(t.id,1,Date.now()-s,'')}catch(e){}})
                .catch(e=>{clearTimeout(timer);show(t,'blocked');try{Doloma.report(t.id,0,Date.now()-s,String(e&&e.name||'error'))}catch(x){}});
            });
            </script></body></html>
        """.trimIndent()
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
        if (bridge != null) view.addJavascriptInterface(bridge, "Doloma")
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
                v.loadDataWithBaseURL(BASE, page(targets, null), "text/html", "utf-8", null)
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
                    r.first -> "loaded in WebView"
                    r.second == "AbortError" -> "timeout"
                    else -> "blocked in WebView"
                },
                bridge.ms[t.id] ?: 0, 1, Fix.WEBVIEW)
        }
    }
}
