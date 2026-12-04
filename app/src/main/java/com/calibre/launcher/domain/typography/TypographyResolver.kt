package com.calibre.launcher.domain.typography

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.calibre.launcher.data.db.ImportedFontEntity
import com.calibre.launcher.data.font.FontManager
import com.calibre.launcher.data.prefs.TextCaseMode
import com.calibre.launcher.data.prefs.TypographySlotConfig

object TypographyResolver {

    fun formatText(
        raw: String,
        slotCase: TextCaseMode,
        overrideCase: String? = null
    ): String {
        val effective = overrideCase
            ?.let { runCatching { TextCaseMode.valueOf(it) }.getOrNull() }
            ?: slotCase

        return when (effective) {
            TextCaseMode.UPPERCASE -> raw.uppercase()
            TextCaseMode.LOWERCASE -> raw.lowercase()
            TextCaseMode.TITLE -> raw.split(" ").joinToString(" ") { word ->
                word.lowercase().replaceFirstChar { it.uppercase() }
            }
            TextCaseMode.AS_IS -> raw
        }
    }

    fun resolveStyle(
        slot: TypographySlotConfig,
        fontManager: FontManager,
        importedFonts: List<ImportedFontEntity>,
        overrideFontId: String? = null,
        overrideScale: Float? = null
    ): TextStyle {
        val fontId = overrideFontId?.takeIf { it.isNotBlank() } ?: slot.fontId
        val family: FontFamily = fontManager.resolveFontFamily(fontId, importedFonts)
        val scale = (overrideScale ?: 1f).coerceIn(0.75f, 1.5f)
        val clampedWeight = slot.weight.coerceIn(100, 900)

        return TextStyle(
            fontFamily = family,
            fontSize = (slot.sizeSp * scale).sp,
            fontWeight = FontWeight(clampedWeight),
            letterSpacing = slot.letterSpacingEm.em
        )
    }
}
