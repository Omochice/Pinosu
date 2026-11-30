package io.github.omochice.pinosu.feature.feed.data.local

import android.util.Log
import androidx.datastore.core.DataStore
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Feed titles kept on disk
 *
 * A store that cannot be read or written is treated as holding nothing and the write as never made,
 * because a title can always be fetched from its feed again.
 */
class FeedTitleStore @Inject constructor(private val dataStore: DataStore<FeedTitles>) {

  /** @return What is stored, or nothing when the store cannot be read */
  suspend fun load(): FeedTitles =
      try {
        dataStore.data.first()
      } catch (e: IOException) {
        Log.w(TAG, "Failed to read the stored feed titles", e)
        FeedTitles()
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
