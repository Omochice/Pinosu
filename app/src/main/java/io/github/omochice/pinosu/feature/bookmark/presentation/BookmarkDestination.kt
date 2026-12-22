package io.github.omochice.pinosu.feature.bookmark.presentation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import io.github.omochice.pinosu.core.navigation.Bookmark
import io.github.omochice.pinosu.core.navigation.BookmarkDetail
import io.github.omochice.pinosu.core.navigation.Login
import io.github.omochice.pinosu.core.navigation.PostBookmark
import io.github.omochice.pinosu.core.navigation.defaultEnterTransition
import io.github.omochice.pinosu.core.navigation.defaultExitTransition
import io.github.omochice.pinosu.core.navigation.defaultPopEnterTransition
import io.github.omochice.pinosu.core.navigation.defaultPopExitTransition
import io.github.omochice.pinosu.core.nip.nipb0.NipB0
import io.github.omochice.pinosu.feature.bookmark.domain.model.BookmarkItem
import io.github.omochice.pinosu.feature.bookmark.presentation.ui.BookmarkScreen
import io.github.omochice.pinosu.feature.bookmark.presentation.viewmodel.BookmarkViewModel

/**
 * Add the bookmark list destination
 *
 * The login state is passed as functions because the navigation graph outlives a single
 * composition, so a plain value would go stale.
 *
 * @param navController Controller used to open the screens reached from the list and to return to
 *   login
 * @param userPubkey Public key of the logged-in user, or null once the user logs out
 * @param isReadOnly Whether the user logged in read-only, which hides every action that publishes
 * @param onOpenDrawer Callback when the hamburger menu is clicked to open the drawer
 */
fun NavGraphBuilder.bookmarkDestination(
    navController: NavController,
    userPubkey: () -> String?,
    isReadOnly: () -> Boolean,
    onOpenDrawer: () -> Unit,
) {
  composable<Bookmark>(
      enterTransition = { defaultEnterTransition },
      exitTransition = { defaultExitTransition },
      popEnterTransition = { defaultPopEnterTransition },
      popExitTransition = { defaultPopExitTransition },
  ) {
    val bookmarkViewModel: BookmarkViewModel = hiltViewModel()
    val bookmarkUiState by bookmarkViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(userPubkey()) {
      if (userPubkey() == null) {
        navController.navigate(Login) { popUpTo<Bookmark> { inclusive = true } }
      }
    }

    BookmarkScreen(
        uiState = bookmarkUiState,
        onRefresh = { mode -> bookmarkViewModel.loadTab(mode, forceReload = true) },
        onLoad = { mode -> bookmarkViewModel.loadTab(mode) },
        onOpenDrawer = onOpenDrawer,
        onTabSelected = { tab -> bookmarkViewModel.selectTab(tab) },
        onAddBookmark = { navController.navigate(PostBookmark()) },
        onBookmarkDetailNavigate = { bookmark ->
          navigateToBookmarkDetail(navController, bookmark)
        },
        onLoadMore = { mode -> bookmarkViewModel.loadMore(mode) },
        isReadOnly = isReadOnly(),
    )
  }
}

/**
 * Navigate to bookmark detail screen if the bookmark has valid event data
 *
 * @param navController Navigation controller for navigation
 * @param bookmark Bookmark item to navigate to
 */
private fun navigateToBookmarkDetail(navController: NavController, bookmark: BookmarkItem) {
  val event = bookmark.event ?: return
  val identifier =
      event.tags.firstOrNull { it.isNotEmpty() && it[0] == NipB0.Tag.IDENTIFIER }?.getOrNull(1)
          ?: return
  val eventId = bookmark.eventId ?: return
  val categories = event.tags.filter { it.size >= 2 && it[0] == NipB0.Tag.CATEGORY }.map { it[1] }
  navController.navigate(
      BookmarkDetail(
          eventId = eventId,
          authorPubkey = event.author,
          identifier = identifier,
          title = bookmark.title,
          content = event.content,
          createdAt = event.createdAt,
          urls = bookmark.urls,
          imageUrl = bookmark.imageUrl,
          categories = categories,
      )
  )
}
