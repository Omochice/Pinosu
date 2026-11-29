package io.github.omochice.pinosu.feature.feed.data.repository

import io.github.omochice.pinosu.feature.feed.data.local.ReadItemStore
import io.github.omochice.pinosu.feature.feed.data.local.ReadItems
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemRepository
import java.time.Clock
import javax.inject.Inject

/**
 * Implementation of [ReadItemRepository] keeping the read items on the device
 *
 * @param store Where the read items are kept
 * @param clock Clock giving when an item was last known to be in its feed
 */
class LocalReadItemRepository
@Inject
constructor(private val store: ReadItemStore, private val clock: Clock) : ReadItemRepository {

  override suspend fun readItems(): Set<FeedItemKey> =
      store
          .load()
          .lastSeenByFeed
          .flatMap { (feedUrl, items) -> items.keys.map { FeedItemKey(feedUrl, it) } }
          .toSet()

  override suspend fun markRead(item: FeedItemKey) {
    val now = clock.millis()
    store.update { stored ->
      val itemsOfFeed = stored.lastSeenByFeed[item.feedUrl].orEmpty() + (item.itemId to now)
      ReadItems(stored.lastSeenByFeed + (item.feedUrl to itemsOfFeed))
    }
  }
}
