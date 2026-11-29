package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.MarkFeedReadOutcome

/**
 * Tells the user in a snackbar how marking the items of a feed read ended
 *
 * @param outcome How the marking ended, or null when there is nothing to tell
 * @param snackbarHostState State of the snackbar host of the screen
 * @param onShown Callback once the user has been told
 */
@Composable
internal fun MarkFeedReadMessage(
    outcome: MarkFeedReadOutcome?,
    snackbarHostState: SnackbarHostState,
    onShown: () -> Unit,
) {
  val text = outcome?.let { markFeedReadText(it) }
  val currentOnShown by rememberUpdatedState(onShown)

  LaunchedEffect(outcome) {
    if (text != null) {
      snackbarHostState.showSnackbar(text)
      currentOnShown()
    }
  }
}

@Composable
private fun markFeedReadText(outcome: MarkFeedReadOutcome): String =
    when (outcome) {
      is MarkFeedReadOutcome.Marked ->
          if (outcome.items.isEmpty()) {
            stringResource(R.string.message_feed_nothing_to_mark_read)
          } else {
            pluralStringResource(
                R.plurals.message_feed_marked_read, outcome.items.size, outcome.items.size)
          }
      MarkFeedReadOutcome.FetchFailed -> stringResource(R.string.error_feed_mark_read_failed)
    }
