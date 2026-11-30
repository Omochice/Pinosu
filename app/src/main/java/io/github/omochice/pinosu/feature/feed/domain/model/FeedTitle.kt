package io.github.omochice.pinosu.feature.feed.domain.model

/**
 * Title a subscribed feed named itself with when it was last fetched
 *
 * @property feedUrl URL of the feed, as subscribed
 * @property title Title of the feed, never blank, or null when the feed names none
 */
data class FeedTitle(val feedUrl: String, val title: String?) {

  companion object {
    /**
     * The title a feed names itself with, without the white space around it
     *
     * @param feedUrl URL of the feed, as subscribed
     * @param title Title as the feed document gives it
     * @return The title, which is null when the feed gives a blank one
     */
    fun normalized(feedUrl: String, title: String): FeedTitle =
        FeedTitle(feedUrl, title.trim().takeIf { it.isNotEmpty() })
  }
}
