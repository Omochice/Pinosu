package io.github.omochice.pinosu.feature.feed.data.local

import android.util.Log
import io.github.omochice.pinosu.core.di.IoDispatcher
import io.github.omochice.pinosu.core.logout.LogoutCleanup
import io.github.omochice.pinosu.feature.feed.data.http.FeedHttp
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.Cache

/**
 * Deletes the downloaded feeds, the article image lookups, the read items, and the feed titles kept
 * on disk
 *
 * @param feedHttpCache Cache the feed client keeps downloaded feeds in
 * @param articleImages Store of the article image lookups
 * @param readItems Store of the read items
 * @param feedTitles Store of the feed titles
 * @param ioDispatcher Dispatcher the downloaded feeds are deleted on
 */
class FeedLogoutCleanup
@Inject
constructor(
    @FeedHttp private val feedHttpCache: Cache,
    private val articleImages: ArticleImageStore,
    private val readItems: ReadItemStore,
    private val feedTitles: FeedTitleStore,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : LogoutCleanup {

  override suspend fun cleanUp() {
    try {
      withContext(ioDispatcher) { feedHttpCache.evictAll() }
    } catch (e: IOException) {
      Log.w(TAG, "Failed to delete the downloaded feeds", e)
    }
    try {
      articleImages.clear()
    } catch (e: IOException) {
      Log.w(TAG, "Failed to delete the stored article images", e)
    }
    try {
      readItems.clear()
    } catch (e: IOException) {
      Log.w(TAG, "Failed to delete the stored read items", e)
    }
    try {
      feedTitles.clear()
    } catch (e: IOException) {
      Log.w(TAG, "Failed to delete the stored feed titles", e)
    }
  }

  private companion object {
    const val TAG = "FeedLogoutCleanup"
  }
}
