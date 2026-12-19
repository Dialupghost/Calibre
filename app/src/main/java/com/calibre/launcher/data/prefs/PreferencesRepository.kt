package com.calibre.launcher.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.calibreDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "calibre_prefs"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val ACTIVE_THEME_ID = stringPreferencesKey("active_theme_id")
        val COLOR_MODE = stringPreferencesKey("color_mode")
        val BACKGROUND_SURFACE = stringPreferencesKey("background_surface")
        val WALLPAPER_SCRIM = floatPreferencesKey("wallpaper_scrim")
        val WALLPAPER_BLUR = floatPreferencesKey("wallpaper_blur")
        val HANDEDNESS = stringPreferencesKey("handedness")
        val ACTIVE_LAYOUT = stringPreferencesKey("active_layout")
        val CHROME_DENSITY = stringPreferencesKey("chrome_density")
        val STEALTH_IDLE = booleanPreferencesKey("stealth_idle")
        val AUTO_LAUNCH_SEARCH = booleanPreferencesKey("auto_launch_search")
        val FLAP_ANIMATION = stringPreferencesKey("flap_animation")
        val HAPTIC_LEVEL = stringPreferencesKey("haptic_level")
        val SYNTH_CLICK_AUDIO = booleanPreferencesKey("synth_click_audio")
        val SHOW_WORK_PROFILE = booleanPreferencesKey("show_work_profile")
        val CLOCK_FORMAT = stringPreferencesKey("clock_format")
        val HEADER_STYLE = stringPreferencesKey("header_style")
        val SCROLL_FEEL = stringPreferencesKey("scroll_feel")
        val DOCK_STYLE = stringPreferencesKey("dock_style")
        val CONFIRM_APP_LAUNCH = booleanPreferencesKey("confirm_app_launch")
        val SHOW_NOTIFICATION_PIPS = booleanPreferencesKey("show_notification_pips")
        val SHOW_BATTERY = booleanPreferencesKey("show_battery")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")

        fun slotFont(prefix: String) = stringPreferencesKey("${prefix}_font")
        fun slotSize(prefix: String) = floatPreferencesKey("${prefix}_size")
        fun slotWeight(prefix: String) = intPreferencesKey("${prefix}_weight")
        fun slotTracking(prefix: String) = floatPreferencesKey("${prefix}_tracking")
        fun slotCase(prefix: String) = stringPreferencesKey("${prefix}_case")
    }

    val preferencesFlow: Flow<UserPreferences> = context.calibreDataStore.data.map { p ->
        val defaults = UserPreferences()
        UserPreferences(
            activeThemeId = p[Keys.ACTIVE_THEME_ID] ?: defaults.activeThemeId,
            colorMode = p[Keys.COLOR_MODE].toEnumOrDefault(defaults.colorMode),
            backgroundSurface = p[Keys.BACKGROUND_SURFACE].toEnumOrDefault(defaults.backgroundSurface),
            wallpaperScrimAlpha = p[Keys.WALLPAPER_SCRIM] ?: defaults.wallpaperScrimAlpha,
            wallpaperBlurRadius = p[Keys.WALLPAPER_BLUR] ?: defaults.wallpaperBlurRadius,
            handedness = p[Keys.HANDEDNESS].toEnumOrDefault(defaults.handedness),
            activeLayout = p[Keys.ACTIVE_LAYOUT].toEnumOrDefault(defaults.activeLayout),
            chromeDensity = p[Keys.CHROME_DENSITY].toEnumOrDefault(defaults.chromeDensity),
            stealthIdle = p[Keys.STEALTH_IDLE] ?: defaults.stealthIdle,
            autoLaunchSingleSearchMatch = p[Keys.AUTO_LAUNCH_SEARCH] ?: defaults.autoLaunchSingleSearchMatch,
            flapAnimationStyle = p[Keys.FLAP_ANIMATION].toEnumOrDefault(defaults.flapAnimationStyle),
            hapticLevel = p[Keys.HAPTIC_LEVEL].toEnumOrDefault(defaults.hapticLevel),
            synthClickAudioEnabled = p[Keys.SYNTH_CLICK_AUDIO] ?: defaults.synthClickAudioEnabled,
            showWorkProfile = p[Keys.SHOW_WORK_PROFILE] ?: defaults.showWorkProfile,
            clockFormat = p[Keys.CLOCK_FORMAT].toEnumOrDefault(defaults.clockFormat),
            headerStyle = p[Keys.HEADER_STYLE].toEnumOrDefault(defaults.headerStyle),
            scrollFeel = p[Keys.SCROLL_FEEL].toEnumOrDefault(defaults.scrollFeel),
            dockStyle = p[Keys.DOCK_STYLE].toEnumOrDefault(defaults.dockStyle),
            confirmAppLaunch = p[Keys.CONFIRM_APP_LAUNCH] ?: defaults.confirmAppLaunch,
            showNotificationPips = p[Keys.SHOW_NOTIFICATION_PIPS] ?: defaults.showNotificationPips,
            showBattery = p[Keys.SHOW_BATTERY] ?: defaults.showBattery,
            onboardingCompleted = p[Keys.ONBOARDING_COMPLETED] ?: defaults.onboardingCompleted,
            headerSlot = readSlot(p, "header", defaults.headerSlot),
            activeDialSlot = readSlot(p, "active", defaults.activeDialSlot),
            restingDialSlot = readSlot(p, "resting", defaults.restingDialSlot),
            folderRowSlot = readSlot(p, "folder", defaults.folderRowSlot)
        )
    }

    private fun readSlot(
        p: Preferences,
        prefix: String,
        default: TypographySlotConfig
    ): TypographySlotConfig = TypographySlotConfig(
        fontId = p[Keys.slotFont(prefix)] ?: default.fontId,
        sizeSp = p[Keys.slotSize(prefix)] ?: default.sizeSp,
        weight = p[Keys.slotWeight(prefix)] ?: default.weight,
        letterSpacingEm = p[Keys.slotTracking(prefix)] ?: default.letterSpacingEm,
        textCase = p[Keys.slotCase(prefix)].toEnumOrDefault(default.textCase)
    )

    suspend fun setActiveThemeId(themeId: String) {
        // Strictly colors-only: NEVER modifies fonts, sizes, casing, or chrome density.
        context.calibreDataStore.edit { it[Keys.ACTIVE_THEME_ID] = themeId }
    }

    suspend fun setColorMode(mode: ColorMode) {
        context.calibreDataStore.edit { it[Keys.COLOR_MODE] = mode.name }
    }

    suspend fun setBackgroundSurface(surface: BackgroundSurface) {
        context.calibreDataStore.edit { it[Keys.BACKGROUND_SURFACE] = surface.name }
    }

    suspend fun setWallpaperScrimAlpha(alpha: Float) {
        context.calibreDataStore.edit { it[Keys.WALLPAPER_SCRIM] = alpha.coerceIn(0f, 0.92f) }
    }

    suspend fun setWallpaperBlurRadius(radius: Float) {
        context.calibreDataStore.edit { it[Keys.WALLPAPER_BLUR] = radius.coerceIn(0f, 32f) }
    }

    suspend fun setHandedness(handedness: Handedness) {
        context.calibreDataStore.edit { it[Keys.HANDEDNESS] = handedness.name }
    }

    suspend fun setActiveLayout(layout: DialLayout) {
        context.calibreDataStore.edit { it[Keys.ACTIVE_LAYOUT] = layout.name }
    }

    suspend fun setChromeDensity(density: ChromeDensity) {
        context.calibreDataStore.edit { it[Keys.CHROME_DENSITY] = density.name }
    }

    suspend fun setStealthIdle(enabled: Boolean) {
        context.calibreDataStore.edit { it[Keys.STEALTH_IDLE] = enabled }
    }

    suspend fun setAutoLaunchSingleSearchMatch(enabled: Boolean) {
        context.calibreDataStore.edit { it[Keys.AUTO_LAUNCH_SEARCH] = enabled }
    }

    suspend fun setFlapAnimationStyle(style: FlapAnimationStyle) {
        context.calibreDataStore.edit { it[Keys.FLAP_ANIMATION] = style.name }
    }

    suspend fun setHapticLevel(level: HapticLevel) {
        context.calibreDataStore.edit { it[Keys.HAPTIC_LEVEL] = level.name }
    }

    suspend fun setSynthClickAudioEnabled(enabled: Boolean) {
        context.calibreDataStore.edit { it[Keys.SYNTH_CLICK_AUDIO] = enabled }
    }

    suspend fun setShowWorkProfile(show: Boolean) {
        context.calibreDataStore.edit { it[Keys.SHOW_WORK_PROFILE] = show }
    }

    suspend fun setClockFormat(format: ClockFormat) {
        context.calibreDataStore.edit { it[Keys.CLOCK_FORMAT] = format.name }
    }

    suspend fun setHeaderStyle(style: HeaderStyle) {
        context.calibreDataStore.edit { it[Keys.HEADER_STYLE] = style.name }
    }

    suspend fun setScrollFeel(feel: ScrollFeel) {
        context.calibreDataStore.edit { it[Keys.SCROLL_FEEL] = feel.name }
    }

    suspend fun setDockStyle(style: DockStyle) {
        context.calibreDataStore.edit { it[Keys.DOCK_STYLE] = style.name }
    }

    suspend fun setConfirmAppLaunch(confirm: Boolean) {
        context.calibreDataStore.edit { it[Keys.CONFIRM_APP_LAUNCH] = confirm }
    }

    suspend fun setShowNotificationPips(show: Boolean) {
        context.calibreDataStore.edit { it[Keys.SHOW_NOTIFICATION_PIPS] = show }
    }

    suspend fun setShowBattery(show: Boolean) {
        context.calibreDataStore.edit { it[Keys.SHOW_BATTERY] = show }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.calibreDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun updateTypographySlot(prefix: String, config: TypographySlotConfig) {
        context.calibreDataStore.edit {
            it[Keys.slotFont(prefix)] = config.fontId
            it[Keys.slotSize(prefix)] = config.sizeSp
            it[Keys.slotWeight(prefix)] = config.weight
            it[Keys.slotTracking(prefix)] = config.letterSpacingEm
            it[Keys.slotCase(prefix)] = config.textCase.name
        }
    }

    private inline fun <reified T : Enum<T>> String?.toEnumOrDefault(default: T): T =
        this?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default
}
