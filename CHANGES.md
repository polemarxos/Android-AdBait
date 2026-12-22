# Changes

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
