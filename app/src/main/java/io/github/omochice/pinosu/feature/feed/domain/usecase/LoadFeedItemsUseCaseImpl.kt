package io.github.omochice.pinosu.feature.feed.domain.usecase

import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedRepository
import javax.inject.Inject

/** Implementation of [LoadFeedItemsUseCase] */
class LoadFeedItemsUseCaseImpl @Inject constructor(private val feedRepository: FeedRepository) :
    LoadFeedItemsUseCase {

  override suspend fun invoke(feedUrl: String, mode: FeedFetchMode): Result<List<FeedItem>> =
      feedRepository.fetchFeed(feedUrl, mode).map { mergeNewestFirst(listOf(it.items)) }
}
