package io.github.omochice.pinosu.feature.feed.domain.repository

import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTimeline

/** Keeps which feed items the user has read, on this device only */
interface ReadItemRepository {

  /** @return Every item marked read and not forgotten since */
  suspend fun readItems(): Set<FeedItemKey>

  /**
   * Mark items read, all at once
   *
   * @param items Items the user has read
   * @return The items among [items] that were not read before, which a later [markUnread] can take
   *   back without touching the ones read earlier, or a failure with
   *   [io.github.omochice.pinosu.feature.feed.domain.model.error.ReadItemsNotStoredException] when
   *   the device did not store them, in which case none is marked
   */
  suspend fun markRead(items: Set<FeedItemKey>): Result<Set<FeedItemKey>>

  /**
   * Mark an item read, as far as the device allows
   *
   * A failure to store it is not reported, because the caller has shown the item as read already
   * and can do nothing about it: the item shows as unread again once the timeline loads.
   *
   * @param item Item the user has read
   */
  suspend fun markRead(item: FeedItemKey) {
    markRead(setOf(item))
  }

  /**
   * Mark items unread again, all at once
   *
   * @param items Items to take back from the read items
   * @return Success once they are unread, or a failure with
   *   [io.github.omochice.pinosu.feature.feed.domain.model.error.ReadItemsNotStoredException] when
   *   the device did not store that, in which case they stay read
   */
  suspend fun markUnread(items: Set<FeedItemKey>): Result<Unit>

  /**
   * Mark an item unread again, as far as the device allows
   *
   * A failure to store it is not reported, for the reason given for marking one item read.
   *
   * @param item Item to take back from the read items
   */
  suspend fun markUnread(item: FeedItemKey) {
    markUnread(setOf(item))
  }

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
