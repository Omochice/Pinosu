package io.github.omochice.pinosu.feature.feed.domain.usecase

import io.github.omochice.pinosu.feature.feed.domain.model.FeedTitle
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedTitleRepository

/** Feed titles kept in memory, standing for the ones the device keeps */
internal class FakeFeedTitleRepository : FeedTitleRepository {

  /** Title of each feed, keyed by feed URL as subscribed */
  val titles = mutableMapOf<String, String>()

  /** The arguments of every [refresh] call so far */
  val refreshes = mutableListOf<Refresh>()

  override suspend fun find(feedUrls: List<String>): List<FeedTitle> = feedUrls.mapNotNull { url ->
    titles[url]?.let { FeedTitle(url, it) }
  }

  override suspend fun save(title: FeedTitle) {
    titles[title.feedUrl] = title.title
  }

  override suspend fun refresh(subscribedFeedUrls: List<String>, fetched: List<FeedTitle>) {
    refreshes += Refresh(subscribedFeedUrls, fetched)
  }

  /**
   * One [refresh] call
   *
   * @property subscribedFeedUrls Feeds the call said are subscribed
   * @property fetched Titles the call gave
   */
  data class Refresh(val subscribedFeedUrls: List<String>, val fetched: List<FeedTitle>)
}
