package io.github.omochice.pinosu.core.relay

import io.github.omochice.pinosu.core.model.NostrEvent
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class FakeRelayPoolTest {

  private lateinit var fakeRelayPool: FakeRelayPool

  @BeforeTest
  fun setup() {
    fakeRelayPool = FakeRelayPool()
  }

  @Test
  fun subscribeWithTimeout_returnsConfiguredEvents() = runTest {
    val event = createTestEvent()
    fakeRelayPool.eventsToReturn = listOf(event)

    val result =
        fakeRelayPool.subscribeWithTimeout(
            relays = listOf(RelayConfig("wss://relay.example.com")),
            filters = listOf("""{"kinds":[1]}"""),
            timeoutMs = 1000,
        )

    assertEquals(listOf(event), result)
  }

  @Test
  fun subscribeWithTimeout_recordsCallArguments() = runTest {
    val relays =
        listOf(RelayConfig("wss://relay1.example.com"), RelayConfig("wss://relay2.example.com"))
    val filters = listOf("""{"kinds":[1],"limit":10}""")
    val timeoutMs = 5000L

    fakeRelayPool.subscribeWithTimeout(relays, filters, timeoutMs)

    assertEquals(1, fakeRelayPool.subscribeCallArgs.size)
    val call = fakeRelayPool.subscribeCallArgs.first()
    assertEquals(relays, call.relays)
    assertEquals(filters, call.filters)
    assertEquals(timeoutMs, call.timeoutMs)
  }

  @Test
  fun publishEvent_returnsConfiguredResult() = runTest {
    val expectedResult =
        PublishResult(
            eventId = "abc123",
            successfulRelays = listOf("wss://relay.example.com"),
            failedRelays = emptyList(),
        )
    fakeRelayPool.publishResult = Result.success(expectedResult)

    val result =
        fakeRelayPool.publishEvent(
            relays = listOf(RelayConfig("wss://relay.example.com", isWriteRelay = true)),
            signedEventJson = """{"id":"abc123"}""",
            timeoutMs = 1000,
        )

    assertTrue(result.isSuccess)
    assertEquals(expectedResult, result.getOrNull())
  }

  @Test
  fun publishEvent_recordsCallArguments() = runTest {
    val relays = listOf(RelayConfig("wss://relay.example.com", isWriteRelay = true))
    val signedEventJson = """{"id":"test","pubkey":"pk","content":"test"}"""
    val timeoutMs = 3000L

    fakeRelayPool.publishEvent(relays, signedEventJson, timeoutMs)

    assertEquals(1, fakeRelayPool.publishCallArgs.size)
    val call = fakeRelayPool.publishCallArgs.first()
    assertEquals(relays, call.relays)
    assertEquals(signedEventJson, call.signedEventJson)
    assertEquals(timeoutMs, call.timeoutMs)
  }

  @Test
  fun publishEvent_returnsFailureWhenConfigured() = runTest {
    val exception = Exception("Network error")
    fakeRelayPool.publishResult = Result.failure(exception)

    val result =
        fakeRelayPool.publishEvent(
            relays = listOf(RelayConfig("wss://relay.example.com", isWriteRelay = true)),
            signedEventJson = """{"id":"abc123"}""",
            timeoutMs = 1000,
        )

    assertTrue(result.isFailure)
    assertEquals("Network error", result.exceptionOrNull()?.message)
  }

  @Test
  fun queryEachRelay_returnsConfiguredResultPerRelayInInputOrder() = runTest {
    val event = createTestEvent()
    val accepted =
        RelayQueryResult("wss://relay1.example.com", listOf(event), RelayTermination.Eose)
    val refused =
        RelayQueryResult(
            "wss://relay2.example.com",
            emptyList(),
            RelayTermination.Closed("auth-required: login first"),
        )
    fakeRelayPool.queryResults[refused.relayUrl] = refused
    fakeRelayPool.queryResults[accepted.relayUrl] = accepted

    val results =
        fakeRelayPool.queryEachRelay(
            relays =
                listOf(
                    RelayConfig("wss://relay1.example.com"),
                    RelayConfig("wss://relay2.example.com"),
                ),
            filters = listOf("""{"kinds":[30078]}"""),
            timeoutMs = 1000,
        )

    assertEquals(listOf(accepted, refused), results)
  }

  @Test
  fun queryEachRelay_returnsEoseWithoutEventsForUnconfiguredRelay() = runTest {
    val results =
        fakeRelayPool.queryEachRelay(
            relays = listOf(RelayConfig("wss://relay.example.com")),
            filters = listOf("""{"kinds":[30078]}"""),
            timeoutMs = 1000,
        )

    assertEquals(
        listOf(RelayQueryResult("wss://relay.example.com", emptyList(), RelayTermination.Eose)),
        results,
    )
  }

  @Test
  fun queryEachRelay_recordsCallArguments() = runTest {
    val relays = listOf(RelayConfig("wss://relay.example.com"))
    val filters = listOf("""{"kinds":[30078],"limit":1}""")
    val timeoutMs = 4000L

    fakeRelayPool.queryEachRelay(relays, filters, timeoutMs)

    assertEquals(
        listOf(FakeRelayPool.QueryCall(relays, filters, timeoutMs)),
        fakeRelayPool.queryCallArgs,
    )
  }

  @Test
  fun reset_clearsAllState() = runTest {
    val event = createTestEvent()
    fakeRelayPool.eventsToReturn = listOf(event)
    fakeRelayPool.queryResults["wss://relay.example.com"] =
        RelayQueryResult("wss://relay.example.com", listOf(event), RelayTermination.TimedOut)
    fakeRelayPool.publishResult =
        Result.success(
            PublishResult(
                eventId = "test",
                successfulRelays = listOf("wss://relay.example.com"),
                failedRelays = emptyList(),
            )
        )
    fakeRelayPool.subscribeWithTimeout(emptyList(), listOf("{}"), 1000)
    fakeRelayPool.queryEachRelay(emptyList(), listOf("{}"), 1000)
    fakeRelayPool.publishEvent(emptyList(), "{}", 1000)

    fakeRelayPool.reset()

    assertTrue(fakeRelayPool.eventsToReturn.isEmpty())
    assertTrue(fakeRelayPool.queryResults.isEmpty())
    assertTrue(fakeRelayPool.subscribeCallArgs.isEmpty())
    assertTrue(fakeRelayPool.queryCallArgs.isEmpty())
    assertTrue(fakeRelayPool.publishCallArgs.isEmpty())
  }

  private fun createTestEvent(): NostrEvent =
      NostrEvent(
          id = "test-event-id",
          pubkey = "test-pubkey",
          createdAt = 1_700_000_000L,
          kind = 1,
          tags = emptyList(),
          content = "Test content",
          sig = "dummy-sig",
      )
}
