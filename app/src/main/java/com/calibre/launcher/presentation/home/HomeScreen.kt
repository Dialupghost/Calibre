package com.calibre.launcher.presentation.home

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calibre.launcher.data.font.FontManager
import com.calibre.launcher.data.prefs.BackgroundSurface
import com.calibre.launcher.data.prefs.ChromeDensity
import com.calibre.launcher.data.prefs.ClockFormat
import com.calibre.launcher.data.prefs.DialLayout
import com.calibre.launcher.data.prefs.HeaderStyle
import com.calibre.launcher.domain.gesture.GestureArbitrator
import com.calibre.launcher.domain.typography.TypographyResolver
import com.calibre.launcher.presentation.AppSurface
import com.calibre.launcher.presentation.MainIntent
import com.calibre.launcher.presentation.MainUiState
import com.calibre.launcher.presentation.home.renderers.DualRingChronometerRenderer
import com.calibre.launcher.presentation.home.renderers.PrecisionBezelRenderer
import com.calibre.launcher.presentation.home.renderers.RotaryRolodexRenderer
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    state: MainUiState,
    fontManager: FontManager,
    onIntent: (MainIntent) -> Unit
) {
    val context = LocalContext.current
    val palette = state.palette
    val chrome = state.prefs.chromeDensity

    // Live telemetry clock & battery
    var timeText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    var batteryPct by remember { mutableIntStateOf(100) }

    LaunchedEffect(state.prefs.clockFormat) {
        val pattern = when (state.prefs.clockFormat) {
            ClockFormat.H24_SECONDS -> "HH:mm:ss"
            ClockFormat.H24 -> "HH:mm"
            ClockFormat.H12 -> "h:mm a"
            ClockFormat.H12_SECONDS -> "h:mm:ss a"
        }
        val timeFmt = SimpleDateFormat(pattern, Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEE dd MMM", Locale.getDefault())
        while (true) {
            val now = Date()
            timeText = timeFmt.format(now).uppercase(Locale.getDefault())
            dateText = dateFmt.format(now).uppercase(Locale.getDefault())
            val batIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = batIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            if (level >= 0 && scale > 0) batteryPct = (level * 100) / scale
            delay(1000L)
        }
    }

    val canvasBackground = when (state.prefs.backgroundSurface) {
        BackgroundSurface.SOLID_CANVAS,
        BackgroundSurface.GRID,
        BackgroundSurface.DOT_MATRIX,
        BackgroundSurface.RADIAL_RINGS,
        BackgroundSurface.DIAGONAL_LINES -> palette.bg
        BackgroundSurface.SYSTEM_WALLPAPER -> palette.bg.copy(alpha = state.prefs.wallpaperScrimAlpha)
    }

    val headerStyle = TypographyResolver.resolveStyle(
        slot = state.prefs.headerSlot,
        fontManager = fontManager,
        importedFonts = state.importedFonts
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasBackground)
    ) {
        if (state.prefs.backgroundSurface == BackgroundSurface.SYSTEM_WALLPAPER) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(
                                palette.bg.copy(alpha = 0.62f),
                                palette.bg.copy(alpha = 0.36f),
                                palette.bg.copy(alpha = 0.62f)
                            )
                        )
                    )
            )
        } else if (state.prefs.backgroundSurface != BackgroundSurface.SOLID_CANVAS) {
            val infiniteTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "bgAmbient")
            val ambientPhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                    animation = androidx.compose.animation.core.tween(durationMillis = 16000, easing = androidx.compose.animation.core.LinearEasing),
                    repeatMode = androidx.compose.animation.core.RepeatMode.Restart
                ),
                label = "ambientPhase"
            )
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val twoPi = 6.2831855f
                val angle = ambientPhase * twoPi
                val lineColor = palette.resting.copy(alpha = 0.16f)
                val accentLineColor = palette.accent.copy(alpha = 0.14f)
                when (state.prefs.backgroundSurface) {
                    BackgroundSurface.GRID -> {
                        val step = 40.dp.toPx()
                        var x = 0f
                        var colIdx = 0
                        while (x <= size.width) {
                            drawLine(
                                if (colIdx % 3 == 0) accentLineColor else lineColor,
                                androidx.compose.ui.geometry.Offset(x, 0f),
                                androidx.compose.ui.geometry.Offset(x, size.height),
                                if (colIdx % 3 == 0) 1.dp.toPx() else 0.65.dp.toPx()
                            )
                            x += step
                            colIdx++
                        }
                        var y = 0f
                        var rowIdx = 0
                        while (y <= size.height) {
                            drawLine(
                                if (rowIdx % 3 == 0) accentLineColor else lineColor,
                                androidx.compose.ui.geometry.Offset(0f, y),
                                androidx.compose.ui.geometry.Offset(size.width, y),
                                if (rowIdx % 3 == 0) 1.dp.toPx() else 0.65.dp.toPx()
                            )
                            y += step
                            rowIdx++
                        }
                        val scanY = size.height * (0.5f + 0.42f * kotlin.math.sin(angle))
                        drawLine(
                            palette.accent.copy(alpha = 0.24f),
                            androidx.compose.ui.geometry.Offset(0f, scanY),
                            androidx.compose.ui.geometry.Offset(size.width, scanY),
                            1.5.dp.toPx()
                        )
                    }
                    BackgroundSurface.DOT_MATRIX -> {
                        val step = 26.dp.toPx()
                        val baseR = 1.4.dp.toPx()
                        var x = step * 0.5f
                        var ix = 0
                        while (x < size.width) {
                            var y = step * 0.5f
                            var iy = 0
                            while (y < size.height) {
                                val wave = kotlin.math.sin((ix * 0.45f) + (iy * 0.35f) + angle)
                                val isAccent = wave > 0.65f
                                val r = baseR * (0.85f + 0.45f * wave)
                                drawCircle(
                                    if (isAccent) palette.accent.copy(alpha = 0.28f) else lineColor.copy(alpha = 0.14f + 0.10f * wave),
                                    r,
                                    androidx.compose.ui.geometry.Offset(x, y)
                                )
                                y += step
                                iy++
                            }
                            x += step
                            ix++
                        }
                    }
                    BackgroundSurface.RADIAL_RINGS -> {
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val step = 52.dp.toPx()
                        var r = step
                        var ringIdx = 0
                        while (r < size.maxDimension * 0.85f) {
                            val dir = if (ringIdx % 2 == 0) 1f else -1f
                            val arcStart = (ambientPhase * 360f * dir) + (ringIdx * 37f)
                            drawCircle(
                                lineColor.copy(alpha = 0.12f),
                                r,
                                androidx.compose.ui.geometry.Offset(cx, cy),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(0.75.dp.toPx())
                            )
                            drawArc(
                                color = palette.accent.copy(alpha = 0.22f),
                                startAngle = arcStart,
                                sweepAngle = 68f,
                                useCenter = false,
                                topLeft = androidx.compose.ui.geometry.Offset(cx - r, cy - r),
                                size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(1.3.dp.toPx())
                            )
                            r += step
                            ringIdx++
                        }
                    }
                    BackgroundSurface.DIAGONAL_LINES -> {
                        val step = 28.dp.toPx()
                        val total = size.width + size.height
                        var d = -size.height
                        while (d < total) {
                            val norm = (d + size.height) / total
                            val glow = 0.5f + 0.5f * kotlin.math.cos((norm * twoPi * 2f) - angle)
                            drawLine(
                                androidx.compose.ui.graphics.lerp(lineColor, palette.accent.copy(alpha = 0.26f), glow),
                                androidx.compose.ui.geometry.Offset(d, 0f),
                                androidx.compose.ui.geometry.Offset(d - size.height, size.height),
                                (0.7f + 0.6f * glow).dp.toPx()
                            )
                            d += step
                        }
                    }
                    else -> {}
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
        // Top Telemetry / Minimal / Editorial Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            when (state.prefs.headerStyle) {
                HeaderStyle.MINIMAL -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = timeText, style = headerStyle, color = palette.active)
                        Text(
                            text = if (state.prefs.showBattery) "$batteryPct% · CAL·${state.dialItems.size.toString().padStart(2, '0')}" else "CAL·${state.dialItems.size.toString().padStart(2, '0')}",
                            style = headerStyle,
                            color = palette.accent,
                            modifier = Modifier.clickable { onIntent(MainIntent.OpenSurface(AppSurface.THEME_STUDIO)) }
                        )
                    }
                }

                HeaderStyle.EDITORIAL -> {
                    Text(
                        text = timeText,
                        style = headerStyle.copy(fontSize = 32.sp),
                        color = palette.active
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (state.prefs.showBattery) "$dateText · BAT $batteryPct%" else dateText,
                            style = headerStyle,
                            color = palette.resting
                        )
                        Text(
                            text = "CAL·${state.dialItems.size.toString().padStart(2, '0')}",
                            style = headerStyle,
                            color = palette.accent,
                            modifier = Modifier.clickable { onIntent(MainIntent.OpenSurface(AppSurface.THEME_STUDIO)) }
                        )
                    }
                }

                HeaderStyle.CENTERED -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = timeText,
                            style = headerStyle.copy(fontSize = 28.sp),
                            color = palette.active
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (state.prefs.showBattery) "$dateText · BAT $batteryPct% · CAL·${state.dialItems.size.toString().padStart(2, '0')}" else "$dateText · CAL·${state.dialItems.size.toString().padStart(2, '0')}",
                            style = headerStyle,
                            color = palette.resting,
                            modifier = Modifier.clickable { onIntent(MainIntent.OpenSurface(AppSurface.THEME_STUDIO)) }
                        )
                    }
                }

                HeaderStyle.RIGHT_ALIGNED -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(text = timeText, style = headerStyle.copy(fontSize = 22.sp), color = palette.active)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (state.prefs.showBattery) "$dateText · $batteryPct% · CAL·${state.dialItems.size.toString().padStart(2, '0')}" else "$dateText · CAL·${state.dialItems.size.toString().padStart(2, '0')}",
                            style = headerStyle,
                            color = palette.accent,
                            modifier = Modifier.clickable { onIntent(MainIntent.OpenSurface(AppSurface.THEME_STUDIO)) }
                        )
                    }
                }

                HeaderStyle.COMPACT_PILL -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.resting.copy(alpha = 0.45f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = timeText, style = headerStyle, color = palette.active)
                        Text(
                            text = if (state.prefs.showBattery) "$dateText · $batteryPct%" else dateText,
                            style = headerStyle,
                            color = palette.resting
                        )
                        Text(
                            text = "CAL·${state.dialItems.size.toString().padStart(2, '0')}",
                            style = headerStyle,
                            color = palette.accent,
                            modifier = Modifier.clickable { onIntent(MainIntent.OpenSurface(AppSurface.THEME_STUDIO)) }
                        )
                    }
                }

                HeaderStyle.TELEMETRY -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = timeText, style = headerStyle, color = palette.active)
                        if (state.prefs.showBattery) {
                            Text(text = "BAT $batteryPct%", style = headerStyle, color = palette.resting)
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = dateText, style = headerStyle, color = palette.resting)
                        Text(
                            text = "CAL·${state.dialItems.size.toString().padStart(2, '0')}",
                            style = headerStyle,
                            color = palette.accent,
                            modifier = Modifier.clickable { onIntent(MainIntent.OpenSurface(AppSurface.THEME_STUDIO)) }
                        )
                    }
                }
            }
            if (chrome != ChromeDensity.AIR) {
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(palette.resting.copy(alpha = 0.35f))
                )
            }
        }

        // Main Center Canvas: Either Dial Mode Morph (A-Z + Search) or Active Pluggable Renderer
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (state.isAllAppsMode) {
                AllAppsMorphView(
                    state = state,
                    fontManager = fontManager,
                    onIntent = onIntent
                )
            } else {
                when (state.prefs.activeLayout) {
                    DialLayout.PRECISION_BEZEL -> PrecisionBezelRenderer(
                        state = state,
                        fontManager = fontManager,
                        onActiveIndexChanged = { onIntent(MainIntent.SetActiveDialIndex(it)) },
                        onLaunchApp = { onIntent(MainIntent.LaunchApp(it)) },
                        onToggleFolder = { onIntent(MainIntent.ToggleFolder(it)) },
                        onCollapseFolder = { onIntent(MainIntent.CollapseFolder) },
                        onLongPressApp = { onIntent(MainIntent.OpenAppActionSheet(it)) }
                    )

                    DialLayout.DUAL_RING_CHRONOMETER -> DualRingChronometerRenderer(
                        state = state,
                        fontManager = fontManager,
                        onActiveIndexChanged = { onIntent(MainIntent.SetActiveDialIndex(it)) },
                        onLaunchApp = { onIntent(MainIntent.LaunchApp(it)) },
                        onToggleFolder = { onIntent(MainIntent.ToggleFolder(it)) },
                        onLongPressApp = { onIntent(MainIntent.OpenAppActionSheet(it)) }
                    )

                    DialLayout.ROTARY_ROLODEX -> RotaryRolodexRenderer(
                        state = state,
                        fontManager = fontManager,
                        onActiveIndexChanged = { onIntent(MainIntent.SetActiveDialIndex(it)) },
                        onLaunchApp = { onIntent(MainIntent.LaunchApp(it)) },
                        onToggleFolder = { onIntent(MainIntent.ToggleFolder(it)) },
                        onLongPressApp = { onIntent(MainIntent.OpenAppActionSheet(it)) }
                    )
                }
            }
        }

        // Clear, easily accessible bottom action dock (App Drawer, Organize, Settings)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { _, dragAmount ->
                            if (dragAmount < -18f && !state.isAllAppsMode) onIntent(MainIntent.ToggleAllAppsMode)
                        }
                    }
                    .clickable { onIntent(MainIntent.ToggleAllAppsMode) },
                contentAlignment = Alignment.Center
            ) {
                when (state.prefs.dockStyle) {
                    com.calibre.launcher.data.prefs.DockStyle.PILL_BAR -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .border(1.dp, palette.accent.copy(alpha = 0.7f))
                                .background(
                                    if (state.isAllAppsMode) palette.accent.copy(alpha = 0.18f) else androidx.compose.ui.graphics.Color.Transparent
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(44.dp)
                                    .height(2.5.dp)
                                    .background(palette.accent.copy(alpha = 0.90f))
                            )
                        }
                    }
                    com.calibre.launcher.data.prefs.DockStyle.HAIRLINE -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(2.dp)
                                .background(palette.accent.copy(alpha = 0.85f))
                        )
                    }
                    com.calibre.launcher.data.prefs.DockStyle.BRACKET_BAR -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("[", color = palette.resting.copy(alpha = 0.6f), fontSize = 13.sp)
                            Box(
                                modifier = Modifier
                                    .width(44.dp)
                                    .height(2.5.dp)
                                    .background(palette.accent.copy(alpha = 0.90f))
                            )
                            Text("]", color = palette.resting.copy(alpha = 0.6f), fontSize = 13.sp)
                        }
                    }
                    com.calibre.launcher.data.prefs.DockStyle.FLOATING_DOT -> {
                        Box(
                            modifier = Modifier
                                .width(8.dp)
                                .height(8.dp)
                                .background(palette.accent, androidx.compose.foundation.shape.CircleShape)
                        )
                    }
                }
            }
        }

        // Safe Bottom Strip above navigationBarsPadding(): Secret Sticky Handedness Flip
        StickyHandednessFlipStrip(
            state = state,
            onFlipTriggered = { onIntent(MainIntent.FlipHandednessSticky) }
        )
    }

    val pendingApp = state.pendingLaunchApp
    if (pendingApp != null) {
        var swipeOffset by remember(pendingApp.componentKey) { mutableFloatStateOf(0f) }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bg.copy(alpha = 0.84f))
                .pointerInput(pendingApp.componentKey) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                swipeOffset > 90f -> onIntent(MainIntent.ConfirmPendingLaunch)
                                swipeOffset < -90f -> onIntent(MainIntent.DismissPendingLaunch)
                                else -> swipeOffset = 0f
                            }
                        },
                        onDragCancel = { swipeOffset = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            swipeOffset = (swipeOffset + dragAmount).coerceIn(-180f, 180f)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
                    .border(1.5.dp, palette.accent)
                    .background(palette.bg)
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "LAUNCH ${pendingApp.displayName.uppercase()}?",
                    style = headerStyle.copy(fontSize = 14.sp),
                    color = palette.active
                )
                Text(
                    text = "← SWIPE LEFT TO DENY   ·   SWIPE RIGHT TO OPEN →",
                    color = palette.resting,
                    fontSize = 10.sp
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(palette.resting.copy(alpha = 0.2f))
                ) {
                    val progress = (swipeOffset / 90f).coerceIn(-1f, 1f)
                    if (progress != 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(kotlin.math.abs(progress))
                                .height(4.dp)
                                .align(if (progress > 0f) Alignment.CenterEnd else Alignment.CenterStart)
                                .background(if (progress > 0f) palette.accent else palette.resting)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "DENY",
                        color = palette.resting,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .border(1.dp, palette.resting.copy(alpha = 0.5f))
                            .clickable { onIntent(MainIntent.DismissPendingLaunch) }
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                    Text(
                        text = "OPEN",
                        color = palette.accent,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .border(1.dp, palette.accent)
                            .clickable { onIntent(MainIntent.ConfirmPendingLaunch) }
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AllAppsMorphView(
    state: MainUiState,
    fontManager: FontManager,
    onIntent: (MainIntent) -> Unit
) {
    val palette = state.palette
    val rowStyle = TypographyResolver.resolveStyle(
        slot = state.prefs.folderRowSlot,
        fontManager = fontManager,
        importedFonts = state.importedFonts
    )
    val pinnedKeys = remember(state.dialItems) {
        state.dialItems
            .filterIsInstance<com.calibre.launcher.presentation.DialItem.SoloApp>()
            .map { it.app.componentKey }
            .toSet()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "ALL APPS (${state.searchResults.size})",
                color = palette.resting,
                fontSize = 10.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ORGANIZE",
                    color = palette.active,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .border(0.75.dp, palette.resting.copy(alpha = 0.5f))
                        .clickable { onIntent(MainIntent.OpenSurface(AppSurface.ORGANIZER)) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
                Text(
                    text = "SETTINGS",
                    color = palette.accent,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .border(0.75.dp, palette.accent.copy(alpha = 0.65f))
                        .clickable { onIntent(MainIntent.OpenSurface(AppSurface.THEME_STUDIO)) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(state.searchResults, key = { _, app -> app.componentKey }) { idx, app ->
                val label = TypographyResolver.formatText(
                    raw = if (app.isWorkProfile) "${app.displayName} [W]" else app.displayName,
                    slotCase = state.prefs.folderRowSlot.textCase,
                    overrideCase = app.overrideCase
                )
                val isPinned = app.componentKey in pinnedKeys
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { onIntent(MainIntent.LaunchApp(app)) },
                            onLongClick = { onIntent(MainIntent.OpenAppActionSheet(app)) }
                        )
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = (idx + 1).toString().padStart(2, '0'),
                        color = palette.resting,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = label,
                        style = rowStyle,
                        color = palette.active,
                        modifier = Modifier.weight(1f)
                    )
                    val unread = state.unreadCounts[app.packageName] ?: 0
                    if (unread > 0) {
                        Text("[$unread]", color = palette.accent2, fontSize = 11.sp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = if (isPinned) "PINNED" else "+ PIN",
                        color = if (isPinned) palette.accent else palette.resting,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .border(0.75.dp, if (isPinned) palette.accent else palette.resting.copy(alpha = 0.4f))
                            .clickable { onIntent(MainIntent.TogglePinSoloApp(app)) }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Docked instant local search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
                .border(1.dp, palette.accent.copy(alpha = 0.7f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("> ", color = palette.accent, fontSize = 14.sp)
            Box(Modifier.weight(1f)) {
                if (state.searchQuery.isEmpty()) {
                    Text(
                        text = "SEARCH APPS OR ALIASES...",
                        color = palette.resting,
                        fontSize = 13.sp
                    )
                }
                val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
                LaunchedEffect(Unit) {
                    focusRequester.requestFocus()
                }
                BasicTextField(
                    value = state.searchQuery,
                    onValueChange = { onIntent(MainIntent.UpdateSearchQuery(it)) },
                    singleLine = true,
                    textStyle = rowStyle.copy(color = palette.active),
                    cursorBrush = SolidColor(palette.accent),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        imeAction = androidx.compose.ui.text.input.ImeAction.Search
                    ),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                        onSearch = {
                            state.searchResults.firstOrNull()?.let { onIntent(MainIntent.LaunchApp(it)) }
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
            }
            if (state.searchQuery.isNotEmpty()) {
                Text(
                    text = "CLR",
                    color = palette.accent,
                    fontSize = 11.sp,
                    modifier = Modifier.clickable { onIntent(MainIntent.UpdateSearchQuery("")) }
                )
            }
        }
    }
}

@Composable
private fun StickyHandednessFlipStrip(
    state: MainUiState,
    onFlipTriggered: () -> Unit
) {
    val palette = state.palette
    val currentHandedness = androidx.compose.runtime.rememberUpdatedState(state.prefs.handedness)
    val currentOnFlip = androidx.compose.runtime.rememberUpdatedState(onFlipTriggered)
    var dragAccumX by remember { mutableFloatStateOf(0f) }
    var holdStartMs by remember { mutableLongStateOf(0L) }
    var chargeProgress by remember { mutableFloatStateOf(0f) }
    var flippedThisGesture by remember { mutableStateOf(false) }

    LaunchedEffect(holdStartMs, flippedThisGesture) {
        if (holdStartMs > 0L && !flippedThisGesture) {
            while (holdStartMs > 0L && !flippedThisGesture) {
                val elapsed = SystemClock.elapsedRealtime() - holdStartMs
                chargeProgress = GestureArbitrator.flipChargeProgress(elapsed)
                if (chargeProgress >= 1f) {
                    flippedThisGesture = true
                    currentOnFlip.value()
                    break
                }
                delay(16L)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragAccumX = 0f
                        holdStartMs = 0L
                        chargeProgress = 0f
                        flippedThisGesture = false
                    },
                    onDragEnd = {
                        holdStartMs = 0L
                        chargeProgress = 0f
                    },
                    onDragCancel = {
                        holdStartMs = 0L
                        chargeProgress = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumX += dragAmount
                        if (GestureArbitrator.isFlipDirection(currentHandedness.value, dragAccumX)) {
                            if (holdStartMs == 0L) {
                                holdStartMs = SystemClock.elapsedRealtime()
                            }
                        } else {
                            holdStartMs = 0L
                            chargeProgress = 0f
                        }
                    }
                )
            }
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        if (chargeProgress > 0f) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val ticks = 8
                val filled = (chargeProgress * ticks).toInt()
                repeat(ticks) { i ->
                    Text(
                        text = if (i < filled) "●" else "○",
                        color = if (i < filled) palette.accent else palette.resting,
                        fontSize = 9.sp
                    )
                }
            }
        } else if (state.prefs.chromeDensity != ChromeDensity.AIR && state.dialItems.isNotEmpty() && !state.isAllAppsMode) {
            val total = state.dialItems.size.coerceAtMost(9)
            val activePos = if (state.dialItems.size <= 9) {
                state.activeDialIndex
            } else {
                ((state.activeDialIndex.toFloat() / state.dialItems.size) * total).toInt().coerceIn(0, total - 1)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(total) { i ->
                    Text(
                        text = if (i == activePos) "●" else "○",
                        color = if (i == activePos) palette.accent else palette.resting.copy(alpha = 0.55f),
                        fontSize = 8.sp
                    )
                }
                if (state.prefs.chromeDensity == ChromeDensity.INSTRUMENT) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = state.prefs.handedness.name,
                        color = palette.resting.copy(alpha = 0.55f),
                        fontSize = 9.sp
                    )
                }
            }
        }
    }
}
