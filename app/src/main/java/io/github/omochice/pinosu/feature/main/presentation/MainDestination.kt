package io.github.omochice.pinosu.feature.main.presentation

import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import io.github.omochice.pinosu.core.navigation.Login
import io.github.omochice.pinosu.core.navigation.Main
import io.github.omochice.pinosu.core.navigation.defaultEnterTransition
import io.github.omochice.pinosu.core.navigation.defaultExitTransition
import io.github.omochice.pinosu.core.navigation.defaultPopEnterTransition
import io.github.omochice.pinosu.core.navigation.defaultPopExitTransition
import io.github.omochice.pinosu.feature.auth.presentation.viewmodel.MainUiState
import io.github.omochice.pinosu.feature.main.presentation.ui.MainScreen

/**
 * Add the main destination
 *
 * The state is passed as a function because the navigation graph outlives a single composition, so
 * a plain value would go stale.
 *
 * @param navController Controller used to return to login once the user logs out
 * @param uiState Current state of the logged-in user
 * @param onLogout Callback when the logout button is clicked
 * @param onOpenDrawer Callback when the hamburger menu is clicked to open the drawer
 */
fun NavGraphBuilder.mainDestination(
    navController: NavController,
    uiState: () -> MainUiState,
    onLogout: () -> Unit,
    onOpenDrawer: () -> Unit,
) {
  composable<Main>(
      enterTransition = { defaultEnterTransition },
      exitTransition = { defaultExitTransition },
      popEnterTransition = { defaultPopEnterTransition },
      popExitTransition = { defaultPopExitTransition },
  ) {
    LaunchedEffect(uiState().userPubkey) {
      uiState().userPubkey ?: navController.navigate(Login) { popUpTo<Main> { inclusive = true } }
    }

    MainScreen(
        uiState = uiState(),
        onLogout = onLogout,
        onOpenDrawer = onOpenDrawer,
        onNavigateToLogin = {},
    )
  }
}
