package com.polemarxos.adbait.core

/** What changed between two test runs. [old] is always the earlier run. */
class Compare(a: Run, b: Run) {
    val old: Run = if (a.time <= b.time) a else b
    val new: Run = if (a.time <= b.time) b else a

    data class Change(val id: String, val category: Category, val name: String, val target: String,
                      val before: Outcome?, val after: Outcome?)

    data class Group(val category: Category, val before: Int?, val after: Int?)

    /** Group scores side by side, only groups that at least one run tested. */
    val groups: List<Group> = Category.entries.mapNotNull { c ->
        val b = Score.category(old.results, c)
        val a = Score.category(new.results, c)
        if (b == null && a == null) null else Group(c, b, a)
    }

    /** Tests whose outcome differs (also tests that only one run had), in test order. */
    val changes: List<Change> = run {
        val before = old.results.associateBy { it.id }
        val after = new.results.associateBy { it.id }
        val ids = (new.results.map { it.id } + old.results.map { it.id }).distinct()
        ids.mapNotNull { id ->
            val o = before[id]
            val n = after[id]
            if (o?.outcome == n?.outcome) return@mapNotNull null
            val r = n ?: o!!
            Change(id, r.category, r.name, r.target, o?.outcome, n?.outcome)
        }.sortedBy { it.category.ordinal }
    }

    val scoreChange: Int get() = new.score - old.score
}
