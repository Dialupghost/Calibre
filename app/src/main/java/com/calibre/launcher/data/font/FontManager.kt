package com.calibre.launcher.data.font

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.FontFamily
import com.calibre.launcher.data.db.ImportedFontDao
import com.calibre.launcher.data.db.ImportedFontEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class CalibreFontOption(
    val id: String,
    val displayName: String,
    val category: String,
    val isImported: Boolean = false,
    val localFilePath: String? = null
)

class FontManager(
    private val context: Context,
    private val importedFontDao: ImportedFontDao
) {
    private val typefaceCache = ConcurrentHashMap<String, FontFamily>()

    val builtInFonts: List<CalibreFontOption> = listOf(
        CalibreFontOption("studio_mono", "Calibre Mono", "Instrument Monospace"),
        CalibreFontOption("studio_sans", "Calibre Sans", "Neo-Grotesk"),
        CalibreFontOption("studio_sans_display", "Calibre Display", "High-Contrast Grotesk"),
        CalibreFontOption("studio_serif", "Calibre Editorial", "Book Serif"),
        CalibreFontOption("studio_condensed", "Calibre Condensed", "Tight Technical"),
        CalibreFontOption("studio_system", "System Default", "Device Native")
    )

    val importedFontsFlow: Flow<List<ImportedFontEntity>> = importedFontDao.observeFonts()

    fun resolveFontFamily(fontId: String, importedFonts: List<ImportedFontEntity>): FontFamily {
        typefaceCache[fontId]?.let { return it }

        val resolved = when (fontId) {
            "studio_mono" -> FontFamily.Monospace
            "studio_sans" -> FontFamily.SansSerif
            "studio_sans_display" -> FontFamily.SansSerif
            "studio_serif" -> FontFamily.Serif
            "studio_condensed" -> FontFamily.SansSerif
            "studio_system" -> FontFamily.Default
            else -> {
                val imported = importedFonts.firstOrNull { it.id == fontId }
                if (imported != null) {
                    val file = File(imported.localFilePath)
                    if (file.exists()) {
                        runCatching { FontFamily(Typeface.createFromFile(file)) }
                            .getOrDefault(FontFamily.SansSerif)
                    } else {
                        FontFamily.SansSerif
                    }
                } else {
                    FontFamily.SansSerif
                }
            }
        }
        typefaceCache[fontId] = resolved
        return resolved
    }

    suspend fun importFontFromSaf(uri: Uri): Result<ImportedFontEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = queryDisplayName(uri) ?: "CustomFont_${System.currentTimeMillis()}.ttf"
            val ext = fileName.substringAfterLast('.', "").lowercase()
            require(ext == "ttf" || ext == "otf") { "Only .ttf and .otf font files are supported." }

            val fontsDir = File(context.filesDir, "fonts").apply { mkdirs() }
            val id = "imported_${UUID.randomUUID().toString().take(8)}"
            val destFile = File(fontsDir, "$id.$ext")

            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Unable to open selected font file.")

            // Validate that Android can load the Typeface
            val tf = Typeface.createFromFile(destFile)
            typefaceCache[id] = FontFamily(tf)

            val displayName = fileName.substringBeforeLast('.')
                .replace('_', ' ')
                .replace('-', ' ')
                .trim()
                .ifEmpty { "Imported Font" }

            val entity = ImportedFontEntity(
                id = id,
                displayName = displayName,
                localFilePath = destFile.absolutePath,
                supportsVariableAxes = false
            )
            importedFontDao.upsert(entity)
            entity
        }
    }

    suspend fun deleteImportedFont(font: ImportedFontEntity) = withContext(Dispatchers.IO) {
        typefaceCache.remove(font.id)
        runCatching { File(font.localFilePath).delete() }
        importedFontDao.deleteById(font.id)
    }

    private fun queryDisplayName(uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }
}
