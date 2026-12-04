package com.calibre.launcher.platform.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.ui.graphics.Color
import com.calibre.launcher.data.theme.CalibreTheme
import com.calibre.launcher.domain.color.ColorResolver

/**
 * Extracts adaptive colors for the "Borrowed Light" theme:
 * - Android 12+ (API 31+): Material You dynamicDarkColorScheme
 * - Android 10-11 (API 29-30): WallpaperManager.getWallpaperColors() (no storage perm needed)
 */
class WallpaperPaletteExtractor(private val context: Context) {

    fun extractBorrowedLight(baseTheme: CalibreTheme): CalibreTheme {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val scheme = dynamicDarkColorScheme(context)
                baseTheme.copy(
                    bgHex = ColorResolver.toHex(scheme.background),
                    restingHex = ColorResolver.toHex(scheme.onSurfaceVariant),
                    activeHex = ColorResolver.toHex(scheme.onBackground),
                    accentHex = ColorResolver.toHex(scheme.primary),
                    accent2Hex = ColorResolver.toHex(scheme.tertiary)
                )
            } else {
                val wm = WallpaperManager.getInstance(context)
                val colors = wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                if (colors != null) {
                    val primary = Color(colors.primaryColor.toArgb())
                    val secondary = colors.secondaryColor?.let { Color(it.toArgb()) } ?: primary
                    baseTheme.copy(
                        accentHex = ColorResolver.toHex(primary),
                        accent2Hex = ColorResolver.toHex(secondary)
                    )
                } else {
                    baseTheme
                }
            }
        }.getOrDefault(baseTheme)
    }
}
