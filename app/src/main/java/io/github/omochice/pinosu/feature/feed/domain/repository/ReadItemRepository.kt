package io.github.omochice.pinosu.feature.feed.domain.repository

import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTimeline

/** Keeps which feed items the user has read, on this device only */
interface ReadItemRepository {

  /** @return Every item marked read and not forgotten since */
  suspend fun readItems(): Set<FeedItemKey>

  /**
   * Mark an item read
   *
   * @param item Item the user has read
   */
  suspend fun markRead(item: FeedItemKey)

  /**
   * Mark an item unread again
   *
   * @param item Item to take back from the read items
   */
  suspend fun markUnread(item: FeedItemKey)

  /**
   * Forget the read items that left their feeds long ago
   *
   * An item that leaves its feed is kept for a while, because feeds drop items and add them back,
   * which would otherwise turn a read item unread.
   *
   * @param timeline Timeline just loaded, which tells the items the feeds hold now and the feeds
   *   that could not be fetched, whose items are not known to have left
   */
  suspend fun forgetDeparted(timeline: FeedTimeline)
}
