package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class FontSizeOption(val label: String, val scale: Float) {
    COMPACT("Compact", 0.90f),
    STANDARD("Standard", 1.00f),
    COMFORTABLE("Comfortable", 1.15f),
    LARGE("Large", 1.30f)
}

data class LinguaSemanticColors(
    val verifiedText: Color,
    val verifiedContainer: Color,
    val warningText: Color,
    val warningContainer: Color,
    val accentGold: Color,
    val onAccentGold: Color,
    val goldContainer: Color,
    val onGoldContainer: Color,
    val divider: Color
)

val LocalLinguaSemanticColors = staticCompositionLocalOf {
    LinguaSemanticColors(
        verifiedText = VerifiedGreenLight,
        verifiedContainer = VerifiedGreenContainerLight,
        warningText = WarningAmberLight,
        warningContainer = WarningAmberContainerLight,
        accentGold = LightAccentGold,
        onAccentGold = LightOnAccentGold,
        goldContainer = LightGoldContainer,
        onGoldContainer = LightOnGoldContainer,
        divider = LightDivider
    )
}

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightAccentGold,
    onTertiary = LightOnAccentGold,
    tertiaryContainer = LightGoldContainer,
    onTertiaryContainer = LightOnGoldContainer,
    background = LightBackground,
    onBackground = LightTextMain,
    surface = LightSurface,
    onSurface = LightTextMain,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightTextSecondary,
    outlineVariant = LightDivider,
    error = ErrorCrimsonLight,
    onError = Color.White,
    errorContainer = ErrorCrimsonContainerLight,
    onErrorContainer = ErrorCrimsonLight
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
    tertiary = DarkAccentGold,
    onTertiary = DarkOnAccentGold,
    tertiaryContainer = DarkGoldContainer,
    onTertiaryContainer = DarkOnGoldContainer,
    background = DarkBackground,
    onBackground = DarkTextMain,
    surface = DarkSurface,
    onSurface = DarkTextMain,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkTextSecondary,
    outlineVariant = DarkDivider,
    error = ErrorCrimsonDark,
    onError = DarkBackground,
    errorContainer = ErrorCrimsonContainerDark,
    onErrorContainer = ErrorCrimsonDark
)

@Composable
fun LinguaMasterTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    fontSizeOption: FontSizeOption = FontSizeOption.STANDARD,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
    val semanticColors = if (isDark) {
        LinguaSemanticColors(
            verifiedText = VerifiedGreenDark,
            verifiedContainer = VerifiedGreenContainerDark,
            warningText = WarningAmberDark,
            warningContainer = WarningAmberContainerDark,
            accentGold = DarkAccentGold,
            onAccentGold = DarkOnAccentGold,
            goldContainer = DarkGoldContainer,
            onGoldContainer = DarkOnGoldContainer,
            divider = DarkDivider
        )
    } else {
        LinguaSemanticColors(
            verifiedText = VerifiedGreenLight,
            verifiedContainer = VerifiedGreenContainerLight,
            warningText = WarningAmberLight,
            warningContainer = WarningAmberContainerLight,
            accentGold = LightAccentGold,
            onAccentGold = LightOnAccentGold,
            goldContainer = LightGoldContainer,
            onGoldContainer = LightOnGoldContainer,
            divider = LightDivider
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDark
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(LocalLinguaSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = createLinguaTypography(fontSizeOption.scale),
            shapes = LinguaShapes,
            content = content
        )
    }
}
