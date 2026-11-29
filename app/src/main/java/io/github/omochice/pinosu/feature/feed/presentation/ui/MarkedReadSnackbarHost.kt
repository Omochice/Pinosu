package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey

/**
 * Snackbar host saying that an item was marked read and offering to undo it
 *
 * The snackbar belongs to the item it was shown for: a newer marking replaces it without reporting
 * the older one, so the older snackbar can neither undo nor dismiss the newer marking.
 *
 * @param undoableRead Item whose marking can be undone, or null to show nothing
 * @param onUndo Callback with the item when the user asks to undo its marking
 * @param onDismissed Callback with the item when its snackbar goes away without being used
 */
@Composable
internal fun MarkedReadSnackbarHost(
    undoableRead: FeedItemKey?,
    onUndo: (FeedItemKey) -> Unit,
    onDismissed: (FeedItemKey) -> Unit,
) {
  val hostState = remember { SnackbarHostState() }
  val message = stringResource(R.string.message_feed_item_marked_read)
  val undoLabel = stringResource(R.string.button_undo)
  val currentOnUndo by rememberUpdatedState(onUndo)
  val currentOnDismissed by rememberUpdatedState(onDismissed)

  LaunchedEffect(undoableRead) {
    if (undoableRead != null) {
      val result =
          hostState.showSnackbar(
              message = message, actionLabel = undoLabel, duration = SnackbarDuration.Short)
      when (result) {
        SnackbarResult.ActionPerformed -> currentOnUndo(undoableRead)
        SnackbarResult.Dismissed -> currentOnDismissed(undoableRead)
      }
    }
  }

  SnackbarHost(hostState)
}
