package com.polemarxos.adbait.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.polemarxos.adbait.core.Run
import com.polemarxos.adbait.data.DebugLog
import com.polemarxos.adbait.data.History
import com.polemarxos.adbait.net.Runner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Things the screens ask the activity to do. */
interface Actions {
    fun share(text: String)
    fun copy(text: String)
    fun openUrl(url: String)
    fun setLanguage(tag: String)
    fun checkUpdates()
    fun openAspida()
    fun showFullScreenAd(rewarded: Boolean, onFailed: (String) -> Unit)
}

/** The running test lives here, so it keeps going when the screen rotates or the tab changes. */
object TestState {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    var running by mutableStateOf(false)
        private set
    var progress by mutableStateOf<Runner.Progress?>(null)
        private set
    var offline by mutableStateOf(false)
        private set
    /** The run shown on the Test tab (the newest, or the one just finished). */
    var shown by mutableStateOf<Run?>(null)
    /** True while an older report from the Reports tab is open on the Test and Ads tabs. */
    var viewing by mutableStateOf(false)
        private set

    fun view(run: Run) {
        shown = run
        viewing = true
    }

    /** Back to the newest run. */
    fun back() {
        shown = History.runs.value.firstOrNull()
        viewing = false
    }

    /** Keeps the open run in step after the user edited it (or its blocker). */
    fun changed(run: Run) {
        if (shown?.time == run.time) shown = run
    }

    fun deleted(run: Run) {
        if (shown?.time == run.time) back()
    }

    fun start(context: Context) {
        if (running) return
        running = true
        viewing = false
        shown = History.runs.value.firstOrNull()
        offline = false
        progress = null
        val app = context.applicationContext
        scope.launch {
            try {
                when (val r = Runner.run(app) { p -> scope.launch { progress = p } }) {
                    Runner.Result.Offline -> offline = true
                    is Runner.Result.Done -> {
                        History.add(r.run)
                        shown = r.run
                    }
                }
            } catch (e: Exception) {
                DebugLog.error("Test failed", e)
            } finally {
                running = false
                progress = null
            }
        }
    }
}
