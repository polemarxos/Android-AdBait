package com.polemarxos.adbait.ui

import androidx.compose.foundation.clickable
import com.polemarxos.adbait.data.Blockers
import com.polemarxos.adbait.core.Compare
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.polemarxos.adbait.R
import com.polemarxos.adbait.core.Run
import com.polemarxos.adbait.core.Score
import com.polemarxos.adbait.data.History
import com.polemarxos.adbait.export.AiReport
import com.polemarxos.adbait.export.TextReport

@Composable
fun ReportsScreen(actions: Actions, onOpen: (Run) -> Unit) {
    val runs by History.runs.collectAsState()
    var askClear by remember { mutableStateOf(false) }
    var comparing by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(listOf<Long>()) }
    var compare by remember { mutableStateOf<Compare?>(null) }
    var editing by remember { mutableStateOf<Run?>(null) }
    if (runs.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.reports_empty), style = MaterialTheme.typography.bodyLarge)
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            if (comparing) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.compare_pick), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { comparing = false; picked = emptyList() }) { Text(stringResource(R.string.cancel)) }
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(enabled = runs.size >= 2, onClick = { comparing = true; picked = emptyList() }) {
                        Icon(Icons.AutoMirrored.Filled.CompareArrows, null, Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(stringResource(R.string.compare))
                    }
                    TextButton(onClick = { askClear = true }) { Text(stringResource(R.string.delete_all)) }
                }
            }
        }
        items(runs, key = { it.time }) { run ->
            val selected = run.time in picked
            SectionCard(null, Modifier.clickable {
                if (!comparing) onOpen(run)
                else {
                    picked = if (selected) picked - run.time else picked + run.time
                    if (picked.size == 2) {
                        val (a, b) = runs.filter { it.time in picked }
                        compare = Compare(a, b)
                        comparing = false
                        picked = emptyList()
                    }
                }
            }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (comparing) Checkbox(checked = selected, onCheckedChange = null)
                    ScoreRing(run.score, 56.dp, 6.dp)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(TextReport.gradeName(Score.grade(run.score))), style = MaterialTheme.typography.titleMedium,
                            color = scoreColor(run.score))
                        Text(dateTime(run.time), style = MaterialTheme.typography.bodySmall)
                        Text(run.env.blocker ?: stringResource(R.string.blocker_not_set), style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (run.env.blocker != null) FontWeight.Medium else FontWeight.Normal)
                        Text("${stringResource(R.string.report_vpn)}: ${stringResource(if (run.env.vpn) R.string.report_on else R.string.report_off)}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!comparing) Column {
                        IconButton(onClick = { editing = run }) {
                            Icon(Icons.Filled.Edit, stringResource(R.string.edit_blocker))
                        }
                        IconButton(onClick = { History.delete(run); TestState.deleted(run) }) {
                            Icon(Icons.Filled.DeleteOutline, stringResource(R.string.delete))
                        }
                    }
                }
            }
        }
    }
    if (askClear) AlertDialog(
        onDismissRequest = { askClear = false },
        title = { Text(stringResource(R.string.delete_all_q)) },
        confirmButton = { TextButton(onClick = { History.clear(); TestState.back(); askClear = false }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = { askClear = false }) { Text(stringResource(R.string.cancel)) } },
    )
    editing?.let { run ->
        BlockerDialog(run.env.blocker ?: Blockers.NONE, allowAuto = false, onSave = { v ->
            val changed = run.copy(env = run.env.copy(blocker = v.takeUnless { it == Blockers.NONE || it.isBlank() }))
            History.update(changed)
            TestState.changed(changed)
        }, onClose = { editing = null })
    }
    compare?.let { CompareDialog(it, actions) { compare = null } }
}

@Composable
fun ReportDialog(run: Run, actions: Actions, startAi: Boolean = false, onClose: () -> Unit) {
    val context = LocalContext.current
    var ai by remember(run) { mutableStateOf(startAi) }
    val text = remember(run, ai) { if (ai) AiReport.build(context, run) else TextReport.build(context, run) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(if (ai) R.string.report_ai else R.string.show_report)) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !ai, onClick = { ai = false }, label = { Text(stringResource(R.string.show_report)) })
                    FilterChip(selected = ai, onClick = { ai = true }, label = { Text(stringResource(R.string.report_ai)) })
                }
                if (ai) Text(stringResource(R.string.report_ai_hint), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 6.dp))
                SelectionContainer {
                    Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                        Text(text, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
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
