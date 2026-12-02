package io.github.omochice.pinosu.feature.feed.presentation

import androidx.navigation.NavController
import io.github.omochice.pinosu.core.navigation.FeedItemReader
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.presentation.ui.FeedReadCallbacks
import io.github.omochice.pinosu.feature.feed.presentation.viewmodel.FeedReadActions

/** Callbacks handing what the user does about read items on a screen to these actions */
internal fun FeedReadActions.callbacks(): FeedReadCallbacks =
    FeedReadCallbacks(
        onShowReadItems = ::showReadItems,
        onToggleReadItems = ::toggleReadItems,
        onMarkRead = ::markRead,
        onMarkTabRead = ::markTabRead,
        onUndoMarkRead = ::undoMarkRead,
        onUndoDismissed = ::dismissUndo,
    )

/**
 * Open an item in the reader, marking it read because the user opened it
 *
 * @param item Item the user opened
 * @param readActions Read actions of the timeline the item was opened from
 */
internal fun NavController.openInReader(item: FeedItem, readActions: FeedReadActions) {
  readActions.markOpened(item)
  navigate(FeedItemReader(feedUrl = item.feedUrl, itemId = item.id)) { launchSingleTop = true }
}
