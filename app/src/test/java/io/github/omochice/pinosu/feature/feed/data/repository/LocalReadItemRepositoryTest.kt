package io.github.omochice.pinosu.feature.feed.data.repository

import io.github.omochice.pinosu.feature.feed.data.local.DataStoreFile
import io.github.omochice.pinosu.feature.feed.data.local.ReadItemStore
import io.github.omochice.pinosu.feature.feed.data.local.ReadItemsSerializer
import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchFailure
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTimeline
import io.github.omochice.pinosu.feature.feed.domain.model.feedItem
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest

class LocalReadItemRepositoryTest {

  /** Clock the test moves forward to make read items older */
  private class MovableClock(var now: Instant) : Clock() {
    override fun instant(): Instant = now

    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this

    fun advance(duration: Duration) {
      now += duration
    }
  }

  private val storeFile = DataStoreFile(ReadItemsSerializer, "feed_read_items.json")
  private val clock = MovableClock(Instant.parse("2026-01-01T00:00:00Z"))

  @AfterTest fun tearDown() = runBlocking { storeFile.delete() }

  /** A repository of a fresh run of the app, which knows only what earlier runs stored */
  private suspend fun repository() = LocalReadItemRepository(ReadItemStore(storeFile.open()), clock)

  @Test
  fun `no item is read before any is marked`() = runTest {
    assertEquals(emptySet(), repository().readItems())
  }

  @Test
  fun `an item marked read is read in a later run of the app`() = runTest {
    repository().markRead(ITEM)

    assertEquals(setOf(ITEM), repository().readItems())
  }

  @Test
  fun `items with the same id in different feeds are read separately`() = runTest {
    val repository = repository()

    repository.markRead(ITEM)

    assertEquals(setOf(ITEM), repository.readItems())
    repository.markRead(SAME_ID_OTHER_FEED)
    assertEquals(setOf(ITEM, SAME_ID_OTHER_FEED), repository.readItems())
  }

  @Test
  fun `marking an item read again keeps it read once`() = runTest {
    val repository = repository()

    repository.markRead(ITEM)
    repository.markRead(ITEM)

    assertEquals(setOf(ITEM), repository.readItems())
  }

  @Test
  fun `several items of a feed are each read`() = runTest {
    val repository = repository()

    repository.markRead(ITEM)
    repository.markRead(OTHER_ITEM)

    assertEquals(setOf(ITEM, OTHER_ITEM), repository.readItems())
  }

  @Test
  fun `a read item still in its feed is kept however long ago it was read`() = runTest {
    val repository = repository()
    repository.markRead(ITEM)
    clock.advance(RETENTION + Duration.ofDays(1))

    repository.forgetDeparted(timeline(present = setOf(ITEM)))

    assertEquals(setOf(ITEM), repository.readItems())
  }

  @Test
  fun `a read item that left its feed is kept until the retention has passed`() = runTest {
    val repository = repository()
    repository.markRead(ITEM)
    clock.advance(RETENTION)

    repository.forgetDeparted(timeline(present = emptySet()))

    assertEquals(setOf(ITEM), repository.readItems())
  }

  @Test
  fun `a read item that left its feed longer ago than the retention is forgotten`() = runTest {
    val repository = repository()
    repository.markRead(ITEM)
    repository.markRead(OTHER_ITEM)
    clock.advance(RETENTION + Duration.ofMillis(1))

    repository.forgetDeparted(timeline(present = setOf(OTHER_ITEM)))

    assertEquals(setOf(OTHER_ITEM), repository.readItems())
    assertEquals(setOf(OTHER_ITEM), repository().readItems(), "also in a later run of the app")
  }

  @Test
  fun `the retention counts from when the item was last in its feed, not from when it was read`() =
      runTest {
        val repository = repository()
        repository.markRead(ITEM)
        clock.advance(RETENTION)
        repository.forgetDeparted(timeline(present = setOf(ITEM)))
        clock.advance(RETENTION)

        repository.forgetDeparted(timeline(present = emptySet()))

        assertEquals(setOf(ITEM), repository.readItems())
      }

  @Test
  fun `the read items of a feed that could not be fetched are kept however old`() = runTest {
    val repository = repository()
    repository.markRead(ITEM)
    repository.markRead(SAME_ID_OTHER_FEED)
    clock.advance(RETENTION + Duration.ofDays(1))

    repository.forgetDeparted(timeline(present = emptySet(), failedFeedUrls = setOf(ITEM.feedUrl)))

    assertEquals(setOf(ITEM), repository.readItems())
  }

  @Test
  fun `a feed that could not be fetched does not count as having its read items`() = runTest {
    val repository = repository()
    repository.markRead(ITEM)
    clock.advance(RETENTION)
    repository.forgetDeparted(timeline(present = emptySet(), failedFeedUrls = setOf(ITEM.feedUrl)))
    clock.advance(Duration.ofDays(1))

    repository.forgetDeparted(timeline(present = emptySet()))

    assertEquals(emptySet(), repository.readItems())
  }

  @Test
  fun `the read items of a feed no longer subscribed are forgotten after the retention`() =
      runTest {
        val repository = repository()
        repository.markRead(ITEM)
        repository.markRead(SAME_ID_OTHER_FEED)
        clock.advance(RETENTION + Duration.ofDays(1))

        repository.forgetDeparted(timeline(present = setOf(ITEM)))

        assertEquals(setOf(ITEM), repository.readItems())
      }

  @Test
  fun `an item marked unread is no longer read, also in a later run of the app`() = runTest {
    val repository = repository()
    repository.markRead(ITEM)

    repository.markUnread(ITEM)

    assertEquals(emptySet(), repository.readItems())
    assertEquals(emptySet(), repository().readItems())
  }

  @Test
  fun `marking an item unread keeps the other read items`() = runTest {
    val repository = repository()
    repository.markRead(ITEM)
    repository.markRead(OTHER_ITEM)
    repository.markRead(SAME_ID_OTHER_FEED)

    repository.markUnread(ITEM)

    assertEquals(setOf(OTHER_ITEM, SAME_ID_OTHER_FEED), repository.readItems())
  }

  @Test
  fun `marking unread an item that was never read changes nothing`() = runTest {
    val repository = repository()
    repository.markRead(OTHER_ITEM)

    repository.markUnread(ITEM)

    assertEquals(setOf(OTHER_ITEM), repository.readItems())
  }

  /**
   * A timeline whose feeds hold [present] and whose feeds at [failedFeedUrls] could not be fetched
   */
  private fun timeline(
      present: Set<FeedItemKey>,
      failedFeedUrls: Set<String> = emptySet(),
  ) =
      FeedTimeline(
          items = present.map { feedItem(id = it.itemId, feedUrl = it.feedUrl) },
          failedFeeds = failedFeedUrls.map { FeedFetchFailure(it, IOException("timeout")) })

  private companion object {
    val RETENTION: Duration = LocalReadItemRepository.RETENTION
    val ITEM = FeedItemKey("https://a.example/feed", "1")
    val OTHER_ITEM = FeedItemKey("https://a.example/feed", "2")
    val SAME_ID_OTHER_FEED = FeedItemKey("https://b.example/feed", "1")
  }
}
