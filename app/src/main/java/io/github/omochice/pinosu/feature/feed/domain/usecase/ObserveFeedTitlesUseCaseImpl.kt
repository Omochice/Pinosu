package io.github.omochice.pinosu.feature.feed.domain.usecase

import io.github.omochice.pinosu.feature.feed.domain.model.FeedTitle
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedTitleRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** Implementation of [ObserveFeedTitlesUseCase] */
class ObserveFeedTitlesUseCaseImpl
@Inject
constructor(
    private val titleRepository: FeedTitleRepository,
) : ObserveFeedTitlesUseCase {

  override fun invoke(): Flow<List<FeedTitle>> = titleRepository.observe()
}
