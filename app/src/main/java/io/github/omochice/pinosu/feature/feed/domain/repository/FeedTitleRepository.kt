package io.github.omochice.pinosu.feature.feed.domain.repository

import io.github.omochice.pinosu.feature.feed.domain.model.FeedTitle
import kotlinx.coroutines.flow.Flow

/**
 * Keeps the titles feeds named themselves with when last fetched, on this device only
 *
 * A feed with nothing recorded has never been fetched successfully, so its title is unknown. A
 * title that cannot be recorded is not reported, because it can always be fetched from its feed
 * again.
 */
interface FeedTitleRepository {

  /** @return Every recorded title, again after each change, in no particular order */
  fun observe(): Flow<List<FeedTitle>>

  /**
   * Record the titles of feeds just fetched, replacing what was recorded for those feeds and
   * keeping what was recorded for the others
   *
   * @param titles Titles of feeds that were fetched successfully
   */
  suspend fun record(titles: List<FeedTitle>)
}
