package com.polemarxos.adbait.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.polemarxos.adbait.BuildConfig
import com.polemarxos.adbait.R
import com.polemarxos.adbait.data.DebugLog
import com.polemarxos.adbait.data.Prefs
import com.polemarxos.adbait.data.ThemeMode
import com.polemarxos.adbait.update.Updater

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun SettingsScreen(actions: Actions, language: String, aspidaInstalled: Boolean = false) {
    val s by Prefs.settings.collectAsState()
    var log by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionCard(stringResource(R.string.theme)) {
            Choice(stringResource(R.string.theme_system), s.theme == ThemeMode.SYSTEM) { Prefs.update { it.copy(theme = ThemeMode.SYSTEM) } }
            Choice(stringResource(R.string.theme_light), s.theme == ThemeMode.LIGHT) { Prefs.update { it.copy(theme = ThemeMode.LIGHT) } }
            Choice(stringResource(R.string.theme_dark), s.theme == ThemeMode.DARK) { Prefs.update { it.copy(theme = ThemeMode.DARK) } }
        }
        SectionCard(stringResource(R.string.language)) {
            Choice(stringResource(R.string.lang_system), language.isEmpty()) { actions.setLanguage("") }
            Choice("Ελληνικά", language == "el") { actions.setLanguage("el") }
            Choice("English", language == "en") { actions.setLanguage("en") }
        }
        SectionCard(stringResource(R.string.updates)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.auto_update), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = s.autoUpdate, onCheckedChange = { v -> Prefs.update { it.copy(autoUpdate = v) } })
            }
            OutlinedButton(onClick = actions::checkUpdates) { Text(stringResource(R.string.check_updates)) }
        }
        AspidaCard(actions, aspidaInstalled)
        SectionCard(stringResource(R.string.about)) {
            Text(stringResource(R.string.version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.about_text), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = { actions.openUrl("https://polemarxos.github.io/adbait/") }) { Text(stringResource(R.string.web_test)) }
            TextButton(onClick = { actions.openUrl("https://polemarxos.github.io") }) { Text(stringResource(R.string.website)) }
            TextButton(onClick = { actions.openUrl("https://github.com/${Updater.REPO}") }) { Text(stringResource(R.string.source_code)) }
            OutlinedButton(onClick = { Prefs.update { it.copy(warningAccepted = false) } }) { Text(stringResource(R.string.show_warning)) }
            OutlinedButton(onClick = { log = DebugLog.text() }) { Text(stringResource(R.string.error_log)) }
        }
    }
    log?.let { text ->
        AlertDialog(
            onDismissRequest = { log = null },
            title = { Text(stringResource(R.string.error_log)) },
            text = {
                SelectionContainer {
                    Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                        Text(text.ifBlank { stringResource(R.string.log_empty) }, fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = { actions.copy(text) }) { Text(stringResource(R.string.copy)) }
                    TextButton(onClick = { actions.share(text) }) { Text(stringResource(R.string.share)) }
                    TextButton(onClick = { DebugLog.clear(); log = "" }) { Text(stringResource(R.string.clear)) }
                }
            },
            dismissButton = { TextButton(onClick = { log = null }) { Text(stringResource(R.string.close)) } },
        )
    }
}
