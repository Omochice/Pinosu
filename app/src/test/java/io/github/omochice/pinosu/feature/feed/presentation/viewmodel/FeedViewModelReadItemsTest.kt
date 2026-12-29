package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.bookmark.domain.model.BookmarkDisplayMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchFailure
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTimeline
import io.github.omochice.pinosu.feature.feed.domain.model.feedItem
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedTimelineUseCase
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
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/** What the timeline shows of the items the user has read */
@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModelReadItemsTest {

  private val loadFeedTimeline = mockk<LoadFeedTimelineUseCase>()
  private val loadedItems = LoadedFeedItems()
  private val readItems = FakeReadItemRepository()
  private val readItemVisibility = FakeReadItemVisibilityRepository()
  private val observeDisplayMode = mockk<ObserveDisplayModeUseCase>()

  @BeforeTest
  fun setup() {
    Dispatchers.setMain(StandardTestDispatcher())
    every { observeDisplayMode() } returns MutableStateFlow(BookmarkDisplayMode.List)
  }

  @AfterTest
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun createTimeline() =
      FeedViewModel(
              loadFeedTimeline = loadFeedTimeline,
              loadedItems = loadedItems,
              readItemStores = ReadItemStores(readItems, readItemVisibility),
              observeDisplayMode = observeDisplayMode,
          )
          .timeline

  private fun shownIn(timeline: ScreenTimeline, category: String? = null): List<FeedItem> =
      (timeline.uiState.value.contentIn(category) as FeedUiState.Content.Loaded).items

  @Test
  fun `items read before the timeline loads are hidden`() = runTest {
    readItems.markRead(ITEM.key)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))

    val timeline = createTimeline()
    advanceUntilIdle()

    assertEquals(listOf(OTHER_ITEM), shownIn(timeline))
  }

  @Test
  fun `the reader can open an item the timeline hides`() = runTest {
    readItems.markRead(ITEM.key)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))

    createTimeline()
    advanceUntilIdle()

    assertEquals(ITEM, loadedItems.find(ITEM.feedUrl, ITEM.id))
  }

  @Test
  fun `an item opened after the load stays shown until the timeline loads again`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()

    timeline.readActions.markOpened(ITEM)
    advanceUntilIdle()

    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(timeline))
    assertEquals(setOf(ITEM.key), timeline.uiState.value.readItems, "shown, but as read")

    timeline.refresh()
    advanceUntilIdle()

    assertEquals(listOf(OTHER_ITEM), shownIn(timeline))
  }

  @Test
  fun `an opened item is hidden once the timeline reloads after a subscription change`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()
    timeline.readActions.markOpened(ITEM)
    advanceUntilIdle()

    timeline.reloadAfterOutsideChange()
    advanceUntilIdle()

    assertEquals(listOf(OTHER_ITEM), shownIn(timeline))
  }

  @Test
  fun `a choice to show read items made on another screen applies without a reload`() = runTest {
    readItems.markRead(ITEM.key)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()

    readItemVisibility.setShowsReadItems(true)
    advanceUntilIdle()

    assertTrue(timeline.uiState.value.areReadItemsShown)
    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(timeline))
    coVerify(exactly = 1) { loadFeedTimeline(any()) }
  }

  @Test
  fun `a choice to hide read items made on another screen applies without a reload`() = runTest {
    readItemVisibility.setShowsReadItems(true)
    readItems.markRead(ITEM.key)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()

    readItemVisibility.setShowsReadItems(false)
    advanceUntilIdle()

    assertFalse(timeline.uiState.value.areReadItemsShown)
    assertEquals(listOf(OTHER_ITEM), shownIn(timeline))
    coVerify(exactly = 1) { loadFeedTimeline(any()) }
  }

  @Test
  fun `read items are hidden when the user never chose to see them`() = runTest {
    val pending = CompletableDeferred<Result<FeedTimeline>>()
    coEvery { loadFeedTimeline(any()) } coAnswers { pending.await() }

    val timeline = createTimeline()
    runCurrent()

    assertFalse(timeline.uiState.value.areReadItemsShown)
  }

  @Test
  fun `the remembered choice to show read items applies before the first load ends`() = runTest {
    readItemVisibility.setShowsReadItems(true)
    val pending = CompletableDeferred<Result<FeedTimeline>>()
    coEvery { loadFeedTimeline(any()) } coAnswers { pending.await() }

    val timeline = createTimeline()
    runCurrent()

    assertTrue(timeline.uiState.value.areReadItemsShown, "known while still loading")
  }

  @Test
  fun `a timeline showing read items keeps the items read before it loaded`() = runTest {
    readItemVisibility.setShowsReadItems(true)
    readItems.markRead(ITEM.key)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))

    val timeline = createTimeline()
    advanceUntilIdle()

    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(timeline))
    assertEquals(setOf(ITEM.key), timeline.uiState.value.readItems)
  }

  @Test
  fun `choosing to show read items brings them back and is remembered`() = runTest {
    readItems.markRead(ITEM.key)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()

    timeline.readActions.showReadItems(true)
    advanceUntilIdle()

    assertTrue(timeline.uiState.value.areReadItemsShown)
    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(timeline))
    assertTrue(readItemVisibility.showsReadItems.value, "the choice outlives the screen")
    coVerify(exactly = 1) { loadFeedTimeline(any()) }
  }

  @Test
  fun `choosing to hide read items again is remembered`() = runTest {
    readItemVisibility.setShowsReadItems(true)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()

    timeline.readActions.showReadItems(false)
    advanceUntilIdle()

    assertFalse(timeline.uiState.value.areReadItemsShown)
    assertFalse(readItemVisibility.showsReadItems.value)
  }

  @Test
  fun `hiding read items again hides the items opened while they were shown`() = runTest {
    readItemVisibility.setShowsReadItems(true)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()
    timeline.readActions.markOpened(ITEM)
    advanceUntilIdle()

    timeline.readActions.showReadItems(false)
    advanceUntilIdle()

    assertEquals(listOf(OTHER_ITEM), shownIn(timeline))
  }

  @Test
  fun `showing and hiding read items hides the items opened since the load`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()
    timeline.readActions.markOpened(ITEM)
    advanceUntilIdle()

    timeline.readActions.showReadItems(true)
    timeline.readActions.showReadItems(false)
    advanceUntilIdle()

    assertFalse(timeline.uiState.value.areReadItemsShown)
    assertEquals(listOf(OTHER_ITEM), shownIn(timeline))
  }

  @Test
  fun `the choice to show read items survives a refresh`() = runTest {
    readItems.markRead(ITEM.key)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()
    timeline.readActions.showReadItems(true)
    advanceUntilIdle()

    timeline.refresh()
    advanceUntilIdle()

    assertTrue(timeline.uiState.value.areReadItemsShown)
    assertEquals(listOf(ITEM), shownIn(timeline))
  }

  @Test
  fun `a timeline whose every item is read is all read rather than empty`() = runTest {
    readItems.markRead(ITEM.key)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM), emptyList()))

    val timeline = createTimeline()
    advanceUntilIdle()

    assertEquals(FeedUiState.Content.AllRead(emptyList()), timeline.uiState.value.contentIn(null))
  }

  @Test
  fun `a timeline with an unread item left is not all read`() = runTest {
    readItems.markRead(ITEM.key)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))

    val timeline = createTimeline()
    advanceUntilIdle()

    assertEquals(
        FeedUiState.Content.Loaded(listOf(OTHER_ITEM), emptyList()),
        timeline.uiState.value.contentIn(null),
    )
  }

  @Test
  fun `a timeline showing its read items is not all read`() = runTest {
    readItemVisibility.setShowsReadItems(true)
    readItems.markRead(ITEM.key)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM), emptyList()))

    val timeline = createTimeline()
    advanceUntilIdle()

    assertEquals(
        FeedUiState.Content.Loaded(listOf(ITEM), emptyList()),
        timeline.uiState.value.contentIn(null),
    )
  }

  @Test
  fun `only the tab whose every item is read is all read`() = runTest {
    readItems.markRead(TECH_ITEM.key)
    coEvery { loadFeedTimeline(any()) } returns Result.success(CATEGORIZED)

    val timeline = createTimeline()
    advanceUntilIdle()

    val state = timeline.uiState.value
    assertEquals(
        FeedUiState.Content.AllRead(listOf(TECH_FAILURE)),
        state.contentIn("Tech"),
        "the failure of the tab stays next to the all read notice",
    )
    assertEquals(
        FeedUiState.Content.Loaded(listOf(NEWS_ITEM), emptyList()),
        state.contentIn("News"),
    )
    assertEquals(
        FeedUiState.Content.Loaded(listOf(NEWS_ITEM, ITEM), listOf(TECH_FAILURE)),
        state.contentIn(null),
    )
  }

  @Test
  fun `a category without items is not all read`() = runTest {
    readItems.markRead(ITEM.key)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM), emptyList(), categories = listOf("Quiet")))

    val timeline = createTimeline()
    advanceUntilIdle()

    assertEquals(
        FeedUiState.Content.Loaded(emptyList(), emptyList()),
        timeline.uiState.value.contentIn("Quiet"),
    )
  }

  @Test
  fun `marking an item read keeps it in place and keeps it read`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()

    timeline.readActions.markRead(ITEM)
    advanceUntilIdle()

    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(timeline))
    assertEquals(setOf(ITEM.key), timeline.uiState.value.readItems)
    assertEquals(setOf(ITEM.key), readItems.readItems(), "the item stays read after a restart")
    coVerify(exactly = 1) { loadFeedTimeline(any()) }
  }

  @Test
  fun `an item marked read while read items are shown stays in the timeline as read`() = runTest {
    readItemVisibility.setShowsReadItems(true)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()

    timeline.readActions.markRead(ITEM)
    advanceUntilIdle()

    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(timeline))
    assertEquals(setOf(ITEM.key), timeline.uiState.value.readItems)
  }

  @Test
  fun `marking the last unread item of a tab read keeps the tab showing it`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns Result.success(CATEGORIZED)
    val timeline = createTimeline()
    advanceUntilIdle()

    timeline.readActions.markRead(TECH_ITEM)
    advanceUntilIdle()

    val state = timeline.uiState.value
    assertEquals(
        FeedUiState.Content.Loaded(listOf(TECH_ITEM), listOf(TECH_FAILURE)),
        state.contentIn("Tech"),
    )
    assertEquals(listOf(TECH_ITEM, NEWS_ITEM, ITEM), shownIn(timeline))
  }

  @Test
  fun `an item marked read is still hidden after a refresh`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()
    timeline.readActions.markRead(ITEM)
    advanceUntilIdle()

    timeline.refresh()
    advanceUntilIdle()

    assertEquals(listOf(OTHER_ITEM), shownIn(timeline))
  }

  @Test
  fun `marking an item read offers to undo it`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()
    assertEquals(
        emptySet(),
        timeline.uiState.value.undoableRead,
        "nothing to undo before any marking",
    )

    timeline.readActions.markRead(ITEM)
    advanceUntilIdle()

    assertEquals(setOf(ITEM.key), timeline.uiState.value.undoableRead)
  }

  @Test
  fun `undoing a marking brings the item back where it was, unread`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(OTHER_ITEM, ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()
    timeline.readActions.markRead(ITEM)
    advanceUntilIdle()

    timeline.readActions.undoMarkRead(setOf(ITEM.key))
    advanceUntilIdle()

    assertEquals(listOf(OTHER_ITEM, ITEM), shownIn(timeline))
    assertEquals(emptySet(), timeline.uiState.value.readItems)
    assertEquals(emptySet(), readItems.readItems(), "the item is unread after a restart too")
    assertEquals(
        emptySet(),
        timeline.uiState.value.undoableRead,
        "an undone marking cannot be undone again",
    )
  }

  @Test
  fun `undoing a marking while read items are shown makes the item unread again`() = runTest {
    readItemVisibility.setShowsReadItems(true)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()
    timeline.readActions.markRead(ITEM)
    advanceUntilIdle()

    timeline.readActions.undoMarkRead(setOf(ITEM.key))
    advanceUntilIdle()

    assertEquals(emptySet(), timeline.uiState.value.readItems)
    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(timeline))
  }

  @Test
  fun `a marking can still be undone after the timeline loaded again`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()
    timeline.readActions.markRead(ITEM)
    advanceUntilIdle()
    timeline.refresh()
    advanceUntilIdle()

    timeline.readActions.undoMarkRead(setOf(ITEM.key))
    advanceUntilIdle()

    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(timeline))
    assertEquals(emptySet(), timeline.uiState.value.readItems)
  }

  @Test
  fun `only the most recent marking can be undone`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()
    timeline.readActions.markRead(ITEM)
    timeline.readActions.markRead(OTHER_ITEM)
    advanceUntilIdle()
    assertEquals(setOf(OTHER_ITEM.key), timeline.uiState.value.undoableRead)

    timeline.readActions.undoMarkRead(setOf(ITEM.key))
    advanceUntilIdle()

    assertEquals(setOf(ITEM.key, OTHER_ITEM.key), timeline.uiState.value.readItems)
    assertEquals(setOf(ITEM.key, OTHER_ITEM.key), readItems.readItems())
    assertEquals(setOf(OTHER_ITEM.key), timeline.uiState.value.undoableRead, "still on offer")

    timeline.readActions.undoMarkRead(setOf(OTHER_ITEM.key))
    advanceUntilIdle()

    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(timeline))
    assertEquals(setOf(ITEM.key), readItems.readItems(), "the earlier item stays read")
  }

  @Test
  fun `an offer to undo that ran out leaves the item read`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()
    timeline.readActions.markRead(ITEM)
    advanceUntilIdle()

    timeline.readActions.dismissUndo(setOf(ITEM.key))

    assertEquals(emptySet(), timeline.uiState.value.undoableRead)
    assertEquals(setOf(ITEM.key), timeline.uiState.value.readItems)

    timeline.readActions.undoMarkRead(setOf(ITEM.key))
    advanceUntilIdle()

    assertEquals(setOf(ITEM.key), readItems.readItems(), "too late to undo")
  }

  @Test
  fun `the offer of an earlier marking running out keeps the offer of the latest one`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()
    timeline.readActions.markRead(ITEM)
    timeline.readActions.markRead(OTHER_ITEM)
    advanceUntilIdle()

    timeline.readActions.dismissUndo(setOf(ITEM.key))

    assertEquals(setOf(OTHER_ITEM.key), timeline.uiState.value.undoableRead)
  }

  @Test
  fun `opening an item offers nothing to undo`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()

    timeline.readActions.markOpened(ITEM)
    advanceUntilIdle()

    assertEquals(emptySet(), timeline.uiState.value.undoableRead)
  }

  @Test
  fun `an item marked read is shown as read before the device has stored the marking`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()
    val stored = CompletableDeferred<Unit>()
    readItems.beforeStoring = stored

    timeline.readActions.markRead(ITEM)
    runCurrent()

    assertEquals(setOf(ITEM.key), timeline.uiState.value.readItems)
    assertEquals(setOf(ITEM.key), timeline.uiState.value.undoableRead)
    assertEquals(emptySet(), readItems.readItems(), "the marking is not stored yet")

    stored.complete(Unit)
    advanceUntilIdle()

    assertEquals(setOf(ITEM.key), readItems.readItems())
  }

  @Test
  fun `an opened item is shown as read before the device has stored it`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()
    val stored = CompletableDeferred<Unit>()
    readItems.beforeStoring = stored

    timeline.readActions.markOpened(ITEM)
    runCurrent()

    assertEquals(setOf(ITEM.key), timeline.uiState.value.readItems)
    assertEquals(emptySet(), readItems.readItems(), "the opening is not stored yet")

    stored.complete(Unit)
    advanceUntilIdle()

    assertEquals(setOf(ITEM.key), readItems.readItems())
  }

  @Test
  fun `an undone marking brings the item back before the device has stored the undoing`() =
      runTest {
        coEvery { loadFeedTimeline(any()) } returns
            Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
        val timeline = createTimeline()
        advanceUntilIdle()
        timeline.readActions.markRead(ITEM)
        advanceUntilIdle()
        val stored = CompletableDeferred<Unit>()
        readItems.beforeStoring = stored

        timeline.readActions.undoMarkRead(setOf(ITEM.key))
        runCurrent()

        assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(timeline))
        assertEquals(emptySet(), timeline.uiState.value.readItems)
        assertEquals(setOf(ITEM.key), readItems.readItems(), "the undoing is not stored yet")

        stored.complete(Unit)
        advanceUntilIdle()

        assertEquals(emptySet(), readItems.readItems())
      }

  @Test
  fun `a refresh that ends while a marking is being stored keeps the marked item hidden`() =
      runTest {
        coEvery { loadFeedTimeline(any()) } returns
            Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
        val timeline = createTimeline()
        advanceUntilIdle()
        val stored = CompletableDeferred<Unit>()
        readItems.beforeStoring = stored

        timeline.readActions.markRead(ITEM)
        runCurrent()
        timeline.refresh()
        runCurrent()
        stored.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf(OTHER_ITEM), shownIn(timeline))
        assertEquals(setOf(ITEM.key), timeline.uiState.value.readItems)
      }

  @Test
  fun `choosing to show read items takes effect while the device is slow to answer`() = runTest {
    readItems.markRead(ITEM.key)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()
    readItems.beforeAnswering = CompletableDeferred()

    timeline.readActions.showReadItems(true)
    runCurrent()

    assertTrue(timeline.uiState.value.areReadItemsShown)
    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(timeline))
  }

  @Test
  fun `hiding read items right after opening one hides the opened item`() = runTest {
    readItemVisibility.setShowsReadItems(true)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()

    timeline.readActions.markOpened(ITEM)
    timeline.readActions.showReadItems(false)
    advanceUntilIdle()

    assertEquals(listOf(OTHER_ITEM), shownIn(timeline))
  }

  @Test
  fun `marking the tab of every feed read keeps all its items in place as read`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()

    timeline.readActions.markTabRead()
    advanceUntilIdle()

    val state = timeline.uiState.value
    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(timeline))
    assertEquals(setOf(ITEM.key, OTHER_ITEM.key), state.readItems)
    assertEquals(setOf(ITEM.key, OTHER_ITEM.key), state.undoableRead)
    assertEquals(setOf(ITEM.key, OTHER_ITEM.key), readItems.readItems(), "kept after a restart")
  }

  @Test
  fun `marking a category tab read keeps its items in place and leaves the other tabs unread`() =
      runTest {
        coEvery { loadFeedTimeline(any()) } returns Result.success(CATEGORIZED)
        val timeline = createTimeline()
        advanceUntilIdle()
        timeline.selectCategory("Tech")

        timeline.readActions.markTabRead()
        advanceUntilIdle()

        val state = timeline.uiState.value
        assertEquals(
            FeedUiState.Content.Loaded(listOf(TECH_ITEM), listOf(TECH_FAILURE)),
            state.contentIn("Tech"),
        )
        assertEquals(setOf(TECH_ITEM.key), state.readItems)
        assertEquals(setOf(TECH_ITEM.key), readItems.readItems())
      }

  @Test
  fun `a tab marked read while read items are shown keeps its items in the timeline`() = runTest {
    readItemVisibility.setShowsReadItems(true)
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()

    timeline.readActions.markTabRead()
    advanceUntilIdle()

    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(timeline))
    assertEquals(setOf(ITEM.key, OTHER_ITEM.key), timeline.uiState.value.readItems)
  }

  @Test
  fun `undoing a tab marking leaves the items read before it read`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()
    timeline.readActions.markOpened(ITEM)
    timeline.readActions.markTabRead()
    advanceUntilIdle()
    assertEquals(setOf(OTHER_ITEM.key), timeline.uiState.value.undoableRead)

    timeline.readActions.undoMarkRead(setOf(OTHER_ITEM.key))
    advanceUntilIdle()

    assertEquals(setOf(ITEM.key), timeline.uiState.value.readItems)
    assertEquals(setOf(ITEM.key), readItems.readItems(), "the opened item stays read")
    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(timeline))
  }

  @Test
  fun `undoing a tab marking brings back the items hidden since`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()
    timeline.readActions.markTabRead()
    timeline.readActions.showReadItems(true)
    timeline.readActions.showReadItems(false)
    advanceUntilIdle()

    timeline.readActions.undoMarkRead(setOf(ITEM.key, OTHER_ITEM.key))
    advanceUntilIdle()

    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(timeline))
    assertEquals(emptySet(), readItems.readItems())
  }

  @Test
  fun `marking a tab with nothing unread changes nothing and keeps the last offer`() = runTest {
    coEvery { loadFeedTimeline(any()) } returns
        Result.success(FeedTimeline(listOf(ITEM, OTHER_ITEM), emptyList()))
    val timeline = createTimeline()
    advanceUntilIdle()
    timeline.readActions.markRead(ITEM)
    timeline.readActions.markOpened(OTHER_ITEM)
    advanceUntilIdle()

    timeline.readActions.markTabRead()
    advanceUntilIdle()

    val state = timeline.uiState.value
    assertEquals(setOf(ITEM.key), state.undoableRead, "the marking of the item is still on offer")
    assertEquals(listOf(ITEM, OTHER_ITEM), shownIn(timeline), "the read items stay in place")
    assertEquals(setOf(ITEM.key, OTHER_ITEM.key), readItems.readItems())
  }

  private companion object {
    val ITEM = feedItem(publishedAt = Instant.parse("2026-01-01T00:00:00Z"))
    val OTHER_ITEM = ITEM.copy(id = "2", title = "Second", link = "https://a.example/2")
    val TECH_ITEM =
        ITEM.copy(
            id = "t",
            feedUrl = "https://tech.example/feed",
            title = "Tech",
            feedCategory = "Tech",
        )
    val NEWS_ITEM =
        ITEM.copy(
            id = "n",
            feedUrl = "https://news.example/feed",
            title = "News",
            feedCategory = "News",
        )
    val TECH_FAILURE =
        FeedFetchFailure("https://broken-tech.example/feed", IOException("timeout"), "Tech")
    val CATEGORIZED =
        FeedTimeline(
            items = listOf(TECH_ITEM, NEWS_ITEM, ITEM),
            failedFeeds = listOf(TECH_FAILURE),
            categories = listOf("Tech", "News"),
        )
  }
}
