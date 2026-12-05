package com.calibre.launcher.presentation.sheet

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calibre.launcher.data.db.AppEntity
import com.calibre.launcher.data.prefs.TextCaseMode
import com.calibre.launcher.presentation.MainIntent
import com.calibre.launcher.presentation.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LongPressActionSheet(
    app: AppEntity,
    state: MainUiState,
    onIntent: (MainIntent) -> Unit
) {
    val p = state.palette
    var aliasInput by remember(app.componentKey) { mutableStateOf(app.customAlias.orEmpty()) }
    var colorHexInput by remember(app.componentKey) { mutableStateOf(app.overrideColorHex.orEmpty()) }
    var scaleOverride by remember(app.componentKey) { mutableFloatStateOf(app.overrideScale ?: 1f) }
    var caseOverride by remember(app.componentKey) { mutableStateOf(app.overrideCase) }

    ModalBottomSheet(
        onDismissRequest = { onIntent(MainIntent.DismissActionSheet) },
        containerColor = p.bg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = app.displayName.uppercase(),
                color = p.active,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(text = app.packageName, color = p.resting, fontSize = 11.sp)

            // Native Android App Shortcuts
            if (state.actionSheetShortcuts.isNotEmpty()) {
                Text("APP SHORTCUTS", color = p.resting, fontSize = 10.sp)
                state.actionSheetShortcuts.forEach { shortcut ->
                    Text(
                        text = "▸ ${shortcut.shortLabel}",
                        color = p.accent,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onIntent(MainIntent.LaunchShortcut(shortcut)) }
                            .padding(vertical = 4.dp)
                    )
                }
            }

            // Pin / Unpin solo app
            SheetActionRow(
                label = "PIN / UNPIN ON DIAL",
                color = p.active,
                onClick = { onIntent(MainIntent.TogglePinSoloApp(app)) }
            )

            // Rename Alias
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = aliasInput,
                    onValueChange = { aliasInput = it },
                    label = { Text("CUSTOM ALIAS", fontSize = 10.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "SAVE",
                    color = p.accent,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .border(1.dp, p.accent)
                        .clickable { onIntent(MainIntent.RenameAppAlias(app.componentKey, aliasInput)) }
                        .padding(horizontal = 12.dp, vertical = 14.dp)
                )
            }

            // Per-item Color, Scale & Case Overrides
            Text("PER-ITEM STYLE OVERRIDE", color = p.resting, fontSize = 10.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = colorHexInput,
                    onValueChange = { colorHexInput = it },
                    label = { Text("COLOR (#HEX)", fontSize = 10.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "APPLY",
                    color = p.accent,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .border(1.dp, p.accent)
                        .clickable {
                            onIntent(
                                MainIntent.UpdateAppStyleOverride(
                                    componentKey = app.componentKey,
                                    colorHex = colorHexInput,
                                    scale = scaleOverride,
                                    textCase = caseOverride,
                                    fontId = app.overrideFontId
                                )
                            )
                        }
                        .padding(horizontal = 12.dp, vertical = 14.dp)
                )
            }

            Text("SIZE SCALE: ${String.format("%.2f", scaleOverride)}x", color = p.resting, fontSize = 10.sp)
            Slider(
                value = scaleOverride,
                onValueChange = { scaleOverride = it },
                valueRange = 0.8f..1.3f
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val options: List<Pair<String?, String>> = listOf(null to "DEFAULT") +
                    TextCaseMode.entries.map { it.name to it.name }
                options.forEach { (value, label) ->
                    val selected = caseOverride == value
                    Text(
                        text = label,
                        color = if (selected) p.accent else p.resting,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .border(0.75.dp, if (selected) p.accent else p.resting.copy(alpha = 0.4f))
                            .clickable {
                                caseOverride = value
                                onIntent(
                                    MainIntent.UpdateAppStyleOverride(
                                        componentKey = app.componentKey,
                                        colorHex = colorHexInput,
                                        scale = scaleOverride,
                                        textCase = value,
                                        fontId = app.overrideFontId
                                    )
                                )
                            }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }

            // Move to Folder (all folders scrollable)
            if (state.folders.isNotEmpty()) {
                Text("TOGGLE FOLDER MEMBERSHIP", color = p.resting, fontSize = 10.sp)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.folders.forEach { folder ->
                        val isMember = state.folderMembers[folder.id]?.any { it.componentKey == app.componentKey } == true
                        Text(
                            text = if (isMember) "✓ ${folder.title}" else "+ ${folder.title}",
                            color = if (isMember) p.accent else p.resting,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .border(1.dp, if (isMember) p.accent else p.resting)
                                .clickable { onIntent(MainIntent.ToggleAppInFolder(folder.id, app.componentKey)) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            SheetActionRow(
                label = if (app.isHidden) "UNHIDE APP" else "HIDE APP",
                color = p.resting,
                onClick = { onIntent(MainIntent.SetAppHidden(app.componentKey, !app.isHidden)) }
            )
            SheetActionRow(
                label = "APP INFO",
                color = p.resting,
                onClick = { onIntent(MainIntent.OpenAppInfo(app)) }
            )
            SheetActionRow(
                label = "UNINSTALL",
                color = p.accent,
                onClick = { onIntent(MainIntent.UninstallApp(app)) }
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SheetActionRow(
    label: String,
    color: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Text(
        text = label,
        color = color,
        fontSize = 13.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
    )
}
