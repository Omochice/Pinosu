package io.github.omochice.pinosu.feature.feed.domain.usecase

import io.github.omochice.pinosu.feature.feed.domain.model.FeedTitle
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedTitleRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Feed titles kept in memory, standing for the ones the device keeps */
internal class FakeFeedTitleRepository : FeedTitleRepository {

  /** Title recorded for each feed, or null for a feed recorded as naming none, keyed by feed URL */
  val titles = MutableStateFlow<Map<String, String?>>(emptyMap())

  override fun observe(): Flow<List<FeedTitle>> = titles.map { recorded ->
    recorded.map { (url, title) -> FeedTitle(url, title) }
  }

  override suspend fun record(titles: List<FeedTitle>) {
    this.titles.update { recorded -> recorded + titles.associate { it.feedUrl to it.title } }
  }
}
