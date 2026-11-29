package io.github.omochice.pinosu.feature.comment.presentation.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.core.timestamp.formatTimestamp
import io.github.omochice.pinosu.feature.comment.domain.model.Comment
import io.github.omochice.pinosu.getTestString
import kotlin.test.Test
import org.junit.Rule

/** Compose UI tests for [QuoteCard] */
class QuoteCardTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun displaysCommentContent() {
    val comment =
        Comment(
            id = "q1",
            content = "This is a quoted text note",
            authorPubkey = "pk1",
            createdAt = 1_700_000_000L,
            kind = Comment.KIND_TEXT_NOTE,
        )

    composeTestRule.setContent { QuoteCard(comment = comment) }

    composeTestRule.onNodeWithText("This is a quoted text note").assertIsDisplayed()
  }

  @Test
  fun displaysTimestamp() {
    val timestamp = 1_700_000_000L
    val comment =
        Comment(
            id = "q2",
            content = "Another quote",
            authorPubkey = "pk2",
            createdAt = timestamp,
            kind = Comment.KIND_TEXT_NOTE,
        )

    composeTestRule.setContent { QuoteCard(comment = comment) }

    val expected = formatTimestamp(timestamp)
    composeTestRule.onNodeWithText(expected).assertIsDisplayed()
  }

  @Test
  fun displaysFallbackAvatarWhenProfileImageUrlIsNull() {
    val comment =
        Comment(
            id = "q3",
            content = "Quote without avatar",
            authorPubkey = "pk3",
            createdAt = 1_700_000_000L,
            kind = Comment.KIND_TEXT_NOTE,
        )

    composeTestRule.setContent { QuoteCard(comment = comment, profileImageUrl = null) }

    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_commenter_avatar))
        .assertIsDisplayed()
  }
}
