package io.github.omochice.pinosu.feature.feed.presentation.ui

/**
 * Actions the card of one feed item offers
 *
 * @property onBookmark Callback when the bookmark action is tapped, or null to hide the action
 * @property onMarkRead Callback when the action marking the item read is tapped, or null for an
 *   item already read, which leaves the place of the action empty
 */
data class FeedItemActions(val onBookmark: (() -> Unit)?, val onMarkRead: (() -> Unit)?)
