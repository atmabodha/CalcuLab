package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val CalcuLabDarkColorScheme = darkColorScheme(
    primary = SignalOrange,
    onPrimary = PureWhite,
    primaryContainer = SignalOrangeDark,
    onPrimaryContainer = PureWhite,
    secondary = SignalTeal,
    onSecondary = ObsidianBackground,
    secondaryContainer = ObsidianSciActiveBg,
    onSecondaryContainer = ObsidianSciText,
    tertiary = ObsidianOperatorText,
    background = ObsidianBackground,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianDigitKey,
    onSurfaceVariant = ObsidianTextSecondary,
    outline = ObsidianDisplayBorder,
    error = ObsidianControlText,
    onError = PureWhite
)

private val CalcuLabLightColorScheme = lightColorScheme(
    primary = SignalOrange,
    onPrimary = PureWhite,
    primaryContainer = SignalOrange,
    onPrimaryContainer = PureWhite,
    secondary = SignalTealDark,
    onSecondary = PureWhite,
    secondaryContainer = CeramicSciActiveBg,
    onSecondaryContainer = CeramicSciText,
    tertiary = CeramicOperatorText,
    background = CeramicBackground,
    onBackground = CeramicTextPrimary,
    surface = CeramicSurface,
    onSurface = CeramicTextPrimary,
    surfaceVariant = CeramicDigitKey,
    onSurfaceVariant = CeramicTextSecondary,
    outline = CeramicDisplayBorder,
    error = CeramicControlText,
    onError = PureWhite
)

@Composable
fun CalcuLabTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CalcuLabDarkColorScheme else CalcuLabLightColorScheme
    val calculatorColors = if (darkTheme) DarkCalculatorColors else LightCalculatorColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalCalculatorColors provides calculatorColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
