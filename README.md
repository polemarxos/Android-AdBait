<p align="center"><img src="docs/icon.png" width="128" alt="AdBait icon"></p>

# AdBait

An Android app that tests how well your ad blocker works — especially VPN-based ad blockers such as Aspida, AdGuard, NetGuard or DNS filters.

It puts real ads and trackers in front of the blocker, together with the tricks apps use to get past VPN ad blockers, and gives a **score from 0 to 100** and a **text report** that you can copy or share.

> ⚠ **Don't trust anything the ads in this app show.** They are bait for your ad blocker. Don't tap them, don't install anything, don't pay and don't type any personal details. The app only uses Google's public *test* ads and collects nothing about you.

## What it tests

| Group | Share of score | What |
|---|---|---|
| Ad networks | 25 % | 30 ad servers (Google, Amazon, Criteo, Taboola, AppLovin, Unity…) |
| Trackers | 15 % | 20 analytics/tracking servers |
| In-app ads | 15 % | Full-screen and rewarded test ads from the Google Mobile Ads SDK |
| Ads in web pages | 15 % | 12 ad files loaded in a WebView (Chromium's own network stack) |
| Tricks to get past the blocker | 25 % | DNS over HTTPS (by name and by IP), ad server at a DoH address, plain DNS to 8.8.8.8 / 1.1.1.1 / 9.9.9.9, DNS over TLS (853), IPv6, QUIC (UDP 443), going around the VPN, plain HTTP |
| Ads on ordinary servers | 5 % | Ad and anti-adblock scripts on a public CDN — only HTTPS filtering can block these |

A test counts as *blocked* when the name lookup gives 0.0.0.0 / a local address / no answer, or the connection fails. Names that no longer exist anywhere (checked with DNS over HTTPS) are skipped, not counted. Before the test, two normal sites are checked; with no internet the test stops instead of giving a false score.

The report lists every test (✔ blocked, ✘ got through, – skipped) and what to change in the blocker for each thing that got through.

**Report for AI** — for ad blocker developers: an English report to paste into an AI chat. It lists every ad that got through with its full address, explains exactly how each test works and what counts as blocked, and asks the AI for code-level fixes ordered by impact.

## Test a computer too

**https://polemarxos.github.io/adbait/** runs the same ad, tracker and ad-script tests in any browser (plus hidden ad boxes and encrypted DNS), with a score, a report and a report for AI. The page reads `targets.json` from this repository, so it always uses the app's current lists. The page source is `web/index.template.html`.

## Screens

- **Test** – start the test, score, results per group.
- **Ads** – a page full of live ads: three banner sizes, full-screen and rewarded ads (only after a confirmation), and a web page of ad slots. Red = got through, green = blocked.
- **Reports** – the last 20 tests.
- **Settings** – theme, language (Greek / English), updates, error log.

## Build

Android 10+ (minSdk 29), Kotlin + Jetpack Compose, OkHttp, Google Mobile Ads SDK (test ads only, no advertising ID).

```
./gradlew testDebugUnitTest lintDebug assembleRelease
```

Every push to `main` builds and tests; a new version in `app/build.gradle.kts` is released automatically.

More apps: https://polemarxos.github.io
