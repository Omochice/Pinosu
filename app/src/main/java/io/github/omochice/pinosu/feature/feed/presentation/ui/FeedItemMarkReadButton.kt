package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.omochice.pinosu.R

/** Action that marks a feed item read */
@Composable
internal fun FeedItemMarkReadButton(onClick: () -> Unit) {
  IconButton(onClick = onClick) {
    Icon(
        imageVector = Icons.Outlined.Check,
        contentDescription = stringResource(R.string.cd_mark_feed_item_read))
  }
}
