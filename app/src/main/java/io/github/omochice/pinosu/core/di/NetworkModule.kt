package io.github.omochice.pinosu.core.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import okhttp3.OkHttpClient

/**
 * Hilt module for Network dependency injection
 *
 * Provides OkHttpClient instance for HTTP communication.
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
  private const val TIMEOUT_SECONDS = 10L

  @Provides
  @Singleton
  fun provideOkHttpClient(): OkHttpClient {
    return OkHttpClient.Builder()
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()
  }
}
