package io.github.omochice.pinosu.feature.feed.domain.usecase

import io.github.omochice.pinosu.feature.feed.domain.model.Feed
import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.model.error.ReadItemsNotStoredException
import io.github.omochice.pinosu.feature.feed.domain.model.feedItem
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedRepository
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FakeReadItemRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class MarkFeedReadUseCaseTest {

  private val feedRepository = mockk<FeedRepository>()
  private val readItems = FakeReadItemRepository()
  private val useCase: MarkFeedReadUseCase = MarkFeedReadUseCaseImpl(feedRepository, readItems)

  private fun feedCarries(vararg items: FeedItem) {
    coEvery { feedRepository.fetchFeed(FEED_URL, any()) } returns
        Result.success(Feed(url = FEED_URL, title = "A", siteUrl = null, items = items.toList()))
  }

  @Test
  fun `every item the feed carries is marked read and reported`() = runTest {
    feedCarries(ITEM, OTHER_ITEM)

    val marked = useCase.mark(FEED_URL)

    assertEquals(Result.success(setOf(ITEM.key, OTHER_ITEM.key)), marked)
    assertEquals(setOf(ITEM.key, OTHER_ITEM.key), readItems.readItems())
  }

  @Test
  fun `only the items of that feed are marked`() = runTest {
    readItems.markRead(READ_ELSEWHERE.key)
    feedCarries(ITEM)

    useCase.mark(FEED_URL)

    assertEquals(setOf(READ_ELSEWHERE.key, ITEM.key), readItems.readItems())
  }

  @Test
  fun `an item that was read already is not reported as marked`() = runTest {
    readItems.markRead(ITEM.key)
    feedCarries(ITEM, OTHER_ITEM)

    val marked = useCase.mark(FEED_URL)

    assertEquals(Result.success(setOf(OTHER_ITEM.key)), marked)
  }

  @Test
  fun `a feed whose items are all read reports nothing marked`() = runTest {
    readItems.markRead(ITEM.key)
    feedCarries(ITEM)

    assertEquals(Result.success(emptySet()), useCase.mark(FEED_URL))
  }

  @Test
  fun `the feed is fetched trusting a copy its server says is current`() = runTest {
    feedCarries(ITEM)

    useCase.mark(FEED_URL)

    coVerify(exactly = 1) { feedRepository.fetchFeed(FEED_URL, FeedFetchMode.Normal) }
  }

  @Test
  fun `a feed that cannot be fetched marks nothing and reports why`() = runTest {
    val failure = IOException("timeout")
    readItems.markRead(READ_ELSEWHERE.key)
    coEvery { feedRepository.fetchFeed(FEED_URL, any()) } returns Result.failure(failure)

    val marked = useCase.mark(FEED_URL)

    assertEquals(failure, marked.exceptionOrNull())
    assertEquals(setOf(READ_ELSEWHERE.key), readItems.readItems())
  }

  @Test
  fun `a marking the device could not store is reported as not stored`() = runTest {
    feedCarries(ITEM)
    readItems.failsToStore = true

    val marked = useCase.mark(FEED_URL)

    assertTrue(marked.exceptionOrNull() is ReadItemsNotStoredException, "was $marked")
    assertEquals(emptySet(), readItems.readItems())
  }

  @Test
  fun `an undo the device could not store is reported as not stored`() = runTest {
    feedCarries(ITEM)
    val marked = useCase.mark(FEED_URL).getOrThrow()
    readItems.failsToStore = true

    val undone = useCase.undo(marked)

    assertTrue(undone.exceptionOrNull() is ReadItemsNotStoredException, "was $undone")
    assertEquals(setOf(ITEM.key), readItems.readItems())
  }

  @Test
  fun `an undo that is stored reports success`() = runTest {
    feedCarries(ITEM)
    val marked = useCase.mark(FEED_URL).getOrThrow()

    assertEquals(Result.success(Unit), useCase.undo(marked))
  }

  @Test
  fun `undoing takes back the reported items and leaves the ones read before`() = runTest {
    readItems.markRead(ITEM.key)
    feedCarries(ITEM, OTHER_ITEM)
    val marked = useCase.mark(FEED_URL).getOrThrow()

    useCase.undo(marked)

    assertEquals(setOf(ITEM.key), readItems.readItems())
  }

  private companion object {
    const val FEED_URL = "https://a.example/feed"
    val ITEM = feedItem(id = "1", feedUrl = FEED_URL)
    val OTHER_ITEM = feedItem(id = "2", feedUrl = FEED_URL)
    val READ_ELSEWHERE = feedItem(id = "1", feedUrl = "https://b.example/feed")
  }
}
