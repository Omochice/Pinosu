package io.github.omochice.pinosu.feature.feed.domain.usecase

import io.github.omochice.pinosu.feature.feed.domain.model.Feed
import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTitle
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
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class LoadFeedTitlesUseCaseTest {

  private lateinit var feedRepository: FeedRepository
  private lateinit var titleRepository: FakeFeedTitleRepository
  private lateinit var useCase: LoadFeedTitlesUseCase

  @BeforeTest
  fun setup() {
    feedRepository = mockk()
    titleRepository = FakeFeedTitleRepository()
    useCase = LoadFeedTitlesUseCaseImpl(feedRepository, titleRepository)
  }

  @Test
  fun `the title of each feed is emitted with its url`() = runTest {
    givenFeed(FEED_A, "Blog A")
    givenFeed(FEED_B, "Blog B")

    val titles = useCase(listOf(FEED_A, FEED_B)).toList().flatten()

    assertEquals(setOf(FeedTitle(FEED_A, "Blog A"), FeedTitle(FEED_B, "Blog B")), titles.toSet())
  }

  @Test
  fun `a title is emitted as soon as its feed arrives`() = runTest {
    val slow = CompletableDeferred<Result<Feed>>()
    coEvery { feedRepository.fetchFeed(FEED_A, any()) } coAnswers { slow.await() }
    givenFeed(FEED_B, "Blog B")
    val titles = mutableListOf<List<FeedTitle>>()

    val collection = launch { useCase(listOf(FEED_A, FEED_B)).collect { titles.add(it) } }
    runCurrent()

    assertEquals(listOf(listOf(FeedTitle(FEED_B, "Blog B"))), titles)
    slow.complete(Result.success(feed(FEED_A, "Blog A")))
    collection.join()
    assertEquals(
        listOf(listOf(FeedTitle(FEED_B, "Blog B")), listOf(FeedTitle(FEED_A, "Blog A"))),
        titles,
    )
  }

  @Test
  fun `titles are trimmed`() = runTest {
    givenFeed(FEED_A, "  Blog A\n")

    val titles = useCase(listOf(FEED_A)).toList().flatten()

    assertEquals(listOf(FeedTitle(FEED_A, "Blog A")), titles)
  }

  @Test
  fun `a feed without a title is skipped`() = runTest {
    givenFeed(FEED_A, " ")
    givenFeed(FEED_B, "Blog B")

    val titles = useCase(listOf(FEED_A, FEED_B)).toList().flatten()

    assertEquals(listOf(FeedTitle(FEED_B, "Blog B")), titles)
  }

  @Test
  fun `a feed that cannot be fetched is skipped`() = runTest {
    coEvery { feedRepository.fetchFeed(FEED_A, any()) } returns Result.failure(IOException())
    givenFeed(FEED_B, "Blog B")

    val titles = useCase(listOf(FEED_A, FEED_B)).toList().flatten()

    assertEquals(listOf(FeedTitle(FEED_B, "Blog B")), titles)
  }

  @Test
  fun `feeds are fetched in the normal mode so a cached copy is used`() = runTest {
    givenFeed(FEED_A, "Blog A")

    useCase(listOf(FEED_A)).toList()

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

    useCase(urls).toList()

    assertEquals(LoadFeedTimelineUseCaseImpl.MAX_CONCURRENT_FETCHES, maxInFlight)
    coVerify(exactly = urls.size) { feedRepository.fetchFeed(any(), any()) }
  }

  @Test
  fun `a stored title is emitted without fetching its feed`() = runTest {
    titleRepository.titles[FEED_A] = "Blog A"

    val titles = useCase(listOf(FEED_A)).toList().flatten()

    assertEquals(listOf(FeedTitle(FEED_A, "Blog A")), titles)
    coVerify(exactly = 0) { feedRepository.fetchFeed(any(), any()) }
  }

  @Test
  fun `stored titles are emitted before any feed arrives`() = runTest {
    titleRepository.titles[FEED_A] = "Blog A"
    coEvery { feedRepository.fetchFeed(FEED_B, any()) } coAnswers
        {
          CompletableDeferred<Result<Feed>>().await()
        }
    val titles = mutableListOf<List<FeedTitle>>()

    val collection = launch { useCase(listOf(FEED_A, FEED_B)).collect { titles.add(it) } }
    runCurrent()

    assertEquals(listOf(listOf(FeedTitle(FEED_A, "Blog A"))), titles)
    collection.cancel()
  }

  @Test
  fun `only the feeds without a stored title are fetched`() = runTest {
    titleRepository.titles[FEED_A] = "Blog A"
    givenFeed(FEED_B, "Blog B")

    val titles = useCase(listOf(FEED_A, FEED_B)).toList().flatten()

    assertEquals(listOf(FeedTitle(FEED_A, "Blog A"), FeedTitle(FEED_B, "Blog B")), titles)
    coVerify(exactly = 0) { feedRepository.fetchFeed(FEED_A, any()) }
  }

  @Test
  fun `stored titles are emitted together in one emission`() = runTest {
    titleRepository.titles[FEED_A] = "Blog A"
    titleRepository.titles[FEED_B] = "Blog B"

    val emissions = useCase(listOf(FEED_A, FEED_B)).toList()

    assertEquals(
        listOf(listOf(FeedTitle(FEED_A, "Blog A"), FeedTitle(FEED_B, "Blog B"))),
        emissions,
    )
  }

  @Test
  fun `nothing is emitted for stored titles when none is stored`() = runTest {
    coEvery { feedRepository.fetchFeed(FEED_A, any()) } returns Result.failure(IOException())

    val emissions = useCase(listOf(FEED_A)).toList()

    assertEquals(emptyList(), emissions)
  }

  @Test
  fun `a fetched title is stored`() = runTest {
    givenFeed(FEED_A, "  Blog A\n")

    useCase(listOf(FEED_A)).toList()

    assertEquals(mapOf(FEED_A to "Blog A"), titleRepository.titles)
  }

  @Test
  fun `a feed that cannot be fetched or has no title stores nothing`() = runTest {
    coEvery { feedRepository.fetchFeed(FEED_A, any()) } returns Result.failure(IOException())
    givenFeed(FEED_B, " ")

    useCase(listOf(FEED_A, FEED_B)).toList()

    assertEquals(emptyMap(), titleRepository.titles)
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
