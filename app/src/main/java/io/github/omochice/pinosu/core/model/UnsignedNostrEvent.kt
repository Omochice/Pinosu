package io.github.omochice.pinosu.core.model

import com.vitorpamplona.quartz.nip01Core.crypto.EventHasher
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Unsigned Nostr event for NIP-55 signing
 *
 * @property pubkey Author's public key (hex-encoded)
 * @property createdAt Unix timestamp in seconds
 * @property kind Event kind (39701 for bookmarks)
 * @property tags Event tags as list of string lists
 * @property content Event content
 */
data class UnsignedNostrEvent(
    val pubkey: String,
    val createdAt: Long,
    val kind: Int,
    val tags: List<List<String>>,
    val content: String,
) {
  /**
   * Serialize to JSON string for NIP-55 signing request
   *
   * @return JSON string representation of the unsigned event
   */
  fun toJson(): String {
    val json = buildJsonObject {
      put("pubkey", pubkey)
      put("created_at", createdAt)
      put("kind", kind)
      putJsonArray("tags") { tags.forEach { tag -> add(JsonArray(tag.map { JsonPrimitive(it) })) } }
      put("content", content)
    }
    return Json.encodeToString(json)
  }

  /**
   * Calculate the event ID according to NIP-01
   *
   * Uses quartz library's EventHasher for correct NIP-01 compliant serialization and hashing.
   *
   * @return Event ID as hex string
   */
  fun calculateId(): String {
    val tagsArray = tags.map { it.toTypedArray() }.toTypedArray()
    return EventHasher.hashId(
        pubKey = pubkey,
        createdAt = createdAt,
        kind = kind,
        tags = tagsArray,
        content = content,
    )
  }

  /**
   * Create a signed event JSON by adding id and sig to the unsigned event
   *
   * @param signature The signature (hex string) returned from NIP-55 signer
   * @return Complete signed event as JSON string
   */
  fun toSignedJson(signature: String): String {
    val eventId = calculateId()
    val json = buildJsonObject {
      put("id", eventId)
      put("pubkey", pubkey)
      put("created_at", createdAt)
      put("kind", kind)
      putJsonArray("tags") { tags.forEach { tag -> add(JsonArray(tag.map { JsonPrimitive(it) })) } }
      put("content", content)
      put("sig", signature)
    }
    return Json.encodeToString(json)
  }

  companion object {
    /**
     * Build signed event JSON from NIP-55 signer response
     *
     * If signer response is already valid JSON (complete signed event), return as-is. If response
     * is a signature-only hex string, combine with the pending unsigned event to build a complete
     * signed event.
     *
     * @param signerResponse Response from NIP-55 signer (JSON or hex signature)
     * @param unsignedEvent The pending unsigned event, or null if unavailable
     * @return Complete signed event JSON or null if building fails
     */
    fun buildSignedEventJson(signerResponse: String, unsignedEvent: UnsignedNostrEvent?): String? {
      if (signerResponse.startsWith("{")) {
        return signerResponse
      }
      return unsignedEvent?.toSignedJson(signerResponse)
    }

    /**
     * Reconstruct an unsigned event from the JSON produced by [toJson]
     *
     * @param json JSON string previously produced by [toJson]
     * @return The parsed event, or null if the JSON is malformed
     */
    fun fromJson(json: String): UnsignedNostrEvent? =
        try {
          val dto = Json.decodeFromString<UnsignedEventDto>(json)
          UnsignedNostrEvent(
              pubkey = dto.pubkey,
              createdAt = dto.createdAt,
              kind = dto.kind,
              tags = dto.tags,
              content = dto.content,
          )
        } catch (_: IllegalArgumentException) {
          null
        }
  }
}

@Serializable
private data class UnsignedEventDto(
    val pubkey: String,
    @SerialName("created_at") val createdAt: Long,
    val kind: Int,
    val tags: List<List<String>>,
    val content: String,
)
