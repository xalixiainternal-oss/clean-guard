package com.cleanguard.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class NeoTokensTest {
    @Test
    fun riskColorsMapConsistentlyInBothThemes() {
        for (c in listOf(LightNeoColors, DarkNeoColors)) {
            assertEquals(c.green, c.risk(RiskLevel.AMAN))
            assertEquals(c.yellow, c.risk(RiskLevel.HATI_HATI))
            assertEquals(c.red, c.risk(RiskLevel.BERISIKO))
            assertNotEquals(c.risk(RiskLevel.AMAN), c.risk(RiskLevel.BERISIKO))
        }
    }

    @Test
    fun darkThemeUsesLightBorder() {
        assertNotEquals(LightNeoColors.ink, DarkNeoColors.ink)
    }
}
