package com.calibre.launcher.data.theme

data class CalibreTheme(
    val id: String,
    val name: String,
    val subtitle: String,
    val collectionCode: String,
    val collectionTitle: String,
    val bgHex: String,
    val restingHex: String,
    val activeHex: String,
    val accentHex: String,
    val accent2Hex: String? = null,
    val showcaseMode: String = "Monochrome + Accent",
    val isDynamic: Boolean = false,
    val isCustom: Boolean = false
)

data class ThemeCollection(
    val code: String,
    val title: String,
    val themes: List<CalibreTheme>
)
