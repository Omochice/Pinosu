package io.github.omochice.pinosu.feature.bookmark.data.repository

import io.github.omochice.pinosu.core.metadata.UrlMetadata
import io.github.omochice.pinosu.core.metadata.UrlMetadataFetcher
import io.github.omochice.pinosu.core.model.NostrEvent
import io.github.omochice.pinosu.core.nip.nip89.ClientTagRepository
import io.github.omochice.pinosu.core.nip.nipb0.NipB0
import io.github.omochice.pinosu.core.relay.RelayConfig
import io.github.omochice.pinosu.core.relay.RelayListProvider
import io.github.omochice.pinosu.core.relay.RelayPool
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Unit tests for [RelayBookmarkRepository] rawJson population
 *
 * Uses Robolectric because RelayBookmarkRepository depends on android.util.Log and Pubkey (quartz).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class RelayBookmarkRepositoryTest {

  private lateinit var relayPool: RelayPool
  private lateinit var relayListProvider: RelayListProvider
  private lateinit var urlMetadataFetcher: UrlMetadataFetcher
  private lateinit var clientTagRepository: ClientTagRepository
  private lateinit var repository: RelayBookmarkRepository

  private val json = Json { ignoreUnknownKeys = true }

  @BeforeTest
  fun setup() {
    relayPool = mockk()
    relayListProvider = mockk()
    urlMetadataFetcher = mockk()
    clientTagRepository = mockk(relaxed = true)
    every { clientTagRepository.clientTagEnabledFlow } returns MutableStateFlow(true)
    repository =
        RelayBookmarkRepository(
            relayPool = relayPool,
            relayListProvider = relayListProvider,
            urlMetadataFetcher = urlMetadataFetcher,
            clientTagRepository = clientTagRepository,
            clock = Clock.fixed(Instant.ofEpochSecond(NOW), ZoneOffset.UTC),
        )
  }

  @Test
  fun `getBookmarkList populates rawJson with serialized NostrEvent`() = runTest {
    val event =
        NostrEvent(
            id = "event123",
            pubkey = "pubkey456",
            createdAt = 1_700_000_000L,
            kind = NipB0.KIND_BOOKMARK_LIST,
            tags = listOf(listOf("d", "example.com/article"), listOf("title", "Test Article")),
            content = "",
            sig = "sig789",
        )

    coEvery { relayListProvider.getRelays() } returns
        listOf(RelayConfig(url = "wss://relay.example.com"))
    coEvery { relayPool.subscribeWithTimeout(any(), any(), any()) } returns listOf(event)
    coEvery { urlMetadataFetcher.fetchMetadata(any()) } returns
        Result.success(
            UrlMetadata(title = "Fetched Title", imageUrl = "https://example.com/img.jpg")
        )

    val result = repository.getBookmarkList(TEST_VALID_NPUB)

    assertTrue(result.isSuccess, "Result should be success")
    val bookmarkList = result.getOrNull()
    assertNotNull(bookmarkList, "BookmarkList should not be null")
    val items = bookmarkList.items
    assertEquals(1, items.size, "Should have 1 bookmark item")

    val rawJson = items[0].rawJson
    assertNotNull(rawJson, "rawJson should not be null")

    val deserializedEvent = json.decodeFromString<NostrEvent>(rawJson)
    assertEquals("event123", deserializedEvent.id, "Deserialized event id should match")
    assertEquals("sig789", deserializedEvent.sig, "Deserialized event sig should match")
    assertEquals(
        NipB0.KIND_BOOKMARK_LIST,
        deserializedEvent.kind,
        "Deserialized event kind should match",
    )
  }

  @Test
  fun `getBookmarkList populates imageUrl from metadata`() = runTest {
    val event =
        NostrEvent(
            id = "event456",
            pubkey = "pubkey789",
            createdAt = 1_700_000_000L,
            kind = NipB0.KIND_BOOKMARK_LIST,
            tags = listOf(listOf("d", "example.com/page"), listOf("title", "Page Title")),
            content = "",
            sig = "sig123",
        )

    coEvery { relayListProvider.getRelays() } returns
        listOf(RelayConfig(url = "wss://relay.example.com"))
    coEvery { relayPool.subscribeWithTimeout(any(), any(), any()) } returns listOf(event)
    coEvery { urlMetadataFetcher.fetchMetadata(any()) } returns
        Result.success(UrlMetadata(title = "OG Title", imageUrl = "https://example.com/ogp.jpg"))

    val result = repository.getBookmarkList(TEST_VALID_NPUB)

    assertTrue(result.isSuccess, "Result should be success")
    val items = result.getOrNull()!!.items
    assertEquals(1, items.size, "Should have 1 bookmark item")
    assertEquals(
        "https://example.com/ogp.jpg",
        items[0].imageUrl,
        "imageUrl should be populated from metadata",
    )
  }

  @Test
  fun `getBookmarkList sets null imageUrl when metadata fetch fails`() = runTest {
    val event =
        NostrEvent(
            id = "event789",
            pubkey = "pubkey012",
            createdAt = 1_700_000_000L,
            kind = NipB0.KIND_BOOKMARK_LIST,
            tags = listOf(listOf("d", "example.com/fail"), listOf("title", "Fail Title")),
            content = "",
            sig = "sig456",
        )

    coEvery { relayListProvider.getRelays() } returns
        listOf(RelayConfig(url = "wss://relay.example.com"))
    coEvery { relayPool.subscribeWithTimeout(any(), any(), any()) } returns listOf(event)
    coEvery { urlMetadataFetcher.fetchMetadata(any()) } returns
        Result.failure(Exception("Network error"))

    val result = repository.getBookmarkList(TEST_VALID_NPUB)

    assertTrue(result.isSuccess, "Result should be success")
    val items = result.getOrNull()!!.items
    assertEquals(1, items.size, "Should have 1 bookmark item")
    assertEquals("Fail Title", items[0].title, "Title should fall back to title tag")
    assertEquals(null, items[0].imageUrl, "imageUrl should be null when metadata fetch fails")
  }

  @Test
  fun `getBookmarkList skips event when rTags contain only invalid URLs`() = runTest {
    val event =
        NostrEvent(
            id = "eventInvalid",
            pubkey = "pubkeyInvalid",
            createdAt = 1_700_000_000L,
            kind = NipB0.KIND_BOOKMARK_LIST,
            tags = listOf(listOf("r", "not-a-valid-url")),
            content = "",
            sig = "sigInvalid",
        )

    coEvery { relayListProvider.getRelays() } returns
        listOf(RelayConfig(url = "wss://relay.example.com"))
    coEvery { relayPool.subscribeWithTimeout(any(), any(), any()) } returns listOf(event)

    val result = repository.getBookmarkList(TEST_VALID_NPUB)

    assertTrue(result.isSuccess, "Result should be success")
    val items = result.getOrNull()!!.items
    assertEquals(0, items.size, "Event with only invalid rTags should be skipped")
  }

  @Test
  fun `getBookmarkList includes until in filter when provided`() = runTest {
    val event =
        NostrEvent(
            id = "eventUntil",
            pubkey = "pubkeyUntil",
            createdAt = 1_699_999_000L,
            kind = NipB0.KIND_BOOKMARK_LIST,
            tags = listOf(listOf("d", "example.com/old"), listOf("title", "Old Article")),
            content = "",
            sig = "sigUntil",
        )

    coEvery { relayListProvider.getRelays() } returns
        listOf(RelayConfig(url = "wss://relay.example.com"))
    coEvery { relayPool.subscribeWithTimeout(any(), any(), any()) } returns listOf(event)
    coEvery { urlMetadataFetcher.fetchMetadata(any()) } returns
        Result.success(UrlMetadata(title = "Old Title", imageUrl = null))

    val untilTimestamp = 1_700_000_000L
    repository.getBookmarkList(TEST_VALID_NPUB, until = untilTimestamp)

    coVerify {
      relayPool.subscribeWithTimeout(
          any(),
          match { it.single().contains("\"until\":$untilTimestamp") },
          any(),
      )
    }
  }

  @Test
  fun `getBookmarkList does not include until in filter when null`() = runTest {
    val event =
        NostrEvent(
            id = "eventNoUntil",
            pubkey = "pubkeyNoUntil",
            createdAt = 1_700_000_000L,
            kind = NipB0.KIND_BOOKMARK_LIST,
            tags = listOf(listOf("d", "example.com/new"), listOf("title", "New Article")),
            content = "",
            sig = "sigNoUntil",
        )

    coEvery { relayListProvider.getRelays() } returns
        listOf(RelayConfig(url = "wss://relay.example.com"))
    coEvery { relayPool.subscribeWithTimeout(any(), any(), any()) } returns listOf(event)
    coEvery { urlMetadataFetcher.fetchMetadata(any()) } returns
        Result.success(UrlMetadata(title = "New Title", imageUrl = null))

    repository.getBookmarkList(TEST_VALID_NPUB)

    coVerify {
      relayPool.subscribeWithTimeout(any(), match { !it.single().contains("\"until\"") }, any())
    }
  }

  @Test
  fun `getBookmarkList includes authors constraint when authorPubkey is provided`() = runTest {
    coEvery { relayListProvider.getRelays() } returns
        listOf(RelayConfig(url = "wss://relay.example.com"))
    coEvery { relayPool.subscribeWithTimeout(any(), any(), any()) } returns emptyList()

    repository.getBookmarkList(TEST_VALID_NPUB)

    coVerify {
      relayPool.subscribeWithTimeout(any(), match { it.single().contains("\"authors\"") }, any())
    }
  }

  @Test
  fun `getBookmarkList omits authors constraint when authorPubkey is null`() = runTest {
    coEvery { relayListProvider.getRelays() } returns
        listOf(RelayConfig(url = "wss://relay.example.com"))
    coEvery { relayPool.subscribeWithTimeout(any(), any(), any()) } returns emptyList()

    repository.getBookmarkList(authorPubkey = null)

    coVerify {
      relayPool.subscribeWithTimeout(any(), match { !it.single().contains("\"authors\"") }, any())
    }
  }

  @Test
  fun `getBookmarkList reports hasMore true when a full page of events is returned`() = runTest {
    val events =
        (1..RelayBookmarkRepository.PAGE_SIZE).map { i ->
          NostrEvent(
              id = "event$i",
              pubkey = "pubkey$i",
              createdAt = 1_700_000_000L - i,
              kind = NipB0.KIND_BOOKMARK_LIST,
              tags = listOf(listOf("r", "not-a-valid-url")),
              content = "",
              sig = "sig$i",
          )
        }

    coEvery { relayListProvider.getRelays() } returns
        listOf(RelayConfig(url = "wss://relay.example.com"))
    coEvery { relayPool.subscribeWithTimeout(any(), any(), any()) } returns events

    val bookmarkList = repository.getBookmarkList(TEST_VALID_NPUB).getOrNull()

    assertNotNull(bookmarkList, "BookmarkList should not be null")
    assertEquals(0, bookmarkList.items.size, "Events without a usable URL are not displayable")
    assertTrue(
        bookmarkList.hasMore,
        "hasMore should be true based on the raw event count, not the displayable item count",
    )
  }

  @Test
  fun `getBookmarkList reports hasMore false when fewer than a page of events is returned`() =
      runTest {
        val event =
            NostrEvent(
                id = "eventFew",
                pubkey = "pubkeyFew",
                createdAt = 1_700_000_000L,
                kind = NipB0.KIND_BOOKMARK_LIST,
                tags = listOf(listOf("d", "example.com/few"), listOf("title", "Few")),
                content = "",
                sig = "sigFew",
            )

        coEvery { relayListProvider.getRelays() } returns
            listOf(RelayConfig(url = "wss://relay.example.com"))
        coEvery { relayPool.subscribeWithTimeout(any(), any(), any()) } returns listOf(event)
        coEvery { urlMetadataFetcher.fetchMetadata(any()) } returns
            Result.success(UrlMetadata(title = "Few Title", imageUrl = null))

        val bookmarkList = repository.getBookmarkList(TEST_VALID_NPUB).getOrNull()

        assertNotNull(bookmarkList, "BookmarkList should not be null")
        assertFalse(bookmarkList.hasMore, "hasMore should be false for a partial page")
      }

  @Test
  fun `getBookmarkList reports no items and no more pages when the relays return no events`() =
      runTest {
        coEvery { relayListProvider.getRelays() } returns
            listOf(RelayConfig(url = "wss://relay.example.com"))
        coEvery { relayPool.subscribeWithTimeout(any(), any(), any()) } returns emptyList()

        val result = repository.getBookmarkList(TEST_VALID_NPUB)

        assertTrue(result.isSuccess, "Result should be success")
        val bookmarkList = result.getOrNull()
        assertTrue(bookmarkList?.items.orEmpty().isEmpty(), "There should be no items")
        assertFalse(bookmarkList?.hasMore == true, "hasMore should be false")
      }

  @Test
  fun `createBookmarkEvent stamps the event with the clock time in epoch seconds`() {
    val event =
        repository.createBookmarkEvent(
            hexPubkey = "abc123",
            url = "https://example.com/article",
            title = "Test",
            categories = emptyList(),
            comment = "",
        )

    assertEquals(NOW, event.createdAt)
  }

  @Test
  fun `createBookmarkEvent includes client tag when clientTagEnabled is true`() {
    every { clientTagRepository.clientTagEnabledFlow } returns MutableStateFlow(true)

    val event =
        repository.createBookmarkEvent(
            hexPubkey = "abc123",
            url = "https://example.com/article",
            title = "Test",
            categories = emptyList(),
            comment = "",
        )

    val clientTags = event.tags.filter { it.isNotEmpty() && it[0] == "client" }
    assertEquals(1, clientTags.size, "Should have exactly one client tag")
    assertEquals("Pinosu", clientTags[0][1])
  }

  @Test
  fun `createBookmarkEvent excludes client tag when clientTagEnabled is false`() {
    every { clientTagRepository.clientTagEnabledFlow } returns MutableStateFlow(false)

    val event =
        repository.createBookmarkEvent(
            hexPubkey = "abc123",
            url = "https://example.com/article",
            title = "Test",
            categories = emptyList(),
            comment = "",
        )

    val clientTags = event.tags.filter { it.isNotEmpty() && it[0] == "client" }
    assertTrue(clientTags.isEmpty(), "Should not have client tag")
  }

  @Test
  fun `createBookmarkEvent strips tracking params from both d and r tags`() {
    val event =
        repository.createBookmarkEvent(
            hexPubkey = "abc123",
            url = "https://example.com/a?utm_source=news&v=abc",
            title = "Test",
            categories = emptyList(),
            comment = "",
        )

    val dTag = event.tags.first { it.isNotEmpty() && it[0] == "d" }
    val rTag = event.tags.first { it.isNotEmpty() && it[0] == "r" }
    assertEquals("example.com/a?v=abc", dTag[1])
    assertEquals("https://example.com/a?v=abc", rTag[1])
  }

  companion object {
    const val NOW = 1_700_000_000L

    /**
     * Valid test npub (fiatjaf's pubkey) that passes Bech32 checksum validation in Pubkey.parse()
     */
    const val TEST_VALID_NPUB = "npub1sg6plzptd64u62a878hep2kev88swjh3tw00gjsfl8f237lmu63q0uf63m"
  }
}
