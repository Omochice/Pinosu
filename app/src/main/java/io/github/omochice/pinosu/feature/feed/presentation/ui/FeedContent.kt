package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedLoadError
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedUiState

/**
 * What a timeline shows in place of or around its items, while it loads, when it has nothing, when
 * it failed, and when every item is read
 *
 * @param content What the timeline shows
 * @param onShowAllItems Callback when the user asks to see the read items too
 * @param empty What to say when the timeline has nothing to show
 * @param error What to say when the timeline failed to load, for the reason given
 * @param loaded Items of a loaded timeline
 */
@Composable
internal fun FeedContent(
    content: FeedUiState.Content,
    onShowAllItems: () -> Unit,
    empty: @Composable () -> Unit,
    error: @Composable (FeedLoadError) -> Unit,
    loaded: @Composable (FeedUiState.Content.Loaded) -> Unit,
) {
  when (content) {
    FeedUiState.Content.Loading ->
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
    FeedUiState.Content.Empty -> ScrollableCenteredBox { empty() }
    is FeedUiState.Content.Error -> ScrollableCenteredBox { error(content.reason) }
    is FeedUiState.Content.Loaded -> loaded(content)
    is FeedUiState.Content.AllRead ->
        FeedAllRead(failedFeeds = content.failedFeeds, onShowAllItems = onShowAllItems)
  }
}

/**
 * What the tab of [category] shows, worked out again only when something it depends on changes
 *
 * @param uiState UI state of the timeline
 * @param category Category of the tab, or null for the tab showing every feed
 */
@Composable
internal fun rememberContent(uiState: FeedUiState, category: String?): FeedUiState.Content =
    remember(uiState.content, uiState.hiddenItems, uiState.areReadItemsShown, category) {
      uiState.contentIn(category)
    }

/**
 * Message that a timeline failed to load, with a button to try again
 *
 * @param message What failed, for the user
 * @param onRetry Callback when the user asks to try again
 */
@Composable
internal fun FeedError(message: String, onRetry: () -> Unit) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(16.dp))
    Button(onClick = onRetry) { Text(stringResource(R.string.button_retry)) }
  }
}
