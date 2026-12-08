package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

private val NexoraDarkColorScheme = darkColorScheme(
    primary = NexoraCyan,
    onPrimary = Color(0xFF04131A),
    primaryContainer = Color(0xFF0E2B44),
    onPrimaryContainer = NexoraCyan,
    secondary = NexoraViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF281C4A),
    onSecondaryContainer = Color(0xFFD8CCFF),
    tertiary = NexoraBlue,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF172B4D),
    onTertiaryContainer = Color(0xFFBFDBFE),
    background = NexoraObsidian,
    onBackground = NexoraTextPrimaryDark,
    surface = NexoraSurfaceDark,
    onSurface = NexoraTextPrimaryDark,
    surfaceVariant = NexoraSurfaceElevatedDark,
    onSurfaceVariant = NexoraTextSecondaryDark,
    surfaceContainerLowest = NexoraObsidian,
    surfaceContainerLow = NexoraSurfaceDark,
    surfaceContainer = NexoraSurfaceElevatedDark,
    surfaceContainerHigh = NexoraSurfaceHighlightDark,
    outline = NexoraBorderDark,
    error = NexoraErrorRed,
    onError = Color.White
)

private val NexoraLightColorScheme = lightColorScheme(
    primary = NexoraPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E4FF),
    onPrimaryContainer = Color(0xFF21107A),
    secondary = NexoraSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDF2FF),
    onSecondaryContainer = Color(0xFF083358),
    tertiary = NexoraTertiaryLight,
    onTertiary = Color.White,
    background = NexoraBackgroundLight,
    onBackground = NexoraTextPrimaryLight,
    surface = NexoraSurfaceLight,
    onSurface = NexoraTextPrimaryLight,
    surfaceVariant = NexoraSurfaceElevatedLight,
    onSurfaceVariant = NexoraTextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = NexoraBackgroundLight,
    surfaceContainer = NexoraSurfaceElevatedLight,
    surfaceContainerHigh = Color(0xFFE2E9F5),
    outline = NexoraBorderLight,
    error = NexoraErrorRed,
    onError = Color.White
)

val NexoraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NexoraTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) NexoraDarkColorScheme else NexoraLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NexoraTypography,
        shapes = NexoraShapes,
        content = content
    )
}
