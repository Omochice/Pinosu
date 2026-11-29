package io.github.omochice.pinosu.feature.feed.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.omochice.pinosu.feature.feed.data.repository.LocalReadItemRepository
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemRepository

/** Hilt module for which feed items the user has read */
@Module
@InstallIn(SingletonComponent::class)
interface ReadItemModule {

  @Binds fun bindReadItemRepository(impl: LocalReadItemRepository): ReadItemRepository
}
