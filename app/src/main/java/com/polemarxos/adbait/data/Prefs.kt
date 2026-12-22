package com.polemarxos.adbait.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val autoUpdate: Boolean = true,
    /** The user has read the "don't trust these ads" warning. */
    val warningAccepted: Boolean = false,
    /** The blocker the user says they test: "" = not set, [Blockers.NONE] = none. */
    val blocker: String = "",
)

object Prefs {
    private var sp: SharedPreferences? = null
    private val state = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = state

    @Synchronized
    fun init(context: Context) {
        if (sp != null) return
        val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        sp = p
        state.value = Settings(
            theme = runCatching { ThemeMode.valueOf(p.getString("theme", "SYSTEM")!!) }.getOrDefault(ThemeMode.SYSTEM),
            autoUpdate = p.getBoolean("autoUpdate", true),
            warningAccepted = p.getBoolean("warningAccepted", false),
            blocker = p.getString("blocker", "") ?: "",
        )
    }

    fun current(): Settings = state.value

    fun update(change: (Settings) -> Settings) {
        val s = change(state.value)
        state.value = s
        sp?.edit()
            ?.putString("theme", s.theme.name)
            ?.putBoolean("autoUpdate", s.autoUpdate)
            ?.putBoolean("warningAccepted", s.warningAccepted)
            ?.putString("blocker", s.blocker)
            ?.apply()
    }

    fun lastUpdateCheck(): Long = sp?.getLong("lastUpdateCheck", 0) ?: 0
    fun setLastUpdateCheck(t: Long) { sp?.edit()?.putLong("lastUpdateCheck", t)?.apply() }

    fun setForTest(s: Settings) { state.value = s }
}
