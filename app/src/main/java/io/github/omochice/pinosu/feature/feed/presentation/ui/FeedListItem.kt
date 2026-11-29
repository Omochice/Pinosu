package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem

/**
 * Card of [item] in the timeline, asking for the image of its article while shown when the feed
 * gives it none
 *
 * The lookup is started from the composed item rather than for every item when the timeline loads,
 * so that only the pages of items the user scrolls to are fetched.
 *
 * @param item Item to show
 * @param isRead Whether the user has read the item, which hides the action marking it read
 * @param articleImages Image of each article link looked up so far, null for an article without one
 * @param callbacks Callbacks for the item's interactions and its article image lookup
 * @param card Card laying out the item with the image to show, or null for the placeholder, and the
 *   actions it offers
 */
@Composable
internal fun FeedListItem(
    item: FeedItem,
    isRead: Boolean,
    articleImages: Map<String, String?>,
    callbacks: FeedItemCallbacks,
    card: @Composable (imageUrl: String?, actions: FeedItemActions) -> Unit,
) {
  val link = item.link
  val articleLink = link.takeIf { item.imageUrl == null }
  val loadArticleImage = callbacks.onLoadArticleImage
  if (articleLink != null && loadArticleImage != null) {
    LaunchedEffect(articleLink) { loadArticleImage(articleLink) }
  }
  val bookmark = callbacks.onBookmark
  val onBookmark: (() -> Unit)? =
      if (link != null && bookmark != null) {
        { bookmark(link, item.title) }
      } else {
        null
      }
  val onMarkRead: (() -> Unit)? =
      if (isRead) {
        null
      } else {
        { callbacks.onMarkRead(item) }
      }
  card(
      item.imageUrl ?: articleLink?.let(articleImages::get),
      FeedItemActions(onBookmark = onBookmark, onMarkRead = onMarkRead))
}
