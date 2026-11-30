package io.github.omochice.pinosu.feature.feed.domain.usecase

import io.github.omochice.pinosu.feature.feed.domain.model.FeedTitle
import kotlinx.coroutines.flow.Flow

/** Use case that finds the titles subscribed feeds name themselves with */
interface LoadFeedTitlesUseCase {

  /**
   * Fetch the given feeds for their titles
   *
   * A feed that cannot be fetched or has no title is left out.
   *
   * @param feedUrls URLs of the feeds, as subscribed
   * @return Titles in the order their feeds arrive, completing once every feed has been tried
   */
  operator fun invoke(feedUrls: List<String>): Flow<FeedTitle>
}
