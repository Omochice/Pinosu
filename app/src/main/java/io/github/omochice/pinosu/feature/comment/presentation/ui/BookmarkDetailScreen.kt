package io.github.omochice.pinosu.feature.comment.presentation.ui

import android.content.ClipData
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.core.nip.nip19.Nip19EventEncoder
import io.github.omochice.pinosu.core.timestamp.formatTimestamp
import io.github.omochice.pinosu.feature.comment.domain.model.Comment
import io.github.omochice.pinosu.feature.comment.presentation.viewmodel.BookmarkDetailUiState
import io.github.omochice.pinosu.ui.component.ErrorDialog
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private val sharedJson = Json { prettyPrint = true }

private val sharedEncoder = Nip19EventEncoder()

/**
 * Bookmark detail screen showing bookmark info and comments
 *
 * @param uiState Current UI state
 * @param bookmarkInfo Bookmark metadata (title, URLs, timestamp, image)
 * @param onCommentInputChange Callback when comment input changes
 * @param onPostComment Callback when post button is clicked
 * @param onNavigateBack Callback to navigate back
 * @param onDismissError Callback to dismiss error dialog
 * @param onOpenUrlFailed Callback when opening a URL fails
 * @param isReadOnly Whether to hide comment input for read-only login
 * @param onEditBookmark Callback when edit button is clicked, or null to hide the button
 * @param onCopyNostrLink Callback notified with the encoded nostr:nevent1 URI when "Copy nostr
 *   link" is selected on a kind-1111 comment
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarkDetailScreen(
    uiState: BookmarkDetailUiState,
    bookmarkInfo: BookmarkInfo,
    onCommentInputChange: (String) -> Unit,
    onPostComment: () -> Unit,
    onNavigateBack: () -> Unit,
    onDismissError: () -> Unit = {},
    onOpenUrlFailed: () -> Unit = {},
    isReadOnly: Boolean = false,
    onEditBookmark: (() -> Unit)? = null,
    onCopyNostrLink: (String) -> Unit = {},
) {
  Scaffold(
      topBar = {
        TopAppBar(
            title = {
              Text(
                  text = bookmarkInfo.title ?: stringResource(R.string.title_bookmark_detail),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
              )
            },
            navigationIcon = {
              IconButton(onClick = onNavigateBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_navigate_up),
                )
              }
            },
            actions = {
              onEditBookmark?.let { onEdit ->
                IconButton(onClick = onEdit) {
                  Icon(
                      imageVector = Icons.Filled.Edit,
                      contentDescription = stringResource(R.string.cd_edit_bookmark),
                  )
                }
              }
            },
        )
      },
      bottomBar = {
        if (!isReadOnly) {
          CommentInputBar(
              value = uiState.commentInput,
              onValueChange = onCommentInputChange,
              onPost = onPostComment,
              isSubmitting = uiState.isSubmitting,
          )
        }
      },
  ) { paddingValues ->
    BookmarkDetailContent(
        uiState = uiState,
        bookmarkInfo = bookmarkInfo,
        paddingValues = paddingValues,
        onOpenUrlFailed = onOpenUrlFailed,
        onCopyNostrLink = onCopyNostrLink,
    )

    uiState.error?.let { error ->
      ErrorDialog(message = error.asString(), onDismiss = onDismissError)
    }
  }
}

@Composable
private fun BookmarkDetailContent(
    uiState: BookmarkDetailUiState,
    bookmarkInfo: BookmarkInfo,
    paddingValues: PaddingValues,
    onOpenUrlFailed: () -> Unit,
    onCopyNostrLink: (String) -> Unit,
) {
  if (uiState.isLoading) {
    Box(
        modifier = Modifier.fillMaxSize().padding(paddingValues),
        contentAlignment = Alignment.Center,
    ) {
      CircularProgressIndicator()
    }
  } else {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(paddingValues),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      item {
        BookmarkInfoSection(
            bookmarkInfo = bookmarkInfo,
            authorProfileImageUrl = uiState.profiles[bookmarkInfo.authorPubkey]?.picture,
            onOpenUrlFailed = onOpenUrlFailed,
        )
      }

      item { HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp)) }

      if (uiState.comments.isEmpty()) {
        item {
          Text(
              text = stringResource(R.string.message_no_comments),
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(vertical = 16.dp),
          )
        }
      } else {
        items(uiState.comments, key = { it.id }) { comment ->
          CommentRow(
              comment = comment,
              profileImageUrl = uiState.profiles[comment.authorPubkey]?.picture,
              onCopyNostrLink = onCopyNostrLink,
          )
        }
      }
    }
  }
}

@Composable
private fun CommentRow(
    comment: Comment,
    profileImageUrl: String?,
    onCopyNostrLink: (String) -> Unit,
) {
  val clipboard = LocalClipboard.current
  val scope = rememberCoroutineScope()
  if (comment.kind == Comment.KIND_TEXT_NOTE) {
    QuoteCard(comment = comment, profileImageUrl = profileImageUrl)
  } else {
    CommentCard(
        comment = comment,
        profileImageUrl = profileImageUrl,
        onCopyContent = { content ->
          scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("content", content)))
          }
        },
        onCopyRawJson =
            comment.event?.let { event ->
              {
                scope.launch {
                  clipboard.setClipEntry(
                      ClipEntry(ClipData.newPlainText("rawJson", sharedJson.encodeToString(event)))
                  )
                }
              }
            },
        onCopyNostrLink =
            comment.event?.let { event ->
              {
                val encoded =
                    sharedEncoder.encodeNEvent(
                        eventId = event.id,
                        pubkey = event.pubkey,
                        kind = event.kind,
                    )
                scope.launch {
                  clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("nostrLink", encoded)))
                }
                onCopyNostrLink(encoded)
              }
            },
    )
  }
}

@Composable
private fun BookmarkInfoSection(
    bookmarkInfo: BookmarkInfo,
    authorProfileImageUrl: String?,
    onOpenUrlFailed: () -> Unit,
) {
  val uriHandler = LocalUriHandler.current
  Column {
    bookmarkInfo.imageUrl?.let { url ->
      AsyncImage(
          model = url,
          contentDescription = bookmarkInfo.title ?: stringResource(R.string.cd_ogp_image),
          modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp).clip(RoundedCornerShape(8.dp)),
          contentScale = ContentScale.Crop,
      )
      Spacer(modifier = Modifier.height(12.dp))
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
      ProfileAvatar(
          imageUrl = authorProfileImageUrl,
          contentDescription = stringResource(R.string.cd_author_avatar),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Column(modifier = Modifier.weight(1f)) {
        bookmarkInfo.urls.forEach { url ->
          Text(
              text = url,
              style =
                  MaterialTheme.typography.bodySmall.copy(
                      textDecoration = TextDecoration.Underline
                  ),
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier =
                  Modifier.padding(vertical = 2.dp).clickable {
                    try {
                      uriHandler.openUri(url)
                    } catch (_: Exception) {
                      onOpenUrlFailed()
                    }
                  },
          )
        }

        if (bookmarkInfo.createdAt > 0) {
          Spacer(modifier = Modifier.height(4.dp))
          Text(
              text = formatTimestamp(bookmarkInfo.createdAt),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun CommentInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    onPost: () -> Unit,
    isSubmitting: Boolean,
) {
  Row(
      modifier =
          Modifier.fillMaxWidth()
              .navigationBarsPadding()
              .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
  ) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.weight(1f),
        placeholder = { Text(stringResource(R.string.hint_comment_input)) },
        maxLines = 3,
        enabled = !isSubmitting,
    )

    Spacer(modifier = Modifier.width(8.dp))

    if (isSubmitting) {
      CircularProgressIndicator(
          modifier = Modifier.padding(8.dp),
      )
    } else {
      IconButton(onClick = onPost, enabled = value.isNotBlank()) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Send,
            contentDescription = stringResource(R.string.cd_post_comment),
        )
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun BookmarkDetailScreenPreview() {
  BookmarkDetailScreen(
      uiState =
          BookmarkDetailUiState(
              comments =
                  listOf(
                      Comment(
                          id = "author",
                          content = "This is my bookmark note",
                          authorPubkey = "pk1",
                          createdAt = 1_700_000_000L,
                      ),
                      Comment(
                          id = "c1",
                          content = "Nice bookmark!",
                          authorPubkey = "pk2",
                          createdAt = 1_700_000_100L,
                      ),
                  )
          ),
      bookmarkInfo =
          BookmarkInfo(
              title = "Example Article",
              urls = listOf("https://example.com/article"),
              createdAt = 1_700_000_000L,
              authorPubkey = "pk1",
          ),
      onCommentInputChange = {},
      onPostComment = {},
      onNavigateBack = {},
      onDismissError = {},
  )
}

@Preview(showBackground = true)
@Composable
private fun DetailScreenEmptyPreview() {
  BookmarkDetailScreen(
      uiState = BookmarkDetailUiState(),
      bookmarkInfo =
          BookmarkInfo(
              title = "Empty Bookmark",
              urls = listOf("https://example.com"),
              createdAt = 1_700_000_000L,
              authorPubkey = "pk_author",
          ),
      onCommentInputChange = {},
      onPostComment = {},
      onNavigateBack = {},
      onDismissError = {},
  )
}
