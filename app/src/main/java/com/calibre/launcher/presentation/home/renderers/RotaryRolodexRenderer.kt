package com.calibre.launcher.presentation.home.renderers

import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.calibre.launcher.data.db.AppEntity
import com.calibre.launcher.data.font.FontManager
import com.calibre.launcher.data.prefs.ChromeDensity
import com.calibre.launcher.domain.color.ColorResolver
import com.calibre.launcher.domain.rotary.RotaryPhysicsEngine
import com.calibre.launcher.domain.typography.TypographyResolver
import com.calibre.launcher.domain.gesture.GestureArbitrator
import com.calibre.launcher.presentation.DialItem
import com.calibre.launcher.presentation.MainUiState
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renderer C: Rotary Rolodex (Perspective Split-Flap Drum).
 * True 3D cylindrical drum projection with continuous Gaussian size/color bloom
 * and uninterrupted VelocityTracker fling inertia.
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
    val currentItems by rememberUpdatedState(items)
    val currentOnActiveChanged by rememberUpdatedState(onActiveIndexChanged)

    val density = LocalDensity.current
    val drumRadiusPx = with(density) { 230.dp.toPx() }
    val detentPx = with(density) { 80.dp.toPx() }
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
        label = "rolodexPassiveFade"
    )
    val dragEnergy by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 180),
        label = "rolodexDragEnergy"
    )
    val infiniteTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "rolodexIdle")
    val idleBreath by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(durationMillis = 3600),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "rolodexIdleBreath"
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
        label = "rolodexIdleRevolve"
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

    val palette = state.palette
    val chrome = state.prefs.chromeDensity

    if (items.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("NO APPS DISCOVERED", color = palette.resting, fontSize = 13.sp)
        }
        return
    }

    val baseStyle = TypographyResolver.resolveStyle(
        slot = state.prefs.restingDialSlot,
        fontManager = fontManager,
        importedFonts = state.importedFonts
    )

    val currentOnLaunchApp by rememberUpdatedState(onLaunchApp)
    val currentOnToggleFolder by rememberUpdatedState(onToggleFolder)
    val currentHandedness by rememberUpdatedState(state.prefs.handedness)

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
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
                                com.calibre.launcher.data.prefs.Handedness.RIGHT -> accumX < -64f
                                com.calibre.launcher.data.prefs.Handedness.LEFT -> accumX > 64f
                            }
                            val isOutward = when (currentHandedness) {
                                com.calibre.launcher.data.prefs.Handedness.RIGHT -> accumX > 64f
                                com.calibre.launcher.data.prefs.Handedness.LEFT -> accumX < -64f
                            }
                            if (list.isNotEmpty() && isInward && abs(accumX) > abs(accumY) * 1.15f) {
                                when (val focused = list[physics.activeIndex(list.size)]) {
                                    is DialItem.SoloApp -> currentOnLaunchApp(focused.app)
                                    is DialItem.Folder -> currentOnToggleFolder(focused.folder.id)
                                }
                            } else if (list.isNotEmpty() && isOutward && abs(accumX) > abs(accumY) * 1.15f) {
                                val focused = list[physics.activeIndex(list.size)]
                                if (focused is DialItem.Folder && state.expandedFolderId == focused.folder.id) {
                                    currentOnToggleFolder(focused.folder.id)
                                } else {
                                    physics.onFling(velocityTracker.calculateVelocity().y)
                                }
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
                            val crossed = physics.onDragDelta(dragAmount.y, list.size)
                            renderOffset = physics.offsetSlots
                            if (crossed != null) currentOnActiveChanged(crossed)
                        }
                    }
                )
            }
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        // Scroll-reactive drum sprocket ticks along both edges
        if (chrome != ChromeDensity.AIR) {
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val steps = 16
                val topY = size.height * 0.14f
                val botY = size.height * 0.86f
                // Drum-edge frame rails
                drawLine(
                    color = palette.resting.copy(alpha = 0.22f),
                    start = androidx.compose.ui.geometry.Offset(0f, topY),
                    end = androidx.compose.ui.geometry.Offset(0f, botY),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = palette.resting.copy(alpha = 0.22f),
                    start = androidx.compose.ui.geometry.Offset(size.width, topY),
                    end = androidx.compose.ui.geometry.Offset(size.width, botY),
                    strokeWidth = 1.dp.toPx()
                )
                val phase = (renderOffset % 1f) * ((botY - topY) / steps) + idleBreath * 2f
                for (i in 0..steps) {
                    val y = (topY + (botY - topY) * (i / steps.toFloat()) + phase).coerceIn(topY, botY)
                    val dist = abs((i / steps.toFloat()) - 0.5f) * 2f
                    val len = (4f + 5f * (1f - dist)) * (1f + 0.45f * dragEnergy)
                    val color = lerp(palette.accent, palette.resting.copy(alpha = 0.2f), dist.coerceIn(0f, 1f))
                    drawLine(
                        color = color,
                        start = androidx.compose.ui.geometry.Offset(0f, y),
                        end = androidx.compose.ui.geometry.Offset(len.dp.toPx(), y),
                        strokeWidth = 1.2.dp.toPx()
                    )
                    drawLine(
                        color = color,
                        start = androidx.compose.ui.geometry.Offset(size.width, y),
                        end = androidx.compose.ui.geometry.Offset(size.width - len.dp.toPx(), y),
                        strokeWidth = 1.2.dp.toPx()
                    )
                }
            }
        }

        val anchorInt = renderOffset.roundToInt()
        val seenIndices = mutableSetOf<Int>()
        for (slotOffset in -3..3) {
            val rawSlot = anchorInt + slotOffset
            val idx = physics.wrapIndex(rawSlot, items.size)
            if (!seenIndices.add(idx)) continue
            val item = items[idx]
            val delta = rawSlot - effectiveOffset
            val absDelta = abs(delta)
            if (absDelta > 3.5f) continue

            val focusCurve = exp(-(delta * delta) * 1.15f) * activeFocusEnergy
            val theta = (delta * 0.34f).coerceIn(-1.25f, 1.25f)
            val translateY = drumRadiusPx * sin(theta)
            val tiltDeg = (delta * -22f).coerceIn(-68f, 68f)
            val scale = 0.78f + 0.30f * focusCurve
            val alpha = (0.18f + 0.82f * (1f - (absDelta / 3.5f)).coerceIn(0f, 1f))

            val color = ColorResolver.resolveContinuousSlotColor(
                palette = palette,
                colorMode = state.prefs.colorMode,
                focusFactor = focusCurve,
                normalizedArcPosition = (delta / 3f).coerceIn(-1f, 1f),
                normalizedListPosition = item.indexNumber.toFloat() / items.size,
                overrideColorHex = item.overrideColorHex
            )
            val borderColor = lerp(palette.resting.copy(alpha = 0.35f), palette.accent, focusCurve)
            val label = TypographyResolver.formatText(
                raw = item.label,
                slotCase = if (absDelta < 0.5f) state.prefs.activeDialSlot.textCase else state.prefs.restingDialSlot.textCase,
                overrideCase = item.overrideCase
            )
            val isExpanded = item is DialItem.Folder &&
                (state.expandedFolderId == item.folder.id || (slideInwardActive && absDelta < 0.5f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isExpanded) 10f else 1f - absDelta * 0.1f)
                    .graphicsLayer {
                        cameraDistance = 14f * density.density
                        translationY = translateY
                        rotationX = if (isExpanded) 0f else tiltDeg
                        this.scaleX = if (isExpanded) 1f else scale
                        this.scaleY = if (isExpanded) 1f else scale
                        this.alpha = if (isExpanded) 1f else alpha
                    }
                    .then(
                        if (chrome != ChromeDensity.AIR) {
                            Modifier
                                .background(
                                    lerp(palette.bg, palette.accent, if (isExpanded) 0.12f else 0.04f)
                                        .copy(alpha = if (isExpanded) 0.96f else 0.90f)
                                )
                                .border(
                                    width = (0.75f + 1.0f * focusCurve).dp,
                                    color = borderColor
                                )
                        } else {
                            Modifier
                        }
                    )
                    .combinedClickable(
                        onClick = {
                            if (absDelta >= 0.5f) {
                                physics.snapTo(idx, items.size)
                                renderOffset = physics.offsetSlots
                                onActiveIndexChanged(idx)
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
                    .padding(horizontal = 14.dp, vertical = 11.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (currentHandedness == com.calibre.launcher.data.prefs.Handedness.RIGHT) {
                        Arrangement.End
                    } else {
                        Arrangement.Start
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        if (chrome != ChromeDensity.AIR) {
                            Text(
                                text = item.indexNumber.toString().padStart(2, '0'),
                                color = lerp(palette.resting, palette.accent, focusCurve),
                                fontSize = 10.sp,
                                modifier = Modifier.width(24.dp)
                            )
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
                            text = label,
                            style = baseStyle.copy(
                                fontSize = slotSizeSp.sp,
                                letterSpacing = slotTrackingEm.em
                            ),
                            color = color,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        if (state.prefs.showNotificationPips && item.unreadCount > 0) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .width(5.dp)
                                    .height(5.dp)
                                    .background(palette.accent, androidx.compose.foundation.shape.CircleShape)
                            )
                        }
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
                            val highlighted = slideInwardActive && mIdx == slideMemberIndex
                            val memberLabel = TypographyResolver.formatText(
                                raw = if (member.isWorkProfile) "${member.displayName} [W]" else member.displayName,
                                slotCase = state.prefs.folderRowSlot.textCase,
                                overrideCase = member.overrideCase
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (highlighted) palette.accent.copy(alpha = 0.16f) else androidx.compose.ui.graphics.Color.Transparent
                                    )
                                    .combinedClickable(
                                        onClick = { onLaunchApp(member) },
                                        onLongClick = { onLongPressApp(member) }
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (state.prefs.handedness == com.calibre.launcher.data.prefs.Handedness.RIGHT) {
                                    Text(
                                        text = if (highlighted) "◀" else branch,
                                        color = palette.accent,
                                        fontSize = 11.sp,
                                        modifier = Modifier.width(22.dp)
                                    )
                                }
                                Text(
                                    text = memberLabel,
                                    style = folderStyle,
                                    color = if (highlighted) palette.accent else palette.active,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
