package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedUiState

/**
 * Timeline of one subscribed feed, laid out as the timeline of every feed without its category tabs
 *
 * @param title Name of the feed, as the subscription list shows it
 * @param uiState UI state of the timeline, whose tab of every feed is the whole of it
 * @param onRefresh Callback when pull-to-refresh or retry is triggered
 * @param onNavigateUp Callback when the back button is tapped
 * @param onBookmarkItem Callback with the link and title of the item whose bookmark action is
 *   tapped
 * @param isReadOnly Whether to hide the bookmark action for read-only login
 * @param onOpenItem Callback with the item whose card is tapped
 * @param articleImages Image of each article link looked up so far, null for an article without
 *   one; shown for items whose feed gives them no image
 * @param onLoadArticleImage Called with the link of a shown item whose feed gives it no image;
 *   cancelled when the item leaves the screen
 * @param readCallbacks Callbacks for what the user does about read items, whose marking of the tab
 *   on screen marks every unread item of the feed shown
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SingleFeedTimelineScreen(
    title: String,
    uiState: FeedUiState,
    onRefresh: () -> Unit,
    onNavigateUp: () -> Unit,
    onBookmarkItem: (link: String, title: String) -> Unit = { _, _ -> },
    isReadOnly: Boolean = false,
    onOpenItem: (FeedItem) -> Unit = {},
    articleImages: Map<String, String?> = emptyMap(),
    onLoadArticleImage: suspend (link: String) -> Unit = {},
    readCallbacks: FeedReadCallbacks = FeedReadCallbacks(),
) {
  val callbacks =
      FeedItemCallbacks(
          onOpen = onOpenItem,
          onBookmark = if (isReadOnly) null else onBookmarkItem,
          onMarkRead = readCallbacks.onMarkRead,
          onLoadArticleImage = onLoadArticleImage,
      )

  Scaffold(
      topBar = {
        SingleFeedTopBar(
            title = title,
            onNavigateUp = onNavigateUp,
            uiState = uiState,
            readCallbacks = readCallbacks,
        )
      },
      snackbarHost = { MarkedReadSnackbarHost(uiState.undoableRead, readCallbacks) },
  ) { paddingValues ->
    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.padding(paddingValues).fillMaxSize(),
    ) {
      FeedContent(
          content = rememberContent(uiState, category = null),
          onShowAllItems = { readCallbacks.onShowReadItems(true) },
          empty = {
            Text(
                text = stringResource(R.string.message_single_feed_empty),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
          },
          error = {
            FeedError(
                message = stringResource(R.string.error_single_feed_load_failed),
                onRetry = onRefresh,
            )
          },
      ) { loaded ->
        FeedItems(
            loaded = loaded,
            displayMode = uiState.displayMode,
            articleImages = articleImages,
            readItems = uiState.readItems,
            callbacks = callbacks,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SingleFeedTopBar(
    title: String,
    onNavigateUp: () -> Unit,
    uiState: FeedUiState,
    readCallbacks: FeedReadCallbacks,
) {
  TopAppBar(
      title = { Text(text = title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
      navigationIcon = {
        IconButton(onClick = onNavigateUp) {
          Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.cd_navigate_up),
          )
        }
      },
      actions = {
        ReadItemsTopBarActions(
            hasUnreadShown = uiState.unreadIn(null).isNotEmpty(),
            showsReadItems = uiState.showsReadItems,
            onMarkShownRead = readCallbacks.onMarkTabRead,
            onToggleReadItems = readCallbacks.onToggleReadItems,
        )
      },
  )
}

@Preview(showBackground = true)
@Composable
private fun SingleFeedTimelineEmptyPreview() {
  SingleFeedTimelineScreen(
      title = "Example Blog",
      uiState = FeedUiState(content = FeedUiState.Content.Empty),
      onRefresh = {},
      onNavigateUp = {},
  )
}
