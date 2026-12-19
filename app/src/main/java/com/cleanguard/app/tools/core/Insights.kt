package com.cleanguard.app.tools.core

import kotlin.math.roundToInt
import kotlin.math.sqrt

data class AppTraits(
    val fromStore: Boolean,
    val sensitiveGranted: Int,
    val wantsAccessibility: Boolean,
    val wantsOverlay: Boolean,
    val wantsInstall: Boolean,
    val daysSinceUpdate: Long,
)

data class Suspicion(val score: Int, val reasons: List<String>)

/** Heuristik, BUKAN antivirus. Aplikasi ditampilkan bila skor >= [THRESHOLD]. */
object SuspicionRules {
    const val THRESHOLD = 3

    fun score(t: AppTraits): Suspicion {
        var s = 0
        val why = ArrayList<String>()
        fun add(points: Int, reason: String) { s += points; why += reason }
        if (!t.fromStore) add(2, "Dipasang bukan dari toko aplikasi yang dikenal")
        if (t.wantsAccessibility) add(2, "Meminta layanan aksesibilitas")
        if (t.wantsOverlay) add(1, "Meminta tampil di atas aplikasi lain")
        if (t.wantsInstall) add(1, "Bisa meminta memasang aplikasi lain")
        if (t.sensitiveGranted >= 4) add(2, "Punya ${t.sensitiveGranted} kelompok izin sensitif")
        if (t.daysSinceUpdate > 365) add(1, "Tidak diperbarui lebih dari setahun")
        return Suspicion(s, why)
    }
}

data class FrameStats(val averageHz: Float, val jitterMs: Float, val dropped: Int, val frames: Int)

fun frameStats(deltasNanos: List<Long>, nominalHz: Float): FrameStats {
    if (deltasNanos.isEmpty() || nominalHz <= 0f) return FrameStats(0f, 0f, 0, 0)
    val mean = deltasNanos.average()
    val variance = deltasNanos.sumOf { (it - mean) * (it - mean) } / deltasNanos.size
    val period = 1e9 / nominalHz
    val dropped = deltasNanos.sumOf { ((it / period).roundToInt() - 1).coerceAtLeast(0) }
    return FrameStats((1e9 / mean).toFloat(), (sqrt(variance) / 1e6).toFloat(), dropped, deltasNanos.size)
}

/** Hari beruntun yang berakhir hari ini atau kemarin. */
fun streak(days: Set<Long>, today: Long): Int {
    var d = if (today in days) today else today - 1
    var n = 0
    while (d in days) { n++; d-- }
    return n
}

data class BatteryPoint(val level: Int, val tempC: Float, val charging: Boolean)

fun batteryTips(points: List<BatteryPoint>): List<String> {
    if (points.size < 4) return listOf("Data belum cukup. Biarkan perekaman berjalan beberapa jam.")
    val tips = ArrayList<String>()
    val hot = points.count { it.tempC >= 40f }
    if (hot > 0) tips += "$hot dari ${points.size} sampel bersuhu 40°C atau lebih. Hindari panas dan bermain sambil mengisi."
    if (points.count { it.charging && it.level >= 95 } > points.size / 4) tips += "Sering terisi penuh dalam keadaan tersambung. Cabut lebih awal bila bisa."
    if (points.count { !it.charging && it.level <= 15 } > points.size / 10) tips += "Sering turun di bawah 15%. Isi sedikit lebih awal."
    return tips.ifEmpty { listOf("Tidak ada pola yang perlu dikhawatirkan pada data ini.") }
}
