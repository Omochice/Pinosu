package io.github.omochice.pinosu.feature.feed.domain.usecase

import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem

/** Use case that loads the items of one subscribed feed, ordered as the timeline orders them */
interface LoadFeedItemsUseCase {

  /**
   * Fetch one feed
   *
   * @param feedUrl URL of the feed, as subscribed
   * @param mode How much a copy of the feed kept from an earlier download is trusted
   * @return Items of the feed newest first, followed by undated items in document order, or a
   *   failure when the feed cannot be fetched or is not a feed
   */
  suspend operator fun invoke(feedUrl: String, mode: FeedFetchMode): Result<List<FeedItem>>
}
