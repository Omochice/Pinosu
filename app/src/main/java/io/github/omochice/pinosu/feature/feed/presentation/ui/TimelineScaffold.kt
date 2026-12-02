package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedUiState

/**
 * Frame of a screen showing a timeline: its top bar, the offer to undo a marking as read, and pull
 * to refresh around what it shows
 *
 * @param uiState UI state of the timeline
 * @param onRefresh Callback when pull-to-refresh is triggered
 * @param readCallbacks Callbacks for what the user does about read items
 * @param topBar Top bar of the screen
 * @param content What the timeline shows
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimelineScaffold(
    uiState: FeedUiState,
    onRefresh: () -> Unit,
    readCallbacks: FeedReadCallbacks,
    topBar: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
  Scaffold(
      topBar = topBar,
      snackbarHost = { MarkedReadSnackbarHost(uiState.undoableRead, readCallbacks) },
  ) { paddingValues ->
    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.padding(paddingValues).fillMaxSize(),
    ) {
      content()
    }
  }
}
