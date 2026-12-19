package com.cleanguard.app.tools.core

data class HealthInput(
    val storageFreeFraction: Float,
    /** null = belum pernah dipindai, komponen tidak dihitung. */
    val junkBytes: Long?,
    val ramFreeFraction: Float,
    val batteryTempC: Float,
    val batteryHealthy: Boolean,
    val blockerOn: Boolean,
)

enum class HealthFix { STORAGE, JUNK, RAM, BATTERY, BLOCKER }

data class HealthPart(val label: String, val points: Int, val max: Int, val advice: String?, val fix: HealthFix)
data class HealthResult(val score: Int, val parts: List<HealthPart>)

/**
 * Penyimpanan 35 (penuh bila >= 30% bebas), sampah 20 (0 bila >= 2 GB), RAM 15 (penuh bila >= 35% bebas),
 * baterai 20 (suhu <= 35°C penuh, 0 pada 45°C; status tidak sehat memotong separuh), pemblokir 10.
 * Komponen yang tidak diketahui dikeluarkan lalu skor diskalakan ke 100.
 */
object HealthScore {
    private fun scale(value: Float, max: Int) = (value.coerceIn(0f, 1f) * max).toInt()

    fun compute(i: HealthInput): HealthResult {
        val parts = ArrayList<HealthPart>()
        fun add(label: String, points: Int, max: Int, advice: String, fix: HealthFix) {
            parts += HealthPart(label, points, max, advice.takeIf { points < max }, fix)
        }
        add("Penyimpanan bebas", scale(i.storageFreeFraction / 0.30f, 35), 35, "Cari file besar dan duplikat.", HealthFix.STORAGE)
        if (i.junkBytes != null) {
            add("Sampah menumpuk", scale(1f - i.junkBytes / 2e9f, 20), 20, "Bersihkan item AMAN.", HealthFix.JUNK)
        }
        add("RAM tersedia", scale(i.ramFreeFraction / 0.35f, 15), 15, "Tinjau aplikasi yang jarang dipakai.", HealthFix.RAM)
        var battery = scale((45f - i.batteryTempC) / 10f, 20)
        if (!i.batteryHealthy) battery /= 2
        add("Baterai", battery, 20, "Dinginkan perangkat; hindari mengisi sambil bermain.", HealthFix.BATTERY)
        add("Pemblokir iklan", if (i.blockerOn) 10 else 0, 10, "Nyalakan pemblokir.", HealthFix.BLOCKER)
        val score = parts.sumOf { it.points } * 100 / parts.sumOf { it.max }
        return HealthResult(score, parts)
    }
}
