package io.github.omochice.pinosu.feature.feed.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import io.github.omochice.pinosu.feature.feed.data.local.DataStoreFile
import io.github.omochice.pinosu.feature.feed.data.local.ReadItemStore
import io.github.omochice.pinosu.feature.feed.data.local.ReadItems
import io.github.omochice.pinosu.feature.feed.data.local.ReadItemsSerializer
import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchFailure
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTimeline
import io.github.omochice.pinosu.feature.feed.domain.model.error.ReadItemsNotStoredException
import io.github.omochice.pinosu.feature.feed.domain.model.feedItem
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import java.io.OutputStream
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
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

  /** Serializer of the app, counting how often the store is written */
  private class CountingSerializer : Serializer<ReadItems> by ReadItemsSerializer {
    var writes = 0

    override suspend fun writeTo(t: ReadItems, output: OutputStream) {
      writes++
      ReadItemsSerializer.writeTo(t, output)
    }
  }

  private val serializer = CountingSerializer()
  private val storeFile =
      DataStoreFile(serializer, "feed_read_items.json", UnconfinedTestDispatcher())
  private val clock = MovableClock(Instant.parse("2026-01-01T00:00:00Z"))

  @AfterTest
  fun tearDown() {
    runBlocking { storeFile.delete() }
  }

  /** A repository of a fresh run of the app, which knows only what earlier runs stored */
  private suspend fun repository() = LocalReadItemRepository(ReadItemStore(storeFile.open()), clock)

  /** A repository whose store can be read, holding nothing, but refuses every write */
  private fun unwritableRepository(): LocalReadItemRepository {
    val unwritable =
        mockk<DataStore<ReadItems>> {
          every { data } returns flowOf(ReadItems())
          coEvery { updateData(any()) } throws IOException("disk full")
        }
    return LocalReadItemRepository(ReadItemStore(unwritable), clock)
  }

  /** What the file holds, as a later run of the app finds it */
  private suspend fun stored(): ReadItems = ReadItemStore(storeFile.open()).load()

  private fun stampedAt(instant: Instant) =
      ReadItems(mapOf(ITEM.feedUrl to mapOf(ITEM.itemId to instant.toEpochMilli())))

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
  fun `marking several items read stores them in one write and reports them all`() = runTest {
    val repository = repository()
    val writesBefore = serializer.writes

    val marked = repository.markRead(setOf(ITEM, OTHER_ITEM, SAME_ID_OTHER_FEED)).getOrThrow()

    assertEquals(setOf(ITEM, OTHER_ITEM, SAME_ID_OTHER_FEED), marked)
    assertEquals(writesBefore + 1, serializer.writes)
    assertEquals(setOf(ITEM, OTHER_ITEM, SAME_ID_OTHER_FEED), repository().readItems())
  }

  @Test
  fun `marking several items read reports only the ones that were not read before`() = runTest {
    val repository = repository()
    repository.markRead(ITEM)

    val marked = repository.markRead(setOf(ITEM, OTHER_ITEM)).getOrThrow()

    assertEquals(setOf(OTHER_ITEM), marked)
    assertEquals(setOf(ITEM, OTHER_ITEM), repository.readItems())
  }

  @Test
  fun `marking items read that are all read already changes nothing and writes nothing`() =
      runTest {
        val repository = repository()
        val readAt = clock.now
        repository.markRead(ITEM)
        val writesBefore = serializer.writes
        clock.advance(Duration.ofHours(1))

        val marked = repository.markRead(setOf(ITEM)).getOrThrow()

        assertEquals(emptySet(), marked)
        assertEquals(writesBefore, serializer.writes, "the file should not be written again")
        assertEquals(stampedAt(readAt), stored())
      }

  @Test
  fun `marking no item read writes nothing`() = runTest {
    val repository = repository()
    val writesBefore = serializer.writes

    assertEquals(Result.success(emptySet()), repository.markRead(emptySet()))
    assertEquals(writesBefore, serializer.writes)
  }

  @Test
  fun `marking several items unread takes them back in one write and keeps the others`() = runTest {
    val repository = repository()
    repository.markRead(setOf(ITEM, OTHER_ITEM, SAME_ID_OTHER_FEED))
    val writesBefore = serializer.writes

    repository.markUnread(setOf(ITEM, SAME_ID_OTHER_FEED))

    assertEquals(writesBefore + 1, serializer.writes)
    assertEquals(setOf(OTHER_ITEM), repository().readItems())
  }

  @Test
  fun `taking back the items a marking reported leaves the ones read before it read`() = runTest {
    val repository = repository()
    repository.markRead(ITEM)
    val marked = repository.markRead(setOf(ITEM, OTHER_ITEM)).getOrThrow()

    repository.markUnread(marked)

    assertEquals(setOf(ITEM), repository.readItems())
  }

  @Test
  fun `items that could not be stored are reported as not stored, not as marked`() = runTest {
    val marked = unwritableRepository().markRead(setOf(ITEM, OTHER_ITEM))

    assertTrue(marked.exceptionOrNull() is ReadItemsNotStoredException, "was $marked")
  }

  @Test
  fun `items that could not be taken back are reported as not stored`() = runTest {
    val unmarked = unwritableRepository().markUnread(setOf(ITEM))

    assertTrue(unmarked.exceptionOrNull() is ReadItemsNotStoredException, "was $unmarked")
  }

  @Test
  fun `taking items back that is stored reports success`() = runTest {
    val repository = repository()
    repository.markRead(ITEM)

    assertEquals(Result.success(Unit), repository.markUnread(setOf(ITEM)))
  }

  @Test
  fun `marking one item does not fail when it cannot be stored`() = runTest {
    val repository = unwritableRepository()

    repository.markRead(ITEM)
    repository.markUnread(ITEM)
    repository.forgetDeparted(timeline(present = setOf(ITEM)))

    assertEquals(emptySet(), repository.readItems())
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
  fun `a read item that left its feed longer ago than the retention and a day is forgotten`() =
      runTest {
        val repository = repository()
        repository.markRead(ITEM)
        repository.markRead(OTHER_ITEM)
        clock.advance(RETENTION + STAMP_REFRESH_INTERVAL + Duration.ofMillis(1))

        repository.forgetDeparted(timeline(present = setOf(OTHER_ITEM)))

        assertEquals(setOf(OTHER_ITEM), repository.readItems())
        assertEquals(setOf(OTHER_ITEM), repository().readItems(), "also in a later run of the app")
      }

  @Test
  fun `a load soon after a read item was stamped changes nothing and writes nothing`() = runTest {
    val repository = repository()
    val readAt = clock.now
    repository.markRead(ITEM)
    val writesBefore = serializer.writes
    clock.advance(STAMP_REFRESH_INTERVAL)

    repository.forgetDeparted(timeline(present = setOf(ITEM)))

    assertEquals(writesBefore, serializer.writes, "the file should not be written again")
    assertEquals(stampedAt(readAt), stored())
  }

  @Test
  fun `a load that only meets a feed that could not be fetched writes nothing`() = runTest {
    val repository = repository()
    repository.markRead(ITEM)
    val writesBefore = serializer.writes
    clock.advance(RETENTION + Duration.ofDays(2))

    repository.forgetDeparted(timeline(present = emptySet(), failedFeedUrls = setOf(ITEM.feedUrl)))

    assertEquals(writesBefore, serializer.writes, "the file should not be written again")
  }

  @Test
  fun `the stamp of a read item still in its feed is refreshed once it is older than a day`() =
      runTest {
        val repository = repository()
        repository.markRead(ITEM)
        clock.advance(STAMP_REFRESH_INTERVAL + Duration.ofMillis(1))

        repository.forgetDeparted(timeline(present = setOf(ITEM)))

        assertEquals(stampedAt(clock.now), stored())
      }

  @Test
  fun `a read item is kept for the whole retention after it left, however stale its stamp`() =
      runTest {
        val repository = repository()
        repository.markRead(ITEM)
        clock.advance(STAMP_REFRESH_INTERVAL)
        repository.forgetDeparted(timeline(present = setOf(ITEM)))
        clock.advance(RETENTION)

        repository.forgetDeparted(timeline(present = emptySet()))

        assertEquals(setOf(ITEM), repository.readItems())
      }

  @Test
  fun `a read item with the stalest stamp is forgotten right after the retention`() = runTest {
    val repository = repository()
    repository.markRead(ITEM)
    clock.advance(STAMP_REFRESH_INTERVAL)
    repository.forgetDeparted(timeline(present = setOf(ITEM)))
    clock.advance(RETENTION + Duration.ofMillis(1))

    repository.forgetDeparted(timeline(present = emptySet()))

    assertEquals(emptySet(), repository.readItems())
  }

  @Test
  fun `a read item with a fresh stamp is forgotten at the latest a day after the retention`() =
      runTest {
        val repository = repository()
        repository.markRead(ITEM)
        clock.advance(RETENTION + STAMP_REFRESH_INTERVAL)

        repository.forgetDeparted(timeline(present = emptySet()))

        assertEquals(setOf(ITEM), repository.readItems(), "a stamp could be this stale")

        clock.advance(Duration.ofMillis(1))
        repository.forgetDeparted(timeline(present = emptySet()))

        assertEquals(emptySet(), repository.readItems())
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
    clock.advance(RETENTION + Duration.ofDays(2))

    repository.forgetDeparted(timeline(present = emptySet(), failedFeedUrls = setOf(ITEM.feedUrl)))

    assertEquals(setOf(ITEM), repository.readItems())
  }

  @Test
  fun `a feed that could not be fetched does not count as having its read items`() = runTest {
    val repository = repository()
    repository.markRead(ITEM)
    clock.advance(RETENTION)
    repository.forgetDeparted(timeline(present = emptySet(), failedFeedUrls = setOf(ITEM.feedUrl)))
    clock.advance(Duration.ofDays(2))

    repository.forgetDeparted(timeline(present = emptySet()))

    assertEquals(emptySet(), repository.readItems())
  }

  @Test
  fun `the read items of a feed no longer subscribed are forgotten after the retention`() =
      runTest {
        val repository = repository()
        repository.markRead(ITEM)
        repository.markRead(SAME_ID_OTHER_FEED)
        clock.advance(RETENTION + Duration.ofDays(2))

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
          failedFeeds = failedFeedUrls.map { FeedFetchFailure(it, IOException("timeout")) },
      )

  private companion object {
    val RETENTION: Duration = LocalReadItemRepository.RETENTION
    val STAMP_REFRESH_INTERVAL: Duration = LocalReadItemRepository.STAMP_REFRESH_INTERVAL
    val ITEM = FeedItemKey("https://a.example/feed", "1")
    val OTHER_ITEM = FeedItemKey("https://a.example/feed", "2")
    val SAME_ID_OTHER_FEED = FeedItemKey("https://b.example/feed", "1")
  }
}
