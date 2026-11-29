package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchFailure

/**
 * Notice that every item of a tab is read, shown in place of its items
 *
 * It is laid out in a scrollable list, as the items would be, so that pull-to-refresh still
 * receives the pull.
 *
 * @param failedFeeds Feeds that could not be fetched, listed in a notice above this one
 * @param onShowAllItems Callback when the user asks to see the read items too
 */
@Composable
internal fun FeedAllRead(failedFeeds: List<FeedFetchFailure>, onShowAllItems: () -> Unit) {
  LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (failedFeeds.isNotEmpty()) {
          item(key = "failedFeeds") { FailedFeedsNotice(failedFeeds = failedFeeds) }
        }
        item(key = "allRead") {
          Box(modifier = Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                  text = stringResource(R.string.message_feed_all_read),
                  style = MaterialTheme.typography.bodyLarge,
                  textAlign = TextAlign.Center)
              Spacer(modifier = Modifier.height(16.dp))
              Button(onClick = onShowAllItems) {
                Text(stringResource(R.string.button_show_all_feed_items))
              }
            }
          }
        }
      }
}

@Preview(showBackground = true)
@Composable
private fun FeedAllReadPreview() {
  FeedAllRead(failedFeeds = emptyList(), onShowAllItems = {})
}
