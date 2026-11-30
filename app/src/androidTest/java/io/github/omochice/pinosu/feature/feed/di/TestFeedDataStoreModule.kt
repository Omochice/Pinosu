package io.github.omochice.pinosu.feature.feed.di

import androidx.datastore.core.DataStore
import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import io.github.omochice.pinosu.feature.feed.data.local.ArticleImageLookups
import io.github.omochice.pinosu.feature.feed.data.local.FeedTitles
import io.github.omochice.pinosu.feature.feed.data.local.ReadItems
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Test module giving every test its own, empty feed stores kept in memory
 *
 * Uses @TestInstallIn to automatically replace [FeedDataStoreModule] in all @HiltAndroidTest
 * classes. The tests share one process while each gets its own Hilt components, and DataStore
 * refuses a second store on a file that the store of an earlier test still holds open. Stores of
 * their own also keep an item one test read from being hidden in the next.
 */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [FeedDataStoreModule::class])
object TestFeedDataStoreModule {

  @Provides
  @Singleton
  fun provideArticleImageDataStore(): DataStore<ArticleImageLookups> =
      InMemoryDataStore(ArticleImageLookups())

  @Provides
  @Singleton
  fun provideReadItemDataStore(): DataStore<ReadItems> = InMemoryDataStore(ReadItems())

  @Provides
  @Singleton
  fun provideFeedTitleDataStore(): DataStore<FeedTitles> = InMemoryDataStore(FeedTitles())
}

private class InMemoryDataStore<T>(initial: T) : DataStore<T> {

  private val state = MutableStateFlow(initial)

  private val writes = Mutex()

  override val data: Flow<T> = state

  override suspend fun updateData(transform: suspend (t: T) -> T): T = writes.withLock {
    transform(state.value).also { state.value = it }
  }
}
