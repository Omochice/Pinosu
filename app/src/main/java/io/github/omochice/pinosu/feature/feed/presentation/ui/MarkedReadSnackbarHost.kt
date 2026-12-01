package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey

/**
 * Snackbar host saying that items were marked read, and how many when there are several, and
 * offering to undo it
 *
 * The snackbar belongs to the marking it was shown for: a newer marking replaces it without
 * reporting the older one, so the older snackbar can neither undo nor dismiss the newer marking.
 *
 * An offer ends with its snackbar. When the host leaves the screen while an offer is showing, the
 * offer is reported as gone, so that it does not show again on return for items the user may have
 * read in between.
 *
 * @param undoableRead Items whose marking can be undone, or empty to show nothing
 * @param onUndo Callback with the items when the user asks to undo their marking
 * @param onDismissed Callback with the items when their snackbar goes away without being used, by
 *   itself or because the host left the screen
 */
@Composable
internal fun MarkedReadSnackbarHost(
    undoableRead: Set<FeedItemKey>,
    onUndo: (Set<FeedItemKey>) -> Unit,
    onDismissed: (Set<FeedItemKey>) -> Unit,
) {
  val hostState = remember { SnackbarHostState() }
  val message =
      if (undoableRead.size > 1) {
        pluralStringResource(
            R.plurals.message_feed_marked_read,
            undoableRead.size,
            undoableRead.size,
        )
      } else {
        stringResource(R.string.message_feed_item_marked_read)
      }
  val undoLabel = stringResource(R.string.button_undo)
  val currentOnUndo by rememberUpdatedState(onUndo)
  val currentOnDismissed by rememberUpdatedState(onDismissed)
  val currentUndoableRead by rememberUpdatedState(undoableRead)

  DisposableEffect(Unit) {
    onDispose { currentUndoableRead.takeIf { it.isNotEmpty() }?.let { currentOnDismissed(it) } }
  }

  LaunchedEffect(undoableRead) {
    if (undoableRead.isNotEmpty()) {
      val result =
          hostState.showSnackbar(
              message = message,
              actionLabel = undoLabel,
              duration = SnackbarDuration.Short,
          )
      when (result) {
        SnackbarResult.ActionPerformed -> currentOnUndo(undoableRead)
        SnackbarResult.Dismissed -> currentOnDismissed(undoableRead)
      }
    }
  }

  SnackbarHost(hostState)
}

/**
 * Snackbar host wired to the read callbacks of the feed screen
 *
 * @param undoableRead Items whose marking can be undone, or empty to show nothing
 * @param readCallbacks Callbacks whose undo and dismissal entries receive the snackbar's outcome
 */
@Composable
internal fun MarkedReadSnackbarHost(
    undoableRead: Set<FeedItemKey>,
    readCallbacks: FeedReadCallbacks,
) {
  MarkedReadSnackbarHost(
      undoableRead = undoableRead,
      onUndo = readCallbacks.onUndoMarkRead,
      onDismissed = readCallbacks.onUndoDismissed,
  )
}
