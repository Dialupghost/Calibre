package com.calibre.launcher.presentation.home.renderers

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calibre.launcher.data.db.AppEntity
import com.calibre.launcher.data.font.FontManager
import com.calibre.launcher.data.prefs.ChromeDensity
import com.calibre.launcher.domain.color.ColorResolver
import com.calibre.launcher.domain.rotary.RotaryPhysicsEngine
import com.calibre.launcher.domain.typography.TypographyResolver
import com.calibre.launcher.presentation.DialItem
import com.calibre.launcher.presentation.MainUiState
import com.calibre.launcher.presentation.home.components.SplitFlapText
import kotlin.math.abs

/**
 * Renderer C: Rotary Rolodex (Perspective Split-Flap Drum).
 * Uses Compose graphicsLayer { rotationX } to render a curved mechanical drum
 * that cracks open cleanly when a folder is tapped.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RotaryRolodexRenderer(
    state: MainUiState,
    fontManager: FontManager,
    onActiveIndexChanged: (Int) -> Unit,
    onLaunchApp: (AppEntity) -> Unit,
    onToggleFolder: (String) -> Unit,
    onLongPressApp: (AppEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = state.dialItems
    val physics = remember { RotaryPhysicsEngine(detentSpacingPx = 86f) }
    val palette = state.palette
    val chrome = state.prefs.chromeDensity

    if (items.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("NO APPS DISCOVERED", color = palette.resting, fontSize = 13.sp)
        }
        return
    }

    val activeIdx = state.activeDialIndex.coerceIn(0, items.lastIndex)

    Column(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(items.size) {
                detectVerticalDragGestures { change, dragAmount ->
                    change.consume()
                    val crossed = physics.onDragDelta(dragAmount, items.size)
                    if (crossed != null) onActiveIndexChanged(crossed)
                }
            }
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        (-3..3).forEach { delta ->
            val idx = physics.wrapIndex(activeIdx + delta, items.size)
            val item = items[idx]
            val isActive = delta == 0
            val tiltDeg = delta * -18f
            val scaleX = 1f - abs(delta) * 0.08f
            val alpha = 1f - abs(delta) * 0.22f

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
            val isExpanded = item is DialItem.Folder && state.expandedFolderId == item.folder.id

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        cameraDistance = 14f * density
                        rotationX = if (isExpanded) 0f else tiltDeg
                        this.scaleX = if (isExpanded) 1f else scaleX
                        this.alpha = alpha.coerceIn(0.2f, 1f)
                    }
                    .then(
                        if (chrome != ChromeDensity.AIR) {
                            Modifier.border(
                                width = if (isActive) 1.5.dp else 0.75.dp,
                                color = if (isActive) palette.accent else palette.resting.copy(alpha = 0.45f)
                            )
                        } else {
                            Modifier
                        }
                    )
                    .combinedClickable(
                        onClick = {
                            when (item) {
                                is DialItem.SoloApp -> onLaunchApp(item.app)
                                is DialItem.Folder -> onToggleFolder(item.folder.id)
                            }
                        },
                        onLongClick = {
                            if (item is DialItem.SoloApp) onLongPressApp(item.app)
                        }
                    )
                    .padding(horizontal = 14.dp, vertical = if (isActive) 12.dp else 7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (chrome != ChromeDensity.AIR) {
                            Text(
                                text = "${if (isActive) "●" else "○"} ${item.indexNumber.toString().padStart(2, '0')}",
                                color = if (isActive) palette.accent else palette.resting,
                                fontSize = 11.sp
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        SplitFlapText(
                            text = label,
                            style = style,
                            color = color,
                            animationStyle = state.prefs.flapAnimationStyle
                        )
                    }

                    val badge = when {
                        item.isPlayingMedia -> "PLAYING"
                        item.unreadCount > 0 -> "[${item.unreadCount}]"
                        item is DialItem.Folder -> "▸"
                        else -> ""
                    }
                    if (badge.isNotEmpty()) {
                        Text(text = badge, color = palette.accent2, fontSize = 11.sp)
                    }
                }

                if (isExpanded && item is DialItem.Folder) {
                    val folderStyle = TypographyResolver.resolveStyle(
                        slot = state.prefs.folderRowSlot,
                        fontManager = fontManager,
                        importedFonts = state.importedFonts
                    )
                    Column(
                        modifier = Modifier.padding(top = 8.dp, start = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item.members.forEachIndexed { mIdx, member ->
                            val branch = if (mIdx == item.members.lastIndex) "└─" else "├─"
                            val memberLabel = TypographyResolver.formatText(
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
                                Text("$branch ", color = palette.accent, fontSize = 11.sp)
                                Text(memberLabel, style = folderStyle, color = palette.active)
                            }
                        }
                    }
                }
            }
        }
    }
}
