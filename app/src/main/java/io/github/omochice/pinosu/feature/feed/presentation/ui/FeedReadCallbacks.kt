package io.github.omochice.pinosu.feature.feed.presentation.ui

/**
 * Grouped callbacks for what the user does about read items
 *
 * @property onShowReadItems Callback with whether the user asks for read items to be shown
 */
data class FeedReadCallbacks(val onShowReadItems: (Boolean) -> Unit = {})
