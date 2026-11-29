package io.github.omochice.pinosu.feature.feed.presentation.ui

import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem

/**
 * Grouped callbacks for what the user does about read items
 *
 * @property onShowReadItems Callback with whether the user asks for read items to be shown
 * @property onMarkRead Callback with the item the user marks read
 */
data class FeedReadCallbacks(
    val onShowReadItems: (Boolean) -> Unit = {},
    val onMarkRead: (FeedItem) -> Unit = {},
)
