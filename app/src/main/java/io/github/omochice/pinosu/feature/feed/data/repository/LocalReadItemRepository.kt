package io.github.omochice.pinosu.feature.feed.data.repository

import io.github.omochice.pinosu.feature.feed.data.local.ReadItemStore
import io.github.omochice.pinosu.feature.feed.data.local.ReadItems
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTimeline
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemRepository
import java.time.Clock
import java.time.Duration
import javax.inject.Inject

/**
 * Implementation of [ReadItemRepository] keeping the read items on the device
 *
 * @param store Where the read items are kept
 * @param clock Clock giving when an item was last known to be in its feed, which decides when an
 *   item that left is forgotten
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

  override suspend fun markUnread(item: FeedItemKey) {
    store.update { stored ->
      val itemsOfFeed = stored.lastSeenByFeed[item.feedUrl].orEmpty() - item.itemId
      ReadItems(
          if (itemsOfFeed.isEmpty()) {
            stored.lastSeenByFeed - item.feedUrl
          } else {
            stored.lastSeenByFeed + (item.feedUrl to itemsOfFeed)
          })
    }
  }

  override suspend fun forgetDeparted(timeline: FeedTimeline) {
    val present = timeline.items.map { it.key }.toSet()
    val failedFeedUrls = timeline.failedFeeds.map { it.feedUrl }.toSet()
    val now = clock.millis()
    val oldestKept = now - RETENTION.toMillis()
    store.update { stored ->
      ReadItems(
          stored.lastSeenByFeed
              .mapValues { (feedUrl, items) ->
                if (feedUrl in failedFeedUrls) {
                  items
                } else {
                  items
                      .mapValues { (itemId, lastSeen) ->
                        if (FeedItemKey(feedUrl, itemId) in present) now else lastSeen
                      }
                      .filterValues { it >= oldestKept }
                }
              }
              .filterValues { it.isNotEmpty() })
    }
  }

  companion object {
    /** How long a read item is kept after it was last in its feed */
    val RETENTION: Duration = Duration.ofDays(30)
  }
}
