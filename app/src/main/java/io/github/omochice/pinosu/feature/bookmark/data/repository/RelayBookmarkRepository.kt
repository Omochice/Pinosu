package io.github.omochice.pinosu.feature.bookmark.data.repository

import android.util.Log
import io.github.omochice.pinosu.core.metadata.UrlMetadataFetcher
import io.github.omochice.pinosu.core.model.NostrEvent
import io.github.omochice.pinosu.core.model.Pubkey
import io.github.omochice.pinosu.core.model.UnsignedNostrEvent
import io.github.omochice.pinosu.core.nip.nip89.ClientTagRepository
import io.github.omochice.pinosu.core.nip.nip89.Nip89
import io.github.omochice.pinosu.core.nip.nipb0.NipB0
import io.github.omochice.pinosu.core.relay.PublishResult
import io.github.omochice.pinosu.core.relay.RelayListProvider
import io.github.omochice.pinosu.core.relay.RelayPool
import io.github.omochice.pinosu.core.url.stripTrackingQueryParameters
import io.github.omochice.pinosu.feature.bookmark.domain.model.BookmarkItem
import io.github.omochice.pinosu.feature.bookmark.domain.model.BookmarkList
import io.github.omochice.pinosu.feature.bookmark.domain.model.BookmarkedEvent
import io.github.omochice.pinosu.feature.bookmark.domain.repository.BookmarkRepository
import java.io.IOException
import java.net.URI
import java.net.URISyntaxException
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json

/**
 * Relay-based implementation of [BookmarkRepository]
 *
 * Fetches kind:39701 bookmark events from multiple Nostr relays in parallel, deduplicates results,
 * and enriches them with URL metadata (og:title, og:image).
 *
 * @param relayPool Pool for querying Nostr relays
 * @param relayListProvider Provider for relay list used in queries
 * @param urlMetadataFetcher Fetcher for URL metadata (og:title, og:image)
 * @param clientTagRepository Repository for NIP-89 client tag settings
 * @param clock Clock giving the time a new bookmark event is stamped with
 */
@Singleton
class RelayBookmarkRepository
@Inject
constructor(
    private val relayPool: RelayPool,
    private val relayListProvider: RelayListProvider,
    private val urlMetadataFetcher: UrlMetadataFetcher,
    private val clientTagRepository: ClientTagRepository,
    private val clock: Clock,
) : BookmarkRepository {

  /**
   * Retrieve a bookmark list, optionally constrained to a single author
   *
   * @param authorPubkey Nostr public key (Bech32-encoded format, starts with npub1) to constrain
   *   the query to a single author (Local tab), or null to query all authors (Global tab)
   * @param until Unix timestamp upper bound for pagination (inclusive per NIP-01), null for latest
   * @return Success(BookmarkList) if found, Success(null) if no bookmarks, Failure on error
   */
  override suspend fun getBookmarkList(authorPubkey: String?, until: Long?): Result<BookmarkList?> =
      try {
        val hexPubkey = authorPubkey?.let { Pubkey.parse(it)?.hex }
        if (authorPubkey != null && hexPubkey == null) {
          return Result.failure(IllegalArgumentException("Invalid npub format"))
        }
        val authorsClause = hexPubkey?.let { ""","authors":["$it"]""" }.orEmpty()

        val relays = relayListProvider.getRelays()
        val untilClause = until?.let { ""","until":$it""" }.orEmpty()
        val filter =
            """{"kinds":[${NipB0.KIND_BOOKMARK_LIST}],"limit":$PAGE_SIZE$authorsClause$untilClause}"""
        val events =
            relayPool.subscribeWithTimeout(relays, listOf(filter), RelayPool.PER_RELAY_TIMEOUT_MS)

        if (events.isEmpty()) {
          Result.success(null)
        } else {
          val mostRecentEvent = events.maxBy { it.createdAt }

          val allItems = coroutineScope {
            events.map { event -> async { buildBookmarkItem(event) } }.awaitAll().filterNotNull()
          }

          val itemsWithEvents = allItems.sortedByDescending { it.event?.createdAt ?: 0L }
          val encryptedContent = mostRecentEvent.content.ifEmpty { null }

          Result.success(
              BookmarkList(
                  pubkey = mostRecentEvent.pubkey,
                  items = itemsWithEvents,
                  createdAt = mostRecentEvent.createdAt,
                  encryptedContent = encryptedContent,
                  hasMore = events.size >= PAGE_SIZE,
              )
          )
        }
      } catch (e: IOException) {
        Log.e(TAG, "Error getting bookmark list", e)
        Result.failure(e)
      } catch (e: IllegalArgumentException) {
        Log.e(TAG, "Error getting bookmark list", e)
        Result.failure(e)
      }

  /**
   * Create an unsigned bookmark event
   *
   * @param hexPubkey Author's public key (hex-encoded)
   * @param url URL to bookmark (without scheme)
   * @param title Bookmark title
   * @param categories List of categories (t-tags)
   * @param comment Bookmark comment (content)
   * @return Unsigned event ready for NIP-55 signing
   */
  override fun createBookmarkEvent(
      hexPubkey: String,
      url: String,
      title: String,
      categories: List<String>,
      comment: String,
  ): UnsignedNostrEvent {
    val tags = mutableListOf<List<String>>()

    val rawUrl = stripTrackingQueryParameters(url.trim())
    val normalizedUrl =
        when {
          rawUrl.startsWith(SCHEME_HTTPS, ignoreCase = true) ->
              rawUrl.substring(SCHEME_HTTPS.length)
          rawUrl.startsWith(SCHEME_HTTP, ignoreCase = true) -> rawUrl.substring(SCHEME_HTTP.length)
          else -> rawUrl
        }

    tags.add(listOf(NipB0.Tag.IDENTIFIER, normalizedUrl))

    if (title.isNotBlank()) {
      tags.add(listOf(NipB0.Tag.TITLE, title))
    }

    categories
        .filter { it.isNotBlank() }
        .forEach { category -> tags.add(listOf(NipB0.Tag.CATEGORY, category.trim())) }

    val fullUrl = if (rawUrl != normalizedUrl) rawUrl else "$SCHEME_HTTPS$normalizedUrl"
    tags.add(listOf(NipB0.Tag.URL, fullUrl))

    if (clientTagRepository.clientTagEnabledFlow.value) {
      tags.add(Nip89.clientTag())
    }

    return UnsignedNostrEvent(
        pubkey = hexPubkey,
        createdAt = clock.instant().epochSecond,
        kind = NipB0.KIND_BOOKMARK_LIST,
        tags = tags,
        content = comment,
    )
  }

  private suspend fun buildBookmarkItem(event: NostrEvent): BookmarkItem? {
    val identifierUrls =
        event.tags
            .asSequence()
            .filter { it.isNotEmpty() && it[0] == NipB0.Tag.IDENTIFIER }
            .mapNotNull { it.getOrNull(1) }
            .map { "https://$it" }
            .filter { isValidUrl(it) }
            .toList()

    val urlTags =
        event.tags
            .asSequence()
            .filter { it.isNotEmpty() && it[0] == NipB0.Tag.URL }
            .mapNotNull { it.getOrNull(1) }
            .filter { isValidUrl(it) }
            .toList()

    val urls =
        when {
          identifierUrls.isNotEmpty() -> identifierUrls
          urlTags.isNotEmpty() -> urlTags
          else -> return null
        }

    val titleTag = event.tags.firstOrNull { it.size >= 2 && it[0] == NipB0.Tag.TITLE }?.get(1)
    val metadata = urlMetadataFetcher.fetchMetadata(urls.first()).getOrNull()
    val title = titleTag ?: metadata?.title

    return BookmarkItem(
        type = "event",
        eventId = event.id,
        url = urls.first(),
        urls = urls,
        title = title,
        imageUrl = metadata?.imageUrl,
        event =
            BookmarkedEvent(
                kind = event.kind,
                content = event.content,
                author = event.pubkey,
                createdAt = event.createdAt,
                tags = event.tags,
            ),
        rawJson = Json.encodeToString(event),
    )
  }

  /**
   * Publish a signed bookmark event to relays
   *
   * @param signedEventJson Signed event as JSON string
   * @return Result containing PublishResult on success or error on failure
   */
  override suspend fun publishBookmark(signedEventJson: String): Result<PublishResult> =
      try {
        val relays = relayListProvider.getRelays()
        relayPool.publishEvent(relays, signedEventJson, RelayPool.PER_RELAY_TIMEOUT_MS)
      } catch (e: IOException) {
        Log.e(TAG, "Error publishing bookmark", e)
        Result.failure(e)
      }

  companion object {
    private const val TAG = "RelayBookmarkRepository"
    const val PAGE_SIZE = 10
    private const val SCHEME_HTTPS = "https://"
    private const val SCHEME_HTTP = "http://"

    private fun isValidUrl(url: String): Boolean =
        try {
          val uri = URI(url)
          uri.scheme in listOf("http", "https") && uri.host != null
        } catch (_: URISyntaxException) {
          false
        }
  }
}
