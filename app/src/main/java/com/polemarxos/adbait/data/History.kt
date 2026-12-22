package com.polemarxos.adbait.data

import android.content.Context
import com.polemarxos.adbait.core.Run
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import java.io.File

/** The last [MAX] test runs, newest first, in filesDir/history.json (written once per test). */
object History {
    const val MAX = 20
    private var file: File? = null
    private val state = MutableStateFlow<List<Run>>(emptyList())
    val runs: StateFlow<List<Run>> = state

    @Synchronized
    fun init(context: Context) {
        if (file != null) return
        val f = File(context.filesDir, "history.json")
        file = f
        state.value = runCatching {
            val a = JSONArray(f.readText())
            (0 until a.length()).mapNotNull { runCatching { Run.fromJson(a.getJSONObject(it)) }.getOrNull() }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun add(run: Run) {
        state.value = (listOf(run) + state.value).take(MAX)
        save()
    }

    @Synchronized
    fun delete(run: Run) {
        state.value = state.value.filterNot { it.time == run.time }
        save()
    }

    /** Replaces the run with the same time (e.g. after the user changed its blocker). */
    @Synchronized
    fun update(run: Run) {
        state.value = state.value.map { if (it.time == run.time) run else it }
        save()
    }

    @Synchronized
    fun clear() {
        state.value = emptyList()
        save()
    }

    private fun save() {
        val a = JSONArray().apply { state.value.forEach { put(it.toJson()) } }
        file?.let { f -> runCatching { f.writeText(a.toString()) }.onFailure { DebugLog.error("History save", it) } }
    }

    fun setForTest(list: List<Run>) { state.value = list }
}
