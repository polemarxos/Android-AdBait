package com.polemarxos.adbait.net

import android.content.Context
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.polemarxos.adbait.core.Category
import com.polemarxos.adbait.core.Fix
import com.polemarxos.adbait.core.Outcome
import com.polemarxos.adbait.core.TestResult
import com.polemarxos.adbait.core.Targets
import com.polemarxos.adbait.data.DebugLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Ads from a real in-app ad SDK (Google Mobile Ads), always Google's own test ads. */
object AppAds {
    enum class Kind(val id: String, val label: String, val unit: String) {
        INTERSTITIAL("app-interstitial", "Full-screen ad (Google Mobile Ads SDK)", Targets.TEST_INTERSTITIAL),
        REWARDED("app-rewarded", "Rewarded video ad (Google Mobile Ads SDK)", Targets.TEST_REWARDED),
    }

    @Volatile private var started = false

    fun init(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        Thread {
            runCatching { MobileAds.initialize(app) {} }.onFailure { DebugLog.error("Ad SDK init", it) }
        }.start()
    }

    sealed interface Loaded {
        data class Interstitial(val ad: InterstitialAd) : Loaded
        data class Rewarded(val ad: RewardedAd) : Loaded
        data class Failed(val code: Int, val message: String) : Loaded
    }

    /** Loads (never shows) one ad. Null = no answer in time. */
    suspend fun load(context: Context, kind: Kind, timeoutMs: Long = 20_000): Loaded? = withContext(Dispatchers.Main) {
        init(context)
        withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                fun done(l: Loaded) { if (cont.isActive) cont.resume(l) }
                val req = AdRequest.Builder().build()
                when (kind) {
                    Kind.INTERSTITIAL -> InterstitialAd.load(context, kind.unit, req, object : InterstitialAdLoadCallback() {
                        override fun onAdLoaded(ad: InterstitialAd) = done(Loaded.Interstitial(ad))
                        override fun onAdFailedToLoad(e: LoadAdError) = done(Loaded.Failed(e.code, e.message))
                    })
                    Kind.REWARDED -> RewardedAd.load(context, kind.unit, req, object : RewardedAdLoadCallback() {
                        override fun onAdLoaded(ad: RewardedAd) = done(Loaded.Rewarded(ad))
                        override fun onAdFailedToLoad(e: LoadAdError) = done(Loaded.Failed(e.code, e.message))
                    })
                }
            }
        }
    }

    suspend fun probe(context: Context, kind: Kind): TestResult {
        val start = System.currentTimeMillis()
        val l = load(context, kind)
        val (outcome, detail) = when (l) {
            null -> Outcome.BLOCKED to "no answer"
            is Loaded.Interstitial, is Loaded.Rewarded -> Outcome.GOT_THROUGH to "ad loaded"
            is Loaded.Failed -> verdict(l.code, l.message)
        }
        if (l is Loaded.Failed) DebugLog.log("${kind.name}: code ${l.code} ${l.message}")
        return TestResult(kind.id, Category.APP_ADS, kind.label, "Google Mobile Ads", outcome, detail,
            System.currentTimeMillis() - start, 3, Fix.APP_SDK)
    }

    /** Error codes of the SDK. Network errors and empty answers = the blocker stopped the ad. */
    fun verdict(code: Int, message: String): Pair<Outcome, String> = when (code) {
        AdRequest.ERROR_CODE_NETWORK_ERROR -> Outcome.BLOCKED to "network error"
        AdRequest.ERROR_CODE_INTERNAL_ERROR -> Outcome.BLOCKED to "ad server not reachable"
        AdRequest.ERROR_CODE_NO_FILL -> Outcome.BLOCKED to "no ad came back"
        AdRequest.ERROR_CODE_INVALID_REQUEST, AdRequest.ERROR_CODE_APP_ID_MISSING -> Outcome.SKIPPED to "SDK error $code"
        else -> Outcome.BLOCKED to "error $code ${message.take(40)}"
    }
}
