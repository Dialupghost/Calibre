package com.calibre.launcher.presentation

import android.net.Uri
import com.calibre.launcher.data.db.AppEntity
import com.calibre.launcher.data.db.FolderEntity
import com.calibre.launcher.data.db.ImportedFontEntity
import com.calibre.launcher.data.prefs.BackgroundSurface
import com.calibre.launcher.data.prefs.DockStyle
import com.calibre.launcher.data.prefs.ChromeDensity
import com.calibre.launcher.data.prefs.ClockFormat
import com.calibre.launcher.data.prefs.ColorMode
import com.calibre.launcher.data.prefs.DialLayout
import com.calibre.launcher.data.prefs.FlapAnimationStyle
import com.calibre.launcher.data.prefs.Handedness
import com.calibre.launcher.data.prefs.HapticLevel
import com.calibre.launcher.data.prefs.HeaderStyle
import com.calibre.launcher.data.prefs.ScrollFeel
import com.calibre.launcher.data.prefs.TypographySlotConfig
import com.calibre.launcher.data.prefs.UserPreferences
import com.calibre.launcher.data.theme.CalibreTheme
import com.calibre.launcher.data.theme.ThemeCollection
import com.calibre.launcher.domain.color.ColorResolver
import com.calibre.launcher.domain.color.GeneratedThemeDraft
import com.calibre.launcher.domain.color.ResolvedPalette
import com.calibre.launcher.platform.apps.AppShortcutItem

enum class AppSurface {
    HOME,
    THEME_STUDIO,
    ORGANIZER,
    ONBOARDING
}

sealed interface DialItem {
    val slotId: String
    val indexNumber: Int // 1-based tabular index (01, 02...)
    val label: String
    val overrideColorHex: String?
    val overrideScale: Float?
    val overrideCase: String?
    val overrideFontId: String?
    val unreadCount: Int
    val isPlayingMedia: Boolean

    data class SoloApp(
        override val slotId: String,
        override val indexNumber: Int,
        val app: AppEntity,
        override val unreadCount: Int,
        override val isPlayingMedia: Boolean
    ) : DialItem {
        override val label: String
            get() = if (app.isWorkProfile) "${app.displayName} [W]" else app.displayName
        override val overrideColorHex: String? get() = app.overrideColorHex
        override val overrideScale: Float? get() = app.overrideScale
        override val overrideCase: String? get() = app.overrideCase
        override val overrideFontId: String? get() = app.overrideFontId
    }

    data class Folder(
        override val slotId: String,
        override val indexNumber: Int,
        val folder: FolderEntity,
        val members: List<AppEntity>,
        override val unreadCount: Int,
        override val isPlayingMedia: Boolean
    ) : DialItem {
        override val label: String get() = folder.title
        override val overrideColorHex: String? get() = folder.categoryColorHex
        override val overrideScale: Float? get() = folder.overrideScale
        override val overrideCase: String? get() = folder.overrideCase
        override val overrideFontId: String? get() = folder.overrideFontId
    }
}

data class MainUiState(
    val surface: AppSurface = AppSurface.HOME,
    val prefs: UserPreferences = UserPreferences(),
    val activeTheme: CalibreTheme = CalibreTheme(
        id = "red_gospel",
        name = "Red Gospel",
        subtitle = "Ink collage, bone-white type, blood-red cut",
        collectionCode = "A",
        collectionTitle = "A · Red Ink & Ruin",
        bgHex = "#070707",
        restingHex = "#6E6A6F",
        activeHex = "#F4F0EA",
        accentHex = "#E1062C"
    ),
    val palette: ResolvedPalette = ColorResolver.resolvePalette(
        CalibreTheme(
            id = "red_gospel",
            name = "Red Gospel",
            subtitle = "",
            collectionCode = "A",
            collectionTitle = "",
            bgHex = "#070707",
            restingHex = "#6E6A6F",
            activeHex = "#F4F0EA",
            accentHex = "#E1062C"
        )
    ),
    val curatedCollections: List<ThemeCollection> = emptyList(),
    val customThemes: List<CalibreTheme> = emptyList(),
    val importedFonts: List<ImportedFontEntity> = emptyList(),
    val allApps: List<AppEntity> = emptyList(),
    val visibleApps: List<AppEntity> = emptyList(),
    val hiddenApps: List<AppEntity> = emptyList(),
    val folders: List<FolderEntity> = emptyList(),
    val folderMembers: Map<String, List<AppEntity>> = emptyMap(),
    val dialItems: List<DialItem> = emptyList(),
    val activeDialIndex: Int = 0,
    val expandedFolderId: String? = null,
    val isAllAppsMode: Boolean = false,
    val pendingLaunchApp: AppEntity? = null,
    val searchQuery: String = "",
    val searchResults: List<AppEntity> = emptyList(),
    val unreadCounts: Map<String, Int> = emptyMap(),
    val playingPackages: Set<String> = emptySet(),
    val actionSheetApp: AppEntity? = null,
    val actionSheetShortcuts: List<AppShortcutItem> = emptyList(),
    val randomDraft: GeneratedThemeDraft? = null,
    val randomMood: String = "any",
    val lockedColorSlots: Set<String> = emptySet(),
    val statusMessage: String? = null
)

sealed interface MainIntent {
    data class OpenSurface(val surface: AppSurface) : MainIntent
    data class LaunchApp(val app: AppEntity) : MainIntent
    data class ToggleFolder(val folderId: String) : MainIntent
    data object CollapseFolder : MainIntent
    data class SetActiveDialIndex(val index: Int, val triggerFeedback: Boolean = true) : MainIntent
    data object ToggleAllAppsMode : MainIntent
    data class UpdateSearchQuery(val query: String) : MainIntent
    data object FlipHandednessSticky : MainIntent

    // Action sheet
    data class OpenAppActionSheet(val app: AppEntity) : MainIntent
    data object DismissActionSheet : MainIntent
    data class TogglePinSoloApp(val app: AppEntity) : MainIntent
    data class RenameAppAlias(val componentKey: String, val alias: String?) : MainIntent
    data class SetAppHidden(val componentKey: String, val hidden: Boolean) : MainIntent
    data class UpdateAppStyleOverride(
        val componentKey: String,
        val colorHex: String?,
        val scale: Float?,
        val textCase: String?,
        val fontId: String?
    ) : MainIntent
    data class LaunchShortcut(val shortcut: AppShortcutItem) : MainIntent
    data class OpenAppInfo(val app: AppEntity) : MainIntent
    data class UninstallApp(val app: AppEntity) : MainIntent

    // Organizer & Folders
    data class CreateFolder(val title: String) : MainIntent
    data class RenameFolder(val folderId: String, val title: String) : MainIntent
    data class SetFolderColor(val folderId: String, val colorHex: String?) : MainIntent
    data class DeleteFolder(val folderId: String) : MainIntent
    data class ToggleAppInFolder(val folderId: String, val componentKey: String) : MainIntent
    data class MoveDialSlot(val fromIndex: Int, val toIndex: Int) : MainIntent
    data object ResetDialDefaults : MainIntent
    data object RerunOnboarding : MainIntent

    // Theme & Typography Studio
    data class SelectTheme(val themeId: String) : MainIntent
    data class SetColorMode(val mode: ColorMode) : MainIntent
    data class SetBackgroundSurface(val surface: BackgroundSurface) : MainIntent
    data class SetWallpaperScrim(val alpha: Float) : MainIntent
    data class SetWallpaperBlur(val radius: Float) : MainIntent
    data class SetLayout(val layout: DialLayout) : MainIntent
    data class SetChromeDensity(val density: ChromeDensity) : MainIntent
    data class SetHandedness(val handedness: Handedness) : MainIntent
    data class SetStealthIdle(val enabled: Boolean) : MainIntent
    data class SetAutoLaunchSingleMatch(val enabled: Boolean) : MainIntent
    data class SetFlapAnimation(val style: FlapAnimationStyle) : MainIntent
    data class SetHapticLevel(val level: HapticLevel) : MainIntent
    data class SetSynthClickAudio(val enabled: Boolean) : MainIntent
    data class SetShowWorkProfile(val show: Boolean) : MainIntent
    data class SetClockFormat(val format: ClockFormat) : MainIntent
    data class SetHeaderStyle(val style: HeaderStyle) : MainIntent
    data class SetScrollFeel(val feel: ScrollFeel) : MainIntent
    data class SetDockStyle(val style: DockStyle) : MainIntent
    data class SetConfirmAppLaunch(val confirm: Boolean) : MainIntent
    data class SetShowNotificationPips(val show: Boolean) : MainIntent
    data class ImportBackupJson(val json: String) : MainIntent
    data object ConfirmPendingLaunch : MainIntent
    data object DismissPendingLaunch : MainIntent
    data class SetShowBattery(val show: Boolean) : MainIntent
    data class UpdateTypographySlot(val prefix: String, val config: TypographySlotConfig) : MainIntent
    data class ImportFontUri(val uri: Uri) : MainIntent
    data class DeleteImportedFont(val font: ImportedFontEntity) : MainIntent

    // Randomizer & Custom Themes
    data class SetRandomMood(val mood: String) : MainIntent
    data class ToggleColorLock(val slotKey: String) : MainIntent
    data object RollRandomPalette : MainIntent
    data object RerollToskovatName : MainIntent
    data class SaveCustomTheme(
        val name: String,
        val bgHex: String,
        val restingHex: String,
        val activeHex: String,
        val accentHex: String,
        val accent2Hex: String?
    ) : MainIntent
    data class DeleteCustomTheme(val themeId: String) : MainIntent

    // Onboarding
    data class CompleteOnboarding(
        val selectedAppKeys: Set<String>,
        val selectedFolderTitles: List<String>
    ) : MainIntent
    data object ClearStatusMessage : MainIntent
}
