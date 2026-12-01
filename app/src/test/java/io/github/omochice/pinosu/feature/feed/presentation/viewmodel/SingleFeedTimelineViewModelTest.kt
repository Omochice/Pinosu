package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.core.navigation.SingleFeedTimeline
import io.github.omochice.pinosu.feature.bookmark.domain.model.BookmarkDisplayMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTitle
import io.github.omochice.pinosu.feature.feed.domain.model.feedItem
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedItemsUseCase
import io.github.omochice.pinosu.feature.feed.domain.usecase.ObserveFeedTitlesUseCase
import io.github.omochice.pinosu.feature.settings.domain.usecase.ObserveDisplayModeUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/** The timeline of one subscribed feed */
@OptIn(ExperimentalCoroutinesApi::class)
class SingleFeedTimelineViewModelTest {

  private val loadFeedItems = mockk<LoadFeedItemsUseCase>()
  private val loadedItems = LoadedFeedItems()
  private val readItems = FakeReadItemRepository()
  private val readItemVisibility = FakeReadItemVisibilityRepository()
  private val displayMode = MutableStateFlow(BookmarkDisplayMode.List)
  private val observeDisplayMode = mockk<ObserveDisplayModeUseCase>()
  private val feedTitles = MutableStateFlow<List<FeedTitle>>(emptyList())
  private val observeFeedTitles = mockk<ObserveFeedTitlesUseCase>()

  @BeforeTest
  fun setup() {
    Dispatchers.setMain(StandardTestDispatcher())
    every { observeDisplayMode() } returns displayMode
    every { observeFeedTitles() } returns feedTitles
  }

  @AfterTest
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun feedCarries(vararg items: FeedItem) {
    coEvery { loadFeedItems(FEED_URL, any()) } returns Result.success(items.toList())
  }

  private fun createViewModel() =
      SingleFeedTimelineViewModel(
          SingleFeedTimeline(feedUrl = FEED_URL),
          loadFeedItems,
          loadedItems,
          ReadItemStores(readItems, readItemVisibility),
          observeDisplayMode,
          observeFeedTitles,
      )

  private fun shownIn(viewModel: SingleFeedTimelineViewModel): List<FeedItem> =
      (viewModel.uiState.value.contentIn(null) as FeedUiState.Content.Loaded).items

  @Test
  fun `shows the items of the feed`() = runTest {
    feedCarries(ITEM, OTHER_ITEM)

    val viewModel = createViewModel()
    advanceUntilIdle()

    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(viewModel))
  }

  @Test
  fun `asks for the feed as the timeline does when it opens`() = runTest {
    feedCarries(ITEM)

    createViewModel()
    advanceUntilIdle()

    coVerify { loadFeedItems(FEED_URL, FeedFetchMode.Normal) }
  }

  @Test
  fun `pull to refresh asks the server whether the kept copy is still current`() = runTest {
    feedCarries(ITEM)
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.refresh()
    advanceUntilIdle()

    coVerify { loadFeedItems(FEED_URL, FeedFetchMode.Revalidate) }
    assertFalse(viewModel.uiState.value.isRefreshing)
  }

  @Test
  fun `a feed that cannot be fetched is an error`() = runTest {
    coEvery { loadFeedItems(FEED_URL, any()) } returns Result.failure(IOException("unreachable"))

    val viewModel = createViewModel()
    advanceUntilIdle()

    assertIs<FeedUiState.Content.Error>(viewModel.uiState.value.content)
  }

  @Test
  fun `a feed without items has nothing to show`() = runTest {
    feedCarries()

    val viewModel = createViewModel()
    advanceUntilIdle()

    assertEquals(FeedUiState.Content.Empty, viewModel.uiState.value.content)
  }

  @Test
  fun `lays the items out as the shared display mode says`() = runTest {
    feedCarries(ITEM)
    displayMode.value = BookmarkDisplayMode.Grid

    val viewModel = createViewModel()
    advanceUntilIdle()

    assertEquals(BookmarkDisplayMode.Grid, viewModel.uiState.value.displayMode)
  }

  @Test
  fun `items read before the screen opened are hidden`() = runTest {
    readItems.markRead(ITEM.key)
    feedCarries(ITEM, OTHER_ITEM)

    val viewModel = createViewModel()
    advanceUntilIdle()

    assertEquals(listOf(OTHER_ITEM), shownIn(viewModel))
  }

  @Test
  fun `read items are shown when the remembered choice shows them`() = runTest {
    readItemVisibility.setShowsReadItems(true)
    readItems.markRead(ITEM.key)
    feedCarries(ITEM, OTHER_ITEM)

    val viewModel = createViewModel()
    advanceUntilIdle()

    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(viewModel))
  }

  @Test
  fun `switching to show read items is remembered for every timeline`() = runTest {
    feedCarries(ITEM)
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.readActions.toggleReadItems()

    assertTrue(readItemVisibility.showsReadItems.value)
    assertTrue(viewModel.uiState.value.showsReadItems)
  }

  @Test
  fun `the screen is titled with the title recorded for the feed`() = runTest {
    feedCarries(ITEM)
    feedTitles.value = listOf(FeedTitle("https://b.example/feed", "B"), FeedTitle(FEED_URL, "A"))

    val viewModel = createViewModel()
    advanceUntilIdle()

    assertEquals("A", viewModel.title.value)
  }

  @Test
  fun `a feed without a recorded title is titled with its url`() = runTest {
    feedCarries(ITEM)
    feedTitles.value = listOf(FeedTitle(FEED_URL, null))

    val viewModel = createViewModel()
    advanceUntilIdle()

    assertEquals(FEED_URL, viewModel.title.value)
  }

  @Test
  fun `the title follows a title recorded after the screen opened`() = runTest {
    feedCarries(ITEM)
    val viewModel = createViewModel()
    advanceUntilIdle()

    feedTitles.value = listOf(FeedTitle(FEED_URL, "Renamed"))
    advanceUntilIdle()

    assertEquals("Renamed", viewModel.title.value)
  }

  @Test
  fun `the reader can open the items of the feed`() = runTest {
    feedCarries(ITEM)

    createViewModel()
    advanceUntilIdle()

    assertEquals(ITEM, loadedItems.find(ITEM.feedUrl, ITEM.id))
  }

  @Test
  fun `loading the feed forgets no read item of the other feeds`() = runTest {
    feedCarries(ITEM)

    createViewModel()
    advanceUntilIdle()

    assertTrue(readItems.timelines.isEmpty())
  }

  @Test
  fun `an opened item is stored as read`() = runTest {
    feedCarries(ITEM, OTHER_ITEM)
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.readActions.markOpened(ITEM)
    advanceUntilIdle()

    assertEquals(setOf(ITEM.key), readItems.readItems())
    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(viewModel), "stays until the next load")
  }

  @Test
  fun `an item marked read leaves the screen and comes back when undone`() = runTest {
    feedCarries(ITEM, OTHER_ITEM)
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.readActions.markRead(ITEM)
    advanceUntilIdle()
    assertEquals(listOf(OTHER_ITEM), shownIn(viewModel))
    assertEquals(setOf(ITEM.key), readItems.readItems())

    viewModel.readActions.undoMarkRead(setOf(ITEM.key))
    advanceUntilIdle()

    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(viewModel))
    assertEquals(emptySet(), readItems.readItems())
  }

  @Test
  fun `marking every unread item read marks each item shown`() = runTest {
    feedCarries(ITEM, OTHER_ITEM)
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.readActions.markTabRead()
    advanceUntilIdle()

    assertEquals(setOf(ITEM.key, OTHER_ITEM.key), readItems.readItems())
    assertEquals(setOf(ITEM.key, OTHER_ITEM.key), viewModel.uiState.value.undoableRead)
    assertIs<FeedUiState.Content.AllRead>(viewModel.uiState.value.contentIn(null))
  }

  @Test
  fun `undoing marking every item read leaves an item read elsewhere read`() = runTest {
    feedCarries(ITEM, OTHER_ITEM)
    val viewModel = createViewModel()
    advanceUntilIdle()
    readItems.markRead(OTHER_ITEM.key)

    viewModel.readActions.markTabRead()
    advanceUntilIdle()
    viewModel.readActions.undoMarkRead(setOf(ITEM.key, OTHER_ITEM.key))
    advanceUntilIdle()

    assertEquals(setOf(OTHER_ITEM.key), readItems.readItems())
  }

  @Test
  fun `the screen has changed nothing the timeline shows after it loads`() = runTest {
    feedCarries(ITEM)
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.refresh()
    advanceUntilIdle()

    assertFalse(viewModel.hasChangedReadItems.value)
  }

  @Test
  fun `opening an item changes what the timeline shows`() = runTest {
    feedCarries(ITEM)
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.readActions.markOpened(ITEM)

    assertTrue(viewModel.hasChangedReadItems.value)
  }

  @Test
  fun `marking an item read changes what the timeline shows`() = runTest {
    feedCarries(ITEM)
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.readActions.markRead(ITEM)

    assertTrue(viewModel.hasChangedReadItems.value)
  }

  @Test
  fun `marking every item read changes what the timeline shows`() = runTest {
    feedCarries(ITEM)
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.readActions.markTabRead()

    assertTrue(viewModel.hasChangedReadItems.value)
  }

  @Test
  fun `switching whether read items are shown leaves the timeline nothing to reload`() = runTest {
    feedCarries(ITEM)
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.readActions.toggleReadItems()

    assertFalse(viewModel.hasChangedReadItems.value)
  }

  private companion object {
    const val FEED_URL = "https://a.example/feed"
    val ITEM = feedItem(id = "1", publishedAt = Instant.parse("2026-01-02T00:00:00Z"))
    val OTHER_ITEM = feedItem(id = "2", publishedAt = Instant.parse("2026-01-01T00:00:00Z"))
  }
}
