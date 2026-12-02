package io.github.omochice.pinosu.feature.feed.presentation.ui

import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem

/**
 * Grouped callbacks for feed item interactions
 *
 * @property onOpen Callback when an item is tapped
 * @property onBookmark Callback with the link and title of the item whose bookmark action is
 *   tapped, or null to hide the action
 * @property onMarkRead Callback with the item whose action marking it read is tapped
 * @property onLoadArticleImage Called with the link of a shown item whose feed gives it no image;
 *   cancelled when the item leaves the screen, or null while its items are composed but not on
 *   screen
 */
data class FeedItemCallbacks(
    val onOpen: (FeedItem) -> Unit,
    val onBookmark: ((link: String, title: String) -> Unit)?,
    val onMarkRead: (FeedItem) -> Unit,
    val onLoadArticleImage: (suspend (link: String) -> Unit)?,
) {

  /**
   * These callbacks for the items of a pager page, which must not look up article images while the
   * page is composed but not on screen
   *
   * @param isShown Whether the page is in the viewport
   */
  fun forPage(isShown: Boolean): FeedItemCallbacks =
      if (isShown) this else copy(onLoadArticleImage = null)
}

/**
 * Callbacks for the items of a timeline screen, which hides the bookmark action in read-only login
 *
 * @param onOpenItem Callback with the item whose card is tapped
 * @param onBookmarkItem Callback with the link and title of the item whose bookmark action is
 *   tapped
 * @param isReadOnly Whether the user logged in read-only
 * @param readCallbacks Callbacks for what the user does about read items
 * @param onLoadArticleImage Called with the link of a shown item whose feed gives it no image;
 *   cancelled when the item leaves the screen
 */
internal fun timelineItemCallbacks(
    onOpenItem: (FeedItem) -> Unit,
    onBookmarkItem: (link: String, title: String) -> Unit,
    isReadOnly: Boolean,
    readCallbacks: FeedReadCallbacks,
    onLoadArticleImage: suspend (link: String) -> Unit,
): FeedItemCallbacks =
    FeedItemCallbacks(
        onOpen = onOpenItem,
        onBookmark = if (isReadOnly) null else onBookmarkItem,
        onMarkRead = readCallbacks.onMarkRead,
        onLoadArticleImage = onLoadArticleImage,
    )
