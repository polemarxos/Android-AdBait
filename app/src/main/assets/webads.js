// AdBait: ads in a web page (WebView). Same rules as the browser test page:
// - known ad scripts run for real, each alone in a sandboxed frame (no pop-ups, no navigation, no access to
//   this page), and count as "got through" only when they leave a fingerprint that only the real script makes
//   (a blocker's harmless stand-in never does);
// - pictures count only when they are the real picture (exact size);
// - anything else is fetched without being run.
// Set by the app before this file: T (targets), L (texts or null), visual (bool).
(function () {
  "use strict";
  var STUB = {
    fb: "window.fbq=function(){fbq.callMethod?fbq.callMethod.apply(fbq,arguments):fbq.queue.push(arguments)};fbq.push=fbq;fbq.loaded=true;fbq.version='2.0';fbq.queue=[];window._fbq=fbq;",
    tt: "window.TiktokAnalyticsObject='ttq';var ttq=window.ttq=[];ttq.methods=['page','track'];ttq.setAndDefer=function(t,e){t[e]=function(){t.push([e].concat([].slice.call(arguments)))}};ttq.methods.forEach(function(m){ttq.setAndDefer(ttq,m)});ttq._i={};ttq._t={};ttq._o={};"
  };
  // In the closed frame cookies and storage throw and some real scripts stop early: in-memory stand-ins.
  var PRELUDE = "(function(){var c='';try{Object.defineProperty(document,'cookie',{get:function(){return c},set:function(v){c=(c?c+'; ':'')+String(v).split(';')[0]},configurable:true})}catch(e){}" +
    "function mem(){var d={};return{getItem:function(k){return k in d?d[k]:null},setItem:function(k,v){d[k]=String(v)},removeItem:function(k){delete d[k]},clear:function(){d={}},key:function(i){return Object.keys(d)[i]||null},get length(){return Object.keys(d).length}}}" +
    "['localStorage','sessionStorage'].forEach(function(n){try{Object.defineProperty(window,n,{value:mem(),configurable:true})}catch(e){}})})();";

  function esc(s) { return String(s).replace(/[&<>"]/g, function (c) { return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]; }); }
  function show(t, state) {
    if (!visual) return;
    var e = document.getElementById("s_" + t.id);
    if (state === "loaded") {
      e.className = "slot loaded";
      e.innerHTML = '<span class="tag">' + esc(L.sponsored) + "</span><b>" + esc(t.name) + "</b>" + esc(L.through) + '<div class="warn">⚠ ' + esc(L.trust) + "</div>";
    } else {
      e.className = "slot blocked";
      e.innerHTML = "<b>✓ " + esc(t.name) + "</b>" + esc(L.blocked) + '<div class="host">' + esc(t.host) + "</div>";
    }
  }
  function report(t, loaded, ms, detail) {
    show(t, loaded ? "loaded" : "blocked");
    try { AdBait.report(t.id, loaded ? 1 : 0, ms, detail); } catch (e) {}
  }
  function bust(u) { return u + (u.indexOf("?") < 0 ? "?" : "&") + "_=" + Date.now(); }

  function runScript(t, done) {
    var key = Math.random().toString(36).slice(2), start = Date.now(), f = document.createElement("iframe"), finished = false;
    f.setAttribute("sandbox", "allow-scripts");
    f.style.cssText = "position:absolute;left:-9999px;width:300px;height:250px;border:0";
    function finish(r) { if (finished) return; finished = true; clearTimeout(tm); removeEventListener("message", on); f.remove(); done(r, Date.now() - start); }
    function on(e) { if (e.source === f.contentWindow && e.data && e.data.k === key) finish(e.data.r); }
    var tm = setTimeout(function () { finish("timeout"); }, 15000);
    addEventListener("message", on);
    var js = PRELUDE + (t.setup ? STUB[t.setup] || "" : "") +
      "(function(){var s=document.createElement('script');s.src=" + JSON.stringify(t.url) + ";" +
      "s.onerror=function(){parent.postMessage({k:" + JSON.stringify(key) + ",r:'error'},'*')};" +
      "s.onload=function(){setTimeout(function(){var ok=false;try{ok=!!(" + t.check + ")}catch(e){}parent.postMessage({k:" + JSON.stringify(key) + ",r:ok?'real':'replaced'},'*')},2500)};" +
      "document.head.appendChild(s)})();";
    f.srcdoc = "<!doctype html><html><head><script>" + js.replace(/<\/script/gi, "<\\/script") + "<\/script></head><body></body></html>";
    document.body.appendChild(f);
  }
  function runImage(t, done) {
    var start = Date.now(), im = new Image(), finished = false;
    function finish(r) { if (finished) return; finished = true; clearTimeout(tm); im.onload = im.onerror = null; done(r, Date.now() - start); }
    var tm = setTimeout(function () { finish("timeout"); }, 10000);
    im.referrerPolicy = "no-referrer";
    im.onload = function () { finish(im.naturalWidth === t.img[0] && im.naturalHeight === t.img[1] ? "real" : "replaced"); };
    im.onerror = function () { finish("error"); };
    im.src = bust(t.url);
  }
  function runFetch(t, done) {
    var start = Date.now(), c = new AbortController(), tm = setTimeout(function () { c.abort(); }, 12000);
    fetch(bust(t.url), { mode: "no-cors", cache: "no-store", credentials: "omit", signal: c.signal })
      .then(function () { clearTimeout(tm); done("loaded", Date.now() - start); })
      .catch(function (e) { clearTimeout(tm); done(e && e.name === "AbortError" ? "timeout" : "error", Date.now() - start); });
  }
  var DETAIL = { real: "ran (real script)", replaced: "replaced by a stand-in", error: "blocked in WebView", timeout: "timeout", loaded: "loaded in WebView" };

  T.forEach(function (t) {
    if (visual) {
      var d = document.createElement("div");
      d.className = "slot"; d.id = "s_" + t.id;
      d.innerHTML = "<b>" + esc(t.name) + "</b>" + esc(L.loading) + '<div class="host">' + esc(t.host) + "</div>";
      document.getElementById("g").appendChild(d);
    }
    var run = t.img ? runImage : t.check ? runScript : runFetch;
    run(t, function (r, ms) {
      var through = r === "real" || r === "loaded";
      var detail = t.img && r === "real" ? "loaded (real " + t.img[0] + "×" + t.img[1] + " picture)" : DETAIL[r] || r;
      report(t, through, ms, detail);
    });
  });
})();
