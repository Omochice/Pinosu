package io.github.omochice.pinosu.feature.appinfo.presentation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import io.github.omochice.pinosu.BuildConfig
import io.github.omochice.pinosu.core.navigation.AppInfo
import io.github.omochice.pinosu.feature.appinfo.presentation.model.AppInfoUiState
import io.github.omochice.pinosu.feature.appinfo.presentation.ui.AppInfoScreen

/**
 * Add the application information destination
 *
 * @param navController Controller used to leave the screen
 */
fun NavGraphBuilder.appInfoDestination(navController: NavController) {
  composable<AppInfo>(
      enterTransition = { EnterTransition.None },
      exitTransition = { ExitTransition.None },
      popEnterTransition = { EnterTransition.None },
      popExitTransition = { ExitTransition.None },
  ) {
    AppInfoScreen(
        uiState =
            AppInfoUiState(
                versionName = BuildConfig.VERSION_NAME,
                commitHash = BuildConfig.COMMIT_HASH,
            ),
        onNavigateUp = { navController.navigateUp() },
    )
  }
}
