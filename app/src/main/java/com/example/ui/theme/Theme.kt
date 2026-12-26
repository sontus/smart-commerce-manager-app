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
import com.example.core.common.AppLanguage
import com.example.core.common.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = CobaltBlue500,
    onPrimary = Color.White,
    primaryContainer = CobaltBlue50,
    onPrimaryContainer = CobaltBlue700,
    secondary = Slate700,
    onSecondary = Color.White,
    secondaryContainer = Slate100,
    onSecondaryContainer = Slate900,
    tertiary = Teal600,
    onTertiary = Color.White,
    tertiaryContainer = Teal100,
    onTertiaryContainer = TealDarkContainer,
    background = Porcelain50,
    onBackground = Slate900,
    surface = Color.White,
    onSurface = Slate900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate600,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Porcelain50,
    surfaceContainer = Slate100,
    surfaceContainerHigh = Slate200,
    outline = Slate300,
    outlineVariant = Slate200,
    error = DangerLight,
    onError = Color.White,
    errorContainer = DangerContainerLight,
    onErrorContainer = DangerLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = CobaltBlueDarkPrimary,
    onPrimary = DarkCanvas,
    primaryContainer = CobaltBlueDarkContainer,
    onPrimaryContainer = CobaltBlue100,
    secondary = Slate300,
    onSecondary = DarkCanvas,
    secondaryContainer = DarkSurfaceHigh,
    onSecondaryContainer = Slate100,
    tertiary = TealDarkPrimary,
    onTertiary = DarkCanvas,
    tertiaryContainer = TealDarkContainer,
    onTertiaryContainer = Teal100,
    background = DarkCanvas,
    onBackground = Slate100,
    surface = DarkSurface,
    onSurface = Slate100,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = Slate300,
    surfaceContainerLowest = DarkCanvas,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceHigh,
    surfaceContainerHigh = Color(0xFF21304F),
    outline = DarkOutline,
    outlineVariant = Color(0xFF1F2B46),
    error = DangerDark,
    onError = DarkCanvas,
    errorContainer = DangerContainerDark,
    onErrorContainer = DangerDark,
)

@Immutable
data class ScmSemanticColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val cardBorder: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
)

private val LightSemanticColors = ScmSemanticColors(
    success = SuccessLight,
    successContainer = SuccessContainerLight,
    warning = WarningLight,
    warningContainer = WarningContainerLight,
    danger = DangerLight,
    dangerContainer = DangerContainerLight,
    cardBorder = Slate200,
    heroGradientStart = CobaltBlue500,
    heroGradientEnd = CobaltBlue700,
)

private val DarkSemanticColors = ScmSemanticColors(
    success = SuccessDark,
    successContainer = SuccessContainerDark,
    warning = WarningDark,
    warningContainer = WarningContainerDark,
    danger = DangerDark,
    dangerContainer = DangerContainerDark,
    cardBorder = DarkOutline,
    heroGradientStart = Color(0xFF123686),
    heroGradientEnd = Color(0xFF0A1F4D),
)

val LocalScmSemanticColors = staticCompositionLocalOf { LightSemanticColors }

val ScmShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

object ScmTheme {
    val semanticColors: ScmSemanticColors
        @Composable
        get() = LocalScmSemanticColors.current
}

@Composable
fun SmartCommerceTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    language: AppLanguage = AppLanguage.ENGLISH,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
    val typography = buildAppTypography(language)

    CompositionLocalProvider(LocalScmSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = ScmShapes,
            content = content,
        )
    }
}
