package com.polemarxos.adbait

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.ads.FullScreenContentCallback
import com.polemarxos.adbait.data.DebugLog
import com.polemarxos.adbait.data.History
import com.polemarxos.adbait.data.Prefs
import com.polemarxos.adbait.net.AppAds
import com.polemarxos.adbait.ui.Actions
import com.polemarxos.adbait.ui.App
import com.polemarxos.adbait.ui.AdBaitTheme
import com.polemarxos.adbait.ui.TestState
import com.polemarxos.adbait.ui.UpdateState
import com.polemarxos.adbait.ui.UpdateUi
import com.polemarxos.adbait.update.Updater
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity(), Actions {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (TestState.shown == null) TestState.shown = History.runs.value.firstOrNull()
        UpdateUi.onDownload = ::download
        val language = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')
        val aspida = runCatching { packageManager.getPackageInfo(ASPIDA, 0) }.isSuccess
        setContent {
            val s by Prefs.settings.collectAsState()
            AdBaitTheme(s.theme) { App(this, language, aspida) }
        }
        autoCheck()
    }

    private fun autoCheck() {
        val now = System.currentTimeMillis()
        if (!Prefs.current().autoUpdate || !Updater.autoCheckDue(Prefs.lastUpdateCheck(), now)) return
        lifecycleScope.launch {
            runCatching { Updater.check() }
                .onSuccess { r ->
                    Prefs.setLastUpdateCheck(now)
                    if (r != null) UpdateUi.state = UpdateState.Available(r)
                }
                .onFailure { DebugLog.log("Update check: ${it.message}") }
        }
    }

    override fun checkUpdates() {
        UpdateUi.state = UpdateState.Checking
        lifecycleScope.launch {
            UpdateUi.state = runCatching { Updater.check() }.fold(
                { r -> Prefs.setLastUpdateCheck(System.currentTimeMillis()); if (r == null) UpdateState.UpToDate else UpdateState.Available(r) },
                { e -> UpdateState.Failed(e.message ?: e.javaClass.simpleName) },
            )
        }
    }

    private fun download(r: Updater.Release) {
        if (!Updater.canInstall(this)) {
            Toast.makeText(this, R.string.allow_install, Toast.LENGTH_LONG).show()
            startActivity(Updater.allowInstallIntent(this))
            return
        }
        UpdateUi.state = UpdateState.Downloading(0f)
        lifecycleScope.launch {
            runCatching { Updater.download(this@MainActivity, r) { UpdateUi.state = UpdateState.Downloading(it) } }
                .onSuccess { UpdateUi.state = null; Updater.install(this@MainActivity, it) }
                .onFailure { UpdateUi.state = UpdateState.Failed(it.message ?: "error"); DebugLog.error("Update download", it) }
        }
    }

    override fun share(text: String) {
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
    }

    override fun copy(text: String) {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), text))
        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
    }

    override fun openUrl(url: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    override fun setLanguage(tag: String) {
        AppCompatDelegate.setApplicationLocales(
            if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag)
        )
    }

    override fun openAspida() {
        packageManager.getLaunchIntentForPackage(ASPIDA)?.let { runCatching { startActivity(it) } }
    }

    override fun showFullScreenAd(rewarded: Boolean, onFailed: (String) -> Unit) {
        lifecycleScope.launch {
            val kind = if (rewarded) AppAds.Kind.REWARDED else AppAds.Kind.INTERSTITIAL
            val callback = object : FullScreenContentCallback() {}
            when (val l = AppAds.load(this@MainActivity, kind)) {
                null -> onFailed("no answer")
                is AppAds.Loaded.Failed -> onFailed(AppAds.verdict(l.code, l.message).second)
                is AppAds.Loaded.Interstitial -> { l.ad.fullScreenContentCallback = callback; l.ad.show(this@MainActivity) }
                is AppAds.Loaded.Rewarded -> { l.ad.fullScreenContentCallback = callback; l.ad.show(this@MainActivity) {} }
            }
        }
    }

    companion object {
        const val ASPIDA = "com.polemarxos.aspida"
    }
}
