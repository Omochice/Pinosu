package io.github.omochice.pinosu.feature.feed.domain.usecase

import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey

/** UseCase marking every item a feed carries as read, and taking that back */
interface MarkFeedReadUseCase {

  /**
   * Mark every item a feed carries now as read
   *
   * @param feedUrl URL of the feed, as subscribed
   * @return The items this marked, which were not read before, or a failure when the feed could not
   *   be fetched, in which case nothing is marked
   */
  suspend fun mark(feedUrl: String): Result<Set<FeedItemKey>>

  /**
   * Take a marking back
   *
   * @param marked Items [mark] reported, so that the items read before it stay read
   */
  suspend fun undo(marked: Set<FeedItemKey>)
}
