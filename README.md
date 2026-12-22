<p align="center"><img src="docs/icon.png" width="128" alt="AdBait icon"></p>

# AdBait

**How well does your ad blocker really work?** AdBait puts real ads, trackers and the tricks apps use to slip past VPN ad blockers in front of your blocker, then gives a **score from 0 to 100**, a **report** of what got through, and a **report for AI** that a developer can paste into an AI chat to get exact fixes.

Works with any blocker: VPN ad blockers (Aspida, AdGuard, Blokada, NetGuard, RethinkDNS…), Private DNS filters (AdGuard DNS, NextDNS…), Pi-hole and others.

> ⚠ **Don't trust anything the ads in this app show.** They are bait for your ad blocker. Don't tap them, don't install anything, don't pay and don't type any personal details, passwords or codes. AdBait itself never asks for any of that. It only uses Google's public *test* ads and collects nothing about you.

**[⬇ Download AdBait.apk (latest)](https://github.com/polemarxos/Android-AdBait/releases/latest/download/AdBait.apk)** · Android 10 or newer · the app updates itself

**[🌐 Test a computer's browser](https://polemarxos.github.io/adbait/)** · same lists, runs in any browser

<p align="center">
  <img src="store/screenshots/1.png" width="240" alt="Test and score">
  <img src="store/screenshots/2.png" width="240" alt="Ads page">
  <img src="store/screenshots/3.png" width="240" alt="Reports">
</p>

## What it tests

| Group | Share of score | What |
|---|---|---|
| Ad networks | 20 % | 50 ad servers (Google, Amazon, Criteo, Taboola, Outbrain…) and the ad kits of mobile games (AppLovin MAX, Unity Ads and LevelPlay, ironSource, Pangle, Mintegral, Moloco, Digital Turbine, Tapjoy, Chartboost, Liftoff/Vungle, InMobi, Yandex…) |
| Trackers | 15 % | 19 analytics and tracking servers (Google Analytics, Firebase, TikTok Pixel, AppsFlyer, Adjust…) |
| In-app ads | 10 % | Full-screen and rewarded test ads from the Google Mobile Ads SDK, the ad kit most apps use |
| Ads in web pages | 10 % | 11 ads in a WebView (Chromium's own network stack, which may also use QUIC); ad scripts really run, each in a closed frame |
| Tricks to get past the blocker | 20 % | see below |
| Hidden names | 10 % | 8 trackers under a big site's own name (CNAME cloaking: Adobe, Eulerian, Commanders Act, Wizaly, Mapp, Stape, etracker) and 5 ad/tracker domains reached under a **new random name** on every test (Google ad frames, Xandr, Adobe Advertising, adsmeasurement.com, Voluum) |
| Phone maker telemetry | 10 % | 18 telemetry and system-ad servers of Xiaomi, Samsung, Huawei, OPPO/realme/OnePlus and vivo; your own phone's maker counts double |
| Ads on ordinary servers | 5 % | Ad and anti-adblock scripts on a public CDN, and the Meta Pixel file fbevents.js (the lists don't block connect.facebook.net as a whole: Facebook Login, Like/Share buttons and comments load from it). **Only tested and shown when HTTPS filtering is seen**: a DNS/VPN blocker can't block them without breaking apps, and since Android 7 normal apps don't trust the certificate HTTPS filtering needs |

Every new address was checked on 22 Dec 2026: it exists, and AdGuard DNS filter, OISD or HaGeZi (Pro, or its "native" phone-maker lists) block it, so a good blocker can reach 100.

**Tricks to get past the blocker** — what an app can do when a VPN ad blocker is on:

- **DNS over HTTPS** — look up the ad server with its own encrypted DNS (by name: dns.google, cloudflare-dns.com, dns.quad9.net; and by IP: 8.8.8.8, 1.1.1.1), then connect straight to that address
- **Plain DNS to public servers** — ask 8.8.8.8 / 1.1.1.1 / 9.9.9.9 directly on UDP port 53
- **DNS over TLS** — port 853
- **IPv6** — reach the ad server over IPv6, which some blockers don't route
- **QUIC / HTTP/3** — UDP port 443
- **Going around the VPN** — send traffic on the Wi-Fi / mobile network directly, when the VPN allows bypassing
- **Plain HTTP** — an ad on port 80

## How a test decides

A test counts as **blocked** when the name lookup answers 0.0.0.0 / 127.x / a local address, gives no answer, or the connection fails. Any answer from the real server counts as **got through**.

- **The blocker may answer for the server.** Blockers with HTTPS filtering (AdGuard, Aspida and others) can send a harmless stand-in file, an empty answer or a refusal instead of the ad. AdBait reads every answer: one that is byte-for-byte a stand-in file of uBlock Origin or AdGuard ([`app/src/main/assets/standins.txt`](app/src/main/assets/standins.txt), 99 files, refreshed with `tools/update_standins.py`) counts as blocked; when the answer came through the blocker's own certificate, a refused, empty or tiny ad script counts as blocked too (every real script in the list is over 4 KB).
- **Ad scripts in web pages** run for real, each alone in a closed frame, and count as got through only when they leave a fingerprint that only the real script makes. Every fingerprint is checked against all stand-in files of uBlock Origin and AdGuard: none of them makes it true.
- **DoubleClick** is tested with its 16×16 icon: blockers answer every other DoubleClick request with an empty file, and the stand-in pictures are 1×1, 2×2, 3×2 or 32×32. `ad_status.js` is not tested: a stand-in does exactly what the real file does.
- **Xandr** is tested with its ad script `ast.js` (AdGuard answers every adnxs.com request with an empty file), **PropellerAds** with `robots.txt` (uBlock filters answer exactly `propellerads.com/` with an empty file; the lists block the rest of the domain without any stand-in).
- **Hidden names**: a tracker under a site's own name is stopped by the AdGuard list of CNAME-cloaked trackers or by a blocker that follows the CNAME to the tracker. A random name under an ad domain is new on every test, so only a blocker that blocks the whole domain (with all its sub-names) stops it, not one that knows listed names only. Each of these domains answers DNS for any name, and AdGuard DNS filter plus at least one of EasyPrivacy, HaGeZi Pro, OISD and Peter Lowe block it whole (`||domain^`).
- **Certificate for another name**: when a server answers with a certificate that isn't valid for the name, it is the real server (got through) only if public DNS over HTTPS gives the same address (or one in the same network); otherwise it was a blocker's block page (blocked).
- Names that no longer exist anywhere (checked with DNS over HTTPS) are **skipped**, not counted against the blocker.
- Before the test, two normal sites must load. With no internet, the test stops instead of giving a false score.
- AdBait trusts user-installed certificates, so a blocker with HTTPS filtering gets a fair test, and the report says when HTTPS filtering was seen.

## Reports

- **Report** — every test (✔ blocked, ✘ got through, – skipped), the score of each group, and what to change in the blocker for each thing that got through. Greek or English, copy or share.
- **Report for AI** — for ad blocker developers, always in English. It lists every ad that got through with its full address, explains exactly how each test works and what counts as blocked, and asks the AI for code-level fixes ordered by impact.
- **Which blocker** — Android doesn't tell other apps which app runs the VPN, so you pick the blocker you test on the Test tab (installed blockers are listed first; AdGuard, AdGuard VPN, Aspida, Blokada, RethinkDNS, NetGuard, NextDNS and others, or any name). If you don't pick one and the blocker filters HTTPS, its certificate names it. You can change the blocker of an old report too.
- **Where points were lost** — under the score, the groups that cost the most points of the total, with how many tests got through in each.
- **Reports** tab — the last 20 tests, each with its blocker. Tap a report to open it on the Test and Ads tabs, with the Report and Report for AI buttons; "Back to the latest test" closes it.
- **Compare** — pick two reports to see the score and every group side by side, and only the tests whose result changed (for example two blockers, or before and after a change). Copy or share the comparison.

## The Ads page

A page full of live ads: three banner sizes, full-screen and rewarded ads (only after a confirmation), and a web page of ad slots. **Red** = got through, **green** = blocked. Ads in the web page can't open links or pop-ups.

## Test a computer too

**https://polemarxos.github.io/adbait/** runs the same ad, tracker, hidden-name and ad-script tests in any browser (shares there: ad networks 25 %, trackers 15 %, ad scripts in pages 15 %, hidden names 10 %, ads on ordinary servers 10 %, hidden ad boxes 15 %, encrypted DNS 10 %), plus *hidden ad boxes* (element hiding of extensions like uBlock Origin) and *encrypted DNS*. It gives a score, where points were lost, a report and a report for AI, and sends the results nowhere. You can write which blocker you test; the last 20 results are kept in that browser only (`localStorage`), and you can open any of them again or compare two.

How the browser test decides:

- **Known ad and tracker scripts** (19 kinds: AdSense, Google Ad Manager, Google Analytics, Meta Pixel, Amazon, Criteo, Taboola, Outbrain, IMA, Prebid, anti-adblock scripts and more) run for real, each in its own sandboxed frame (`sandbox="allow-scripts"`: no pop-ups, no navigation, no access to the page). A script got through only if it loaded **and** left the fingerprint from the shared list (`check` in `targets.json`), which only the real script makes (for example `googletag.getEventLog` for Google Ad Manager, `gaplugins` for analytics.js, `OB_releaseVer` + `OB_PROXY` for Outbrain, `google_tag_manager` + `google_tag_data.tidr` for gtag.js, `apntag.getAstVersion()` for Xandr). Every fingerprint was checked against all redirect resources of uBlock Origin and AdGuard: none of them defines it. A harmless stand-in from the blocker, a load error or a timeout counts as blocked. Other addresses are only fetched.
- The DoubleClick, Xandr and PropellerAds checks and their reasons are the same as in the app (see above); the page reads them from `targets.json`.
- **Hidden ad boxes**: 8 boxes (300×250, inline `display:block`) whose class or id is a generic element-hiding rule (`##selector` with no domain) in EasyList and AdGuard Base: `.adsbox_300x250`, `#ad_slot`, `[id^="div-gpt-ad"]`, `.adsbygoogle-wrapper`, `.ad-banner-container`, `.sponsored-ads`, `#google_ad_slot`, `.advertisement-block`. They are built in a small frame on another domain ([`web/frame/index.html`](web/frame/index.html)), because EasyList and AdGuard turn off generic element hiding on github.io and github.com (`@@||github.io^$generichide`), so on the test page itself no box could ever be hidden. After 3 seconds the frame reports with `postMessage` which boxes were hidden. Until that frame is online, the group is skipped and not counted.

<p align="center">
  <img src="docs/web-1.png" width="400" alt="Browser test, start">
  <img src="docs/web-2.png" width="400" alt="Browser test, results">
</p>

The page reads [`targets.json`](targets.json) from this repository every time it opens, so it always uses the app's current lists. A unit test rewrites `targets.json` whenever the app's lists change. The page source is [`web/index.template.html`](web/index.template.html).

## Recommended blocker

AdBait recommends [Aspida](https://polemarxos.github.io/en/app/aspida/) for Android: a free firewall, ad blocker and WireGuard VPN in one app, without root. The Test and Settings tabs and the browser test page link to it (or open it, if it is installed).

## Privacy

- No account, no analytics, nothing sent anywhere: reports stay on the phone until you share them.
- The ad SDK only loads Google's public test ad units and never gets the advertising ID (the permission is removed).

## Build

Kotlin + Jetpack Compose, OkHttp, Google Mobile Ads SDK. minSdk 29 (Android 10), targetSdk 36.

```
./gradlew testDebugUnitTest lintDebug assembleRelease
./gradlew testDebugUnitTest -Pscreenshots   # every screen in Greek/English, light/dark, 130 % text → app/build/layout
```

Every push to `main` builds and tests; when `app/build.gradle.kts` has a new version, the same run publishes the GitHub release with `AdBait.apk`. Changes are listed in [CHANGES.md](CHANGES.md).

More apps: https://polemarxos.github.io
