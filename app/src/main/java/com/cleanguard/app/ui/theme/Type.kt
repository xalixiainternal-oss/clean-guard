package com.cleanguard.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.cleanguard.app.R

/**
 * Space Grotesk (OFL) variable font yang di-bundle di res/font.
 * Bobot maksimum font ini 700, jadi ExtraBold/Black dipetakan ke 700.
 * Jika berkas font dihapus, ganti isi SpaceGrotesk menjadi FontFamily.SansSerif.
 */
@OptIn(ExperimentalTextApi::class)
val SpaceGrotesk: FontFamily = FontFamily(
    listOf(
        FontWeight.Normal to 400,
        FontWeight.Medium to 500,
        FontWeight.SemiBold to 600,
        FontWeight.Bold to 700,
        FontWeight.ExtraBold to 700,
        FontWeight.Black to 700,
    ).map { (w, axis) ->
        Font(
            resId = R.font.space_grotesk,
            weight = w,
            variationSettings = FontVariation.Settings(FontVariation.weight(axis)),
        )
    }
)

private fun st(size: Int, weight: FontWeight, line: Int, spacing: TextUnit = 0.sp) = TextStyle(
    fontFamily = SpaceGrotesk,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing,
)

val NeoTypography = Typography(
    displayLarge = st(56, FontWeight.Black, 60, (-1.5).sp),
    displayMedium = st(44, FontWeight.Black, 48, (-1).sp),
    displaySmall = st(34, FontWeight.Black, 38, (-0.5).sp),
    headlineLarge = st(28, FontWeight.ExtraBold, 32),
    headlineMedium = st(24, FontWeight.ExtraBold, 28),
    headlineSmall = st(20, FontWeight.ExtraBold, 24),
    titleLarge = st(18, FontWeight.ExtraBold, 22),
    titleMedium = st(16, FontWeight.Bold, 20),
    titleSmall = st(14, FontWeight.Bold, 18),
    bodyLarge = st(16, FontWeight.Medium, 22),
    bodyMedium = st(14, FontWeight.Medium, 20),
    bodySmall = st(12, FontWeight.Medium, 16),
    labelLarge = st(15, FontWeight.ExtraBold, 18, 0.4.sp),
    labelMedium = st(12, FontWeight.Bold, 16, 0.3.sp),
    labelSmall = st(11, FontWeight.Bold, 14, 0.3.sp),
)
