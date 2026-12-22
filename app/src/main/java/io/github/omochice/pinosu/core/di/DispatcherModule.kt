package io.github.omochice.pinosu.core.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Hilt module providing the coroutine dispatchers, so code that switches threads can be tested on a
 * test dispatcher
 */
@Module
@InstallIn(SingletonComponent::class)
object DispatcherModule {

  /** @return The dispatcher for blocking I/O */
  @Provides @IoDispatcher fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

  /** @return The dispatcher for CPU-bound work */
  @Provides
  @DefaultDispatcher
  fun provideDefaultDispatcher(): CoroutineDispatcher = Dispatchers.Default
}
