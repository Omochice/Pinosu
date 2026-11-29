package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.domain.model.error.ReadItemsNotStoredException
import io.github.omochice.pinosu.feature.feed.domain.usecase.MarkFeedReadUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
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
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class MarkFeedReadViewModelTest {

  private val markFeedRead = mockk<MarkFeedReadUseCase>()

  @BeforeTest
  fun setup() {
    Dispatchers.setMain(StandardTestDispatcher())
  }

  @AfterTest
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun createViewModel() = MarkFeedReadViewModel(markFeedRead)

  @Test
  fun `nothing is running and nothing is told before a feed is marked`() = runTest {
    assertEquals(MarkFeedReadUiState(), createViewModel().uiState.value)
  }

  @Test
  fun `marking a feed read is shown as working until it ends`() = runTest {
    val marked = CompletableDeferred<Result<Set<FeedItemKey>>>()
    coEvery { markFeedRead.mark(FEED_URL) } coAnswers { marked.await() }
    val viewModel = createViewModel()

    viewModel.markAllRead(FEED_URL)
    runCurrent()

    assertTrue(viewModel.uiState.value.isWorking)
    assertNull(viewModel.uiState.value.outcome)

    marked.complete(Result.success(setOf(ITEM)))
    advanceUntilIdle()

    assertFalse(viewModel.uiState.value.isWorking)
  }

  @Test
  fun `the user is told which items were marked, and the read items have changed`() = runTest {
    coEvery { markFeedRead.mark(FEED_URL) } returns Result.success(setOf(ITEM, OTHER_ITEM))
    val viewModel = createViewModel()

    viewModel.markAllRead(FEED_URL)
    advanceUntilIdle()

    assertEquals(
        MarkFeedReadOutcome.Marked(setOf(ITEM, OTHER_ITEM)),
        viewModel.uiState.value.outcome,
    )
    assertTrue(viewModel.uiState.value.hasChangedReadItems)
  }

  @Test
  fun `a feed with nothing left to mark is told as such and changes nothing`() = runTest {
    coEvery { markFeedRead.mark(FEED_URL) } returns Result.success(emptySet())
    val viewModel = createViewModel()

    viewModel.markAllRead(FEED_URL)
    advanceUntilIdle()

    assertEquals(MarkFeedReadOutcome.Marked(emptySet()), viewModel.uiState.value.outcome)
    assertFalse(viewModel.uiState.value.hasChangedReadItems)
  }

  @Test
  fun `a feed that cannot be fetched is told as a failure and changes nothing`() = runTest {
    coEvery { markFeedRead.mark(FEED_URL) } returns Result.failure(IOException("timeout"))
    val viewModel = createViewModel()

    viewModel.markAllRead(FEED_URL)
    advanceUntilIdle()

    assertEquals(MarkFeedReadOutcome.FetchFailed, viewModel.uiState.value.outcome)
    assertFalse(viewModel.uiState.value.isWorking)
    assertFalse(viewModel.uiState.value.hasChangedReadItems)
  }

  @Test
  fun `a second marking asked for while one is running is ignored`() = runTest {
    val marked = CompletableDeferred<Result<Set<FeedItemKey>>>()
    coEvery { markFeedRead.mark(any()) } coAnswers { marked.await() }
    val viewModel = createViewModel()
    viewModel.markAllRead(FEED_URL)
    runCurrent()

    viewModel.markAllRead(OTHER_FEED_URL)
    marked.complete(Result.success(setOf(ITEM)))
    advanceUntilIdle()

    coVerify(exactly = 1) { markFeedRead.mark(any()) }
    coVerify(exactly = 0) { markFeedRead.mark(OTHER_FEED_URL) }
  }

  @Test
  fun `what was told is forgotten once it has been shown`() = runTest {
    coEvery { markFeedRead.mark(FEED_URL) } returns Result.success(setOf(ITEM))
    val viewModel = createViewModel()
    viewModel.markAllRead(FEED_URL)
    advanceUntilIdle()

    viewModel.dismissOutcome()

    assertNull(viewModel.uiState.value.outcome)
    assertTrue(viewModel.uiState.value.hasChangedReadItems, "the items stay marked")
  }

  @Test
  fun `a new marking forgets what the one before it told`() = runTest {
    coEvery { markFeedRead.mark(FEED_URL) } returns Result.success(setOf(ITEM))
    val viewModel = createViewModel()
    viewModel.markAllRead(FEED_URL)
    advanceUntilIdle()
    val marked = CompletableDeferred<Result<Set<FeedItemKey>>>()
    coEvery { markFeedRead.mark(OTHER_FEED_URL) } coAnswers { marked.await() }

    viewModel.markAllRead(OTHER_FEED_URL)
    runCurrent()

    assertNull(viewModel.uiState.value.outcome)
  }

  @Test
  fun `undoing the marking on offer takes back exactly the items it marked`() = runTest {
    coEvery { markFeedRead.mark(FEED_URL) } returns Result.success(setOf(ITEM, OTHER_ITEM))
    coEvery { markFeedRead.undo(any()) } returns Result.success(Unit)
    val viewModel = createViewModel()
    viewModel.markAllRead(FEED_URL)
    advanceUntilIdle()

    viewModel.undo(setOf(ITEM, OTHER_ITEM))
    advanceUntilIdle()

    coVerify(exactly = 1) { markFeedRead.undo(setOf(ITEM, OTHER_ITEM)) }
    assertNull(viewModel.uiState.value.outcome, "an undone marking cannot be undone again")
    assertFalse(viewModel.uiState.value.isWorking)
    assertTrue(viewModel.uiState.value.hasChangedReadItems, "the timeline still has to reload")
  }

  @Test
  fun `undoing is shown as working until the items are taken back`() = runTest {
    coEvery { markFeedRead.mark(FEED_URL) } returns Result.success(setOf(ITEM))
    val undone = CompletableDeferred<Unit>()
    coEvery { markFeedRead.undo(any()) } coAnswers
        {
          undone.await()
          Result.success(Unit)
        }
    val viewModel = createViewModel()
    viewModel.markAllRead(FEED_URL)
    advanceUntilIdle()

    viewModel.undo(setOf(ITEM))
    runCurrent()

    assertTrue(viewModel.uiState.value.isWorking)

    viewModel.markAllRead(OTHER_FEED_URL)
    undone.complete(Unit)
    advanceUntilIdle()

    assertFalse(viewModel.uiState.value.isWorking)
    coVerify(exactly = 0) { markFeedRead.mark(OTHER_FEED_URL) }
  }

  @Test
  fun `an undo for a marking that is no longer on offer does nothing`() = runTest {
    coEvery { markFeedRead.mark(FEED_URL) } returns Result.success(setOf(ITEM))
    coEvery { markFeedRead.undo(any()) } returns Result.success(Unit)
    val viewModel = createViewModel()
    viewModel.markAllRead(FEED_URL)
    advanceUntilIdle()
    viewModel.dismissOutcome()

    viewModel.undo(setOf(ITEM))
    advanceUntilIdle()

    coVerify(exactly = 0) { markFeedRead.undo(any()) }
  }

  @Test
  fun `an undo of other items than the ones on offer does nothing`() = runTest {
    coEvery { markFeedRead.mark(FEED_URL) } returns Result.success(setOf(ITEM))
    coEvery { markFeedRead.undo(any()) } returns Result.success(Unit)
    val viewModel = createViewModel()
    viewModel.markAllRead(FEED_URL)
    advanceUntilIdle()

    viewModel.undo(setOf(OTHER_ITEM))
    advanceUntilIdle()

    coVerify(exactly = 0) { markFeedRead.undo(any()) }
    assertEquals(MarkFeedReadOutcome.Marked(setOf(ITEM)), viewModel.uiState.value.outcome)
  }

  @Test
  fun `a marking the device could not store is told as not saved and changes nothing`() = runTest {
    coEvery { markFeedRead.mark(FEED_URL) } returns
        Result.failure(ReadItemsNotStoredException(IOException("disk full")))
    val viewModel = createViewModel()

    viewModel.markAllRead(FEED_URL)
    advanceUntilIdle()

    assertEquals(MarkFeedReadOutcome.SaveFailed, viewModel.uiState.value.outcome)
    assertFalse(viewModel.uiState.value.isWorking)
    assertFalse(viewModel.uiState.value.hasChangedReadItems)
  }

  @Test
  fun `an undo the device could not store is told as not undone`() = runTest {
    coEvery { markFeedRead.mark(FEED_URL) } returns Result.success(setOf(ITEM))
    coEvery { markFeedRead.undo(any()) } returns
        Result.failure(ReadItemsNotStoredException(IOException("disk full")))
    val viewModel = createViewModel()
    viewModel.markAllRead(FEED_URL)
    advanceUntilIdle()

    viewModel.undo(setOf(ITEM))
    advanceUntilIdle()

    assertEquals(MarkFeedReadOutcome.UndoFailed, viewModel.uiState.value.outcome)
    assertFalse(viewModel.uiState.value.isWorking)
  }

  private companion object {
    const val FEED_URL = "https://a.example/feed"
    const val OTHER_FEED_URL = "https://b.example/feed"
    val ITEM = FeedItemKey(FEED_URL, "1")
    val OTHER_ITEM = FeedItemKey(FEED_URL, "2")
  }
}
