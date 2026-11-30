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
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest

class FeedTitleStoreTest {

  private val storeFile = DataStoreFile(FeedTitlesSerializer, "feed_titles.json")

  @AfterTest fun tearDown() = runBlocking { storeFile.delete() }

  @Test
  fun `what was stored is loaded by a later run of the app`() = runTest {
    FeedTitleStore(storeFile.open()).update { STORED }

    assertEquals(STORED, FeedTitleStore(storeFile.open()).load())
  }

  @Test
  fun `a store never written holds nothing`() = runTest {
    assertEquals(FeedTitles(), FeedTitleStore(storeFile.open()).load())
  }

  @Test
  fun `an update is given what is stored and replaces it`() = runTest {
    val store = FeedTitleStore(storeFile.open())
    store.update { STORED }

    store.update { current -> FeedTitles(current.titleByFeed + (OTHER_FEED to "Blog B")) }

    assertEquals(FeedTitles(mapOf(FEED to "Blog A", OTHER_FEED to "Blog B")), store.load())
  }

  @Test
  fun `clearing forgets everything`() = runTest {
    val store = FeedTitleStore(storeFile.open())
    store.update { STORED }

    store.clear()

    assertEquals(FeedTitles(), store.load())
    assertEquals(FeedTitles(), FeedTitleStore(storeFile.open()).load())
  }

  @Test
  fun `a store that cannot be read is taken as holding nothing`() = runTest {
    val unreadable =
        mockk<DataStore<FeedTitles>> { every { data } returns flow { throw IOException("disk") } }

    assertEquals(FeedTitles(), FeedTitleStore(unreadable).load())
  }

  @Test
  fun `a store that cannot be written does not fail the update`() = runTest {
    val unwritable =
        mockk<DataStore<FeedTitles>> { coEvery { updateData(any()) } throws IOException("full") }

    FeedTitleStore(unwritable).update { STORED }
  }

  @Test
  fun `a file that is not valid json is reported as corrupt`() = runTest {
    assertFailsWith<CorruptionException> {
      FeedTitlesSerializer.readFrom(ByteArrayInputStream("{not json".toByteArray()))
    }
  }

  private companion object {
    const val FEED = "https://a.example/feed"
    const val OTHER_FEED = "https://b.example/feed"
    val STORED = FeedTitles(mapOf(FEED to "Blog A"))
  }
}
