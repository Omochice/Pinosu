package io.github.omochice.pinosu.feature.feed.domain.usecase

import io.github.omochice.pinosu.feature.feed.domain.model.Feed
import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class FetchUnknownFeedTitlesUseCaseTest {

  private lateinit var feedRepository: FeedRepository
  private lateinit var titleRepository: FakeFeedTitleRepository
  private lateinit var useCase: FetchUnknownFeedTitlesUseCase

  @BeforeTest
  fun setup() {
    feedRepository = mockk()
    titleRepository = FakeFeedTitleRepository()
    useCase = FetchUnknownFeedTitlesUseCaseImpl(feedRepository, titleRepository)
  }

  @Test
  fun `the title of each feed fetched is recorded under its url`() = runTest {
    givenFeed(FEED_A, "Blog A")
    givenFeed(FEED_B, "Blog B")

    useCase(listOf(FEED_A, FEED_B))

    assertEquals(mapOf(FEED_A to "Blog A", FEED_B to "Blog B"), titleRepository.titles.value)
  }

  @Test
  fun `recorded titles are trimmed`() = runTest {
    givenFeed(FEED_A, "  Blog A\n")

    useCase(listOf(FEED_A))

    assertEquals(mapOf(FEED_A to "Blog A"), titleRepository.titles.value)
  }

  @Test
  fun `a feed without a title is recorded as naming none`() = runTest {
    givenFeed(FEED_A, " ")

    useCase(listOf(FEED_A))

    assertEquals(mapOf(FEED_A to null), titleRepository.titles.value)
  }

  @Test
  fun `a feed that cannot be fetched is not recorded`() = runTest {
    coEvery { feedRepository.fetchFeed(FEED_A, any()) } returns Result.failure(IOException())
    givenFeed(FEED_B, "Blog B")

    useCase(listOf(FEED_A, FEED_B))

    assertEquals(mapOf(FEED_B to "Blog B"), titleRepository.titles.value)
  }

  @Test
  fun `a feed that could not be fetched is fetched again the next time`() = runTest {
    coEvery { feedRepository.fetchFeed(FEED_A, any()) } returns Result.failure(IOException())
    useCase(listOf(FEED_A))
    givenFeed(FEED_A, "Blog A")

    useCase(listOf(FEED_A))

    assertEquals(mapOf(FEED_A to "Blog A"), titleRepository.titles.value)
    coVerify(exactly = 2) { feedRepository.fetchFeed(FEED_A, any()) }
  }

  @Test
  fun `a feed with a recorded title is not fetched`() = runTest {
    titleRepository.titles.value = mapOf(FEED_A to "Blog A")
    givenFeed(FEED_B, "Blog B")

    useCase(listOf(FEED_A, FEED_B))

    coVerify(exactly = 0) { feedRepository.fetchFeed(FEED_A, any()) }
    coVerify(exactly = 1) { feedRepository.fetchFeed(FEED_B, any()) }
  }

  @Test
  fun `a feed recorded as naming no title is not fetched`() = runTest {
    titleRepository.titles.value = mapOf(FEED_A to null)

    useCase(listOf(FEED_A))

    coVerify(exactly = 0) { feedRepository.fetchFeed(any(), any()) }
  }

  @Test
  fun `a feed listed twice is fetched once`() = runTest {
    givenFeed(FEED_A, "Blog A")

    useCase(listOf(FEED_A, FEED_A))

    coVerify(exactly = 1) { feedRepository.fetchFeed(FEED_A, any()) }
  }

  @Test
  fun `each title is recorded as soon as its feed arrives`() = runTest {
    val slow = CompletableDeferred<Result<Feed>>()
    coEvery { feedRepository.fetchFeed(FEED_A, any()) } coAnswers { slow.await() }
    givenFeed(FEED_B, "Blog B")

    val run = launch { useCase(listOf(FEED_A, FEED_B)) }
    runCurrent()

    assertEquals(mapOf(FEED_B to "Blog B"), titleRepository.titles.value)
    run.cancel()
  }

  @Test
  fun `a cancelled run keeps the titles it recorded`() = runTest {
    coEvery { feedRepository.fetchFeed(FEED_A, any()) } coAnswers
        {
          CompletableDeferred<Result<Feed>>().await()
        }
    givenFeed(FEED_B, "Blog B")
    val run = launch { useCase(listOf(FEED_A, FEED_B)) }
    runCurrent()

    run.cancel()
    run.join()

    assertEquals(mapOf(FEED_B to "Blog B"), titleRepository.titles.value)
  }

  @Test
  fun `feeds are fetched in the normal mode so a cached copy is used`() = runTest {
    givenFeed(FEED_A, "Blog A")

    useCase(listOf(FEED_A))

    coVerify(exactly = 1) { feedRepository.fetchFeed(FEED_A, FeedFetchMode.Normal) }
  }

  @Test
  fun `feeds are fetched in parallel up to the concurrency limit`() = runTest {
    val urls = (1..10).map { "https://example.com/$it.xml" }
    var inFlight = 0
    var maxInFlight = 0
    coEvery { feedRepository.fetchFeed(any(), any()) } coAnswers
        {
          inFlight++
          maxInFlight = maxOf(maxInFlight, inFlight)
          delay(100)
          inFlight--
          Result.success(feed(firstArg(), "Title"))
        }

    useCase(urls)

    assertEquals(LoadFeedTimelineUseCaseImpl.MAX_CONCURRENT_FETCHES, maxInFlight)
    coVerify(exactly = urls.size) { feedRepository.fetchFeed(any(), any()) }
  }

  private fun givenFeed(feedUrl: String, title: String) {
    coEvery { feedRepository.fetchFeed(feedUrl, any()) } returns
        Result.success(feed(feedUrl, title))
  }

  private fun feed(feedUrl: String, title: String) =
      Feed(url = feedUrl, title = title, siteUrl = null, items = emptyList())

  private companion object {
    const val FEED_A = "https://a.example.com/feed.xml"
    const val FEED_B = "https://b.example.com/feed.xml"
  }
}
