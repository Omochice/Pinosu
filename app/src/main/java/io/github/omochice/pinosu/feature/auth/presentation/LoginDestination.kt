package io.github.omochice.pinosu.feature.auth.presentation

import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import io.github.omochice.pinosu.core.navigation.Login
import io.github.omochice.pinosu.core.navigation.defaultEnterTransition
import io.github.omochice.pinosu.core.navigation.defaultExitTransition
import io.github.omochice.pinosu.core.navigation.defaultPopEnterTransition
import io.github.omochice.pinosu.core.navigation.defaultPopExitTransition
import io.github.omochice.pinosu.core.nip.nip55.Nip55SignerClient
import io.github.omochice.pinosu.feature.auth.presentation.ui.LoginScreen
import io.github.omochice.pinosu.feature.auth.presentation.viewmodel.LoginUiState
import io.github.omochice.pinosu.feature.auth.presentation.viewmodel.LoginViewModel

/**
 * Add the login destination
 *
 * The login state is passed as a function because the navigation graph outlives a single
 * composition, so a plain value would go stale.
 *
 * @param viewModel ViewModel managing login state
 * @param uiState Current state of the login screen
 * @param nip55SignerClient Client that builds the request for the public key from the NIP-55 signer
 * @param nip55Launcher Launcher that opens the NIP-55 signer with that request
 */
fun NavGraphBuilder.loginDestination(
    viewModel: LoginViewModel,
    uiState: () -> LoginUiState,
    nip55SignerClient: Nip55SignerClient,
    nip55Launcher: ActivityResultLauncher<Intent>,
) {
  composable<Login>(
      enterTransition = { defaultEnterTransition },
      exitTransition = { defaultExitTransition },
      popEnterTransition = { defaultPopEnterTransition },
      popExitTransition = { defaultPopExitTransition },
  ) {
    LoginScreen(
        uiState = uiState(),
        onLoginButtonClick = {
          viewModel.onLoginButtonClicked()
          if (nip55SignerClient.checkNip55SignerInstalled()) {
            val intent = nip55SignerClient.createPublicKeyIntent()
            nip55Launcher.launch(intent)
          }
        },
        onDismissDialog = { viewModel.dismissError() },
        onInstallNip55Signer = {
          // TODO: Implement Play Store link
        },
        onRetry = {
          viewModel.onRetryLogin()
          if (nip55SignerClient.checkNip55SignerInstalled()) {
            val intent = nip55SignerClient.createPublicKeyIntent()
            nip55Launcher.launch(intent)
          }
        },
        onLoginSuccess = {
          // Navigation is handled by LaunchedEffect(mainUiState.userPubkey)
          // to avoid conflicting with share-intent navigation to PostBookmark.
          viewModel.dismissError()
        },
        onReadOnlyLoginSubmit = { npub -> viewModel.onReadOnlyLoginSubmit(npub) },
    )
  }
}
