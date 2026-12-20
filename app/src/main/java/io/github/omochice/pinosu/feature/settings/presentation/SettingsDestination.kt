package io.github.omochice.pinosu.feature.settings.presentation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import io.github.omochice.pinosu.core.navigation.Settings
import io.github.omochice.pinosu.feature.settings.presentation.ui.SettingsScreen
import io.github.omochice.pinosu.feature.settings.presentation.viewmodel.SettingsViewModel

/**
 * Add the settings destination
 *
 * @param navController Controller used to leave the screen
 */
fun NavGraphBuilder.settingsDestination(navController: NavController) {
  composable<Settings>(
      enterTransition = { EnterTransition.None },
      exitTransition = { ExitTransition.None },
      popEnterTransition = { EnterTransition.None },
      popExitTransition = { ExitTransition.None },
  ) {
    val settingsViewModel: SettingsViewModel = hiltViewModel()
    val settingsUiState by settingsViewModel.uiState.collectAsStateWithLifecycle()

    SettingsScreen(
        uiState = settingsUiState,
        onNavigateUp = { navController.navigateUp() },
        onDisplayModeChange = { mode -> settingsViewModel.setDisplayMode(mode) },
        onThemeModeChange = { mode -> settingsViewModel.setThemeMode(mode) },
        onLanguageModeChange = { mode -> settingsViewModel.setLanguageMode(mode) },
        onAddBootstrapRelay = { url -> settingsViewModel.addBootstrapRelay(url) },
        onRemoveBootstrapRelay = { url -> settingsViewModel.removeBootstrapRelay(url) },
        onResetBootstrapRelays = { settingsViewModel.resetBootstrapRelays() },
        onClientTagEnabledChange = { enabled -> settingsViewModel.setClientTagEnabled(enabled) },
        onStartupScreenChange = { screen -> settingsViewModel.setStartupScreen(screen) },
    )
  }
}
