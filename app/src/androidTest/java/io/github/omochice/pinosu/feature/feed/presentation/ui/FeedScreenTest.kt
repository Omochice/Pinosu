package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.feature.bookmark.domain.model.BookmarkDisplayMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchFailure
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedLoadError
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedUiState
import io.github.omochice.pinosu.getTestQuantityString
import io.github.omochice.pinosu.getTestString
import java.io.IOException
import java.time.Instant
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Rule

class FeedScreenTest {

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

  private val newsItem =
      item.copy(
          id = "n",
          feedUrl = "https://news.example/feed",
          title = "Election results",
          link = "https://news.example/election",
          feedCategory = "News",
      )

  private val techItem =
      item.copy(
          id = "t",
          feedUrl = "https://tech.example/feed",
          title = "Kotlin release",
          link = "https://tech.example/kotlin",
          feedCategory = "Tech",
      )

  private val artItem =
      item.copy(
          id = "a",
          feedUrl = "https://art.example/feed",
          title = "Gallery opening",
          link = "https://art.example/gallery",
          feedCategory = "Art",
      )

  private val secondItem =
      item.copy(id = "2", title = "Second post", link = "https://blog.example/2")

  private val categorized
    get() =
        loaded(newsItem, techItem, artItem, item).copy(categories = listOf("News", "Tech", "Art"))

  /** Feed screen whose selected tab follows the screen's own selections, as the ViewModel does */
  @Composable
  private fun CategorizedFeedScreen(
      initialCategory: String? = null,
      onRefresh: () -> Unit = {},
      onLoadArticleImage: suspend (String) -> Unit = {},
      displayMode: BookmarkDisplayMode = BookmarkDisplayMode.List,
      readCallbacks: FeedReadCallbacks = FeedReadCallbacks(),
  ) {
    var selectedCategory by remember { mutableStateOf(initialCategory) }
    FeedScreen(
        uiState = categorized.copy(selectedCategory = selectedCategory, displayMode = displayMode),
        onRefresh = onRefresh,
        onSelectCategory = { selectedCategory = it },
        onLoadArticleImage = onLoadArticleImage,
        readCallbacks = readCallbacks,
    )
  }

  private fun onTab(name: String) = composeTestRule.onNodeWithText(name).performScrollTo()

  private fun assertTabIsHalfTheScreen(name: String) {
    val screen = composeTestRule.onRoot().getUnclippedBoundsInRoot()
    val tab = onTab(name).getUnclippedBoundsInRoot()
    val half = (screen.right - screen.left) / 2
    assertTrue(abs((tab.right - tab.left - half).value) < 1f, "$name tab was $tab")
  }

  /** This state after a load that found [read] already read */
  private fun FeedUiState.hiding(vararg read: FeedItem): FeedUiState {
    val keys = read.map { it.key }.toSet()
    return copy(readItems = keys, hiddenItems = keys)
  }

  /** Height of the card of [item] while it is unread, and once it has become read in place */
  private fun cardHeightUnreadThenRead(unread: FeedUiState, isReadOnly: Boolean): Pair<Dp, Dp> {
    var uiState by mutableStateOf(unread)
    composeTestRule.setContent {
      FeedScreen(uiState = uiState, onRefresh = {}, isReadOnly = isReadOnly)
    }
    val unreadHeight = composeTestRule.onNodeWithText("Hello feeds").getBoundsInRoot().height

    uiState = uiState.copy(readItems = setOf(item.key))
    composeTestRule.waitForIdle()

    return unreadHeight to onReadCard("Hello feeds").assertIsDisplayed().getBoundsInRoot().height
  }

  /** How far apart the lightest and the darkest pixel of the text node showing [text] are */
  private fun contrastOf(text: String): Float =
      contrastOf(
          composeTestRule.onNodeWithText(text, useUnmergedTree = true).captureToImage().toPixelMap()
      )

  private fun contrastOf(pixels: PixelMap): Float {
    val luminances =
        (0 until pixels.width).flatMap { x ->
          (0 until pixels.height).map { y -> pixels[x, y].luminance() }
        }
    return luminances.max() - luminances.min()
  }

  /** A screen too short for a centered message and its button once the text is twice as large */
  @Composable
  private fun ShortScreenWithLargeText(content: @Composable () -> Unit) {
    val density = LocalDensity.current.density
    CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
      Box(modifier = Modifier.size(width = 320.dp, height = 180.dp)) { content() }
    }
  }

  /**
   * Scroll to the node showing [text] and check that none of it is cut off or squeezed below
   * [minHeight]
   */
  private fun assertCanBeScrolledIntoView(text: String, minHeight: Dp = 0.dp) {
    composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
    val node = composeTestRule.onNodeWithText(text).performScrollTo()
    assertEquals(
        node.getUnclippedBoundsInRoot(),
        node.getBoundsInRoot(),
        "\"$text\" should not be cut off",
    )
    node.assertHeightIsAtLeast(minHeight)
  }

  private fun onBookmarkAction() =
      composeTestRule.onNodeWithContentDescription(getTestString(R.string.cd_bookmark_feed_item))

  private fun onMarkReadAction() =
      composeTestRule.onNodeWithContentDescription(getTestString(R.string.cd_mark_feed_item_read))

  private fun onMarkTabReadAction() =
      composeTestRule.onNodeWithContentDescription(getTestString(R.string.cd_mark_feed_tab_read))

  private fun onReadCard(title: String) =
      composeTestRule.onNode(
          hasText(title) and hasStateDescription(getTestString(R.string.state_feed_item_read))
      )

  private fun onItemImage() =
      composeTestRule.onNodeWithContentDescription("Hello feeds", useUnmergedTree = true)

  private fun requestedArticleImages(uiState: FeedUiState): List<String> {
    val requested = mutableListOf<String>()
    composeTestRule.setContent {
      FeedScreen(uiState = uiState, onRefresh = {}, onLoadArticleImage = { requested.add(it) })
    }
    composeTestRule.waitForIdle()
    return requested
  }

  private fun loaded(vararg items: FeedItem, failedFeeds: List<FeedFetchFailure> = emptyList()) =
      FeedUiState(content = FeedUiState.Content.Loaded(items.toList(), failedFeeds))

  private fun grid(vararg items: FeedItem, failedFeeds: List<FeedFetchFailure> = emptyList()) =
      loaded(*items, failedFeeds = failedFeeds).copy(displayMode = BookmarkDisplayMode.Grid)

  @Test
  fun `shows the title together with the feed title but not the summary`() {
    composeTestRule.setContent { FeedScreen(uiState = loaded(item), onRefresh = {}) }

    composeTestRule.onNodeWithText("Hello feeds").assertIsDisplayed()
    composeTestRule.onNodeWithText("Example Blog", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("A short summary").assertDoesNotExist()
  }

  @Test
  fun `card shows the image the feed gives the item`() {
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item.copy(imageUrl = "https://blog.example/hello.png")),
          onRefresh = {},
      )
    }

    onItemImage().assertIsDisplayed()
    composeTestRule.onNodeWithText(NO_IMAGE, useUnmergedTree = true).assertDoesNotExist()
  }

  @Test
  fun `card without any image shows the placeholder instead of an image`() {
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item),
          onRefresh = {},
          articleImages = mapOf("https://blog.example/hello" to null),
      )
    }

    onItemImage().assertDoesNotExist()
    composeTestRule.onNodeWithText(NO_IMAGE, useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  fun `card shows the article image once it is known`() {
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item),
          onRefresh = {},
          articleImages = mapOf("https://blog.example/hello" to "https://blog.example/og.png"),
      )
    }

    onItemImage().assertIsDisplayed()
  }

  @Test
  fun `shown card without a feed image asks for the article image of its link`() {
    val requested = requestedArticleImages(loaded(item))

    assertEquals(listOf("https://blog.example/hello"), requested)
  }

  @Test
  fun `card with a feed image does not ask for the article image`() {
    val requested =
        requestedArticleImages(loaded(item.copy(imageUrl = "https://blog.example/hello.png")))

    assertTrue(requested.isEmpty(), "no article image should be asked for")
  }

  @Test
  fun `card without a link does not ask for an article image`() {
    val requested = requestedArticleImages(loaded(item.copy(link = null)))

    assertTrue(requested.isEmpty(), "no article image should be asked for")
  }

  @Test
  fun `only cards that are shown ask for their article image`() {
    val many =
        (1..50).map { index ->
          item.copy(id = "$index", title = "Item $index", link = "https://blog.example/$index")
        }

    val requested = requestedArticleImages(loaded(*many.toTypedArray()))

    assertTrue(requested.isNotEmpty(), "the cards on screen should ask")
    assertTrue("https://blog.example/50" !in requested, "a card far below should not ask yet")
  }

  @Test
  fun `bookmark action passes the link and title of the item`() {
    var bookmarked: Pair<String, String>? = null
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item),
          onRefresh = {},
          onBookmarkItem = { link, title -> bookmarked = link to title },
          isReadOnly = false,
      )
    }

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_bookmark_feed_item))
        .performClick()

    assertEquals("https://blog.example/hello" to "Hello feeds", bookmarked)
  }

  @Test
  fun `bookmark action is hidden in read-only mode`() {
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(item), onRefresh = {}, isReadOnly = true)
    }

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_bookmark_feed_item))
        .assertDoesNotExist()
  }

  @Test
  fun `bookmark action is hidden for an item without a link`() {
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(item.copy(link = null)), onRefresh = {}, isReadOnly = false)
    }

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_bookmark_feed_item))
        .assertDoesNotExist()
  }

  @Test
  fun `tapping an item opens it in the app instead of the browser`() {
    var opened: FeedItem? = null
    var browsed: String? = null
    val uriHandler =
        object : UriHandler {
          override fun openUri(uri: String) {
            browsed = uri
          }
        }
    composeTestRule.setContent {
      CompositionLocalProvider(LocalUriHandler provides uriHandler) {
        FeedScreen(uiState = loaded(item), onRefresh = {}, onOpenItem = { opened = it })
      }
    }

    composeTestRule.onNodeWithText("Hello feeds").performClick()

    assertEquals(item.feedUrl to item.id, opened?.let { it.feedUrl to it.id })
    assertNull(browsed, "the browser should not open")
  }

  @Test
  fun `tapping an item without a link still opens it`() {
    var opened: FeedItem? = null
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item.copy(link = null)),
          onRefresh = {},
          onOpenItem = { opened = it },
      )
    }

    composeTestRule.onNodeWithText("Hello feeds").performClick()

    assertEquals(item.id, opened?.id)
  }

  @Test
  fun `card of a read item is described as read`() {
    val unread = item.copy(id = "2", title = "Second post", link = "https://blog.example/2")
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(item, unread).copy(readItems = setOf(item.key)), onRefresh = {})
    }

    onReadCard("Hello feeds").assertIsDisplayed()
    onReadCard("Second post").assertDoesNotExist()
    composeTestRule.onNodeWithText("Second post").assertIsDisplayed()
  }

  @Test
  fun `grid card of a read item is described as read`() {
    val unread = item.copy(id = "2", title = "Second post", link = "https://blog.example/2")
    composeTestRule.setContent {
      FeedScreen(uiState = grid(item, unread).copy(readItems = setOf(item.key)), onRefresh = {})
    }

    onReadCard("Hello feeds").assertIsDisplayed()
    onReadCard("Second post").assertDoesNotExist()
    composeTestRule.onNodeWithText("Second post").assertIsDisplayed()
  }

  @Test
  fun `an item with the id of a read item of another feed is not described as read`() {
    val sameIdOtherFeed = item.copy(feedUrl = "https://other.example/feed", title = "Second post")
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item, sameIdOtherFeed).copy(readItems = setOf(item.key)),
          onRefresh = {},
      )
    }

    onReadCard("Hello feeds").assertIsDisplayed()
    onReadCard("Second post").assertDoesNotExist()
  }

  @Test
  fun `a read item can still be opened`() {
    var opened: FeedItem? = null
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item).copy(readItems = setOf(item.key)),
          onRefresh = {},
          onOpenItem = { opened = it },
      )
    }

    composeTestRule.onNodeWithText("Hello feeds").performClick()

    assertEquals(item.key, opened?.key)
  }

  @Test
  fun `a hidden item is not shown`() {
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(item, secondItem).hiding(item), onRefresh = {})
    }

    composeTestRule.onNodeWithText("Hello feeds").assertDoesNotExist()
    composeTestRule.onNodeWithText("Second post").assertIsDisplayed()
  }

  @Test
  fun `a hidden item is not shown in grid mode`() {
    composeTestRule.setContent {
      FeedScreen(uiState = grid(item, secondItem).hiding(item), onRefresh = {})
    }

    composeTestRule.onNodeWithText("Hello feeds").assertDoesNotExist()
    composeTestRule.onNodeWithText("Second post").assertIsDisplayed()
  }

  @Test
  fun `a read item is shown as read when read items are shown`() {
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item, secondItem).hiding(item).copy(areReadItemsShown = true),
          onRefresh = {},
      )
    }

    onReadCard("Hello feeds").assertIsDisplayed()
    composeTestRule.onNodeWithText("Second post").assertIsDisplayed()
  }

  @Test
  fun `an item read since the timeline loaded stays shown as read`() {
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item, secondItem).copy(readItems = setOf(item.key)),
          onRefresh = {},
      )
    }

    onReadCard("Hello feeds").assertIsDisplayed()
  }

  @Test
  fun `the top bar offers to show read items while they are hidden`() {
    var taps = 0
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item),
          onRefresh = {},
          readCallbacks = FeedReadCallbacks(onToggleReadItems = { taps++ }),
      )
    }

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_hide_read_feed_items))
        .assertDoesNotExist()
    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_show_read_feed_items))
        .performClick()

    assertEquals(1, taps)
  }

  @Test
  fun `the top bar offers to hide read items while they are shown`() {
    var taps = 0
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item).copy(areReadItemsShown = true),
          onRefresh = {},
          readCallbacks = FeedReadCallbacks(onToggleReadItems = { taps++ }),
      )
    }

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_show_read_feed_items))
        .assertDoesNotExist()
    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_hide_read_feed_items))
        .performClick()

    assertEquals(1, taps)
  }

  @Test
  fun `two taps on the switch before the screen shows the new choice are two taps`() {
    var taps = 0
    val chosen = mutableListOf<Boolean>()
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item),
          onRefresh = {},
          readCallbacks =
              FeedReadCallbacks(
                  onShowReadItems = { chosen.add(it) },
                  onToggleReadItems = { taps++ },
              ),
      )
    }

    repeat(2) {
      composeTestRule
          .onNodeWithContentDescription(getTestString(R.string.cd_show_read_feed_items))
          .performClick()
    }

    assertEquals(2, taps)
    assertTrue(chosen.isEmpty(), "the switch does not ask for one choice twice: $chosen")
  }

  @Test
  fun `read items can be shown in read-only mode`() {
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(item), onRefresh = {}, isReadOnly = true)
    }

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_show_read_feed_items))
        .assertIsDisplayed()
  }

  @Test
  fun `the top bar marks the articles on screen read`() {
    var taps = 0
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item, secondItem),
          onRefresh = {},
          readCallbacks = FeedReadCallbacks(onMarkTabRead = { taps++ }),
      )
    }

    onMarkTabReadAction().assertIsEnabled().performClick()

    assertEquals(1, taps)
  }

  @Test
  fun `the articles on screen can be marked read in read-only mode`() {
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(item), onRefresh = {}, isReadOnly = true)
    }

    onMarkTabReadAction().assertIsEnabled()
  }

  @Test
  fun `marking the articles on screen read is disabled when every one of them is read`() {
    composeTestRule.setContent {
      FeedScreen(
          uiState =
              loaded(item, secondItem).copy(areReadItemsShown = true).hiding(item, secondItem),
          onRefresh = {},
      )
    }

    onMarkTabReadAction().assertIsNotEnabled()
  }

  @Test
  fun `marking the articles on screen read is disabled on a tab whose every article is read`() {
    composeTestRule.setContent {
      FeedScreen(
          uiState = categorized.copy(selectedCategory = "Tech").hiding(techItem),
          onRefresh = {},
      )
    }

    onMarkTabReadAction().assertIsNotEnabled()
  }

  @Test
  fun `marking the articles on screen read is disabled while the timeline loads`() {
    composeTestRule.setContent { FeedScreen(uiState = FeedUiState(), onRefresh = {}) }

    onMarkTabReadAction().assertIsNotEnabled()
  }

  @Test
  fun `marking the articles on screen read ignores taps until the pager reaches a tapped tab`() {
    var taps = 0
    composeTestRule.setContent {
      CategorizedFeedScreen(readCallbacks = FeedReadCallbacks(onMarkTabRead = { taps++ }))
    }
    val techTab = onTab("Tech")

    composeTestRule.mainClock.autoAdvance = false
    techTab.performClick()
    repeat(3) { composeTestRule.mainClock.advanceTimeByFrame() }

    onMarkTabReadAction().assertIsEnabled().performClick()
    assertEquals(0, taps)

    composeTestRule.mainClock.autoAdvance = true
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Kotlin release").assertIsDisplayed()
    onMarkTabReadAction().assertIsEnabled().performClick()
    assertEquals(1, taps)
  }

  @Test
  fun `a timeline whose every item is read says so and offers to show all articles`() {
    val chosen = mutableListOf<Boolean>()
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item).hiding(item),
          onRefresh = {},
          readCallbacks = FeedReadCallbacks(onShowReadItems = { chosen.add(it) }),
      )
    }

    composeTestRule.onNodeWithText("Hello feeds").assertDoesNotExist()
    composeTestRule
        .onNodeWithText(getTestString(R.string.message_feed_all_read))
        .assertIsDisplayed()
    composeTestRule.onNodeWithText(getTestString(R.string.message_no_feeds)).assertDoesNotExist()
    composeTestRule
        .onNodeWithText(getTestString(R.string.button_add_first_feed))
        .assertDoesNotExist()

    composeTestRule
        .onNodeWithText(getTestString(R.string.button_show_all_feed_items))
        .performClick()

    assertEquals(listOf(true), chosen)
  }

  @Test
  fun `a grid whose every item is read says so and offers to show all articles`() {
    val chosen = mutableListOf<Boolean>()
    composeTestRule.setContent {
      FeedScreen(
          uiState = grid(item).hiding(item),
          onRefresh = {},
          readCallbacks = FeedReadCallbacks(onShowReadItems = { chosen.add(it) }),
      )
    }

    composeTestRule
        .onNodeWithText(getTestString(R.string.message_feed_all_read))
        .assertIsDisplayed()
    composeTestRule
        .onNodeWithText(getTestString(R.string.button_show_all_feed_items))
        .performClick()

    assertEquals(listOf(true), chosen)
  }

  @Test
  fun `feeds that failed are still listed above the all read notice`() {
    val failure = FeedFetchFailure("https://broken.example/feed", IOException("timeout"))
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(item, failedFeeds = listOf(failure)).hiding(item), onRefresh = {})
    }

    val notice = composeTestRule.onNodeWithText("https://broken.example/feed").getBoundsInRoot()
    val allRead =
        composeTestRule
            .onNodeWithText(getTestString(R.string.message_feed_all_read))
            .assertIsDisplayed()
            .getBoundsInRoot()
    assertTrue(notice.bottom <= allRead.top, "notice  should be above ")
  }

  @Test
  fun `a timeline with an unread item left does not say that all is read`() {
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(item, secondItem).hiding(item), onRefresh = {})
    }

    composeTestRule
        .onNodeWithText(getTestString(R.string.message_feed_all_read))
        .assertDoesNotExist()
  }

  @Test
  fun `only the page of the category whose every item is read says so`() {
    var uiState by mutableStateOf(categorized.hiding(techItem))
    composeTestRule.setContent {
      FeedScreen(
          uiState = uiState,
          onRefresh = {},
          onSelectCategory = { uiState = uiState.copy(selectedCategory = it) },
      )
    }

    composeTestRule.onNodeWithText("Election results").assertIsDisplayed()
    composeTestRule
        .onNodeWithText(getTestString(R.string.message_feed_all_read))
        .assertIsNotDisplayed()

    onTab("Tech").performClick()
    composeTestRule.waitForIdle()

    composeTestRule
        .onNodeWithText(getTestString(R.string.message_feed_all_read))
        .assertIsDisplayed()
  }

  @Test
  fun `a category page without any item does not say that all is read`() {
    composeTestRule.setContent {
      FeedScreen(
          uiState =
              loaded(item)
                  .hiding(item)
                  .copy(categories = listOf("Quiet"), selectedCategory = "Quiet"),
          onRefresh = {},
      )
    }

    composeTestRule.onNodeWithText("Quiet").assertIsSelected()
    composeTestRule
        .onNodeWithText(getTestString(R.string.message_feed_all_read))
        .assertIsNotDisplayed()
  }

  @Test
  fun `pulling down on the all read notice refreshes the timeline`() {
    var refreshed = false
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(item).hiding(item), onRefresh = { refreshed = true })
    }

    composeTestRule.onRoot().performTouchInput {
      swipeDown(startY = height * PULL_START_FRACTION, endY = bottom)
    }
    composeTestRule.waitForIdle()

    assertTrue(refreshed, "pulling down should refresh")
  }

  @Test
  fun `an unread card offers to mark the item read below its bookmark action`() {
    composeTestRule.setContent { FeedScreen(uiState = loaded(item), onRefresh = {}) }

    val bookmark = onBookmarkAction().assertIsDisplayed().getBoundsInRoot()
    val markRead = onMarkReadAction().assertIsDisplayed().getBoundsInRoot()
    assertTrue(markRead.top >= bookmark.bottom, " should be below ")
    assertTrue(abs((markRead.left - bookmark.left).value) < 1f, ", ")
  }

  @Test
  fun `an unread grid card offers to mark the item read left of its bookmark action`() {
    composeTestRule.setContent { FeedScreen(uiState = grid(item), onRefresh = {}) }

    val bookmark = onBookmarkAction().assertIsDisplayed().getBoundsInRoot()
    val markRead = onMarkReadAction().assertIsDisplayed().getBoundsInRoot()
    assertTrue(markRead.right <= bookmark.left, " should be left of ")
    assertTrue(abs((markRead.top - bookmark.top).value) < 1f, ", ")
  }

  @Test
  fun `marking an item read reports that item`() {
    val marked = mutableListOf<FeedItemKey>()
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item, secondItem),
          onRefresh = {},
          readCallbacks = FeedReadCallbacks(onMarkRead = { marked.add(it.key) }),
      )
    }

    composeTestRule
        .onAllNodesWithContentDescription(getTestString(R.string.cd_mark_feed_item_read))[1]
        .performClick()

    assertEquals(listOf(secondItem.key), marked)
  }

  @Test
  fun `marking an item read from a grid card reports that item`() {
    val marked = mutableListOf<FeedItemKey>()
    composeTestRule.setContent {
      FeedScreen(
          uiState = grid(item),
          onRefresh = {},
          readCallbacks = FeedReadCallbacks(onMarkRead = { marked.add(it.key) }),
      )
    }

    onMarkReadAction().performClick()

    assertEquals(listOf(item.key), marked)
  }

  @Test
  fun `marking an item read does not open it`() {
    var opened: FeedItem? = null
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(item), onRefresh = {}, onOpenItem = { opened = it })
    }

    onMarkReadAction().performClick()

    assertNull(opened, "the item should not open")
  }

  @Test
  fun `a read card does not offer to mark the item read`() {
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(item).hiding(item).copy(areReadItemsShown = true), onRefresh = {})
    }

    onReadCard("Hello feeds").assertIsDisplayed()
    onMarkReadAction().assertDoesNotExist()
    onBookmarkAction().assertIsDisplayed()
  }

  @Test
  fun `a read grid card does not offer to mark the item read`() {
    composeTestRule.setContent {
      FeedScreen(uiState = grid(item).hiding(item).copy(areReadItemsShown = true), onRefresh = {})
    }

    onMarkReadAction().assertDoesNotExist()
    onBookmarkAction().assertIsDisplayed()
  }

  @Test
  fun `an item can be marked read in read-only mode`() {
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(item), onRefresh = {}, isReadOnly = true)
    }

    onBookmarkAction().assertDoesNotExist()
    onMarkReadAction().assertIsDisplayed()
  }

  @Test
  fun `an item without a link can be marked read`() {
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(item.copy(link = null)), onRefresh = {})
    }

    onBookmarkAction().assertDoesNotExist()
    onMarkReadAction().assertIsDisplayed()
  }

  @Test
  fun `the mark read action takes the place of a hidden bookmark action`() {
    var isReadOnly by mutableStateOf(false)
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(item), onRefresh = {}, isReadOnly = isReadOnly)
    }
    val bookmark = onBookmarkAction().getBoundsInRoot()

    isReadOnly = true
    composeTestRule.waitForIdle()

    assertEquals(bookmark, onMarkReadAction().getBoundsInRoot())
  }

  @Test
  fun `a grid card can be marked read in read-only mode`() {
    composeTestRule.setContent {
      FeedScreen(uiState = grid(item), onRefresh = {}, isReadOnly = true)
    }

    onBookmarkAction().assertDoesNotExist()
    onMarkReadAction().assertIsDisplayed()
  }

  @Test
  fun `a marking that can be undone is announced with an offer to undo it`() {
    val undone = mutableListOf<Set<FeedItemKey>>()
    val dismissed = mutableListOf<Set<FeedItemKey>>()
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item, secondItem).hiding(item).copy(undoableRead = setOf(item.key)),
          onRefresh = {},
          readCallbacks =
              FeedReadCallbacks(
                  onUndoMarkRead = { undone.add(it) },
                  onUndoDismissed = { dismissed.add(it) },
              ),
      )
    }

    composeTestRule
        .onNodeWithText(getTestString(R.string.message_feed_item_marked_read))
        .assertIsDisplayed()
    composeTestRule.onNodeWithText(getTestString(R.string.button_undo)).performClick()
    composeTestRule.waitForIdle()

    assertEquals(listOf(setOf(item.key)), undone)
    assertTrue(dismissed.isEmpty(), "an undone marking is not also reported as run out")
  }

  @Test
  fun `an offer to undo ends when its snackbar leaves the screen`() {
    val undone = mutableListOf<Set<FeedItemKey>>()
    val dismissed = mutableListOf<Set<FeedItemKey>>()
    var isShown by mutableStateOf(true)
    composeTestRule.setContent {
      if (isShown) {
        FeedScreen(
            uiState = loaded(item, secondItem).hiding(item).copy(undoableRead = setOf(item.key)),
            onRefresh = {},
            readCallbacks =
                FeedReadCallbacks(
                    onUndoMarkRead = { undone.add(it) },
                    onUndoDismissed = { dismissed.add(it) },
                ),
        )
      }
    }
    composeTestRule.onNodeWithText(getTestString(R.string.button_undo)).assertIsDisplayed()

    isShown = false
    composeTestRule.waitForIdle()

    assertEquals(listOf(setOf(item.key)), dismissed)
    assertTrue(undone.isEmpty(), "leaving the screen undoes nothing")
  }

  @Test
  fun `leaving the screen with nothing to undo reports nothing`() {
    val dismissed = mutableListOf<Set<FeedItemKey>>()
    var isShown by mutableStateOf(true)
    composeTestRule.setContent {
      if (isShown) {
        FeedScreen(
            uiState = loaded(item),
            onRefresh = {},
            readCallbacks = FeedReadCallbacks(onUndoDismissed = { dismissed.add(it) }),
        )
      }
    }

    isShown = false
    composeTestRule.waitForIdle()

    assertTrue(dismissed.isEmpty(), "nothing was on offer: $dismissed")
  }

  @Test
  fun `a marking of several articles is announced with their number and undone together`() {
    val undone = mutableListOf<Set<FeedItemKey>>()
    val marked = setOf(item.key, secondItem.key)
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item, secondItem).hiding(item, secondItem).copy(undoableRead = marked),
          onRefresh = {},
          readCallbacks = FeedReadCallbacks(onUndoMarkRead = { undone.add(it) }),
      )
    }

    composeTestRule
        .onNodeWithText(getTestQuantityString(R.plurals.message_feed_marked_read, 2))
        .assertIsDisplayed()
    composeTestRule.onNodeWithText(getTestString(R.string.button_undo)).performClick()
    composeTestRule.waitForIdle()

    assertEquals(listOf(marked), undone)
  }

  @Test
  fun `nothing is announced when no marking can be undone`() {
    composeTestRule.setContent { FeedScreen(uiState = loaded(item), onRefresh = {}) }

    composeTestRule
        .onNodeWithText(getTestString(R.string.message_feed_item_marked_read))
        .assertDoesNotExist()
    composeTestRule.onNodeWithText(getTestString(R.string.button_undo)).assertDoesNotExist()
  }

  @Test
  fun `the offer to undo goes away by itself and is reported as run out`() {
    val undone = mutableListOf<Set<FeedItemKey>>()
    val dismissed = mutableListOf<Set<FeedItemKey>>()
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item, secondItem).hiding(item).copy(undoableRead = setOf(item.key)),
          onRefresh = {},
          readCallbacks =
              FeedReadCallbacks(
                  onUndoMarkRead = { undone.add(it) },
                  onUndoDismissed = { dismissed.add(it) },
              ),
      )
    }
    composeTestRule.onNodeWithText(getTestString(R.string.button_undo)).assertIsDisplayed()

    composeTestRule.waitUntil(UNDO_OFFER_TIMEOUT_MILLIS) { dismissed.isNotEmpty() }

    assertEquals(listOf(setOf(item.key)), dismissed)
    assertTrue(undone.isEmpty(), "nothing is undone without the user asking")
    composeTestRule.onNodeWithText(getTestString(R.string.button_undo)).assertDoesNotExist()
  }

  @Test
  fun `undo after a second marking undoes the second one only`() {
    val undone = mutableListOf<Set<FeedItemKey>>()
    val dismissed = mutableListOf<Set<FeedItemKey>>()
    var uiState by
        mutableStateOf(loaded(item, secondItem).hiding(item).copy(undoableRead = setOf(item.key)))
    composeTestRule.setContent {
      FeedScreen(
          uiState = uiState,
          onRefresh = {},
          readCallbacks =
              FeedReadCallbacks(
                  onUndoMarkRead = { undone.add(it) },
                  onUndoDismissed = { dismissed.add(it) },
              ),
      )
    }
    composeTestRule.onNodeWithText(getTestString(R.string.button_undo)).assertIsDisplayed()

    uiState = uiState.hiding(item, secondItem).copy(undoableRead = setOf(secondItem.key))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText(getTestString(R.string.button_undo)).performClick()
    composeTestRule.waitForIdle()

    assertEquals(listOf(setOf(secondItem.key)), undone)
    assertTrue(dismissed.isEmpty(), "the replaced offer is not reported as run out: ")
  }

  @Test
  fun `a list card keeps its height when its item becomes read`() {
    val (unread, read) = cardHeightUnreadThenRead(loaded(item), isReadOnly = false)

    assertEquals(unread, read)
  }

  @Test
  fun `a list card without a bookmark action keeps its height when its item becomes read`() {
    val (unread, read) = cardHeightUnreadThenRead(loaded(item), isReadOnly = true)

    assertEquals(unread, read)
  }

  @Test
  fun `a grid card keeps its height when its item becomes read`() {
    val (unread, read) = cardHeightUnreadThenRead(grid(item), isReadOnly = false)

    assertEquals(unread, read)
  }

  @Test
  fun `a grid card without a bookmark action keeps its height when its item becomes read`() {
    val (unread, read) = cardHeightUnreadThenRead(grid(item), isReadOnly = true)

    assertEquals(unread, read)
  }

  @Test
  fun `the title and the image of a read card are drawn fainter than when it was unread`() {
    var uiState by mutableStateOf(loaded(item))
    composeTestRule.setContent {
      FeedScreen(
          uiState = uiState,
          onRefresh = {},
          articleImages = mapOf("https://blog.example/hello" to null),
      )
    }
    val unreadTitle = contrastOf("Hello feeds")
    val unreadImage = contrastOf(NO_IMAGE)

    uiState = uiState.copy(readItems = setOf(item.key))
    composeTestRule.waitForIdle()

    assertTrue(contrastOf("Hello feeds") < unreadTitle, "the title should be fainter")
    assertTrue(contrastOf(NO_IMAGE) < unreadImage, "the image should be fainter")
  }

  @Test
  fun `the title and the image of a read grid card are drawn fainter than when it was unread`() {
    var uiState by mutableStateOf(grid(item))
    composeTestRule.setContent {
      FeedScreen(
          uiState = uiState,
          onRefresh = {},
          articleImages = mapOf("https://blog.example/hello" to null),
      )
    }
    val unreadTitle = contrastOf("Hello feeds")
    val unreadImage = contrastOf(NO_IMAGE)

    uiState = uiState.copy(readItems = setOf(item.key))
    composeTestRule.waitForIdle()

    assertTrue(contrastOf("Hello feeds") < unreadTitle, "the title should be fainter")
    assertTrue(contrastOf(NO_IMAGE) < unreadImage, "the image should be fainter")
  }

  @Test
  fun `the actions of a read card are drawn as strongly as when it was unread`() {
    var uiState by mutableStateOf(loaded(item))
    composeTestRule.setContent { FeedScreen(uiState = uiState, onRefresh = {}) }
    val unread = contrastOf(onBookmarkAction().captureToImage().toPixelMap())

    uiState = uiState.copy(readItems = setOf(item.key))
    composeTestRule.waitForIdle()

    assertEquals(unread, contrastOf(onBookmarkAction().captureToImage().toPixelMap()))
  }

  @Test
  fun `the button of the all read notice can be scrolled to on a short screen with large text`() {
    composeTestRule.setContent {
      ShortScreenWithLargeText { FeedScreen(uiState = loaded(item).hiding(item), onRefresh = {}) }
    }

    assertCanBeScrolledIntoView(getTestString(R.string.message_feed_all_read))
    assertCanBeScrolledIntoView(getTestString(R.string.button_show_all_feed_items), BUTTON_HEIGHT)
  }

  @Test
  fun `the all read notice under a failed feed can be scrolled to on a short screen`() {
    val failure = FeedFetchFailure("https://broken.example/feed", IOException("timeout"))
    composeTestRule.setContent {
      ShortScreenWithLargeText {
        FeedScreen(
            uiState = loaded(item, failedFeeds = listOf(failure)).hiding(item),
            onRefresh = {},
        )
      }
    }

    assertCanBeScrolledIntoView("https://broken.example/feed")
    assertCanBeScrolledIntoView(getTestString(R.string.button_show_all_feed_items), BUTTON_HEIGHT)
  }

  @Test
  fun `the button of the empty state can be scrolled to on a short screen with large text`() {
    composeTestRule.setContent {
      ShortScreenWithLargeText {
        FeedScreen(uiState = FeedUiState(content = FeedUiState.Content.Empty), onRefresh = {})
      }
    }

    assertCanBeScrolledIntoView(getTestString(R.string.message_no_feeds))
    assertCanBeScrolledIntoView(getTestString(R.string.button_add_first_feed), BUTTON_HEIGHT)
  }

  @Test
  fun `the retry button of an error can be scrolled to on a short screen with large text`() {
    composeTestRule.setContent {
      ShortScreenWithLargeText {
        FeedScreen(
            uiState = FeedUiState(content = FeedUiState.Content.Error(FeedLoadError.NoUserRelays)),
            onRefresh = {},
        )
      }
    }

    composeTestRule
        .onNodeWithText(getTestString(R.string.error_feed_no_user_relays))
        .performScrollTo()
        .assertIsDisplayed()
    assertCanBeScrolledIntoView(getTestString(R.string.button_retry), BUTTON_HEIGHT)
  }

  @Test
  fun `empty state says there are no feeds yet`() {
    composeTestRule.setContent {
      FeedScreen(uiState = FeedUiState(content = FeedUiState.Content.Empty), onRefresh = {})
    }

    composeTestRule.onNodeWithText(getTestString(R.string.message_no_feeds)).assertIsDisplayed()
  }

  @Test
  fun `feeds that failed are listed in a notice above the items`() {
    val failure = FeedFetchFailure("https://broken.example/feed", IOException("timeout"))
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(item, failedFeeds = listOf(failure)), onRefresh = {})
    }

    composeTestRule
        .onNodeWithText(getTestString(R.string.message_feeds_partially_failed))
        .assertIsDisplayed()
    composeTestRule.onNodeWithText("https://broken.example/feed").assertIsDisplayed()
    composeTestRule.onNodeWithText("Hello feeds").assertIsDisplayed()
  }

  @Test
  fun `error state explains the reason and retries`() {
    var retried = false
    composeTestRule.setContent {
      FeedScreen(
          uiState = FeedUiState(content = FeedUiState.Content.Error(FeedLoadError.NoUserRelays)),
          onRefresh = { retried = true },
      )
    }

    composeTestRule
        .onNodeWithText(getTestString(R.string.error_feed_no_user_relays))
        .assertIsDisplayed()
    composeTestRule.onNodeWithText(getTestString(R.string.button_retry)).performClick()

    assertTrue(retried, "retry should reload the timeline")
  }

  @Test
  fun `top bar action opens the subscribed feeds`() {
    var opened = false
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item),
          onRefresh = {},
          onManageSubscriptions = { opened = true },
          isReadOnly = false,
      )
    }

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_manage_feed_subscriptions))
        .performClick()

    assertTrue(opened, "the subscribed feeds should open")
  }

  @Test
  fun `top bar action is hidden in read-only mode`() {
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(item), onRefresh = {}, isReadOnly = true)
    }

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_manage_feed_subscriptions))
        .assertDoesNotExist()
  }

  @Test
  fun `empty state offers to add a feed`() {
    var opened = false
    composeTestRule.setContent {
      FeedScreen(
          uiState = FeedUiState(content = FeedUiState.Content.Empty),
          onRefresh = {},
          onManageSubscriptions = { opened = true },
          isReadOnly = false,
      )
    }

    composeTestRule.onNodeWithText(getTestString(R.string.button_add_first_feed)).performClick()

    assertTrue(opened, "the subscribed feeds should open")
  }

  @Test
  fun `empty state does not offer to add a feed in read-only mode`() {
    composeTestRule.setContent {
      FeedScreen(
          uiState = FeedUiState(content = FeedUiState.Content.Empty),
          onRefresh = {},
          isReadOnly = true,
      )
    }

    composeTestRule.onNodeWithText(getTestString(R.string.message_no_feeds)).assertIsDisplayed()
    composeTestRule
        .onNodeWithText(getTestString(R.string.button_add_first_feed))
        .assertDoesNotExist()
  }

  @Test
  fun `category tabs follow the All tab`() {
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(item).copy(categories = listOf("News", "Tech")), onRefresh = {})
    }

    composeTestRule.onNodeWithText(getTestString(R.string.tab_all_feeds)).assertIsSelected()
    composeTestRule.onNodeWithText("News").assertIsDisplayed().assertIsNotSelected()
    onTab("Tech").assertIsDisplayed().assertIsNotSelected()
  }

  @Test
  fun `selecting a category tab passes its name`() {
    val selected = mutableListOf<String?>()
    composeTestRule.setContent {
      FeedScreen(
          uiState = loaded(item).copy(categories = listOf("News", "Tech")),
          onRefresh = {},
          onSelectCategory = { selected.add(it) },
      )
    }

    onTab("Tech").performClick()

    assertEquals(listOf<String?>("Tech"), selected)
  }

  @Test
  fun `selecting the All tab passes no category`() {
    val selected = mutableListOf<String?>()
    composeTestRule.setContent {
      FeedScreen(
          uiState =
              loaded(item).copy(categories = listOf("News", "Tech"), selectedCategory = "Tech"),
          onRefresh = {},
          onSelectCategory = { selected.add(it) },
      )
    }

    composeTestRule.onNodeWithText("Tech").assertIsSelected()
    onTab(getTestString(R.string.tab_all_feeds)).performClick()

    assertEquals(listOf<String?>(null), selected)
  }

  @Test
  fun `the page of the selected category shows only its items`() {
    composeTestRule.setContent {
      FeedScreen(uiState = categorized.copy(selectedCategory = "Tech"), onRefresh = {})
    }

    composeTestRule.onNodeWithText("Kotlin release").assertIsDisplayed()
    composeTestRule.onNodeWithText("Hello feeds").assertDoesNotExist()
    composeTestRule.onNodeWithText("Election results").assertDoesNotExist()
  }

  @Test
  fun `swiping left moves to the next tab and shows its items`() {
    composeTestRule.setContent { CategorizedFeedScreen() }

    composeTestRule.onRoot().performTouchInput { swipeLeft() }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("News").assertIsSelected()
    composeTestRule.onNodeWithText("Election results").assertIsDisplayed()
    composeTestRule.onNodeWithText("Hello feeds").assertIsNotDisplayed()
    composeTestRule.onNodeWithText("Kotlin release").assertIsNotDisplayed()
  }

  @Test
  fun `swiping right returns to the previous tab`() {
    composeTestRule.setContent { CategorizedFeedScreen() }

    composeTestRule.onRoot().performTouchInput { swipeLeft() }
    composeTestRule.waitForIdle()
    composeTestRule.onRoot().performTouchInput { swipeRight() }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText(getTestString(R.string.tab_all_feeds)).assertIsSelected()
    composeTestRule.onNodeWithText("Hello feeds").assertIsDisplayed()
  }

  @Test
  fun `tapping a tab moves the pager to its category`() {
    composeTestRule.setContent { CategorizedFeedScreen() }

    onTab("Tech").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Tech").assertIsSelected()
    composeTestRule.onNodeWithText("Kotlin release").assertIsDisplayed()
    composeTestRule.onNodeWithText("Hello feeds").assertIsNotDisplayed()
  }

  @Test
  fun `the indicator rests under the tab swiped to`() {
    composeTestRule.setContent { CategorizedFeedScreen() }

    composeTestRule.onRoot().performTouchInput { swipeLeft() }
    composeTestRule.waitForIdle()

    val indicator =
        composeTestRule.onNodeWithTag("tabIndicator", useUnmergedTree = true).getBoundsInRoot()
    val newsTab = composeTestRule.onNodeWithText("News").getBoundsInRoot()
    val indicatorCenter = (indicator.left + indicator.right) / 2
    assertTrue(
        indicatorCenter > newsTab.left && indicatorCenter < newsTab.right,
        "indicator center  should be under the News tab ",
    )
  }

  @Test
  fun `two category tabs share the width evenly`() {
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(newsItem, item).copy(categories = listOf("News")), onRefresh = {})
    }

    assertTabIsHalfTheScreen(getTestString(R.string.tab_all_feeds))
    assertTabIsHalfTheScreen("News")
  }

  @Test
  fun `each of three or more category tabs is half the width of the screen`() {
    composeTestRule.setContent { CategorizedFeedScreen() }

    assertTabIsHalfTheScreen(getTestString(R.string.tab_all_feeds))
    assertTabIsHalfTheScreen("News")
  }

  @Test
  fun `two category tabs have no list of every category`() {
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(newsItem, item).copy(categories = listOf("News")), onRefresh = {})
    }

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_show_all_categories))
        .assertDoesNotExist()
  }

  @Test
  fun `choosing a category from the list of every category shows its page`() {
    composeTestRule.setContent { CategorizedFeedScreen() }

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_show_all_categories))
        .performClick()
    composeTestRule.onNode(hasText("Art") and hasAnyAncestor(isPopup())).performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Art").assertIsSelected()
    composeTestRule.onNodeWithText("Gallery opening").assertIsDisplayed()
  }

  @Test
  fun `the indicator is centered under the selected tab`() {
    composeTestRule.setContent { CategorizedFeedScreen(initialCategory = "Tech") }
    composeTestRule.waitForIdle()

    val indicator =
        composeTestRule.onNodeWithTag("tabIndicator", useUnmergedTree = true).getBoundsInRoot()
    val techTab = composeTestRule.onNodeWithText("Tech").getBoundsInRoot()
    val indicatorCenter = (indicator.left + indicator.right) / 2
    val tabCenter = (techTab.left + techTab.right) / 2
    assertTrue(
        abs((indicatorCenter - tabCenter).value) < 1f,
        "indicator center $indicatorCenter should match the Tech tab center $tabCenter",
    )
  }

  @Test
  fun `pulling down on a category page refreshes the timeline`() {
    var refreshed = false
    composeTestRule.setContent {
      CategorizedFeedScreen(initialCategory = "Tech", onRefresh = { refreshed = true })
    }

    composeTestRule.onRoot().performTouchInput {
      swipeDown(startY = height * PULL_START_FRACTION, endY = bottom)
    }
    composeTestRule.waitForIdle()

    assertTrue(refreshed, "pulling down should refresh")
  }

  @Test
  fun `only cards on the shown page ask for their article image`() {
    val requested = mutableListOf<String>()
    composeTestRule.setContent {
      CategorizedFeedScreen(initialCategory = "News", onLoadArticleImage = { requested.add(it) })
    }
    composeTestRule.waitForIdle()

    assertEquals(listOf(newsItem.link), requested)
  }

  @Test
  fun `the page beyond the one swiped to does not ask for article images`() {
    val requested = mutableListOf<String>()
    composeTestRule.setContent {
      CategorizedFeedScreen(initialCategory = "News", onLoadArticleImage = { requested.add(it) })
    }

    composeTestRule.onRoot().performTouchInput { swipeLeft() }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Tech").assertIsSelected()
    assertTrue(techItem.link in requested, "the card swiped to should ask")
    assertTrue(artItem.link !in requested, "the card on the next page should not ask yet")
  }

  @Test
  fun `the pager shows All when the selected category disappears`() {
    val selected = mutableListOf<String?>()
    var uiState by mutableStateOf(categorized.copy(selectedCategory = "Art"))
    composeTestRule.setContent {
      FeedScreen(uiState = uiState, onRefresh = {}, onSelectCategory = { selected.add(it) })
    }
    composeTestRule.onNodeWithText("Gallery opening").assertIsDisplayed()

    uiState = loaded(newsItem, techItem, item).copy(categories = listOf("News", "Tech"))
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText(getTestString(R.string.tab_all_feeds)).assertIsSelected()
    composeTestRule.onNodeWithText("Hello feeds").assertIsDisplayed()
    assertTrue(selected.isEmpty(), "no category should be selected by the pager")
  }

  @Test
  fun `swiping without categories keeps the single list`() {
    val selected = mutableListOf<String?>()
    composeTestRule.setContent {
      FeedScreen(uiState = loaded(item), onRefresh = {}, onSelectCategory = { selected.add(it) })
    }

    composeTestRule.onRoot().performTouchInput { swipeLeft() }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Hello feeds").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tabIndicator", useUnmergedTree = true).assertDoesNotExist()
    assertTrue(selected.isEmpty(), "no category should be selected")
  }

  @Test
  fun `no tabs are shown when no feed has a category`() {
    composeTestRule.setContent { FeedScreen(uiState = loaded(item), onRefresh = {}) }

    composeTestRule.onNodeWithText(getTestString(R.string.tab_all_feeds)).assertDoesNotExist()
  }

  @Test
  fun `drawer button opens the drawer`() {
    var opened = false
    composeTestRule.setContent {
      FeedScreen(
          uiState = FeedUiState(content = FeedUiState.Content.Empty),
          onRefresh = {},
          onOpenDrawer = { opened = true },
      )
    }

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_open_menu))
        .performClick()

    assertTrue(opened, "drawer should open")
  }

  @Test
  fun `grid mode lays the cards out side by side`() {
    val second = item.copy(id = "2", title = "Second post", link = "https://blog.example/2")
    composeTestRule.setContent { FeedScreen(uiState = grid(item, second), onRefresh = {}) }

    val first = composeTestRule.onNodeWithText("Hello feeds").getBoundsInRoot()
    val next = composeTestRule.onNodeWithText("Second post").getBoundsInRoot()
    assertTrue(next.left > first.right, "second card $next should be right of the first $first")
    assertTrue(abs((next.top - first.top).value) < 1f, "cards should share a row: $first, $next")
  }

  @Test
  fun `the actions of a grid card sit at its end however short its text is`() {
    val short = item.copy(id = "s", title = "Rex", feedTitle = "a", publishedAt = null)
    val long = item.copy(id = "l", title = "A title long enough to fill two lines of a grid card")
    composeTestRule.setContent { FeedScreen(uiState = grid(short, long), onRefresh = {}) }

    val bookmarks =
        composeTestRule.onAllNodesWithContentDescription(
            getTestString(R.string.cd_bookmark_feed_item)
        )
    val shortCardEnd = composeTestRule.onNodeWithText("Rex").getBoundsInRoot().right
    val longCardEnd = composeTestRule.onNodeWithText(long.title).getBoundsInRoot().right
    val shortInset = shortCardEnd - bookmarks[0].getBoundsInRoot().right
    val longInset = longCardEnd - bookmarks[1].getBoundsInRoot().right
    assertTrue(
        abs((shortInset - longInset).value) < 1f,
        "bookmark action is $shortInset from the end of the short card, $longInset of the long one",
    )
  }

  @Test
  fun `grid card shows the image above the title`() {
    composeTestRule.setContent {
      FeedScreen(
          uiState = grid(item.copy(imageUrl = "https://blog.example/hello.png")),
          onRefresh = {},
      )
    }

    val image = onItemImage().getBoundsInRoot()
    val title =
        composeTestRule.onNodeWithText("Hello feeds", useUnmergedTree = true).getBoundsInRoot()
    assertTrue(image.bottom <= title.top, "image $image should be above the title $title")
  }

  @Test
  fun `tapping a grid card opens it`() {
    var opened: FeedItem? = null
    composeTestRule.setContent {
      FeedScreen(uiState = grid(item), onRefresh = {}, onOpenItem = { opened = it })
    }

    composeTestRule.onNodeWithText("Hello feeds").performClick()

    assertEquals(item.feedUrl to item.id, opened?.let { it.feedUrl to it.id })
  }

  @Test
  fun `grid card bookmark action passes the link and title of the item`() {
    var bookmarked: Pair<String, String>? = null
    composeTestRule.setContent {
      FeedScreen(
          uiState = grid(item),
          onRefresh = {},
          onBookmarkItem = { link, title -> bookmarked = link to title },
      )
    }

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_bookmark_feed_item))
        .performClick()

    assertEquals("https://blog.example/hello" to "Hello feeds", bookmarked)
  }

  @Test
  fun `grid card bookmark action is hidden in read-only mode`() {
    composeTestRule.setContent {
      FeedScreen(uiState = grid(item), onRefresh = {}, isReadOnly = true)
    }

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_bookmark_feed_item))
        .assertDoesNotExist()
  }

  @Test
  fun `only grid cards that are shown ask for their article image`() {
    val many =
        (1..50).map { index ->
          item.copy(id = "$index", title = "Item $index", link = "https://blog.example/$index")
        }

    val requested = requestedArticleImages(grid(*many.toTypedArray()))

    assertTrue(requested.isNotEmpty(), "the cards on screen should ask")
    assertTrue("https://blog.example/50" !in requested, "a card far below should not ask yet")
  }

  @Test
  fun `the failed feeds notice spans the whole grid`() {
    val failure = FeedFetchFailure("https://broken.example/feed", IOException("timeout"))
    composeTestRule.setContent {
      FeedScreen(uiState = grid(item, failedFeeds = listOf(failure)), onRefresh = {})
    }

    val notice = composeTestRule.onNodeWithText("https://broken.example/feed").getBoundsInRoot()
    val card = composeTestRule.onNodeWithText("Hello feeds").getBoundsInRoot()
    assertTrue(
        notice.bottom <= card.top,
        "card $card should start below the notice $notice rather than in the next column",
    )
  }

  @Test
  fun `grid mode still shows the empty state`() {
    composeTestRule.setContent {
      FeedScreen(
          uiState =
              FeedUiState(
                  content = FeedUiState.Content.Empty,
                  displayMode = BookmarkDisplayMode.Grid,
              ),
          onRefresh = {},
      )
    }

    composeTestRule.onNodeWithText(getTestString(R.string.message_no_feeds)).assertIsDisplayed()
  }

  @Test
  fun `grid mode lays the cards of a category page out side by side`() {
    composeTestRule.setContent { CategorizedFeedScreen(displayMode = BookmarkDisplayMode.Grid) }

    val first = composeTestRule.onNodeWithText("Election results").getBoundsInRoot()
    val next = composeTestRule.onNodeWithText("Kotlin release").getBoundsInRoot()
    assertTrue(next.left > first.right, "second card $next should be right of the first $first")
    assertTrue(abs((next.top - first.top).value) < 1f, "cards should share a row: $first, $next")
  }

  @Test
  fun `swiping between category pages works in grid mode`() {
    composeTestRule.setContent {
      CategorizedFeedScreen(initialCategory = "News", displayMode = BookmarkDisplayMode.Grid)
    }

    composeTestRule.onRoot().performTouchInput { swipeLeft() }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Tech").assertIsSelected()
    composeTestRule.onNodeWithText("Kotlin release").assertIsDisplayed()
  }

  @Test
  fun `grid mode asks for article images only on the shown page`() {
    val requested = mutableListOf<String>()
    composeTestRule.setContent {
      CategorizedFeedScreen(
          initialCategory = "News",
          onLoadArticleImage = { requested.add(it) },
          displayMode = BookmarkDisplayMode.Grid,
      )
    }
    composeTestRule.waitForIdle()

    assertEquals(listOf(newsItem.link), requested)
  }

  @Test
  fun `pulling down on a grid page refreshes the timeline`() {
    var refreshed = false
    composeTestRule.setContent {
      CategorizedFeedScreen(
          initialCategory = "Tech",
          onRefresh = { refreshed = true },
          displayMode = BookmarkDisplayMode.Grid,
      )
    }

    composeTestRule.onRoot().performTouchInput {
      swipeDown(startY = height * PULL_START_FRACTION, endY = bottom)
    }
    composeTestRule.waitForIdle()

    assertTrue(refreshed, "pulling down should refresh")
  }

  companion object {
    private const val NO_IMAGE = "NO IMAGE"
    private const val PULL_START_FRACTION = 0.3f
    private val BUTTON_HEIGHT = 40.dp
    private const val UNDO_OFFER_TIMEOUT_MILLIS = 15_000L
  }
}
