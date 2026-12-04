package com.calibre.launcher.presentation.onboarding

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calibre.launcher.data.prefs.DialLayout
import com.calibre.launcher.data.prefs.Handedness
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
    var createStarterFolders by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("CALIBRE · SETUP $step / 4", color = p.accent, fontSize = 11.sp, letterSpacing = 1.5.sp)

            when (step) {
                1 -> {
                    Text("WHICH THUMB DRIVES THE DIAL?", color = p.active, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "You can flip handedness any time with the secret bottom-strip swipe-and-hold.",
                        color = p.resting,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Handedness.entries.forEach { hand ->
                            val active = state.prefs.handedness == hand
                            Text(
                                text = "${hand.name} THUMB",
                                color = if (active) p.accent else p.resting,
                                fontSize = 14.sp,
                                modifier = Modifier
                                    .weight(1f)
                                    .border(if (active) 1.5.dp else 1.dp, if (active) p.accent else p.resting)
                                    .clickable { onIntent(MainIntent.SetHandedness(hand)) }
                                    .padding(16.dp)
                            )
                        }
                    }
                }

                2 -> {
                    Text("PICK YOUR STARTING INSTRUMENT", color = p.active, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("All 3 layouts share the same apps, folders, and themes.", color = p.resting, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    DialLayout.entries.forEach { layout ->
                        val active = state.prefs.activeLayout == layout
                        Text(
                            text = layout.name.replace('_', ' '),
                            color = if (active) p.accent else p.active,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(if (active) 1.5.dp else 0.75.dp, if (active) p.accent else p.resting)
                                .clickable { onIntent(MainIntent.SetLayout(layout)) }
                                .padding(14.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("STARTING THEME PRESET", color = p.resting, fontSize = 10.sp)
                    val starterThemes = state.curatedCollections.flatMap { it.themes }.take(6)
                    starterThemes.forEach { theme ->
                        val selected = theme.id == state.activeTheme.id
                        Text(
                            text = "${if (selected) "●" else "○"}  ${theme.name}",
                            color = if (selected) p.accent else p.active,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onIntent(MainIntent.SelectTheme(theme.id)) }
                                .padding(vertical = 4.dp)
                        )
                    }
                }

                3 -> {
                    Text("PIN YOUR CORE CHAMBERS", color = p.active, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Create starter folders (TALK, PLAY, TOOLS)", color = p.active, fontSize = 13.sp)
                        Switch(checked = createStarterFolders, onCheckedChange = { createStarterFolders = it })
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(state.visibleApps.take(40), key = { it.componentKey }) { app ->
                            val picked = app.componentKey in selectedApps
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedApps = if (picked) selectedApps - app.componentKey
                                        else selectedApps + app.componentKey
                                    }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(app.displayName, color = if (picked) p.accent else p.active, fontSize = 14.sp)
                                Text(if (picked) "● PINNED" else "○", color = if (picked) p.accent else p.resting, fontSize = 12.sp)
                            }
                        }
                    }
                }

                else -> {
                    Text("SET CALIBRE AS HOME", color = p.active, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "100% offline. Zero ads, zero telemetry, zero internet permission.",
                        color = p.resting,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(10.dp))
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
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "SECRET GESTURE: Swipe horizontally and hold (~300ms) in the bottom strip above the system nav bar to flip Left/Right handedness on the fly.",
                        color = p.resting,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Navigation footer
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
                    modifier = Modifier.clickable { step-- }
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
                                    createStarterFolders = createStarterFolders
                                )
                            )
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }
}
