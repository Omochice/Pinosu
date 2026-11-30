package io.github.omochice.pinosu.feature.feed.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.omochice.pinosu.feature.feed.data.local.ArticleImageLookups
import io.github.omochice.pinosu.feature.feed.data.local.ArticleImageLookupsSerializer
import io.github.omochice.pinosu.feature.feed.data.local.FeedTitles
import io.github.omochice.pinosu.feature.feed.data.local.FeedTitlesSerializer
import io.github.omochice.pinosu.feature.feed.data.local.ReadItems
import io.github.omochice.pinosu.feature.feed.data.local.ReadItemsSerializer
import java.io.File
import javax.inject.Singleton

/** Hilt module for what the feed feature stores with DataStore */
@Module
@InstallIn(SingletonComponent::class)
object FeedDataStoreModule {

  private const val ARTICLE_IMAGES_FILE = "feed_article_images.json"
  private const val READ_ITEMS_FILE = "feed_read_items.json"
  private const val FEED_TITLES_FILE = "feed_titles.json"

  /**
   * The file is in the no-backup directory rather than the files directory, because the lookups can
   * be repeated and are not worth restoring on another device, and not in the cache directory,
   * which the system may clear while the file is open.
   *
   * A corrupt file is replaced rather than reported as the auth data is, for the same reason.
   */
  @Provides
  @Singleton
  fun provideArticleImageDataStore(
      @ApplicationContext context: Context
  ): DataStore<ArticleImageLookups> =
      DataStoreFactory.create(
          serializer = ArticleImageLookupsSerializer,
          corruptionHandler = ReplaceFileCorruptionHandler { ArticleImageLookups() },
          produceFile = { File(context.noBackupFilesDir, ARTICLE_IMAGES_FILE) },
      )

  /**
   * The file is in the no-backup directory rather than the files directory, because the read items
   * are deleted only on logout, so a backup restored onto a device where someone else logs in would
   * hand them the read items of the user who was backed up.
   *
   * A corrupt file is replaced rather than reported, because showing read items as unread again
   * costs the user less than a timeline that cannot open.
   */
  @Provides
  @Singleton
  fun provideReadItemDataStore(@ApplicationContext context: Context): DataStore<ReadItems> =
      DataStoreFactory.create(
          serializer = ReadItemsSerializer,
          corruptionHandler = ReplaceFileCorruptionHandler { ReadItems() },
          produceFile = { File(context.noBackupFilesDir, READ_ITEMS_FILE) },
      )

  /**
   * The file is in the no-backup directory rather than the files directory, because the titles are
   * fetched again from the feeds and are not worth restoring on another device, and not in the
   * cache directory, which the system may clear while the file is open.
   *
   * A corrupt file is replaced rather than reported, for the same reason.
   */
  @Provides
  @Singleton
  fun provideFeedTitleDataStore(@ApplicationContext context: Context): DataStore<FeedTitles> =
      DataStoreFactory.create(
          serializer = FeedTitlesSerializer,
          corruptionHandler = ReplaceFileCorruptionHandler { FeedTitles() },
          produceFile = { File(context.noBackupFilesDir, FEED_TITLES_FILE) },
      )
}
