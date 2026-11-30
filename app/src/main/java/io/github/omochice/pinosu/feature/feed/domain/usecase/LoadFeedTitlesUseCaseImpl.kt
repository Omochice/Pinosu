package io.github.omochice.pinosu.feature.feed.domain.usecase

import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTitle
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedRepository
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedTitleRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Implementation of [LoadFeedTitlesUseCase] */
class LoadFeedTitlesUseCaseImpl
@Inject
constructor(
    private val feedRepository: FeedRepository,
    private val titleRepository: FeedTitleRepository,
) : LoadFeedTitlesUseCase {

  override fun invoke(feedUrls: List<String>): Flow<List<FeedTitle>> = channelFlow {
    val distinctUrls = feedUrls.distinct()
    val stored = titleRepository.find(distinctUrls)
    if (stored.isNotEmpty()) send(stored)
    val permits = Semaphore(LoadFeedTimelineUseCaseImpl.MAX_CONCURRENT_FETCHES)
    (distinctUrls - stored.map { it.feedUrl }.toSet()).forEach { feedUrl ->
      launch {
        permits
            .withPermit { feedRepository.fetchFeed(feedUrl, FeedFetchMode.Normal) }
            .getOrNull()
            ?.let { FeedTitle.normalized(feedUrl, it.title) }
            ?.let {
              titleRepository.save(it)
              send(listOf(it))
            }
      }
    }
  }
}
