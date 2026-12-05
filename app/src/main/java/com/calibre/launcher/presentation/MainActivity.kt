package com.calibre.launcher.presentation

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.calibre.launcher.CalibreApplication
import com.calibre.launcher.data.prefs.BackgroundSurface
import com.calibre.launcher.domain.color.ColorResolver
import com.calibre.launcher.platform.role.HomeRoleHelper
import com.calibre.launcher.presentation.home.HomeScreen
import com.calibre.launcher.presentation.onboarding.OnboardingScreen
import com.calibre.launcher.presentation.organizer.DialOrganizerScreen
import com.calibre.launcher.presentation.sheet.LongPressActionSheet
import com.calibre.launcher.presentation.studio.ThemeStudioScreen
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as CalibreApplication).container
        val viewModel = container.mainViewModel

        setContent {
            val state by viewModel.uiState.collectAsState()
            val palette = state.palette
            val view = LocalView.current
            val isLightCanvas = ColorResolver.relativeLuminance(state.activeTheme.bgHex) > 0.45

            // Sync system status/nav bar icon contrast + Android 12+ hardware wallpaper blur
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = isLightCanvas
                controller.isAppearanceLightNavigationBars = isLightCanvas

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val blurPx = if (state.prefs.backgroundSurface == BackgroundSurface.SYSTEM_WALLPAPER) {
                        (state.prefs.wallpaperBlurRadius * 2.5f).toInt().coerceIn(0, 80)
                    } else {
                        0
                    }
                    if (blurPx > 0) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    }
                    window.setBackgroundBlurRadius(blurPx)
                }
            }

            // Auto-dismiss status toast after 2.4 seconds
            LaunchedEffect(state.statusMessage) {
                if (state.statusMessage != null) {
                    delay(2400L)
                    viewModel.onIntent(MainIntent.ClearStatusMessage)
                }
            }

            val colorScheme = if (isLightCanvas) {
                lightColorScheme(
                    primary = palette.accent,
                    secondary = palette.accent2,
                    background = palette.bg,
                    surface = palette.bg,
                    onBackground = palette.active,
                    onSurface = palette.active,
                    onSurfaceVariant = palette.resting,
                    outline = palette.resting
                )
            } else {
                darkColorScheme(
                    primary = palette.accent,
                    secondary = palette.accent2,
                    background = palette.bg,
                    surface = palette.bg,
                    onBackground = palette.active,
                    onSurface = palette.active,
                    onSurfaceVariant = palette.resting,
                    outline = palette.resting
                )
            }

            val fontPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    viewModel.onIntent(MainIntent.ImportFontUri(uri))
                }
            }

            val homeRoleLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) { /* RoleManager result handled by Android system */ }

            BackHandler(
                enabled = state.surface != AppSurface.HOME ||
                    state.expandedFolderId != null ||
                    state.isAllAppsMode
            ) {
                when {
                    state.surface != AppSurface.HOME && state.surface != AppSurface.ONBOARDING -> {
                        viewModel.onIntent(MainIntent.OpenSurface(AppSurface.HOME))
                    }
                    state.isAllAppsMode -> viewModel.onIntent(MainIntent.ToggleAllAppsMode)
                    state.expandedFolderId != null -> viewModel.onIntent(MainIntent.CollapseFolder)
                }
            }

            MaterialTheme(colorScheme = colorScheme) {
                Box(modifier = Modifier.fillMaxSize()) {
                    when (state.surface) {
                        AppSurface.ONBOARDING -> OnboardingScreen(
                            state = state,
                            onIntent = viewModel::onIntent,
                            onRequestDefaultHomeRole = {
                                HomeRoleHelper.createRequestHomeRoleIntent(this@MainActivity)?.let {
                                    homeRoleLauncher.launch(it)
                                }
                            }
                        )

                        AppSurface.HOME -> HomeScreen(
                            state = state,
                            fontManager = viewModel.fontManager,
                            onIntent = viewModel::onIntent
                        )

                        AppSurface.THEME_STUDIO -> ThemeStudioScreen(
                            state = state,
                            fontManager = viewModel.fontManager,
                            onIntent = viewModel::onIntent,
                            onRequestImportFont = {
                                fontPickerLauncher.launch(
                                    arrayOf("font/ttf", "font/otf", "application/octet-stream", "*/*")
                                )
                            },
                            onRequestDefaultHomeRole = {
                                HomeRoleHelper.createRequestHomeRoleIntent(this@MainActivity)?.let {
                                    homeRoleLauncher.launch(it)
                                }
                            }
                        )

                        AppSurface.ORGANIZER -> DialOrganizerScreen(
                            state = state,
                            onIntent = viewModel::onIntent
                        )
                    }

                    state.actionSheetApp?.let { targetApp ->
                        LongPressActionSheet(
                            app = targetApp,
                            state = state,
                            onIntent = viewModel::onIntent
                        )
                    }

                    // Typographic Status Toast Banner
                    AnimatedVisibility(
                        visible = state.statusMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 58.dp, start = 24.dp, end = 24.dp)
                    ) {
                        state.statusMessage?.let { msg ->
                            Text(
                                text = msg.uppercase(),
                                color = palette.active,
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .background(palette.bg.copy(alpha = 0.95f))
                                    .border(1.dp, palette.accent)
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
