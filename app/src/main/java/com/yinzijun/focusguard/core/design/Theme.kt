package com.yinzijun.focusguard.core.design

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkScheme = darkColorScheme(
    primary = Mint,
    onPrimary = MintDeep,
    primaryContainer = MintContainer,
    onPrimaryContainer = MintSoft,
    secondary = Slate,
    onSecondary = Ink,
    secondaryContainer = MintContainer,
    onSecondaryContainer = MintSoft,
    tertiary = Amber,
    onTertiary = Ink,
    tertiaryContainer = Color(0xFF3A2C1A),
    onTertiaryContainer = Amber,
    background = Ink,
    onBackground = TextPrimary,
    surface = InkElevated,
    onSurface = TextPrimary,
    surfaceVariant = InkElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = Ink,
    surfaceContainerLow = InkElevated,
    surfaceContainer = InkElevated,
    surfaceContainerHigh = Color(0xFF1A2027),
    surfaceContainerHighest = Color(0xFF1F262E),
    outline = OutlineDark,
    outlineVariant = OutlineDark,
    error = Color(0xFFF07A6E),
    onError = Ink
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF1C6B52),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC7F0DF),
    onPrimaryContainer = Color(0xFF06231B),
    secondaryContainer = Color(0xFFDCE9E3),
    onSecondaryContainer = Color(0xFF10251D),
    background = Color(0xFFF7F9F8),
    onBackground = Color(0xFF14181B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14181B),
    surfaceVariant = Color(0xFFEDF1EF),
    onSurfaceVariant = Color(0xFF4C565C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBFDFC),
    surfaceContainer = Color(0xFFF2F5F4),
    surfaceContainerHigh = Color(0xFFEDF1EF),
    surfaceContainerHighest = Color(0xFFE7ECEA),
    outline = Color(0xFFD3DBD8),
    outlineVariant = Color(0xFFDFE6E3)
)

@Composable
fun FocusGuardTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) DarkScheme else LightScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = AppTypography,
        content = content
    )
}