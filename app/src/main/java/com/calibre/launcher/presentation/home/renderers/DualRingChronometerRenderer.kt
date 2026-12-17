package com.calibre.launcher.presentation.home.renderers

import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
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
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renderer B: Dual-Ring Chronometer (Live Concentric Dial + Split-Flap Tray).
 * Fixed pointerInput(Unit) stability + continuous circular arc & Gaussian color/size bloom.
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
    val currentItems by rememberUpdatedState(items)
    val currentHandedness by rememberUpdatedState(state.prefs.handedness)
    val currentOnActiveChanged by rememberUpdatedState(onActiveIndexChanged)
    val currentOnLaunchApp by rememberUpdatedState(onLaunchApp)

    val density = LocalDensity.current
    val arcRadiusPx = with(density) { 240.dp.toPx() }
    val detentPx = with(density) { 74.dp.toPx() }
    val physics = remember(detentPx, state.prefs.scrollFeel) {
        RotaryPhysicsEngine(
            detentSpacingPx = detentPx,
            dampingPerSec = state.prefs.scrollFeel.dampingPerSec,
            snapStiffness = state.prefs.scrollFeel.snapStiffness
        )
    }
    val infiniteTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "chronoIdle")
    val idleBreath by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(durationMillis = 3600),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "chronoIdleBreath"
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
        label = "chronoIdleRevolve"
    )
    var renderOffset by remember { mutableFloatStateOf(state.activeDialIndex.toFloat()) }
    var isTouched by remember { mutableStateOf(false) }
    var isPassiveIdle by remember { mutableStateOf(true) }
    LaunchedEffect(isTouched, state.expandedFolderId) {
        if (isTouched || state.expandedFolderId != null) {
            isPassiveIdle = false
        } else {
            kotlinx.coroutines.delay(3000)
            isPassiveIdle = true
        }
    }
    val touchEnergy by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isPassiveIdle) 0f else 1f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 650),
        label = "chronoTouchEnergy"
    )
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

    val activeIdx = physics.activeIndex(items.size)
    val activeItem = items[activeIdx]

    val currentOnToggleFolder by rememberUpdatedState(onToggleFolder)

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
                detectDragGestures(
                    onDragStart = {
                        velocityTracker.resetTracking()
                        isTouched = true
                        dragAccumX = 0f
                        dragAccumY = 0f
                        slideInwardActive = false
                    },
                    onDragEnd = {
                        val list = currentItems
                        val curItem = if (list.isNotEmpty()) list[physics.activeIndex(list.size)] else null
                        if (slideInwardActive && curItem is DialItem.Folder) {
                            curItem.members.getOrNull(slideMemberIndex)?.let { currentOnLaunchApp(it) }
                        } else {
                            val isOutward = when (currentHandedness) {
                                Handedness.RIGHT -> dragAccumX > 64f
                                Handedness.LEFT -> dragAccumX < -64f
                            }
                            if (isOutward && abs(dragAccumX) > abs(dragAccumY) * 1.15f &&
                                curItem is DialItem.Folder && state.expandedFolderId == curItem.folder.id
                            ) {
                                currentOnToggleFolder(curItem.folder.id)
                            } else {
                                physics.onFling(velocityTracker.calculateVelocity().y)
                            }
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
                        val list = currentItems
                        if (list.isEmpty()) return@detectDragGestures
                        val curItem = list[physics.activeIndex(list.size)]

                        if (!slideInwardActive &&
                            curItem is DialItem.Folder &&
                            GestureArbitrator.isInwardSlide(currentHandedness, dragAccumX)
                        ) {
                            slideInwardActive = true
                            dragAccumY = 0f
                        } else if (slideInwardActive &&
                            !GestureArbitrator.isInwardSlide(currentHandedness, dragAccumX)
                        ) {
                            // Sliding back outward cancels the 1-stroke folder launch
                            slideInwardActive = false
                        }

                        if (slideInwardActive && curItem is DialItem.Folder) {
                            slideMemberIndex = GestureArbitrator.resolveSlideMemberIndex(
                                deltaYPx = dragAccumY,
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
            .padding(horizontal = 16.dp)
    ) {
        // Live rotating chronometer ring gauge in background
        if (chrome != ChromeDensity.AIR) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerX = if (isRight) size.width * 0.65f else size.width * 0.35f
                val centerY = size.height * 0.5f
                val ringRadius = size.minDimension * 0.48f
                drawCircle(
                    color = palette.resting.copy(alpha = 0.16f),
                    radius = ringRadius,
                    center = Offset(centerX, centerY),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2.dp.toPx())
                )
                drawCircle(
                    color = palette.accent.copy(alpha = if (isTouched) 0.34f else 0.14f),
                    radius = ringRadius * 0.78f,
                    center = Offset(centerX, centerY),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8.dp.toPx())
                )
                val bracketR = ringRadius * 0.90f
                val bracketTopLeft = Offset(centerX - bracketR, centerY - bracketR)
                val bracketSize = androidx.compose.ui.geometry.Size(bracketR * 2f, bracketR * 2f)
                drawArc(
                    color = palette.accent.copy(alpha = if (isTouched) 0.42f else 0.18f),
                    startAngle = if (isRight) -55f else 125f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = bracketTopLeft,
                    size = bracketSize,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                )
                drawArc(
                    color = palette.resting.copy(alpha = 0.20f),
                    startAngle = if (isRight) 125f else -55f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = bracketTopLeft,
                    size = bracketSize,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx())
                )
                // Additional concentric partial rings of different sizes
                val innerArcR = ringRadius * 0.64f
                drawArc(
                    color = palette.accent.copy(alpha = if (isTouched) 0.36f else 0.16f),
                    startAngle = (if (isRight) -35f else 145f) + (renderOffset * 8f),
                    sweepAngle = 75f,
                    useCenter = false,
                    topLeft = Offset(centerX - innerArcR, centerY - innerArcR),
                    size = androidx.compose.ui.geometry.Size(innerArcR * 2f, innerArcR * 2f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2.dp.toPx())
                )
                val outerArcR = ringRadius * 1.06f
                drawArc(
                    color = palette.resting.copy(alpha = 0.24f),
                    startAngle = (if (isRight) 115f else -65f) - (renderOffset * 6f),
                    sweepAngle = 135f,
                    useCenter = false,
                    topLeft = Offset(centerX - outerArcR, centerY - outerArcR),
                    size = androidx.compose.ui.geometry.Size(outerArcR * 2f, outerArcR * 2f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8.dp.toPx())
                )
                val baseAngle = renderOffset * 0.35f + (1f - touchEnergy) * (idleRevolve * 2f * Math.PI.toFloat())
                if (chrome == ChromeDensity.INSTRUMENT) {
                    for (s in 0 until 12) {
                        val sa = baseAngle + (s / 12f) * (2f * Math.PI.toFloat())
                        drawLine(
                            color = palette.resting.copy(alpha = 0.10f),
                            start = Offset(centerX, centerY),
                            end = Offset(centerX + ringRadius * kotlin.math.cos(sa), centerY + ringRadius * kotlin.math.sin(sa)),
                            strokeWidth = 0.75.dp.toPx()
                        )
                    }
                }
                for (t in 0 until 36) {
                    val a = baseAngle + (t / 36f) * (2f * Math.PI.toFloat())
                    val innerR = ringRadius * (if (t % 9 == 0) 0.88f else 0.94f)
                    val outerR = ringRadius
                    drawLine(
                        color = if (t % 9 == 0) palette.accent.copy(alpha = 0.45f) else palette.resting.copy(alpha = 0.20f),
                        start = Offset(centerX + innerR * kotlin.math.cos(a), centerY + innerR * kotlin.math.sin(a)),
                        end = Offset(centerX + outerR * kotlin.math.cos(a), centerY + outerR * kotlin.math.sin(a)),
                        strokeWidth = if (t % 9 == 0) 1.6.dp.toPx() else 0.8.dp.toPx()
                    )
                }
                val baseTargetAngle = if (slideInwardActive) {
                    if (isRight) Math.PI.toFloat() else 0f
                } else {
                    if (isRight) 0f else Math.PI.toFloat()
                }
                val activeCount = if (slideInwardActive && activeItem is DialItem.Folder) {
                    activeItem.members.size.coerceAtLeast(1)
                } else 1
                val fracOffset = if (slideInwardActive) {
                    (slideMemberIndex - (activeCount - 1) / 2f) * 0.35f
                } else {
                    (renderOffset - renderOffset.roundToInt()) * 0.85f
                }
                val dirSign = if ((slideInwardActive && isRight) || (!slideInwardActive && !isRight)) -1f else 1f
                val handAngle = baseTargetAngle + dirSign * fracOffset
                val handLen = ringRadius * (if (isTouched) 0.92f else 0.78f)
                val tailLen = ringRadius * 0.18f
                val tailAngle = handAngle + Math.PI.toFloat()
                drawLine(
                    color = palette.accent.copy(alpha = if (isTouched) 0.85f else 0.40f),
                    start = Offset(
                        centerX + tailLen * kotlin.math.cos(tailAngle),
                        centerY + tailLen * kotlin.math.sin(tailAngle)
                    ),
                    end = Offset(
                        centerX + handLen * kotlin.math.cos(handAngle),
                        centerY + handLen * kotlin.math.sin(handAngle)
                    ),
                    strokeWidth = if (isTouched) 3.dp.toPx() else 2.dp.toPx()
                )
                drawCircle(
                    color = palette.accent,
                    radius = if (isTouched) 4.dp.toPx() else 2.5.dp.toPx(),
                    center = Offset(centerX, centerY)
                )
                // Outer cardinal dot at 12 o'clock
                drawCircle(
                    color = palette.accent.copy(alpha = 0.65f),
                    radius = 2.dp.toPx(),
                    center = Offset(centerX, centerY - ringRadius)
                )
            }
        }

        val baseStyle = TypographyResolver.resolveStyle(
            slot = state.prefs.restingDialSlot,
            fontManager = fontManager,
            importedFonts = state.importedFonts
        )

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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isRight && chrome != ChromeDensity.AIR) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(140.dp)
                                        .background(palette.resting.copy(alpha = 0.28f))
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .then(
                                        if (chrome != ChromeDensity.AIR) {
                                            Modifier
                                                .background(lerp(palette.bg, palette.accent, 0.08f).copy(alpha = 0.90f))
                                                .border(1.dp, palette.accent.copy(alpha = 0.65f))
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
                            if (!isRight && chrome != ChromeDensity.AIR) {
                                Spacer(Modifier.width(10.dp))
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(140.dp)
                                        .background(palette.resting.copy(alpha = 0.28f))
                                )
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

                        val focusCurve = exp(-(delta * delta) * 1.15f) * touchEnergy
                        val theta = (delta * 0.27f).coerceIn(-1.25f, 1.25f)
                        val translateY = arcRadiusPx * sin(theta)
                        val arcIndentPx = arcRadiusPx * (1f - cos(theta)) * 0.45f
                        val translateX = if (isRight) -arcIndentPx else arcIndentPx
                        val scale = 0.74f + 0.56f * focusCurve
                        val alpha = (0.20f + 0.80f * (1f - (absDelta / 4.2f)).coerceIn(0f, 1f))

                        val color = ColorResolver.resolveContinuousSlotColor(
                            palette = palette,
                            colorMode = state.prefs.colorMode,
                            focusFactor = focusCurve,
                            normalizedArcPosition = (delta / 3.5f).coerceIn(-1f, 1f),
                            normalizedListPosition = item.indexNumber.toFloat() / items.size,
                            overrideColorHex = item.overrideColorHex
                        )
                        val label = TypographyResolver.formatText(
                            raw = item.label,
                            slotCase = if (absDelta < 0.5f) state.prefs.activeDialSlot.textCase else state.prefs.restingDialSlot.textCase,
                            overrideCase = item.overrideCase
                        )
                        Row(
                            modifier = Modifier
                                .graphicsLayer {
                                    transformOrigin = TransformOrigin(if (isRight) 1f else 0f, 0.5f)
                                    translationY = translateY
                                    translationX = translateX
                                    scaleX = scale
                                    scaleY = scale
                                    this.alpha = alpha
                                }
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
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                style = baseStyle,
                                color = color,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (chrome != ChromeDensity.AIR) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (focusCurve > 0.6f) "●" else "·",
                                    color = lerp(palette.resting, palette.accent, focusCurve),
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
