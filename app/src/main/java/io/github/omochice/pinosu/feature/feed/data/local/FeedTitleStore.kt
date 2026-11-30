package io.github.omochice.pinosu.feature.feed.data.local

import android.util.Log
import androidx.datastore.core.DataStore
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

/**
 * Feed titles kept on disk
 *
 * A store that cannot be read or written is treated as holding nothing and the write as never made,
 * because a title can always be fetched from its feed again.
 */
class FeedTitleStore @Inject constructor(private val dataStore: DataStore<FeedTitles>) {

  /**
   * @return What is stored now and after each change, or nothing, once, when the store cannot be
   *   read
   */
  fun observe(): Flow<FeedTitles> =
      dataStore.data.catch { e ->
        if (e !is IOException) throw e
        Log.w(TAG, "Failed to read the stored feed titles", e)
        emit(FeedTitles())
      }

  /**
   * Replace what is stored, or leave it as it is when the store cannot be written
   *
   * @param transform Gives what to store from what is stored now
   */
  suspend fun update(transform: (FeedTitles) -> FeedTitles) {
    try {
      dataStore.updateData { transform(it) }
    } catch (e: IOException) {
      Log.w(TAG, "Failed to store the feed titles", e)
    }
  }

  /**
   * Forget every stored title
   *
   * @throws IOException when the store cannot be written
   */
  suspend fun clear() {
    dataStore.updateData { FeedTitles() }
  }

  private companion object {
    const val TAG = "FeedTitleStore"
  }
}
