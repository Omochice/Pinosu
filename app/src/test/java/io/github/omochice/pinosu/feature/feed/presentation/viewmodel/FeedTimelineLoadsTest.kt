package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTimeline
import io.github.omochice.pinosu.feature.feed.domain.model.feedItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class FeedTimelineLoadsTest {

  private val loadedItems = LoadedFeedItems()

  @Test
  fun `the loaded items can be opened while the screen that loaded them lives`() = runTest {
    val screenScope = this + Job()
    loads(screenScope).start(FeedFetchMode.Normal)
    advanceUntilIdle()

    assertEquals(ITEM, loadedItems.find(ITEM.feedUrl, ITEM.id))
    screenScope.cancel()
  }

  @Test
  fun `the loaded items are let go once the screen that loaded them goes away`() = runTest {
    val screenScope = this + Job()
    loads(screenScope).start(FeedFetchMode.Normal)
    advanceUntilIdle()

    screenScope.cancel()
    advanceUntilIdle()

    assertNull(loadedItems.find(ITEM.feedUrl, ITEM.id))
  }

  @Test
  fun `a screen going away leaves the items another screen loaded`() = runTest {
    val goneScope = this + Job()
    val stayingScope = this + Job()
    loads(goneScope, OTHER_ITEM).start(FeedFetchMode.Normal)
    loads(stayingScope, ITEM).start(FeedFetchMode.Normal)
    advanceUntilIdle()

    goneScope.cancel()
    advanceUntilIdle()

    assertEquals(ITEM, loadedItems.find(ITEM.feedUrl, ITEM.id))
    assertNull(loadedItems.find(OTHER_ITEM.feedUrl, OTHER_ITEM.id))
    stayingScope.cancel()
  }

  private fun loads(
      scope: CoroutineScope,
      vararg items: FeedItem = arrayOf(ITEM),
  ) =
      FeedTimelineLoads(
          load = { Result.success(FeedTimeline(items.toList(), emptyList())) },
          loadedItems = loadedItems,
          readItemWrites = OrderedReadItemWrites(FakeReadItemRepository(), scope),
          uiState = MutableStateFlow(FeedUiState()),
          scope = scope,
      )

  private companion object {
    val ITEM = feedItem(contentHtml = "<p>Body</p>")
    val OTHER_ITEM = ITEM.copy(feedUrl = "https://b.example/feed")
  }
}
