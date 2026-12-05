package com.fiha.docscan.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * "Warm Archival Paper & Deep Emerald Ink" — a bespoke studio palette
 * crafted to avoid generic stock Android blue defaults.
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFF0C6E63),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCFF3EA),
    onPrimaryContainer = Color(0xFF042F2A),
    secondary = Color(0xFF3A4B49),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE1EAE7),
    onSecondaryContainer = Color(0xFF172422),
    tertiary = Color(0xFFC97A10),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFDE8C8),
    onTertiaryContainer = Color(0xFF3B2100),
    background = Color(0xFFF5F3EC),
    onBackground = Color(0xFF151B1A),
    surface = Color(0xFFFFFDF9),
    onSurface = Color(0xFF151B1A),
    surfaceVariant = Color(0xFFE9E5DB),
    onSurfaceVariant = Color(0xFF535E5C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAF8F3),
    surfaceContainer = Color(0xFFF0EDE5),
    surfaceContainerHigh = Color(0xFFE8E4DA),
    surfaceContainerHighest = Color(0xFFDFDAD0),
    inverseSurface = Color(0xFF182221),
    inverseOnSurface = Color(0xFFF5F3EC),
    inversePrimary = Color(0xFF5EEAD4),
    outline = Color(0xFFC8C2B6),
    outlineVariant = Color(0xFFE3DED3),
    error = Color(0xFFC83226),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

/**
 * "Obsidian Studio & Luminous Jade" — high-contrast dark mode designed
 * to make white scanned pages pop cleanly.
 */
private val DarkColors = darkColorScheme(
    primary = Color(0xFF4ADBC4),
    onPrimary = Color(0xFF003730),
    primaryContainer = Color(0xFF084C44),
    onPrimaryContainer = Color(0xFFCFF3EA),
    secondary = Color(0xFFAEC7C2),
    onSecondary = Color(0xFF1A2D2A),
    secondaryContainer = Color(0xFF243835),
    onSecondaryContainer = Color(0xFFD5E9E5),
    tertiary = Color(0xFFF5B74F),
    onTertiary = Color(0xFF422700),
    tertiaryContainer = Color(0xFF5C3A06),
    onTertiaryContainer = Color(0xFFFDE8C8),
    background = Color(0xFF0C1011),
    onBackground = Color(0xFFF1EFE9),
    surface = Color(0xFF13191B),
    onSurface = Color(0xFFF1EFE9),
    surfaceVariant = Color(0xFF1E272A),
    onSurfaceVariant = Color(0xFF96A5A2),
    surfaceContainerLowest = Color(0xFF080B0C),
    surfaceContainerLow = Color(0xFF12181A),
    surfaceContainer = Color(0xFF182022),
    surfaceContainerHigh = Color(0xFF202A2D),
    surfaceContainerHighest = Color(0xFF293538),
    inverseSurface = Color(0xFFF1EFE9),
    inverseOnSurface = Color(0xFF151B1A),
    inversePrimary = Color(0xFF0C6E63),
    outline = Color(0xFF394649),
    outlineVariant = Color(0xFF253033),
    error = Color(0xFFFF897D),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFFFDAD6)
)

@Composable
fun FihaScanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = FihaScanTypography,
        content = content
    )
}
