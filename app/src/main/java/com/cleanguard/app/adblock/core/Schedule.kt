package com.cleanguard.app.adblock.core

/**
 * Jadwal aktif. [days]: 1 = Senin ... 7 = Minggu (hari saat jendela DIMULAI).
 * start == end berarti sepanjang hari pada hari terpilih. end < start berarti melewati tengah malam.
 */
data class ActiveWindow(
    val enabled: Boolean = false,
    val days: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    val startMinute: Int = 8 * 60,
    val endMinute: Int = 22 * 60,
) {
    fun isActive(day: Int, minute: Int): Boolean {
        if (!enabled) return true
        return when {
            startMinute == endMinute -> day in days
            startMinute < endMinute -> day in days && minute >= startMinute && minute < endMinute
            else -> (day in days && minute >= startMinute) || (previous(day) in days && minute < endMinute)
        }
    }

    private fun previous(day: Int) = if (day == 1) 7 else day - 1
}
