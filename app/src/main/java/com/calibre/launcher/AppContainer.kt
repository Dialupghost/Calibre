package com.calibre.launcher

import android.content.Context
import com.calibre.launcher.data.db.CalibreDatabase
import com.calibre.launcher.data.font.FontManager
import com.calibre.launcher.data.prefs.PreferencesRepository
import com.calibre.launcher.data.theme.ThemeRepository
import com.calibre.launcher.platform.apps.AppDiscoveryService
import com.calibre.launcher.platform.audio.SynthClickAudio
import com.calibre.launcher.platform.haptics.HapticEngine
import com.calibre.launcher.platform.wallpaper.WallpaperPaletteExtractor
import com.calibre.launcher.presentation.MainViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Lightweight manual dependency injection container (no Hilt/Dagger/Koin boilerplate).
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database = CalibreDatabase.create(appContext)
    val preferencesRepository = PreferencesRepository(appContext)
    val themeRepository = ThemeRepository(appContext, database.customThemeDao())
    val fontManager = FontManager(appContext, database.importedFontDao())
    val appDiscoveryService = AppDiscoveryService(appContext, database.appDao(), appScope)
    val hapticEngine = HapticEngine(appContext)
    val synthClickAudio = SynthClickAudio(appContext)
    val wallpaperPaletteExtractor = WallpaperPaletteExtractor(appContext)

    val mainViewModel: MainViewModel by lazy {
        MainViewModel(
            appContext = appContext,
            database = database,
            preferencesRepository = preferencesRepository,
            themeRepository = themeRepository,
            fontManager = fontManager,
            appDiscoveryService = appDiscoveryService,
            hapticEngine = hapticEngine,
            synthClickAudio = synthClickAudio,
            wallpaperPaletteExtractor = wallpaperPaletteExtractor,
            scope = appScope
        )
    }
}
