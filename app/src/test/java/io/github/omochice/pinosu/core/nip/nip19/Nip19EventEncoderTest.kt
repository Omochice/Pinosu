package io.github.omochice.pinosu.core.nip.nip19

import com.vitorpamplona.quartz.nip19Bech32.Nip19Parser
import com.vitorpamplona.quartz.nip19Bech32.entities.NAddress
import com.vitorpamplona.quartz.nip19Bech32.entities.NEvent
import io.github.omochice.pinosu.core.nip.nip22.Nip22
import io.github.omochice.pinosu.core.nip.nipb0.NipB0
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Nip19EventEncoderTest {

  private val encoder = Nip19EventEncoder()

  @Test
  fun `encodeNAddr returns string starting with nostr naddr1`() {
    val pubkey = "64381a1ad1ca81ccb4d264d48904387fc13251bb98d440e0ab4addb6997d7924"
    val dTag = "bookmark-id-001"

    val result = encoder.encodeNAddr(kind = NipB0.KIND_BOOKMARK_LIST, pubkey = pubkey, dTag = dTag)

    assertTrue(
        result?.startsWith("nostr:naddr1") == true,
        "Encoded naddr should start with nostr:naddr1 but was '$result'",
    )
  }

  @Test
  fun `encodeNAddr output decodes back to original kind pubkey and dTag`() {
    val pubkey = "64381a1ad1ca81ccb4d264d48904387fc13251bb98d440e0ab4addb6997d7924"
    val dTag = "bookmark-id-001"

    val encoded = encoder.encodeNAddr(kind = NipB0.KIND_BOOKMARK_LIST, pubkey = pubkey, dTag = dTag)

    val decoded =
        assertNotNull(
            Nip19Parser.uriToRoute(encoded)?.entity as? NAddress,
            "Encoded naddr should be decodable",
        )
    assertEquals(NipB0.KIND_BOOKMARK_LIST, decoded.kind)
    assertEquals(pubkey, decoded.author)
    assertEquals(dTag, decoded.dTag)
  }

  @Test
  fun `encodeNAddr returns null when dTag is longer than 255 bytes in UTF-8`() {
    val pubkey = "64381a1ad1ca81ccb4d264d48904387fc13251bb98d440e0ab4addb6997d7924"
    val dTag = "example.com/search?q=" + "a".repeat(235)

    val result = encoder.encodeNAddr(kind = NipB0.KIND_BOOKMARK_LIST, pubkey = pubkey, dTag = dTag)

    assertNull(result, "A dTag of ${dTag.length} bytes cannot fit in a NIP-19 TLV value")
  }

  @Test
  fun `encodeNAddr still encodes a dTag of exactly 255 bytes in UTF-8`() {
    val pubkey = "64381a1ad1ca81ccb4d264d48904387fc13251bb98d440e0ab4addb6997d7924"
    val dTag = "example.com/search?q=" + "a".repeat(234)

    val encoded = encoder.encodeNAddr(kind = NipB0.KIND_BOOKMARK_LIST, pubkey = pubkey, dTag = dTag)

    val decoded =
        assertNotNull(
            Nip19Parser.uriToRoute(encoded)?.entity as? NAddress,
            "A dTag of ${dTag.length} bytes should still be encodable",
        )
    assertEquals(dTag, decoded.dTag)
  }

  @Test
  fun `encodeNEvent returns string starting with nostr nevent1`() {
    val eventId = "64381a1ad1ca81ccb4d264d48904387fc13251bb98d440e0ab4addb6997d7924"
    val pubkey = "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789"

    val result = encoder.encodeNEvent(eventId = eventId, pubkey = pubkey, kind = Nip22.KIND_COMMENT)

    assertTrue(
        result.startsWith("nostr:nevent1"),
        "Encoded nevent should start with nostr:nevent1 but was '$result'",
    )
  }

  @Test
  fun `encodeNEvent output decodes back to original event ID pubkey and kind`() {
    val eventId = "64381a1ad1ca81ccb4d264d48904387fc13251bb98d440e0ab4addb6997d7924"
    val pubkey = "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789"

    val encoded =
        encoder.encodeNEvent(eventId = eventId, pubkey = pubkey, kind = Nip22.KIND_COMMENT)

    val decoded =
        assertNotNull(
            Nip19Parser.uriToRoute(encoded)?.entity as? NEvent,
            "Encoded nevent should be decodable",
        )
    assertEquals(eventId, decoded.hex)
    assertEquals(pubkey, decoded.author)
    assertEquals(Nip22.KIND_COMMENT, decoded.kind)
  }
}
