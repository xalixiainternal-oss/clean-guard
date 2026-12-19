package com.cleanguard.app.adblock

import com.cleanguard.app.adblock.core.*
import org.junit.Assert.*
import org.junit.Test

class ScheduleStatsTest {
    @Test fun disabledIsAlwaysActive() = assertTrue(ActiveWindow().isActive(1, 0))

    @Test fun sameDayWindow() {
        val w = ActiveWindow(true, setOf(1), 480, 600)
        assertTrue(w.isActive(1, 480))
        assertFalse(w.isActive(1, 600))
        assertFalse(w.isActive(2, 500))
    }

    @Test fun overMidnightBelongsToStartDay() {
        val w = ActiveWindow(true, setOf(7), 22 * 60, 6 * 60) // Minggu malam
        assertTrue(w.isActive(7, 23 * 60))
        assertTrue(w.isActive(1, 5 * 60)) // Senin dini hari
        assertFalse(w.isActive(7, 5 * 60))
        assertFalse(w.isActive(1, 23 * 60))
    }

    @Test fun equalTimesMeansAllDay() = assertTrue(ActiveWindow(true, setOf(3), 100, 100).isActive(3, 0))

    @Test fun aggregation() {
        val b = StatsBuffer()
        repeat(3) { b.add(10, 1, "a", Category.ADS) }
        b.add(10, 2, "b", Category.TRACKER)
        val s = summarize(b.drain())
        assertEquals(4, s.total)
        assertEquals(3, s.hourly[1])
        assertEquals("a" to 3, s.perApp.first())
        assertEquals("ADS" to 3, s.perCategory.first())
        assertTrue(b.drain().isEmpty())
    }
}
