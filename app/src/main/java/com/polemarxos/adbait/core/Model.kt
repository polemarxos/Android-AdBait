package com.polemarxos.adbait.core

import org.json.JSONArray
import org.json.JSONObject

/** The groups of the test. [share] = how much of the total score the group is worth. */
enum class Category(val share: Int) {
    AD_NETWORKS(20),
    TRACKERS(15),
    APP_ADS(10),
    WEB_ADS(10),
    BYPASS(20),
    /** Ad and tracker servers under other names: CNAME cloaking and random sub-names. */
    HIDDEN(10),
    /** What the phone itself sends to its maker. */
    TELEMETRY(10),
    /** Only tested (and shown) when HTTPS filtering was seen: nothing else can block these without breaking apps. */
    HTTPS_ONLY(5),
}

enum class Outcome { BLOCKED, GOT_THROUGH, SKIPPED }

/** What to tell the user when a test got through. */
enum class Fix {
    ADD_LISTS, BLOCK_DOH, BLOCK_PLAIN_DNS, BLOCK_DOT, ROUTE_IPV6, BLOCK_QUIC,
    NO_BYPASS, CLEARTEXT, HTTPS_FILTERING, APP_SDK, WEBVIEW, CNAME, WHOLE_DOMAIN, TELEMETRY
}

data class TestResult(
    val id: String,
    val category: Category,
    val name: String,
    val target: String,
    val outcome: Outcome,
    /** Short, language-neutral detail: "0.0.0.0", "HTTP 200 · 142.250.1.1", "timeout"… */
    val detail: String,
    val ms: Long = 0,
    val weight: Int = 1,
    val fix: Fix = Fix.ADD_LISTS,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("c", category.name).put("n", name).put("t", target)
        .put("o", outcome.name).put("d", detail).put("ms", ms).put("w", weight).put("f", fix.name)

    companion object {
        fun fromJson(o: JSONObject) = TestResult(
            o.getString("id"), Category.valueOf(o.getString("c")), o.getString("n"), o.optString("t"),
            Outcome.valueOf(o.getString("o")), o.optString("d"), o.optLong("ms"), o.optInt("w", 1),
            runCatching { Fix.valueOf(o.optString("f")) }.getOrDefault(Fix.ADD_LISTS),
        )
    }
}

/** Phone and network facts shown at the top of the report. */
data class Environment(
    val phone: String = "",
    val android: String = "",
    val appVersion: String = "",
    val vpn: Boolean = false,
    val privateDns: String? = null,
    /** Issuer of the certificate that a user-installed CA signed, i.e. HTTPS filtering was seen. */
    val httpsFilter: String? = null,
    val aspida: String? = null,
    /** The blocker that was tested: the user's pick, or the one named by the HTTPS-filtering certificate. */
    val blocker: String? = null,
) {
    fun toJson(): JSONObject = JSONObject().put("phone", phone).put("android", android).put("app", appVersion)
        .put("vpn", vpn).put("pdns", privateDns ?: "").put("https", httpsFilter ?: "").put("aspida", aspida ?: "")
        .put("blocker", blocker ?: "")

    companion object {
        fun fromJson(o: JSONObject) = Environment(
            o.optString("phone"), o.optString("android"), o.optString("app"), o.optBoolean("vpn"),
            o.optString("pdns").ifBlank { null }, o.optString("https").ifBlank { null }, o.optString("aspida").ifBlank { null },
            o.optString("blocker").ifBlank { null },
        )
    }
}

data class Run(
    val time: Long,
    val env: Environment,
    val results: List<TestResult>,
) {
    val score: Int get() = Score.total(results)

    fun toJson(): JSONObject = JSONObject().put("time", time).put("env", env.toJson())
        .put("results", JSONArray().apply { results.forEach { put(it.toJson()) } })

    companion object {
        fun fromJson(o: JSONObject): Run {
            val a = o.getJSONArray("results")
            return Run(o.getLong("time"), Environment.fromJson(o.getJSONObject("env")),
                (0 until a.length()).map { TestResult.fromJson(a.getJSONObject(it)) })
        }
    }
}

object Score {
    enum class Grade { EXCELLENT, GOOD, FAIR, POOR }

    /** 0..100 for one group, or null when every test of it was skipped. */
    fun category(results: List<TestResult>, c: Category): Int? {
        val counted = results.filter { it.category == c && it.outcome != Outcome.SKIPPED }
        val total = counted.sumOf { it.weight }
        if (total == 0) return null
        val blocked = counted.filter { it.outcome == Outcome.BLOCKED }.sumOf { it.weight }
        return Math.round(blocked * 100.0 / total).toInt()
    }

    /** Weighted average of the groups; skipped groups don't count. */
    fun total(results: List<TestResult>): Int {
        var sum = 0.0
        var shares = 0
        for (c in Category.entries) {
            val s = category(results, c) ?: continue
            sum += s * c.share
            shares += c.share
        }
        return if (shares == 0) 0 else Math.round(sum / shares).toInt()
    }

    /**
     * How many points of the total score each group lost, biggest first (only groups that lost points).
     * The numbers add up to about 100 minus the score.
     */
    fun lost(results: List<TestResult>): List<Pair<Category, Int>> {
        val scored = Category.entries.mapNotNull { c -> category(results, c)?.let { c to it } }
        val shares = scored.sumOf { it.first.share }
        if (shares == 0) return emptyList()
        return scored.map { (c, s) -> c to Math.round((100 - s) * c.share.toDouble() / shares).toInt() }
            .filter { it.second > 0 }.sortedByDescending { it.second }
    }

    fun grade(score: Int) = when {
        score >= 90 -> Grade.EXCELLENT
        score >= 70 -> Grade.GOOD
        score >= 50 -> Grade.FAIR
        else -> Grade.POOR
    }
}
