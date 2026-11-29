package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.omochice.pinosu.R

/**
 * Action that marks a feed item read
 *
 * An item already read keeps the place of the action empty, so that its card does not change size
 * when the item becomes read and the timeline does not move under the user.
 *
 * @param onClick Callback when the action is tapped, or null for an item already read
 */
@Composable
internal fun FeedItemMarkReadButton(onClick: (() -> Unit)?) {
  if (onClick == null) {
    Spacer(modifier = Modifier.size(LocalMinimumInteractiveComponentSize.current))
  } else {
    IconButton(onClick = onClick) {
      Icon(
          imageVector = Icons.Outlined.Check,
          contentDescription = stringResource(R.string.cd_mark_feed_item_read))
    }
  }
}
