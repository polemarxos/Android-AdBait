package com.polemarxos.doloma.core

/** One address the test tries to reach. */
data class Target(val id: String, val name: String, val url: String) {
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
        Target("ad-adsense", "Google AdSense", "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js"),
        Target("ad-gpt", "Google Ad Manager (GPT)", "https://securepubads.g.doubleclick.net/tag/js/gpt.js"),
        Target("ad-dclk", "DoubleClick", "https://googleads.g.doubleclick.net/pagead/id"),
        Target("ad-dclk-static", "DoubleClick static", "https://static.doubleclick.net/instream/ad_status.js"),
        Target("ad-gts", "Google Tag Services", "https://www.googletagservices.com/tag/js/gpt.js"),
        Target("ad-adservice", "Google Ad Service", "https://adservice.google.com/adsid/integrator.js"),
        Target("ad-gas", "Google Ads conversion", "https://www.googleadservices.com/pagead/conversion.js"),
        Target("ad-amazon", "Amazon Ads", "https://c.amazon-adsystem.com/aax2/apstag.js"),
        Target("ad-adnxs", "Xandr / AppNexus", "https://ib.adnxs.com/"),
        Target("ad-criteo", "Criteo", "https://static.criteo.net/js/ld/publishertag.js"),
        Target("ad-taboola", "Taboola", "https://cdn.taboola.com/"),
        Target("ad-outbrain", "Outbrain", "https://widgets.outbrain.com/outbrain.js"),
        Target("ad-pubmatic", "PubMatic", "https://ads.pubmatic.com/"),
        Target("ad-rubicon", "Magnite / Rubicon", "https://fastlane.rubiconproject.com/"),
        Target("ad-yahoo", "Yahoo Ads", "https://ads.yahoo.com/"),
        Target("ad-medianet", "Media.net", "https://contextual.media.net/"),
        Target("ad-popads", "PopAds", "https://www.popads.net/"),
        Target("ad-propeller", "PropellerAds", "https://propellerads.com/"),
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
        Target("tr-ga", "Google Analytics", "https://www.google-analytics.com/analytics.js"),
        Target("tr-gtm", "Google Tag Manager", "https://www.googletagmanager.com/gtag/js"),
        Target("tr-firebase", "Firebase Analytics", "https://app-measurement.com/"),
        Target("tr-crashlytics", "Crashlytics settings", "https://settings.crashlytics.com/"),
        Target("tr-fbpixel", "Meta Pixel", "https://connect.facebook.net/en_US/fbevents.js"),
        Target("tr-branch", "Branch", "https://api2.branch.io/"),
        Target("tr-adjust", "Adjust", "https://app.adjust.com/"),
        Target("tr-appsflyer", "AppsFlyer", "https://inapps.appsflyer.com/"),
        Target("tr-mixpanel", "Mixpanel", "https://api.mixpanel.com/"),
        Target("tr-segment", "Segment", "https://api.segment.io/"),
        Target("tr-amplitude", "Amplitude", "https://api2.amplitude.com/"),
        Target("tr-hotjar", "Hotjar", "https://script.hotjar.com/"),
        Target("tr-comscore", "Comscore", "https://sb.scorecardresearch.com/"),
        Target("tr-quantcast", "Quantcast", "https://pixel.quantserve.com/"),
        Target("tr-bing", "Microsoft UET", "https://bat.bing.com/bat.js"),
        Target("tr-yandex", "Yandex Metrica", "https://mc.yandex.ru/metrika/tag.js"),
        Target("tr-tiktok", "TikTok Pixel", "https://analytics.tiktok.com/i18n/pixel/events.js"),
        Target("tr-clarity", "Microsoft Clarity", "https://www.clarity.ms/tag/"),
        Target("tr-newrelic", "New Relic browser", "https://js-agent.newrelic.com/"),
        Target("tr-onesignal", "OneSignal", "https://onesignal.com/api/v1/sync/"),
    )

    /** Ad scripts on ordinary servers: only HTTPS filtering (by URL path) can block these. */
    val httpsOnly = listOf(
        Target("h-prebid", "Prebid.js on jsDelivr", "https://cdn.jsdelivr.net/npm/prebid.js@11.60.0/dist/chunks/prebid-core.js"),
        Target("h-fab", "Anti-adblock script (FuckAdBlock)", "https://cdn.jsdelivr.net/npm/fuckadblock@3.2.1/fuckadblock.js"),
        Target("h-bab", "Anti-adblock script (BlockAdBlock)", "https://cdn.jsdelivr.net/npm/blockadblock@3.2.1/blockadblock.js"),
    )

    /** Loaded by the WebView (Chromium's own network stack). */
    val web = listOf(
        Target("w-adsense", "AdSense in a web page", "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js"),
        Target("w-gpt", "Google Ad Manager in a web page", "https://securepubads.g.doubleclick.net/tag/js/gpt.js"),
        Target("w-ima", "Video ads (Google IMA)", "https://imasdk.googleapis.com/js/sdkloader/ima3.js"),
        Target("w-amazon", "Amazon Ads in a web page", "https://c.amazon-adsystem.com/aax2/apstag.js"),
        Target("w-criteo", "Criteo in a web page", "https://static.criteo.net/js/ld/publishertag.js"),
        Target("w-outbrain", "Outbrain widget", "https://widgets.outbrain.com/outbrain.js"),
        Target("w-taboola", "Taboola widget", "https://cdn.taboola.com/libtrc/loader.js"),
        Target("w-mgid", "MGID widget", "https://jsc.mgid.com/"),
        Target("w-popads", "Pop-under ads", "https://c1.popads.net/pop.js"),
        Target("w-fbpixel", "Meta Pixel in a web page", "https://connect.facebook.net/en_US/fbevents.js"),
        Target("w-ga", "Google Analytics in a web page", "https://www.google-analytics.com/analytics.js"),
        Target("w-gtm", "Google Tag Manager in a web page", "https://www.googletagmanager.com/gtag/js"),
    )

    /** The ad server the bypass tests try to reach in other ways. */
    const val BYPASS_HOST = "pagead2.googlesyndication.com"
    const val BYPASS_PATH = "/pagead/js/adsbygoogle.js"

    /** Google's public test ad units: they only ever give "Test Ad" ads. */
    const val TEST_BANNER = "ca-app-pub-3940256099942544/9214589741"
    const val TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
    const val TEST_REWARDED = "ca-app-pub-3940256099942544/5224354917"
}
