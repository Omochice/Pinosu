package io.github.omochice.pinosu.feature.feed.domain.usecase

import io.github.omochice.pinosu.feature.feed.domain.model.FeedTitle
import kotlinx.coroutines.flow.Flow

/** Use case that finds the titles subscribed feeds name themselves with */
interface LoadFeedTitlesUseCase {

  /**
   * Find the titles of the given feeds, fetching only the feeds whose title is not kept yet
   *
   * A fetched title is kept for the next time. A feed that cannot be fetched or has no title is
   * left out.
   *
   * @param feedUrls URLs of the feeds, as subscribed
   * @return The kept titles together in one emission when there are any, then each fetched title
   *   alone in the order its feed arrives, completing once every feed has been tried
   */
  operator fun invoke(feedUrls: List<String>): Flow<List<FeedTitle>>
}
