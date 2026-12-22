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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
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
  private val storeFile = DataStoreFile(serializer, "feed_titles.json", UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() {
    runBlocking { storeFile.delete() }
  }

  private suspend fun repository() = LocalFeedTitleRepository(FeedTitleStore(storeFile.open()))

  private suspend fun LocalFeedTitleRepository.recorded() = observe().first().toSet()

  @Test
  fun `a recorded title is observed by a later run of the app`() = runTest {
    repository().record(listOf(FeedTitle(FEED_A, "Blog A")))

    assertEquals(setOf(FeedTitle(FEED_A, "Blog A")), repository().recorded())
  }

  @Test
  fun `nothing is observed before any title is recorded`() = runTest {
    assertEquals(emptySet(), repository().recorded())
  }

  @Test
  fun `a feed recorded as naming no title is observed as such`() = runTest {
    val repository = repository()

    repository.record(listOf(FeedTitle(FEED_A, null)))

    assertEquals(setOf(FeedTitle(FEED_A, null)), repository.recorded())
  }

  @Test
  fun `recording keeps the titles of the feeds not recorded`() = runTest {
    val repository = repository()
    repository.record(listOf(FeedTitle(FEED_A, "Blog A")))

    repository.record(listOf(FeedTitle(FEED_B, "Blog B")))

    assertEquals(
        setOf(FeedTitle(FEED_A, "Blog A"), FeedTitle(FEED_B, "Blog B")),
        repository.recorded(),
    )
  }

  @Test
  fun `recording replaces the title recorded earlier for the same feed`() = runTest {
    val repository = repository()
    repository.record(listOf(FeedTitle(FEED_A, "Old A")))

    repository.record(listOf(FeedTitle(FEED_A, "Blog A")))

    assertEquals(setOf(FeedTitle(FEED_A, "Blog A")), repository.recorded())
  }

  @Test
  fun `a feed that stops naming a title loses the title recorded earlier`() = runTest {
    val repository = repository()
    repository.record(listOf(FeedTitle(FEED_A, "Blog A")))

    repository.record(listOf(FeedTitle(FEED_A, null)))

    assertEquals(setOf(FeedTitle(FEED_A, null)), repository.recorded())
  }

  @Test
  fun `recording what is already recorded does not write the store`() = runTest {
    val repository = repository()
    repository.record(listOf(FeedTitle(FEED_A, "Blog A"), FeedTitle(FEED_B, null)))
    val writesBefore = serializer.writes

    repository.record(listOf(FeedTitle(FEED_A, "Blog A"), FeedTitle(FEED_B, null)))

    assertEquals(writesBefore, serializer.writes)
  }

  private companion object {
    const val FEED_A = "https://a.example/feed"
    const val FEED_B = "https://b.example/feed"
  }
}
