package com.cleanguard.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

private val NeoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(12.dp),
)

@Composable
fun NeoTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (darkTheme) DarkNeoColors else LightNeoColors
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = c.sky, onPrimary = c.onAccent,
            secondary = c.mint, onSecondary = c.onAccent,
            tertiary = c.lavender, onTertiary = c.onAccent,
            background = c.background, onBackground = c.ink,
            surface = c.surface, onSurface = c.ink,
            surfaceVariant = c.muted, onSurfaceVariant = c.ink,
            outline = c.ink, error = c.red, onError = c.onAccent,
        )
    } else {
        lightColorScheme(
            primary = c.sky, onPrimary = c.onAccent,
            secondary = c.mint, onSecondary = c.onAccent,
            tertiary = c.lavender, onTertiary = c.onAccent,
            background = c.background, onBackground = c.ink,
            surface = c.surface, onSurface = c.ink,
            surfaceVariant = c.muted, onSurfaceVariant = c.ink,
            outline = c.ink, error = c.red, onError = c.onAccent,
        )
    }
    CompositionLocalProvider(LocalNeoColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = NeoTypography, shapes = NeoShapes) {
            CompositionLocalProvider(LocalContentColor provides c.ink, content = content)
        }
    }
}
