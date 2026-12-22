package com.polemarxos.adbait.ui

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.polemarxos.adbait.R
import com.polemarxos.adbait.core.Category
import com.polemarxos.adbait.core.Outcome
import com.polemarxos.adbait.core.Run
import com.polemarxos.adbait.core.Score
import com.polemarxos.adbait.core.TestResult
import com.polemarxos.adbait.data.Blockers
import com.polemarxos.adbait.data.Prefs
import com.polemarxos.adbait.export.TextReport
import com.polemarxos.adbait.net.Runner

/** VPN on/off right now, kept up to date. */
@Composable
fun rememberVpnOn(): Boolean {
    val context = LocalContext.current
    var on by remember { mutableStateOf(false) }
    if (LocalInspectionMode.current) return on
    DisposableEffect(Unit) {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        fun check() { on = cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true }
        check()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) = check()
            override fun onLost(network: android.net.Network) = check()
            override fun onCapabilitiesChanged(network: android.net.Network, caps: NetworkCapabilities) = check()
        }
        runCatching { cm.registerDefaultNetworkCallback(cb) }
        onDispose { runCatching { cm.unregisterNetworkCallback(cb) } }
    }
    return on
}

@Composable
fun TestScreen(actions: Actions, vpnOn: Boolean, aspidaInstalled: Boolean, onReport: (Run, Boolean) -> Unit) {
    val context = LocalContext.current
    val run = TestState.shown
    val settings by Prefs.settings.collectAsState()
    var pickBlocker by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WarningBanner()
        if (TestState.viewing && run != null && !TestState.running) ReportBanner(run)

        SectionCard(null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.VpnLock, null, tint = if (vpnOn) Good else Bad)
                Text(stringResource(if (vpnOn) R.string.vpn_on else R.string.vpn_off), style = MaterialTheme.typography.bodyLarge)
            }
            if (!vpnOn && aspidaInstalled) {
                OutlinedButton(onClick = actions::openAspida) {
                    Icon(Icons.Filled.Shield, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.open_aspida))
                }
            }
            Row(Modifier.fillMaxWidth().clickable(enabled = !TestState.running) { pickBlocker = true },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.Shield, null, tint = MaterialTheme.colorScheme.primary)
                Text(when (val b = settings.blocker) {
                    "" -> stringResource(R.string.blocker_not_set)
                    Blockers.NONE -> stringResource(R.string.blocker_line, stringResource(R.string.blocker_none))
                    else -> stringResource(R.string.blocker_line, b)
                }, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Icon(Icons.Filled.Edit, stringResource(R.string.edit_blocker))
            }
        }
        if (pickBlocker) BlockerDialog(settings.blocker, allowAuto = true,
            onSave = { v -> Prefs.update { it.copy(blocker = v) } }, onClose = { pickBlocker = false })

        if (TestState.running) {
            val p = TestState.progress
            SectionCard(null) {
                Text(stringResource(R.string.running, p?.done ?: 0, p?.total ?: Runner.plannedIds(false).size),
                    style = MaterialTheme.typography.titleMedium)
                if (p == null || p.total == 0) LinearProgressIndicator(Modifier.fillMaxWidth())
                else LinearProgressIndicator(progress = { p.done.toFloat() / p.total }, modifier = Modifier.fillMaxWidth(),
                    strokeCap = StrokeCap.Round)
                if (!p?.current.isNullOrBlank()) Text(p!!.current, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            if (run == null) Text(stringResource(R.string.test_intro, Runner.plannedIds(false).size), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { TestState.start(context) }, Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Icons.Filled.PlayArrow, null)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(if (run == null) R.string.start_test else R.string.test_again))
            }
            if (TestState.offline) Text(stringResource(R.string.offline), color = MaterialTheme.colorScheme.error)
        }

        if (run != null) RunView(run, onReport)
        if (!TestState.running) AspidaCard(actions, aspidaInstalled)
    }
}

@Composable
fun RunView(run: Run, onReport: (Run, Boolean) -> Unit) {
    val score = run.score
    SectionCard(null) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ScoreRing(score, 96.dp)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.score), style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(TextReport.gradeName(Score.grade(score))), style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold, color = scoreColor(score))
                Text(dateTime(run.time), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(run.env.blocker?.let { stringResource(R.string.blocker_line, it) } ?: stringResource(R.string.blocker_not_set),
                    style = MaterialTheme.typography.bodySmall)
                run.env.httpsFilter?.let {
                    Text(stringResource(R.string.https_filter_seen, it), style = MaterialTheme.typography.bodySmall)
                }
                run.env.privateDns?.let {
                    Text(stringResource(R.string.private_dns, it), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        ReportButtons(run, onReport)
    }
    LeaksCard(run)
    for (c in Category.entries) {
        val list = run.results.filter { it.category == c }
        if (list.isNotEmpty()) CategoryCard(c, list, Score.category(run.results, c))
    }
}

@Composable
fun CategoryCard(c: Category, list: List<TestResult>, score: Int?) {
    var open by rememberSaveable(c) { mutableStateOf(list.any { it.outcome == Outcome.GOT_THROUGH } && c == Category.BYPASS) }
    val counted = list.filter { it.outcome != Outcome.SKIPPED }
    val blocked = counted.count { it.outcome == Outcome.BLOCKED }
    SectionCard(null, Modifier.animateContentSize()) {
        Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (score != null) ScoreRing(score, 44.dp, 5.dp)
            Column(Modifier.weight(1f)) {
                Text(stringResource(TextReport.categoryName(c)), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (score == null) stringResource(R.string.all_skipped)
                    else stringResource(R.string.blocked_count, blocked, counted.size),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
        }
        if (open) {
            Text(stringResource(TextReport.categoryDesc(c)), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            for (r in list) ResultRow(r)
        }
    }
}

@Composable
fun ResultRow(r: TestResult) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(r.name, style = MaterialTheme.typography.bodyMedium)
            Text("${r.target} · ${r.detail}", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutcomePill(r.outcome)
    }
}
