package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.bookmark.domain.model.BookmarkDisplayMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchFailure
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey

/**
 * UI state of the feed timeline screen
 *
 * @property content The timeline as loaded, with every item whether read or not; [contentIn] gives
 *   what a tab shows of it
 * @property isRefreshing Whether a pull-to-refresh reload is running over [content]
 * @property categories Names of the category tabs that follow the tab showing every feed, in the
 *   order to show them
 * @property selectedCategory Category whose tab is selected, or null for the tab showing every feed
 * @property displayMode Whether the timeline is laid out as a list or a grid, following the setting
 *   shared with the bookmark list
 * @property readItems Items the user has read, whether or not the timeline holds them
 * @property areReadItemsShown Whether the tabs show the items the user has read
 * @property hiddenItems Items the tabs leave out unless [areReadItemsShown]: the items that were
 *   read when the timeline last loaded or [areReadItemsShown] last changed, so that an item read
 *   since stays where the user left it
 * @property undoableRead Items the user marked read last, while that marking can still be undone,
 *   or empty
 */
data class FeedUiState(
    val content: Content = Content.Loading,
    val isRefreshing: Boolean = false,
    val categories: List<String> = emptyList(),
    val selectedCategory: String? = null,
    val displayMode: BookmarkDisplayMode = BookmarkDisplayMode.List,
    val readItems: Set<FeedItemKey> = emptySet(),
    val areReadItemsShown: Boolean = false,
    val hiddenItems: Set<FeedItemKey> = emptySet(),
    val undoableRead: Set<FeedItemKey> = emptySet(),
) {

  /**
   * What the tab of a category shows of the timeline
   *
   * @param category Category of the tab, or null for the tab showing every feed
   */
  fun contentIn(category: String?): Content =
      if (content !is Content.Loaded) {
        content
      } else {
        val items = content.items.filter { category == null || it.feedCategory == category }
        val shown = if (areReadItemsShown) items else items.filterNot { it.key in hiddenItems }
        val failedFeeds =
            content.failedFeeds.filter { category == null || it.feedCategory == category }
        if (items.isNotEmpty() && shown.isEmpty()) {
          Content.AllRead(failedFeeds)
        } else {
          Content.Loaded(shown, failedFeeds)
        }
      }

  /**
   * Items the tab of a category shows that the user has not read
   *
   * @param category Category of the tab, or null for the tab showing every feed
   */
  fun unreadIn(category: String?): Set<FeedItemKey> =
      (contentIn(category) as? Content.Loaded)
          ?.items
          ?.map(FeedItem::key)
          ?.filterNot { it in readItems }
          ?.toSet()
          .orEmpty()

  /**
   * This state once a marking found items the device held as read already, such as items marked
   * read on another screen before the timeline loaded again
   *
   * They stay read where they are, and leave the offer to undo, because undoing the marking leaves
   * them read.
   *
   * @param items Items the marking found read
   */
  internal fun foundRead(items: Set<FeedItemKey>): FeedUiState =
      copy(readItems = readItems + items, undoableRead = undoableRead - items)

  /**
   * [foundRead] for a marking that hides its items at once, which keeps them hidden
   *
   * @param items Items the marking found read
   */
  internal fun foundReadHidden(items: Set<FeedItemKey>): FeedUiState =
      foundRead(items).copy(hiddenItems = hiddenItems + items)

  /** What the timeline shows */
  sealed interface Content {

    /** The first load has not finished yet */
    data object Loading : Content

    /** The user subscribes to no feed that produced an item or a failure */
    data object Empty : Content

    /**
     * The timeline loaded
     *
     * @property items Items newest first
     * @property failedFeeds Subscribed feeds that could not be fetched
     */
    data class Loaded(val items: List<FeedItem>, val failedFeeds: List<FeedFetchFailure>) : Content

    /**
     * The timeline loaded, but shows none of its items because the user has read them all
     *
     * @property failedFeeds Subscribed feeds that could not be fetched
     */
    data class AllRead(val failedFeeds: List<FeedFetchFailure>) : Content

    /**
     * The timeline could not be built at all
     *
     * @property reason Why loading failed
     */
    data class Error(val reason: FeedLoadError) : Content
  }
}
