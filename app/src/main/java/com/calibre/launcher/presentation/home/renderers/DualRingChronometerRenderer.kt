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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import com.calibre.launcher.data.prefs.Handedness
import com.calibre.launcher.domain.color.ColorResolver
import com.calibre.launcher.domain.gesture.GestureArbitrator
import com.calibre.launcher.domain.rotary.RotaryPhysicsEngine
import com.calibre.launcher.domain.typography.TypographyResolver
import com.calibre.launcher.presentation.DialItem
import com.calibre.launcher.presentation.MainUiState
import com.calibre.launcher.presentation.home.components.SplitFlapText
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Renderer B: Dual-Ring Chronometer (Live Concentric Dial + Split-Flap Tray).
 * Smooth continuous fractional scrolling on the outer thumb-arc with VelocityTracker fling inertia.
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
    val density = LocalDensity.current
    val rowSpacingPx = with(density) { 52.dp.toPx() }
    val physics = remember(rowSpacingPx) { RotaryPhysicsEngine(detentSpacingPx = rowSpacingPx * 1.45f) }
    var renderOffset by remember { mutableFloatStateOf(state.activeDialIndex.toFloat()) }
    var isTouched by remember { mutableStateOf(false) }
    var slideInwardActive by remember { mutableStateOf(false) }
    var slideMemberIndex by remember { mutableIntStateOf(0) }
    var dragAccumX by remember { mutableFloatStateOf(0f) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(items.size) {
        if (items.isNotEmpty()) {
            physics.snapTo(state.activeDialIndex, items.size)
            renderOffset = physics.offsetSlots
        }
    }

    LaunchedEffect(isTouched, items.size) {
        if (!isTouched && items.isNotEmpty()) {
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

    val isRight = state.prefs.handedness == Handedness.RIGHT
    val palette = state.palette
    val chrome = state.prefs.chromeDensity

    if (items.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("NO APPS DISCOVERED", color = palette.resting, fontSize = 13.sp)
        }
        return
    }

    val activeIdx = physics.activeIndex(items.size)
    val activeItem = items[activeIdx]

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(items.size, state.prefs.handedness, activeIdx) {
                val velocityTracker = VelocityTracker()
                detectDragGestures(
                    onDragStart = {
                        velocityTracker.resetTracking()
                        isTouched = true
                        dragAccumX = 0f
                        dragAccumY = 0f
                        slideInwardActive = false
                    },
                    onDragEnd = {
                        if (slideInwardActive && activeItem is DialItem.Folder) {
                            activeItem.members.getOrNull(slideMemberIndex)?.let(onLaunchApp)
                        } else {
                            physics.onFling(velocityTracker.calculateVelocity().y)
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
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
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
                            renderOffset = physics.offsetSlots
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
                Box(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxSize(),
                    contentAlignment = if (isRight) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    val anchorInt = renderOffset.roundToInt()
                    for (slotOffset in -4..4) {
                        val rawSlot = anchorInt + slotOffset
                        val idx = physics.wrapIndex(rawSlot, items.size)
                        val item = items[idx]
                        val delta = rawSlot - renderOffset
                        val absDelta = abs(delta)
                        if (absDelta > 4.2f) continue

                        val isFocused = absDelta < 0.5f
                        val alpha = (1f - (absDelta / 4.2f) * 0.78f).coerceIn(0.15f, 1f)
                        val scale = 0.88f + 0.14f * (1f - absDelta).coerceIn(0f, 1f)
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
                            normalizedArcPosition = (delta / 3.5f).coerceIn(-1f, 1f),
                            normalizedListPosition = item.indexNumber.toFloat() / items.size,
                            overrideColorHex = item.overrideColorHex
                        )
                        val label = TypographyResolver.formatText(
                            raw = item.label,
                            slotCase = slotConfig.textCase,
                            overrideCase = item.overrideCase
                        )
                        Row(
                            modifier = Modifier
                                .graphicsLayer {
                                    translationY = delta * rowSpacingPx
                                    scaleX = scale
                                    scaleY = scale
                                    this.alpha = alpha
                                }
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
                                    text = if (isFocused) "●" else "·",
                                    color = if (isFocused) palette.accent else palette.resting,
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
