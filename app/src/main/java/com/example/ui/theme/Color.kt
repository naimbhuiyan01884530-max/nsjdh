package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Eye-comfort Light Paper palette (Calm Classic Word Slate Blue)
val WordBlueLight = Color(0xFF2B579A)
val WordBlueOnLight = Color(0xFFFFFFFF)
val WordBlueContainerLight = Color(0xFFDCE6F5)
val WordBlueOnContainerLight = Color(0xFF18355E)

val SlateTealLight = Color(0xFF3D687D)
val SlateTealContainerLight = Color(0xFFD6E7EE)
val SlateTealOnContainerLight = Color(0xFF14313D)

val DeskLight = Color(0xFFEEF1F5)
val PaperLight = Color(0xFFFAFBFD)
val ChromeLight = Color(0xFFF6F8FB)
val SurfaceVariantLight = Color(0xFFE6EAF0)
val InkLight = Color(0xFF1F242D)
val InkMutedLight = Color(0xFF5A6472)
val DividerLight = Color(0xFFD7DDE6)

// Eye-comfort Warm Sepia palette (low blue light for long sessions)
val WordBlueSepia = Color(0xFF355C8C)
val WordBlueOnSepia = Color(0xFFFDFBF7)
val WordBlueContainerSepia = Color(0xFFDCE0E6)
val WordBlueOnContainerSepia = Color(0xFF1B3352)

val DeskSepia = Color(0xFFE8E0D1)
val PaperSepia = Color(0xFFF6EFE2)
val ChromeSepia = Color(0xFFEDE5D6)
val SurfaceVariantSepia = Color(0xFFE1D8C7)
val InkSepia = Color(0xFF2B251C)
val InkMutedSepia = Color(0xFF695D4B)
val DividerSepia = Color(0xFFD4CBB8)

// Eye-comfort Calm Dark palette (soft slate, avoids harsh OLED black/white glare)
val WordBlueDark = Color(0xFF8AB1EC)
val WordBlueOnDark = Color(0xFF0E294D)
val WordBlueContainerDark = Color(0xFF223654)
val WordBlueOnContainerDark = Color(0xFFD3E2FA)

val SlateTealDark = Color(0xFF8EC2D6)
val SlateTealContainerDark = Color(0xFF1E3A47)
val SlateTealOnContainerDark = Color(0xFFCDE8F2)

val DeskDark = Color(0xFF14181E)
val PaperDark = Color(0xFF1D222B)
val ChromeDark = Color(0xFF181C24)
val SurfaceVariantDark = Color(0xFF262C38)
val InkDark = Color(0xFFE1E5EC)
val InkMutedDark = Color(0xFF98A3B5)
val DividerDark = Color(0xFF2F3644)

// Semantic status tones (muted & gentle)
val SoftDanger = Color(0xFFB34040)
val SoftDangerDark = Color(0xFFEB8A8A)
val SoftSuccess = Color(0xFF2F6F4E)
val SoftWarning = Color(0xFF9E6B1E)

// Curated document text colors (comfortable & printable)
val DocumentTextColors = listOf(
    0xFF1F242D.toInt(), // Charcoal
    0xFF4A5568.toInt(), // Slate Grey
    0xFF2B579A.toInt(), // Word Blue
    0xFF1D4E89.toInt(), // Deep Navy
    0xFF0F6B75.toInt(), // Teal
    0xFF2E6B47.toInt(), // Forest Green
    0xFF8C5A1B.toInt(), // Warm Amber
    0xFF9E3B3B.toInt(), // Muted Crimson
    0xFF6B3F7A.toInt(), // Plum
    0xFF7A3B1E.toInt(), // Sienna
    0xFF758191.toInt(), // Soft Steel
    0xFFE8ECF2.toInt(), // Soft White (for dark paper)
)

// Curated soft highlighter swatches
val DocumentHighlightColors = listOf(
    0x00000000,         // None
    0xFFFFF2A6.toInt(), // Soft Yellow
    0xFFC7F0C7.toInt(), // Soft Mint
    0xFFC6E5FA.toInt(), // Soft Sky
    0xFFFFD8C2.toInt(), // Soft Peach
    0xFFF7CDE1.toInt(), // Soft Rose
    0xFFE2D4F7.toInt(), // Soft Lavender
    0xFFDEE3EA.toInt(), // Soft Grey
)

// Page paper color presets
val PagePaperColors = listOf(
    0xFFFAFBFD.toInt(), // Soft White
    0xFFF6EFE2.toInt(), // Warm Sepia
    0xFFEEF4EE.toInt(), // Eye-Care Sage
    0xFFEBF1F8.toInt(), // Soft Mist Blue
    0xFFF0EDF5.toInt(), // Quiet Lavender
    0xFF1D222B.toInt(), // Calm Dark Paper
)
