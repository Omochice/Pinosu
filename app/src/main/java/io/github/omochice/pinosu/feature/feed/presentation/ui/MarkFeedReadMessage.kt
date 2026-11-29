package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.MarkFeedReadOutcome

/**
 * Tells the user in a snackbar how marking the items of a feed read ended, and offers to undo a
 * marking that marked something
 *
 * An offer to undo ends with its snackbar. When the screen is left while an offer is showing, the
 * outcome is reported as shown, so that the offer does not come back on return, when the user may
 * have read some of those items.
 *
 * @param outcome How the marking ended, or null when there is nothing to tell
 * @param snackbarHostState State of the snackbar host of the screen
 * @param onShown Callback once the user has been told and did not ask to undo
 * @param onUndo Callback with the items the marking reported when the user asks to undo it
 */
@Composable
internal fun MarkFeedReadMessage(
    outcome: MarkFeedReadOutcome?,
    snackbarHostState: SnackbarHostState,
    onShown: () -> Unit,
    onUndo: (Set<FeedItemKey>) -> Unit,
) {
  val text = outcome?.let { markFeedReadText(it) }
  val undoLabel = stringResource(R.string.button_undo)
  val currentOnShown by rememberUpdatedState(onShown)
  val currentOnUndo by rememberUpdatedState(onUndo)
  val currentOutcome by rememberUpdatedState(outcome)

  DisposableEffect(Unit) {
    onDispose { if (undoableItems(currentOutcome) != null) currentOnShown() }
  }

  LaunchedEffect(outcome) {
    if (text != null) {
      val undoable = undoableItems(outcome)
      val result =
          snackbarHostState.showSnackbar(
              message = text,
              actionLabel = undoLabel.takeIf { undoable != null },
              duration = SnackbarDuration.Short,
          )
      if (result == SnackbarResult.ActionPerformed && undoable != null) {
        currentOnUndo(undoable)
      } else {
        currentOnShown()
      }
    }
  }
}

/** The items a marking marked, or null when there is nothing a user could undo */
private fun undoableItems(outcome: MarkFeedReadOutcome?): Set<FeedItemKey>? =
    (outcome as? MarkFeedReadOutcome.Marked)?.items?.takeIf { it.isNotEmpty() }

@Composable
private fun markFeedReadText(outcome: MarkFeedReadOutcome): String =
    when (outcome) {
      is MarkFeedReadOutcome.Marked ->
          if (outcome.items.isEmpty()) {
            stringResource(R.string.message_feed_nothing_to_mark_read)
          } else {
            pluralStringResource(
                R.plurals.message_feed_marked_read,
                outcome.items.size,
                outcome.items.size,
            )
          }
      MarkFeedReadOutcome.FetchFailed -> stringResource(R.string.error_feed_mark_read_failed)
      MarkFeedReadOutcome.SaveFailed -> stringResource(R.string.error_feed_mark_read_not_saved)
      MarkFeedReadOutcome.UndoFailed -> stringResource(R.string.error_feed_mark_read_not_undone)
    }
