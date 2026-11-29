package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey

/**
 * UI state of marking every item of a feed read
 *
 * @property isWorking Whether a feed is being fetched and marked
 * @property outcome How the last marking ended, to tell the user once, or null
 * @property hasChangedReadItems Whether the read items changed since the screen opened, which a
 *   timeline loaded before has not seen
 */
data class MarkFeedReadUiState(
    val isWorking: Boolean = false,
    val outcome: MarkFeedReadOutcome? = null,
    val hasChangedReadItems: Boolean = false,
)

/** How marking every item of a feed read ended */
sealed interface MarkFeedReadOutcome {

  /**
   * The feed was fetched and its items are read
   *
   * @property items Items that were not read before, empty when every item already was
   */
  data class Marked(val items: Set<FeedItemKey>) : MarkFeedReadOutcome

  /** The feed could not be fetched, so nothing was marked */
  data object FetchFailed : MarkFeedReadOutcome

  /** The device did not store the marking, so nothing was marked */
  data object SaveFailed : MarkFeedReadOutcome

  /** The device did not store the undoing of a marking, so its items are still read */
  data object UndoFailed : MarkFeedReadOutcome
}
