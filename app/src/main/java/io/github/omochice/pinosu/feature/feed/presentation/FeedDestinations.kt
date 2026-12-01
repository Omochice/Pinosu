package io.github.omochice.pinosu.feature.feed.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import io.github.omochice.pinosu.core.navigation.Feed
import io.github.omochice.pinosu.core.navigation.FeedItemReader
import io.github.omochice.pinosu.core.navigation.FeedSubscriptions
import io.github.omochice.pinosu.core.navigation.Login
import io.github.omochice.pinosu.core.navigation.PostBookmark
import io.github.omochice.pinosu.core.navigation.SingleFeedTimeline
import io.github.omochice.pinosu.core.navigation.defaultEnterTransition
import io.github.omochice.pinosu.core.navigation.defaultExitTransition
import io.github.omochice.pinosu.core.navigation.defaultPopEnterTransition
import io.github.omochice.pinosu.core.navigation.defaultPopExitTransition
import io.github.omochice.pinosu.feature.feed.presentation.ui.FeedItemReaderScreen
import io.github.omochice.pinosu.feature.feed.presentation.ui.FeedReadCallbacks
import io.github.omochice.pinosu.feature.feed.presentation.ui.FeedScreen
import io.github.omochice.pinosu.feature.feed.presentation.ui.FeedSubscriptionsCallbacks
import io.github.omochice.pinosu.feature.feed.presentation.ui.FeedSubscriptionsScreen
import io.github.omochice.pinosu.feature.feed.presentation.ui.SingleFeedTimelineScreen
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.ArticleImageViewModel
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedItemReaderViewModel
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedReadActions
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedSubscriptionsViewModel
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedViewModel
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.MarkFeedReadViewModel
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.SingleFeedTimelineViewModel

private const val KEY_TIMELINE_OUTDATED = "feed_timeline_outdated"

private const val KEY_READ_ITEMS_OUTDATED = "feed_read_items_outdated"

/**
 * Add the feed timeline destination and the subscribed feeds, single feed timeline, and item reader
 * destinations opened from it
 *
 * The login state is passed as functions because the navigation graph outlives a single
 * composition, so a plain value would go stale.
 *
 * @param navController Controller used to move between and leave the feed screens
 * @param isLoggedIn Whether a user is logged in; the screens return to login when this turns false
 * @param isReadOnly Whether the user logged in read-only, which hides every action that publishes
 * @param onOpenDrawer Callback when the hamburger menu is clicked to open the drawer
 */
fun NavGraphBuilder.feedDestinations(
    navController: NavController,
    isLoggedIn: () -> Boolean,
    isReadOnly: () -> Boolean,
    onOpenDrawer: () -> Unit,
) {
  composable<Feed>(
      enterTransition = { defaultEnterTransition },
      exitTransition = { defaultExitTransition },
      popEnterTransition = { defaultPopEnterTransition },
      popExitTransition = { defaultPopExitTransition },
  ) { backStackEntry ->
    FeedTimelineDestination(
        navController = navController,
        backStackEntry = backStackEntry,
        isLoggedIn = isLoggedIn(),
        isReadOnly = isReadOnly(),
        onOpenDrawer = onOpenDrawer,
    )
  }

  composable<FeedSubscriptions>(
      enterTransition = { defaultEnterTransition },
      exitTransition = { defaultExitTransition },
      popEnterTransition = { defaultPopEnterTransition },
      popExitTransition = { defaultPopExitTransition },
  ) {
    FeedSubscriptionsDestination(
        navController = navController,
        isLoggedIn = isLoggedIn(),
        isReadOnly = isReadOnly(),
    )
  }

  composable<SingleFeedTimeline>(
      enterTransition = { defaultEnterTransition },
      exitTransition = { defaultExitTransition },
      popEnterTransition = { defaultPopEnterTransition },
      popExitTransition = { defaultPopExitTransition },
  ) { backStackEntry ->
    SingleFeedTimelineDestination(
        navController = navController,
        backStackEntry = backStackEntry,
        route = backStackEntry.toRoute<SingleFeedTimeline>(),
        isLoggedIn = isLoggedIn(),
        isReadOnly = isReadOnly(),
    )
  }

  composable<FeedItemReader>(
      enterTransition = { defaultEnterTransition },
      exitTransition = { defaultExitTransition },
      popEnterTransition = { defaultPopEnterTransition },
      popExitTransition = { defaultPopExitTransition },
  ) { backStackEntry ->
    FeedItemReaderDestination(
        navController = navController,
        backStackEntry = backStackEntry,
        route = backStackEntry.toRoute<FeedItemReader>(),
        isLoggedIn = isLoggedIn(),
        isReadOnly = isReadOnly(),
    )
  }
}

@Composable
private fun FeedTimelineDestination(
    navController: NavController,
    backStackEntry: NavBackStackEntry,
    isLoggedIn: Boolean,
    isReadOnly: Boolean,
    onOpenDrawer: () -> Unit,
) {
  val feedViewModel: FeedViewModel = hiltViewModel()
  val feedUiState by feedViewModel.uiState.collectAsStateWithLifecycle()
  val articleImageViewModel: ArticleImageViewModel = hiltViewModel()
  val articleImages by articleImageViewModel.images.collectAsStateWithLifecycle()
  val isTimelineOutdated by
      backStackEntry.savedStateHandle
          .getStateFlow(KEY_TIMELINE_OUTDATED, false)
          .collectAsStateWithLifecycle()
  val areReadItemsOutdated by
      backStackEntry.savedStateHandle
          .getStateFlow(KEY_READ_ITEMS_OUTDATED, false)
          .collectAsStateWithLifecycle()

  LaunchedEffect(isLoggedIn) {
    if (!isLoggedIn) {
      navController.navigate(Login) { popUpTo<Feed> { inclusive = true } }
    }
  }

  LaunchedEffect(isTimelineOutdated, areReadItemsOutdated) {
    val handle = backStackEntry.savedStateHandle
    if (isTimelineOutdated) {
      handle[KEY_TIMELINE_OUTDATED] = false
      handle[KEY_READ_ITEMS_OUTDATED] = false
      feedViewModel.reloadAfterOutsideChange()
    } else if (areReadItemsOutdated) {
      handle[KEY_READ_ITEMS_OUTDATED] = false
      feedViewModel.rereadReadItems()
    }
  }

  val readCallbacks = remember(feedViewModel) { feedViewModel.readActions.callbacks() }

  FeedScreen(
      uiState = feedUiState,
      onRefresh = feedViewModel::refresh,
      onOpenDrawer = onOpenDrawer,
      onBookmarkItem = navController::navigateToPostBookmark,
      onManageSubscriptions = {
        navController.navigate(FeedSubscriptions) { launchSingleTop = true }
      },
      isReadOnly = isReadOnly,
      onOpenItem = { item ->
        feedViewModel.readActions.markOpened(item)
        navController.navigate(FeedItemReader(feedUrl = item.feedUrl, itemId = item.id)) {
          launchSingleTop = true
        }
      },
      onSelectCategory = feedViewModel::selectCategory,
      articleImages = articleImages,
      onLoadArticleImage = articleImageViewModel::load,
      readCallbacks = readCallbacks,
  )
}

@Composable
private fun FeedItemReaderDestination(
    navController: NavController,
    backStackEntry: NavBackStackEntry,
    route: FeedItemReader,
    isLoggedIn: Boolean,
    isReadOnly: Boolean,
) {
  val viewModel =
      hiltViewModel<FeedItemReaderViewModel, FeedItemReaderViewModel.Factory> { factory ->
        factory.create(route)
      }

  LaunchedEffect(isLoggedIn) {
    if (!isLoggedIn) {
      navController.navigate(Login) { popUpTo<FeedItemReader> { inclusive = true } }
    }
  }

  val item = viewModel.item
  val articleImageViewModel = timelineArticleImages(navController, backStackEntry)
  val articleImages by articleImageViewModel.images.collectAsStateWithLifecycle()
  val articleLink = item?.link?.takeIf { item.imageUrl == null }
  LaunchedEffect(articleLink) { articleLink?.let { articleImageViewModel.load(it) } }

  FeedItemReaderScreen(
      item = item,
      onNavigateUp = { navController.navigateUp() },
      onBookmark = navController::navigateToPostBookmark,
      isReadOnly = isReadOnly,
      imageUrl = item?.imageUrl ?: articleLink?.let(articleImages::get),
  )
}

/** Callbacks handing what the user does about read items on a screen to these actions */
private fun FeedReadActions.callbacks(): FeedReadCallbacks =
    FeedReadCallbacks(
        onShowReadItems = ::showReadItems,
        onToggleReadItems = ::toggleReadItems,
        onMarkRead = ::markRead,
        onMarkTabRead = ::markTabRead,
        onUndoMarkRead = ::undoMarkRead,
        onUndoDismissed = ::dismissUndo,
    )

private fun NavController.navigateToPostBookmark(link: String, title: String) {
  navigate(PostBookmark(sharedUrl = link, sharedTitle = title))
}

/**
 * Article images kept with the feed timeline, shared by the screens opened over it so that a card
 * or the reader shows an image looked up already without fetching the article page again
 */
@Composable
private fun timelineArticleImages(
    navController: NavController,
    entry: NavBackStackEntry,
): ArticleImageViewModel {
  val timelineEntry = remember(entry) { navController.timelineEntry() }
  return if (timelineEntry != null) hiltViewModel(timelineEntry) else hiltViewModel()
}

/** Back stack entry of the feed timeline, or null when it is not on the back stack */
private fun NavController.timelineEntry(): NavBackStackEntry? =
    runCatching { getBackStackEntry<Feed>() }.getOrNull()

/**
 * Tell the feed timeline, if it is on the back stack, what another screen changed
 *
 * @param key [KEY_TIMELINE_OUTDATED] when the feeds it shows changed, which it fetches again, or
 *   [KEY_READ_ITEMS_OUTDATED] when only the read items changed, which it reads again
 */
private fun NavController.markTimelineOutdated(key: String) {
  timelineEntry()?.savedStateHandle?.set(key, true)
}

@Composable
private fun SingleFeedTimelineDestination(
    navController: NavController,
    backStackEntry: NavBackStackEntry,
    route: SingleFeedTimeline,
    isLoggedIn: Boolean,
    isReadOnly: Boolean,
) {
  val viewModel =
      hiltViewModel<SingleFeedTimelineViewModel, SingleFeedTimelineViewModel.Factory> { factory ->
        factory.create(route)
      }
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val title by viewModel.title.collectAsStateWithLifecycle()
  val hasChangedReadItems by viewModel.hasChangedReadItems.collectAsStateWithLifecycle()
  val articleImageViewModel = timelineArticleImages(navController, backStackEntry)
  val articleImages by articleImageViewModel.images.collectAsStateWithLifecycle()

  LaunchedEffect(isLoggedIn) {
    if (!isLoggedIn) {
      navController.navigate(Login) { popUpTo<SingleFeedTimeline> { inclusive = true } }
    }
  }

  LaunchedEffect(hasChangedReadItems) {
    if (hasChangedReadItems) navController.markTimelineOutdated(KEY_READ_ITEMS_OUTDATED)
  }

  val readCallbacks = remember(viewModel) { viewModel.readActions.callbacks() }

  SingleFeedTimelineScreen(
      title = title,
      uiState = uiState,
      onRefresh = viewModel::refresh,
      onNavigateUp = { navController.navigateUp() },
      onBookmarkItem = navController::navigateToPostBookmark,
      isReadOnly = isReadOnly,
      onOpenItem = { item ->
        viewModel.readActions.markOpened(item)
        navController.navigate(FeedItemReader(feedUrl = item.feedUrl, itemId = item.id)) {
          launchSingleTop = true
        }
      },
      articleImages = articleImages,
      onLoadArticleImage = articleImageViewModel::load,
      readCallbacks = readCallbacks,
  )
}

@Composable
private fun FeedSubscriptionsDestination(
    navController: NavController,
    isLoggedIn: Boolean,
    isReadOnly: Boolean,
) {
  val viewModel: FeedSubscriptionsViewModel = hiltViewModel()
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val markFeedReadViewModel: MarkFeedReadViewModel = hiltViewModel()
  val markReadState by markFeedReadViewModel.uiState.collectAsStateWithLifecycle()
  val lifecycleOwner = LocalLifecycleOwner.current
  val signLauncher =
      rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result
        ->
        viewModel.processSignedEvent(result.resultCode, result.data)
      }
  val callbacks =
      remember(viewModel, markFeedReadViewModel) {
        FeedSubscriptionsCallbacks(
            onNavigateUp = { navController.navigateUp() },
            onRetry = viewModel::reload,
            onAdd = viewModel::add,
            onRemove = viewModel::remove,
            onSetCategory = viewModel::setCategory,
            onConfirmPublicNotice = viewModel::confirmPublicNotice,
            onDismissDialog = viewModel::dismissDialog,
            onMessageShown = viewModel::dismissMessage,
            onMarkAllRead = markFeedReadViewModel::markAllRead,
            onMarkReadOutcomeShown = markFeedReadViewModel::dismissOutcome,
            onUndoMarkAllRead = markFeedReadViewModel::undo,
            onOpenFeed = { feedUrl ->
              navController.navigate(SingleFeedTimeline(feedUrl = feedUrl)) {
                launchSingleTop = true
              }
            },
        )
      }

  LaunchedEffect(isLoggedIn) {
    if (!isLoggedIn) {
      navController.navigate(Login) { popUpTo<FeedSubscriptions> { inclusive = true } }
    }
  }

  LaunchedEffect(viewModel, lifecycleOwner) {
    lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
      viewModel.signRequests.collect { signLauncher.launch(it) }
    }
  }

  LaunchedEffect(uiState.hasPublished) {
    if (uiState.hasPublished) navController.markTimelineOutdated(KEY_TIMELINE_OUTDATED)
  }
  LaunchedEffect(markReadState.hasChangedReadItems) {
    if (markReadState.hasChangedReadItems) {
      navController.markTimelineOutdated(KEY_READ_ITEMS_OUTDATED)
    }
  }

  FeedSubscriptionsScreen(
      uiState = uiState,
      callbacks = callbacks,
      isReadOnly = isReadOnly,
      markReadState = markReadState,
  )
}
