package io.github.omochice.pinosu.feature.feed.domain.usecase

import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedRepository
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemRepository
import javax.inject.Inject

/** Implementation of [MarkFeedReadUseCase] */
class MarkFeedReadUseCaseImpl
@Inject
constructor(
    private val feedRepository: FeedRepository,
    private val readItems: ReadItemRepository,
) : MarkFeedReadUseCase {

  override suspend fun mark(feedUrl: String): Result<Set<FeedItemKey>> =
      feedRepository.fetchFeed(feedUrl, FeedFetchMode.Normal).map { feed ->
        readItems.markRead(feed.items.map { it.key }.toSet())
      }

  override suspend fun undo(marked: Set<FeedItemKey>) {
    readItems.markUnread(marked)
  }
}
