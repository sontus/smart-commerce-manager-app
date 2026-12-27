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
    primary = PrimaryLight,
    onPrimary = Color.White,
    primaryContainer = PrimarySoftLight,
    onPrimaryContainer = PrimaryHoverLight,
    secondary = TextSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = BgElevatedLight,
    onSecondaryContainer = TextPrimaryLight,
    tertiary = AccentLight,
    onTertiary = Color.White,
    tertiaryContainer = AccentSoftLight,
    onTertiaryContainer = AccentLight,
    background = BgCanvasLight,
    onBackground = TextPrimaryLight,
    surface = BgSurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = BgElevatedLight,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = BgSurfaceLight,
    surfaceContainerLow = BgCanvasLight,
    surfaceContainer = BgElevatedLight,
    surfaceContainerHigh = BorderDefaultLight,
    outline = BorderStrongLight,
    outlineVariant = BorderDefaultLight,
    error = DangerLight,
    onError = Color.White,
    errorContainer = DangerContainerLight,
    onErrorContainer = DangerLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = BgCanvasDark,
    primaryContainer = PrimarySoftDark,
    onPrimaryContainer = PrimaryHoverDark,
    secondary = TextSecondaryDark,
    onSecondary = BgCanvasDark,
    secondaryContainer = BgElevatedDark,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = AccentDark,
    onTertiary = BgCanvasDark,
    tertiaryContainer = AccentSoftDark,
    onTertiaryContainer = AccentDark,
    background = BgCanvasDark,
    onBackground = TextPrimaryDark,
    surface = BgSurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = BgElevatedDark,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = BgCanvasDark,
    surfaceContainerLow = BgSurfaceDark,
    surfaceContainer = BgElevatedDark,
    surfaceContainerHigh = BorderStrongDark,
    outline = BorderStrongDark,
    outlineVariant = BorderDefaultDark,
    error = DangerDark,
    onError = BgCanvasDark,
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
    val mutedText: Color,
    val cardBorder: Color,
    val strongBorder: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
    val heroGradientAccent: Color,
    val navyHeader: Color,
)

private val LightSemanticColors = ScmSemanticColors(
    success = SuccessLight,
    successContainer = SuccessContainerLight,
    warning = WarningLight,
    warningContainer = WarningContainerLight,
    danger = DangerLight,
    dangerContainer = DangerContainerLight,
    mutedText = TextMutedLight,
    cardBorder = BorderDefaultLight,
    strongBorder = BorderStrongLight,
    heroGradientStart = TextPrimaryLight,
    heroGradientEnd = PrimaryHoverLight,
    heroGradientAccent = AccentLight,
    navyHeader = TextPrimaryLight,
)

private val DarkSemanticColors = ScmSemanticColors(
    success = SuccessDark,
    successContainer = SuccessContainerDark,
    warning = WarningDark,
    warningContainer = WarningContainerDark,
    danger = DangerDark,
    dangerContainer = DangerContainerDark,
    mutedText = TextMutedDark,
    cardBorder = BorderDefaultDark,
    strongBorder = BorderStrongDark,
    heroGradientStart = BgCanvasDark,
    heroGradientEnd = PrimaryDark,
    heroGradientAccent = AccentDark,
    navyHeader = BgCanvasDark,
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

    val dimens: ScmDimens
        @Composable
        get() = LocalScmDimens.current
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
    val dimens = ScmDimens()

    CompositionLocalProvider(
        LocalScmSemanticColors provides semanticColors,
        LocalScmDimens provides dimens,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = ScmShapes,
            content = content,
        )
    }
}
