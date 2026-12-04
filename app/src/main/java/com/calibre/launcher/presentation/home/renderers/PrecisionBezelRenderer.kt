package com.calibre.launcher.presentation.home.renderers

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
import com.calibre.launcher.domain.rotary.RotaryPhysicsEngine
import com.calibre.launcher.domain.typography.TypographyResolver
import com.calibre.launcher.presentation.DialItem
import com.calibre.launcher.presentation.MainUiState
import com.calibre.launcher.presentation.home.components.SplitFlapText
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * Renderer A: Precision Bezel (Inline Expanding Arc).
 * Uses continuous fractional sub-pixel translation, VelocityTracker fling inertia,
 * and display-synced withFrameNanos settling into a fixed center lock-notch reticle.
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
    val density = LocalDensity.current
    val rowSpacingPx = with(density) { 56.dp.toPx() }
    val maxArcIndentPx = with(density) { 46.dp.toPx() }
    val physics = remember(rowSpacingPx) { RotaryPhysicsEngine(detentSpacingPx = rowSpacingPx * 1.45f) }
    var renderOffset by remember { mutableFloatStateOf(state.activeDialIndex.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(items.size) {
        if (items.isNotEmpty()) {
            physics.snapTo(state.activeDialIndex, items.size)
            renderOffset = physics.offsetSlots
        }
    }

    // Display-synced (60/90/120Hz) inertia & detent settling loop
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

    val isRight = state.prefs.handedness == Handedness.RIGHT
    val palette = state.palette
    val chrome = state.prefs.chromeDensity

    if (items.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("NO APPS DISCOVERED", color = palette.resting, fontSize = 13.sp)
        }
        return
    }

    val expandedFolder = items.firstOrNull {
        it is DialItem.Folder && it.folder.id == state.expandedFolderId
    } as? DialItem.Folder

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
                        val velY = velocityTracker.calculateVelocity().y
                        physics.onFling(velY)
                        isDragging = false
                    },
                    onDragCancel = {
                        isDragging = false
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        val crossed = physics.onDragDelta(dragAmount, items.size)
                        renderOffset = physics.offsetSlots
                        if (crossed != null) onActiveIndexChanged(crossed)
                    }
                )
            }
    ) {
        // Bezel hairline ticks (hidden in AIR chrome mode)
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
                    val isCenter = abs(frac - 0.5f) < 0.05f
                    drawLine(
                        color = if (isCenter) palette.accent else palette.resting.copy(alpha = 0.3f),
                        start = Offset(edgeX, y),
                        end = Offset(if (isRight) edgeX - tickLen else edgeX + tickLen, y),
                        strokeWidth = if (isCenter) 2.dp.toPx() else 1.dp.toPx()
                    )
                }
            }
        }

        // Fixed Center Lock-Notch Reticle Rails
        if (chrome != ChromeDensity.AIR && expandedFolder == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(48.dp)
            ) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(palette.accent.copy(alpha = 0.85f)))
                Box(Modifier.fillMaxWidth().height(1.dp).background(palette.accent.copy(alpha = 0.85f)))
            }
        }

        // Continuous Fractional Dial Slots (-4..4 around current integer anchor)
        val anchorInt = renderOffset.roundToInt()
        for (slotOffset in -4..4) {
            val rawSlot = anchorInt + slotOffset
            val itemIdx = physics.wrapIndex(rawSlot, items.size)
            val item = items[itemIdx]
            val delta = rawSlot - renderOffset // continuous signed distance in slot units
            val absDelta = abs(delta)
            if (absDelta > 4.2f) continue

            // When a folder is expanded, retreat peripheral items smoothly
            val focusWeight = (1f - absDelta).coerceIn(0f, 1f)
            val isFocused = absDelta < 0.5f
            val retreatFactor = if (expandedFolder != null && !isFocused) 0.25f else 1f
            val normalizedArc = (delta / 3.5f).coerceIn(-1f, 1f)
            val arcIndentPx = (1f - cos(normalizedArc * 1.15f)) * maxArcIndentPx
            val translateX = if (isRight) -arcIndentPx else arcIndentPx
            val translateY = delta * rowSpacingPx * (if (expandedFolder != null && !isFocused) 1.35f else 1f)
            val alpha = (1f - (absDelta / 4.2f) * 0.78f).coerceIn(0.15f, 1f) * retreatFactor
            val scale = 0.88f + 0.14f * focusWeight

            val slotColor = ColorResolver.resolveSlotColor(
                palette = palette,
                colorMode = state.prefs.colorMode,
                isActive = isFocused,
                normalizedArcPosition = normalizedArc,
                normalizedListPosition = item.indexNumber.toFloat() / items.size.coerceAtLeast(1),
                overrideColorHex = item.overrideColorHex
            )

            val slotConfig = if (isFocused) state.prefs.activeDialSlot else state.prefs.restingDialSlot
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

            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        this.translationY = translateY
                        this.translationX = translateX
                        this.scaleX = scale
                        this.scaleY = scale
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
                    )
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (isRight) Arrangement.End else Arrangement.Start
            ) {
                if (chrome != ChromeDensity.AIR) {
                    val chamberDot = if (isFocused) "●" else "○"
                    val indexStr = item.indexNumber.toString().padStart(2, '0')
                    Text(
                        text = "$chamberDot $indexStr",
                        color = if (isFocused) palette.accent else palette.resting,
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
                    Text("[${item.unreadCount}]", color = palette.accent2, fontSize = 11.sp)
                }
                if (item.isPlayingMedia) {
                    Spacer(Modifier.width(8.dp))
                    Text("PLAYING", color = palette.accent2, fontSize = 10.sp)
                }
            }
        }

        // Inline Expanded Folder Drawer Overlay (smoothly expands below center reticle)
        AnimatedVisibility(
            visible = expandedFolder != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = 84.dp, start = 28.dp, end = 28.dp)
        ) {
            if (expandedFolder != null) {
                val folderSlotStyle = TypographyResolver.resolveStyle(
                    slot = state.prefs.folderRowSlot,
                    fontManager = fontManager,
                    importedFonts = state.importedFonts
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.bg.copy(alpha = 0.94f))
                        .padding(vertical = 10.dp, horizontal = 12.dp),
                    horizontalAlignment = if (isRight) Alignment.End else Alignment.Start
                ) {
                    if (expandedFolder.members.isEmpty()) {
                        Text("EMPTY FOLDER — OPEN ORGANIZER", color = palette.resting, fontSize = 11.sp)
                    } else {
                        expandedFolder.members.forEachIndexed { idx, member ->
                            val memberLabel = TypographyResolver.formatText(
                                raw = if (member.isWorkProfile) "${member.displayName} [W]" else member.displayName,
                                slotCase = state.prefs.folderRowSlot.textCase,
                                overrideCase = member.overrideCase
                            )
                            val branch = if (idx == expandedFolder.members.lastIndex) "└─" else "├─"
                            val num = (idx + 1).toString().padStart(2, '0')
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = { onLaunchApp(member) },
                                        onLongClick = { onLongPressApp(member) }
                                    )
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = if (isRight) Arrangement.End else Arrangement.Start,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("$branch $num  ", color = palette.accent, fontSize = 11.sp)
                                Text(memberLabel, style = folderSlotStyle, color = palette.active)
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
        }
    }
}
