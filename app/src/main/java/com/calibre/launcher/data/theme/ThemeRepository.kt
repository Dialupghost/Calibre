package com.calibre.launcher.data.theme

import android.content.Context
import com.calibre.launcher.data.db.CustomThemeDao
import com.calibre.launcher.data.db.CustomThemeEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.util.UUID

class ThemeRepository(
    private val context: Context,
    private val customThemeDao: CustomThemeDao
) {
    val curatedCollections: List<ThemeCollection> by lazy { loadCuratedFromAssets() }

    val curatedThemes: List<CalibreTheme> by lazy {
        curatedCollections.flatMap { it.themes }
    }

    val customThemesFlow: Flow<List<CalibreTheme>> =
        customThemeDao.observeCustomThemes().map { list ->
            list.map { entity ->
                CalibreTheme(
                    id = entity.id,
                    name = entity.name,
                    subtitle = entity.subtitle,
                    collectionCode = "SAVED",
                    collectionTitle = "Saved · Local Custom Themes",
                    bgHex = entity.bgHex,
                    restingHex = entity.restingHex,
                    activeHex = entity.activeHex,
                    accentHex = entity.accentHex,
                    accent2Hex = entity.accent2Hex,
                    showcaseMode = entity.colorMode,
                    isDynamic = false,
                    isCustom = true
                )
            }
        }

    suspend fun saveCustomTheme(
        name: String,
        subtitle: String,
        bgHex: String,
        restingHex: String,
        activeHex: String,
        accentHex: String,
        accent2Hex: String?,
        colorMode: String = "MONOCHROME_ACCENT"
    ): String {
        val id = "custom_${UUID.randomUUID().toString().take(8)}"
        customThemeDao.upsert(
            CustomThemeEntity(
                id = id,
                name = name.trim().ifEmpty { "Untitled Study" },
                subtitle = subtitle,
                bgHex = bgHex,
                restingHex = restingHex,
                activeHex = activeHex,
                accentHex = accentHex,
                accent2Hex = accent2Hex,
                colorMode = colorMode
            )
        )
        return id
    }

    suspend fun deleteCustomTheme(id: String) {
        customThemeDao.deleteById(id)
    }

    fun findById(id: String, customThemes: List<CalibreTheme>): CalibreTheme {
        return customThemes.firstOrNull { it.id == id }
            ?: curatedThemes.firstOrNull { it.id == id }
            ?: curatedThemes.first()
    }

    private fun loadCuratedFromAssets(): List<ThemeCollection> {
        val raw = context.assets.open("themes.json").bufferedReader().use { it.readText() }
        val root = JSONObject(raw)
        val collectionsArray = root.getJSONArray("collections")
        val result = mutableListOf<ThemeCollection>()
        for (i in 0 until collectionsArray.length()) {
            val colObj = collectionsArray.getJSONObject(i)
            val code = colObj.getString("code")
            val title = colObj.getString("title")
            val themesArr = colObj.getJSONArray("themes")
            val themes = mutableListOf<CalibreTheme>()
            for (j in 0 until themesArr.length()) {
                val t = themesArr.getJSONObject(j)
                themes += CalibreTheme(
                    id = t.getString("id"),
                    name = t.getString("name"),
                    subtitle = t.getString("subtitle"),
                    collectionCode = code,
                    collectionTitle = title,
                    bgHex = t.getString("bg"),
                    restingHex = t.getString("resting"),
                    activeHex = t.getString("active"),
                    accentHex = t.getString("accent"),
                    accent2Hex = if (t.isNull("accent2")) null else t.optString("accent2", null),
                    showcaseMode = t.optString("showcaseMode", "Monochrome + Accent"),
                    isDynamic = t.optBoolean("isDynamic", false),
                    isCustom = false
                )
            }
            result += ThemeCollection(code = code, title = title, themes = themes)
        }
        return result
    }
}
