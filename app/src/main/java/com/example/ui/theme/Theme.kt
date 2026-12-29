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
import com.example.data.model.AppThemeMode

@Immutable
data class WordDocColors(
    val deskBackground: Color,
    val pagePaper: Color,
    val chromeSurface: Color,
    val subtleDivider: Color,
    val isDark: Boolean,
)

val LocalWordDocColors = staticCompositionLocalOf {
    WordDocColors(
        deskBackground = DeskLight,
        pagePaper = PaperLight,
        chromeSurface = ChromeLight,
        subtleDivider = DividerLight,
        isDark = false,
    )
}

private val LightColorScheme = lightColorScheme(
    primary = WordBlueLight,
    onPrimary = WordBlueOnLight,
    primaryContainer = WordBlueContainerLight,
    onPrimaryContainer = WordBlueOnContainerLight,
    secondary = SlateTealLight,
    onSecondary = Color.White,
    secondaryContainer = SlateTealContainerLight,
    onSecondaryContainer = SlateTealOnContainerLight,
    background = DeskLight,
    onBackground = InkLight,
    surface = ChromeLight,
    onSurface = InkLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = InkMutedLight,
    surfaceContainerLowest = PaperLight,
    surfaceContainerLow = ChromeLight,
    surfaceContainer = SurfaceVariantLight,
    surfaceContainerHigh = Color(0xFFDFE5EE),
    surfaceContainerHighest = Color(0xFFD6DDE8),
    outline = DividerLight,
    outlineVariant = Color(0xFFE3E8EF),
    error = SoftDanger,
    onError = Color.White,
)

private val SepiaColorScheme = lightColorScheme(
    primary = WordBlueSepia,
    onPrimary = WordBlueOnSepia,
    primaryContainer = WordBlueContainerSepia,
    onPrimaryContainer = WordBlueOnContainerSepia,
    secondary = Color(0xFF6B5D4A),
    onSecondary = Color(0xFFFDFBF7),
    secondaryContainer = Color(0xFFDFD6C5),
    onSecondaryContainer = Color(0xFF2B251C),
    background = DeskSepia,
    onBackground = InkSepia,
    surface = ChromeSepia,
    onSurface = InkSepia,
    surfaceVariant = SurfaceVariantSepia,
    onSurfaceVariant = InkMutedSepia,
    surfaceContainerLowest = PaperSepia,
    surfaceContainerLow = ChromeSepia,
    surfaceContainer = SurfaceVariantSepia,
    surfaceContainerHigh = Color(0xFFDCD2C0),
    surfaceContainerHighest = Color(0xFFD3C8B5),
    outline = DividerSepia,
    outlineVariant = Color(0xFFE2D9C9),
    error = SoftDanger,
    onError = Color.White,
)

private val DarkColorScheme = darkColorScheme(
    primary = WordBlueDark,
    onPrimary = WordBlueOnDark,
    primaryContainer = WordBlueContainerDark,
    onPrimaryContainer = WordBlueOnContainerDark,
    secondary = SlateTealDark,
    onSecondary = Color(0xFF0E2630),
    secondaryContainer = SlateTealContainerDark,
    onSecondaryContainer = SlateTealOnContainerDark,
    background = DeskDark,
    onBackground = InkDark,
    surface = ChromeDark,
    onSurface = InkDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = InkMutedDark,
    surfaceContainerLowest = PaperDark,
    surfaceContainerLow = ChromeDark,
    surfaceContainer = SurfaceVariantDark,
    surfaceContainerHigh = Color(0xFF2C3341),
    surfaceContainerHighest = Color(0xFF343C4C),
    outline = DividerDark,
    outlineVariant = Color(0xFF252B37),
    error = SoftDangerDark,
    onError = Color(0xFF3B1212),
)

@Composable
fun WordDocTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveMode = when (themeMode) {
        AppThemeMode.SYSTEM -> if (systemDark) AppThemeMode.DARK else AppThemeMode.LIGHT
        else -> themeMode
    }

    val colorScheme = when (effectiveMode) {
        AppThemeMode.DARK -> DarkColorScheme
        AppThemeMode.SEPIA -> SepiaColorScheme
        else -> LightColorScheme
    }

    val extraColors = when (effectiveMode) {
        AppThemeMode.DARK -> WordDocColors(DeskDark, PaperDark, ChromeDark, DividerDark, true)
        AppThemeMode.SEPIA -> WordDocColors(DeskSepia, PaperSepia, ChromeSepia, DividerSepia, false)
        else -> WordDocColors(DeskLight, PaperLight, ChromeLight, DividerLight, false)
    }

    CompositionLocalProvider(LocalWordDocColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
