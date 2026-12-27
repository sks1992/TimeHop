package sk.sksv.timepassapp.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import sk.sksv.timepassapp.core.model.ThemePreference

private val TimeHopLightColorScheme = lightColorScheme(
    primary = TimeHopCoral,
    onPrimary = Color.White,
    primaryContainer = TimeHopCoralSoft,
    onPrimaryContainer = TimeHopCoral,
    secondary = TimeHopTextSecondary,
    onSecondary = Color.White,
    background = TimeHopBackground,
    onBackground = TimeHopTextPrimary,
    surface = TimeHopSurface,
    onSurface = TimeHopTextPrimary,
    surfaceVariant = TimeHopSurfaceVariant,
    onSurfaceVariant = TimeHopTextSecondary,
    outlineVariant = TimeHopBorder,
    error = TimeHopError,
    onError = Color.White,
)

private val TimeHopDarkColorScheme = darkColorScheme(
    primary = TimeHopCoralDark,
    onPrimary = Color(0xFF28100A),
    primaryContainer = TimeHopCoralSoftDark,
    onPrimaryContainer = Color(0xFFFFDBD2),
    secondary = TimeHopDarkTextSecondary,
    onSecondary = Color(0xFF1B1D22),
    background = TimeHopDarkBackground,
    onBackground = TimeHopDarkTextPrimary,
    surface = TimeHopDarkSurface,
    onSurface = TimeHopDarkTextPrimary,
    surfaceVariant = TimeHopDarkSurfaceVariant,
    onSurfaceVariant = TimeHopDarkTextSecondary,
    outlineVariant = TimeHopDarkBorder,
    error = TimeHopDarkError,
    onError = Color(0xFF601410),
)

/** Light/Dark Material 3 theme supporting System, Light, and Dark preferences with TimeHop coral accent. */
@Composable
fun TimeHopTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit,
) {
    val isDarkTheme = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (isDarkTheme) TimeHopDarkColorScheme else TimeHopLightColorScheme,
        typography = TimeHopTypography,
        content = content,
    )
}
