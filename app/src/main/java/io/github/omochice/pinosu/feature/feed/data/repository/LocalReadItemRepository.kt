package io.github.omochice.pinosu.feature.feed.data.repository

import io.github.omochice.pinosu.feature.feed.data.local.ReadItemStore
import io.github.omochice.pinosu.feature.feed.data.local.ReadItems
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTimeline
import io.github.omochice.pinosu.feature.feed.domain.model.error.ReadItemsNotStoredException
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

  override suspend fun markRead(items: Set<FeedItemKey>): Result<Set<FeedItemKey>> {
    val now = clock.millis()
    var newlyRead = emptySet<FeedItemKey>()
    val written =
        store.update { stored ->
          newlyRead =
              items.filterNot { it.itemId in stored.lastSeenByFeed[it.feedUrl].orEmpty() }.toSet()
          val newlyReadByFeed =
              newlyRead.groupBy({ it.feedUrl }, { it.itemId }).mapValues { (feedUrl, itemIds) ->
                stored.lastSeenByFeed[feedUrl].orEmpty() + itemIds.associateWith { now }
              }
          ReadItems(stored.lastSeenByFeed + newlyReadByFeed)
        }
    return written.fold(onSuccess = { Result.success(newlyRead) }, onFailure = ::notStored)
  }

  override suspend fun markUnread(items: Set<FeedItemKey>): Result<Unit> {
    val itemIdsByFeed = items.groupBy({ it.feedUrl }, { it.itemId })
    return store
        .update { stored ->
          ReadItems(
              stored.lastSeenByFeed.mapValues { (feedUrl, itemsOfFeed) ->
                itemsOfFeed - itemIdsByFeed[feedUrl].orEmpty().toSet()
              })
        }
        .fold(onSuccess = { Result.success(Unit) }, onFailure = ::notStored)
  }

  override suspend fun forgetDeparted(timeline: FeedTimeline) {
    val present = timeline.items.map { it.key }.toSet()
    val failedFeedUrls = timeline.failedFeeds.map { it.feedUrl }.toSet()
    val now = clock.millis()
    val oldestFreshStamp = now - STAMP_REFRESH_INTERVAL.toMillis()
    val oldestKeptStamp = oldestFreshStamp - RETENTION.toMillis()
    store.update { stored ->
      ReadItems(
          stored.lastSeenByFeed
              .mapValues { (feedUrl, items) ->
                if (feedUrl in failedFeedUrls) {
                  items
                } else {
                  items
                      .mapValues { (itemId, lastSeen) ->
                        val isStale = lastSeen < oldestFreshStamp
                        if (isStale && FeedItemKey(feedUrl, itemId) in present) now else lastSeen
                      }
                      .filterValues { it >= oldestKeptStamp }
                }
              }
              .filterValues { it.isNotEmpty() })
    }
  }

  private fun <T> notStored(cause: Throwable): Result<T> =
      Result.failure(ReadItemsNotStoredException(cause))

  companion object {
    /**
     * How long a read item is kept at least after it was last in its feed
     *
     * It is kept up to [STAMP_REFRESH_INTERVAL] longer, because that is how far behind the stored
     * time of when it was last in its feed can be.
     */
    val RETENTION: Duration = Duration.ofDays(30)

    /**
     * How far behind the stored time of when a read item was last in its feed may fall before it is
     * brought up to date
     *
     * The time is not brought up to date on every load, because a stored value that changes on
     * every load makes every load rewrite the whole file; within this interval a load that forgets
     * nothing stores nothing.
     */
    val STAMP_REFRESH_INTERVAL: Duration = Duration.ofDays(1)
  }
}
