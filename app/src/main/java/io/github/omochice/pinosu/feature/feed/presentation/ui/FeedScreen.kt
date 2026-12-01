package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.RssFeed
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedLoadError
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedUiState

/**
 * Feed timeline screen
 *
 * @param uiState Feed screen UI state
 * @param onRefresh Callback when pull-to-refresh or retry is triggered
 * @param onOpenDrawer Callback when hamburger menu is clicked to open drawer
 * @param onBookmarkItem Callback with the link and title of the item whose bookmark action is
 *   tapped
 * @param onManageSubscriptions Callback when the user asks to change the subscribed feeds
 * @param isReadOnly Whether to hide the bookmark action and the subscription entry points for
 *   read-only login
 * @param onOpenItem Callback with the item whose card is tapped
 * @param onSelectCategory Callback with the category whose tab is tapped or whose page is swiped
 *   to, or null for the tab that shows every feed
 * @param articleImages Image of each article link looked up so far, null for an article without
 *   one; shown for items whose feed gives them no image
 * @param onLoadArticleImage Called with the link of a shown item whose feed gives it no image;
 *   cancelled when the item leaves the screen
 * @param readCallbacks Callbacks for what the user does about read items
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    uiState: FeedUiState,
    onRefresh: () -> Unit,
    onOpenDrawer: () -> Unit = {},
    onBookmarkItem: (link: String, title: String) -> Unit = { _, _ -> },
    onManageSubscriptions: () -> Unit = {},
    isReadOnly: Boolean = false,
    onOpenItem: (FeedItem) -> Unit = {},
    onSelectCategory: (String?) -> Unit = {},
    articleImages: Map<String, String?> = emptyMap(),
    onLoadArticleImage: suspend (link: String) -> Unit = {},
    readCallbacks: FeedReadCallbacks = FeedReadCallbacks(),
) {
  val manageSubscriptions = if (isReadOnly) null else onManageSubscriptions

  val callbacks =
      FeedItemCallbacks(
          onOpen = onOpenItem,
          onBookmark = if (isReadOnly) null else onBookmarkItem,
          onMarkRead = readCallbacks.onMarkRead,
          onLoadArticleImage = onLoadArticleImage,
      )

  val pagerState = rememberFeedCategoryPagerState(uiState.categories, uiState.selectedCategory)

  Scaffold(
      topBar = {
        Column {
          FeedTopBar(
              onOpenDrawer = onOpenDrawer,
              onManageSubscriptions = manageSubscriptions,
              uiState = uiState,
              pagerState = pagerState,
              readCallbacks = readCallbacks,
          )
          FeedCategoryTabs(uiState, pagerState, onSelectCategory)
        }
      },
      snackbarHost = { MarkedReadSnackbarHost(uiState.undoableRead, readCallbacks) },
  ) { paddingValues ->
    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.padding(paddingValues).fillMaxSize(),
    ) {
      FeedPages(
          uiState = uiState,
          pagerState = pagerState,
          onSelectCategory = onSelectCategory,
      ) { content, isShown ->
        FeedContent(
            content = content,
            onRetry = onRefresh,
            onAddFeed = manageSubscriptions,
            onShowAllItems = { readCallbacks.onShowReadItems(true) },
        ) { loaded ->
          FeedItems(
              loaded = loaded,
              displayMode = uiState.displayMode,
              articleImages = articleImages,
              readItems = uiState.readItems,
              callbacks = callbacks.forPage(isShown),
          )
        }
      }
    }
  }
}

@Composable
private fun FeedCategoryTabs(
    uiState: FeedUiState,
    pagerState: PagerState?,
    onSelectCategory: (String?) -> Unit,
) {
  pagerState?.let {
    FeedCategoryTabRow(
        categories = uiState.categories,
        selectedCategory = uiState.selectedCategory,
        pagerState = it,
        onSelect = onSelectCategory,
    )
  }
}

/**
 * The timeline as one page per category tab, or as a single page when there are no tabs
 *
 * @param uiState Feed screen UI state
 * @param pagerState State of the pager of the category tabs, or null when there are no tabs
 * @param onSelectCategory Callback with the category whose page is swiped to, or null for the page
 *   that shows every feed
 * @param page Page showing a content, told whether it is in the viewport
 */
@Composable
private fun FeedPages(
    uiState: FeedUiState,
    pagerState: PagerState?,
    onSelectCategory: (String?) -> Unit,
    page: @Composable (content: FeedUiState.Content, isShown: Boolean) -> Unit,
) {
  if (pagerState == null) {
    page(rememberContent(uiState, category = null), true)
  } else {
    FeedCategoryPager(
        pagerState = pagerState,
        categories = uiState.categories,
        selectedCategory = uiState.selectedCategory,
        onSelect = onSelectCategory,
    ) { category, isShown ->
      page(rememberContent(uiState, category), isShown)
    }
  }
}

/** What the tab of [category] shows, worked out again only when something it depends on changes */
@Composable
private fun rememberContent(uiState: FeedUiState, category: String?): FeedUiState.Content =
    remember(uiState.content, uiState.hiddenItems, uiState.showsReadItems, category) {
      uiState.contentIn(category)
    }

@Composable
private fun FeedContent(
    content: FeedUiState.Content,
    onRetry: () -> Unit,
    onAddFeed: (() -> Unit)?,
    onShowAllItems: () -> Unit,
    loaded: @Composable (FeedUiState.Content.Loaded) -> Unit,
) {
  when (content) {
    FeedUiState.Content.Loading ->
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
    FeedUiState.Content.Empty -> ScrollableCenteredBox { FeedEmpty(onAddFeed = onAddFeed) }
    is FeedUiState.Content.Error ->
        ScrollableCenteredBox { FeedError(reason = content.reason, onRetry = onRetry) }
    is FeedUiState.Content.Loaded -> loaded(content)
    is FeedUiState.Content.AllRead ->
        FeedAllRead(failedFeeds = content.failedFeeds, onShowAllItems = onShowAllItems)
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedTopBar(
    onOpenDrawer: () -> Unit,
    onManageSubscriptions: (() -> Unit)?,
    uiState: FeedUiState,
    pagerState: PagerState?,
    readCallbacks: FeedReadCallbacks,
) {
  val hasUnreadOnTab = uiState.unreadIn(uiState.selectedCategory).isNotEmpty()
  TopAppBar(
      title = { Text(stringResource(R.string.title_feeds)) },
      navigationIcon = {
        IconButton(onClick = onOpenDrawer) {
          Icon(
              imageVector = Icons.Default.Menu,
              contentDescription = stringResource(R.string.cd_open_menu),
          )
        }
      },
      actions = {
        IconButton(
            onClick = {
              if (
                  pagerState == null ||
                      pagerState.restsOn(uiState.categories, uiState.selectedCategory)
              ) {
                readCallbacks.onMarkTabRead()
              }
            },
            enabled = hasUnreadOnTab,
        ) {
          Icon(
              imageVector = Icons.Outlined.DoneAll,
              contentDescription = stringResource(R.string.cd_mark_feed_tab_read),
          )
        }
        IconButton(onClick = readCallbacks.onToggleReadItems) {
          if (uiState.showsReadItems) {
            Icon(
                imageVector = Icons.Outlined.Visibility,
                contentDescription = stringResource(R.string.cd_hide_read_feed_items),
            )
          } else {
            Icon(
                imageVector = Icons.Outlined.VisibilityOff,
                contentDescription = stringResource(R.string.cd_show_read_feed_items),
            )
          }
        }
        onManageSubscriptions?.let { manage ->
          IconButton(onClick = manage) {
            Icon(
                imageVector = Icons.Outlined.RssFeed,
                contentDescription = stringResource(R.string.cd_manage_feed_subscriptions),
            )
          }
        }
      },
  )
}

@Composable
private fun FeedEmpty(onAddFeed: (() -> Unit)?) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
        text = stringResource(R.string.message_no_feeds),
        style = MaterialTheme.typography.bodyLarge,
    )
    onAddFeed?.let { add ->
      Spacer(modifier = Modifier.height(16.dp))
      Button(onClick = add) { Text(stringResource(R.string.button_add_first_feed)) }
    }
  }
}

@Composable
private fun FeedError(reason: FeedLoadError, onRetry: () -> Unit) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
        text = stringResource(reason.messageRes()),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(16.dp))
    Button(onClick = onRetry) { Text(stringResource(R.string.button_retry)) }
  }
}

@Preview(showBackground = true)
@Composable
private fun FeedScreenEmptyPreview() {
  FeedScreen(uiState = FeedUiState(content = FeedUiState.Content.Empty), onRefresh = {})
}

@Preview(showBackground = true)
@Composable
private fun FeedScreenErrorPreview() {
  FeedScreen(
      uiState = FeedUiState(content = FeedUiState.Content.Error(FeedLoadError.Unreachable)),
      onRefresh = {},
  )
}
