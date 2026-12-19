package com.cleanguard.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object NeoTokens {
    val Border = 2.5.dp
    val Shadow = 4.dp
    val CardRadius = 12.dp
    val ButtonRadius = 8.dp
    val PillRadius = 50.dp
    val MinTouch = 48.dp
}

enum class RiskLevel(val label: String) {
    AMAN("AMAN"),
    HATI_HATI("HATI-HATI"),
    BERISIKO("BERISIKO"),
}

enum class Accent { MINT, SKY, LAVENDER, INDIGO, YELLOW, GREEN, RED, ORANGE, LIME }

@Immutable
data class NeoColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val muted: Color,
    /** Warna border, bayangan keras, dan teks di atas surface. */
    val ink: Color,
    val mint: Color,
    val sky: Color,
    val lavender: Color,
    val indigo: Color,
    val yellow: Color,
    val green: Color,
    val red: Color,
    val orange: Color,
    val lime: Color,
) {
    /** Teks di atas warna aksen: hitam. Aksen yang kontrasnya < 4,5 dengan hitam memakai [onAccentFor]. */
    val onAccent: Color get() = Color(0xFF111111)

    /** Hitam bila lolos WCAG AA (4,5:1), selain itu putih. Hanya Indigo terang yang beralih ke putih. */
    fun onAccentFor(bg: Color): Color {
        val black = onAccent
        return if (contrast(bg, black) >= 4.5f) black else Color.White
    }

    private fun contrast(a: Color, b: Color): Float {
        fun lin(c: Float) = if (c <= 0.03928f) c / 12.92f else Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
        fun lum(c: Color) = 0.2126f * lin(c.red) + 0.7152f * lin(c.green) + 0.0722f * lin(c.blue)
        val x = lum(a); val y = lum(b)
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }

    /** Level risiko: dipakai konsisten di seluruh aplikasi. */
    fun risk(level: RiskLevel): Color = when (level) {
        RiskLevel.AMAN -> green
        RiskLevel.HATI_HATI -> yellow
        RiskLevel.BERISIKO -> red
    }

    fun accent(a: Accent): Color = when (a) {
        Accent.MINT -> mint
        Accent.SKY -> sky
        Accent.LAVENDER -> lavender
        Accent.INDIGO -> indigo
        Accent.YELLOW -> yellow
        Accent.GREEN -> green
        Accent.RED -> red
        Accent.ORANGE -> orange
        Accent.LIME -> lime
    }
}

val LightNeoColors = NeoColors(
    isDark = false,
    background = Color(0xFFEEF1F8),
    surface = Color(0xFFFFFFFF),
    muted = Color(0xFFE3E7F0),
    ink = Color(0xFF111111),
    mint = Color(0xFF1DE9C6),
    sky = Color(0xFF38B6FF),
    lavender = Color(0xFFC4A1FF),
    indigo = Color(0xFF6C5CE7),
    yellow = Color(0xFFFFC72C),
    green = Color(0xFF1FBF75),
    red = Color(0xFFFF4D4D),
    orange = Color(0xFFFF8C42),
    lime = Color(0xFFB5E48C),
)

val DarkNeoColors = NeoColors(
    isDark = true,
    background = Color(0xFF14161C),
    surface = Color(0xFF1E2129),
    muted = Color(0xFF2B2F3A),
    ink = Color(0xFFF5F5F5),
    mint = Color(0xFF19C4A8),
    sky = Color(0xFF3398D6),
    lavender = Color(0xFFA58AD9),
    indigo = Color(0xFF7B6EE0),
    yellow = Color(0xFFE0AD28),
    green = Color(0xFF1FA568),
    red = Color(0xFFE04848),
    orange = Color(0xFFE07A3A),
    lime = Color(0xFF9CC77A),
)

val LocalNeoColors = staticCompositionLocalOf { LightNeoColors }
