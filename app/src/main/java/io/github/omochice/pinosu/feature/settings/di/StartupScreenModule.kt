package io.github.omochice.pinosu.feature.settings.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.omochice.pinosu.feature.settings.data.repository.LocalStartupScreenRepository
import io.github.omochice.pinosu.feature.settings.domain.repository.StartupScreenRepository
import io.github.omochice.pinosu.feature.settings.domain.usecase.ObserveStartupScreenUseCase
import io.github.omochice.pinosu.feature.settings.domain.usecase.ObserveStartupScreenUseCaseImpl
import io.github.omochice.pinosu.feature.settings.domain.usecase.SetStartupScreenUseCase
import io.github.omochice.pinosu.feature.settings.domain.usecase.SetStartupScreenUseCaseImpl

/**
 * Hilt module for the startup screen setting.
 *
 * Provides the startup screen repository and use cases.
 */
@Module
@InstallIn(SingletonComponent::class)
interface StartupScreenModule {

  @Binds
  fun bindStartupScreenRepository(impl: LocalStartupScreenRepository): StartupScreenRepository

  @Binds
  fun bindObserveStartupScreen(impl: ObserveStartupScreenUseCaseImpl): ObserveStartupScreenUseCase

  @Binds fun bindSetStartupScreen(impl: SetStartupScreenUseCaseImpl): SetStartupScreenUseCase
}
