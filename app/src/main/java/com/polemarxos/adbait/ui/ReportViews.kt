package com.polemarxos.adbait.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.polemarxos.adbait.R
import com.polemarxos.adbait.core.Compare
import com.polemarxos.adbait.core.Outcome
import com.polemarxos.adbait.core.Run
import com.polemarxos.adbait.core.Score
import com.polemarxos.adbait.data.Blockers
import com.polemarxos.adbait.export.CompareReport
import com.polemarxos.adbait.export.TextReport

/** "Text report" and "Report for AI" buttons. */
@Composable
fun ReportButtons(run: Run, onReport: (Run, Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { onReport(run, false) }, Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 10.dp)) {
            Icon(Icons.Filled.Description, null, Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.report_btn), maxLines = 1)
        }
        OutlinedButton(onClick = { onReport(run, true) }, Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 10.dp)) {
            Icon(Icons.Filled.SmartToy, null, Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.report_ai_btn), maxLines = 1)
        }
    }
}

/** Shown on the Test and Ads tabs while an older report is open. */
@Composable
fun ReportBanner(run: Run, onReport: ((Run, Boolean) -> Unit)? = null) {
    SectionCard(null) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.History, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.viewing_report, dateTime(run.time)), style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold)
                Text("${run.score}/100 · " + (run.env.blocker?.let { stringResource(R.string.blocker_line, it) }
                    ?: stringResource(R.string.blocker_not_set)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (onReport != null) ReportButtons(run, onReport)
        TextButton(onClick = { TestState.back() }, contentPadding = PaddingValues(horizontal = 4.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.back_to_latest))
        }
    }
}

/** Which groups cost the most points. */
@Composable
fun LeaksCard(run: Run) {
    val lost = Score.lost(run.results)
    if (lost.isEmpty()) return
    SectionCard(stringResource(R.string.leaks_title)) {
        for ((c, p) in lost) {
            val through = run.results.count { it.category == c && it.outcome == Outcome.GOT_THROUGH }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(TextReport.categoryName(c)), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(pluralStringResource(R.plurals.leaks_row, p, p, through), style = MaterialTheme.typography.bodySmall,
                    color = if (p >= 5) Bad else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * Pick the blocker. [current] uses the [com.polemarxos.adbait.data.Prefs] encoding
 * ("" = not set, [Blockers.NONE] = none, else a name); [allowAuto] offers "not set".
 */
@Composable
fun BlockerDialog(current: String, allowAuto: Boolean, onSave: (String) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val inspection = LocalInspectionMode.current
    val installed = remember { if (inspection) listOf("AdGuard", "Aspida") else Blockers.installed(context) }
    val others = Blockers.KNOWN.map { it.name }.filterNot { it in installed }
    val known = installed + others
    var pick by remember { mutableStateOf(if (current.isNotBlank() && current != Blockers.NONE && current !in known) OTHER else current) }
    var other by remember { mutableStateOf(if (pick == OTHER) current else "") }

    @Composable
    fun option(value: String, label: String) {
        Row(Modifier.fillMaxWidth().clickable { pick = value }, verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = pick == value, onClick = { pick = value })
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
    }

    @Composable
    fun heading(t: Int) = Text(stringResource(t), style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp, start = 12.dp))

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.blocker_title)) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.blocker_note), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (allowAuto) option("", stringResource(R.string.blocker_auto))
                option(Blockers.NONE, stringResource(R.string.blocker_none))
                if (installed.isNotEmpty()) {
                    heading(R.string.blocker_installed)
                    installed.forEach { option(it, it) }
                }
                heading(R.string.blocker_more)
                others.forEach { option(it, it) }
                option(OTHER, stringResource(R.string.blocker_other))
                if (pick == OTHER) OutlinedTextField(other, { other = it.take(40) }, Modifier.fillMaxWidth(),
                    singleLine = true, label = { Text(stringResource(R.string.blocker_other_hint)) })
            }
        },
        confirmButton = {
            TextButton(enabled = pick != OTHER || other.isNotBlank(), onClick = {
                onSave(if (pick == OTHER) other.trim() else pick)
                onClose()
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } },
    )
}

private const val OTHER = "\u0000other"

@Composable
fun CompareDialog(cmp: Compare, actions: Actions, onClose: () -> Unit) {
    val context = LocalContext.current
    val text = remember(cmp) { CompareReport.build(context, cmp) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.compare_title)) },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                    RunHead(cmp.old, R.string.compare_before, Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
                    RunHead(cmp.new, R.string.compare_after, Modifier.weight(1f))
                }
                Text(stringResource(R.string.compare_points, cmp.scoreChange), Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    color = when { cmp.scoreChange > 0 -> Good; cmp.scoreChange < 0 -> Bad; else -> MaterialTheme.colorScheme.onSurface },
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                HorizontalDivider()
                for (g in cmp.groups) Row(Modifier.fillMaxWidth()) {
                    Text(stringResource(TextReport.categoryName(g.category)), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    val d = if (g.before != null && g.after != null) g.after - g.before else 0
                    Text("${g.before ?: "–"} → ${g.after ?: "–"}", style = MaterialTheme.typography.bodyMedium,
                        color = when { d > 0 -> Good; d < 0 -> Bad; else -> MaterialTheme.colorScheme.onSurfaceVariant })
                }
                HorizontalDivider()
                Text(stringResource(R.string.compare_changed, cmp.changes.size), style = MaterialTheme.typography.titleSmall)
                if (cmp.changes.isEmpty()) Text(stringResource(R.string.compare_same), style = MaterialTheme.typography.bodySmall)
                for (c in cmp.changes) Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text(c.name, style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MaybePill(c.before)
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(14.dp))
                        MaybePill(c.after)
                    }
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { actions.copy(text) }) { Text(stringResource(R.string.copy)) }
                TextButton(onClick = { actions.share(text) }) { Text(stringResource(R.string.share)) }
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun MaybePill(o: Outcome?) {
    if (o == null) Pill(stringResource(R.string.compare_missing), MaterialTheme.colorScheme.surfaceVariant,
        MaterialTheme.colorScheme.onSurfaceVariant)
    else OutcomePill(o)
}

@Composable
private fun RunHead(run: Run, label: Int, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ScoreRing(run.score, 56.dp, 6.dp)
        Text(dateTime(run.time), style = MaterialTheme.typography.bodySmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(run.env.blocker ?: "—", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.width(1.dp))
    }
}

/** Aspida's page on the apps site, in the app's language. */
fun aspidaUrl(language: String) =
    if (language == "el") "https://polemarxos.github.io/app/aspida/" else "https://polemarxos.github.io/en/app/aspida/"

/** Recommends Aspida as the ad blocker for the phone, with a link to it (or a button that opens it). */
@Composable
fun AspidaCard(actions: Actions, installed: Boolean) {
    val language = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
    SectionCard(null) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(androidx.compose.material.icons.Icons.Filled.Shield, null, tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.aspida_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
        Text(stringResource(R.string.aspida_text), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (installed) OutlinedButton(onClick = actions::openAspida) { Text(stringResource(R.string.open_aspida)) }
            else OutlinedButton(onClick = { actions.openUrl(aspidaUrl(language)) }) { Text(stringResource(R.string.get_aspida)) }
        }
    }
}
