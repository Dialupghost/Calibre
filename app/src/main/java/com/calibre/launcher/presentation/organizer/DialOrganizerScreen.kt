package com.calibre.launcher.presentation.organizer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calibre.launcher.domain.search.SearchScorer
import com.calibre.launcher.presentation.AppSurface
import com.calibre.launcher.presentation.DialItem
import com.calibre.launcher.presentation.MainIntent
import com.calibre.launcher.presentation.MainUiState

@Composable
fun DialOrganizerScreen(
    state: MainUiState,
    onIntent: (MainIntent) -> Unit
) {
    val p = state.palette
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("PINNED APPS", "FOLDERS", "ORDER & HIDDEN")

    var appFilter by remember { mutableStateOf("") }
    var newFolderName by remember { mutableStateOf("") }
    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var folderColorInput by remember { mutableStateOf("") }

    val pinnedKeys = remember(state.dialItems) {
        state.dialItems
            .filterIsInstance<DialItem.SoloApp>()
            .map { it.app.componentKey }
            .toSet()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "← HOME",
                color = p.accent,
                fontSize = 12.sp,
                modifier = Modifier.clickable { onIntent(MainIntent.OpenSurface(AppSurface.HOME)) }
            )
            Text(
                text = "DIAL & FOLDER ORGANIZER",
                color = p.active,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "RESET",
                color = p.resting,
                fontSize = 11.sp,
                modifier = Modifier.clickable { onIntent(MainIntent.ResetDialDefaults) }
            )
        }

        Spacer(Modifier.height(10.dp))

        // 3 Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(0.75.dp, p.resting.copy(alpha = 0.4f))
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            tabs.forEachIndexed { idx, label ->
                Text(
                    text = label,
                    color = if (selectedTab == idx) p.accent else p.resting,
                    fontSize = 11.sp,
                    fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.clickable { selectedTab = idx }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        when (selectedTab) {
            // TAB 0: Pinned Solo Apps
            0 -> {
                OutlinedTextField(
                    value = appFilter,
                    onValueChange = { appFilter = it },
                    label = { Text("FILTER INSTALLED APPS", fontSize = 10.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                val filteredApps = remember(state.visibleApps, appFilter) {
                    SearchScorer.filterAndRank(state.visibleApps, appFilter)
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredApps, key = { "pin_${it.componentKey}" }) { app ->
                        val isPinned = app.componentKey in pinnedKeys
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (isPinned) 1.dp else 0.5.dp,
                                    color = if (isPinned) p.accent else p.resting.copy(alpha = 0.3f)
                                )
                                .clickable { onIntent(MainIntent.TogglePinSoloApp(app)) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (app.isWorkProfile) "${app.displayName} [W]" else app.displayName,
                                color = if (isPinned) p.accent else p.active,
                                fontSize = 14.sp
                            )
                            Text(
                                text = if (isPinned) "● PINNED" else "○ PIN",
                                color = if (isPinned) p.accent else p.resting,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            // TAB 1: Folders (Create, Rename, Color, Delete, Bulk Assign)
            1 -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it },
                        label = { Text("NEW FOLDER NAME", fontSize = 10.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "+ CREATE",
                        color = p.accent,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .border(1.dp, p.accent)
                            .clickable {
                                if (newFolderName.isNotBlank()) {
                                    onIntent(MainIntent.CreateFolder(newFolderName))
                                    newFolderName = ""
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 14.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.folders, key = { it.id }) { folder ->
                        val isSelected = selectedFolderId == folder.id
                        val members = state.folderMembers[folder.id].orEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, if (isSelected) p.accent else p.resting.copy(alpha = 0.4f))
                                .clickable {
                                    if (isSelected) {
                                        selectedFolderId = null
                                    } else {
                                        selectedFolderId = folder.id
                                        renameInput = folder.title
                                        folderColorInput = folder.categoryColorHex.orEmpty()
                                    }
                                }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = folder.title.uppercase(),
                                    color = if (isSelected) p.accent else p.active,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text("${members.size} apps · tap to edit & assign", color = p.resting, fontSize = 11.sp)
                            }
                            Text(
                                text = "DELETE",
                                color = p.resting,
                                fontSize = 11.sp,
                                modifier = Modifier.clickable {
                                    if (selectedFolderId == folder.id) selectedFolderId = null
                                    onIntent(MainIntent.DeleteFolder(folder.id))
                                }
                            )
                        }
                    }

                    if (selectedFolderId != null) {
                        val targetFolderId = selectedFolderId!!
                        val memberKeys = state.folderMembers[targetFolderId].orEmpty().map { it.componentKey }.toSet()
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = renameInput,
                                        onValueChange = { renameInput = it },
                                        label = { Text("RENAME FOLDER", fontSize = 10.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "SAVE",
                                        color = p.accent,
                                        fontSize = 11.sp,
                                        modifier = Modifier
                                            .border(1.dp, p.accent)
                                            .clickable { onIntent(MainIntent.RenameFolder(targetFolderId, renameInput)) }
                                            .padding(horizontal = 10.dp, vertical = 12.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = folderColorInput,
                                        onValueChange = { folderColorInput = it },
                                        label = { Text("FOLDER COLOR (#HEX)", fontSize = 10.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "COLOR",
                                        color = p.accent,
                                        fontSize = 11.sp,
                                        modifier = Modifier
                                            .border(1.dp, p.accent)
                                            .clickable { onIntent(MainIntent.SetFolderColor(targetFolderId, folderColorInput)) }
                                            .padding(horizontal = 10.dp, vertical = 12.dp)
                                    )
                                }
                                Text("TAP APPS BELOW TO ADD / REMOVE", color = p.accent, fontSize = 10.sp)
                            }
                        }
                        items(state.visibleApps, key = { "assign_${it.componentKey}" }) { app ->
                            val inFolder = app.componentKey in memberKeys
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onIntent(MainIntent.ToggleAppInFolder(targetFolderId, app.componentKey)) }
                                    .padding(vertical = 7.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(app.displayName, color = if (inFolder) p.accent else p.active, fontSize = 13.sp)
                                Text(
                                    text = if (inFolder) "● IN FOLDER" else "○",
                                    color = if (inFolder) p.accent else p.resting,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            // TAB 2: Divided Loop Order & Hidden Apps
            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text("DIVIDED LOOP ORDER (${state.dialItems.size} SLOTS)", color = p.resting, fontSize = 10.sp)
                    }
                    itemsIndexed(state.dialItems, key = { _, item -> item.slotId }) { idx, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.5.dp, p.resting.copy(alpha = 0.3f))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${item.indexNumber.toString().padStart(2, '0')}  ${item.label}",
                                color = p.active,
                                fontSize = 13.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (idx > 0) {
                                    Text(
                                        text = "↑",
                                        color = p.accent,
                                        fontSize = 14.sp,
                                        modifier = Modifier.clickable { onIntent(MainIntent.MoveDialSlot(idx, idx - 1)) }
                                    )
                                }
                                if (idx < state.dialItems.lastIndex) {
                                    Text(
                                        text = "↓",
                                        color = p.accent,
                                        fontSize = 14.sp,
                                        modifier = Modifier.clickable { onIntent(MainIntent.MoveDialSlot(idx, idx + 1)) }
                                    )
                                }
                            }
                        }
                    }

                    if (state.hiddenApps.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(8.dp))
                            Text("HIDDEN APPS (${state.hiddenApps.size})", color = p.resting, fontSize = 10.sp)
                        }
                        items(state.hiddenApps, key = { "hidden_${it.componentKey}" }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(app.displayName, color = p.resting, fontSize = 13.sp)
                                Text(
                                    text = "UNHIDE",
                                    color = p.accent,
                                    fontSize = 11.sp,
                                    modifier = Modifier.clickable { onIntent(MainIntent.SetAppHidden(app.componentKey, false)) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
