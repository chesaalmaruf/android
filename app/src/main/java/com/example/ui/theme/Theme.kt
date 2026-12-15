package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class CivicSemanticColors(
    val severityCritical: Color,
    val severityCriticalBg: Color,
    val severityCriticalText: Color,
    val severitySevere: Color,
    val severitySevereBg: Color,
    val severitySevereText: Color,
    val severityModerate: Color,
    val severityModerateBg: Color,
    val severityModerateText: Color,
    val severityMild: Color,
    val severityMildBg: Color,
    val severityMildText: Color,
    val cardBorder: Color
)

private val LightCivicColors = CivicSemanticColors(
    severityCritical = SeverityCritical,
    severityCriticalBg = SeverityCriticalBg,
    severityCriticalText = SeverityCriticalText,
    severitySevere = SeveritySevere,
    severitySevereBg = SeveritySevereBg,
    severitySevereText = SeveritySevereText,
    severityModerate = SeverityModerate,
    severityModerateBg = SeverityModerateBg,
    severityModerateText = SeverityModerateText,
    severityMild = SeverityMild,
    severityMildBg = SeverityMildBg,
    severityMildText = SeverityMildText,
    cardBorder = LightOutlineVariant
)

private val DarkCivicColors = CivicSemanticColors(
    severityCritical = Color(0xFFFFB4AB),
    severityCriticalBg = Color(0xFF93000A),
    severityCriticalText = Color(0xFFFFDAD6),
    severitySevere = Color(0xFFFFB77D),
    severitySevereBg = Color(0xFF663500),
    severitySevereText = Color(0xFFFFEDD5),
    severityModerate = Color(0xFFFBBF24),
    severityModerateBg = Color(0xFF4D2600),
    severityModerateText = Color(0xFFFEF3C7),
    severityMild = Color(0xFF83D7B5),
    severityMildBg = Color(0xFF003828),
    severityMildText = Color(0xFFD1FAE5),
    cardBorder = DarkOutlineVariant
)

val LocalCivicColors = staticCompositionLocalOf { LightCivicColors }

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    inverseSurface = LightInverseSurface,
    inverseOnSurface = LightInverseOnSurface
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    inverseSurface = DarkInverseSurface,
    inverseOnSurface = DarkInverseOnSurface
)

@Composable
fun SuaraMasyarakatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val civicColors = if (darkTheme) DarkCivicColors else LightCivicColors

    CompositionLocalProvider(LocalCivicColors provides civicColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
