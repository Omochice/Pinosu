package io.github.omochice.pinosu.feature.feed.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.omochice.pinosu.feature.feed.data.repository.HttpFeedDiscoveryRepository
import io.github.omochice.pinosu.feature.feed.data.repository.RelayFeedSubscriptionRepository
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedDiscoveryRepository
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedSubscriptionRepository
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedSubscriptionsUseCase
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedSubscriptionsUseCaseImpl
import io.github.omochice.pinosu.feature.feed.domain.usecase.PrepareFeedSubscriptionChangeUseCase
import io.github.omochice.pinosu.feature.feed.domain.usecase.PrepareFeedSubscriptionChangeUseCaseImpl
import io.github.omochice.pinosu.feature.feed.domain.usecase.PublishFeedSubscriptionListUseCase
import io.github.omochice.pinosu.feature.feed.domain.usecase.PublishFeedSubscriptionListUseCaseImpl

/** Hilt module for the list of feeds the user subscribes to */
@Module
@InstallIn(SingletonComponent::class)
interface FeedSubscriptionModule {

  @Binds
  fun bindSubscriptionRepository(impl: RelayFeedSubscriptionRepository): FeedSubscriptionRepository

  @Binds fun bindFeedDiscoveryRepository(impl: HttpFeedDiscoveryRepository): FeedDiscoveryRepository

  @Binds
  fun bindLoadListUseCase(impl: LoadFeedSubscriptionsUseCaseImpl): LoadFeedSubscriptionsUseCase

  @Binds
  fun bindPrepareChangeUseCase(
      impl: PrepareFeedSubscriptionChangeUseCaseImpl
  ): PrepareFeedSubscriptionChangeUseCase

  @Binds
  fun bindPublishListUseCase(
      impl: PublishFeedSubscriptionListUseCaseImpl
  ): PublishFeedSubscriptionListUseCase
}
