package io.github.omochice.pinosu.feature.feed.data.repository

import androidx.datastore.core.Serializer
import io.github.omochice.pinosu.feature.feed.data.local.DataStoreFile
import io.github.omochice.pinosu.feature.feed.data.local.FeedTitleStore
import io.github.omochice.pinosu.feature.feed.data.local.FeedTitles
import io.github.omochice.pinosu.feature.feed.data.local.FeedTitlesSerializer
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTitle
import java.io.OutputStream
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest

class LocalFeedTitleRepositoryTest {

  /** Serializer of the app, counting how often the store is written */
  private class CountingSerializer : Serializer<FeedTitles> by FeedTitlesSerializer {
    var writes = 0

    override suspend fun writeTo(t: FeedTitles, output: OutputStream) {
      writes++
      FeedTitlesSerializer.writeTo(t, output)
    }
  }

  private val serializer = CountingSerializer()
  private val storeFile = DataStoreFile(serializer, "feed_titles.json")

  @AfterTest fun tearDown() = runBlocking { storeFile.delete() }

  private suspend fun repository() = LocalFeedTitleRepository(FeedTitleStore(storeFile.open()))

  @Test
  fun `a saved title is found by a later run of the app`() = runTest {
    repository().save(FeedTitle(FEED_A, "Blog A"))

    assertEquals(listOf(FeedTitle(FEED_A, "Blog A")), repository().find(listOf(FEED_A)))
  }

  @Test
  fun `only the requested feeds that have a title are found, in the requested order`() = runTest {
    val repository = repository()
    repository.save(FeedTitle(FEED_A, "Blog A"))
    repository.save(FeedTitle(FEED_B, "Blog B"))

    val found = repository.find(listOf(FEED_C, FEED_B, FEED_A))

    assertEquals(listOf(FeedTitle(FEED_B, "Blog B"), FeedTitle(FEED_A, "Blog A")), found)
  }

  @Test
  fun `saving a title keeps the titles of the other feeds and replaces its own`() = runTest {
    val repository = repository()
    repository.save(FeedTitle(FEED_A, "Blog A"))
    repository.save(FeedTitle(FEED_B, "Old B"))

    repository.save(FeedTitle(FEED_B, "Blog B"))

    assertEquals(
        listOf(FeedTitle(FEED_A, "Blog A"), FeedTitle(FEED_B, "Blog B")),
        repository.find(listOf(FEED_A, FEED_B)),
    )
  }

  @Test
  fun `a refresh replaces the titles of the feeds fetched`() = runTest {
    val repository = repository()
    repository.save(FeedTitle(FEED_A, "Old A"))

    repository.refresh(listOf(FEED_A, FEED_B), listOf(FeedTitle(FEED_A, "Blog A")))

    assertEquals(listOf(FeedTitle(FEED_A, "Blog A")), repository.find(listOf(FEED_A, FEED_B)))
  }

  @Test
  fun `a refresh adds the titles of feeds that had none`() = runTest {
    val repository = repository()

    repository.refresh(listOf(FEED_A), listOf(FeedTitle(FEED_A, "Blog A")))

    assertEquals(listOf(FeedTitle(FEED_A, "Blog A")), repository.find(listOf(FEED_A)))
  }

  @Test
  fun `a refresh keeps the title of a subscribed feed that was not fetched`() = runTest {
    val repository = repository()
    repository.save(FeedTitle(FEED_A, "Blog A"))

    repository.refresh(listOf(FEED_A, FEED_B), listOf(FeedTitle(FEED_B, "Blog B")))

    assertEquals(
        listOf(FeedTitle(FEED_A, "Blog A"), FeedTitle(FEED_B, "Blog B")),
        repository.find(listOf(FEED_A, FEED_B)),
    )
  }

  @Test
  fun `a refresh forgets the titles of feeds no longer subscribed`() = runTest {
    val repository = repository()
    repository.save(FeedTitle(FEED_A, "Blog A"))
    repository.save(FeedTitle(FEED_C, "Blog C"))

    repository.refresh(listOf(FEED_A), emptyList())

    assertEquals(listOf(FeedTitle(FEED_A, "Blog A")), repository.find(listOf(FEED_A, FEED_C)))
  }

  @Test
  fun `a refresh that changes nothing does not write the store`() = runTest {
    val repository = repository()
    repository.save(FeedTitle(FEED_A, "Blog A"))
    val writesBefore = serializer.writes

    repository.refresh(listOf(FEED_A), listOf(FeedTitle(FEED_A, "Blog A")))

    assertEquals(writesBefore, serializer.writes)
  }

  private companion object {
    const val FEED_A = "https://a.example/feed"
    const val FEED_B = "https://b.example/feed"
    const val FEED_C = "https://c.example/feed"
  }
}
