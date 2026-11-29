package io.github.omochice.pinosu.feature.feed.data.local

import android.util.Log
import androidx.datastore.core.DataStore
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Read items kept on disk
 *
 * A store that cannot be read is treated as holding nothing, because showing a read item as unread
 * again costs the user less than failing the timeline. A write that fails is logged and reported to
 * the caller, who knows whether the user has to be told.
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
   * @return Success once it is stored, or a failure with the [IOException] that kept it from being
   *   stored
   */
  suspend fun update(transform: (ReadItems) -> ReadItems): Result<Unit> =
      try {
        dataStore.updateData { transform(it) }
        Result.success(Unit)
      } catch (e: IOException) {
        Log.w(TAG, "Failed to store the read items", e)
        Result.failure(e)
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
