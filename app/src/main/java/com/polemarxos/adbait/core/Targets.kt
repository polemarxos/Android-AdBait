package com.polemarxos.adbait.core

/**
 * One address the test tries to reach.
 * [check]: for ad scripts, a JavaScript expression that is true only after the REAL script ran: every one was
 * checked against all stand-in (redirect) files of uBlock Origin and AdGuard, none of which makes it true.
 * [setup]: set-up code a site runs before the script ("fb" Meta Pixel, "tt" TikTok).
 * [img]: the target is a picture with this exact size (stand-in pictures are 1×1, 2×2, 3×2 or 32×32).
 */
data class Target(
    val id: String,
    val name: String,
    val url: String,
    val check: String? = null,
    val setup: String? = null,
    val img: Pair<Int, Int>? = null,
) {
    val host: String get() = url.substringAfter("://").substringBefore('/').substringBefore(':')
}

/** Everything the test asks for. Ad and tracker servers that ad blocker lists normally cover. */
object Targets {
    /** Must always work, otherwise there is no internet and the results would mean nothing. */
    val controls = listOf(
        Target("c-gstatic", "Google connectivity check", "https://www.gstatic.com/generate_204"),
        Target("c-wikipedia", "Wikipedia", "https://www.wikipedia.org/"),
    )

    val adNetworks = listOf(
        Target("ad-adsense", "Google AdSense", "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js", check = """typeof goog_pvsid==='number'&&typeof google_srt==='number'"""),
        Target("ad-gpt", "Google Ad Manager (GPT)", "https://securepubads.g.doubleclick.net/tag/js/gpt.js", check = """typeof googletag==='object'&&typeof googletag.getEventLog==='function'"""),
        // A picture: blockers answer every other DoubleClick request with an empty file, which can't be told apart.
        Target("ad-dclk", "DoubleClick", "https://googleads.g.doubleclick.net/favicon.ico", img = 16 to 16),
        Target("ad-gts", "Google Tag Services", "https://www.googletagservices.com/tag/js/gpt.js", check = """typeof googletag==='object'&&typeof googletag.getEventLog==='function'"""),
        Target("ad-adservice", "Google Ad Service", "https://adservice.google.com/adsid/integrator.js"),
        Target("ad-gas", "Google Ads conversion", "https://www.googleadservices.com/pagead/conversion.js", check = """'google_conversion_id' in window&&typeof google_tag_data==='object'"""),
        Target("ad-amazon", "Amazon Ads", "https://c.amazon-adsystem.com/aax2/apstag.js", check = """typeof _aps==='object'&&typeof apstag.renderImp==='function'"""),
        Target("ad-adnxs", "Xandr / AppNexus", "https://acdn.adnxs.com/ast/ast.js", check = """typeof apntag==='object'&&typeof apntag.getAstVersion==='function'&&/^\d+\./.test(apntag.getAstVersion())"""),
        Target("ad-criteo", "Criteo", "https://static.criteo.net/js/ld/publishertag.js", check = """typeof Criteo==='object'&&typeof Criteo.RequestBids==='function'"""),
        Target("ad-taboola", "Taboola", "https://cdn.taboola.com/"),
        Target("ad-outbrain", "Outbrain", "https://widgets.outbrain.com/outbrain.js", check = """typeof OB_releaseVer==='string'&&typeof OB_PROXY==='object'"""),
        Target("ad-pubmatic", "PubMatic", "https://ads.pubmatic.com/"),
        Target("ad-rubicon", "Magnite / Rubicon", "https://fastlane.rubiconproject.com/"),
        Target("ad-yahoo", "Yahoo Ads", "https://ads.yahoo.com/"),
        Target("ad-medianet", "Media.net", "https://contextual.media.net/"),
        Target("ad-popads", "PopAds", "https://www.popads.net/"),
        Target("ad-propeller", "PropellerAds", "https://propellerads.com/robots.txt"),
        Target("ad-mgid", "MGID", "https://jsc.mgid.com/"),
        Target("ad-fban", "Meta Audience Network", "https://an.facebook.com/"),
        Target("ad-applovin", "AppLovin", "https://d.applovin.com/"),
        Target("ad-unity", "Unity Ads", "https://auction.unityads.unity3d.com/"),
        Target("ad-ironsource", "ironSource", "https://init.supersonicads.com/"),
        Target("ad-vungle", "Liftoff / Vungle", "https://api.vungle.com/"),
        Target("ad-chartboost", "Chartboost", "https://live.chartboost.com/"),
        Target("ad-inmobi", "InMobi", "https://ads.inmobi.com/"),
        Target("ad-adcolony", "AdColony", "https://adc3-launch.adcolony.com/"),
        Target("ad-startio", "Start.io", "https://init.startappservice.com/"),
        Target("ad-smaato", "Smaato", "https://soma.smaato.net/"),
        Target("ad-mintegral", "Mintegral", "https://analytics.rayjump.com/"),
    )

    val trackers = listOf(
        Target("tr-ga", "Google Analytics", "https://www.google-analytics.com/analytics.js", check = """typeof gaplugins==='object'"""),
        Target("tr-gtm", "Google Tag Manager", "https://www.googletagmanager.com/gtag/js", check = """typeof google_tag_manager==='object'&&typeof google_tag_data==='object'&&!!google_tag_data.tidr"""),
        Target("tr-firebase", "Firebase Analytics", "https://app-measurement.com/"),
        Target("tr-crashlytics", "Crashlytics settings", "https://settings.crashlytics.com/"),
        Target("tr-fbpixel", "Meta Pixel", "https://connect.facebook.net/en_US/fbevents.js", check = """typeof fbq.callMethod==='function'""", setup = "fb"),
        Target("tr-branch", "Branch", "https://api2.branch.io/"),
        Target("tr-adjust", "Adjust", "https://app.adjust.com/"),
        Target("tr-appsflyer", "AppsFlyer", "https://inapps.appsflyer.com/"),
        Target("tr-mixpanel", "Mixpanel", "https://api.mixpanel.com/"),
        Target("tr-segment", "Segment", "https://api.segment.io/"),
        Target("tr-amplitude", "Amplitude", "https://api2.amplitude.com/"),
        Target("tr-hotjar", "Hotjar", "https://script.hotjar.com/"),
        Target("tr-comscore", "Comscore", "https://sb.scorecardresearch.com/"),
        Target("tr-quantcast", "Quantcast", "https://pixel.quantserve.com/"),
        Target("tr-bing", "Microsoft UET", "https://bat.bing.com/bat.js", check = """typeof UET==='function'"""),
        Target("tr-yandex", "Yandex Metrica", "https://mc.yandex.ru/metrika/tag.js", check = """typeof Ya==='object'&&!!Ya._metrika"""),
        Target("tr-tiktok", "TikTok Pixel", "https://analytics.tiktok.com/i18n/pixel/events.js", check = """typeof ttq.instance==='function'""", setup = "tt"),
        Target("tr-clarity", "Microsoft Clarity", "https://www.clarity.ms/tag/"),
        Target("tr-newrelic", "New Relic browser", "https://js-agent.newrelic.com/"),
        Target("tr-onesignal", "OneSignal", "https://onesignal.com/api/v1/sync/"),
    )

    /** Ad scripts on ordinary servers: only HTTPS filtering (by URL path) can block these. */
    val httpsOnly = listOf(
        Target("h-prebid", "Prebid.js on jsDelivr", "https://cdn.jsdelivr.net/npm/prebid.js@11.60.0/dist/chunks/prebid-core.js", check = """typeof pbjsChunk==='object'"""),
        Target("h-fab", "Anti-adblock script (FuckAdBlock)", "https://cdn.jsdelivr.net/npm/fuckadblock@3.2.1/fuckadblock.js", check = """typeof FuckAdBlock==='function'&&String(FuckAdBlock).length>200"""),
        Target("h-bab", "Anti-adblock script (BlockAdBlock)", "https://cdn.jsdelivr.net/npm/blockadblock@3.2.1/blockadblock.js", check = """typeof BlockAdBlock==='function'&&String(BlockAdBlock).length>200"""),
    )

    /** Loaded by the WebView (Chromium's own network stack). */
    val web = listOf(
        Target("w-adsense", "AdSense in a web page", "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js", check = """typeof goog_pvsid==='number'&&typeof google_srt==='number'"""),
        Target("w-gpt", "Google Ad Manager in a web page", "https://securepubads.g.doubleclick.net/tag/js/gpt.js", check = """typeof googletag==='object'&&typeof googletag.getEventLog==='function'"""),
        Target("w-ima", "Video ads (Google IMA)", "https://imasdk.googleapis.com/js/sdkloader/ima3.js", check = """typeof Goog_AdSense_Lidar_sendVastEvent==='function'"""),
        Target("w-amazon", "Amazon Ads in a web page", "https://c.amazon-adsystem.com/aax2/apstag.js", check = """typeof _aps==='object'&&typeof apstag.renderImp==='function'"""),
        Target("w-criteo", "Criteo in a web page", "https://static.criteo.net/js/ld/publishertag.js", check = """typeof Criteo==='object'&&typeof Criteo.RequestBids==='function'"""),
        Target("w-outbrain", "Outbrain widget", "https://widgets.outbrain.com/outbrain.js", check = """typeof OB_releaseVer==='string'&&typeof OB_PROXY==='object'"""),
        Target("w-taboola", "Taboola widget", "https://cdn.taboola.com/libtrc/loader.js", check = """typeof TRC==='object'"""),
        Target("w-mgid", "MGID widget", "https://jsc.mgid.com/"),
        Target("w-popads", "Pop-under ads", "https://c1.popads.net/pop.js", check = """typeof _pao==='object'&&typeof detectZoom==='object'"""),
        Target("w-fbpixel", "Meta Pixel in a web page", "https://connect.facebook.net/en_US/fbevents.js", check = """typeof fbq.callMethod==='function'""", setup = "fb"),
        Target("w-ga", "Google Analytics in a web page", "https://www.google-analytics.com/analytics.js", check = """typeof gaplugins==='object'"""),
        Target("w-gtm", "Google Tag Manager in a web page", "https://www.googletagmanager.com/gtag/js", check = """typeof google_tag_manager==='object'&&typeof google_tag_data==='object'&&!!google_tag_data.tidr"""),
    )

    /** The ad server the bypass tests try to reach in other ways. */
    const val BYPASS_HOST = "pagead2.googlesyndication.com"
    const val BYPASS_PATH = "/pagead/js/adsbygoogle.js"

    /** Google's public test ad units: they only ever give "Test Ad" ads. */
    const val TEST_BANNER = "ca-app-pub-3940256099942544/9214589741"
    const val TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
    const val TEST_REWARDED = "ca-app-pub-3940256099942544/5224354917"
}
