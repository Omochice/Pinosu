package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.annotation.StringRes
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedSubscriptionsMessage

/** String resource telling the user about this outcome */
@StringRes
internal fun FeedSubscriptionsMessage.messageRes(): Int =
    when (this) {
      FeedSubscriptionsMessage.AlreadySubscribed -> R.string.message_feed_already_subscribed
      FeedSubscriptionsMessage.PartiallyPublished -> R.string.message_feed_list_partially_published
      FeedSubscriptionsMessage.ReadOnly -> R.string.error_feed_read_only
      FeedSubscriptionsMessage.NoUserRelays -> R.string.error_feed_no_user_relays
      FeedSubscriptionsMessage.AccessDenied -> R.string.error_feed_access_denied
      FeedSubscriptionsMessage.Unreachable -> R.string.error_feed_unreachable
      FeedSubscriptionsMessage.NoFeedFound -> R.string.error_feed_not_found
      FeedSubscriptionsMessage.HttpFeedNotSupported -> R.string.error_feed_http_not_supported
      FeedSubscriptionsMessage.SigningCancelled -> R.string.error_signing_cancelled
      FeedSubscriptionsMessage.SignedEventBuildFailed -> R.string.error_signed_event_build_failed
      FeedSubscriptionsMessage.PublishFailed -> R.string.error_feed_list_publish_failed
      FeedSubscriptionsMessage.ChangeFailed -> R.string.error_feed_change_failed
    }

/**
 * Tells the user about an outcome in a snackbar
 *
 * @param message Outcome to tell, or null when there is none
 * @param snackbarHostState State of the snackbar host of the screen
 * @param onShown Callback once the outcome has been shown
 */
@Composable
internal fun FeedSubscriptionsSnackbar(
    message: FeedSubscriptionsMessage?,
    snackbarHostState: SnackbarHostState,
    onShown: () -> Unit,
) {
  val messageText = message?.let { stringResource(it.messageRes()) }

  LaunchedEffect(messageText) {
    if (messageText != null) {
      snackbarHostState.showSnackbar(messageText)
      onShown()
    }
  }
}
