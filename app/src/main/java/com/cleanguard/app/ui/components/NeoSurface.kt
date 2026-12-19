package com.cleanguard.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import com.cleanguard.app.ui.motion.LocalMotion
import com.cleanguard.app.ui.motion.springSpec
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.ui.theme.NeoColors
import com.cleanguard.app.ui.theme.NeoTokens
import kotlin.math.max

/** Kotak neobrutalism: isi solid + border tebal + bayangan keras (tanpa blur). Digambar dengan drawBehind. */
fun Modifier.neoBoxRaw(
    color: Color,
    borderColor: Color,
    shadowColor: Color,
    border: Dp,
    shadowOffset: Dp,
    radius: Dp,
    press: () -> Float = { 0f },
): Modifier = this.drawBehind {
    val p = press().coerceIn(0f, 1f)
    val off = shadowOffset.toPx() * (1f - p)
    val r = radius.toPx()
    val bw = border.toPx()
    if (off > 0f) {
        drawRoundRect(shadowColor, topLeft = Offset(off, off), size = size, cornerRadius = CornerRadius(r))
    }
    drawRoundRect(color, cornerRadius = CornerRadius(r))
    drawRoundRect(
        borderColor,
        topLeft = Offset(bw / 2, bw / 2),
        size = Size(size.width - bw, size.height - bw),
        cornerRadius = CornerRadius(max(0f, r - bw / 2)),
        style = Stroke(bw),
    )
}

@Composable
fun Modifier.neoBox(
    color: Color,
    border: Dp = NeoTokens.Border,
    shadowOffset: Dp = NeoTokens.Shadow,
    radius: Dp = NeoTokens.CardRadius,
): Modifier {
    val c = LocalNeoColors.current
    return neoBoxRaw(color, c.ink, c.ink, border, shadowOffset, radius)
}

/**
 * Kotak neobrutalism yang bisa ditekan: saat ditekan bergeser ke arah bayangan
 * (translate = offset bayangan) dan bayangan mengecil ke 0, kembali dengan spring.
 */
@Composable
fun Modifier.neoSurface(
    color: Color,
    radius: Dp = NeoTokens.CardRadius,
    onClick: (() -> Unit)? = null,
    role: Role? = null,
    enabled: Boolean = true,
    shadowOffset: Dp = NeoTokens.Shadow,
): Modifier {
    val c = LocalNeoColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val p = animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = LocalMotion.current.springSpec(),
        label = "neoPress",
    )
    val haptic = LocalHapticFeedback.current
    val shiftPx = with(LocalDensity.current) { shadowOffset.toPx() }
    if (onClick == null || !enabled) {
        return this.neoBoxRaw(color, c.ink, c.ink, NeoTokens.Border, shadowOffset, radius)
    }
    return this
        .graphicsLayer {
            translationX = shiftPx * p.value
            translationY = shiftPx * p.value
        }
        .neoBoxRaw(color, c.ink, c.ink, NeoTokens.Border, shadowOffset, radius) { p.value }
        .clickable(interactionSource = interaction, indication = null, role = role) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

/** Teks di atas aksen selalu hitam; di atas surface/background mengikuti ink. */
fun contentColorOn(bg: Color, c: NeoColors): Color =
    if (bg == c.surface || bg == c.muted || bg == c.background) c.ink else c.onAccentFor(bg)
