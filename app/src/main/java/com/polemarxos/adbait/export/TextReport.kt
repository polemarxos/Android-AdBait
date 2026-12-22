package com.polemarxos.adbait.export

import android.content.Context
import com.polemarxos.adbait.R
import com.polemarxos.adbait.core.Category
import com.polemarxos.adbait.core.Fix
import com.polemarxos.adbait.core.Outcome
import com.polemarxos.adbait.core.Run
import com.polemarxos.adbait.core.Score
import java.text.DateFormat
import java.util.Date

/** The plain-text report: readable on its own, easy to paste into a chat or an issue. */
object TextReport {
    fun categoryName(c: Category) = when (c) {
        Category.AD_NETWORKS -> R.string.cat_ad_networks
        Category.TRACKERS -> R.string.cat_trackers
        Category.APP_ADS -> R.string.cat_app_ads
        Category.WEB_ADS -> R.string.cat_web_ads
        Category.BYPASS -> R.string.cat_bypass
        Category.HIDDEN -> R.string.cat_hidden
        Category.TELEMETRY -> R.string.cat_telemetry
        Category.HTTPS_ONLY -> R.string.cat_https_only
    }

    fun categoryDesc(c: Category) = when (c) {
        Category.AD_NETWORKS -> R.string.cat_ad_networks_desc
        Category.TRACKERS -> R.string.cat_trackers_desc
        Category.APP_ADS -> R.string.cat_app_ads_desc
        Category.WEB_ADS -> R.string.cat_web_ads_desc
        Category.BYPASS -> R.string.cat_bypass_desc
        Category.HIDDEN -> R.string.cat_hidden_desc
        Category.TELEMETRY -> R.string.cat_telemetry_desc
        Category.HTTPS_ONLY -> R.string.cat_https_only_desc
    }

    fun gradeName(g: Score.Grade) = when (g) {
        Score.Grade.EXCELLENT -> R.string.grade_excellent
        Score.Grade.GOOD -> R.string.grade_good
        Score.Grade.FAIR -> R.string.grade_fair
        Score.Grade.POOR -> R.string.grade_poor
    }

    fun fixText(f: Fix) = when (f) {
        Fix.ADD_LISTS -> R.string.fix_add_lists
        Fix.BLOCK_DOH -> R.string.fix_block_doh
        Fix.BLOCK_PLAIN_DNS -> R.string.fix_block_plain_dns
        Fix.BLOCK_DOT -> R.string.fix_block_dot
        Fix.ROUTE_IPV6 -> R.string.fix_route_ipv6
        Fix.BLOCK_QUIC -> R.string.fix_block_quic
        Fix.NO_BYPASS -> R.string.fix_no_bypass
        Fix.CLEARTEXT -> R.string.fix_cleartext
        Fix.HTTPS_FILTERING -> R.string.fix_https_filtering
        Fix.APP_SDK -> R.string.fix_app_sdk
        Fix.WEBVIEW -> R.string.fix_webview
        Fix.CNAME -> R.string.fix_cname
        Fix.WHOLE_DOMAIN -> R.string.fix_whole_domain
        Fix.TELEMETRY -> R.string.fix_telemetry
    }

    fun build(context: Context, run: Run): String {
        val s: (Int) -> String = { context.getString(it) }
        val locale = context.resources.configuration.locales[0]
        val sb = StringBuilder()
        val env = run.env
        sb.appendLine(s(R.string.report_title))
        sb.appendLine("=".repeat(30))
        sb.appendLine("${s(R.string.report_date)}: ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(run.time))}")
        sb.appendLine("${s(R.string.report_app)}: ${s(R.string.app_name)} ${env.appVersion}")
        sb.appendLine("${s(R.string.report_phone)}: ${env.phone}, ${env.android}")
        sb.appendLine("${s(R.string.report_blocker)}: ${env.blocker ?: s(R.string.report_blocker_none)}")
        sb.appendLine("${s(R.string.report_vpn)}: ${s(if (env.vpn) R.string.report_on else R.string.report_off)}")
        sb.appendLine("${s(R.string.report_pdns)}: ${env.privateDns ?: s(R.string.report_off)}")
        sb.appendLine("${s(R.string.report_https)}: ${env.httpsFilter ?: s(R.string.report_https_none)}")
        env.aspida?.let { sb.appendLine("${s(R.string.report_aspida)}: $it") }
        sb.appendLine()
        val score = run.score
        sb.appendLine(context.getString(R.string.report_score, score, s(gradeName(Score.grade(score)))))
        val lost = Score.lost(run.results)
        if (lost.isNotEmpty()) {
            sb.appendLine("${s(R.string.report_leaks)}:")
            for ((c, p) in lost) sb.appendLine("  −$p ${s(categoryName(c))}")
        }
        sb.appendLine()
        sb.appendLine(s(R.string.report_legend))

        for (c in Category.entries) {
            val list = run.results.filter { it.category == c }
            if (list.isEmpty()) continue
            val counted = list.filter { it.outcome != Outcome.SKIPPED }
            val blocked = counted.count { it.outcome == Outcome.BLOCKED }
            val cs = Score.category(run.results, c)
            sb.appendLine()
            sb.append("■ ${s(categoryName(c))}: ")
            sb.appendLine(if (cs == null) s(R.string.all_skipped) else "${context.getString(R.string.blocked_count, blocked, counted.size)} — $cs/100")
            for (r in list) {
                val mark = when (r.outcome) {
                    Outcome.BLOCKED -> "✔"
                    Outcome.GOT_THROUGH -> "✘"
                    Outcome.SKIPPED -> "–"
                }
                sb.appendLine("  $mark ${r.name} (${r.target}) — ${r.detail}")
            }
        }

        sb.appendLine()
        sb.appendLine("■ ${s(R.string.report_fix_title)}")
        val fixes = run.results.filter { it.outcome == Outcome.GOT_THROUGH }.map { it.fix }.distinct()
        if (!env.vpn) sb.appendLine("• ${s(R.string.report_no_vpn)}")
        if (fixes.isEmpty()) sb.appendLine("• ${s(R.string.report_all_good)}")
        for (f in fixes) {
            val names = run.results.filter { it.outcome == Outcome.GOT_THROUGH && it.fix == f }.joinToString(", ") { it.name }
            sb.appendLine("• ${s(fixText(f))}")
            sb.appendLine("  → $names")
        }
        sb.appendLine()
        sb.appendLine("⚠ ${s(R.string.warn_short)}")
        return sb.toString()
    }
}
