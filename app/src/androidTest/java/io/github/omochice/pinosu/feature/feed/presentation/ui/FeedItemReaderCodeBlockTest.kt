package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import org.junit.Rule

class FeedItemReaderCodeBlockTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val item =
      FeedItem(
          id = "1",
          feedUrl = "https://blog.example/feed",
          feedTitle = "Example Blog",
          title = "Hello feeds",
          link = "https://blog.example/hello",
          publishedAt = null,
          summary = "A short summary",
          contentHtml = null,
      )

  private val code =
      listOf(
              "#include <windows.h>",
              "static LRESULT CALLBACK WndProc(HWND hwnd, UINT msg, WPARAM wParam, LPARAM lParam) {",
              "    switch (msg) {",
              "    case WM_PAINT:",
              "        return 0;",
              "    }",
              "}",
          )
          .joinToString("\n")

  private val paragraphsAfter = (1..30).joinToString("") { "<p>Paragraph $it after the code</p>" }

  private val isHorizontallyScrollable =
      SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)

  private fun setReader(contentHtml: String) {
    composeTestRule.setContent {
      FeedItemReaderScreen(item = item.copy(contentHtml = contentHtml), onNavigateUp = {})
    }
  }

  private fun codeBlockOf(code: String): String =
      "<pre><code>" +
          code.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") +
          "</code></pre>"

  @Test
  fun `a code block is shown with its line breaks and indentation`() {
    setReader("<p>Before the code</p>${codeBlockOf(code)}")

    composeTestRule.onNodeWithText(code).assertIsDisplayed()
  }

  @Test
  fun `a code block is set in a monospace font`() {
    setReader(codeBlockOf(code))

    assertEquals(FontFamily.Monospace, layoutOf(code).layoutInput.style.fontFamily)
  }

  @Test
  fun `a code block is set smaller than the body text with tighter lines`() {
    setReader("<p>Before the code</p>${codeBlockOf(code)}")

    val body = layoutOf("Before the code").layoutInput
    val block = layoutOf(code).layoutInput
    assertTrue(
        with(block.density) { block.style.fontSize.toPx() < body.style.fontSize.toPx() },
        "font size of the code was ${block.style.fontSize}",
    )
    assertTrue(
        lineSpacingOf(block) < lineSpacingOf(body),
        "line spacing of the code was ${lineSpacingOf(block)}",
    )
  }

  @Test
  fun `a code block keeps each of its lines on one line however long`() {
    setReader(codeBlockOf(code))

    assertEquals(code.lines().size, layoutOf(code).lineCount)
  }

  @Test
  fun `a tab indents code as far as spaces up to the next tab stop`() {
    setReader(codeBlockOf("\tTabbed\n    Spaced"))

    val layout = layoutOf("Tabbed", substring = true)
    val text = layout.layoutInput.text.text
    assertEquals(
        layout.getHorizontalPosition(text.indexOf("Spaced"), usePrimaryDirection = true),
        layout.getHorizontalPosition(text.indexOf("Tabbed"), usePrimaryDirection = true),
    )
  }

  @Test
  fun `inline code in a paragraph is set in a monospace font`() {
    setReader("<p>Call <code>main()</code> first</p>")

    val text = layoutOf("Call main() first").layoutInput.text
    val codeStart = text.text.indexOf("main()")
    assertTrue(
        text.spanStyles.any { span ->
          span.item.fontFamily == FontFamily.Monospace &&
              span.start <= codeStart &&
              span.end >= codeStart + "main()".length
        },
        "spans were ${text.spanStyles}",
    )
  }

  @Test
  fun `a narrow code block still fills the width of the article`() {
    setReader(codeBlockOf("x = 1"))

    val title = composeTestRule.onNodeWithText("Hello feeds").getUnclippedBoundsInRoot()
    val block = composeTestRule.onNode(isHorizontallyScrollable).getUnclippedBoundsInRoot()
    assertEquals(title.left, block.left)
    assertEquals(title.right, block.right)
  }

  @Test
  fun `a code block stands out from the article on a tinted background`() {
    setReader(codeBlockOf("x = 1"))

    val block = composeTestRule.onNode(isHorizontallyScrollable).captureToImage().toPixelMap()
    val article = composeTestRule.onNodeWithTag("readerArticle").captureToImage().toPixelMap()
    assertNotEquals(article[1, 1], block[block.width / 2, 1])
  }

  @Test
  fun `a wide code block scrolls sideways on its own to its far end`() {
    setReader(codeBlockOf(code) + paragraphsAfter)

    val before = composeTestRule.onNodeWithText(code).getUnclippedBoundsInRoot()
    val block = composeTestRule.onNode(isHorizontallyScrollable)
    assertTrue(block.scrollRange().maxValue() > 0f, "the code should be wider than the screen")

    block.performTouchInput { swipeLeft() }

    val after = composeTestRule.onNodeWithText(code).getUnclippedBoundsInRoot()
    assertTrue(after.left < before.left, "the code should move left when swiped")
    assertEquals(before.top, after.top)
    composeTestRule.onNodeWithText("Hello feeds").assertIsDisplayed()

    repeat(MAX_SWIPES) { block.performTouchInput { swipeLeft() } }

    val range = block.scrollRange()
    assertTrue(abs(range.maxValue() - range.value()) < 1f, "the code should reach its far end")
  }

  @Test
  fun `swiping up on a code block scrolls the article`() {
    setReader(codeBlockOf(code) + paragraphsAfter)

    val before = composeTestRule.onNodeWithText(code).getUnclippedBoundsInRoot()

    composeTestRule.onNode(isHorizontallyScrollable).performTouchInput { swipeUp() }

    val after = composeTestRule.onNodeWithText(code).getUnclippedBoundsInRoot()
    assertTrue(after.top < before.top, "the article should scroll up when the code is swiped up")
    assertEquals(before.left, after.left)
  }

  private fun SemanticsNodeInteraction.scrollRange(): ScrollAxisRange =
      fetchSemanticsNode().config[SemanticsProperties.HorizontalScrollAxisRange]

  private fun lineSpacingOf(input: TextLayoutInput): Float {
    val lineHeight = input.style.lineHeight
    return if (lineHeight.isEm) {
      lineHeight.value
    } else {
      with(input.density) { lineHeight.toPx() / input.style.fontSize.toPx() }
    }
  }

  private fun layoutOf(text: String, substring: Boolean = false): TextLayoutResult {
    val layouts = mutableListOf<TextLayoutResult>()
    composeTestRule
        .onNodeWithText(text, substring = substring)
        .fetchSemanticsNode()
        .config[SemanticsActions.GetTextLayoutResult]
        .action
        ?.invoke(layouts)
    return layouts.single()
  }

  companion object {
    private const val MAX_SWIPES = 10
  }
}
