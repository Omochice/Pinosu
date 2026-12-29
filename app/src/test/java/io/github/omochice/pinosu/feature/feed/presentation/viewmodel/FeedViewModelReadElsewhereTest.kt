package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.bookmark.domain.model.BookmarkDisplayMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTimeline
import io.github.omochice.pinosu.feature.feed.domain.model.feedItem
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedTimelineUseCase
import io.github.omochice.pinosu.feature.settings.domain.usecase.ObserveDisplayModeUseCase
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/**
 * What undoing a marking does to an item marked read on another screen, while the timeline still
 * shows it as unread because its reload has not published yet
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModelReadElsewhereTest {

  private val loadFeedTimeline = mockk<LoadFeedTimelineUseCase>()
  private val loadedItems = LoadedFeedItems()
  private val readItems = FakeReadItemRepository()
  private val readItemVisibility = FakeReadItemVisibilityRepository()
  private val observeDisplayMode = mockk<ObserveDisplayModeUseCase>()

  @BeforeTest
  fun setup() {
    Dispatchers.setMain(StandardTestDispatcher())
    every { observeDisplayMode() } returns MutableStateFlow(BookmarkDisplayMode.List)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM, THIRD_ITEM), emptyList()))
  }

  @AfterTest
  fun tearDown() {
    Dispatchers.resetMain()
  }

  /** A view model whose timeline of three unread items has loaded, after which [ITEM] was read */
  private suspend fun timelineUnawareOfItemRead(scope: TestScope): ScreenTimeline {
    val timeline =
        FeedViewModel(
                loadFeedTimeline = loadFeedTimeline,
                loadedItems = loadedItems,
                readItemStores = ReadItemStores(readItems, readItemVisibility),
                observeDisplayMode = observeDisplayMode,
            )
            .timeline
    scope.advanceUntilIdle()
    readItems.markRead(setOf(ITEM.key))
    return timeline
  }

  private fun shownIn(timeline: ScreenTimeline): List<FeedItem> =
      (timeline.uiState.value.contentIn(null) as FeedUiState.Content.Loaded).items

  private suspend fun assertItemStaysRead(timeline: ScreenTimeline) {
    assertEquals(setOf(ITEM.key), readItems.readItems(), "read before the marking")
    assertEquals(setOf(ITEM.key), timeline.uiState.value.readItems)
  }

  @Test
  fun `undoing a tab marking leaves the item read in place`() = runTest {
    val timeline = timelineUnawareOfItemRead(this)

    timeline.readActions.markTabRead()
    advanceUntilIdle()
    timeline.readActions.undoMarkRead(setOf(ITEM.key, OTHER_ITEM.key, THIRD_ITEM.key))
    advanceUntilIdle()

    assertItemStaysRead(timeline)
    assertEquals(listOf(ITEM, OTHER_ITEM, THIRD_ITEM), shownIn(timeline))
  }

  @Test
  fun `undoing the marking of the item leaves it read in place`() = runTest {
    val timeline = timelineUnawareOfItemRead(this)

    timeline.readActions.markRead(ITEM)
    advanceUntilIdle()
    timeline.readActions.undoMarkRead(setOf(ITEM.key))
    advanceUntilIdle()

    assertItemStaysRead(timeline)
    assertEquals(listOf(ITEM, OTHER_ITEM, THIRD_ITEM), shownIn(timeline))
  }

  @Test
  fun `an undo tapped before a tab marking is stored leaves the item read in place`() = runTest {
    val timeline = timelineUnawareOfItemRead(this)
    val stored = CompletableDeferred<Unit>()
    readItems.beforeStoring = stored
    timeline.readActions.markTabRead()
    runCurrent()

    timeline.readActions.undoMarkRead(setOf(ITEM.key, OTHER_ITEM.key, THIRD_ITEM.key))
    stored.complete(Unit)
    advanceUntilIdle()

    assertItemStaysRead(timeline)
    assertEquals(listOf(ITEM, OTHER_ITEM, THIRD_ITEM), shownIn(timeline))
  }

  @Test
  fun `an undo tapped before the marking of the item is stored leaves it read in place`() =
      runTest {
        val timeline = timelineUnawareOfItemRead(this)
        val stored = CompletableDeferred<Unit>()
        readItems.beforeStoring = stored
        timeline.readActions.markRead(ITEM)
        runCurrent()

        timeline.readActions.undoMarkRead(setOf(ITEM.key))
        stored.complete(Unit)
        advanceUntilIdle()

        assertItemStaysRead(timeline)
        assertEquals(listOf(ITEM, OTHER_ITEM, THIRD_ITEM), shownIn(timeline))
      }

  private companion object {
    val ITEM = feedItem(publishedAt = Instant.parse("2026-01-03T00:00:00Z"))
    val OTHER_ITEM =
        ITEM.copy(
            id = "2",
            title = "Second",
            link = "https://a.example/2",
            publishedAt = Instant.parse("2026-01-02T00:00:00Z"),
        )
    val THIRD_ITEM =
        ITEM.copy(
            id = "3",
            title = "Third",
            link = "https://a.example/3",
            publishedAt = Instant.parse("2026-01-01T00:00:00Z"),
        )
  }
}
