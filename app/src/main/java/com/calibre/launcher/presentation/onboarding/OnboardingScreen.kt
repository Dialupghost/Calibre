package com.calibre.launcher.presentation.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calibre.launcher.data.prefs.DialLayout
import com.calibre.launcher.data.prefs.Handedness
import com.calibre.launcher.domain.search.SearchScorer
import com.calibre.launcher.presentation.MainIntent
import com.calibre.launcher.presentation.MainUiState

@Composable
fun OnboardingScreen(
    state: MainUiState,
    onIntent: (MainIntent) -> Unit,
    onRequestDefaultHomeRole: () -> Unit
) {
    val p = state.palette
    var step by remember { mutableIntStateOf(1) }
    var selectedApps by remember { mutableStateOf(setOf<String>()) }
    var appFilter by remember { mutableStateOf("") }

    val presetFolders = listOf("TALK", "PLAY", "TOOLS", "WORK", "MEDIA", "GO", "SOCIAL", "FINANCE", "CREATE")
    var selectedFolders by remember { mutableStateOf(listOf("TALK", "PLAY", "TOOLS", "WORK", "MEDIA", "GO")) }
    var customFolderInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 18.dp)
    ) {
        Text(
            text = "CALIBRE · SETUP $step / 4",
            color = p.accent,
            fontSize = 11.sp,
            letterSpacing = 1.5.sp
        )
        Spacer(Modifier.height(12.dp))

        when (step) {
            1 -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "WHICH THUMB DRIVES THE DIAL?",
                        color = p.active,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "You can flip handedness any time with the secret bottom-strip swipe-and-hold.",
                        color = p.resting,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        listOf(Handedness.LEFT, Handedness.RIGHT).forEach { hand ->
                            val active = state.prefs.handedness == hand
                            Text(
                                text = "${hand.name} THUMB",
                                color = if (active) p.accent else p.resting,
                                fontSize = 14.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .border(
                                        width = if (active) 1.5.dp else 1.dp,
                                        color = if (active) p.accent else p.resting
                                    )
                                    .clickable { onIntent(MainIntent.SetHandedness(hand)) }
                                    .padding(vertical = 18.dp, horizontal = 12.dp)
                            )
                        }
                    }
                }
            }

            2 -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "PICK YOUR STARTING INSTRUMENT",
                        color = p.active,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "All 3 layouts share the same apps, folders, and themes.",
                        color = p.resting,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    DialLayout.entries.forEach { layout ->
                        val active = state.prefs.activeLayout == layout
                        Text(
                            text = layout.name.replace('_', ' '),
                            color = if (active) p.accent else p.active,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (active) 1.5.dp else 0.75.dp,
                                    color = if (active) p.accent else p.resting
                                )
                                .clickable { onIntent(MainIntent.SetLayout(layout)) }
                                .padding(14.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("STARTING THEME PRESET", color = p.resting, fontSize = 10.sp)
                    val allThemes = state.curatedCollections.flatMap { it.themes }
                    val iconicIds = listOf(
                        "red_gospel",
                        "cobalt_cinema",
                        "pewter_fog",
                        "phosphor_crt",
                        "pink_on_porcelain",
                        "cobalt_vellum"
                    )
                    val starterThemes = iconicIds.mapNotNull { id -> allThemes.firstOrNull { it.id == id } }
                        .ifEmpty { allThemes.take(6) }
                    starterThemes.forEach { theme ->
                        val selected = theme.id == state.activeTheme.id
                        Text(
                            text = "${if (selected) "●" else "○"}  ${theme.name}",
                            color = if (selected) p.accent else p.active,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onIntent(MainIntent.SelectTheme(theme.id)) }
                                .padding(vertical = 6.dp)
                        )
                    }
                }
            }

            3 -> {
                val filteredApps = remember(state.visibleApps, appFilter) {
                    SearchScorer.filterAndRank(state.visibleApps, appFilter)
                }
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "step3_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "PIN YOUR CORE CHAMBERS",
                                color = p.active,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )

                            // Folder options (toggle presets + add custom folders)
                            Text("FOLDERS (${selectedFolders.size} SELECTED)", color = p.resting, fontSize = 10.sp)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val allFolderChoices = (presetFolders + selectedFolders).distinct()
                                allFolderChoices.forEach { title ->
                                    val active = title in selectedFolders
                                    Text(
                                        text = if (active) "● $title" else "○ $title",
                                        color = if (active) p.accent else p.resting,
                                        fontSize = 11.sp,
                                        modifier = Modifier
                                            .border(0.75.dp, if (active) p.accent else p.resting.copy(alpha = 0.4f))
                                            .clickable {
                                                selectedFolders = if (active) selectedFolders - title else selectedFolders + title
                                            }
                                            .padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = customFolderInput,
                                    onValueChange = { customFolderInput = it },
                                    label = { Text("CUSTOM FOLDER", fontSize = 10.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "+ ADD",
                                    color = p.accent,
                                    fontSize = 11.sp,
                                    modifier = Modifier
                                        .border(1.dp, p.accent)
                                        .clickable {
                                            val clean = customFolderInput.trim().uppercase()
                                            if (clean.isNotEmpty() && clean !in selectedFolders) {
                                                selectedFolders = selectedFolders + clean
                                            }
                                            customFolderInput = ""
                                        }
                                        .padding(horizontal = 10.dp, vertical = 14.dp)
                                )
                            }

                            OutlinedTextField(
                                value = appFilter,
                                onValueChange = { appFilter = it },
                                label = { Text("SEARCH ALL APPS (${state.visibleApps.size})", fontSize = 10.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Text(
                                text = "INSTALLED APPS (${filteredApps.size}) · ${selectedApps.size} PINNED",
                                color = p.resting,
                                fontSize = 10.sp
                            )
                        }
                    }

                    items(filteredApps, key = { it.componentKey }) { app ->
                        val picked = app.componentKey in selectedApps
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (picked) 1.dp else 0.5.dp,
                                    color = if (picked) p.accent else p.resting.copy(alpha = 0.25f)
                                )
                                .clickable {
                                    selectedApps = if (picked) selectedApps - app.componentKey
                                    else selectedApps + app.componentKey
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (app.isWorkProfile) "${app.displayName} [W]" else app.displayName,
                                color = if (picked) p.accent else p.active,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (picked) "● PINNED" else "○ PIN",
                                color = if (picked) p.accent else p.resting,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "SET CALIBRE AS HOME",
                        color = p.active,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "100% offline. Zero ads, zero telemetry, zero internet permission.",
                        color = p.resting,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "SET DEFAULT HOME LAUNCHER →",
                        color = p.accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, p.accent)
                            .clickable { onRequestDefaultHomeRole() }
                            .padding(16.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "SECRET GESTURE: Swipe horizontally and hold (~300ms) in the bottom strip above the system nav bar to flip Left/Right handedness on the fly.",
                        color = p.resting,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (step > 1) {
                Text(
                    text = "← BACK",
                    color = p.resting,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clickable { step-- }
                        .padding(vertical = 10.dp, horizontal = 4.dp)
                )
            } else {
                Spacer(Modifier.height(1.dp))
            }

            Text(
                text = if (step < 4) "NEXT →" else "ENTER CALIBRE →",
                color = p.accent,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .border(1.dp, p.accent)
                    .clickable {
                        if (step < 4) {
                            step++
                        } else {
                            onIntent(
                                MainIntent.CompleteOnboarding(
                                    selectedAppKeys = selectedApps,
                                    selectedFolderTitles = selectedFolders
                                )
                            )
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }
}
