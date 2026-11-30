package io.github.omochice.pinosu.feature.feed.data.repository

import io.github.omochice.pinosu.feature.feed.data.local.FeedTitleStore
import io.github.omochice.pinosu.feature.feed.data.local.FeedTitles
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTitle
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedTitleRepository
import javax.inject.Inject

/**
 * Implementation of [FeedTitleRepository] keeping the titles on the device
 *
 * @param store Where the titles are kept
 */
class LocalFeedTitleRepository @Inject constructor(private val store: FeedTitleStore) :
    FeedTitleRepository {

  override suspend fun find(feedUrls: List<String>): List<FeedTitle> {
    val stored = store.load().titleByFeed
    return feedUrls.mapNotNull { url -> stored[url]?.let { FeedTitle(url, it) } }
  }

  override suspend fun save(title: FeedTitle) {
    store.update { FeedTitles(it.titleByFeed + (title.feedUrl to title.title)) }
  }

  override suspend fun refresh(subscribedFeedUrls: List<String>, fetched: List<FeedTitle>) {
    val subscribed = subscribedFeedUrls.toSet()
    store.update { stored ->
      FeedTitles(
          stored.titleByFeed.filterKeys { it in subscribed } +
              fetched.associate { it.feedUrl to it.title }
      )
    }
  }
}
