package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.bookmark.domain.model.BookmarkDisplayMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTimeline
import io.github.omochice.pinosu.feature.feed.domain.model.feedItem
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedTimelineUseCase
import io.github.omochice.pinosu.feature.settings.domain.usecase.ObserveDisplayModeUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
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

/** When the timeline answers what the user does to the read items, whatever the store is doing */
@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModelReadTimingTest {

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

  /** A view model whose timeline of three unread items has loaded */
  private fun TestScope.loadedTimeline(): ScreenTimeline {
    val timeline =
        FeedViewModel(
                loadFeedTimeline = loadFeedTimeline,
                loadedItems = loadedItems,
                readItemStores = ReadItemStores(readItems, readItemVisibility),
                observeDisplayMode = observeDisplayMode,
            )
            .timeline
    advanceUntilIdle()
    return timeline
  }

  private fun shownIn(timeline: ScreenTimeline): List<FeedItem> =
      (timeline.uiState.value.contentIn(null) as FeedUiState.Content.Loaded).items

  @Test
  fun `an item marked read is shown as read at the tap`() = runTest {
    val timeline = loadedTimeline()

    timeline.readActions.markRead(ITEM)

    assertEquals(setOf(ITEM.key), timeline.uiState.value.readItems)
    assertEquals(setOf(ITEM.key), timeline.uiState.value.undoableRead)
  }

  @Test
  fun `an opened item is shown as read at the tap`() = runTest {
    val timeline = loadedTimeline()

    timeline.readActions.markOpened(ITEM)

    assertEquals(setOf(ITEM.key), timeline.uiState.value.readItems)
  }

  @Test
  fun `an item marked read is shown as read while an earlier marking is being stored`() = runTest {
    val timeline = loadedTimeline()
    val stored = CompletableDeferred<Unit>()
    readItems.beforeStoring = stored
    timeline.readActions.markRead(ITEM)
    runCurrent()

    timeline.readActions.markRead(OTHER_ITEM)

    assertEquals(setOf(ITEM.key, OTHER_ITEM.key), timeline.uiState.value.readItems)
    assertEquals(setOf(OTHER_ITEM.key), timeline.uiState.value.undoableRead)
    assertEquals(emptySet(), readItems.readItems(), "nothing is stored yet")

    stored.complete(Unit)
    advanceUntilIdle()

    assertEquals(setOf(ITEM.key, OTHER_ITEM.key), readItems.readItems())
    assertEquals(listOf(ITEM, OTHER_ITEM, THIRD_ITEM), shownIn(timeline))
  }

  @Test
  fun `an item marked read while a refresh reads the store is hidden once the refresh ends`() =
      runTest {
        val timeline = loadedTimeline()
        val answered = CompletableDeferred<Unit>()
        readItems.beforeAnswering = answered
        timeline.refresh()
        runCurrent()

        timeline.readActions.markRead(ITEM)

        assertEquals(listOf(ITEM, OTHER_ITEM, THIRD_ITEM), shownIn(timeline))

        answered.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf(OTHER_ITEM, THIRD_ITEM), shownIn(timeline))
        assertEquals(setOf(ITEM.key), timeline.uiState.value.readItems)
        assertEquals(setOf(ITEM.key), readItems.readItems())
        assertFalse(timeline.uiState.value.isRefreshing)
      }

  @Test
  fun `a marking undone while a refresh reads the store comes back at once and stays`() = runTest {
    val timeline = loadedTimeline()
    timeline.readActions.markRead(ITEM)
    advanceUntilIdle()
    val answered = CompletableDeferred<Unit>()
    readItems.beforeAnswering = answered
    timeline.refresh()
    runCurrent()

    timeline.readActions.undoMarkRead(setOf(ITEM.key))

    assertEquals(listOf(ITEM, OTHER_ITEM, THIRD_ITEM), shownIn(timeline))

    answered.complete(Unit)
    advanceUntilIdle()

    assertEquals(listOf(ITEM, OTHER_ITEM, THIRD_ITEM), shownIn(timeline))
    assertEquals(emptySet(), timeline.uiState.value.readItems)
    assertEquals(emptySet(), readItems.readItems())
  }

  @Test
  fun `changes made in a row are stored in the order they were made`() = runTest {
    val timeline = loadedTimeline()

    timeline.readActions.markRead(ITEM)
    timeline.readActions.undoMarkRead(setOf(ITEM.key))
    timeline.readActions.markRead(OTHER_ITEM)
    timeline.readActions.undoMarkRead(setOf(OTHER_ITEM.key))
    timeline.readActions.markRead(OTHER_ITEM)
    advanceUntilIdle()

    assertEquals(setOf(OTHER_ITEM.key), readItems.readItems())
    assertEquals(setOf(OTHER_ITEM.key), timeline.uiState.value.readItems)
  }

  @Test
  fun `an undo tapped on the offer that is showing is carried out`() = runTest {
    val timeline = loadedTimeline()
    timeline.readActions.markRead(ITEM)
    advanceUntilIdle()
    val stored = CompletableDeferred<Unit>()
    readItems.beforeStoring = stored
    timeline.readActions.markOpened(THIRD_ITEM)
    runCurrent()
    timeline.readActions.markRead(OTHER_ITEM)

    val offered = timeline.uiState.value.undoableRead.single()
    timeline.readActions.undoMarkRead(setOf(offered))
    stored.complete(Unit)
    advanceUntilIdle()

    assertTrue(offered !in timeline.uiState.value.readItems, "the undo of $offered was dropped")
    assertTrue(offered !in readItems.readItems(), "the undo of $offered was not stored")
  }

  @Test
  fun `choosing to show read items takes effect at the tap`() = runTest {
    readItems.markRead(ITEM.key)
    val timeline = loadedTimeline()

    timeline.readActions.showReadItems(true)

    assertTrue(timeline.uiState.value.areReadItemsShown)
    assertEquals(listOf(ITEM, OTHER_ITEM, THIRD_ITEM), shownIn(timeline))
  }

  @Test
  fun `two taps on the switch leave read items hidden as they were`() = runTest {
    val timeline = loadedTimeline()

    timeline.readActions.toggleReadItems()
    timeline.readActions.toggleReadItems()

    assertFalse(timeline.uiState.value.areReadItemsShown)
    assertFalse(readItemVisibility.showsReadItems.value)
  }

  @Test
  fun `an item opened right after hiding read items stays until the next load`() = runTest {
    readItemVisibility.setShowsReadItems(true)
    val timeline = loadedTimeline()

    timeline.readActions.showReadItems(false)
    timeline.readActions.markOpened(ITEM)
    advanceUntilIdle()

    assertEquals(listOf(ITEM, OTHER_ITEM, THIRD_ITEM), shownIn(timeline))
  }

  @Test
  fun `a tap on the switch shows read items and is remembered`() = runTest {
    readItems.markRead(ITEM.key)
    val timeline = loadedTimeline()

    timeline.readActions.toggleReadItems()

    assertTrue(timeline.uiState.value.areReadItemsShown)
    assertTrue(readItemVisibility.showsReadItems.value, "the choice outlives the screen")
    assertEquals(listOf(ITEM, OTHER_ITEM, THIRD_ITEM), shownIn(timeline))
  }

  @Test
  fun `a tap on the switch takes effect while a marking is being stored`() = runTest {
    val timeline = loadedTimeline()
    readItems.beforeStoring = CompletableDeferred()
    timeline.readActions.markOpened(ITEM)
    runCurrent()

    timeline.readActions.toggleReadItems()

    assertTrue(timeline.uiState.value.areReadItemsShown)
  }

  @Test
  fun `opening the item whose marking is on offer ends the offer`() = runTest {
    readItemVisibility.setShowsReadItems(true)
    val timeline = loadedTimeline()
    timeline.readActions.markRead(ITEM)
    advanceUntilIdle()

    timeline.readActions.markOpened(ITEM)
    advanceUntilIdle()

    assertEquals(emptySet(), timeline.uiState.value.undoableRead)

    timeline.readActions.undoMarkRead(setOf(ITEM.key))
    advanceUntilIdle()

    assertEquals(setOf(ITEM.key), timeline.uiState.value.readItems, "an article just read")
    assertEquals(setOf(ITEM.key), readItems.readItems())
  }

  @Test
  fun `opening another item keeps the offer to undo`() = runTest {
    readItemVisibility.setShowsReadItems(true)
    val timeline = loadedTimeline()
    timeline.readActions.markRead(ITEM)
    advanceUntilIdle()

    timeline.readActions.markOpened(OTHER_ITEM)
    advanceUntilIdle()

    assertEquals(setOf(ITEM.key), timeline.uiState.value.undoableRead)
  }

  @Test
  fun `opening an item of a tab marking keeps the rest of the marking on offer`() = runTest {
    val timeline = loadedTimeline()
    timeline.readActions.markTabRead()
    advanceUntilIdle()

    timeline.readActions.markOpened(ITEM)
    advanceUntilIdle()

    assertEquals(setOf(OTHER_ITEM.key, THIRD_ITEM.key), timeline.uiState.value.undoableRead)

    timeline.readActions.undoMarkRead(setOf(OTHER_ITEM.key, THIRD_ITEM.key))
    advanceUntilIdle()

    assertEquals(setOf(ITEM.key), timeline.uiState.value.readItems, "an article just read")
    assertEquals(setOf(ITEM.key), readItems.readItems())
  }

  @Test
  fun `an undo from the snackbar shown before an item was opened leaves that item read`() =
      runTest {
        val timeline = loadedTimeline()
        timeline.readActions.markTabRead()
        advanceUntilIdle()
        timeline.readActions.markOpened(ITEM)

        timeline.readActions.undoMarkRead(setOf(ITEM.key, OTHER_ITEM.key, THIRD_ITEM.key))
        advanceUntilIdle()

        assertEquals(setOf(ITEM.key), timeline.uiState.value.readItems)
        assertEquals(setOf(ITEM.key), readItems.readItems())
        assertEquals(emptySet(), timeline.uiState.value.undoableRead)
      }

  @Test
  fun `the snackbar shown before an item was opened still ends the offer when it goes`() = runTest {
    val timeline = loadedTimeline()
    timeline.readActions.markTabRead()
    advanceUntilIdle()
    timeline.readActions.markOpened(ITEM)

    timeline.readActions.dismissUndo(setOf(ITEM.key, OTHER_ITEM.key, THIRD_ITEM.key))

    assertEquals(emptySet(), timeline.uiState.value.undoableRead)
  }

  @Test
  fun `items marked read from another screen are hidden once the timeline is told to reload`() =
      runTest {
        val timeline = loadedTimeline()
        readItems.markRead(setOf(ITEM.key, OTHER_ITEM.key))

        timeline.reloadAfterOutsideChange()
        advanceUntilIdle()

        assertEquals(listOf(THIRD_ITEM), shownIn(timeline))
        assertEquals(setOf(ITEM.key, OTHER_ITEM.key), timeline.uiState.value.readItems)
      }

  @Test
  fun `a marking undone from another screen shows its items again after the reload`() = runTest {
    readItems.markRead(setOf(ITEM.key, OTHER_ITEM.key))
    val timeline = loadedTimeline()
    readItems.markUnread(setOf(OTHER_ITEM.key))

    timeline.reloadAfterOutsideChange()
    advanceUntilIdle()

    assertEquals(listOf(OTHER_ITEM, THIRD_ITEM), shownIn(timeline))
  }

  @Test
  fun `items marked read on another screen are hidden once re-read, without fetching any feed`() =
      runTest {
        val timeline = loadedTimeline()
        readItems.markRead(setOf(ITEM.key, OTHER_ITEM.key))

        timeline.rereadReadItems()
        advanceUntilIdle()

        assertEquals(listOf(THIRD_ITEM), shownIn(timeline))
        assertEquals(setOf(ITEM.key, OTHER_ITEM.key), timeline.uiState.value.readItems)
        coVerify(exactly = 1) { loadFeedTimeline(any()) }
      }

  @Test
  fun `a marking undone on another screen shows its items again once re-read, without fetching`() =
      runTest {
        readItems.markRead(setOf(ITEM.key, OTHER_ITEM.key))
        val timeline = loadedTimeline()
        readItems.markUnread(setOf(OTHER_ITEM.key))

        timeline.rereadReadItems()
        advanceUntilIdle()

        assertEquals(listOf(OTHER_ITEM, THIRD_ITEM), shownIn(timeline))
        coVerify(exactly = 1) { loadFeedTimeline(any()) }
      }

  @Test
  fun `the reader still opens the items on screen while a reload reads the store`() = runTest {
    val timeline = loadedTimeline()
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(OTHER_ITEM), emptyList()))
    val answered = CompletableDeferred<Unit>()
    readItems.beforeAnswering = answered

    timeline.refresh()
    runCurrent()

    assertEquals(listOf(ITEM, OTHER_ITEM, THIRD_ITEM), shownIn(timeline), "still on screen")
    assertEquals(ITEM, loadedItems.find(ITEM.feedUrl, ITEM.id), "so it can still be opened")

    answered.complete(Unit)
    advanceUntilIdle()

    assertEquals(listOf(OTHER_ITEM), shownIn(timeline))
    assertNull(loadedItems.find(ITEM.feedUrl, ITEM.id), "gone with the timeline that held it")
    assertEquals(OTHER_ITEM, loadedItems.find(OTHER_ITEM.feedUrl, OTHER_ITEM.id))
  }

  @Test
  fun `a tab marked read shows its items as read at the tap, before the device has stored it`() =
      runTest {
        val timeline = loadedTimeline()
        val stored = CompletableDeferred<Unit>()
        readItems.beforeStoring = stored

        timeline.readActions.markTabRead()
        runCurrent()

        assertEquals(listOf(ITEM, OTHER_ITEM, THIRD_ITEM), shownIn(timeline))
        assertEquals(
            setOf(ITEM.key, OTHER_ITEM.key, THIRD_ITEM.key),
            timeline.uiState.value.readItems,
        )
        assertEquals(emptySet(), readItems.readItems(), "nothing is stored yet")

        stored.complete(Unit)
        advanceUntilIdle()

        assertEquals(setOf(ITEM.key, OTHER_ITEM.key, THIRD_ITEM.key), readItems.readItems())
      }

  @Test
  fun `a refresh reading the store when a tab is marked read hides its items`() = runTest {
    val timeline = loadedTimeline()
    val answered = CompletableDeferred<Unit>()
    readItems.beforeAnswering = answered
    timeline.refresh()
    runCurrent()

    timeline.readActions.markTabRead()
    answered.complete(Unit)
    advanceUntilIdle()

    assertEquals(ALL_READ, timeline.uiState.value.contentIn(null))
    assertEquals(setOf(ITEM.key, OTHER_ITEM.key, THIRD_ITEM.key), readItems.readItems())
    assertFalse(timeline.uiState.value.isRefreshing)
  }

  @Test
  fun `a refresh that ends while a tab marking is being stored hides its items`() = runTest {
    val timeline = loadedTimeline()
    val stored = CompletableDeferred<Unit>()
    readItems.beforeStoring = stored

    timeline.readActions.markTabRead()
    runCurrent()
    timeline.refresh()
    runCurrent()
    stored.complete(Unit)
    advanceUntilIdle()

    val state = timeline.uiState.value
    assertEquals(ALL_READ, state.contentIn(null))
    assertEquals(setOf(ITEM.key, OTHER_ITEM.key, THIRD_ITEM.key), state.readItems)
  }

  private companion object {
    val ALL_READ = FeedUiState.Content.AllRead(emptyList())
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
