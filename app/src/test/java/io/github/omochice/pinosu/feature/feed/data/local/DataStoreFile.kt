package io.github.omochice.pinosu.feature.feed.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin

/**
 * A file a store of the feed feature is kept in, opened with a real DataStore the way the app opens
 * it
 *
 * Opening it again stands for a later run of the app, which knows only what the file holds.
 *
 * @param T Value the store keeps
 * @param serializer Serializer the app stores the value with
 * @param fileName Name the app gives the file
 * @param ioDispatcher Dispatcher the DataStore reads and writes the file on
 */
internal class DataStoreFile<T>(
    private val serializer: Serializer<T>,
    fileName: String,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

  private val directory: File = Files.createTempDirectory("datastore").toFile()

  /** The stored file itself */
  val file = File(directory, fileName)

  private var job: Job? = null

  /** Open the file, closing the DataStore opened before so that only one is active */
  suspend fun open(): DataStore<T> {
    job?.cancelAndJoin()
    val newJob = SupervisorJob()
    job = newJob
    return DataStoreFactory.create(
        serializer = serializer,
        scope = CoroutineScope(ioDispatcher + newJob),
        produceFile = { file },
    )
  }

  /** Close the DataStore and delete the file */
  suspend fun delete() {
    job?.cancelAndJoin()
    directory.deleteRecursively()
  }
}
