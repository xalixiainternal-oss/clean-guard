package com.cleanguard.app

import com.cleanguard.app.data.quarantine.FileMover
import com.cleanguard.app.data.quarantine.Quarantine
import com.cleanguard.app.util.formatRemaining
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileMoverTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun movesFileAndKeepsContent() {
        val src = tmp.newFile("a.txt").apply { writeText("halo") }
        val dest = File(tmp.root, "q/1_a.txt")
        assertTrue(FileMover.move(src, dest))
        assertFalse(src.exists())
        assertEquals("halo", dest.readText())
    }

    @Test fun movesDirectoryRecursively() {
        val dir = tmp.newFolder("d")
        File(dir, "x").writeText("1")
        File(dir, "sub").mkdirs()
        File(dir, "sub/y").writeText("2")
        val dest = File(tmp.root, "q/d")
        assertTrue(FileMover.move(dir, dest))
        assertFalse(dir.exists())
        assertEquals("2", File(dest, "sub/y").readText())
    }

    @Test fun uniqueDestAvoidsOverwrite() {
        val f = tmp.newFile("foto.jpg")
        assertEquals("foto (dipulihkan 1).jpg", FileMover.uniqueDest(f).name)
        File(tmp.root, "foto (dipulihkan 1).jpg").writeText("x")
        assertEquals("foto (dipulihkan 2).jpg", FileMover.uniqueDest(f).name)
        val missing = File(tmp.root, "baru.jpg")
        assertEquals(missing, FileMover.uniqueDest(missing))
    }

    @Test fun moveFailsWhenSourceMissing() {
        assertFalse(FileMover.move(File(tmp.root, "tidakada"), File(tmp.root, "q/x")))
    }

    @Test fun quarantinePeriodIsSevenDays() {
        assertEquals(7 * 24 * 60 * 60 * 1000L, Quarantine.PERIOD_MS)
        assertEquals(1_000L + Quarantine.PERIOD_MS, Quarantine.expiresAt(1_000L))
    }

    @Test fun remainingFormat() {
        assertEquals("segera dihapus", formatRemaining(0))
        assertEquals("6 hr 3 j", formatRemaining(6 * 86_400_000L + 3 * 3_600_000L + 5 * 60_000L))
        assertEquals("2 j 5 m", formatRemaining(2 * 3_600_000L + 5 * 60_000L))
        assertEquals("7 m", formatRemaining(7 * 60_000L))
    }
}
