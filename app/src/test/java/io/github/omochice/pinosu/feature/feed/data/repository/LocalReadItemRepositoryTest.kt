package io.github.omochice.pinosu.feature.feed.data.repository

import io.github.omochice.pinosu.feature.feed.data.local.ReadItemDataStoreFile
import io.github.omochice.pinosu.feature.feed.data.local.ReadItemStore
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest

class LocalReadItemRepositoryTest {

  private val storeFile = ReadItemDataStoreFile()
  private val clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC)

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

  private companion object {
    val ITEM = FeedItemKey("https://a.example/feed", "1")
    val OTHER_ITEM = FeedItemKey("https://a.example/feed", "2")
    val SAME_ID_OTHER_FEED = FeedItemKey("https://b.example/feed", "1")
  }
}
