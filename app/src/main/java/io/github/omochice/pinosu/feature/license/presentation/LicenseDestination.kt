package io.github.omochice.pinosu.feature.license.presentation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import io.github.omochice.pinosu.core.navigation.License
import io.github.omochice.pinosu.feature.license.presentation.ui.LicenseScreen

/**
 * Add the open source license destination
 *
 * @param navController Controller used to leave the screen
 */
fun NavGraphBuilder.licenseDestination(navController: NavController) {
  composable<License>(
      enterTransition = { EnterTransition.None },
      exitTransition = { ExitTransition.None },
      popEnterTransition = { EnterTransition.None },
      popExitTransition = { ExitTransition.None },
  ) {
    LicenseScreen(onNavigateUp = { navController.navigateUp() })
  }
}
