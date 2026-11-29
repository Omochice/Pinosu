package io.github.omochice.pinosu.feature.feed.data.local

import android.util.Log
import androidx.datastore.core.DataStore
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Read items kept on disk
 *
 * A store that cannot be read or written is treated as holding nothing, because showing a read item
 * as unread again costs the user less than failing the timeline.
 */
class ReadItemStore @Inject constructor(private val dataStore: DataStore<ReadItems>) {

  /** @return What is stored, or nothing when the store cannot be read */
  suspend fun load(): ReadItems =
      try {
        dataStore.data.first()
      } catch (e: IOException) {
        Log.w(TAG, "Failed to read the stored read items", e)
        ReadItems()
      }

  /**
   * Replace what is stored
   *
   * @param transform Gives what to store from what is stored now
   */
  suspend fun update(transform: (ReadItems) -> ReadItems) {
    try {
      dataStore.updateData { transform(it) }
    } catch (e: IOException) {
      Log.w(TAG, "Failed to store the read items", e)
    }
  }

  /**
   * Forget every read item
   *
   * @throws IOException when the store cannot be written
   */
  suspend fun clear() {
    dataStore.updateData { ReadItems() }
  }

  private companion object {
    const val TAG = "ReadItemStore"
  }
}
