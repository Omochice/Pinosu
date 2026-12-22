package io.github.omochice.pinosu.feature.feed.data.local

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class FeedTitleStoreTest {

  private val storeFile =
      DataStoreFile(FeedTitlesSerializer, "feed_titles.json", UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() {
    runBlocking { storeFile.delete() }
  }

  @Test
  fun `what was stored is observed by a later run of the app`() = runTest {
    FeedTitleStore(storeFile.open()).update { STORED }

    assertEquals(STORED, FeedTitleStore(storeFile.open()).observe().first())
  }

  @Test
  fun `a store never written holds nothing`() = runTest {
    assertEquals(FeedTitles(), FeedTitleStore(storeFile.open()).observe().first())
  }

  @Test
  fun `an update is given what is stored and replaces it`() = runTest {
    val store = FeedTitleStore(storeFile.open())
    store.update { STORED }

    store.update { current -> FeedTitles(current.titleByFeed + (OTHER_FEED to "Blog B")) }

    assertEquals(
        FeedTitles(mapOf(FEED to "Blog A", OTHER_FEED to "Blog B")),
        store.observe().first(),
    )
  }

  @Test
  fun `an update reaches whoever is already observing`() = runTest {
    val store = FeedTitleStore(storeFile.open())
    store.update { STORED }
    val firstSeen = CompletableDeferred<Unit>()
    val observed = async { store.observe().onEach { firstSeen.complete(Unit) }.take(2).toList() }
    firstSeen.await()

    store.update { WITH_UNTITLED }

    assertEquals(listOf(STORED, WITH_UNTITLED), observed.await())
  }

  @Test
  fun `clearing forgets everything`() = runTest {
    val store = FeedTitleStore(storeFile.open())
    store.update { STORED }

    store.clear()

    assertEquals(FeedTitles(), store.observe().first())
    assertEquals(FeedTitles(), FeedTitleStore(storeFile.open()).observe().first())
  }

  @Test
  fun `a store that cannot be read is observed as holding nothing`() = runTest {
    val unreadable =
        mockk<DataStore<FeedTitles>> { every { data } returns flow { throw IOException("disk") } }

    assertEquals(listOf(FeedTitles()), FeedTitleStore(unreadable).observe().toList())
  }

  @Test
  fun `a store that cannot be written does not fail the update`() = runTest {
    val unwritable =
        mockk<DataStore<FeedTitles>> { coEvery { updateData(any()) } throws IOException("full") }

    FeedTitleStore(unwritable).update { STORED }
  }

  @Test
  fun `a feed known to name no title is kept as such`() = runTest {
    val output = ByteArrayOutputStream()
    FeedTitlesSerializer.writeTo(WITH_UNTITLED, output)

    assertEquals(
        WITH_UNTITLED,
        FeedTitlesSerializer.readFrom(ByteArrayInputStream(output.toByteArray())),
    )
  }

  @Test
  fun `a file written before untitled feeds were kept is still read`() = runTest {
    val written = """{"titleByFeed":{"$FEED":"Blog A"}}"""

    assertEquals(STORED, FeedTitlesSerializer.readFrom(ByteArrayInputStream(written.toByteArray())))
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
    val WITH_UNTITLED = FeedTitles(mapOf(FEED to "Blog A", OTHER_FEED to null))
  }
}
