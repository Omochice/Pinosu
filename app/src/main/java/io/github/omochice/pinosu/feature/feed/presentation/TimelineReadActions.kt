package io.github.omochice.pinosu.feature.feed.presentation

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
