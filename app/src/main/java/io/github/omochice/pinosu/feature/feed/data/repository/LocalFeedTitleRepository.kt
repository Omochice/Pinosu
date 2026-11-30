package io.github.omochice.pinosu.feature.feed.data.repository

import io.github.omochice.pinosu.feature.feed.data.local.FeedTitleStore
import io.github.omochice.pinosu.feature.feed.data.local.FeedTitles
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTitle
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedTitleRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Implementation of [FeedTitleRepository] keeping the titles on the device
 *
 * @param store Where the titles are kept
 */
class LocalFeedTitleRepository @Inject constructor(private val store: FeedTitleStore) :
    FeedTitleRepository {

  override fun observe(): Flow<List<FeedTitle>> =
      store.observe().map { stored ->
        stored.titleByFeed.map { (feedUrl, title) -> FeedTitle(feedUrl, title) }
      }

  override suspend fun record(titles: List<FeedTitle>) {
    store.update { stored ->
      FeedTitles(stored.titleByFeed + titles.associate { it.feedUrl to it.title })
    }
  }
}
