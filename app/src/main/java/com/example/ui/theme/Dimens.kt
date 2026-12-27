package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Centralized spacing, elevation, radius, and adaptive layout tokens for Smart Commerce Manager.
 * Strictly adheres to the 4dp / 8dp Material 3 grid and 48dp minimum touch target guidelines.
 */
@Immutable
data class ScmDimens(
    val spacingXxs: Dp = 2.dp,
    val spacingXs: Dp = 4.dp,
    val spacingSm: Dp = 8.dp,
    val spacingSmd: Dp = 12.dp,
    val spacingMd: Dp = 16.dp,
    val spacingLg: Dp = 24.dp,
    val spacingXl: Dp = 32.dp,
    val spacingXxl: Dp = 48.dp,
    val minTouchTarget: Dp = 48.dp,
    val buttonHeight: Dp = 50.dp,
    val inputMinHeight: Dp = 54.dp,
    val cardBorderWidth: Dp = 1.dp,
    val cardElevation: Dp = 1.dp,
    val iconSm: Dp = 18.dp,
    val iconMd: Dp = 22.dp,
    val iconLg: Dp = 28.dp,
    val tabletNavigationRailBreakpoint: Dp = 600.dp,
    val maxReadableContentWidth: Dp = 840.dp,
    val maxFormWidth: Dp = 520.dp,
)

val LocalScmDimens = staticCompositionLocalOf { ScmDimens() }
