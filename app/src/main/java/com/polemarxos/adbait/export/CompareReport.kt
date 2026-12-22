package com.polemarxos.adbait.export

import android.content.Context
import com.polemarxos.adbait.R
import com.polemarxos.adbait.core.Compare
import com.polemarxos.adbait.core.Outcome
import com.polemarxos.adbait.core.Run
import java.text.DateFormat
import java.util.Date

/** Plain-text comparison of two runs, for copy and share. */
object CompareReport {
    fun mark(o: Outcome?) = when (o) {
        Outcome.BLOCKED -> "✔"
        Outcome.GOT_THROUGH -> "✘"
        Outcome.SKIPPED -> "–"
        null -> "∅"
    }

    fun build(context: Context, cmp: Compare): String {
        val s: (Int) -> String = { context.getString(it) }
        val locale = context.resources.configuration.locales[0]
        val df = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
        fun head(label: Int, r: Run) = "${s(label)}: ${df.format(Date(r.time))} — ${r.score}/100 — " +
            "${s(R.string.report_blocker)}: ${r.env.blocker ?: s(R.string.report_blocker_none)}"
        val sb = StringBuilder()
        sb.appendLine(s(R.string.compare_report_title))
        sb.appendLine("=".repeat(30))
        sb.appendLine(head(R.string.compare_before, cmp.old))
        sb.appendLine(head(R.string.compare_after, cmp.new))
        sb.appendLine(context.getString(R.string.compare_points, cmp.scoreChange))
        sb.appendLine()
        for (g in cmp.groups) {
            val d = if (g.before != null && g.after != null && g.after != g.before) "  (${"%+d".format(g.after - g.before)})" else ""
            sb.appendLine("■ ${s(TextReport.categoryName(g.category))}: ${g.before ?: "–"} → ${g.after ?: "–"}$d")
        }
        sb.appendLine()
        sb.appendLine(context.getString(R.string.compare_changed, cmp.changes.size))
        if (cmp.changes.isEmpty()) sb.appendLine(s(R.string.compare_same))
        for (c in cmp.changes) sb.appendLine("  ${mark(c.before)} → ${mark(c.after)}  ${c.name} (${c.target})")
        sb.appendLine()
        sb.appendLine("${s(R.string.report_legend)}   ∅ ${s(R.string.compare_missing)}")
        return sb.toString()
    }
}
