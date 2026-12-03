package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em

private val CodePadding = 12.dp
private val CodeLineHeight = 1.45.em
private const val CODE_SIZE_RATIO = 0.8125f

/**
 * Preformatted text of an article, such as code, set in a monospace font on a tinted block that
 * scrolls sideways when a line is wider than the screen
 *
 * @param text Text with its line breaks and indentation as written
 * @param style Style of the body text, which the code takes in a monospace font, smaller and with
 *   tighter lines so that more of it fits the screen
 * @param modifier Modifier for the block
 */
@Composable
internal fun ArticleCodeBlock(text: String, style: TextStyle, modifier: Modifier = Modifier) {
  Box(
      modifier =
          modifier
              .fillMaxWidth()
              .clip(ArticleBlockShape)
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .horizontalScroll(rememberScrollState())
              .padding(CodePadding)
  ) {
    Text(
        text = text,
        style =
            style.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = style.fontSize * CODE_SIZE_RATIO,
                lineHeight = CodeLineHeight,
            ),
        softWrap = false,
    )
  }
}
