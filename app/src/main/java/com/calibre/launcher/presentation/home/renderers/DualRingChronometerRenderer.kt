package com.calibre.launcher.presentation.home.renderers

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calibre.launcher.data.db.AppEntity
import com.calibre.launcher.data.font.FontManager
import com.calibre.launcher.data.prefs.ChromeDensity
import com.calibre.launcher.data.prefs.Handedness
import com.calibre.launcher.domain.color.ColorResolver
import com.calibre.launcher.domain.gesture.GestureArbitrator
import com.calibre.launcher.domain.rotary.RotaryPhysicsEngine
import com.calibre.launcher.domain.typography.TypographyResolver
import com.calibre.launcher.presentation.DialItem
import com.calibre.launcher.presentation.MainUiState
import com.calibre.launcher.presentation.home.components.SplitFlapText

/**
 * Renderer B: Dual-Ring Chronometer (Live Concentric Dial + Split-Flap Tray).
 * - Live inner tray is always visible by default for active folders.
 * - Optional "Stealth Idle" toggle hides the inner tray until the user touches the dial.
 * - Supports 1-stroke hold-and-slide inward to select & launch a nested folder app.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DualRingChronometerRenderer(
    state: MainUiState,
    fontManager: FontManager,
    onActiveIndexChanged: (Int) -> Unit,
    onLaunchApp: (AppEntity) -> Unit,
    onToggleFolder: (String) -> Unit,
    onLongPressApp: (AppEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = state.dialItems
    val physics = remember { RotaryPhysicsEngine(detentSpacingPx = 84f) }
    var isTouched by remember { mutableStateOf(false) }
    var slideInwardActive by remember { mutableStateOf(false) }
    var slideMemberIndex by remember { mutableIntStateOf(0) }
    var dragAccumX by remember { mutableFloatStateOf(0f) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    val isRight = state.prefs.handedness == Handedness.RIGHT
    val palette = state.palette
    val chrome = state.prefs.chromeDensity

    if (items.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("NO APPS DISCOVERED", color = palette.resting, fontSize = 13.sp)
        }
        return
    }

    val activeIdx = state.activeDialIndex.coerceIn(0, items.lastIndex)
    val activeItem = items[activeIdx]

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(items.size, state.prefs.handedness, activeIdx) {
                detectDragGestures(
                    onDragStart = {
                        isTouched = true
                        dragAccumX = 0f
                        dragAccumY = 0f
                        slideInwardActive = false
                    },
                    onDragEnd = {
                        if (slideInwardActive && activeItem is DialItem.Folder) {
                            activeItem.members.getOrNull(slideMemberIndex)?.let(onLaunchApp)
                        }
                        isTouched = false
                        slideInwardActive = false
                    },
                    onDragCancel = {
                        isTouched = false
                        slideInwardActive = false
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumX += dragAmount.x
                        dragAccumY += dragAmount.y
                        if (!slideInwardActive &&
                            activeItem is DialItem.Folder &&
                            GestureArbitrator.isInwardSlide(state.prefs.handedness, dragAccumX)
                        ) {
                            slideInwardActive = true
                            dragAccumY = 0f
                        }

                        if (slideInwardActive && activeItem is DialItem.Folder) {
                            slideMemberIndex = GestureArbitrator.resolveSlideMemberIndex(
                                deltaYPx = dragAccumY,
                                memberCount = activeItem.members.size
                            )
                        } else {
                            val crossed = physics.onDragDelta(dragAmount.y, items.size)
                            if (crossed != null) onActiveIndexChanged(crossed)
                        }
                    }
                )
            }
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val showInnerTray = activeItem is DialItem.Folder &&
                (!state.prefs.stealthIdle || isTouched || state.expandedFolderId == activeItem.folder.id)

            val innerTray: @Composable () -> Unit = {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (showInnerTray && activeItem is DialItem.Folder) {
                        val folderStyle = TypographyResolver.resolveStyle(
                            slot = state.prefs.folderRowSlot,
                            fontManager = fontManager,
                            importedFonts = state.importedFonts
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (chrome != ChromeDensity.AIR) {
                                        Modifier.border(1.dp, palette.accent.copy(alpha = 0.65f))
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (activeItem.members.isEmpty()) {
                                Text("EMPTY FOLDER", color = palette.resting, fontSize = 11.sp)
                            } else {
                                activeItem.members.forEachIndexed { idx, member ->
                                    val highlighted = slideInwardActive && idx == slideMemberIndex
                                    val label = TypographyResolver.formatText(
                                        raw = if (member.isWorkProfile) "${member.displayName} [W]" else member.displayName,
                                        slotCase = state.prefs.folderRowSlot.textCase,
                                        overrideCase = member.overrideCase
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .combinedClickable(
                                                onClick = { onLaunchApp(member) },
                                                onLongClick = { onLongPressApp(member) }
                                            ),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SplitFlapText(
                                            text = label,
                                            style = folderStyle,
                                            color = if (highlighted) palette.accent else palette.active,
                                            animationStyle = state.prefs.flapAnimationStyle
                                        )
                                        if (highlighted) {
                                            Spacer(Modifier.width(6.dp))
                                            Text("◀", color = palette.accent, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val outerDial: @Composable () -> Unit = {
                Column(
                    modifier = Modifier.weight(0.95f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = if (isRight) Alignment.End else Alignment.Start
                ) {
                    (-3..3).forEach { delta ->
                        val idx = physics.wrapIndex(activeIdx + delta, items.size)
                        val item = items[idx]
                        val isActive = delta == 0
                        val slotConfig = if (isActive) state.prefs.activeDialSlot else state.prefs.restingDialSlot
                        val style = TypographyResolver.resolveStyle(
                            slot = slotConfig,
                            fontManager = fontManager,
                            importedFonts = state.importedFonts,
                            overrideFontId = item.overrideFontId,
                            overrideScale = item.overrideScale
                        )
                        val color = ColorResolver.resolveSlotColor(
                            palette = palette,
                            colorMode = state.prefs.colorMode,
                            isActive = isActive,
                            normalizedArcPosition = delta / 3f,
                            normalizedListPosition = item.indexNumber.toFloat() / items.size,
                            overrideColorHex = item.overrideColorHex
                        )
                        val label = TypographyResolver.formatText(
                            raw = item.label,
                            slotCase = slotConfig.textCase,
                            overrideCase = item.overrideCase
                        )
                        Row(
                            modifier = Modifier.combinedClickable(
                                onClick = {
                                    when (item) {
                                        is DialItem.SoloApp -> onLaunchApp(item.app)
                                        is DialItem.Folder -> onToggleFolder(item.folder.id)
                                    }
                                },
                                onLongClick = {
                                    if (item is DialItem.SoloApp) onLongPressApp(item.app)
                                }
                            ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SplitFlapText(
                                text = label,
                                style = style,
                                color = color,
                                animationStyle = state.prefs.flapAnimationStyle
                            )
                            if (chrome != ChromeDensity.AIR) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isActive) "●" else "·",
                                    color = if (isActive) palette.accent else palette.resting,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }

            if (isRight) {
                innerTray()
                Spacer(Modifier.width(8.dp))
                outerDial()
            } else {
                outerDial()
                Spacer(Modifier.width(8.dp))
                innerTray()
            }
        }
    }
}
