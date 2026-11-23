package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Braun / Industrial Precision Palette — Dark ("Obsidian Slate")
val ObsidianBackground = Color(0xFF111418)
val ObsidianDisplayTop = Color(0xFF171B21)
val ObsidianDisplayBottom = Color(0xFF12161B)
val ObsidianDisplayBorder = Color(0xFF272D36)
val ObsidianSurface = Color(0xFF1A1F26)
val ObsidianDigitKey = Color(0xFF232932)
val ObsidianDigitKeyBorder = Color(0xFF303845)
val ObsidianOperatorKey = Color(0xFF2C3440)
val ObsidianOperatorText = Color(0xFFFF8A50)
val ObsidianSciKey = Color(0xFF1B232C)
val ObsidianSciKeyBorder = Color(0xFF263340)
val ObsidianSciText = Color(0xFF64D2C5)
val ObsidianSciActiveBg = Color(0xFF173836)
val ObsidianControlKey = Color(0xFF2D2326)
val ObsidianControlText = Color(0xFFFF6B6B)
val ObsidianTextPrimary = Color(0xFFF3F5F7)
val ObsidianTextSecondary = Color(0xFF8C96A5)

// Braun / Industrial Precision Palette — Light ("Ceramic Alabaster")
val CeramicBackground = Color(0xFFF2F0EA)
val CeramicDisplayTop = Color(0xFFE7E4DC)
val CeramicDisplayBottom = Color(0xFFDFDCD3)
val CeramicDisplayBorder = Color(0xFFCDC9BE)
val CeramicSurface = Color(0xFFE9E6DE)
val CeramicDigitKey = Color(0xFFFFFFFF)
val CeramicDigitKeyBorder = Color(0xFFE2DFD7)
val CeramicOperatorKey = Color(0xFFE6E1D6)
val CeramicOperatorText = Color(0xFFD94A0F)
val CeramicSciKey = Color(0xFFE5ECEB)
val CeramicSciKeyBorder = Color(0xFFD0DFDD)
val CeramicSciText = Color(0xFF0B6E66)
val CeramicSciActiveBg = Color(0xFFC4E5E1)
val CeramicControlKey = Color(0xFFF6E0DE)
val CeramicControlText = Color(0xFFC62828)
val CeramicTextPrimary = Color(0xFF181B20)
val CeramicTextSecondary = Color(0xFF616873)

// Shared Signal Accents
val SignalOrange = Color(0xFFF25C19)
val SignalOrangeDark = Color(0xFFD84B0D)
val SignalTeal = Color(0xFF00BFA5)
val SignalTealDark = Color(0xFF00897B)
val PureWhite = Color(0xFFFFFFFF)

@Immutable
data class CalculatorColors(
    val canvasBackground: Color,
    val displayTop: Color,
    val displayBottom: Color,
    val displayBorder: Color,
    val chromeSurface: Color,
    val digitKeyBg: Color,
    val digitKeyBorder: Color,
    val digitKeyText: Color,
    val operatorKeyBg: Color,
    val operatorKeyBorder: Color,
    val operatorKeyText: Color,
    val scientificKeyBg: Color,
    val scientificKeyBorder: Color,
    val scientificKeyText: Color,
    val scientificActiveBg: Color,
    val scientificActiveText: Color,
    val controlKeyBg: Color,
    val controlKeyBorder: Color,
    val controlKeyText: Color,
    val equalsKeyBg: Color,
    val equalsKeyText: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentPrimary: Color,
    val accentScientific: Color,
    val errorText: Color
)

val DarkCalculatorColors = CalculatorColors(
    canvasBackground = ObsidianBackground,
    displayTop = ObsidianDisplayTop,
    displayBottom = ObsidianDisplayBottom,
    displayBorder = ObsidianDisplayBorder,
    chromeSurface = ObsidianSurface,
    digitKeyBg = ObsidianDigitKey,
    digitKeyBorder = ObsidianDigitKeyBorder,
    digitKeyText = ObsidianTextPrimary,
    operatorKeyBg = ObsidianOperatorKey,
    operatorKeyBorder = Color(0xFF394252),
    operatorKeyText = ObsidianOperatorText,
    scientificKeyBg = ObsidianSciKey,
    scientificKeyBorder = ObsidianSciKeyBorder,
    scientificKeyText = ObsidianSciText,
    scientificActiveBg = ObsidianSciActiveBg,
    scientificActiveText = SignalTeal,
    controlKeyBg = ObsidianControlKey,
    controlKeyBorder = Color(0xFF453136),
    controlKeyText = ObsidianControlText,
    equalsKeyBg = SignalOrange,
    equalsKeyText = PureWhite,
    textPrimary = ObsidianTextPrimary,
    textSecondary = ObsidianTextSecondary,
    accentPrimary = SignalOrange,
    accentScientific = SignalTeal,
    errorText = ObsidianControlText
)

val LightCalculatorColors = CalculatorColors(
    canvasBackground = CeramicBackground,
    displayTop = CeramicDisplayTop,
    displayBottom = CeramicDisplayBottom,
    displayBorder = CeramicDisplayBorder,
    chromeSurface = CeramicSurface,
    digitKeyBg = CeramicDigitKey,
    digitKeyBorder = CeramicDigitKeyBorder,
    digitKeyText = CeramicTextPrimary,
    operatorKeyBg = CeramicOperatorKey,
    operatorKeyBorder = Color(0xFFD5CFC2),
    operatorKeyText = CeramicOperatorText,
    scientificKeyBg = CeramicSciKey,
    scientificKeyBorder = CeramicSciKeyBorder,
    scientificKeyText = CeramicSciText,
    scientificActiveBg = CeramicSciActiveBg,
    scientificActiveText = SignalTealDark,
    controlKeyBg = CeramicControlKey,
    controlKeyBorder = Color(0xFFE7C7C4),
    controlKeyText = CeramicControlText,
    equalsKeyBg = SignalOrange,
    equalsKeyText = PureWhite,
    textPrimary = CeramicTextPrimary,
    textSecondary = CeramicTextSecondary,
    accentPrimary = SignalOrange,
    accentScientific = SignalTealDark,
    errorText = CeramicControlText
)

val LocalCalculatorColors = staticCompositionLocalOf { DarkCalculatorColors }
