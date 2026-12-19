package com.cleanguard.app.tools

import com.cleanguard.app.tools.core.*
import org.junit.Assert.*
import org.junit.Test

class InsightsBackupTest {
    private val normal = AppTraits(true, 1, false, false, false, 10)

    @Test fun suspicion() {
        assertEquals(0, SuspicionRules.score(normal).score)
        assertTrue(SuspicionRules.score(normal.copy(fromStore = false)).score < SuspicionRules.THRESHOLD)
        assertTrue(SuspicionRules.score(normal.copy(fromStore = false, wantsAccessibility = true)).score >= SuspicionRules.THRESHOLD)
    }

    @Test fun frames() {
        val s = frameStats(List(9) { 10_000_000L } + 30_000_000L, 100f)
        assertEquals(2, s.dropped)
        assertEquals(83.3f, s.averageHz, 0.1f)
        assertEquals(6f, s.jitterMs, 0.01f)
        assertEquals(0, frameStats(emptyList(), 60f).frames)
    }

    @Test fun streaks() {
        assertEquals(3, streak(setOf(8, 9, 10), 10))
        assertEquals(2, streak(setOf(8, 9), 10))
        assertEquals(0, streak(setOf(7), 10))
    }

    @Test fun tips() {
        assertTrue(batteryTips(emptyList()).single().startsWith("Data belum"))
        assertTrue(batteryTips(List(5) { BatteryPoint(50, 42f, false) }).single().startsWith("5 dari 5"))
    }

    private val backup = Backup(setOf("a.com"), setOf("b.com"), emptySet(), false, setOf("ADS"), mapOf("ADS" to "https://x/y"), true, 7, true, true, 500, 3, "{\"x\":1}")

    @Test fun backupRoundTrip() {
        assertEquals(backup, BackupCodec.decode(BackupCodec.encode(backup)))
        assertNull(BackupCodec.decode(BackupCodec.encode(backup.copy(riskRules = null))).riskRules)
    }

    @Test fun backupRejectsForeignAndHttp() {
        assertThrows(Exception::class.java) { BackupCodec.decode("{}") }
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(BackupCodec.encode(backup.copy(urls = mapOf("ADS" to "http://x")))) }
    }
}
