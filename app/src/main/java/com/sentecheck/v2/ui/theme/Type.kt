package com.sentecheck.v2.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Display font (DM Serif Display equivalent) — Noto Serif is available on all
// Android devices and gives the same authoritative look for hero numbers.
// Replace FontFamily.Serif with actual DM Serif Display TTFs when bundled.
private val DisplayFont = FontFamily.Serif

// UI font (DM Sans equivalent) — system default (Roboto) is clean and legible.
// Replace FontFamily.Default with actual DM Sans TTFs when bundled.
private val UiFont = FontFamily.Default

val Typography = Typography(
    // Hero numbers — monthly total on dashboard (28sp Bold, serif)
    headlineMedium = TextStyle(
        fontFamily   = DisplayFont,
        fontWeight   = FontWeight.Bold,
        fontSize     = 28.sp,
        lineHeight   = 34.sp,
        letterSpacing = 0.sp
    ),
    // Screen titles (20sp SemiBold)
    titleLarge = TextStyle(
        fontFamily   = UiFont,
        fontWeight   = FontWeight.SemiBold,
        fontSize     = 20.sp,
        lineHeight   = 26.sp,
        letterSpacing = 0.sp
    ),
    // Section headers, card titles (16sp Medium)
    titleMedium = TextStyle(
        fontFamily   = UiFont,
        fontWeight   = FontWeight.Medium,
        fontSize     = 16.sp,
        lineHeight   = 22.sp,
        letterSpacing = 0.sp
    ),
    // Sub-section labels (14sp Medium)
    titleSmall = TextStyle(
        fontFamily   = UiFont,
        fontWeight   = FontWeight.Medium,
        fontSize     = 14.sp,
        lineHeight   = 20.sp,
        letterSpacing = 0.sp
    ),
    // Body text, transaction names (16sp Regular)
    bodyLarge = TextStyle(
        fontFamily   = UiFont,
        fontWeight   = FontWeight.Normal,
        fontSize     = 16.sp,
        lineHeight   = 24.sp,
        letterSpacing = 0.sp
    ),
    // Transaction names, merchant rows (14sp Regular)
    bodyMedium = TextStyle(
        fontFamily   = UiFont,
        fontWeight   = FontWeight.Normal,
        fontSize     = 14.sp,
        lineHeight   = 20.sp,
        letterSpacing = 0.sp
    ),
    // Metadata, dates, subtitles (12sp Regular)
    bodySmall = TextStyle(
        fontFamily   = UiFont,
        fontWeight   = FontWeight.Normal,
        fontSize     = 12.sp,
        lineHeight   = 16.sp,
        letterSpacing = 0.sp
    ),
    // Category pills, labels (11sp Medium, slight letter-spacing)
    labelSmall = TextStyle(
        fontFamily    = UiFont,
        fontWeight    = FontWeight.Medium,
        fontSize      = 11.sp,
        lineHeight    = 14.sp,
        letterSpacing = 0.8.sp
    ),
    // Secondary labels (12sp)
    labelMedium = TextStyle(
        fontFamily   = UiFont,
        fontWeight   = FontWeight.Normal,
        fontSize     = 12.sp,
        lineHeight   = 16.sp,
        letterSpacing = 0.sp
    ),
    // Buttons, interactive labels (14sp Medium)
    labelLarge = TextStyle(
        fontFamily   = UiFont,
        fontWeight   = FontWeight.Medium,
        fontSize     = 14.sp,
        lineHeight   = 20.sp,
        letterSpacing = 0.sp
    ),
)
