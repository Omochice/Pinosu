package io.github.omochice.pinosu.feature.feed.domain.usecase

import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey

/** UseCase marking every item a feed carries as read, and taking that back */
interface MarkFeedReadUseCase {

  /**
   * Mark every item a feed carries now as read
   *
   * @param feedUrl URL of the feed, as subscribed
   * @return The items this marked, which were not read before, or a failure, in which case nothing
   *   is marked: with
   *   [io.github.omochice.pinosu.feature.feed.domain.model.error.ReadItemsNotStoredException] when
   *   the device did not store the marking, or with another exception when the feed could not be
   *   fetched
   */
  suspend fun mark(feedUrl: String): Result<Set<FeedItemKey>>

  /**
   * Take a marking back
   *
   * @param marked Items [mark] reported, so that the items read before it stay read
   * @return Success once they are unread, or a failure with
   *   [io.github.omochice.pinosu.feature.feed.domain.model.error.ReadItemsNotStoredException] when
   *   the device did not store that, in which case they stay read
   */
  suspend fun undo(marked: Set<FeedItemKey>): Result<Unit>
}
