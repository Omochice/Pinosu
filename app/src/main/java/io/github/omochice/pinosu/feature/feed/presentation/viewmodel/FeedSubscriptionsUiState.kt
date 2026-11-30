package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.feed.domain.model.FeedSubscription

/**
 * UI state of the feed subscription screen
 *
 * @property content What the list of subscribed feeds currently shows
 * @property isWorking Whether a change is being prepared, signed, or published
 * @property dialog Question the user has to answer before the change continues, or null
 * @property message Outcome to tell the user once, or null
 * @property hasPublished Whether a changed list has been published since the screen opened
 */
data class FeedSubscriptionsUiState(
    val content: Content = Content.Loading,
    val isWorking: Boolean = false,
    val dialog: FeedSubscriptionsDialog? = null,
    val message: FeedSubscriptionsMessage? = null,
    val hasPublished: Boolean = false,
) {

  /** What the list of subscribed feeds shows */
  sealed interface Content {

    /** The list has not loaded yet */
    data object Loading : Content

    /**
     * The list loaded
     *
     * @property feeds Subscribed feeds in their stored order
     * @property titles Title of each feed among [feeds] known to name one, keyed by feed URL as
     *   subscribed
     */
    data class Loaded(
        val feeds: List<FeedSubscription>,
        val titles: Map<String, String> = emptyMap(),
    ) : Content

    /**
     * The list could not be loaded
     *
     * @property reason Why loading failed
     */
    data class Error(val reason: FeedLoadError) : Content
  }
}
