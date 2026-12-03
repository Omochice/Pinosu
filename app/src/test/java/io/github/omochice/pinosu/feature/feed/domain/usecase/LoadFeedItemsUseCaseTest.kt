package io.github.omochice.pinosu.feature.feed.domain.usecase

import io.github.omochice.pinosu.feature.feed.domain.model.Feed
import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.model.feedItem
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class LoadFeedItemsUseCaseTest {

  private val feedRepository = mockk<FeedRepository>()
  private val useCase: LoadFeedItemsUseCase = LoadFeedItemsUseCaseImpl(feedRepository)

  private fun feedCarries(vararg items: FeedItem) {
    coEvery { feedRepository.fetchFeed(FEED_URL, any()) } returns
        Result.success(Feed(url = FEED_URL, title = "A", siteUrl = null, items = items.toList()))
  }

  @Test
  fun `the items of the feed are given newest first, followed by the undated ones`() = runTest {
    feedCarries(UNDATED, OLDER, NEWER)

    val items = useCase(FEED_URL, FeedFetchMode.Normal)

    assertEquals(Result.success(listOf(NEWER, OLDER, UNDATED)), items)
  }

  @Test
  fun `the feed is asked for as told`() = runTest {
    feedCarries(NEWER)

    useCase(FEED_URL, FeedFetchMode.Revalidate)

    coVerify { feedRepository.fetchFeed(FEED_URL, FeedFetchMode.Revalidate) }
  }

  @Test
  fun `a feed that cannot be fetched is a failure`() = runTest {
    val error = IOException("unreachable")
    coEvery { feedRepository.fetchFeed(FEED_URL, any()) } returns Result.failure(error)

    val items = useCase(FEED_URL, FeedFetchMode.Normal)

    assertEquals(Result.failure(error), items)
  }

  private companion object {
    const val FEED_URL = "https://a.example/feed"
    val OLDER = feedItem(id = "older", publishedAt = Instant.parse("2026-01-01T00:00:00Z"))
    val NEWER = feedItem(id = "newer", publishedAt = Instant.parse("2026-01-02T00:00:00Z"))
    val UNDATED = feedItem(id = "undated")
  }
}
