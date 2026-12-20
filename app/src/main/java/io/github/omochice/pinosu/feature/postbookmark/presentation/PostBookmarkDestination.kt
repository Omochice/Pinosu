package io.github.omochice.pinosu.feature.postbookmark.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import io.github.omochice.pinosu.core.navigation.Login
import io.github.omochice.pinosu.core.navigation.PostBookmark
import io.github.omochice.pinosu.core.navigation.defaultEnterTransition
import io.github.omochice.pinosu.core.navigation.defaultExitTransition
import io.github.omochice.pinosu.core.navigation.defaultPopEnterTransition
import io.github.omochice.pinosu.core.navigation.defaultPopExitTransition
import io.github.omochice.pinosu.feature.postbookmark.presentation.ui.PostBookmarkCallbacks
import io.github.omochice.pinosu.feature.postbookmark.presentation.ui.PostBookmarkScreen
import io.github.omochice.pinosu.feature.postbookmark.presentation.viewmodel.PostBookmarkViewModel

/**
 * Add the destination that posts a new bookmark or edits an existing one
 *
 * The login state is passed as a function because the navigation graph outlives a single
 * composition, so a plain value would go stale.
 *
 * @param navController Controller used to leave the screen and to return to login
 * @param userPubkey Public key of the logged-in user, or null once the user logs out
 */
fun NavGraphBuilder.postBookmarkDestination(
    navController: NavController,
    userPubkey: () -> String?,
) {
  composable<PostBookmark>(
      enterTransition = { defaultEnterTransition },
      exitTransition = { defaultExitTransition },
      popEnterTransition = { defaultPopEnterTransition },
      popExitTransition = { defaultPopExitTransition },
  ) { backStackEntry ->
    PostBookmarkDestination(
        navController = navController,
        route = backStackEntry.toRoute<PostBookmark>(),
        userPubkey = userPubkey,
    )
  }
}

@Composable
private fun PostBookmarkDestination(
    navController: NavController,
    route: PostBookmark,
    userPubkey: () -> String?,
) {
  val postBookmarkViewModel: PostBookmarkViewModel = hiltViewModel()
  val postBookmarkUiState by postBookmarkViewModel.uiState.collectAsStateWithLifecycle()

  val signEventLauncher =
      rememberLauncherForActivityResult(
          contract = ActivityResultContracts.StartActivityForResult()
      ) { result ->
        postBookmarkViewModel.processSignedEvent(result.resultCode, result.data)
      }

  LaunchedEffect(userPubkey()) {
    if (userPubkey() == null) {
      navController.navigate(Login) { popUpTo<PostBookmark> { inclusive = true } }
    }
  }

  LaunchedEffect(postBookmarkUiState.postSuccess) {
    if (postBookmarkUiState.postSuccess) {
      navController.navigateUp()
    }
  }

  LaunchedEffect(route) {
    if (route.editUrl != null) {
      postBookmarkViewModel.initializeForEdit(
          url = route.editUrl,
          title = route.editTitle.orEmpty(),
          categories = route.editCategories.orEmpty(),
          comment = route.editComment.orEmpty(),
      )
    } else {
      postBookmarkViewModel.initializeForNew(
          url = route.sharedUrl,
          title = route.sharedTitle,
          comment = route.sharedComment,
      )
    }
  }

  val callbacks =
      remember(postBookmarkViewModel, signEventLauncher, navController) {
        PostBookmarkCallbacks(
            onUrlChange = { postBookmarkViewModel.updateUrl(it) },
            onTitleChange = { postBookmarkViewModel.updateTitle(it) },
            onCategoriesChange = { postBookmarkViewModel.updateCategories(it) },
            onCommentChange = { postBookmarkViewModel.updateComment(it) },
            onPostClick = {
              postBookmarkViewModel.prepareSignEventIntent { intent ->
                intent?.let { signEventLauncher.launch(it) }
              }
            },
            onNavigateBack = { navController.navigateUp() },
            onDismissError = { postBookmarkViewModel.dismissError() },
        )
      }

  PostBookmarkScreen(uiState = postBookmarkUiState, callbacks = callbacks)
}
