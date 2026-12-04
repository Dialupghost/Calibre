package com.calibre.launcher.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.calibre.launcher.CalibreApplication
import com.calibre.launcher.platform.role.HomeRoleHelper
import com.calibre.launcher.presentation.home.HomeScreen
import com.calibre.launcher.presentation.onboarding.OnboardingScreen
import com.calibre.launcher.presentation.organizer.DialOrganizerScreen
import com.calibre.launcher.presentation.sheet.LongPressActionSheet
import com.calibre.launcher.presentation.studio.ThemeStudioScreen

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as CalibreApplication).container
        val viewModel = container.mainViewModel

        setContent {
            val state by viewModel.uiState.collectAsState()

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

            BackHandler(enabled = state.surface != AppSurface.HOME || state.expandedFolderId != null || state.isAllAppsMode) {
                when {
                    state.surface != AppSurface.HOME && state.surface != AppSurface.ONBOARDING -> {
                        viewModel.onIntent(MainIntent.OpenSurface(AppSurface.HOME))
                    }
                    state.isAllAppsMode -> viewModel.onIntent(MainIntent.ToggleAllAppsMode)
                    state.expandedFolderId != null -> viewModel.onIntent(MainIntent.CollapseFolder)
                }
            }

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
                            fontPickerLauncher.launch(arrayOf("font/ttf", "font/otf", "application/octet-stream", "*/*"))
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
            }
        }
    }
}
