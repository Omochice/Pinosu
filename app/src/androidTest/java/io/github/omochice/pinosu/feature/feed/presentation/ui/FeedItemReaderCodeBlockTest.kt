package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import kotlin.test.Test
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
              "static LRESULT CALLBACK WndProc(HWND hwnd, UINT msg) {",
              "    switch (msg) {",
              "    case WM_PAINT:",
              "        return 0;",
              "    }",
              "}",
          )
          .joinToString("\n")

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
}
