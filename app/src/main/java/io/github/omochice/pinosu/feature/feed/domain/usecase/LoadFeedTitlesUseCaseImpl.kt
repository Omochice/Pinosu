package io.github.omochice.pinosu.feature.feed.domain.usecase

import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTitle
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Implementation of [LoadFeedTitlesUseCase] */
class LoadFeedTitlesUseCaseImpl @Inject constructor(private val feedRepository: FeedRepository) :
    LoadFeedTitlesUseCase {

  override fun invoke(feedUrls: List<String>): Flow<FeedTitle> = channelFlow {
    val permits = Semaphore(LoadFeedTimelineUseCaseImpl.MAX_CONCURRENT_FETCHES)
    feedUrls.distinct().forEach { feedUrl ->
      launch {
        permits
            .withPermit { feedRepository.fetchFeed(feedUrl, FeedFetchMode.Normal) }
            .getOrNull()
            ?.title
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { send(FeedTitle(feedUrl, it)) }
      }
    }
  }
}
