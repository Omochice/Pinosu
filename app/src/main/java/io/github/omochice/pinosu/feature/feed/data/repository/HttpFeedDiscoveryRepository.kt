package io.github.omochice.pinosu.feature.feed.data.repository

import io.github.omochice.pinosu.core.di.DefaultDispatcher
import io.github.omochice.pinosu.core.di.IoDispatcher
import io.github.omochice.pinosu.core.result.andThen
import io.github.omochice.pinosu.feature.feed.data.discovery.FeedLinkDiscoverer
import io.github.omochice.pinosu.feature.feed.data.http.FetchedDocument
import io.github.omochice.pinosu.feature.feed.data.http.HttpDocumentFetcher
import io.github.omochice.pinosu.feature.feed.data.http.HttpsDocumentFetcher
import io.github.omochice.pinosu.feature.feed.data.parser.FeedParser
import io.github.omochice.pinosu.feature.feed.data.parser.UnsupportedFeedFormatException
import io.github.omochice.pinosu.feature.feed.domain.model.FeedCandidate
import io.github.omochice.pinosu.feature.feed.domain.model.FeedResolution
import io.github.omochice.pinosu.feature.feed.domain.model.error.NoFeedFoundException
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedDiscoveryRepository
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient

/**
 * Implementation of [FeedDiscoveryRepository] that downloads the URL over HTTPS and, when it is a
 * web page, looks for the feeds it advertises, or those its site root advertises when it names none
 *
 * @param okHttpClient Client the pages and feeds are downloaded with
 * @param parser Parser of the downloaded feed documents
 * @param ioDispatcher Dispatcher the blocking downloads run on
 * @param defaultDispatcher Dispatcher the downloaded documents are parsed on
 */
class HttpFeedDiscoveryRepository
@Inject
constructor(
    okHttpClient: OkHttpClient,
    private val parser: FeedParser,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : FeedDiscoveryRepository {

  private val fetcher = HttpsDocumentFetcher(HttpDocumentFetcher(okHttpClient, ioDispatcher))

  override suspend fun resolve(input: String): Result<FeedResolution> =
      fetcher.fetch(input).andThen { resolveDocument(it) }

  private suspend fun resolveDocument(document: FetchedDocument): Result<FeedResolution> {
    val parsed = withContext(defaultDispatcher) { parseDirect(document) }
    return if (parsed.exceptionOrNull() is UnsupportedFeedFormatException) {
      resolveCandidates(findAdvertisedFeeds(document), document.finalUrl)
    } else {
      parsed
    }
  }

  private suspend fun findAdvertisedFeeds(page: FetchedDocument): List<FeedCandidate> =
      discover(page).ifEmpty { siteRootOf(page.finalUrl)?.let { discoverAt(it) }.orEmpty() }

  private suspend fun discoverAt(url: String): List<FeedCandidate> =
      fetcher.fetch(url).map { discover(it) }.getOrDefault(emptyList())

  private fun siteRootOf(url: String): String? =
      url.toHttpUrlOrNull()?.resolve("/")?.toString()?.takeIf { it != url }

  private suspend fun resolveCandidates(
      candidates: List<FeedCandidate>,
      pageUrl: String,
  ): Result<FeedResolution> =
      when (candidates.size) {
        0 -> Result.failure(NoFeedFoundException(pageUrl))
        1 -> fetchDirect(candidates.single().url)
        else -> Result.success(FeedResolution.Candidates(candidates))
      }

  private suspend fun fetchDirect(feedUrl: String): Result<FeedResolution> =
      fetcher.fetch(feedUrl).andThen { withContext(defaultDispatcher) { parseDirect(it) } }

  private fun parseDirect(document: FetchedDocument): Result<FeedResolution> =
      parser.parseFetched(document, document.requestedUrl).map {
        FeedResolution.Direct(document.requestedUrl, it)
      }

  private suspend fun discover(document: FetchedDocument): List<FeedCandidate> =
      withContext(defaultDispatcher) {
        document.openBody().use {
          FeedLinkDiscoverer.discover(it, document.charset, document.finalUrl)
        }
      }
}
