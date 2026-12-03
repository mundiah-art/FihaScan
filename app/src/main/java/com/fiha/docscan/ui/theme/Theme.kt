package com.fiha.docscan.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF155EEF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBE6FF),
    onPrimaryContainer = Color(0xFF001B4D),
    secondary = Color(0xFF475467),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6ECF5),
    onSecondaryContainer = Color(0xFF1D2939),
    tertiary = Color(0xFF0E9384),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCCFBEF),
    onTertiaryContainer = Color(0xFF053321),
    background = Color(0xFFF5F7FB),
    onBackground = Color(0xFF101828),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF101828),
    surfaceVariant = Color(0xFFEAEEF6),
    onSurfaceVariant = Color(0xFF526075),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFD),
    surfaceContainer = Color(0xFFF0F4FA),
    surfaceContainerHigh = Color(0xFFE6ECF5),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFD92D20),
    onError = Color.White,
    errorContainer = Color(0xFFFEE4E2),
    onErrorContainer = Color(0xFF7A271A)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF84ADFF),
    onPrimary = Color(0xFF002A78),
    primaryContainer = Color(0xFF0F3B99),
    onPrimaryContainer = Color(0xFFDBE6FF),
    secondary = Color(0xFFB4C0D3),
    onSecondary = Color(0xFF1F2A3A),
    secondaryContainer = Color(0xFF2B374B),
    onSecondaryContainer = Color(0xFFDCE4F2),
    tertiary = Color(0xFF5FE9D0),
    onTertiary = Color(0xFF00382F),
    tertiaryContainer = Color(0xFF0B5349),
    onTertiaryContainer = Color(0xFFCCFBEF),
    background = Color(0xFF0D111A),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF141A26),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF20293A),
    onSurfaceVariant = Color(0xFF98A6BD),
    surfaceContainerLowest = Color(0xFF0A0E16),
    surfaceContainerLow = Color(0xFF141A26),
    surfaceContainer = Color(0xFF1A2232),
    surfaceContainerHigh = Color(0xFF232D42),
    outline = Color(0xFF3A4760),
    outlineVariant = Color(0xFF263147),
    error = Color(0xFFF97066),
    onError = Color(0xFF55160C),
    errorContainer = Color(0xFF7A271A),
    onErrorContainer = Color(0xFFFEE4E2)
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
