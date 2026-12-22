package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.getTestString
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule

class FeedItemReaderSelectionTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val item =
      FeedItem(
          id = "1",
          feedUrl = "https://blog.example/feed",
          feedTitle = "Example Blog",
          title = "Hello feeds",
          link = null,
          publishedAt = null,
          summary = "A short summary",
          contentHtml = "<h2>Section heading</h2><p>First paragraph</p><p>Next paragraph</p>",
      )

  private var copiedText: String? = null

  private fun setReader(item: FeedItem) {
    composeTestRule.setContent {
      val system = LocalClipboard.current
      val clipboard = remember(system) { RecordingClipboard(system) { copiedText = it } }
      CompositionLocalProvider(LocalClipboard provides clipboard) {
        FeedItemReaderScreen(item = item, onNavigateUp = {})
      }
    }
  }

  @Test
  fun `one selection copies the title and the heading and the paragraphs it spans`() {
    setReader(item)

    selectAndCopy(from = "Hello feeds", to = "Next paragraph")

    assertEquals(
        listOf(
            "Hello feeds",
            "Example Blog",
            "Section heading",
            "First paragraph",
            "Next paragraph",
        ),
        copiedText?.lines(),
    )
  }

  @Test
  fun `the label of the open in browser button is left out of a selection that spans it`() {
    setReader(
        item.copy(link = "https://blog.example/hello", contentHtml = "<p>First paragraph</p>")
    )
    composeTestRule.onNodeWithText(getTestString(R.string.button_open_in_browser)).assertExists()

    selectAndCopy(from = "Hello feeds", to = "First paragraph")

    assertEquals(listOf("Hello feeds", "Example Blog", "First paragraph"), copiedText?.lines())
  }

  /** Long-presses the start of [from], drags to the end of [to], and presses Ctrl+C */
  private fun selectAndCopy(from: String, to: String) {
    val start = boundsOf(from).centerLeft + Offset(1f, 0f)
    val end = boundsOf(to).centerRight - Offset(1f, 0f)
    val article = composeTestRule.onNodeWithTag("readerArticle")
    val origin = article.fetchSemanticsNode().boundsInRoot.topLeft
    article.performTouchInput {
      down(start - origin)
      advanceEventTime(viewConfiguration.longPressTimeoutMillis * 2)
      moveTo(end - origin)
      up()
    }
    article.performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.C) } }
    composeTestRule.waitForIdle()
  }

  private fun boundsOf(text: String) =
      composeTestRule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot
}

/** Clipboard that hands every text copied to it to [onCopy] instead of the system clipboard */
private class RecordingClipboard(system: Clipboard, private val onCopy: (String?) -> Unit) :
    Clipboard by system {
  override suspend fun setClipEntry(clipEntry: ClipEntry?) {
    onCopy(clipEntry?.clipData?.getItemAt(0)?.text?.toString())
  }
}
