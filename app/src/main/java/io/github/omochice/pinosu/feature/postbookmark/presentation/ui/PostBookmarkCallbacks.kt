package io.github.omochice.pinosu.feature.postbookmark.presentation.ui

/**
 * Grouped callbacks for the post bookmark screen
 *
 * @property onUrlChange Callback when URL changes
 * @property onTitleChange Callback when title changes
 * @property onCategoriesChange Callback when categories change
 * @property onCommentChange Callback when comment changes
 * @property onPostClick Callback when post button is clicked
 * @property onNavigateBack Callback to navigate back
 * @property onDismissError Callback to dismiss error dialog
 */
data class PostBookmarkCallbacks(
    val onUrlChange: (String) -> Unit,
    val onTitleChange: (String) -> Unit,
    val onCategoriesChange: (String) -> Unit,
    val onCommentChange: (String) -> Unit,
    val onPostClick: () -> Unit,
    val onNavigateBack: () -> Unit,
    val onDismissError: () -> Unit,
)
