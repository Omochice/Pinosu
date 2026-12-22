package io.github.omochice.pinosu.feature.feed.data.local

import io.github.omochice.pinosu.feature.feed.data.http.HttpDocumentFetcher
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Cache
import okhttp3.OkHttpClient

@OptIn(ExperimentalCoroutinesApi::class)
class FeedLogoutCleanupTest {

  private val server = MockWebServer().apply { start() }
  private val cacheDir: File = Files.createTempDirectory("feed-cache").toFile()
  private val cache = Cache(cacheDir, 1024L * 1024)
  private val storeFile =
      DataStoreFile(
          ArticleImageLookupsSerializer,
          "feed_article_images.json",
          UnconfinedTestDispatcher(),
      )
  private val readItemFile =
      DataStoreFile(ReadItemsSerializer, "feed_read_items.json", UnconfinedTestDispatcher())
  private val titleFile =
      DataStoreFile(FeedTitlesSerializer, "feed_titles.json", UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() {
    runBlocking {
      server.close()
      cache.close()
      cacheDir.deleteRecursively()
      storeFile.delete()
      readItemFile.delete()
      titleFile.delete()
    }
  }

  @Test
  fun `the downloaded feeds, the article images, the read items, and the feed titles are deleted`() =
      runTest {
        val url = server.url("/feed.xml").toString()
        server.enqueue(
            MockResponse.Builder().addHeader("Cache-Control", "max-age=3600").body("<rss/>").build()
        )
        HttpDocumentFetcher(OkHttpClient.Builder().cache(cache).build(), UnconfinedTestDispatcher())
            .fetch(url)
            .getOrThrow()
        val store = ArticleImageStore(storeFile.open())
        store.save(LINK, ArticleImageLookup(IMAGE, 1L))

        val readItems = ReadItemStore(readItemFile.open())
        readItems.update { READ }

        val titles = FeedTitleStore(titleFile.open())
        titles.update { TITLES }

        FeedLogoutCleanup(
                feedHttpCache = cache,
                articleImages = store,
                readItems = readItems,
                feedTitles = titles,
                ioDispatcher = UnconfinedTestDispatcher(),
            )
            .cleanUp()

        assertEquals(emptyList(), cache.urls().asSequence().toList())
        assertNull(store.find(LINK))
        assertEquals(ReadItems(), readItems.load())
        assertEquals(FeedTitles(), titles.observe().first())
      }

  @Test
  fun `the article images are deleted even when the feeds cannot be`() = runTest {
    val brokenCache = mockk<Cache> { every { evictAll() } throws IOException("disk error") }
    val store = ArticleImageStore(storeFile.open())
    store.save(LINK, ArticleImageLookup(IMAGE, 1L))

    FeedLogoutCleanup(
            feedHttpCache = brokenCache,
            articleImages = store,
            readItems = ReadItemStore(readItemFile.open()),
            feedTitles = titleStore(),
            ioDispatcher = UnconfinedTestDispatcher(),
        )
        .cleanUp()

    assertNull(store.find(LINK))
  }

  @Test
  fun `the feeds are deleted even when the article images cannot be`() = runTest {
    val brokenStore =
        mockk<ArticleImageStore> { coEvery { clear() } throws IOException("disk error") }
    val spiedCache = mockk<Cache>(relaxed = true)

    FeedLogoutCleanup(
            feedHttpCache = spiedCache,
            articleImages = brokenStore,
            readItems = ReadItemStore(readItemFile.open()),
            feedTitles = titleStore(),
            ioDispatcher = UnconfinedTestDispatcher(),
        )
        .cleanUp()

    coVerify(exactly = 1) { spiedCache.evictAll() }
  }

  @Test
  fun `the read items are deleted even when the feeds and the article images cannot be`() =
      runTest {
        val brokenCache = mockk<Cache> { every { evictAll() } throws IOException("disk error") }
        val brokenStore =
            mockk<ArticleImageStore> { coEvery { clear() } throws IOException("disk error") }
        val readItems = ReadItemStore(readItemFile.open())
        readItems.update { READ }

        FeedLogoutCleanup(
                feedHttpCache = brokenCache,
                articleImages = brokenStore,
                readItems = readItems,
                feedTitles = titleStore(),
                ioDispatcher = UnconfinedTestDispatcher(),
            )
            .cleanUp()

        assertEquals(ReadItems(), readItems.load())
      }

  @Test
  fun `the feeds and the article images are deleted even when the read items cannot be`() =
      runTest {
        val brokenReadItems =
            mockk<ReadItemStore> { coEvery { clear() } throws IOException("disk error") }
        val spiedCache = mockk<Cache>(relaxed = true)
        val store = ArticleImageStore(storeFile.open())
        store.save(LINK, ArticleImageLookup(IMAGE, 1L))

        FeedLogoutCleanup(
                feedHttpCache = spiedCache,
                articleImages = store,
                readItems = brokenReadItems,
                feedTitles = titleStore(),
                ioDispatcher = UnconfinedTestDispatcher(),
            )
            .cleanUp()

        coVerify(exactly = 1) { spiedCache.evictAll() }
        assertNull(store.find(LINK))
      }

  @Test
  fun `the feed titles are deleted even when nothing else can be`() = runTest {
    val brokenCache = mockk<Cache> { every { evictAll() } throws IOException("disk error") }
    val brokenStore =
        mockk<ArticleImageStore> { coEvery { clear() } throws IOException("disk error") }
    val brokenReadItems =
        mockk<ReadItemStore> { coEvery { clear() } throws IOException("disk error") }
    val titles = titleStore()
    titles.update { TITLES }

    FeedLogoutCleanup(
            feedHttpCache = brokenCache,
            articleImages = brokenStore,
            readItems = brokenReadItems,
            feedTitles = titles,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
        .cleanUp()

    assertEquals(FeedTitles(), titles.observe().first())
  }

  @Test
  fun `everything else is deleted even when the feed titles cannot be`() = runTest {
    val brokenTitles = mockk<FeedTitleStore> { coEvery { clear() } throws IOException("disk") }
    val spiedCache = mockk<Cache>(relaxed = true)
    val store = ArticleImageStore(storeFile.open())
    store.save(LINK, ArticleImageLookup(IMAGE, 1L))
    val readItems = ReadItemStore(readItemFile.open())
    readItems.update { READ }

    FeedLogoutCleanup(
            feedHttpCache = spiedCache,
            articleImages = store,
            readItems = readItems,
            feedTitles = brokenTitles,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
        .cleanUp()

    coVerify(exactly = 1) { spiedCache.evictAll() }
    assertNull(store.find(LINK))
    assertEquals(ReadItems(), readItems.load())
  }

  private suspend fun titleStore() = FeedTitleStore(titleFile.open())

  private companion object {
    val TITLES = FeedTitles(mapOf("https://a.example/feed" to "Blog A"))
    val READ = ReadItems(mapOf("https://a.example/feed" to mapOf("1" to 1L)))
    const val LINK = "https://example.com/article"
    const val IMAGE = "https://example.com/og.png"
  }
}
