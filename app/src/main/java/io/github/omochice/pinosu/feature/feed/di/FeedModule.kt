package io.github.omochice.pinosu.feature.feed.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.omochice.pinosu.core.logout.LogoutCleanup
import io.github.omochice.pinosu.feature.feed.data.local.FeedLogoutCleanup
import io.github.omochice.pinosu.feature.feed.data.parser.FeedParser
import io.github.omochice.pinosu.feature.feed.data.parser.JsoupFeedParser
import io.github.omochice.pinosu.feature.feed.data.repository.HttpFeedRepository
import io.github.omochice.pinosu.feature.feed.data.repository.LocalFeedTitleRepository
import io.github.omochice.pinosu.feature.feed.data.repository.OgpArticleImageRepository
import io.github.omochice.pinosu.feature.feed.domain.repository.ArticleImageRepository
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedRepository
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedTitleRepository
import io.github.omochice.pinosu.feature.feed.domain.usecase.FetchUnknownFeedTitlesUseCase
import io.github.omochice.pinosu.feature.feed.domain.usecase.FetchUnknownFeedTitlesUseCaseImpl
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedItemsUseCase
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedItemsUseCaseImpl
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedTimelineUseCase
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedTimelineUseCaseImpl
import io.github.omochice.pinosu.feature.feed.domain.usecase.ObserveFeedTitlesUseCase
import io.github.omochice.pinosu.feature.feed.domain.usecase.ObserveFeedTitlesUseCaseImpl

/** Hilt module for the feed feature */
@Module
@InstallIn(SingletonComponent::class)
interface FeedModule {

  @Binds fun bindFeedParser(impl: JsoupFeedParser): FeedParser

  @Binds fun bindFeedRepository(impl: HttpFeedRepository): FeedRepository

  @Binds fun bindArticleImageRepository(impl: OgpArticleImageRepository): ArticleImageRepository

  @Binds fun bindFeedTitleRepository(impl: LocalFeedTitleRepository): FeedTitleRepository

  @Binds fun bindLoadFeedTimelineUseCase(impl: LoadFeedTimelineUseCaseImpl): LoadFeedTimelineUseCase

  @Binds fun bindLoadFeedItemsUseCase(impl: LoadFeedItemsUseCaseImpl): LoadFeedItemsUseCase

  @Binds
  fun bindFetchUnknownTitlesUseCase(
      impl: FetchUnknownFeedTitlesUseCaseImpl
  ): FetchUnknownFeedTitlesUseCase

  @Binds fun bindObserveTitlesUseCase(impl: ObserveFeedTitlesUseCaseImpl): ObserveFeedTitlesUseCase

  companion object {
    @Provides
    @IntoSet
    fun provideFeedLogoutCleanup(cleanup: FeedLogoutCleanup): LogoutCleanup = cleanup
  }
}
