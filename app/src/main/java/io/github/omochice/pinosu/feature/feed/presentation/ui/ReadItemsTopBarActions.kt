package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.omochice.pinosu.R

/**
 * Top bar actions of a timeline about read items: marking every unread article shown read, and
 * switching between showing and hiding read articles
 *
 * @param hasUnreadShown Whether the timeline shows an article the user has not read, without which
 *   marking them read is disabled
 * @param showsReadItems Whether the timeline shows read articles
 * @param onMarkShownRead Callback when the user asks for every unread article shown to be marked
 *   read
 * @param onToggleReadItems Callback when the user taps the switch between showing and hiding read
 *   articles
 */
@Composable
internal fun ReadItemsTopBarActions(
    hasUnreadShown: Boolean,
    showsReadItems: Boolean,
    onMarkShownRead: () -> Unit,
    onToggleReadItems: () -> Unit,
) {
  IconButton(onClick = onMarkShownRead, enabled = hasUnreadShown) {
    Icon(
        imageVector = Icons.Outlined.DoneAll,
        contentDescription = stringResource(R.string.cd_mark_feed_tab_read),
    )
  }
  IconButton(onClick = onToggleReadItems) {
    if (showsReadItems) {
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
}
