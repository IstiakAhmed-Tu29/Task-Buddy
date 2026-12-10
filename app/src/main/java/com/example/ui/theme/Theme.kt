package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

@Immutable
data class ExtendedColors(
    val isDark: Boolean,
    val primaryBackground: Color,
    val secondaryBackground: Color,
    val cardBackground: Color,
    val cardElevated: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val borderSubtle: Color
) {
    val accentGradientBrush: androidx.compose.ui.graphics.Brush
        get() = androidx.compose.ui.graphics.Brush.horizontalGradient(
            colors = listOf(primaryAccent, secondaryAccent)
        )

    val subtleBorderGradientBrush: androidx.compose.ui.graphics.Brush
        get() = androidx.compose.ui.graphics.Brush.linearGradient(
            colors = listOf(
                primaryAccent.copy(alpha = if (isDark) 0.48f else 0.30f),
                secondaryAccent.copy(alpha = if (isDark) 0.28f else 0.18f),
                borderSubtle
            )
        )
}

private val DarkExtended = ExtendedColors(
    isDark = true,
    primaryBackground = DarkPrimaryBackground,
    secondaryBackground = DarkSecondaryBackground,
    cardBackground = DarkCardBackground,
    cardElevated = DarkCardElevated,
    primaryAccent = DarkPrimaryAccent,
    secondaryAccent = DarkSecondaryAccent,
    success = DarkSuccess,
    warning = DarkWarning,
    danger = DarkDanger,
    primaryText = DarkPrimaryText,
    secondaryText = DarkSecondaryText,
    borderSubtle = DarkBorderSubtle
)

private val LightExtended = ExtendedColors(
    isDark = false,
    primaryBackground = LightPrimaryBackground,
    secondaryBackground = LightSecondaryBackground,
    cardBackground = LightCardBackground,
    cardElevated = LightCardElevated,
    primaryAccent = LightPrimaryAccent,
    secondaryAccent = LightSecondaryAccent,
    success = LightSuccess,
    warning = LightWarning,
    danger = LightDanger,
    primaryText = LightPrimaryText,
    secondaryText = LightSecondaryText,
    borderSubtle = LightBorderSubtle
)

val LocalExtendedColors = staticCompositionLocalOf { DarkExtended }

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimaryAccent,
    onPrimary = Color.White,
    primaryContainer = DarkPrimaryAccent.copy(alpha = 0.22f),
    onPrimaryContainer = DarkPrimaryText,
    secondary = DarkSecondaryAccent,
    onSecondary = Color.White,
    secondaryContainer = DarkSecondaryAccent.copy(alpha = 0.22f),
    onSecondaryContainer = DarkPrimaryText,
    tertiary = DarkSuccess,
    onTertiary = Color.White,
    background = DarkPrimaryBackground,
    onBackground = DarkPrimaryText,
    surface = DarkSecondaryBackground,
    onSurface = DarkPrimaryText,
    surfaceVariant = DarkCardBackground,
    onSurfaceVariant = DarkSecondaryText,
    surfaceContainer = DarkCardBackground,
    surfaceContainerHigh = DarkCardElevated,
    surfaceContainerLow = DarkSecondaryBackground,
    outline = DarkBorderSubtle,
    error = DarkDanger,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimaryAccent,
    onPrimary = Color.White,
    primaryContainer = LightPrimaryAccent.copy(alpha = 0.14f),
    onPrimaryContainer = LightPrimaryText,
    secondary = LightSecondaryAccent,
    onSecondary = Color.White,
    secondaryContainer = LightSecondaryAccent.copy(alpha = 0.14f),
    onSecondaryContainer = LightPrimaryText,
    tertiary = LightSuccess,
    onTertiary = Color.White,
    background = LightPrimaryBackground,
    onBackground = LightPrimaryText,
    surface = LightCardBackground,
    onSurface = LightPrimaryText,
    surfaceVariant = LightSecondaryBackground,
    onSurfaceVariant = LightSecondaryText,
    surfaceContainer = LightCardBackground,
    surfaceContainerHigh = LightCardElevated,
    surfaceContainerLow = LightSecondaryBackground,
    outline = LightBorderSubtle,
    error = LightDanger,
    onError = Color.White
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DailyTaskManagerTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    val extended = if (useDark) DarkExtended else LightExtended
    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalExtendedColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
