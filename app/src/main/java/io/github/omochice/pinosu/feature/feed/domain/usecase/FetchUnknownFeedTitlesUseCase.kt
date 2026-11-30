package io.github.omochice.pinosu.feature.feed.domain.usecase

/** Use case that fetches the feeds whose title the device does not know yet */
interface FetchUnknownFeedTitlesUseCase {

  /**
   * Fetch each of the given feeds that has no title recorded and record its title as it arrives
   *
   * A feed that cannot be fetched is left unrecorded, so that it is tried again the next time. The
   * titles recorded before the call is cancelled stay recorded.
   *
   * @param feedUrls URLs of the feeds, as subscribed
   */
  suspend operator fun invoke(feedUrls: List<String>)
}
