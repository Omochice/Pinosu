package io.github.omochice.pinosu.core.nip.nip65

import io.github.omochice.pinosu.core.model.NostrEvent
import io.github.omochice.pinosu.core.relay.BootstrapRelayProvider
import io.github.omochice.pinosu.core.relay.RelayConfig
import io.github.omochice.pinosu.core.relay.RelayPool
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class Nip65RelayListFetcherTest {

  private lateinit var relayPool: RelayPool
  private lateinit var parser: Nip65EventParser
  private lateinit var bootstrapRelayProvider: BootstrapRelayProvider
  private lateinit var fetcher: Nip65RelayListFetcher

  @BeforeTest
  fun setup() {
    relayPool = mockk(relaxed = true)
    parser = Nip65EventParserImpl()
    bootstrapRelayProvider = mockk()
    every { bootstrapRelayProvider.getBootstrapRelays() } returns
        Nip65RelayListFetcherImpl.DEFAULT_BOOTSTRAP_RELAY_URLS.map { RelayConfig(url = it) }
    fetcher = Nip65RelayListFetcherImpl(relayPool, parser, bootstrapRelayProvider)
  }

  @Test
  fun `fetchRelayList should return parsed relay list on successful fetch`() = runTest {
    val hexPubkey = "a".repeat(64)
    val nip65Event = createNip65Event(hexPubkey, listOf(listOf("r", "wss://relay.example.com")))
    coEvery { relayPool.subscribeWithTimeout(any(), any(), any()) } returns listOf(nip65Event)

    val result = fetcher.fetchRelayList(hexPubkey)

    assertTrue(result.isSuccess, "Should return success")
    val relays = result.getOrNull()!!
    assertEquals(1, relays.size, "Should return one relay")
    assertEquals("wss://relay.example.com", relays.first().url, "Relay URL should match")
  }

  @Test
  fun `fetchRelayList should return empty list when no events found`() = runTest {
    val hexPubkey = "a".repeat(64)
    coEvery { relayPool.subscribeWithTimeout(any(), any(), any()) } returns emptyList()

    val result = fetcher.fetchRelayList(hexPubkey)

    assertTrue(result.isSuccess, "Should return success")
    assertTrue(result.getOrNull()!!.isEmpty(), "Should return empty list")
  }

  @Test
  fun `fetchRelayList should use correct filter for kind 10002`() = runTest {
    val hexPubkey = "abcd1234".repeat(8)
    coEvery { relayPool.subscribeWithTimeout(any(), any(), any()) } returns emptyList()

    fetcher.fetchRelayList(hexPubkey)

    coVerify {
      relayPool.subscribeWithTimeout(
          any(),
          match { filters ->
            filters.single().contains("\"kinds\":[10002]") &&
                filters.single().contains(""""authors":["$hexPubkey"]""")
          },
          any(),
      )
    }
  }

  @Test
  fun `fetchRelayList should use bootstrap relays from provider`() = runTest {
    val hexPubkey = "a".repeat(64)
    coEvery { relayPool.subscribeWithTimeout(any(), any(), any()) } returns emptyList()

    fetcher.fetchRelayList(hexPubkey)

    coVerify {
      relayPool.subscribeWithTimeout(
          match { relays ->
            Nip65RelayListFetcherImpl.DEFAULT_BOOTSTRAP_RELAY_URLS.any { url ->
              relays.any { it.url == url }
            }
          },
          any(),
          any(),
      )
    }
  }

  @Test
  fun `fetchRelayList should return failure for invalid hex pubkey`() = runTest {
    val invalidHexPubkey = "not-a-valid-hex"

    val result = fetcher.fetchRelayList(invalidHexPubkey)

    assertTrue(result.isFailure, "Should return failure for invalid pubkey")
  }

  @Test
  fun `fetchRelayList should return failure for wrong length pubkey`() = runTest {
    val shortPubkey = "abcd1234"

    val result = fetcher.fetchRelayList(shortPubkey)

    assertTrue(result.isFailure, "Should return failure for short pubkey")
  }

  @Test
  fun `fetchRelayList should return empty list when all relays fail with IOException`() = runTest {
    val hexPubkey = "a".repeat(64)
    coEvery { relayPool.subscribeWithTimeout(any(), any(), any()) } throws
        IOException("Network error")

    val result = fetcher.fetchRelayList(hexPubkey)

    assertTrue(result.isSuccess, "Should return success")
    assertTrue(result.getOrNull()!!.isEmpty(), "Should return empty list")
  }

  @Test
  fun `fetchRelayList should query multiple bootstrap relays`() = runTest {
    val hexPubkey = "a".repeat(64)
    coEvery { relayPool.subscribeWithTimeout(any(), any(), any()) } returns emptyList()

    val result = fetcher.fetchRelayList(hexPubkey)

    assertTrue(result.isSuccess, "Should return success")
    coVerify(atLeast = 3) { relayPool.subscribeWithTimeout(any(), any(), any()) }
  }

  private fun createNip65Event(
      pubkey: String,
      tags: List<List<String>>,
      createdAt: Long = 1_234_567_890L,
  ): NostrEvent =
      NostrEvent(
          id = "test-event-id-${createdAt}",
          pubkey = pubkey,
          createdAt = createdAt,
          kind = 10002,
          tags = tags,
          content = "",
          sig = "dummy-sig",
      )
}
