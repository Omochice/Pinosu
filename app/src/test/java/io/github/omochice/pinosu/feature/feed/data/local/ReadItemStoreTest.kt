package io.github.omochice.pinosu.feature.feed.data.local

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.io.ByteArrayInputStream
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class ReadItemStoreTest {

  private val storeFile =
      DataStoreFile(ReadItemsSerializer, "feed_read_items.json", UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() {
    runBlocking { storeFile.delete() }
  }

  @Test
  fun `what was stored is loaded by a later run of the app`() = runTest {
    ReadItemStore(storeFile.open()).update { STORED }

    assertEquals(STORED, ReadItemStore(storeFile.open()).load())
  }

  @Test
  fun `a store never written holds nothing`() = runTest {
    assertEquals(ReadItems(), ReadItemStore(storeFile.open()).load())
  }

  @Test
  fun `an update is given what is stored and replaces it`() = runTest {
    val store = ReadItemStore(storeFile.open())
    store.update { STORED }

    store.update { current -> ReadItems(current.lastSeenByFeed + (OTHER_FEED to mapOf("9" to 2L))) }

    assertEquals(
        ReadItems(mapOf(FEED to mapOf("1" to 1L), OTHER_FEED to mapOf("9" to 2L))),
        store.load(),
    )
  }

  @Test
  fun `clearing forgets everything`() = runTest {
    val store = ReadItemStore(storeFile.open())
    store.update { STORED }

    store.clear()

    assertEquals(ReadItems(), store.load())
    assertEquals(ReadItems(), ReadItemStore(storeFile.open()).load())
  }

  @Test
  fun `a store that cannot be read is taken as holding nothing`() = runTest {
    val unreadable =
        mockk<DataStore<ReadItems>> {
          every { data } returns flow { throw IOException("disk error") }
        }

    assertEquals(ReadItems(), ReadItemStore(unreadable).load())
  }

  @Test
  fun `a store that cannot be written reports that the update was not stored`() = runTest {
    val failure = IOException("disk full")
    val unwritable = mockk<DataStore<ReadItems>> { coEvery { updateData(any()) } throws failure }

    val stored = ReadItemStore(unwritable).update { STORED }

    assertEquals(failure, stored.exceptionOrNull())
  }

  @Test
  fun `an update that is stored reports success`() = runTest {
    assertEquals(Result.success(Unit), ReadItemStore(storeFile.open()).update { STORED })
  }

  @Test
  fun `a file that is not valid json is reported as corrupt`() = runTest {
    assertFailsWith<CorruptionException> {
      ReadItemsSerializer.readFrom(ByteArrayInputStream("{not json".toByteArray()))
    }
  }

  private companion object {
    const val FEED = "https://a.example/feed"
    const val OTHER_FEED = "https://b.example/feed"
    val STORED = ReadItems(mapOf(FEED to mapOf("1" to 1L)))
  }
}
