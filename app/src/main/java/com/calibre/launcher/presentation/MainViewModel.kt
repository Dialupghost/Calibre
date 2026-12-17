package com.calibre.launcher.presentation

import android.content.Context
import com.calibre.launcher.data.db.AppEntity
import com.calibre.launcher.data.db.CalibreDatabase
import com.calibre.launcher.data.db.DialSlotEntity
import com.calibre.launcher.data.db.DialSlotSection
import com.calibre.launcher.data.db.FolderEntity
import com.calibre.launcher.data.db.FolderMemberEntity
import com.calibre.launcher.data.font.FontManager
import com.calibre.launcher.data.prefs.Handedness
import com.calibre.launcher.data.prefs.PreferencesRepository
import com.calibre.launcher.data.theme.ThemeRepository
import com.calibre.launcher.domain.color.ColorResolver
import com.calibre.launcher.domain.naming.ToskovatNameGenerator
import com.calibre.launcher.domain.search.SearchScorer
import com.calibre.launcher.platform.apps.AppDiscoveryService
import com.calibre.launcher.platform.audio.SynthClickAudio
import com.calibre.launcher.platform.haptics.HapticEngine
import com.calibre.launcher.platform.notifications.CalibreNotificationListener
import com.calibre.launcher.platform.wallpaper.WallpaperPaletteExtractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class MainViewModel(
    private val appContext: Context,
    private val database: CalibreDatabase,
    private val preferencesRepository: PreferencesRepository,
    private val themeRepository: ThemeRepository,
    val fontManager: FontManager,
    private val appDiscoveryService: AppDiscoveryService,
    private val hapticEngine: HapticEngine,
    private val synthClickAudio: SynthClickAudio,
    private val wallpaperPaletteExtractor: WallpaperPaletteExtractor,
    private val scope: CoroutineScope
) {
    private val _uiState = MutableStateFlow(
        MainUiState(
            curatedCollections = themeRepository.curatedCollections,
            randomDraft = ColorResolver.generateContrastCheckedPalette(
                moodId = "any",
                generatedName = ToskovatNameGenerator.generate()
            )
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        observeData()
    }

    private fun observeData() {
        val dbFlow = combine(
            database.appDao().observeAllApps(),
            database.folderDao().observeFolders(),
            database.folderDao().observeAllMembers(),
            database.dialSlotDao().observeSlots(),
            themeRepository.customThemesFlow
        ) { apps, folders, members, slots, customThemes ->
            DbSnapshot(apps, folders, members, slots, customThemes)
        }

        val platformFlow = combine(
            preferencesRepository.preferencesFlow,
            fontManager.importedFontsFlow,
            CalibreNotificationListener.unreadCounts,
            CalibreNotificationListener.playingPackages
        ) { prefs, fonts, unread, playing ->
            PlatformSnapshot(prefs, fonts, unread, playing)
        }

        scope.launch(Dispatchers.Default) {
            combine(dbFlow, platformFlow) { db, plat -> db to plat }
                .collect { (db, plat) ->
                    val prefs = plat.prefs
                    val rawTheme = themeRepository.findById(prefs.activeThemeId, db.customThemes)
                    val activeTheme = if (rawTheme.isDynamic) {
                        wallpaperPaletteExtractor.extractBorrowedLight(rawTheme)
                    } else {
                        rawTheme
                    }
                    val palette = ColorResolver.resolvePalette(activeTheme)

                    val filteredByProfile = if (prefs.showWorkProfile) {
                        db.apps
                    } else {
                        db.apps.filterNot { it.isWorkProfile }
                    }
                    val visibleApps = filteredByProfile.filterNot { it.isHidden }
                    val hiddenApps = filteredByProfile.filter { it.isHidden }
                    val appsByKey = filteredByProfile.associateBy { it.componentKey }
                    val foldersById = db.folders.associateBy { it.id }

                    val membersByFolder = db.members.groupBy { it.folderId }
                        .mapValues { (_, list) ->
                            list.sortedBy { it.sortOrder }
                                .mapNotNull { appsByKey[it.componentKey] }
                                .filterNot { it.isHidden }
                        }

                    val dialItems = buildDialItems(
                        slots = db.slots,
                        appsByKey = appsByKey,
                        foldersById = foldersById,
                        membersByFolder = membersByFolder,
                        visibleApps = visibleApps,
                        unreadCounts = plat.unread,
                        playingPackages = plat.playing
                    )

                    _uiState.update { prev ->
                        val nextSurface = if (!prefs.onboardingCompleted && prev.surface == AppSurface.HOME) {
                            AppSurface.ONBOARDING
                        } else if (prefs.onboardingCompleted && prev.surface == AppSurface.ONBOARDING) {
                            AppSurface.HOME
                        } else {
                            prev.surface
                        }

                        val searchResults = SearchScorer.filterAndRank(visibleApps, prev.searchQuery)
                        val clampedActiveIndex = if (dialItems.isEmpty()) 0
                        else prev.activeDialIndex.coerceIn(0, dialItems.lastIndex)
                        val validExpandedFolder = prev.expandedFolderId?.takeIf { it in foldersById }

                        prev.copy(
                            surface = nextSurface,
                            prefs = prefs,
                            activeTheme = activeTheme,
                            palette = palette,
                            customThemes = db.customThemes,
                            importedFonts = plat.fonts,
                            allApps = filteredByProfile,
                            visibleApps = visibleApps,
                            hiddenApps = hiddenApps,
                            folders = db.folders,
                            folderMembers = membersByFolder,
                            dialItems = dialItems,
                            activeDialIndex = clampedActiveIndex,
                            expandedFolderId = validExpandedFolder,
                            searchResults = searchResults,
                            unreadCounts = plat.unread,
                            playingPackages = plat.playing
                        )
                    }
                }
        }
    }

    private fun buildDialItems(
        slots: List<DialSlotEntity>,
        appsByKey: Map<String, AppEntity>,
        foldersById: Map<String, FolderEntity>,
        membersByFolder: Map<String, List<AppEntity>>,
        visibleApps: List<AppEntity>,
        unreadCounts: Map<String, Int>,
        playingPackages: Set<String>
    ): List<DialItem> {
        val result = mutableListOf<DialItem>()
        var idx = 1

        // Divided Continuous Loop: PINNED_SOLO first, then FOLDER
        val orderedSlots = slots.sortedWith(
            compareBy<DialSlotEntity> { if (it.section == DialSlotSection.PINNED_SOLO.name) 0 else 1 }
                .thenBy { it.sortOrder }
        )

        for (slot in orderedSlots) {
            if (slot.section == DialSlotSection.PINNED_SOLO.name) {
                val app = appsByKey[slot.targetId]?.takeUnless { it.isHidden } ?: continue
                result += DialItem.SoloApp(
                    slotId = slot.id,
                    indexNumber = idx++,
                    app = app,
                    unreadCount = unreadCounts[app.packageName] ?: 0,
                    isPlayingMedia = playingPackages.contains(app.packageName)
                )
            } else if (slot.section == DialSlotSection.FOLDER.name) {
                val folder = foldersById[slot.targetId] ?: continue
                val members = membersByFolder[folder.id].orEmpty()
                val unread = members.sumOf { unreadCounts[it.packageName] ?: 0 }
                val playing = members.any { playingPackages.contains(it.packageName) }
                result += DialItem.Folder(
                    slotId = slot.id,
                    indexNumber = idx++,
                    folder = folder,
                    members = members,
                    unreadCount = unread,
                    isPlayingMedia = playing
                )
            }
        }

        // Fallback if user hasn't pinned anything yet: show top 8 apps so dial is immediately usable
        if (result.isEmpty() && visibleApps.isNotEmpty()) {
            visibleApps.take(8).forEach { app ->
                result += DialItem.SoloApp(
                    slotId = "auto_${app.componentKey}",
                    indexNumber = idx++,
                    app = app,
                    unreadCount = unreadCounts[app.packageName] ?: 0,
                    isPlayingMedia = playingPackages.contains(app.packageName)
                )
            }
        }
        return result
    }

    fun onIntent(intent: MainIntent) {
        when (intent) {
            is MainIntent.OpenSurface -> _uiState.update {
                it.copy(surface = intent.surface, expandedFolderId = null, isAllAppsMode = false)
            }

            is MainIntent.LaunchApp -> {
                if (_uiState.value.prefs.confirmAppLaunch) {
                    _uiState.update { it.copy(pendingLaunchApp = intent.app) }
                } else {
                    appDiscoveryService.launchApp(intent.app)
                    _uiState.update { it.copy(expandedFolderId = null, isAllAppsMode = false, searchQuery = "") }
                }
            }

            MainIntent.ConfirmPendingLaunch -> {
                val app = _uiState.value.pendingLaunchApp
                _uiState.update { it.copy(pendingLaunchApp = null, expandedFolderId = null, isAllAppsMode = false, searchQuery = "") }
                if (app != null) appDiscoveryService.launchApp(app)
            }

            MainIntent.DismissPendingLaunch -> {
                _uiState.update { it.copy(pendingLaunchApp = null) }
            }

            is MainIntent.ToggleFolder -> {
                val prefs = _uiState.value.prefs
                hapticEngine.performDoubleClickLatch(prefs.hapticLevel)
                synthClickAudio.playLatchClick(prefs.synthClickAudioEnabled)
                _uiState.update { state ->
                    val next = if (state.expandedFolderId == intent.folderId) null else intent.folderId
                    state.copy(expandedFolderId = next)
                }
            }

            MainIntent.CollapseFolder -> _uiState.update { it.copy(expandedFolderId = null) }

            is MainIntent.SetActiveDialIndex -> {
                val state = _uiState.value
                if (intent.index != state.activeDialIndex && intent.triggerFeedback) {
                    hapticEngine.performDetentTick(state.prefs.hapticLevel)
                    synthClickAudio.playDetentTick(state.prefs.synthClickAudioEnabled)
                }
                _uiState.update { it.copy(activeDialIndex = intent.index) }
            }

            MainIntent.ToggleAllAppsMode -> {
                val prefs = _uiState.value.prefs
                hapticEngine.performDetentTick(prefs.hapticLevel)
                _uiState.update { state ->
                    val next = !state.isAllAppsMode
                    state.copy(
                        isAllAppsMode = next,
                        expandedFolderId = null,
                        searchQuery = "",
                        searchResults = state.visibleApps
                    )
                }
            }

            is MainIntent.UpdateSearchQuery -> {
                val results = SearchScorer.filterAndRank(_uiState.value.visibleApps, intent.query)
                _uiState.update { it.copy(searchQuery = intent.query, searchResults = results) }
                if (_uiState.value.prefs.autoLaunchSingleSearchMatch &&
                    intent.query.trim().length >= 2 &&
                    results.size == 1
                ) {
                    onIntent(MainIntent.LaunchApp(results.first()))
                }
            }

            MainIntent.FlipHandednessSticky -> {
                val prefs = _uiState.value.prefs
                val next = if (prefs.handedness == Handedness.RIGHT) Handedness.LEFT else Handedness.RIGHT
                hapticEngine.performDoubleClickLatch(prefs.hapticLevel)
                synthClickAudio.playLatchClick(prefs.synthClickAudioEnabled)
                scope.launch { preferencesRepository.setHandedness(next) }
            }

            is MainIntent.OpenAppActionSheet -> {
                val shortcuts = appDiscoveryService.getAppShortcuts(intent.app)
                _uiState.update { it.copy(actionSheetApp = intent.app, actionSheetShortcuts = shortcuts) }
            }

            MainIntent.DismissActionSheet -> _uiState.update {
                it.copy(actionSheetApp = null, actionSheetShortcuts = emptyList())
            }

            is MainIntent.TogglePinSoloApp -> scope.launch(Dispatchers.IO) {
                val existing = database.dialSlotDao().getSlots()
                val found = existing.firstOrNull {
                    it.section == DialSlotSection.PINNED_SOLO.name && it.targetId == intent.app.componentKey
                }
                if (found != null) {
                    database.dialSlotDao().deleteById(found.id)
                } else {
                    val nextOrder = existing.count { it.section == DialSlotSection.PINNED_SOLO.name }
                    database.dialSlotDao().upsert(
                        DialSlotEntity(
                            id = "solo_${UUID.randomUUID().toString().take(8)}",
                            section = DialSlotSection.PINNED_SOLO.name,
                            targetId = intent.app.componentKey,
                            sortOrder = nextOrder
                        )
                    )
                }
                _uiState.update { it.copy(actionSheetApp = null) }
            }

            is MainIntent.RenameAppAlias -> scope.launch(Dispatchers.IO) {
                database.appDao().updateAlias(intent.componentKey, intent.alias?.trim()?.ifEmpty { null })
            }

            is MainIntent.SetAppHidden -> scope.launch(Dispatchers.IO) {
                database.appDao().updateHidden(intent.componentKey, intent.hidden)
                if (intent.hidden) {
                    database.dialSlotDao().deleteByTargetId(intent.componentKey)
                }
                _uiState.update { it.copy(actionSheetApp = null) }
            }

            is MainIntent.UpdateAppStyleOverride -> scope.launch(Dispatchers.IO) {
                database.appDao().updateStyleOverride(
                    key = intent.componentKey,
                    colorHex = intent.colorHex?.takeIf { it.isNotBlank() },
                    scale = intent.scale,
                    textCase = intent.textCase,
                    fontId = intent.fontId
                )
            }

            is MainIntent.LaunchShortcut -> {
                appDiscoveryService.launchShortcut(intent.shortcut.shortcutInfo)
                _uiState.update { it.copy(actionSheetApp = null) }
            }

            is MainIntent.OpenAppInfo -> {
                appDiscoveryService.openAppInfo(intent.app)
                _uiState.update { it.copy(actionSheetApp = null) }
            }

            is MainIntent.UninstallApp -> {
                appDiscoveryService.requestUninstall(intent.app)
                _uiState.update { it.copy(actionSheetApp = null) }
            }

            is MainIntent.CreateFolder -> scope.launch(Dispatchers.IO) {
                val title = intent.title.trim()
                if (title.isEmpty()) return@launch
                val id = "folder_${UUID.randomUUID().toString().take(8)}"
                database.folderDao().upsert(FolderEntity(id = id, title = title))
                val existing = database.dialSlotDao().getSlots()
                val order = existing.count { it.section == DialSlotSection.FOLDER.name }
                database.dialSlotDao().upsert(
                    DialSlotEntity(
                        id = "slot_$id",
                        section = DialSlotSection.FOLDER.name,
                        targetId = id,
                        sortOrder = order
                    )
                )
            }

            is MainIntent.RenameFolder -> scope.launch(Dispatchers.IO) {
                val title = intent.title.trim()
                if (title.isEmpty()) return@launch
                val existing = database.folderDao().getFolders().firstOrNull { it.id == intent.folderId } ?: return@launch
                database.folderDao().upsert(existing.copy(title = title))
            }

            is MainIntent.SetFolderColor -> scope.launch(Dispatchers.IO) {
                val existing = database.folderDao().getFolders().firstOrNull { it.id == intent.folderId } ?: return@launch
                database.folderDao().upsert(existing.copy(categoryColorHex = intent.colorHex?.takeIf { it.isNotBlank() }))
            }

            is MainIntent.DeleteFolder -> scope.launch(Dispatchers.IO) {
                database.folderDao().deleteById(intent.folderId)
                database.dialSlotDao().deleteByTargetId(intent.folderId)
            }

            is MainIntent.ToggleAppInFolder -> scope.launch(Dispatchers.IO) {
                val members = database.folderDao().getMembersForFolder(intent.folderId)
                if (members.any { it.componentKey == intent.componentKey }) {
                    database.folderDao().removeMember(intent.folderId, intent.componentKey)
                } else {
                    database.folderDao().upsertMember(
                        FolderMemberEntity(
                            folderId = intent.folderId,
                            componentKey = intent.componentKey,
                            sortOrder = members.size
                        )
                    )
                }
            }

            is MainIntent.MoveDialSlot -> scope.launch(Dispatchers.IO) {
                val slots = database.dialSlotDao().getSlots().toMutableList()
                if (intent.fromIndex !in slots.indices || intent.toIndex !in slots.indices) return@launch
                val moved = slots.removeAt(intent.fromIndex)
                slots.add(intent.toIndex, moved)
                val updated = slots.mapIndexed { idx, slot -> slot.copy(sortOrder = idx) }
                database.dialSlotDao().upsertAll(updated)
            }

            MainIntent.ResetDialDefaults -> scope.launch(Dispatchers.IO) {
                database.dialSlotDao().clearAll()
                database.folderDao().clearAllFolders()
            }

            MainIntent.RerunOnboarding -> scope.launch {
                preferencesRepository.setOnboardingCompleted(false)
                _uiState.update { it.copy(surface = AppSurface.ONBOARDING) }
            }

            is MainIntent.SelectTheme -> scope.launch {
                preferencesRepository.setActiveThemeId(intent.themeId)
            }

            is MainIntent.SetColorMode -> scope.launch {
                preferencesRepository.setColorMode(intent.mode)
            }

            is MainIntent.SetBackgroundSurface -> scope.launch {
                preferencesRepository.setBackgroundSurface(intent.surface)
            }

            is MainIntent.SetWallpaperScrim -> scope.launch {
                preferencesRepository.setWallpaperScrimAlpha(intent.alpha)
            }

            is MainIntent.SetWallpaperBlur -> scope.launch {
                preferencesRepository.setWallpaperBlurRadius(intent.radius)
            }

            is MainIntent.SetLayout -> scope.launch {
                preferencesRepository.setActiveLayout(intent.layout)
            }

            is MainIntent.SetChromeDensity -> scope.launch {
                preferencesRepository.setChromeDensity(intent.density)
            }

            is MainIntent.SetHandedness -> scope.launch {
                preferencesRepository.setHandedness(intent.handedness)
            }

            is MainIntent.SetStealthIdle -> scope.launch {
                preferencesRepository.setStealthIdle(intent.enabled)
            }

            is MainIntent.SetAutoLaunchSingleMatch -> scope.launch {
                preferencesRepository.setAutoLaunchSingleSearchMatch(intent.enabled)
            }

            is MainIntent.SetFlapAnimation -> scope.launch {
                preferencesRepository.setFlapAnimationStyle(intent.style)
            }

            is MainIntent.SetHapticLevel -> scope.launch {
                preferencesRepository.setHapticLevel(intent.level)
            }

            is MainIntent.SetSynthClickAudio -> scope.launch {
                preferencesRepository.setSynthClickAudioEnabled(intent.enabled)
            }

            is MainIntent.SetShowWorkProfile -> scope.launch {
                preferencesRepository.setShowWorkProfile(intent.show)
            }

            is MainIntent.SetClockFormat -> scope.launch {
                preferencesRepository.setClockFormat(intent.format)
            }

            is MainIntent.SetHeaderStyle -> scope.launch {
                preferencesRepository.setHeaderStyle(intent.style)
            }

            is MainIntent.SetScrollFeel -> scope.launch {
                preferencesRepository.setScrollFeel(intent.feel)
            }

            is MainIntent.SetConfirmAppLaunch -> scope.launch {
                preferencesRepository.setConfirmAppLaunch(intent.confirm)
            }

            is MainIntent.SetShowNotificationPips -> scope.launch {
                preferencesRepository.setShowNotificationPips(intent.show)
            }

            is MainIntent.ImportBackupJson -> scope.launch {
                runCatching {
                    val root = org.json.JSONObject(intent.json)
                    val prefsObj = root.optJSONObject("prefs") ?: return@runCatching
                    prefsObj.optString("themeId").takeIf { it.isNotBlank() }?.let { preferencesRepository.setActiveTheme(it) }
                    prefsObj.optString("layoutType").takeIf { it.isNotBlank() }?.let {
                        runCatching { preferencesRepository.setLayoutMode(com.calibre.launcher.data.prefs.LayoutMode.valueOf(it)) }
                    }
                    prefsObj.optString("chromeDensity").takeIf { it.isNotBlank() }?.let {
                        runCatching { preferencesRepository.setChromeDensity(com.calibre.launcher.data.prefs.ChromeDensity.valueOf(it)) }
                    }
                    prefsObj.optString("scrollFeel").takeIf { it.isNotBlank() }?.let {
                        runCatching { preferencesRepository.setScrollFeel(com.calibre.launcher.data.prefs.ScrollFeel.valueOf(it)) }
                    }
                    if (prefsObj.has("confirmAppLaunch")) {
                        preferencesRepository.setConfirmAppLaunch(prefsObj.getBoolean("confirmAppLaunch"))
                    }
                    if (prefsObj.has("showNotificationPips")) {
                        preferencesRepository.setShowNotificationPips(prefsObj.getBoolean("showNotificationPips"))
                    }
                }
            }

            is MainIntent.SetShowBattery -> scope.launch {
                preferencesRepository.setShowBattery(intent.show)
            }

            is MainIntent.UpdateTypographySlot -> scope.launch {
                preferencesRepository.updateTypographySlot(intent.prefix, intent.config)
            }

            is MainIntent.ImportFontUri -> scope.launch {
                val res = fontManager.importFontFromSaf(intent.uri)
                _uiState.update {
                    it.copy(
                        statusMessage = res.fold(
                            onSuccess = { font -> "Imported font: ${font.displayName}" },
                            onFailure = { err -> err.message ?: "Font import failed" }
                        )
                    )
                }
            }

            is MainIntent.DeleteImportedFont -> scope.launch {
                fontManager.deleteImportedFont(intent.font)
            }

            is MainIntent.SetRandomMood -> _uiState.update { it.copy(randomMood = intent.mood) }

            is MainIntent.ToggleColorLock -> _uiState.update { state ->
                val next = if (intent.slotKey in state.lockedColorSlots) {
                    state.lockedColorSlots - intent.slotKey
                } else {
                    state.lockedColorSlots + intent.slotKey
                }
                state.copy(lockedColorSlots = next)
            }

            MainIntent.RollRandomPalette -> _uiState.update { state ->
                val current = state.randomDraft
                val locked = buildMap {
                    if (current != null) {
                        if ("bg" in state.lockedColorSlots) put("bg", current.bgHex)
                        if ("resting" in state.lockedColorSlots) put("resting", current.restingHex)
                        if ("active" in state.lockedColorSlots) put("active", current.activeHex)
                        if ("accent" in state.lockedColorSlots) put("accent", current.accentHex)
                        if ("accent2" in state.lockedColorSlots) put("accent2", current.accent2Hex)
                    }
                }
                state.copy(
                    randomDraft = ColorResolver.generateContrastCheckedPalette(
                        moodId = state.randomMood,
                        generatedName = ToskovatNameGenerator.generate(),
                        lockedColors = locked
                    )
                )
            }

            MainIntent.RerollToskovatName -> _uiState.update { state ->
                val current = state.randomDraft ?: ColorResolver.generateContrastCheckedPalette(
                    moodId = state.randomMood,
                    generatedName = ToskovatNameGenerator.generate()
                )
                state.copy(randomDraft = current.copy(name = ToskovatNameGenerator.generate()))
            }

            is MainIntent.SaveCustomTheme -> scope.launch(Dispatchers.IO) {
                val id = themeRepository.saveCustomTheme(
                    name = intent.name,
                    subtitle = "Custom · saved locally",
                    bgHex = intent.bgHex,
                    restingHex = intent.restingHex,
                    activeHex = intent.activeHex,
                    accentHex = intent.accentHex,
                    accent2Hex = intent.accent2Hex
                )
                preferencesRepository.setActiveThemeId(id)
                _uiState.update { it.copy(statusMessage = "Saved theme: ${intent.name}") }
            }

            is MainIntent.DeleteCustomTheme -> scope.launch(Dispatchers.IO) {
                themeRepository.deleteCustomTheme(intent.themeId)
            }

            is MainIntent.CompleteOnboarding -> scope.launch(Dispatchers.IO) {
                val slots = mutableListOf<DialSlotEntity>()
                intent.selectedAppKeys.forEachIndexed { idx, key ->
                    slots += DialSlotEntity(
                        id = "solo_${UUID.randomUUID().toString().take(8)}",
                        section = DialSlotSection.PINNED_SOLO.name,
                        targetId = key,
                        sortOrder = idx
                    )
                }
                if (intent.selectedFolderTitles.isNotEmpty()) {
                    val installedApps = database.appDao().getAllApps().filterNot { it.isHidden }
                    val folderKeywords = mapOf(
                        "TALK" to listOf("message", "sms", "phone", "dialer", "whatsapp", "telegram", "signal", "discord", "mail", "gmail", "contacts", "chat"),
                        "PLAY" to listOf("game", "play", "steam", "twitch", "chess", "puzzle", "xbox", "playstation"),
                        "TOOLS" to listOf("camera", "clock", "calc", "settings", "files", "notes", "keep", "recorder", "compass", "weather", "flashlight"),
                        "WORK" to listOf("docs", "sheets", "drive", "slack", "teams", "zoom", "notion", "outlook", "calendar", "office", "pdf", "github"),
                        "MEDIA" to listOf("spotify", "music", "youtube", "netflix", "podcast", "gallery", "photos", "vlc", "audible", "kindle", "radio"),
                        "GO" to listOf("maps", "waze", "uber", "lyft", "transit", "flight", "airbnb", "wallet", "pay", "bank", "browser", "chrome", "firefox"),
                        "SOCIAL" to listOf("instagram", "reddit", "twitter", "facebook", "tiktok", "snapchat", "threads", "bluesky", "linkedin"),
                        "FINANCE" to listOf("bank", "wallet", "pay", "venmo", "cash", "paypal", "robinhood", "coinbase", "chase", "credit"),
                        "CREATE" to listOf("camera", "photo", "lightroom", "canva", "figma", "sketch", "draw", "edit", "studio", "music")
                    )
                    intent.selectedFolderTitles.forEachIndexed { idx, rawTitle ->
                        val title = rawTitle.trim().uppercase()
                        if (title.isEmpty()) return@forEachIndexed
                        val fId = "folder_${title.lowercase().replace(' ', '_')}_$idx"
                        database.folderDao().upsert(FolderEntity(id = fId, title = title))
                        slots += DialSlotEntity(
                            id = "slot_$fId",
                            section = DialSlotSection.FOLDER.name,
                            targetId = fId,
                            sortOrder = idx
                        )
                        val keywords = folderKeywords[title].orEmpty()
                        val matched = if (keywords.isNotEmpty()) {
                            installedApps.filter { app ->
                                val hay = "${app.systemLabel} ${app.packageName}".lowercase()
                                keywords.any { kw -> hay.contains(kw) }
                            }.take(6)
                        } else {
                            emptyList()
                        }
                        if (matched.isNotEmpty()) {
                            database.folderDao().upsertMembers(
                                matched.mapIndexed { mIdx, app ->
                                    FolderMemberEntity(fId, app.componentKey, mIdx)
                                }
                            )
                        }
                    }
                }
                if (slots.isNotEmpty()) {
                    database.dialSlotDao().clearAll()
                    database.dialSlotDao().upsertAll(slots)
                }
                preferencesRepository.setOnboardingCompleted(true)
                _uiState.update { it.copy(surface = AppSurface.HOME) }
            }

            MainIntent.ClearStatusMessage -> _uiState.update { it.copy(statusMessage = null) }
        }
    }

    private data class DbSnapshot(
        val apps: List<AppEntity>,
        val folders: List<FolderEntity>,
        val members: List<FolderMemberEntity>,
        val slots: List<DialSlotEntity>,
        val customThemes: List<com.calibre.launcher.data.theme.CalibreTheme>
    )

    private data class PlatformSnapshot(
        val prefs: com.calibre.launcher.data.prefs.UserPreferences,
        val fonts: List<com.calibre.launcher.data.db.ImportedFontEntity>,
        val unread: Map<String, Int>,
        val playing: Set<String>
    )
}
