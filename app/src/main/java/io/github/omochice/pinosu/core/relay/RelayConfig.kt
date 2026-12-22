package io.github.omochice.pinosu.core.relay

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Configuration for a Nostr relay
 *
 * @property url WebSocket URL of the relay (e.g., "wss://relay.example.com")
 * @property isReadRelay Whether the relay is used for reading events
 * @property isWriteRelay Whether the relay is used for writing events
 */
@Serializable
data class RelayConfig(
    val url: String,
    @SerialName("read") val isReadRelay: Boolean = true,
    @SerialName("write") val isWriteRelay: Boolean = true,
)
