package io.github.omochice.pinosu.feature.feed.domain.usecase

import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTitle
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedRepository
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedTitleRepository
import javax.inject.Inject
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Implementation of [FetchUnknownFeedTitlesUseCase] */
class FetchUnknownFeedTitlesUseCaseImpl
@Inject
constructor(
    private val feedRepository: FeedRepository,
    private val titleRepository: FeedTitleRepository,
) : FetchUnknownFeedTitlesUseCase {

  override suspend fun invoke(feedUrls: List<String>) {
    val known = titleRepository.observe().first().map { it.feedUrl }.toSet()
    val permits = Semaphore(LoadFeedTimelineUseCaseImpl.MAX_CONCURRENT_FETCHES)
    coroutineScope {
      feedUrls
          .distinct()
          .filterNot { it in known }
          .forEach { feedUrl ->
            launch {
              permits
                  .withPermit { feedRepository.fetchFeed(feedUrl, FeedFetchMode.Normal) }
                  .onSuccess {
                    titleRepository.record(listOf(FeedTitle.normalized(feedUrl, it.title)))
                  }
            }
          }
    }
  }
}
