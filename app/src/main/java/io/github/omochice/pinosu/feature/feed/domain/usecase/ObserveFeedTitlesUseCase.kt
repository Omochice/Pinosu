package io.github.omochice.pinosu.feature.feed.domain.usecase

import io.github.omochice.pinosu.feature.feed.domain.model.FeedTitle
import kotlinx.coroutines.flow.Flow

/** Use case that observes the feed titles the device has recorded */
interface ObserveFeedTitlesUseCase {

  /**
   * @return Every recorded title, again after each change; a feed missing from it has an unknown
   *   title
   */
  operator fun invoke(): Flow<List<FeedTitle>>
}
