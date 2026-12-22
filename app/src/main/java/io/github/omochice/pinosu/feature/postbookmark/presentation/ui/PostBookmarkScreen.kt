package io.github.omochice.pinosu.feature.postbookmark.presentation.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.feature.postbookmark.presentation.viewmodel.PostBookmarkUiState
import io.github.omochice.pinosu.ui.component.ErrorDialog

/**
 * Post bookmark screen
 *
 * @param uiState Current UI state
 * @param callbacks Callbacks for user interactions
 */
@Composable
fun PostBookmarkScreen(
    uiState: PostBookmarkUiState,
    callbacks: PostBookmarkCallbacks,
) {
  Scaffold(
      topBar = {
        PostBookmarkTopBar(
            isEditMode = uiState.isEditMode,
            onNavigateBack = callbacks.onNavigateBack,
        )
      }
  ) { paddingValues ->
    if (uiState.isSubmitting) {
      Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
        val loadingDescription = stringResource(R.string.message_loading)
        CircularProgressIndicator(
            modifier =
                Modifier.align(Alignment.Center).semantics {
                  contentDescription = loadingDescription
                }
        )
      }
    } else {
      PostBookmarkForm(uiState = uiState, callbacks = callbacks, paddingValues = paddingValues)
    }

    if (uiState.errorMessage != null) {
      ErrorDialog(message = uiState.errorMessage, onDismiss = callbacks.onDismissError)
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostBookmarkTopBar(isEditMode: Boolean, onNavigateBack: () -> Unit) {
  TopAppBar(
      title = {
        val titleRes =
            if (isEditMode) {
              R.string.title_edit_bookmark
            } else {
              R.string.title_post_bookmark
            }
        Text(stringResource(titleRes))
      },
      navigationIcon = {
        IconButton(onClick = onNavigateBack) {
          Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.cd_navigate_up),
          )
        }
      },
  )
}

@Composable
private fun PostBookmarkForm(
    uiState: PostBookmarkUiState,
    callbacks: PostBookmarkCallbacks,
    paddingValues: PaddingValues,
) {
  Column(
      modifier =
          Modifier.fillMaxSize()
              .padding(paddingValues)
              .padding(horizontal = 16.dp)
              .verticalScroll(rememberScrollState())
  ) {
    Spacer(modifier = Modifier.height(16.dp))

    UrlField(
        url = uiState.url,
        isEditMode = uiState.isEditMode,
        onUrlChange = callbacks.onUrlChange,
    )

    Spacer(modifier = Modifier.height(16.dp))

    TitleCategoriesCommentFields(uiState = uiState, callbacks = callbacks)

    Spacer(modifier = Modifier.height(24.dp))

    Button(
        onClick = callbacks.onPostClick,
        modifier = Modifier.fillMaxWidth(),
        enabled = uiState.url.isNotBlank(),
    ) {
      Text(stringResource(R.string.button_submit_bookmark))
    }

    Spacer(modifier = Modifier.height(16.dp))
  }
}

@Composable
private fun UrlField(url: String, isEditMode: Boolean, onUrlChange: (String) -> Unit) {
  Text(
      text = "URL",
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
  Spacer(modifier = Modifier.height(4.dp))
  Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
        text = "https://",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.width(4.dp))
    OutlinedTextField(
        value = url,
        onValueChange = onUrlChange,
        modifier = Modifier.weight(1f).testTag(URL_FIELD_TEST_TAG),
        singleLine = true,
        readOnly = isEditMode,
        placeholder = { Text("example.com/path") },
    )
  }
}

@Composable
private fun TitleCategoriesCommentFields(
    uiState: PostBookmarkUiState,
    callbacks: PostBookmarkCallbacks,
) {
  OutlinedTextField(
      value = uiState.title,
      onValueChange = callbacks.onTitleChange,
      modifier = Modifier.fillMaxWidth(),
      label = { Text(stringResource(R.string.label_title)) },
      singleLine = true,
      placeholder = { Text(stringResource(R.string.hint_bookmark_title)) },
  )

  Spacer(modifier = Modifier.height(16.dp))

  OutlinedTextField(
      value = uiState.categories,
      onValueChange = callbacks.onCategoriesChange,
      modifier = Modifier.fillMaxWidth(),
      label = { Text(stringResource(R.string.label_categories)) },
      singleLine = true,
      placeholder = { Text("tech, programming, kotlin") },
      supportingText = { Text(stringResource(R.string.hint_categories_help)) },
  )

  Spacer(modifier = Modifier.height(16.dp))

  OutlinedTextField(
      value = uiState.comment,
      onValueChange = callbacks.onCommentChange,
      modifier = Modifier.fillMaxWidth().height(120.dp),
      label = { Text(stringResource(R.string.label_comment)) },
      placeholder = { Text(stringResource(R.string.hint_bookmark_comment)) },
      maxLines = 5,
  )
}

@Preview(showBackground = true)
@Composable
private fun PostBookmarkScreenPreview() {
  PostBookmarkScreen(
      uiState = PostBookmarkUiState(),
      callbacks = previewCallbacks,
  )
}

@Preview(showBackground = true)
@Composable
private fun PostBookmarkFilledPreview() {
  PostBookmarkScreen(
      uiState =
          PostBookmarkUiState(
              url = "example.com/article",
              title = "Sample Article",
              categories = "tech, kotlin",
              comment = "This is a great article about Kotlin",
          ),
      callbacks = previewCallbacks,
  )
}

@Preview(showBackground = true)
@Composable
private fun PostBookmarkLoadingPreview() {
  PostBookmarkScreen(
      uiState = PostBookmarkUiState(isSubmitting = true),
      callbacks = previewCallbacks,
  )
}

private val previewCallbacks =
    PostBookmarkCallbacks(
        onUrlChange = {},
        onTitleChange = {},
        onCategoriesChange = {},
        onCommentChange = {},
        onPostClick = {},
        onNavigateBack = {},
        onDismissError = {},
    )

/** Test tag for the URL input field */
const val URL_FIELD_TEST_TAG = "url_field"
