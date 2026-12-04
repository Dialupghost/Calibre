package com.calibre.launcher.presentation.home.renderers

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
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
import kotlin.math.roundToInt

/**
 * Renderer C: Rotary Rolodex (Perspective Split-Flap Drum).
 * Smooth continuous 3D drum rotation using fractional graphicsLayer { rotationX; translationY }
 * and VelocityTracker fling inertia.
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
    val density = LocalDensity.current
    val cardSpacingPx = with(density) { 64.dp.toPx() }
    val physics = remember(cardSpacingPx) { RotaryPhysicsEngine(detentSpacingPx = cardSpacingPx * 1.4f) }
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
            var lastNanos = 0L
            while (true) {
                val stillMoving = withFrameNanos { frameNanos ->
                    val dtSec = if (lastNanos == 0L) 1f / 60f else (frameNanos - lastNanos) / 1_000_000_000f
                    lastNanos = frameNanos
                    val (moving, crossed) = physics.stepFrame(items.size, dtSec)
                    renderOffset = physics.offsetSlots
                    if (crossed != null) onActiveIndexChanged(crossed)
                    moving
                }
                if (!stillMoving) break
            }
        }
    }

    val palette = state.palette
    val chrome = state.prefs.chromeDensity

    if (items.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("NO APPS DISCOVERED", color = palette.resting, fontSize = 13.sp)
        }
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(items.size) {
                val velocityTracker = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = {
                        velocityTracker.resetTracking()
                        isDragging = true
                    },
                    onDragEnd = {
                        physics.onFling(velocityTracker.calculateVelocity().y)
                        isDragging = false
                    },
                    onDragCancel = { isDragging = false },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        val crossed = physics.onDragDelta(dragAmount, items.size)
                        renderOffset = physics.offsetSlots
                        if (crossed != null) onActiveIndexChanged(crossed)
                    }
                )
            }
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        val anchorInt = renderOffset.roundToInt()
        for (slotOffset in -3..3) {
            val rawSlot = anchorInt + slotOffset
            val idx = physics.wrapIndex(rawSlot, items.size)
            val item = items[idx]
            val delta = rawSlot - renderOffset
            val absDelta = abs(delta)
            if (absDelta > 3.5f) continue

            val isFocused = absDelta < 0.5f
            val tiltDeg = (delta * -18f).coerceIn(-62f, 62f)
            val scaleX = (1f - absDelta * 0.08f).coerceIn(0.72f, 1f)
            val alpha = (1f - absDelta * 0.24f).coerceIn(0.18f, 1f)

            val slotConfig = if (isFocused) state.prefs.activeDialSlot else state.prefs.restingDialSlot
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
                isActive = isFocused,
                normalizedArcPosition = (delta / 3f).coerceIn(-1f, 1f),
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
                        cameraDistance = 16f * density.density
                        translationY = delta * cardSpacingPx
                        rotationX = if (isExpanded) 0f else tiltDeg
                        this.scaleX = if (isExpanded) 1f else scaleX
                        this.alpha = if (isExpanded) 1f else alpha
                    }
                    .background(palette.bg.copy(alpha = if (isExpanded) 0.96f else 0.85f))
                    .then(
                        if (chrome != ChromeDensity.AIR) {
                            Modifier.border(
                                width = if (isFocused) 1.5.dp else 0.75.dp,
                                color = if (isFocused) palette.accent else palette.resting.copy(alpha = 0.45f)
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
                    .padding(horizontal = 14.dp, vertical = if (isFocused) 12.dp else 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (chrome != ChromeDensity.AIR) {
                            Text(
                                text = "${if (isFocused) "●" else "○"} ${item.indexNumber.toString().padStart(2, '0')}",
                                color = if (isFocused) palette.accent else palette.resting,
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
