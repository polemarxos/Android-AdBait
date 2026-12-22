package com.polemarxos.adbait.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.polemarxos.adbait.R
import com.polemarxos.adbait.core.Run
import com.polemarxos.adbait.data.Prefs

enum class Tab { TEST, ADS, REPORTS, SETTINGS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(actions: Actions, language: String, aspidaInstalled: Boolean, startTab: Tab = Tab.TEST, vpnOverride: Boolean? = null) {
    val settings by Prefs.settings.collectAsState()
    var tab by rememberSaveable(startTab) { mutableStateOf(startTab) }
    var report by remember { mutableStateOf<Pair<Run, Boolean>?>(null) }
    val vpnOn = vpnOverride ?: rememberVpnOn()
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold) }) },
        bottomBar = {
            NavigationBar {
                listOf(
                    Triple(Tab.TEST, Icons.Filled.Speed, R.string.tab_test),
                    Triple(Tab.ADS, Icons.Filled.Campaign, R.string.tab_ads),
                    Triple(Tab.REPORTS, Icons.Filled.Description, R.string.tab_reports),
                    Triple(Tab.SETTINGS, Icons.Filled.Settings, R.string.tab_settings),
                ).forEach { (t, icon, label) ->
                    NavigationBarItem(selected = tab == t, onClick = { tab = t }, icon = { Icon(icon, null) },
                        label = { Text(stringResource(label), maxLines = 1) })
                }
            }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            when (tab) {
                Tab.TEST -> TestScreen(actions, vpnOn, aspidaInstalled) { r, ai -> report = r to ai }
                // The ads only load after the warning was accepted.
                Tab.ADS -> if (settings.warningAccepted) AdsScreen(actions) { r, ai -> report = r to ai }
                Tab.REPORTS -> ReportsScreen(actions) { TestState.view(it); tab = Tab.TEST }
                Tab.SETTINGS -> SettingsScreen(actions, language, aspidaInstalled)
            }
        }
    }
    report?.let { (r, ai) -> ReportDialog(r, actions, ai) { report = null } }
    if (!settings.warningAccepted) WarningDialog()
    UpdateDialog()
}

/** Shown before anything else, and can't be closed without "I understand". */
@Composable
fun WarningDialog() {
    var understood by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        icon = { Icon(Icons.Filled.Warning, null, tint = Bad) },
        title = { Text(stringResource(R.string.warn_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.warn_text), style = MaterialTheme.typography.bodyMedium)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp).clickable { understood = !understood },
                    verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = understood, onCheckedChange = { understood = it })
                    Text(stringResource(R.string.warn_check), fontWeight = FontWeight.Medium)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = understood, onClick = { Prefs.update { it.copy(warningAccepted = true) } }) {
                Text(stringResource(R.string.warn_ok))
            }
        },
    )
}
