package com.cleanguard.app.adblock.core

data class StatKey(val day: Long, val hour: Int, val pkg: String, val category: String)
data class StatRow(val day: Long, val hour: Int, val pkg: String, val category: String, val blocked: Int)

data class StatSummary(
    val total: Int,
    val hourly: List<Int>,
    val perApp: List<Pair<String, Int>>,
    val perCategory: List<Pair<String, Int>>,
)

/** Penghitung di memori; dikuras berkala ke database. Aman dipakai lintas thread. */
class StatsBuffer {
    private val counts = HashMap<StatKey, Int>()

    @Synchronized
    fun add(day: Long, hour: Int, pkg: String, category: Category) {
        val k = StatKey(day, hour, pkg, category.name)
        counts[k] = (counts[k] ?: 0) + 1
    }

    @Synchronized
    fun drain(): List<StatRow> {
        val out = counts.map { (k, v) -> StatRow(k.day, k.hour, k.pkg, k.category, v) }
        counts.clear()
        return out
    }
}

fun summarize(rows: List<StatRow>): StatSummary {
    val hourly = IntArray(24)
    rows.forEach { if (it.hour in 0..23) hourly[it.hour] += it.blocked }
    fun group(key: (StatRow) -> String) = rows.groupBy(key)
        .map { (k, v) -> k to v.sumOf { it.blocked } }
        .sortedByDescending { it.second }
    return StatSummary(rows.sumOf { it.blocked }, hourly.toList(), group { it.pkg }, group { it.category })
}
