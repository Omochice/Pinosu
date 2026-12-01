package io.github.omochice.pinosu.feature.feed.presentation.ui

import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey

/**
 * Grouped callbacks for what the user does about read items
 *
 * @property onShowReadItems Callback with whether the user asks for read items to be shown
 * @property onToggleReadItems Callback when the user taps the switch between showing and hiding
 *   read items; it carries no value, because the screen may not have drawn the choice in effect yet
 * @property onMarkRead Callback with the item the user marks read
 * @property onMarkTabRead Callback when the user asks for every unread item of the tab on screen to
 *   be marked read; it carries no value, because the screen may not have drawn what the tab holds
 *   now
 * @property onUndoMarkRead Callback with the items whose marking as read the user asks to undo
 * @property onUndoDismissed Callback with the items whose offer to undo their marking went away
 *   without being used
 */
data class FeedReadCallbacks(
    val onShowReadItems: (Boolean) -> Unit = {},
    val onToggleReadItems: () -> Unit = {},
    val onMarkRead: (FeedItem) -> Unit = {},
    val onMarkTabRead: () -> Unit = {},
    val onUndoMarkRead: (Set<FeedItemKey>) -> Unit = {},
    val onUndoDismissed: (Set<FeedItemKey>) -> Unit = {},
)
