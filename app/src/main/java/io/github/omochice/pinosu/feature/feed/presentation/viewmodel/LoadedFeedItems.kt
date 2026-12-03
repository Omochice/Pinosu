package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Items of the timelines loaded last, kept in memory so the reader can open one of them by its
 * identity
 *
 * Each timeline keeps its own items, so that a screen loading one does not take away the items of
 * another screen still on the back stack.
 *
 * Nothing is persisted, so after process death no item is found until a timeline loads again.
 */
@Singleton
class LoadedFeedItems @Inject constructor() {

  @Volatile private var itemsByOwner: Map<Any, Map<FeedItemKey, FeedItem>> = emptyMap()

  /**
   * Replace the items an owner handed over before with those of its newly loaded timeline
   *
   * @param owner What loaded the timeline; the items of other owners stay
   * @param items Items the timeline shows, unique by feed URL and id
   */
  @Synchronized
  fun replace(owner: Any, items: List<FeedItem>) {
    itemsByOwner = itemsByOwner + (owner to items.associateBy(FeedItem::key))
  }

  /**
   * Let go of the items an owner handed over, once nothing can open them from it any more
   *
   * @param owner What loaded the items
   */
  @Synchronized
  fun forget(owner: Any) {
    itemsByOwner = itemsByOwner - owner
  }

  /**
   * Find an item of a timeline loaded last
   *
   * @param feedUrl URL of the feed the item belongs to
   * @param itemId Identifier of the item within its feed
   * @return The item, or null when no timeline loaded last holds it
   */
  fun find(feedUrl: String, itemId: String): FeedItem? {
    val key = FeedItemKey(feedUrl, itemId)
    return itemsByOwner.values.firstNotNullOfOrNull { it[key] }
  }
}
