# Changes

## 1.3.3
- Recommends Aspida, a free firewall, ad blocker and VPN for Android, with a link to it on the Test and Settings tabs (or a button that opens it, if it is installed). The browser test page recommends it too.

## 1.3.2
- Meta Pixel (fbevents.js on connect.facebook.net) moved from Trackers and Ads in web pages to "Ads on ordinary servers": the big lists block only that file, not the whole server, because Facebook Login, Like/Share buttons and comments load from it. Only HTTPS filtering can block it.
- Hidden names: the random names under appsflyersdk.com and kochava.com were replaced by adsmeasurement.com and trackvoluum.com (Voluum). A random-name test now only uses domains that answer DNS for any name and that AdGuard DNS filter plus at least one more big list (EasyPrivacy, HaGeZi Pro, OISD, Peter Lowe) block as a whole.

## 1.3.1
- Appodeal is now tested at rri.appodeal.com: the old address didn't answer even without an ad blocker, so it always looked blocked.

## 1.3.0
- New group "Hidden names": 8 trackers hidden under a big site's own name (CNAME cloaking) and 5 ad/tracker domains reached under a new random name on every test, which only a blocker that blocks whole domains can stop.
- New group "Phone maker telemetry": 18 telemetry and system-ad servers of Xiaomi, Samsung, Huawei, OPPO/realme/OnePlus and vivo; your own phone's maker counts double.
- Ad networks: 21 more ad kits of mobile games (AppLovin MAX, Unity Ads and LevelPlay, ironSource, Pangle, Mintegral, Moloco, Digital Turbine, Tapjoy, Chartboost, Liftoff/Vungle, InMobi, Yandex and others).
- "Ads on ordinary servers" is now tested and shown only when HTTPS filtering is seen: a DNS or VPN blocker can't block these without breaking apps.
- New score shares: ad networks 20 %, trackers 15 %, in-app ads 10 %, ads in web pages 10 %, tricks 20 %, hidden names 10 %, phone maker telemetry 10 %, ads on ordinary servers 5 %.
- A server that answers with a certificate for another name counts as got through only if public DNS gives the same address; otherwise it was a blocker's block page.
- The browser test page also tests hidden names.

## 1.2.0
- The blocker you test is now recorded correctly. Android doesn't tell other apps which app runs the VPN, so before a test you pick it on the Test tab (installed blockers first, or any name); a blocker that filters HTTPS is also recognised from its certificate. Until now every report said "Aspida" when Aspida was just installed.
- You can change the blocker of an old report, and every report card shows its blocker.
- Tap a report to open it on the Test and Ads tabs, with the Report and Report for AI buttons there.
- Compare two reports: score and groups side by side, and only the tests whose result changed. Copy or share it.
- "Where points were lost": the groups that cost the most points, also in both reports.
- The browser test page can keep its last 20 results (in that browser only), open them again and compare two, and you can write the blocker you test there too.

## 1.1.1
- An answer that the ad blocker writes itself no longer counts as "got through". Blockers with HTTPS filtering (AdGuard, Aspida) can answer for an ad server with a harmless stand-in file, an empty answer or a refusal: AdBait now reads the answer and counts these as blocked. It knows the stand-in files of uBlock Origin and AdGuard (99 files).
- Ads in web pages: known ad scripts now really run, each in a closed frame (no pop-ups, no navigation, no access to the page), and count as "got through" only when the real script ran; a stand-in counts as blocked.
- DoubleClick is now tested with its 16×16 icon (blockers answer other DoubleClick requests with an empty file, which can't be told apart), Xandr with its ad script ast.js and PropellerAds with robots.txt. The DoubleClick ad_status.js check was removed: a stand-in does exactly what the real file does.
- The browser test page uses exactly the same list and the same checks as the app.

## 1.1.0
- New "Report for AI": a report in English for ad blocker developers. Paste it into an AI chat to get exact fixes: it lists every ad that got through with its full address, how each test works and what counts as blocked, and asks for fixes in order of importance.
- The report window can switch between the normal report and the report for AI.
- Settings → About links to the browser test page for computers (polemarxos.github.io/adbait), which uses the same lists as the app.

## 1.0.0
- First version: ad blocker test with a score (0–100) and a text report.
- Tests ad networks, trackers, in-app ads (Google test ads), ads in web pages (WebView) and the tricks apps use to get past VPN ad blockers: DNS over HTTPS, plain DNS to public servers, DNS over TLS, IPv6, QUIC, going around the VPN, plain HTTP, and ad scripts on ordinary servers.
- Ads tab full of live ads (banners, full-screen, rewarded, web ads) with a warning not to trust them.
- Reports tab with the last 20 tests; copy or share any report.
- Greek and English, light and dark theme, error log, in-app updates.
