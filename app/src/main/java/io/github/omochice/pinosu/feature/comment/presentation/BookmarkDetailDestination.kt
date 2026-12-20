package io.github.omochice.pinosu.feature.comment.presentation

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
import io.github.omochice.pinosu.core.model.Pubkey
import io.github.omochice.pinosu.core.navigation.BookmarkDetail
import io.github.omochice.pinosu.core.navigation.Login
import io.github.omochice.pinosu.core.navigation.PostBookmark
import io.github.omochice.pinosu.core.navigation.defaultEnterTransition
import io.github.omochice.pinosu.core.navigation.defaultExitTransition
import io.github.omochice.pinosu.core.navigation.defaultPopEnterTransition
import io.github.omochice.pinosu.core.navigation.defaultPopExitTransition
import io.github.omochice.pinosu.feature.comment.presentation.ui.BookmarkDetailScreen
import io.github.omochice.pinosu.feature.comment.presentation.ui.BookmarkInfo
import io.github.omochice.pinosu.feature.comment.presentation.viewmodel.BookmarkDetailViewModel

/**
 * Add the bookmark detail destination, which shows a bookmark with its comments
 *
 * The login state is passed as functions because the navigation graph outlives a single
 * composition, so a plain value would go stale.
 *
 * @param navController Controller used to leave the screen, to edit the bookmark, and to return to
 *   login
 * @param userPubkey Public key of the logged-in user, or null once the user logs out
 * @param isReadOnly Whether the user logged in read-only, which hides every action that publishes
 */
fun NavGraphBuilder.bookmarkDetailDestination(
    navController: NavController,
    userPubkey: () -> String?,
    isReadOnly: () -> Boolean,
) {
  composable<BookmarkDetail>(
      enterTransition = { defaultEnterTransition },
      exitTransition = { defaultExitTransition },
      popEnterTransition = { defaultPopEnterTransition },
      popExitTransition = { defaultPopExitTransition },
  ) { backStackEntry ->
    BookmarkDetailDestination(
        navController = navController,
        route = backStackEntry.toRoute<BookmarkDetail>(),
        userPubkey = userPubkey,
        isReadOnly = isReadOnly,
    )
  }
}

@Composable
private fun BookmarkDetailDestination(
    navController: NavController,
    route: BookmarkDetail,
    userPubkey: () -> String?,
    isReadOnly: () -> Boolean,
) {
  val detailViewModel: BookmarkDetailViewModel = hiltViewModel()
  val detailUiState by detailViewModel.uiState.collectAsStateWithLifecycle()

  val signCommentLauncher =
      rememberLauncherForActivityResult(
          contract = ActivityResultContracts.StartActivityForResult()
      ) { result ->
        detailViewModel.processSignedComment(result.resultCode, result.data)
      }

  LaunchedEffect(userPubkey()) {
    if (userPubkey() == null) {
      navController.navigate(Login) { popUpTo<BookmarkDetail> { inclusive = true } }
    }
  }

  val loadComments = {
    detailViewModel.loadComments(
        rootPubkey = route.authorPubkey,
        identifier = route.identifier,
        rootEventId = route.eventId,
        authorContent = route.content,
        authorCreatedAt = route.createdAt,
    )
  }

  LaunchedEffect(route) { loadComments() }

  LaunchedEffect(detailUiState.postSuccess) {
    if (detailUiState.postSuccess) {
      detailViewModel.resetPostSuccess()
      loadComments()
    }
  }

  BookmarkDetailScreen(
      uiState = detailUiState,
      bookmarkInfo = route.toBookmarkInfo(),
      onCommentInputChange = { detailViewModel.updateCommentInput(it) },
      onPostComment = {
        detailViewModel.prepareSignCommentIntent(
            rootPubkey = route.authorPubkey,
            identifier = route.identifier,
            rootEventId = route.eventId,
        ) { intent ->
          intent?.let { signCommentLauncher.launch(it) }
        }
      },
      onNavigateBack = { navController.navigateUp() },
      onDismissError = { detailViewModel.dismissError() },
      onOpenUrlFailed = { detailViewModel.onOpenUrlFailed() },
      isReadOnly = isReadOnly(),
      onEditBookmark =
          rememberEditBookmark(
              navController = navController,
              route = route,
              isReadOnly = isReadOnly(),
              userPubkey = userPubkey(),
          ),
  )
}

@Composable
private fun rememberEditBookmark(
    navController: NavController,
    route: BookmarkDetail,
    isReadOnly: Boolean,
    userPubkey: String?,
): (() -> Unit)? =
    remember(isReadOnly, userPubkey, route) {
      if (!isReadOnly && route.authorPubkey == userPubkey?.let { Pubkey.parse(it)?.hex }) {
        {
          navController.navigate(
              PostBookmark(
                  editUrl = route.identifier,
                  editTitle = route.title,
                  editCategories = route.categories,
                  editComment = route.content,
              )
          )
        }
      } else {
        null
      }
    }

private fun BookmarkDetail.toBookmarkInfo(): BookmarkInfo =
    BookmarkInfo(
        title = title,
        urls = urls,
        createdAt = createdAt,
        imageUrl = imageUrl,
        authorPubkey = authorPubkey,
    )
