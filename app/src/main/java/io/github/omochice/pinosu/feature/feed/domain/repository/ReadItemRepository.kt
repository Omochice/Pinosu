package io.github.omochice.pinosu.feature.feed.domain.repository

import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey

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
}
