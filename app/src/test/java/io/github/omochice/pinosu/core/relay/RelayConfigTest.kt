package io.github.omochice.pinosu.core.relay

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Unit tests for [RelayConfig] data class */
class RelayConfigTest {

  @Test
  fun `constructor with all parameters should set values correctly`() {
    val config =
        RelayConfig(url = "wss://relay.example.com", isReadRelay = true, isWriteRelay = false)

    assertEquals("wss://relay.example.com", config.url, "URL should match")
    assertTrue(config.isReadRelay, "isReadRelay should be true")
    assertFalse(config.isWriteRelay, "isWriteRelay should be false")
  }

  @Test
  fun `constructor without optional parameters should use default values`() {
    val config = RelayConfig(url = "wss://relay.example.com")

    assertEquals("wss://relay.example.com", config.url, "URL should match")
    assertTrue(config.isReadRelay, "isReadRelay should default to true")
    assertTrue(config.isWriteRelay, "isWriteRelay should default to true")
  }
}
