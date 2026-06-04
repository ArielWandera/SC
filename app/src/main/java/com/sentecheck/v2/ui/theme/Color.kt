package com.sentecheck.v2.ui.theme

import androidx.compose.ui.graphics.Color

// ── Brand ───────────────────────────────────────────────────────────────────
val GoldAccent       = Color(0xFFFFD166)  // Uganda MoMo yellow — primary accent
val GoldAccentDark   = Color(0xFFD4A017)  // darker gold for light bg contrast

// ── Dark theme ───────────────────────────────────────────────────────────────
val NearBlack        = Color(0xFF0E0E10)  // background — not pure black, softer edges
val DarkSurface      = Color(0xFF1A1A1F)  // card backgrounds, bottom nav, sheets
val DarkSurfaceRaised = Color(0xFF242429) // elevated cards, modal sheets

// ── Semantic ──────────────────────────────────────────────────────────────────
val PositiveGreen    = Color(0xFF3DDC84)  // money in — Android green, universal signal
val NegativeRed      = Color(0xFFFF6B6B)  // money out — soft red, alarming but not hostile

// ── Dark text ─────────────────────────────────────────────────────────────────
val TextPrimaryDark  = Color(0xFFF5F5F7)  // never pure white on dark
val TextSecondaryDark = Color(0xFF8A8A9A)
val TextDisabledDark = Color(0xFF4A4A58)

// ── Light theme ───────────────────────────────────────────────────────────────
val LightBackground  = Color(0xFFFAFAF8)
val LightSurface     = Color(0xFFFFFFFF)
val LightSurfaceVar  = Color(0xFFF0EFE8)
val TextPrimaryLight = Color(0xFF0E0E10)
val TextSecondaryLight = Color(0xFF666666)
val ErrorLight       = Color(0xFFB00020)

// ── Category colours ──────────────────────────────────────────────────────────
val CategoryBetting       = Color(0xFFE53935)
val CategoryFood          = Color(0xFFFB8C00)
val CategoryTransport     = Color(0xFF1E88E5)
val CategoryUtilities     = Color(0xFF00897B)
val CategoryShopping      = Color(0xFF8E24AA)
val CategoryEntertainment = Color(0xFFD81B60)
val CategoryBusiness      = Color(0xFF546E7A)
val CategoryOther         = Color(0xFF90A4AE)

fun categoryColor(category: String): Color = when (category) {
    "BETTING"       -> CategoryBetting
    "FOOD"          -> CategoryFood
    "TRANSPORT"     -> CategoryTransport
    "UTILITIES"     -> CategoryUtilities
    "SHOPPING"      -> CategoryShopping
    "ENTERTAINMENT" -> CategoryEntertainment
    "BUSINESS"      -> CategoryBusiness
    else            -> CategoryOther
}

fun categoryLabel(category: String): String = when (category) {
    "BETTING"       -> "Betting"
    "FOOD"          -> "Food"
    "TRANSPORT"     -> "Transport"
    "UTILITIES"     -> "Utilities"
    "SHOPPING"      -> "Shopping"
    "ENTERTAINMENT" -> "Entertainment"
    "BUSINESS"      -> "Business"
    else            -> "Other"
}
