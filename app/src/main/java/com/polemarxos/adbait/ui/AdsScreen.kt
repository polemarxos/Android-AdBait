package com.polemarxos.adbait.ui

import android.webkit.WebView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.polemarxos.adbait.R
import com.polemarxos.adbait.core.Category
import com.polemarxos.adbait.core.Run
import com.polemarxos.adbait.core.Score
import com.polemarxos.adbait.core.Targets
import com.polemarxos.adbait.net.AppAds
import com.polemarxos.adbait.net.WebAds

private sealed interface AdState {
    data object Loading : AdState
    data object Loaded : AdState
    data class Blocked(val why: String) : AdState
}

@Composable
fun AdsScreen(actions: Actions, onReport: (Run, Boolean) -> Unit) {
    var round by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf<Boolean?>(null) } // true = rewarded
    var message by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WarningBanner()
        val run = TestState.shown
        if (TestState.viewing && run != null) {
            ReportBanner(run, onReport)
            Text(stringResource(R.string.ads_in_report), style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary)
            for (c in listOf(Category.APP_ADS, Category.WEB_ADS)) {
                val list = run.results.filter { it.category == c }
                if (list.isNotEmpty()) CategoryCard(c, list, Score.category(run.results, c))
            }
        }
        Text(stringResource(R.string.ads_intro), style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = { round++ }) {
            Icon(Icons.Filled.Refresh, null, Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.reload))
        }
        key(round) {
            BannerSlot(AdSize.BANNER, "320×50", 0)
            BannerSlot(AdSize.LARGE_BANNER, "320×100", 1)
            BannerSlot(AdSize.MEDIUM_RECTANGLE, "300×250", 2)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { confirm = false }, Modifier.weight(1f)) {
                Icon(Icons.Filled.Fullscreen, null, Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text(stringResource(R.string.show_interstitial), maxLines = 2)
            }
            OutlinedButton(onClick = { confirm = true }, Modifier.weight(1f)) {
                Icon(Icons.Filled.OndemandVideo, null, Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text(stringResource(R.string.show_rewarded), maxLines = 2)
            }
        }
        message?.let { Text(it, color = Good, style = MaterialTheme.typography.bodyMedium) }

        Text(stringResource(R.string.web_ads_title), style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary)
        key(round) { WebWall() }
    }

    val c = confirm
    if (c != null) {
        val blockedText = stringResource(R.string.fullscreen_blocked, "%s")
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(stringResource(R.string.fullscreen_title)) },
            text = { Text(stringResource(R.string.fullscreen_text) + "\n\n" + stringResource(R.string.warn_short)) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    message = null
                    actions.showFullScreenAd(c) { why -> message = blockedText.replace("%s", why) }
                }) { Text(stringResource(R.string.open)) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun BannerSlot(size: AdSize, label: String, demo: Int = 0) {
    val preview = LocalInspectionMode.current
    var state by remember {
        mutableStateOf(
            if (!preview) AdState.Loading else if (demo == 1) AdState.Loaded else AdState.Blocked("ad server not reachable")
        )
    }
    val border = when (state) {
        AdState.Loaded -> BorderStroke(3.dp, Bad)
        is AdState.Blocked -> BorderStroke(2.dp, Good)
        AdState.Loading -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    Card(Modifier.fillMaxWidth(), border = border,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.banner_ad, label), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                when (val s = state) {
                    AdState.Loading -> Pill(stringResource(R.string.ad_loading), MaterialTheme.colorScheme.outline)
                    AdState.Loaded -> Pill(stringResource(R.string.outcome_through), Bad)
                    is AdState.Blocked -> Pill(stringResource(R.string.outcome_blocked), Good)
                }
            }
            when (val s = state) {
                AdState.Loaded -> Text("⚠ " + stringResource(R.string.ad_loaded), color = Bad, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodySmall)
                is AdState.Blocked -> Text(stringResource(R.string.ad_blocked, s.why), color = Good,
                    style = MaterialTheme.typography.bodySmall)
                AdState.Loading -> {}
            }
            if (preview) {
                if (state == AdState.Loaded) DemoAd(label)
                return@Column
            }
            if (state !is AdState.Blocked) {
                AndroidView(factory = { ctx ->
                    AppAds.init(ctx)
                    AdView(ctx).apply {
                        setAdSize(size)
                        adUnitId = Targets.TEST_BANNER
                        adListener = object : AdListener() {
                            override fun onAdLoaded() { state = AdState.Loaded }
                            override fun onAdFailedToLoad(e: LoadAdError) {
                                state = AdState.Blocked(AppAds.verdict(e.code, e.message).second)
                            }
                        }
                        loadAd(AdRequest.Builder().build())
                    }
                }, onRelease = { it.destroy() })
            }
        }
    }
}

@Composable
private fun WebWall() {
    val labels = WebAds.Labels(
        loading = stringResource(R.string.ad_loading),
        gotThrough = stringResource(R.string.web_through),
        blocked = stringResource(R.string.web_blocked),
        sponsored = stringResource(R.string.sponsored),
        dontTrust = stringResource(R.string.dont_trust),
        dark = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    )
    val rows = (Targets.web.size + 1) / 2
    Box(Modifier.fillMaxWidth().height((rows * 118 + 16).dp)) {
        if (LocalInspectionMode.current) {
            DemoWall(labels)
            return@Box
        }
        AndroidView(factory = { ctx ->
            WebView(ctx).also { v ->
                WebAds.setUp(v, null)
                v.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                v.isVerticalScrollBarEnabled = false
                v.loadDataWithBaseURL(WebAds.BASE, WebAds.page(ctx, Targets.web, labels), "text/html", "utf-8", null)
            }
        }, onRelease = { it.destroy() }, modifier = Modifier.fillMaxSize())
    }
}

/** Screenshots only (no network): what a test ad that got through looks like. */
@Composable
private fun DemoAd(label: String) {
    androidx.compose.material3.Surface(Modifier.fillMaxWidth().height(100.dp), color = Amber,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text("Test Ad · $label", fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color.Black)
        }
    }
}

/** Screenshots only: the web ad wall drawn with Compose, every second ad "got through". */
@Composable
private fun DemoWall(l: WebAds.Labels) {
    val white = androidx.compose.ui.graphics.Color.White
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Targets.web.chunked(2).forEachIndexed { row, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEachIndexed { i, t ->
                    val through = (row * 2 + i) % 3 == 1
                    androidx.compose.material3.Surface(
                        Modifier.weight(1f).height(110.dp),
                        color = if (through) Bad else androidx.compose.ui.graphics.Color.Transparent,
                        border = BorderStroke(2.dp, if (through) Bad else Good),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            if (through) {
                                Pill(l.sponsored, white, Bad)
                                Text(t.name, fontWeight = FontWeight.Bold, color = white, style = MaterialTheme.typography.bodySmall)
                                Text(l.gotThrough, color = white, style = MaterialTheme.typography.bodySmall)
                                Text("⚠ " + l.dontTrust, color = white, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                            } else {
                                Text("✓ " + t.name, fontWeight = FontWeight.Bold, color = Good, style = MaterialTheme.typography.bodySmall)
                                Text(l.blocked, color = Good, style = MaterialTheme.typography.bodySmall)
                                Text(t.host, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
