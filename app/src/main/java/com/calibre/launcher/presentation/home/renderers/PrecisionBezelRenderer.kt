package com.calibre.launcher.presentation.home.renderers

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.calibre.launcher.data.db.AppEntity
import com.calibre.launcher.data.font.FontManager
import com.calibre.launcher.data.prefs.ChromeDensity
import com.calibre.launcher.data.prefs.Handedness
import com.calibre.launcher.domain.color.ColorResolver
import com.calibre.launcher.domain.rotary.RotaryPhysicsEngine
import com.calibre.launcher.domain.typography.TypographyResolver
import com.calibre.launcher.domain.gesture.GestureArbitrator
import com.calibre.launcher.presentation.DialItem
import com.calibre.launcher.presentation.MainUiState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renderer A: Precision Bezel (Inline Expanding Arc).
 * True circular arc geometry (R*sin(θ), R*(1-cos(θ))), Gaussian magnifying-loupe scale
 * anchored to the active thumb edge, continuous color bloom, and uninterrupted drag/fling.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PrecisionBezelRenderer(
    state: MainUiState,
    fontManager: FontManager,
    onActiveIndexChanged: (Int) -> Unit,
    onLaunchApp: (AppEntity) -> Unit,
    onToggleFolder: (String) -> Unit,
    onCollapseFolder: () -> Unit = {},
    onLongPressApp: (AppEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = state.dialItems
    val currentItems by rememberUpdatedState(items)
    val currentOnActiveChanged by rememberUpdatedState(onActiveIndexChanged)

    val density = LocalDensity.current
    val arcRadiusPx = with(density) { 270.dp.toPx() }
    val detentPx = with(density) { 78.dp.toPx() }
    val physics = remember(detentPx, state.prefs.scrollFeel) {
        RotaryPhysicsEngine(
            detentSpacingPx = detentPx,
            dampingPerSec = state.prefs.scrollFeel.dampingPerSec,
            snapStiffness = state.prefs.scrollFeel.snapStiffness
        )
    }
    var renderOffset by remember { mutableFloatStateOf(state.activeDialIndex.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var isPassiveIdle by remember { mutableStateOf(true) }
    LaunchedEffect(isDragging, state.expandedFolderId) {
        if (isDragging || state.expandedFolderId != null) {
            isPassiveIdle = false
        } else {
            kotlinx.coroutines.delay(3000)
            isPassiveIdle = true
        }
    }
    val activeFocusEnergy by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isPassiveIdle) 0f else 1f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 650),
        label = "bezelPassiveFade"
    )
    val dragEnergy by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 180),
        label = "bezelDragEnergy"
    )
    val infiniteTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "bezelIdle")
    val idleBreath by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(durationMillis = 3600),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "bezelIdleBreath"
    )
    val idleRevolve by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(
                durationMillis = 18000,
                easing = androidx.compose.animation.core.LinearEasing
            ),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart
        ),
        label = "bezelIdleRevolve"
    )
    val effectiveOffset = renderOffset + (1f - dragEnergy) * (sin(idleRevolve * 2f * Math.PI.toFloat()) * 0.14f)
    var slideInwardActive by remember { mutableStateOf(false) }
    var slideMemberIndex by remember { mutableStateOf(0) }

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
                    val (moving, crossed) = physics.stepFrame(currentItems.size, dtSec)
                    renderOffset = physics.offsetSlots
                    if (crossed != null) currentOnActiveChanged(crossed)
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

    val currentOnLaunchApp by rememberUpdatedState(onLaunchApp)
    val currentOnToggleFolder by rememberUpdatedState(onToggleFolder)
    val currentOnCollapseFolder by rememberUpdatedState(onCollapseFolder)
    val currentExpandedFolderId by rememberUpdatedState(state.expandedFolderId)
    val currentHandedness by rememberUpdatedState(state.prefs.handedness)

    // Stable pointerInput(Unit) so scrolling NEVER cancels mid-gesture;
    // Tap anywhere on the canvas OR flick inward to open the focused app/folder!
    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        if (currentExpandedFolderId != null) {
                            currentOnCollapseFolder()
                            return@detectTapGestures
                        }
                        val list = currentItems
                        if (list.isNotEmpty()) {
                            when (val focused = list[physics.activeIndex(list.size)]) {
                                is DialItem.SoloApp -> currentOnLaunchApp(focused.app)
                                is DialItem.Folder -> currentOnToggleFolder(focused.folder.id)
                            }
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                val velocityTracker = VelocityTracker()
                var accumX = 0f
                var accumY = 0f
                var slideDragY = 0f
                detectDragGestures(
                    onDragStart = {
                        velocityTracker.resetTracking()
                        accumX = 0f
                        accumY = 0f
                        slideDragY = 0f
                        slideInwardActive = false
                        isDragging = true
                    },
                    onDragEnd = {
                        val list = currentItems
                        val curItem = if (list.isNotEmpty()) list[physics.activeIndex(list.size)] else null
                        if (slideInwardActive && curItem is DialItem.Folder) {
                            curItem.members.getOrNull(slideMemberIndex)?.let { currentOnLaunchApp(it) }
                        } else {
                            val isInward = when (currentHandedness) {
                                Handedness.RIGHT -> accumX < -64f
                                Handedness.LEFT -> accumX > 64f
                            }
                            val isOutward = when (currentHandedness) {
                                Handedness.RIGHT -> accumX > 64f
                                Handedness.LEFT -> accumX < -64f
                            }
                            if (list.isNotEmpty() && isInward && abs(accumX) > abs(accumY) * 1.15f) {
                                when (val focused = list[physics.activeIndex(list.size)]) {
                                    is DialItem.SoloApp -> currentOnLaunchApp(focused.app)
                                    is DialItem.Folder -> currentOnToggleFolder(focused.folder.id)
                                }
                            } else if (isOutward && abs(accumX) > abs(accumY) * 1.15f && currentExpandedFolderId != null) {
                                currentOnCollapseFolder()
                            } else {
                                physics.onFling(velocityTracker.calculateVelocity().y)
                            }
                        }
                        slideInwardActive = false
                        isDragging = false
                    },
                    onDragCancel = {
                        slideInwardActive = false
                        isDragging = false
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        accumX += dragAmount.x
                        accumY += dragAmount.y
                        val list = currentItems
                        if (list.isEmpty()) return@detectDragGestures
                        val curItem = list[physics.activeIndex(list.size)]

                        if (!slideInwardActive &&
                            curItem is DialItem.Folder &&
                            GestureArbitrator.isInwardSlide(currentHandedness, accumX)
                        ) {
                            slideInwardActive = true
                            slideDragY = 0f
                            slideMemberIndex = 0
                        } else if (slideInwardActive &&
                            !GestureArbitrator.isInwardSlide(currentHandedness, accumX)
                        ) {
                            slideInwardActive = false
                        }

                        if (slideInwardActive && curItem is DialItem.Folder) {
                            slideDragY += dragAmount.y
                            slideMemberIndex = GestureArbitrator.resolveSlideMemberIndex(
                                deltaYPx = slideDragY,
                                memberCount = curItem.members.size
                            )
                        } else {
                            if (currentExpandedFolderId != null && abs(accumY) > 24f) {
                                currentOnCollapseFolder()
                            }
                            val crossed = physics.onDragDelta(dragAmount.y, list.size)
                            renderOffset = physics.offsetSlots
                            if (crossed != null) currentOnActiveChanged(crossed)
                        }
                    }
                )
            }
    ) {
        // Curved bezel ticks + scroll-reactive focal sweep along the thumb edge
        if (chrome != ChromeDensity.AIR) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val edgeX = if (isRight) size.width - 10.dp.toPx() else 10.dp.toPx()
                val tickLen = if (chrome == ChromeDensity.INSTRUMENT) 11.dp.toPx() else 7.dp.toPx()
                val steps = if (chrome == ChromeDensity.INSTRUMENT) 28 else 14
                val topY = size.height * 0.12f
                val botY = size.height * 0.88f
                val phaseShift = (renderOffset % 1f) * ((botY - topY) / steps)
                // Curved bezel track line
                drawLine(
                    color = palette.resting.copy(alpha = 0.22f),
                    start = Offset(edgeX, topY),
                    end = Offset(edgeX, botY),
                    strokeWidth = 1.dp.toPx()
                )
                for (i in 0..steps) {
                    val frac = i / steps.toFloat()
                    val y = (topY + (botY - topY) * frac + phaseShift).coerceIn(topY, botY)
                    val distCenter = abs(frac - 0.5f) * 2f
                    val tickColor = lerp(palette.accent, palette.resting.copy(alpha = 0.25f), distCenter.coerceIn(0f, 1f))
                    val dragBoost = if (isDragging) 1.32f else 1f
                    val len = tickLen * (1.25f - 0.55f * distCenter) * dragBoost
                    drawLine(
                        color = tickColor,
                        start = Offset(edgeX, y),
                        end = Offset(if (isRight) edgeX - len else edgeX + len, y),
                        strokeWidth = if (distCenter < 0.08f) 2.4.dp.toPx() else 1.dp.toPx()
                    )
                }
                // Active focal needle at center
                val centerY = size.height * 0.5f
                val needleLen = (16f + 8f * dragEnergy + 2f * idleBreath).dp.toPx()
                drawLine(
                    color = palette.accent,
                    start = Offset(edgeX, centerY),
                    end = Offset(if (isRight) edgeX - needleLen else edgeX + needleLen, centerY),
                    strokeWidth = (2.2f + 0.8f * dragEnergy).dp.toPx()
                )
                // Blueprint spindle / burst wheel in INSTRUMENT chrome
                if (chrome == ChromeDensity.INSTRUMENT) {
                    val pivotX = if (isRight) size.width + 60.dp.toPx() else -60.dp.toPx()
                    val spokeCount = 16
                    val baseAngle = renderOffset * 0.22f + idleBreath * 0.04f
                    val outerR = size.width * 0.92f
                    val innerR = 48.dp.toPx()
                    for (s in 0 until spokeCount) {
                        val a = baseAngle + (s / spokeCount.toFloat()) * (2f * Math.PI.toFloat())
                        drawLine(
                            color = palette.resting.copy(alpha = 0.14f + 0.08f * dragEnergy),
                            start = Offset(pivotX + innerR * cos(a), centerY + innerR * sin(a)),
                            end = Offset(pivotX + outerR * cos(a), centerY + outerR * sin(a)),
                            strokeWidth = 0.75.dp.toPx()
                        )
                    }
                    drawCircle(
                        color = palette.accent.copy(alpha = 0.18f + 0.10f * idleBreath),
                        radius = size.width * 0.65f,
                        center = Offset(pivotX, centerY),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.8.dp.toPx())
                    )
                }
            }
        }

        // Fixed Center Lock-Notch Reticle with soft focal accent glow
        if (chrome != ChromeDensity.AIR && expandedFolder == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 18.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = if (isRight) {
                                listOf(Color.Transparent, palette.accent.copy(alpha = 0.10f + 0.12f * dragEnergy))
                            } else {
                                listOf(palette.accent.copy(alpha = 0.10f + 0.12f * dragEnergy), Color.Transparent)
                            }
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(58.dp)
            ) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(palette.accent.copy(alpha = 0.85f)))
                Box(Modifier.fillMaxWidth().height(1.dp).background(palette.accent.copy(alpha = 0.85f)))
            }
        }

        // Base typography style (smoothly scaled via graphicsLayer loupe curve)
        val baseStyle = TypographyResolver.resolveStyle(
            slot = state.prefs.restingDialSlot,
            fontManager = fontManager,
            importedFonts = state.importedFonts
        )

        val anchorInt = renderOffset.roundToInt()
        for (slotOffset in -4..4) {
            val rawSlot = anchorInt + slotOffset
            val itemIdx = physics.wrapIndex(rawSlot, items.size)
            val item = items[itemIdx]
            val delta = rawSlot - renderOffset
            val absDelta = abs(delta)
            if (absDelta > 4.2f) continue

            // Gaussian magnifying-loupe focus curve: 1.0 at center, fades to 0.0 when passively idle
            val focusCurve = exp(-(delta * delta) * 1.15f) * activeFocusEnergy
            val isFocused = absDelta < 0.5f
            val retreatFactor = if (expandedFolder != null && !isFocused) 0.18f else 1f

            // True circular arc projection
            val theta = (delta * 0.27f).coerceIn(-1.25f, 1.25f)
            val translateY = arcRadiusPx * sin(theta) * (if (expandedFolder != null && !isFocused) 1.25f else 1f)
            val arcIndentPx = arcRadiusPx * (1f - cos(theta)) * 0.72f
            val translateX = if (isRight) -arcIndentPx else arcIndentPx

            // Rich continuous loupe scaling (0.74x periphery -> 1.38x center)
            val scale = (0.74f + 0.64f * focusCurve) * (item.overrideScale ?: 1f).coerceIn(0.8f, 1.3f)
            val alpha = (0.20f + 0.80f * (1f - (absDelta / 4.2f)).coerceIn(0f, 1f)) * retreatFactor

            // Continuous color bloom from resting/wave -> active
            val slotColor = ColorResolver.resolveContinuousSlotColor(
                palette = palette,
                colorMode = state.prefs.colorMode,
                focusFactor = focusCurve,
                normalizedArcPosition = (delta / 3.5f).coerceIn(-1f, 1f),
                normalizedListPosition = item.indexNumber.toFloat() / items.size.coerceAtLeast(1),
                overrideColorHex = item.overrideColorHex
            )
            val indexColor = lerp(palette.resting, palette.accent, focusCurve)

            val formattedLabel = TypographyResolver.formatText(
                raw = item.label,
                slotCase = if (isFocused) state.prefs.activeDialSlot.textCase else state.prefs.restingDialSlot.textCase,
                overrideCase = item.overrideCase
            )

            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(if (isRight) 1f else 0f, 0.5f)
                        this.translationY = translateY
                        this.translationX = translateX
                        this.rotationZ = if (isRight) delta * 1.8f else -delta * 1.8f
                        this.scaleX = scale
                        this.scaleY = scale
                        this.alpha = alpha
                    }
                    .combinedClickable(
                        onClick = {
                            if (!isFocused) {
                                physics.snapTo(itemIdx, items.size)
                                renderOffset = physics.offsetSlots
                                onActiveIndexChanged(itemIdx)
                            } else {
                                when (item) {
                                    is DialItem.SoloApp -> onLaunchApp(item.app)
                                    is DialItem.Folder -> onToggleFolder(item.folder.id)
                                }
                            }
                        },
                        onLongClick = {
                            if (item is DialItem.SoloApp) onLongPressApp(item.app)
                        }
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (isRight) Arrangement.End else Arrangement.Start
            ) {
                if (chrome != ChromeDensity.AIR) {
                    val chamberDot = if (focusCurve > 0.6f) "●" else "○"
                    val indexStr = item.indexNumber.toString().padStart(2, '0')
                    Text(
                        text = "$chamberDot $indexStr",
                        color = indexColor,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.width(10.dp))
                }

                val slotSizeSp = androidx.compose.ui.util.lerp(
                    state.prefs.restingDialSlot.sizeSp,
                    state.prefs.activeDialSlot.sizeSp,
                    focusCurve
                )
                val slotTrackingEm = androidx.compose.ui.util.lerp(
                    state.prefs.restingDialSlot.letterSpacingEm,
                    state.prefs.activeDialSlot.letterSpacingEm,
                    focusCurve
                )
                Text(
                    text = formattedLabel,
                    style = baseStyle.copy(
                        fontSize = slotSizeSp.sp,
                        letterSpacing = slotTrackingEm.em
                    ),
                    color = slotColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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

        // Inline Expanded Folder Drawer Overlay (also shown during 1-stroke inward slide)
        val activeSlideFolder = if (slideInwardActive && items.isNotEmpty()) {
            items[physics.activeIndex(items.size)] as? DialItem.Folder
        } else null
        val drawerFolder = expandedFolder ?: activeSlideFolder
        AnimatedVisibility(
            visible = drawerFolder != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = 86.dp, start = 28.dp, end = 28.dp)
        ) {
            if (drawerFolder != null) {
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
                    if (drawerFolder.members.isEmpty()) {
                        Text("EMPTY FOLDER — OPEN ORGANIZER", color = palette.resting, fontSize = 11.sp)
                    } else {
                        drawerFolder.members.forEachIndexed { idx, member ->
                            val highlighted = slideInwardActive && idx == slideMemberIndex
                            val memberLabel = TypographyResolver.formatText(
                                raw = if (member.isWorkProfile) "${member.displayName} [W]" else member.displayName,
                                slotCase = state.prefs.folderRowSlot.textCase,
                                overrideCase = member.overrideCase
                            )
                            val branch = if (idx == drawerFolder.members.lastIndex) "└─" else "├─"
                            val num = (idx + 1).toString().padStart(2, '0')
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (highlighted) palette.accent.copy(alpha = 0.14f) else Color.Transparent
                                        )
                                        .combinedClickable(
                                            onClick = { onLaunchApp(member) },
                                            onLongClick = { onLongPressApp(member) }
                                        )
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                horizontalArrangement = if (isRight) Arrangement.End else Arrangement.Start,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (chrome != ChromeDensity.AIR) {
                                    Text(
                                        text = if (highlighted) "▶ $num  " else "$branch $num  ",
                                        color = palette.accent,
                                        fontSize = 11.sp
                                    )
                                }
                                Text(
                                    text = memberLabel,
                                    style = folderSlotStyle,
                                    color = if (highlighted) palette.accent else palette.active
                                )
                                val memberUnread = state.unreadCounts[member.packageName] ?: 0
                                if (chrome != ChromeDensity.AIR && memberUnread > 0) {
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
