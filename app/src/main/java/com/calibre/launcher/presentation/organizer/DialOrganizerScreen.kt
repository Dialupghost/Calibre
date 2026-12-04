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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calibre.launcher.presentation.AppSurface
import com.calibre.launcher.presentation.MainIntent
import com.calibre.launcher.presentation.MainUiState

@Composable
fun DialOrganizerScreen(
    state: MainUiState,
    onIntent: (MainIntent) -> Unit
) {
    val p = state.palette
    var newFolderName by remember { mutableStateOf("") }
    var selectedFolderId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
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

        Spacer(Modifier.height(12.dp))

        // Create Folder Row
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

        Spacer(Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text("FOLDERS (TAP TO BULK-ASSIGN APPS)", color = p.resting, fontSize = 10.sp)
            }
            items(state.folders, key = { it.id }) { folder ->
                val isSelected = selectedFolderId == folder.id
                val members = state.folderMembers[folder.id].orEmpty()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, if (isSelected) p.accent else p.resting.copy(alpha = 0.4f))
                        .clickable { selectedFolderId = if (isSelected) null else folder.id }
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(folder.title.uppercase(), color = if (isSelected) p.accent else p.active, fontSize = 14.sp)
                        Text("${members.size} apps", color = p.resting, fontSize = 11.sp)
                    }
                    Text(
                        text = "DELETE",
                        color = p.resting,
                        fontSize = 11.sp,
                        modifier = Modifier.clickable { onIntent(MainIntent.DeleteFolder(folder.id)) }
                    )
                }
            }

            if (selectedFolderId != null) {
                val targetFolderId = selectedFolderId!!
                val memberKeys = state.folderMembers[targetFolderId].orEmpty().map { it.componentKey }.toSet()
                item {
                    Spacer(Modifier.height(6.dp))
                    Text("TAP APPS TO ADD / REMOVE FROM SELECTED FOLDER", color = p.accent, fontSize = 10.sp)
                }
                items(state.visibleApps, key = { "assign_${it.componentKey}" }) { app ->
                    val inFolder = app.componentKey in memberKeys
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onIntent(MainIntent.ToggleAppInFolder(targetFolderId, app.componentKey)) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(app.displayName, color = if (inFolder) p.accent else p.active, fontSize = 13.sp)
                        Text(if (inFolder) "● IN FOLDER" else "○", color = if (inFolder) p.accent else p.resting, fontSize = 11.sp)
                    }
                }
            }

            item {
                Spacer(Modifier.height(8.dp))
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
                    Text("${item.indexNumber.toString().padStart(2, '0')}  ${item.label}", color = p.active, fontSize = 13.sp)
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
