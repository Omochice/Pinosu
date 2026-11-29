package io.github.omochice.pinosu.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Unit tests for [UnsignedNostrEvent] JSON round-tripping used by SavedStateHandle persistence and
 * for its NIP-01 event id.
 */
class UnsignedNostrEventTest {

  @Test
  fun `fromJson reverses toJson`() {
    val event =
        UnsignedNostrEvent(
            pubkey = "abc123",
            createdAt = 1_700_000_000L,
            kind = 39_701,
            tags = listOf(listOf("d", "example.com"), listOf("t", "tech")),
            content = "a comment with \"quotes\" and , commas",
        )

    val restored = UnsignedNostrEvent.fromJson(event.toJson())

    assertEquals(event, restored, "fromJson should reconstruct the exact event produced by toJson")
  }

  @Test
  fun `fromJson returns null for malformed json`() {
    assertNull(UnsignedNostrEvent.fromJson("this is not json"))
  }

  @Test
  fun `fromJson returns null when required fields are missing`() {
    assertNull(UnsignedNostrEvent.fromJson("""{"pubkey":"abc"}"""))
  }

  // The expected ids come from Python's json.dumps(ensure_ascii=False) and hashlib rather than
  // from quartz, so a change in quartz's serializer cannot move the expectation along with it.
  @Test
  fun `calculateId escapes quotes, backslashes and whitespace and keeps non-ASCII as UTF-8`() {
    val event =
        UnsignedNostrEvent(
            pubkey = PUBKEY,
            createdAt = 1_700_000_000L,
            kind = 39_701,
            tags = listOf(listOf("d", "example.com/path"), listOf("title", """Say "hi"""" + "\n")),
            content = "line1\nline2\t" + """\ 日本語 🍍""",
        )

    assertEquals(
        "1349392344756a2decd9971c04e92096e4ae6ba91b3f7f52ab9e93c7403d79b5",
        event.calculateId(),
    )
  }

  @Test
  fun `calculateId escapes other control characters as lowercase unicode escapes`() {
    val event =
        UnsignedNostrEvent(
            pubkey = PUBKEY,
            createdAt = 1_700_000_000L,
            kind = 1,
            tags = emptyList(),
            content = "unit\u001fseparator",
        )

    assertEquals(
        "fe7753cf3be78ac58e4236e17acf0d40d564957e92bdb7dd8f4a0e9a00126d89",
        event.calculateId(),
    )
  }

  private companion object {
    const val PUBKEY = "64381a1ad1ca81ccb4d264d48904387fc13251bb98d440e0ab4addb6997d7924"
  }
}
