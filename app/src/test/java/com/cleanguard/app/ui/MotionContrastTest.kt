package com.cleanguard.app.ui

import androidx.compose.ui.graphics.Color
import com.cleanguard.app.ui.components.contentColorOn
import com.cleanguard.app.ui.motion.*
import com.cleanguard.app.ui.theme.DarkNeoColors
import com.cleanguard.app.ui.theme.LightNeoColors
import com.cleanguard.app.ui.theme.NeoColors
import org.junit.Assert.*
import org.junit.Test

class MotionContrastTest {
    private fun rgb(c: Color) = Triple(c.red, c.green, c.blue)

    private fun accents(c: NeoColors) = mapOf(
        "mint" to c.mint, "sky" to c.sky, "lavender" to c.lavender, "indigo" to c.indigo, "yellow" to c.yellow,
        "green" to c.green, "red" to c.red, "orange" to c.orange, "lime" to c.lime,
    )

    @Test fun textOnEveryAccentMeetsWcagAA() {
        for ((theme, c) in listOf("terang" to LightNeoColors, "gelap" to DarkNeoColors)) {
            for ((name, bg) in accents(c)) {
                val ratio = contrastRatio(rgb(bg), rgb(contentColorOn(bg, c)))
                assertTrue("$theme/$name kontras $ratio", ratio >= 4.5f)
            }
        }
    }

    @Test fun inkOnSurfacesMeetsWcagAA() {
        for (c in listOf(LightNeoColors, DarkNeoColors)) {
            for (bg in listOf(c.surface, c.muted, c.background)) {
                assertTrue(contrastRatio(rgb(bg), rgb(contentColorOn(bg, c))) >= 4.5f)
            }
        }
    }

    @Test fun systemRemoveAnimationsWins() {
        assertEquals(MotionSetting.OFF, resolveMotion(MotionSetting.FULL, 0f))
        assertEquals(MotionSetting.SAVER, resolveMotion(MotionSetting.SAVER, 1f))
    }

    @Test fun picksHighestRefreshAtSameResolution() {
        val modes = listOf(ModeInfo(1, 1080, 2400, 60f), ModeInfo(2, 1080, 2400, 120f), ModeInfo(3, 1440, 3200, 144f), ModeInfo(4, 1080, 2400, 90f))
        assertEquals(2, pickHighestRefreshMode(modes, 1080, 2400)?.id)
        assertNull(pickHighestRefreshMode(modes, 720, 1600))
    }
}
