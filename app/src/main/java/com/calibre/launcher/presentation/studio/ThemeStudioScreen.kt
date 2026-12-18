package com.calibre.launcher.presentation.studio

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calibre.launcher.data.font.FontManager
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
import com.calibre.launcher.data.prefs.TextCaseMode
import com.calibre.launcher.data.prefs.TypographySlotConfig
import com.calibre.launcher.data.theme.CalibreTheme
import com.calibre.launcher.domain.color.ColorResolver
import com.calibre.launcher.platform.notifications.CalibreNotificationListener
import com.calibre.launcher.presentation.AppSurface
import com.calibre.launcher.presentation.MainIntent
import com.calibre.launcher.presentation.MainUiState

@Composable
fun ThemeStudioScreen(
    state: MainUiState,
    fontManager: FontManager,
    onIntent: (MainIntent) -> Unit,
    onRequestImportFont: () -> Unit,
    onRequestDefaultHomeRole: () -> Unit = {}
) {
    val palette = state.palette
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("LAYOUT", "FONTS", "COLORS", "MOTION")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "← HOME",
                color = palette.accent,
                fontSize = 12.sp,
                modifier = Modifier.clickable { onIntent(MainIntent.OpenSurface(AppSurface.HOME)) }
            )
            Text(
                text = "CALIBRE · LAUNCHER SETTINGS",
                color = palette.active,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Live Split-Screen Preview of the user's real dial
        LiveMiniDialPreview(state = state)

        // 4 Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(0.75.dp, palette.resting.copy(alpha = 0.35f))
                .padding(vertical = 8.dp, horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            tabs.forEachIndexed { idx, label ->
                Text(
                    text = label,
                    color = if (selectedTab == idx) palette.accent else palette.resting,
                    fontSize = 12.sp,
                    fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.clickable { selectedTab = idx }
                )
            }
        }

        // Tab Body
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (selectedTab) {
                0 -> item { LayoutAndChromeTab(state, onIntent, onRequestDefaultHomeRole) }
                1 -> item { FontsAndSizesTab(state, fontManager, onIntent, onRequestImportFont) }
                2 -> item { ColorsAndWallpaperTab(state, onIntent) }
                else -> item { MotionAndHapticsTab(state, onIntent) }
            }
        }
    }
}

@Composable
private fun LiveMiniDialPreview(state: MainUiState) {
    val p = state.palette
    val items = state.dialItems.take(3)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .border(1.dp, p.resting.copy(alpha = 0.4f))
            .background(p.bg)
            .padding(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(state.activeTheme.name.uppercase(), color = p.accent, fontSize = 10.sp)
            Text("${state.prefs.activeLayout.name} · ${state.prefs.chromeDensity.name}", color = p.resting, fontSize = 10.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text("○ 01  ${items.getOrNull(0)?.label ?: "camera"}", color = p.resting, fontSize = 12.sp)
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.accent))
        Text("● 02  ${items.getOrNull(1)?.label ?: "TALK"}  [2]", color = p.active, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.accent))
        Text("○ 03  ${items.getOrNull(2)?.label ?: "spotify"} PLAYING", color = p.resting, fontSize = 12.sp)
    }
}

@Composable
private fun LayoutAndChromeTab(
    state: MainUiState,
    onIntent: (MainIntent) -> Unit,
    onRequestDefaultHomeRole: () -> Unit
) {
    val p = state.palette
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionLabel("DIAL RENDERER", p.resting)
        ChipRow(
            options = DialLayout.entries.map { it to it.name.replace('_', ' ') },
            selected = state.prefs.activeLayout,
            accent = p.accent,
            resting = p.resting,
            onSelect = { onIntent(MainIntent.SetLayout(it)) }
        )

        SectionLabel("CHROME DENSITY", p.resting)
        ChipRow(
            options = ChromeDensity.entries.map { it to it.name },
            selected = state.prefs.chromeDensity,
            accent = p.accent,
            resting = p.resting,
            onSelect = { onIntent(MainIntent.SetChromeDensity(it)) }
        )

        SectionLabel("HANDEDNESS (OR SWIPE-HOLD BOTTOM STRIP)", p.resting)
        ChipRow(
            options = listOf(Handedness.LEFT, Handedness.RIGHT).map { it to "${it.name} THUMB" },
            selected = state.prefs.handedness,
            accent = p.accent,
            resting = p.resting,
            onSelect = { onIntent(MainIntent.SetHandedness(it)) }
        )

        SectionLabel("CLOCK FORMAT", p.resting)
        ChipRow(
            options = listOf(
                ClockFormat.H24_SECONDS to "24H + SEC",
                ClockFormat.H24 to "24H",
                ClockFormat.H12 to "12H AM/PM",
                ClockFormat.H12_SECONDS to "12H + SEC"
            ),
            selected = state.prefs.clockFormat,
            accent = p.accent,
            resting = p.resting,
            onSelect = { onIntent(MainIntent.SetClockFormat(it)) }
        )

        SectionLabel("HEADER STYLE", p.resting)
        ChipRow(
            options = listOf(
                HeaderStyle.TELEMETRY to "TELEMETRY",
                HeaderStyle.MINIMAL to "MINIMAL",
                HeaderStyle.EDITORIAL to "EDITORIAL",
                HeaderStyle.CENTERED to "CENTERED",
                HeaderStyle.RIGHT_ALIGNED to "RIGHT",
                HeaderStyle.COMPACT_PILL to "PILL"
            ),
            selected = state.prefs.headerStyle,
            accent = p.accent,
            resting = p.resting,
            onSelect = { onIntent(MainIntent.SetHeaderStyle(it)) }
        )

        SectionLabel("SCROLL PHYSICS", p.resting)
        ChipRow(
            options = listOf(
                ScrollFeel.PRECISION_DETENT to "PRECISION",
                ScrollFeel.SILKY_FLYWHEEL to "FLYWHEEL",
                ScrollFeel.HEAVY_MECHANICAL to "HEAVY",
                ScrollFeel.MAGNETIC_SNAP to "MAGNETIC"
            ),
            selected = state.prefs.scrollFeel,
            accent = p.accent,
            resting = p.resting,
            onSelect = { onIntent(MainIntent.SetScrollFeel(it)) }
        )

        Text("DOCK BAR STYLE", color = p.resting, fontSize = 11.sp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DockStyle.entries.forEach { style ->
                val label = when (style) {
                    DockStyle.PILL_BAR -> "BAR"
                    DockStyle.HAIRLINE -> "LINE"
                    DockStyle.BRACKET_BAR -> "BRACKET"
                    DockStyle.FLOATING_DOT -> "DOT"
                }
                val selected = state.prefs.dockStyle == style
                Text(
                    text = label,
                    color = if (selected) p.active else p.resting,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier
                        .border(1.dp, if (selected) p.accent else p.resting.copy(alpha = 0.25f))
                        .background(if (selected) p.accent.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable { onIntent(MainIntent.SetDockStyle(style)) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        ToggleRow(
            title = "Confirm App Launch",
            subtitle = "Require a quick accept/deny swipe before opening any app",
            checked = state.prefs.confirmAppLaunch,
            active = p.active,
            resting = p.resting,
            onCheckedChange = { onIntent(MainIntent.SetConfirmAppLaunch(it)) }
        )

        ToggleRow(
            title = "Show Notification Pips",
            subtitle = "Display an accent dot next to apps with unread notifications",
            checked = state.prefs.showNotificationPips,
            active = p.active,
            resting = p.resting,
            onCheckedChange = { onIntent(MainIntent.SetShowNotificationPips(it)) }
        )

        val backupContext = androidx.compose.ui.platform.LocalContext.current
        val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            if (uri != null) {
                runCatching {
                    val root = org.json.JSONObject().apply {
                        put("prefs", org.json.JSONObject().apply {
                            put("chromeDensity", state.prefs.chromeDensity.name)
                            put("scrollFeel", state.prefs.scrollFeel.name)
                            put("confirmAppLaunch", state.prefs.confirmAppLaunch)
                            put("showNotificationPips", state.prefs.showNotificationPips)
                        })
                    }
                    backupContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(root.toString(2).toByteArray())
                    }
                }
            }
        }
        val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                runCatching {
                    val text = backupContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    if (!text.isNullOrBlank()) {
                        onIntent(MainIntent.ImportBackupJson(text))
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "EXPORT BACKUP",
                color = p.accent,
                fontSize = 11.sp,
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, p.accent)
                    .clickable { exportLauncher.launch("calibre-backup.json") }
                    .padding(vertical = 8.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Text(
                text = "IMPORT BACKUP",
                color = p.active,
                fontSize = 11.sp,
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, p.resting.copy(alpha = 0.45f))
                    .clickable { importLauncher.launch(arrayOf("application/json")) }
                    .padding(vertical = 8.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }

        ToggleRow(
            title = "Show Battery Percentage",
            subtitle = "Display live battery telemetry in the top header",
            checked = state.prefs.showBattery,
            active = p.active,
            resting = p.resting,
            onCheckedChange = { onIntent(MainIntent.SetShowBattery(it)) }
        )

        ToggleRow(
            title = "Stealth Idle (Chronometer)",
            subtitle = "Hide live inner folder tray until dial is touched",
            checked = state.prefs.stealthIdle,
            active = p.active,
            resting = p.resting,
            onCheckedChange = { onIntent(MainIntent.SetStealthIdle(it)) }
        )
        ToggleRow(
            title = "Auto-Launch Single Search Match",
            subtitle = "Launch immediately when A–Z search narrows to 1 app",
            checked = state.prefs.autoLaunchSingleSearchMatch,
            active = p.active,
            resting = p.resting,
            onCheckedChange = { onIntent(MainIntent.SetAutoLaunchSingleMatch(it)) }
        )
        ToggleRow(
            title = "Show Work Profile Apps [W]",
            subtitle = "Include managed work profile activities in dial & drawer",
            checked = state.prefs.showWorkProfile,
            active = p.active,
            resting = p.resting,
            onCheckedChange = { onIntent(MainIntent.SetShowWorkProfile(it)) }
        )

        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionPill("SET DEFAULT HOME", p.accent) {
                onRequestDefaultHomeRole()
            }
            ActionPill("RE-RUN SETUP", p.resting) {
                onIntent(MainIntent.RerunOnboarding)
            }
        }
    }
}

@Composable
private fun FontsAndSizesTab(
    state: MainUiState,
    fontManager: FontManager,
    onIntent: (MainIntent) -> Unit,
    onRequestImportFont: () -> Unit
) {
    val p = state.palette
    var selectedSlot by remember { mutableStateOf("active") }
    val slotConfig = when (selectedSlot) {
        "header" -> state.prefs.headerSlot
        "resting" -> state.prefs.restingDialSlot
        "folder" -> state.prefs.folderRowSlot
        else -> state.prefs.activeDialSlot
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionLabel("4 GLOBAL TYPOGRAPHY SLOTS (INDEPENDENT OF COLOR THEME)", p.resting)
        ChipRow(
            options = listOf(
                "header" to "HEADER",
                "active" to "ACTIVE DIAL",
                "resting" to "RESTING DIAL",
                "folder" to "FOLDER ROWS"
            ),
            selected = selectedSlot,
            accent = p.accent,
            resting = p.resting,
            onSelect = { selectedSlot = it }
        )

        SectionLabel("FONT FAMILY", p.resting)
        val allFonts = fontManager.builtInFonts.map { it.id to it.displayName } +
            state.importedFonts.map { it.id to "${it.displayName} (TTF/OTF)" }
        ChipRow(
            options = allFonts,
            selected = slotConfig.fontId,
            accent = p.accent,
            resting = p.resting,
            onSelect = { fontId ->
                onIntent(MainIntent.UpdateTypographySlot(selectedSlot, slotConfig.copy(fontId = fontId)))
            }
        )

        Text(
            text = "+ IMPORT LOCAL .TTF / .OTF FONT (SAF)",
            color = p.accent,
            fontSize = 12.sp,
            modifier = Modifier
                .border(1.dp, p.accent)
                .clickable { onRequestImportFont() }
                .padding(horizontal = 12.dp, vertical = 8.dp)
        )

        val sizeRange = when (selectedSlot) {
            "header" -> 8f..16f
            "active" -> 16f..30f
            "resting" -> 10f..20f
            else -> 10f..18f
        }
        SectionLabel("SIZE: ${slotConfig.sizeSp.toInt()} SP", p.resting)
        Slider(
            value = slotConfig.sizeSp.coerceIn(sizeRange.start, sizeRange.endInclusive),
            onValueChange = {
                onIntent(MainIntent.UpdateTypographySlot(selectedSlot, slotConfig.copy(sizeSp = it)))
            },
            valueRange = sizeRange
        )

        SectionLabel("WEIGHT: ${slotConfig.weight}", p.resting)
        Slider(
            value = slotConfig.weight.toFloat(),
            onValueChange = {
                val stepped = ((it / 100f).toInt() * 100).coerceIn(200, 900)
                onIntent(MainIntent.UpdateTypographySlot(selectedSlot, slotConfig.copy(weight = stepped)))
            },
            valueRange = 200f..900f
        )

        SectionLabel("LETTER SPACING: ${String.format("%.2f", slotConfig.letterSpacingEm)} EM", p.resting)
        Slider(
            value = slotConfig.letterSpacingEm,
            onValueChange = {
                onIntent(MainIntent.UpdateTypographySlot(selectedSlot, slotConfig.copy(letterSpacingEm = it)))
            },
            valueRange = -0.02f..0.24f
        )

        SectionLabel("CASING", p.resting)
        ChipRow(
            options = TextCaseMode.entries.map { it to it.name },
            selected = slotConfig.textCase,
            accent = p.accent,
            resting = p.resting,
            onSelect = { mode ->
                onIntent(MainIntent.UpdateTypographySlot(selectedSlot, slotConfig.copy(textCase = mode)))
            }
        )

        if (state.importedFonts.isNotEmpty()) {
            SectionLabel("IMPORTED LOCAL FONTS (${state.importedFonts.size})", p.resting)
            state.importedFonts.forEach { font ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.5.dp, p.resting.copy(alpha = 0.35f))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(font.displayName, color = p.active, fontSize = 13.sp)
                    Text(
                        text = "✕",
                        color = p.resting,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clickable { onIntent(MainIntent.DeleteImportedFont(font)) }
                            .padding(horizontal = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ColorsAndWallpaperTab(state: MainUiState, onIntent: (MainIntent) -> Unit) {
    val p = state.palette
    var customBg by remember { mutableStateOf(state.activeTheme.bgHex) }
    var customResting by remember { mutableStateOf(state.activeTheme.restingHex) }
    var customActive by remember { mutableStateOf(state.activeTheme.activeHex) }
    var customAccent by remember { mutableStateOf(state.activeTheme.accentHex) }
    var customName by remember { mutableStateOf(state.randomDraft?.name ?: "Untitled Study") }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionLabel("COLOR MODE (STRICTLY COLORS ONLY)", p.resting)
        ChipRow(
            options = ColorMode.entries.map { it to it.name.replace('_', ' ') },
            selected = state.prefs.colorMode,
            accent = p.accent,
            resting = p.resting,
            onSelect = { onIntent(MainIntent.SetColorMode(it)) }
        )

        SectionLabel("BACKGROUND SURFACE", p.resting)
        ChipRow(
            options = BackgroundSurface.entries.map { it to it.name.replace('_', ' ') },
            selected = state.prefs.backgroundSurface,
            accent = p.accent,
            resting = p.resting,
            onSelect = { onIntent(MainIntent.SetBackgroundSurface(it)) }
        )

        if (state.prefs.backgroundSurface == BackgroundSurface.SYSTEM_WALLPAPER) {
            SectionLabel("WALLPAPER DIM SCRIM: ${(state.prefs.wallpaperScrimAlpha * 100).toInt()}%", p.resting)
            Slider(
                value = state.prefs.wallpaperScrimAlpha,
                onValueChange = { onIntent(MainIntent.SetWallpaperScrim(it)) },
                valueRange = 0f..0.92f
            )
            SectionLabel("WALLPAPER BLUR (API 31+): ${state.prefs.wallpaperBlurRadius.toInt()} DP", p.resting)
            Slider(
                value = state.prefs.wallpaperBlurRadius,
                onValueChange = { onIntent(MainIntent.SetWallpaperBlur(it)) },
                valueRange = 0f..32f
            )
        }

        // Contrast-checked Random Palette Generator + Phrasal Toskovat Name Generator
        SectionLabel("RANDOM PALETTE + TOSKOVAT NAME GENERATOR (>= 7.0:1)", p.resting)
        val draft = state.randomDraft
        ChipRow(
            options = listOf(
                "any" to "SURPRISE",
                "eccentric" to "ECCENTRIC",
                "pastel" to "PASTEL",
                "monochrome" to "MONOCHROME",
                "pop" to "LOUD POP",
                "ladder" to "GREY LADDER",
                "neon" to "NEON"
            ),
            selected = state.randomMood,
            accent = p.accent,
            resting = p.resting,
            onSelect = { onIntent(MainIntent.SetRandomMood(it)) }
        )
        if (draft != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, p.resting.copy(alpha = 0.5f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(draft.name, color = p.active, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Contrast ${String.format("%.1f", draft.contrastRatio)}:1 · ${draft.mood}",
                    color = p.resting,
                    fontSize = 11.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        Triple("bg", "BG", draft.bgHex),
                        Triple("resting", "REST", draft.restingHex),
                        Triple("active", "ACT", draft.activeHex),
                        Triple("accent", "ACC", draft.accentHex),
                        Triple("accent2", "ACC2", draft.accent2Hex)
                    ).forEach { (key, label, hex) ->
                        val locked = key in state.lockedColorSlots
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    width = if (locked) 1.5.dp else 1.dp,
                                    color = if (locked) p.accent else p.resting.copy(alpha = 0.4f)
                                )
                                .clickable { onIntent(MainIntent.ToggleColorLock(key)) }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .background(ColorResolver.parseHex(hex))
                            )
                            Text(
                                text = if (locked) "🔒 $label" else label,
                                color = if (locked) p.accent else p.resting,
                                fontSize = 9.sp
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionPill("ROLL PALETTE", p.accent) { onIntent(MainIntent.RollRandomPalette) }
                    ActionPill("REROLL NAME", p.active) { onIntent(MainIntent.RerollToskovatName) }
                    ActionPill("SAVE", p.accent2) {
                        onIntent(
                            MainIntent.SaveCustomTheme(
                                name = draft.name,
                                bgHex = draft.bgHex,
                                restingHex = draft.restingHex,
                                activeHex = draft.activeHex,
                                accentHex = draft.accentHex,
                                accent2Hex = draft.accent2Hex
                            )
                        )
                    }
                }
            }
        }

        // Custom HEX Theme Builder
        SectionLabel("CUSTOM HEX THEME", p.resting)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = customBg,
                onValueChange = { customBg = it },
                label = { Text("BG", fontSize = 10.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = customActive,
                onValueChange = { customActive = it },
                label = { Text("ACTIVE", fontSize = 10.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = customAccent,
                onValueChange = { customAccent = it },
                label = { Text("ACCENT", fontSize = 10.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = customName,
                onValueChange = { customName = it },
                label = { Text("THEME NAME", fontSize = 10.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            ActionPill("SAVE HEX", p.accent) {
                onIntent(
                    MainIntent.SaveCustomTheme(
                        name = customName,
                        bgHex = customBg,
                        restingHex = customResting,
                        activeHex = customActive,
                        accentHex = customAccent,
                        accent2Hex = null
                    )
                )
            }
        }

        // Saved Local Custom Themes
        if (state.customThemes.isNotEmpty()) {
            SectionLabel("MY SAVED THEMES (${state.customThemes.size})", p.resting)
            state.customThemes.forEach { theme ->
                ThemeRowCard(
                    theme = theme,
                    selected = theme.id == state.activeTheme.id,
                    accent = p.accent,
                    active = p.active,
                    resting = p.resting,
                    onClick = { onIntent(MainIntent.SelectTheme(theme.id)) },
                    onDelete = { onIntent(MainIntent.DeleteCustomTheme(theme.id)) }
                )
            }
        }

        // All 23 Curated Locked Themes across Collections A-F
        state.curatedCollections.forEach { collection ->
            SectionLabel(collection.title.uppercase(), p.resting)
            collection.themes.forEach { theme ->
                ThemeRowCard(
                    theme = theme,
                    selected = theme.id == state.activeTheme.id,
                    accent = p.accent,
                    active = p.active,
                    resting = p.resting,
                    onClick = { onIntent(MainIntent.SelectTheme(theme.id)) }
                )
            }
        }
    }
}

@Composable
private fun MotionAndHapticsTab(state: MainUiState, onIntent: (MainIntent) -> Unit) {
    val p = state.palette
    val context = LocalContext.current
    val notifEnabled = remember(state.unreadCounts) { CalibreNotificationListener.isEnabled(context) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionLabel("SPLIT-FLAP TEXT TRANSITION", p.resting)
        ChipRow(
            options = FlapAnimationStyle.entries.map { it to it.name.replace('_', ' ') },
            selected = state.prefs.flapAnimationStyle,
            accent = p.accent,
            resting = p.resting,
            onSelect = { onIntent(MainIntent.SetFlapAnimation(it)) }
        )

        SectionLabel("MECHANICAL DETENT HAPTICS", p.resting)
        ChipRow(
            options = HapticLevel.entries.map { it to it.name },
            selected = state.prefs.hapticLevel,
            accent = p.accent,
            resting = p.resting,
            onSelect = { onIntent(MainIntent.SetHapticLevel(it)) }
        )

        ToggleRow(
            title = "Synthesized Mechanical Click Audio",
            subtitle = "Procedural PCM bezel ticks (OFF by default, respects Silent & DND)",
            checked = state.prefs.synthClickAudioEnabled,
            active = p.active,
            resting = p.resting,
            onCheckedChange = { onIntent(MainIntent.SetSynthClickAudio(it)) }
        )

        SectionLabel("OPT-IN OFFLINE NOTIFICATION BADGES & MEDIA", p.resting)
        Text(
            text = if (notifEnabled) "NOTIFICATION ACCESS: ENABLED" else "ENABLE INLINE [2] & PLAYING TAGS →",
            color = p.accent,
            fontSize = 12.sp,
            modifier = Modifier
                .border(1.dp, p.accent)
                .clickable {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
                .padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun ThemeRowCard(
    theme: CalibreTheme,
    selected: Boolean,
    accent: Color,
    active: Color,
    resting: Color,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(if (selected) 1.5.dp else 0.75.dp, if (selected) accent else resting.copy(alpha = 0.35f))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f)) {
            Text(theme.name, color = if (selected) accent else active, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(theme.subtitle, color = resting, fontSize = 11.sp)
        }
        Spacer(Modifier.width(8.dp))
        SwatchStrip(listOfNotNull(theme.bgHex, theme.restingHex, theme.activeHex, theme.accentHex, theme.accent2Hex))
        if (onDelete != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "✕",
                color = resting,
                fontSize = 13.sp,
                modifier = Modifier
                    .clickable(onClick = onDelete)
                    .padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun SwatchStrip(hexes: List<String>) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        hexes.forEach { hex ->
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .background(ColorResolver.parseHex(hex))
                    .border(0.5.dp, Color.White.copy(alpha = 0.25f))
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String, color: Color) {
    Text(text = text, color = color, fontSize = 10.sp, letterSpacing = 1.sp)
}

@Composable
private fun <T> ChipRow(
    options: List<Pair<T, String>>,
    selected: T,
    accent: Color,
    resting: Color,
    onSelect: (T) -> Unit
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Text(
                text = label,
                color = if (isSelected) accent else resting,
                fontSize = 11.sp,
                modifier = Modifier
                    .border(1.dp, if (isSelected) accent else resting.copy(alpha = 0.4f))
                    .clickable { onSelect(value) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    active: Color,
    resting: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = active, fontSize = 13.sp)
            Text(subtitle, color = resting, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ActionPill(label: String, color: Color, onClick: () -> Unit) {
    Text(
        text = label,
        color = color,
        fontSize = 11.sp,
        modifier = Modifier
            .border(1.dp, color)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}
