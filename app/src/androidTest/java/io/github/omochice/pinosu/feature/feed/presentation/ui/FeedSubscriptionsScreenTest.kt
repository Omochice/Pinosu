package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.core.model.UnsignedNostrEvent
import io.github.omochice.pinosu.core.nip.nip78.Nip78
import io.github.omochice.pinosu.feature.feed.domain.model.FeedCandidate
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.domain.model.FeedSubscription
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedLoadError
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedSubscriptionsDialog
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedSubscriptionsMessage
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedSubscriptionsUiState
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.MarkFeedReadOutcome
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.MarkFeedReadUiState
import io.github.omochice.pinosu.getTestQuantityString
import io.github.omochice.pinosu.getTestString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule

class FeedSubscriptionsScreenTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val added = mutableListOf<String>()
  private val removed = mutableListOf<String>()
  private val categorized = mutableListOf<Pair<String, String?>>()
  private var confirmed = false
  private var dismissed = false
  private var retried = false
  private val markedAllRead = mutableListOf<String>()
  private val undoneMarkings = mutableListOf<Set<FeedItemKey>>()
  private var markReadOutcomesShown = 0
  private val openedFeeds = mutableListOf<Pair<String, String>>()

  private val callbacks =
      FeedSubscriptionsCallbacks(
          onNavigateUp = {},
          onRetry = { retried = true },
          onAdd = { added.add(it) },
          onRemove = { removed.add(it) },
          onSetCategory = { feedUrl, category -> categorized.add(feedUrl to category) },
          onConfirmPublicNotice = { confirmed = true },
          onDismissDialog = { dismissed = true },
          onMessageShown = {},
          onMarkAllRead = { markedAllRead.add(it) },
          onMarkReadOutcomeShown = { markReadOutcomesShown++ },
          onUndoMarkAllRead = { undoneMarkings.add(it) },
          onOpenFeed = { feedUrl, title -> openedFeeds.add(feedUrl to title) },
      )

  private val event =
      UnsignedNostrEvent(
          pubkey = "f".repeat(64),
          createdAt = 1L,
          kind = Nip78.KIND_APP_DATA,
          tags = emptyList(),
          content = "",
      )

  private fun loaded(vararg feedUrls: String, titles: Map<String, String> = emptyMap()) =
      FeedSubscriptionsUiState(
          content =
              FeedSubscriptionsUiState.Content.Loaded(feedUrls.map(::FeedSubscription), titles)
      )

  private fun show(
      uiState: FeedSubscriptionsUiState,
      isReadOnly: Boolean = false,
      markReadState: MarkFeedReadUiState = MarkFeedReadUiState(),
  ) {
    composeTestRule.setContent {
      FeedSubscriptionsScreen(
          uiState = uiState,
          callbacks = callbacks,
          isReadOnly = isReadOnly,
          markReadState = markReadState,
      )
    }
  }

  @Test
  fun `removing a feed passes its url`() {
    show(loaded(FEED))

    composeTestRule.onNodeWithText(FEED).assertIsDisplayed()
    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_remove_feed))
        .performClick()

    assertEquals(listOf(FEED), removed)
  }

  @Test
  fun `a feed with a known title shows the title instead of its url`() {
    show(loaded(FEED, titles = mapOf(FEED to TITLE)))

    composeTestRule.onNodeWithText(TITLE).assertIsDisplayed()
    composeTestRule.onNodeWithText(FEED).assertDoesNotExist()
  }

  @Test
  fun `a feed without a known title shows its url`() {
    show(loaded(FEED, OTHER_FEED, titles = mapOf(OTHER_FEED to TITLE)))

    composeTestRule.onNodeWithText(FEED).assertIsDisplayed()
    composeTestRule.onNodeWithText(TITLE).assertIsDisplayed()
  }

  @Test
  fun `removing a feed shown by its title passes its url`() {
    show(loaded(FEED, titles = mapOf(FEED to TITLE)))

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_remove_feed))
        .performClick()

    assertEquals(listOf(FEED), removed)
  }

  @Test
  fun `tapping a feed shown by its title opens it with that title`() {
    show(loaded(FEED, titles = mapOf(FEED to TITLE)))

    composeTestRule.onNodeWithText(TITLE).performClick()

    assertEquals(listOf(FEED to TITLE), openedFeeds)
  }

  @Test
  fun `tapping a feed without a known title opens it with its url as the title`() {
    show(loaded(FEED))

    composeTestRule.onNodeWithText(FEED).performClick()

    assertEquals(listOf(FEED to FEED), openedFeeds)
  }

  @Test
  fun `a feed can be opened in read-only mode`() {
    show(loaded(FEED, titles = mapOf(FEED to TITLE)), isReadOnly = true)

    composeTestRule.onNodeWithText(TITLE).performClick()

    assertEquals(listOf(FEED to TITLE), openedFeeds)
  }

  @Test
  fun `a feed is not opened while its items are being marked read`() {
    show(
        loaded(FEED, titles = mapOf(FEED to TITLE)),
        markReadState = MarkFeedReadUiState(isWorking = true),
    )

    composeTestRule.onNodeWithText(TITLE).performClick()

    assertTrue(openedFeeds.isEmpty())
  }

  @Test
  fun `add and remove are hidden in read-only mode`() {
    show(loaded(FEED), isReadOnly = true)

    composeTestRule.onNodeWithText(FEED).assertIsDisplayed()
    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_add_feed))
        .assertDoesNotExist()
    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_remove_feed))
        .assertDoesNotExist()
  }

  @Test
  fun `adding a feed submits the entered url`() {
    show(loaded())

    composeTestRule.onNodeWithContentDescription(getTestString(R.string.cd_add_feed)).performClick()
    composeTestRule.onNode(hasSetTextAction()).performTextInput("blog.example")
    composeTestRule.onNodeWithText(getTestString(R.string.button_add_feed)).performClick()

    assertEquals(listOf("blog.example"), added)
  }

  @Test
  fun `add and remove are disabled while a change is in progress`() {
    show(loaded(FEED).copy(isWorking = true))

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_add_feed))
        .assertIsNotEnabled()
    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_remove_feed))
        .assertIsNotEnabled()
  }

  @Test
  fun `picking one of several feeds adds it`() {
    val candidates =
        listOf(FeedCandidate(FEED, "Posts"), FeedCandidate("https://blog.example/comments", null))
    show(loaded().copy(dialog = FeedSubscriptionsDialog.ChooseCandidate(candidates)))

    composeTestRule
        .onNodeWithText(getTestString(R.string.dialog_title_choose_feed))
        .assertIsDisplayed()
    composeTestRule.onNodeWithText("https://blog.example/comments").assertIsDisplayed()
    composeTestRule.onNodeWithText("Posts").performClick()

    assertEquals(listOf(FEED), added)
  }

  @Test
  fun `the first list asks to confirm that it is public`() {
    show(loaded().copy(dialog = FeedSubscriptionsDialog.ConfirmPublicList(event)))

    composeTestRule
        .onNodeWithText(getTestString(R.string.dialog_title_feed_list_public))
        .assertIsDisplayed()
    composeTestRule.onNodeWithText(getTestString(R.string.button_publish_feed_list)).performClick()

    assertTrue(confirmed, "confirming continues publishing")
  }

  @Test
  fun `cancelling the public notice dismisses it`() {
    show(loaded().copy(dialog = FeedSubscriptionsDialog.ConfirmPublicList(event)))

    composeTestRule.onNodeWithText(getTestString(R.string.button_cancel)).performClick()

    assertTrue(dismissed, "cancelling abandons the change")
    assertTrue(!confirmed, "cancelling must not continue publishing")
  }

  @Test
  fun `a message is shown in a snackbar`() {
    show(loaded(FEED).copy(message = FeedSubscriptionsMessage.AlreadySubscribed))

    composeTestRule
        .onNodeWithText(getTestString(R.string.message_feed_already_subscribed))
        .assertIsDisplayed()
  }

  @Test
  fun `a list that cannot be loaded explains why and retries`() {
    show(
        FeedSubscriptionsUiState(
            content = FeedSubscriptionsUiState.Content.Error(FeedLoadError.AccessDenied)
        )
    )

    composeTestRule
        .onNodeWithText(getTestString(R.string.error_feed_access_denied))
        .assertIsDisplayed()
    composeTestRule.onNodeWithText(getTestString(R.string.button_retry)).performClick()

    assertTrue(retried, "retry loads the list again")
  }

  @Test
  fun `a feed row shows its category`() {
    show(loadedFeeds(FeedSubscription(FEED, "Tech")))

    composeTestRule.onNodeWithText("Tech").assertIsDisplayed()
  }

  @Test
  fun `setting a category submits the entered name for the feed`() {
    show(loaded(FEED))

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_set_feed_category))
        .performClick()
    composeTestRule.onNode(hasSetTextAction()).performTextInput("Tech")
    composeTestRule.onNodeWithText(getTestString(R.string.button_save_feed_category)).performClick()

    assertEquals(listOf<Pair<String, String?>>(FEED to "Tech"), categorized)
  }

  @Test
  fun `the category dialog starts from the current category`() {
    show(loadedFeeds(FeedSubscription(FEED, "Tech")))

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_set_feed_category))
        .performClick()

    composeTestRule.onNode(hasSetTextAction()).assertTextContains("Tech")
  }

  @Test
  fun `picking a suggested category submits it`() {
    show(loadedFeeds(FeedSubscription(FEED), FeedSubscription(OTHER_FEED, "News")))

    composeTestRule
        .onAllNodesWithContentDescription(getTestString(R.string.cd_set_feed_category))[0]
        .performClick()
    composeTestRule.onNode(hasText("News") and hasAnyAncestor(isDialog())).performClick()
    composeTestRule.onNodeWithText(getTestString(R.string.button_save_feed_category)).performClick()

    assertEquals(listOf<Pair<String, String?>>(FEED to "News"), categorized)
  }

  @Test
  fun `clearing a category submits no category`() {
    show(loadedFeeds(FeedSubscription(FEED, "Tech")))

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_set_feed_category))
        .performClick()
    composeTestRule
        .onNodeWithText(getTestString(R.string.button_clear_feed_category))
        .performClick()

    assertEquals(listOf<Pair<String, String?>>(FEED to null), categorized)
  }

  @Test
  fun `cancelling the category dialog submits nothing`() {
    show(loadedFeeds(FeedSubscription(FEED, "Tech")))

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_set_feed_category))
        .performClick()
    composeTestRule.onNodeWithText(getTestString(R.string.button_cancel)).performClick()

    assertTrue(categorized.isEmpty(), "cancelling must not change the category")
    composeTestRule
        .onNodeWithText(getTestString(R.string.dialog_title_feed_category))
        .assertDoesNotExist()
  }

  @Test
  fun `setting a category is hidden in read-only mode`() {
    show(loadedFeeds(FeedSubscription(FEED, "Tech")), isReadOnly = true)

    composeTestRule.onNodeWithText("Tech").assertIsDisplayed()
    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_set_feed_category))
        .assertDoesNotExist()
  }

  @Test
  fun `setting a category is disabled while a change is in progress`() {
    show(loaded(FEED).copy(isWorking = true))

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_set_feed_category))
        .assertIsNotEnabled()
  }

  @Test
  fun `marking the articles of a feed read passes its url`() {
    show(loaded(FEED, OTHER_FEED))

    composeTestRule
        .onAllNodesWithContentDescription(getTestString(R.string.cd_mark_feed_all_read))[1]
        .performClick()

    assertEquals(listOf(OTHER_FEED), markedAllRead)
  }

  @Test
  fun `marking all read is offered in read-only mode`() {
    show(loaded(FEED), isReadOnly = true)

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_mark_feed_all_read))
        .performClick()

    assertEquals(listOf(FEED), markedAllRead)
  }

  @Test
  fun `marking all read is disabled while a change is in progress`() {
    show(loaded(FEED).copy(isWorking = true))

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_mark_feed_all_read))
        .assertIsNotEnabled()
  }

  @Test
  fun `every action is disabled while a feed is being marked read`() {
    show(loaded(FEED), markReadState = MarkFeedReadUiState(isWorking = true))

    listOf(
            R.string.cd_mark_feed_all_read,
            R.string.cd_set_feed_category,
            R.string.cd_remove_feed,
            R.string.cd_add_feed,
        )
        .forEach { action ->
          composeTestRule.onNodeWithContentDescription(getTestString(action)).assertIsNotEnabled()
        }
  }

  @Test
  fun `the user is told how many articles were marked read`() {
    val marked = setOf(FeedItemKey(FEED, "1"), FeedItemKey(FEED, "2"))
    show(
        loaded(FEED),
        markReadState = MarkFeedReadUiState(outcome = MarkFeedReadOutcome.Marked(marked)),
    )

    composeTestRule
        .onNodeWithText(getTestQuantityString(R.plurals.message_feed_marked_read, 2))
        .assertIsDisplayed()
  }

  @Test
  fun `the user is told when a feed had no article left to mark read`() {
    show(
        loaded(FEED),
        markReadState = MarkFeedReadUiState(outcome = MarkFeedReadOutcome.Marked(emptySet())),
    )

    composeTestRule
        .onNodeWithText(getTestString(R.string.message_feed_nothing_to_mark_read))
        .assertIsDisplayed()
  }

  @Test
  fun `the user is told when the feed to mark read could not be fetched`() {
    show(
        loaded(FEED),
        markReadState = MarkFeedReadUiState(outcome = MarkFeedReadOutcome.FetchFailed),
    )

    composeTestRule
        .onNodeWithText(getTestString(R.string.error_feed_mark_read_failed))
        .assertIsDisplayed()
  }

  @Test
  fun `marking a feed read can be undone from the message that tells about it`() {
    val marked = setOf(FeedItemKey(FEED, "1"), FeedItemKey(FEED, "2"))
    show(
        loaded(FEED),
        markReadState = MarkFeedReadUiState(outcome = MarkFeedReadOutcome.Marked(marked)),
    )

    composeTestRule.onNodeWithText(getTestString(R.string.button_undo)).performClick()
    composeTestRule.waitForIdle()

    assertEquals(listOf(marked), undoneMarkings)
    assertEquals(0, markReadOutcomesShown, "an undone marking is not also reported as shown")
  }

  @Test
  fun `a feed with no article left to mark offers nothing to undo`() {
    show(
        loaded(FEED),
        markReadState = MarkFeedReadUiState(outcome = MarkFeedReadOutcome.Marked(emptySet())),
    )

    composeTestRule
        .onNodeWithText(getTestString(R.string.message_feed_nothing_to_mark_read))
        .assertIsDisplayed()
    composeTestRule.onNodeWithText(getTestString(R.string.button_undo)).assertDoesNotExist()
  }

  @Test
  fun `a feed that could not be fetched offers nothing to undo`() {
    show(
        loaded(FEED),
        markReadState = MarkFeedReadUiState(outcome = MarkFeedReadOutcome.FetchFailed),
    )

    composeTestRule
        .onNodeWithText(getTestString(R.string.error_feed_mark_read_failed))
        .assertIsDisplayed()
    composeTestRule.onNodeWithText(getTestString(R.string.button_undo)).assertDoesNotExist()
  }

  @Test
  fun `the user is told when the marking could not be saved and is offered no undo`() {
    show(
        loaded(FEED),
        markReadState = MarkFeedReadUiState(outcome = MarkFeedReadOutcome.SaveFailed),
    )

    composeTestRule
        .onNodeWithText(getTestString(R.string.error_feed_mark_read_not_saved))
        .assertIsDisplayed()
    composeTestRule.onNodeWithText(getTestString(R.string.button_undo)).assertDoesNotExist()
  }

  @Test
  fun `the user is told when an undo could not be saved`() {
    show(
        loaded(FEED),
        markReadState = MarkFeedReadUiState(outcome = MarkFeedReadOutcome.UndoFailed),
    )

    composeTestRule
        .onNodeWithText(getTestString(R.string.error_feed_mark_read_not_undone))
        .assertIsDisplayed()
    composeTestRule.onNodeWithText(getTestString(R.string.button_undo)).assertDoesNotExist()
  }

  @Test
  fun `the offer to undo ends when the screen is left`() {
    val marked = setOf(FeedItemKey(FEED, "1"))
    var isShown by mutableStateOf(true)
    composeTestRule.setContent {
      if (isShown) {
        FeedSubscriptionsScreen(
            uiState = loaded(FEED),
            callbacks = callbacks,
            markReadState = MarkFeedReadUiState(outcome = MarkFeedReadOutcome.Marked(marked)),
        )
      }
    }
    composeTestRule.onNodeWithText(getTestString(R.string.button_undo)).assertIsDisplayed()

    isShown = false
    composeTestRule.waitForIdle()

    assertEquals(1, markReadOutcomesShown)
    assertTrue(undoneMarkings.isEmpty(), "leaving the screen undoes nothing")
  }

  private fun loadedFeeds(vararg feeds: FeedSubscription) =
      FeedSubscriptionsUiState(content = FeedSubscriptionsUiState.Content.Loaded(feeds.toList()))

  private companion object {
    const val FEED = "https://blog.example/feed"
    const val OTHER_FEED = "https://news.example/feed"
    const val TITLE = "Example Blog"
  }
}
