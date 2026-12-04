package com.calibre.launcher.presentation.home.renderers

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calibre.launcher.data.db.AppEntity
import com.calibre.launcher.data.font.FontManager
import com.calibre.launcher.data.prefs.ChromeDensity
import com.calibre.launcher.data.prefs.Handedness
import com.calibre.launcher.domain.color.ColorResolver
import com.calibre.launcher.domain.rotary.RotaryPhysicsEngine
import com.calibre.launcher.domain.typography.TypographyResolver
import com.calibre.launcher.presentation.DialItem
import com.calibre.launcher.presentation.MainUiState
import com.calibre.launcher.presentation.home.components.SplitFlapText
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.cos

/**
 * Renderer A: Precision Bezel (Inline Expanding Arc).
 * Machined Cylinder motif: hairline bezel ticks, chambered edge dots, lock-notch reticle,
 * and inline horizontal expansion when a folder is tapped.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PrecisionBezelRenderer(
    state: MainUiState,
    fontManager: FontManager,
    onActiveIndexChanged: (Int) -> Unit,
    onLaunchApp: (AppEntity) -> Unit,
    onToggleFolder: (String) -> Unit,
    onLongPressApp: (AppEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = state.dialItems
    val physics = remember { RotaryPhysicsEngine(detentSpacingPx = 88f) }
    var renderOffset by remember { mutableFloatStateOf(state.activeDialIndex.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(items.size) {
        if (items.isNotEmpty()) {
            physics.snapTo(state.activeDialIndex, items.size)
            renderOffset = physics.offsetSlots
        }
    }

    LaunchedEffect(isDragging, items.size) {
        if (!isDragging && items.isNotEmpty()) {
            while (true) {
                val (moving, crossed) = physics.stepFrame(items.size)
                renderOffset = physics.offsetSlots
                if (crossed != null) onActiveIndexChanged(crossed)
                if (!moving) break
                delay(16L)
            }
        }
    }

    val isRight = state.prefs.handedness == Handedness.RIGHT
    val palette = state.palette
    val chrome = state.prefs.chromeDensity

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(items.size) {
                detectVerticalDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        val crossed = physics.onDragDelta(dragAmount, items.size)
                        renderOffset = physics.offsetSlots
                        if (crossed != null) onActiveIndexChanged(crossed)
                    }
                )
            }
    ) {
        // Bezel hairline arc & ticks (hidden in AIR chrome mode)
        if (chrome != ChromeDensity.AIR) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val edgeX = if (isRight) size.width - 10.dp.toPx() else 10.dp.toPx()
                val tickLen = if (chrome == ChromeDensity.INSTRUMENT) 10.dp.toPx() else 6.dp.toPx()
                val steps = if (chrome == ChromeDensity.INSTRUMENT) 24 else 12
                val topY = size.height * 0.14f
                val botY = size.height * 0.86f
                for (i in 0..steps) {
                    val frac = i / steps.toFloat()
                    val y = topY + (botY - topY) * frac
                    val isCenter = abs(frac - 0.5f) < 0.06f
                    drawLine(
                        color = if (isCenter) palette.accent else palette.resting.copy(alpha = 0.35f),
                        start = Offset(edgeX, y),
                        end = Offset(if (isRight) edgeX - tickLen else edgeX + tickLen, y),
                        strokeWidth = if (isCenter) 2.dp.toPx() else 1.dp.toPx()
                    )
                }
            }
        }

        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "NO APPS DISCOVERED",
                    color = palette.resting,
                    fontSize = 13.sp
                )
            }
            return@Box
        }

        val activeIdx = physics.activeIndex(items.size)
        val visibleWindow = (-3..3).map { offset ->
            val idx = physics.wrapIndex(activeIdx + offset, items.size)
            offset to items[idx]
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = if (isRight) Alignment.End else Alignment.Start
        ) {
            visibleWindow.forEach { (slotDelta, item) ->
                val isActive = slotDelta == 0
                val normalizedArc = (slotDelta / 3f).coerceIn(-1f, 1f)
                val arcIndentDp = ((1f - cos(normalizedArc * 1.15f)) * 42f).dp
                val alpha = when (abs(slotDelta)) {
                    0 -> 1f
                    1 -> 0.82f
                    2 -> 0.56f
                    else -> 0.32f
                }

                val slotColor = ColorResolver.resolveSlotColor(
                    palette = palette,
                    colorMode = state.prefs.colorMode,
                    isActive = isActive,
                    normalizedArcPosition = normalizedArc,
                    normalizedListPosition = item.indexNumber.toFloat() / items.size.coerceAtLeast(1),
                    overrideColorHex = item.overrideColorHex
                ).copy(alpha = alpha)

                val slotConfig = if (isActive) state.prefs.activeDialSlot else state.prefs.restingDialSlot
                val textStyle = TypographyResolver.resolveStyle(
                    slot = slotConfig,
                    fontManager = fontManager,
                    importedFonts = state.importedFonts,
                    overrideFontId = item.overrideFontId,
                    overrideScale = item.overrideScale
                )
                val formattedLabel = TypographyResolver.formatText(
                    raw = item.label,
                    slotCase = slotConfig.textCase,
                    overrideCase = item.overrideCase
                )

                val isExpandedFolder = item is DialItem.Folder && state.expandedFolderId == item.folder.id

                // Lock-notch top rail for active slot
                if (isActive && chrome != ChromeDensity.AIR) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(palette.accent)
                    )
                    Spacer(Modifier.height(6.dp))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = if (isRight) 0.dp else arcIndentDp,
                            end = if (isRight) arcIndentDp else 0.dp,
                            top = 4.dp,
                            bottom = 4.dp
                        )
                        .combinedClickable(
                            onClick = {
                                when (item) {
                                    is DialItem.SoloApp -> onLaunchApp(item.app)
                                    // Locked rule: single tap on folder ALWAYS opens folder
                                    is DialItem.Folder -> onToggleFolder(item.folder.id)
                                }
                            },
                            onLongClick = {
                                if (item is DialItem.SoloApp) onLongPressApp(item.app)
                            }
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (isRight) Arrangement.End else Arrangement.Start
                ) {
                    if (chrome != ChromeDensity.AIR) {
                        val chamberDot = if (isActive) "●" else "○"
                        val indexStr = item.indexNumber.toString().padStart(2, '0')
                        Text(
                            text = "$chamberDot $indexStr",
                            color = if (isActive) palette.accent else palette.resting.copy(alpha = alpha),
                            fontSize = 11.sp
                        )
                        Spacer(Modifier.width(10.dp))
                    }

                    SplitFlapText(
                        text = formattedLabel,
                        style = textStyle,
                        color = slotColor,
                        animationStyle = state.prefs.flapAnimationStyle
                    )

                    if (item.unreadCount > 0) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "[${item.unreadCount}]",
                            color = palette.accent2,
                            fontSize = 11.sp
                        )
                    }
                    if (item.isPlayingMedia) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "PLAYING",
                            color = palette.accent2,
                            fontSize = 10.sp
                        )
                    }
                }

                // Inline expanding folder rows
                if (isExpandedFolder && item is DialItem.Folder) {
                    val folderSlotStyle = TypographyResolver.resolveStyle(
                        slot = state.prefs.folderRowSlot,
                        fontManager = fontManager,
                        importedFonts = state.importedFonts
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp, horizontal = 14.dp),
                        horizontalAlignment = if (isRight) Alignment.End else Alignment.Start
                    ) {
                        if (item.members.isEmpty()) {
                            Text(
                                text = "EMPTY FOLDER — OPEN ORGANIZER",
                                color = palette.resting,
                                fontSize = 11.sp
                            )
                        } else {
                            item.members.forEachIndexed { idx, member ->
                                val memberLabel = TypographyResolver.formatText(
                                    raw = if (member.isWorkProfile) "${member.displayName} [W]" else member.displayName,
                                    slotCase = state.prefs.folderRowSlot.textCase,
                                    overrideCase = member.overrideCase
                                )
                                val branch = if (idx == item.members.lastIndex) "└─" else "├─"
                                val num = (idx + 1).toString().padStart(2, '0')
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = { onLaunchApp(member) },
                                            onLongClick = { onLongPressApp(member) }
                                        )
                                        .padding(vertical = 5.dp),
                                    horizontalArrangement = if (isRight) Arrangement.End else Arrangement.Start,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$branch $num  ",
                                        color = palette.accent,
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        text = memberLabel,
                                        style = folderSlotStyle,
                                        color = palette.active
                                    )
                                    val memberUnread = state.unreadCounts[member.packageName] ?: 0
                                    if (memberUnread > 0) {
                                        Spacer(Modifier.width(6.dp))
                                        Text("[$memberUnread]", color = palette.accent2, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                if (isActive && chrome != ChromeDensity.AIR) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(palette.accent)
                    )
                }
            }
        }
    }
}
