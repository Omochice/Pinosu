package io.github.omochice.pinosu.feature.feed.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.omochice.pinosu.feature.feed.data.repository.LocalReadItemRepository
import io.github.omochice.pinosu.feature.feed.data.repository.LocalReadItemVisibilityRepository
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemRepository
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemVisibilityRepository
import io.github.omochice.pinosu.feature.feed.domain.usecase.MarkFeedReadUseCase
import io.github.omochice.pinosu.feature.feed.domain.usecase.MarkFeedReadUseCaseImpl

/** Hilt module for which feed items the user has read */
@Module
@InstallIn(SingletonComponent::class)
interface ReadItemModule {

  @Binds fun bindReadItemRepository(impl: LocalReadItemRepository): ReadItemRepository

  @Binds
  fun bindReadItemVisibility(impl: LocalReadItemVisibilityRepository): ReadItemVisibilityRepository

  @Binds fun bindMarkFeedReadUseCase(impl: MarkFeedReadUseCaseImpl): MarkFeedReadUseCase
}
