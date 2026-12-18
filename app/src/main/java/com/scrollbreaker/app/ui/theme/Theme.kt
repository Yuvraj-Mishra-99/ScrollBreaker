package com.scrollbreaker.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColors = darkColorScheme(
    primary = AcidGreen,
    onPrimary = Ink,
    primaryContainer = Moss,
    onPrimaryContainer = AcidGreen,
    secondary = WarmAmber,
    onSecondary = Ink,
    secondaryContainer = Moss,
    onSecondaryContainer = WarmAmber,
    tertiary = SoftSky,
    onTertiary = Ink,
    background = Ink,
    onBackground = Bone,
    surface = Charcoal,
    onSurface = Bone,
    surfaceVariant = Moss,
    onSurfaceVariant = Sage,
    outline = Sage.copy(alpha = 0.35f),
    outlineVariant = Sage.copy(alpha = 0.16f),
    error = Ember,
    onError = Ink,
)

private val ScrollBreakerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(28.dp),
)

/**
 * ScrollBreaker is dark-first by design: it is used at night, in bed, with Instagram's
 * black UI behind it. The theme intentionally does not follow the system light mode.
 */
@Composable
fun ScrollBreakerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = ScrollBreakerTypography,
        shapes = ScrollBreakerShapes,
        content = content,
    )
}
