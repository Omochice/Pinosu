package io.github.omochice.pinosu.feature.comment.presentation.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.feature.comment.domain.model.Comment

/**
 * Card for displaying a NIP-22 kind 1111 comment
 *
 * Long-press shows a context menu to copy the comment content, the raw event JSON, or a NIP-19
 * `nostr:nevent1...` link to the comment.
 *
 * @param comment The comment to display
 * @param onCopyContent Called when the user selects "Copy content"
 * @param modifier Modifier for layout customization
 * @param profileImageUrl Profile image URL for the comment author, or null for fallback icon
 * @param onCopyRawJson Called when the user selects "Copy raw JSON", or null to hide the option
 * @param onCopyNostrLink Called when the user selects "Copy nostr link", or null to hide the option
 */
@Composable
internal fun CommentCard(
    comment: Comment,
    onCopyContent: (String) -> Unit,
    modifier: Modifier = Modifier,
    profileImageUrl: String? = null,
    onCopyRawJson: (() -> Unit)? = null,
    onCopyNostrLink: (() -> Unit)? = null,
) {
  var isMenuExpanded by remember { mutableStateOf(false) }
  var pressOffset by remember { mutableStateOf(Offset.Zero) }

  Box(modifier = modifier) {
    Card(
        modifier =
            Modifier.fillMaxWidth().pointerInput(Unit) {
              detectTapGestures(
                  onLongPress = { offset ->
                    pressOffset = offset
                    isMenuExpanded = true
                  }
              )
            },
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
      CommentCardBody(comment = comment, profileImageUrl = profileImageUrl)
    }

    Box(modifier = Modifier.offset { IntOffset(pressOffset.x.toInt(), pressOffset.y.toInt()) }) {
      DropdownMenu(expanded = isMenuExpanded, onDismissRequest = { isMenuExpanded = false }) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_copy_content)) },
            onClick = {
              onCopyContent(comment.content)
              isMenuExpanded = false
            },
        )
        onCopyRawJson?.let { handler ->
          DropdownMenuItem(
              text = { Text(stringResource(R.string.menu_copy_raw_json)) },
              onClick = {
                handler()
                isMenuExpanded = false
              },
          )
        }
        onCopyNostrLink?.let { handler ->
          DropdownMenuItem(
              text = { Text(stringResource(R.string.menu_copy_nostr_link)) },
              onClick = {
                handler()
                isMenuExpanded = false
              },
          )
        }
      }
    }
  }
}

@Composable
private fun CommentCardBody(comment: Comment, profileImageUrl: String?) {
  Column(modifier = Modifier.padding(12.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      ProfileAvatar(
          imageUrl = profileImageUrl,
          contentDescription = stringResource(R.string.cd_commenter_avatar),
          size = 24.dp,
      )
      Spacer(modifier = Modifier.width(8.dp))
      CommentBody(comment = comment, modifier = Modifier.weight(1f))
    }
  }
}
