package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.ui.component.CardTitle
import io.github.omochice.pinosu.ui.component.OgpThumbnail
import io.github.omochice.pinosu.ui.component.ThumbnailRow
import java.time.Instant

private const val READ_ITEM_ALPHA = 0.5f

/**
 * Opacity of the image and text of an item
 *
 * The actions of a read item keep their full opacity, because a dimmed action reads as disabled.
 */
private fun readAlpha(isRead: Boolean): Float = if (isRead) READ_ITEM_ALPHA else 1f

/**
 * Card showing one feed item, laid out like a bookmark in the bookmark list
 *
 * @param item Item to show
 * @param imageUrl Image to show beside the item, or null to show the placeholder
 * @param isRead Whether the user has read the item, which dims its image and text
 * @param onOpen Callback when the card is tapped
 * @param actions Actions the card offers for the item
 */
@Composable
fun FeedItemCard(
    item: FeedItem,
    imageUrl: String?,
    isRead: Boolean,
    onOpen: (FeedItem) -> Unit,
    actions: FeedItemActions,
) {
  val title = feedItemTitle(item)
  FeedItemCardShell(isRead = isRead, onClick = { onOpen(item) }) {
    ThumbnailRow(
        imageUrl = imageUrl,
        contentDescription = title,
        imageModifier = Modifier.alpha(readAlpha(isRead))) {
          FeedItemText(
              title = title,
              byline = feedItemByline(item),
              modifier = Modifier.weight(1f).alpha(readAlpha(isRead)))
          Column {
            actions.onBookmark?.let { FeedItemBookmarkButton(onClick = it) }
            FeedItemMarkReadButton(isRead = isRead, onClick = actions.onMarkRead)
          }
        }
  }
}

/**
 * Card showing one feed item in the timeline grid, laid out like a bookmark in the bookmark grid
 *
 * The actions sit below the text rather than beside it, because a grid column is too narrow to give
 * the title room next to the buttons.
 *
 * @param item Item to show
 * @param imageUrl Image to show above the item, or null to show the placeholder
 * @param isRead Whether the user has read the item, which dims its image and text
 * @param onOpen Callback when the card is tapped
 * @param actions Actions the card offers for the item
 */
@Composable
fun FeedItemGridCard(
    item: FeedItem,
    imageUrl: String?,
    isRead: Boolean,
    onOpen: (FeedItem) -> Unit,
    actions: FeedItemActions,
) {
  val title = feedItemTitle(item)
  FeedItemCardShell(isRead = isRead, onClick = { onOpen(item) }) {
    Column {
      OgpThumbnail(
          imageUrl = imageUrl,
          contentDescription = title,
          modifier = Modifier.fillMaxWidth().height(100.dp).alpha(readAlpha(isRead)))
      Column(modifier = Modifier.padding(12.dp)) {
        FeedItemText(
            title = title,
            byline = feedItemByline(item),
            modifier = Modifier.alpha(readAlpha(isRead)))
        Row(modifier = Modifier.align(Alignment.End)) {
          FeedItemMarkReadButton(isRead = isRead, onClick = actions.onMarkRead)
          actions.onBookmark?.let { FeedItemBookmarkButton(onClick = it) }
        }
      }
    }
  }
}

@Composable
private fun FeedItemCardShell(
    isRead: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
  val readDescription = stringResource(R.string.state_feed_item_read)
  Card(
      modifier =
          Modifier.fillMaxWidth().clickable(onClick = onClick).semantics {
            if (isRead) stateDescription = readDescription
          },
      elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        content()
      }
}

@Composable
private fun FeedItemText(title: String, byline: String, modifier: Modifier = Modifier) {
  Column(modifier = modifier) {
    CardTitle(text = title)
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = byline,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis)
  }
}

@Preview(showBackground = true)
@Composable
private fun FeedItemCardPreview() {
  FeedItemCard(
      item =
          FeedItem(
              id = "1",
              feedUrl = "https://blog.example/feed",
              feedTitle = "Example Blog",
              title = "Reading feeds on Nostr",
              link = "https://blog.example/feeds",
              publishedAt = Instant.parse("2026-01-02T03:04:05Z"),
              summary = "A short summary of the article."),
      imageUrl = null,
      isRead = false,
      onOpen = {},
      actions = FeedItemActions(onBookmark = {}, onMarkRead = {}))
}

@Preview(showBackground = true)
@Composable
private fun FeedItemCardReadPreview() {
  FeedItemCard(
      item =
          FeedItem(
              id = "1",
              feedUrl = "https://blog.example/feed",
              feedTitle = "Example Blog",
              title = "Reading feeds on Nostr",
              link = "https://blog.example/feeds",
              publishedAt = Instant.parse("2026-01-02T03:04:05Z"),
              summary = "A short summary of the article."),
      imageUrl = null,
      isRead = true,
      onOpen = {},
      actions = FeedItemActions(onBookmark = {}, onMarkRead = {}))
}
