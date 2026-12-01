package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.feature.bookmark.domain.model.BookmarkDisplayMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedLoadError
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedUiState
import io.github.omochice.pinosu.getTestString
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule

class SingleFeedTimelineScreenTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val item =
      FeedItem(
          id = "1",
          feedUrl = "https://blog.example/feed",
          feedTitle = "Example Blog",
          title = "Hello feeds",
          link = "https://blog.example/hello",
          publishedAt = Instant.parse("2026-01-02T03:04:05Z"),
          summary = "A short summary",
      )

  private val secondItem =
      item.copy(id = "2", title = "Second post", link = "https://blog.example/2")

  private fun loaded(vararg items: FeedItem) =
      FeedUiState(content = FeedUiState.Content.Loaded(items.toList(), emptyList()))

  private fun show(
      uiState: FeedUiState,
      onRefresh: () -> Unit = {},
      onNavigateUp: () -> Unit = {},
      onOpenItem: (FeedItem) -> Unit = {},
      onBookmarkItem: (String, String) -> Unit = { _, _ -> },
      isReadOnly: Boolean = false,
      readCallbacks: FeedReadCallbacks = FeedReadCallbacks(),
  ) {
    composeTestRule.setContent {
      SingleFeedTimelineScreen(
          title = "Subscribed Blog",
          uiState = uiState,
          onRefresh = onRefresh,
          onNavigateUp = onNavigateUp,
          onOpenItem = onOpenItem,
          onBookmarkItem = onBookmarkItem,
          isReadOnly = isReadOnly,
          readCallbacks = readCallbacks,
      )
    }
  }

  private fun onAction(descriptionRes: Int) =
      composeTestRule.onNodeWithContentDescription(getTestString(descriptionRes))

  @Test
  fun `the top bar is titled with the name of the feed`() {
    show(loaded(item))

    composeTestRule.onNodeWithText("Subscribed Blog").assertIsDisplayed()
  }

  @Test
  fun `the back button leaves the screen`() {
    var navigatedUp = false
    show(loaded(item), onNavigateUp = { navigatedUp = true })

    onAction(R.string.cd_navigate_up).performClick()

    assertTrue(navigatedUp)
  }

  @Test
  fun `the top bar offers neither the drawer nor the subscribed feeds`() {
    show(loaded(item))

    onAction(R.string.cd_open_menu).assertDoesNotExist()
    onAction(R.string.cd_manage_feed_subscriptions).assertDoesNotExist()
  }

  @Test
  fun `shows the items of the feed and opens the one tapped`() {
    val opened = mutableListOf<FeedItem>()
    show(loaded(item, secondItem), onOpenItem = { opened.add(it) })

    composeTestRule.onNodeWithText("Second post").assertIsDisplayed()
    composeTestRule.onNodeWithText("Hello feeds").performClick()

    assertEquals(listOf(item), opened)
  }

  @Test
  fun `shows the items as a grid when the display mode is a grid`() {
    show(loaded(item).copy(displayMode = BookmarkDisplayMode.Grid))

    composeTestRule.onNodeWithText("Hello feeds").assertIsDisplayed()
  }

  @Test
  fun `bookmark action passes the link and title of the item`() {
    val bookmarked = mutableListOf<Pair<String, String>>()
    show(loaded(item), onBookmarkItem = { link, title -> bookmarked.add(link to title) })

    onAction(R.string.cd_bookmark_feed_item).performClick()

    assertEquals(listOf("https://blog.example/hello" to "Hello feeds"), bookmarked)
  }

  @Test
  fun `bookmark action is hidden in read-only mode`() {
    show(loaded(item), isReadOnly = true)

    onAction(R.string.cd_bookmark_feed_item).assertDoesNotExist()
    onAction(R.string.cd_mark_feed_item_read).assertIsDisplayed()
  }

  @Test
  fun `marking an item read reports that item`() {
    val marked = mutableListOf<FeedItem>()
    show(loaded(item), readCallbacks = FeedReadCallbacks(onMarkRead = { marked.add(it) }))

    onAction(R.string.cd_mark_feed_item_read).performClick()

    assertEquals(listOf(item), marked)
  }

  @Test
  fun `the top bar marks every unread article of the feed read`() {
    var markings = 0
    show(loaded(item), readCallbacks = FeedReadCallbacks(onMarkTabRead = { markings++ }))

    onAction(R.string.cd_mark_feed_tab_read).performClick()

    assertEquals(1, markings)
  }

  @Test
  fun `the articles of the feed can be marked read in read-only mode`() {
    show(loaded(item), isReadOnly = true)

    onAction(R.string.cd_mark_feed_tab_read).assertIsEnabled()
  }

  @Test
  fun `marking every article read is disabled when every one of them is read`() {
    show(loaded(item).copy(readItems = setOf(item.key)))

    onAction(R.string.cd_mark_feed_tab_read).assertIsNotEnabled()
  }

  @Test
  fun `the top bar switches between showing and hiding read articles`() {
    var toggles = 0
    show(loaded(item), readCallbacks = FeedReadCallbacks(onToggleReadItems = { toggles++ }))

    onAction(R.string.cd_show_read_feed_items).performClick()

    assertEquals(1, toggles)
  }

  @Test
  fun `a hidden read item is not shown`() {
    show(loaded(item, secondItem).copy(readItems = setOf(item.key), hiddenItems = setOf(item.key)))

    composeTestRule.onNodeWithText("Hello feeds").assertDoesNotExist()
    composeTestRule.onNodeWithText("Second post").assertIsDisplayed()
  }

  @Test
  fun `a read item is shown as read when read items are shown`() {
    show(
        loaded(item)
            .copy(readItems = setOf(item.key), hiddenItems = setOf(item.key), showsReadItems = true)
    )

    composeTestRule
        .onNode(
            hasText("Hello feeds") and
                hasStateDescription(getTestString(R.string.state_feed_item_read))
        )
        .assertIsDisplayed()
  }

  @Test
  fun `a feed whose every item is read says so and offers to show all articles`() {
    val shown = mutableListOf<Boolean>()
    show(
        loaded(item).copy(readItems = setOf(item.key), hiddenItems = setOf(item.key)),
        readCallbacks = FeedReadCallbacks(onShowReadItems = { shown.add(it) }),
    )

    composeTestRule.onNodeWithText(getTestString(R.string.message_feed_all_read)).assertExists()
    composeTestRule
        .onNodeWithText(getTestString(R.string.button_show_all_feed_items))
        .performClick()

    assertEquals(listOf(true), shown)
  }

  @Test
  fun `a marking that can be undone is announced with an offer to undo it`() {
    val undone = mutableListOf<Set<FeedItemKey>>()
    show(
        loaded(secondItem).copy(undoableRead = setOf(item.key)),
        readCallbacks = FeedReadCallbacks(onUndoMarkRead = { undone.add(it) }),
    )

    composeTestRule.onNodeWithText(getTestString(R.string.button_undo)).performClick()

    assertEquals(listOf(setOf(item.key)), undone)
  }

  @Test
  fun `a feed without articles says so rather than offering to add a feed`() {
    show(FeedUiState(content = FeedUiState.Content.Empty))

    composeTestRule
        .onNodeWithText(getTestString(R.string.message_single_feed_empty))
        .assertIsDisplayed()
    composeTestRule.onNodeWithText(getTestString(R.string.message_no_feeds)).assertDoesNotExist()
    composeTestRule
        .onNodeWithText(getTestString(R.string.button_add_first_feed))
        .assertDoesNotExist()
  }

  @Test
  fun `a feed that could not be loaded says so and retries`() {
    var retries = 0
    show(
        FeedUiState(content = FeedUiState.Content.Error(FeedLoadError.Unknown)),
        onRefresh = { retries++ },
    )

    composeTestRule
        .onNodeWithText(getTestString(R.string.error_single_feed_load_failed))
        .assertIsDisplayed()
    composeTestRule.onNodeWithText(getTestString(R.string.button_retry)).performClick()

    assertEquals(1, retries)
  }
}
